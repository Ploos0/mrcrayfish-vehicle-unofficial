package com.mrcrayfish.vehicle.common;

import com.mrcrayfish.vehicle.ModItems;
import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.block.JackBlock;
import com.mrcrayfish.vehicle.entity.VehicleEntity;
import java.util.Optional;
import net.fabricmc.fabric.api.attachment.v1.AttachmentRegistry;
import net.fabricmc.fabric.api.attachment.v1.AttachmentSyncPredicate;
import net.fabricmc.fabric.api.attachment.v1.AttachmentType;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.ProblemReporter;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.TagValueInput;
import net.minecraft.world.level.storage.TagValueOutput;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * ARACI KUCAGA ALMA (ADIM 13). Orijinal: CommonEvents#pickUpVehicle + RightClickBlock, MessagePickupVehicle,
 * MessageThrowVehicle, HeldVehicleDataHandler (Forge capability).
 *
 * Fabric karsiligi: oyuncuya bagli "held_vehicle" verisi (Fabric Data Attachment: kaydedilir + tum istemcilere senkron).
 *  - Shift + sag tik aracta (kimse binmemis, elde sprey kutusu yok): arac kaydedilip dunyadan silinir, oyuncunun kucagina gecer.
 *  - Kucaktayken Shift + sag tik bir blogun UST yuzune: arac oraya konur (yer bossa).
 *  - Kucaktayken sag tik krikonun UST yuzune: arac krikoya konur (kriko onu yakalar).
 *  - Kucaktayken Shift + sag tik havaya: arac bakilan yone firlatilir (istemci "throw" paketi yollar).
 *  - Olunce / izleyici moduna gecince arac yere birakilir.
 * Sprey kutusu istisnasi: bu portta Shift + sag tik + sprey = tekerlek boyama (ADIM 4e), o bozulmasin diye.
 */
public final class HeldVehicle {
    private HeldVehicle() {}

    /** Kucaktaki aracin kaydi (bos/yok = kucak bos). "id" = varlik turu, gerisi aracin kendi kaydi. */
    public static final AttachmentType<CompoundTag> HELD_VEHICLE = AttachmentRegistry.create(VehicleMod.id("held_vehicle"),
            builder -> builder.persistent(CompoundTag.CODEC)
                    .syncWith(ByteBufCodecs.COMPOUND_TAG, AttachmentSyncPredicate.all()));

    /** Istemci -> sunucu: Shift + sag tik havaya (firlat). Bos tikta vanilla paket gitmedigi icin ayri paket gerekir. */
    public record ThrowVehiclePayload() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<ThrowVehiclePayload> TYPE =
                new CustomPacketPayload.Type<>(VehicleMod.id("throw_vehicle"));
        public static final StreamCodec<RegistryFriendlyByteBuf, ThrowVehiclePayload> CODEC =
                StreamCodec.unit(new ThrowVehiclePayload());

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(ThrowVehiclePayload.TYPE, ThrowVehiclePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(ThrowVehiclePayload.TYPE,
                (payload, context) -> context.server().execute(() -> throwVehicle(context.player())));
        UseEntityCallback.EVENT.register(HeldVehicle::onUseEntity);
        UseBlockCallback.EVENT.register(HeldVehicle::onUseBlock);
        UseItemCallback.EVENT.register((player, level, hand) ->
                isHolding(player) ? InteractionResult.FAIL : InteractionResult.PASS);
        ServerLivingEntityEvents.AFTER_DEATH.register((entity, source) -> {
            if (entity instanceof Player player) {
                dropVehicle(player);
            }
        });
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (player.isSpectator() && isHolding(player)) {
                    dropVehicle(player);
                }
            }
        });
    }

    // ---------------------------------------------------------------- veri

    public static boolean isHolding(Player player) {
        CompoundTag tag = player.getAttached(HELD_VEHICLE);
        return tag != null && !tag.isEmpty();
    }

    public static CompoundTag getHeld(Player player) {
        CompoundTag tag = player.getAttached(HELD_VEHICLE);
        return tag != null ? tag : new CompoundTag();
    }

    private static void clearHeld(Player player) {
        player.removeAttached(HELD_VEHICLE);
    }

    /** Kayittan arac olusturur (dunyaya eklemez). Istemci de kucaktaki araci cizmek icin kullanir. */
    public static VehicleEntity createVehicle(Level level, CompoundTag tag) {
        Optional<EntityType<?>> type = tag.getString("id").flatMap(id -> {
            Identifier key = Identifier.tryParse(id);
            return key == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(key);
        });
        if (type.isEmpty()) {
            return null;
        }
        Entity entity = type.get().create(level, EntitySpawnReason.LOAD);
        if (!(entity instanceof VehicleEntity vehicle)) {
            return null;
        }
        vehicle.load(TagValueInput.create(ProblemReporter.DISCARDING, level.registryAccess(), tag));
        return vehicle;
    }

    /** Aracin "held" kaydirmasi (ayar dosyasi display.held), oyuncunun bakis yonune gore dondurulmus. */
    private static Vec3 heldOffset(VehicleEntity vehicle, Player player) {
        double[] h = vehicle.getProperties() != null ? vehicle.getProperties().getHeldOffset() : new double[]{0, 0, 0};
        return new Vec3(h[0], h[1], h[2]).yRot((float) Math.toRadians(-player.getYHeadRot()));
    }

    // ---------------------------------------------------------------- kucaga al

    /** Orijinal CommonEvents#pickUpVehicle (romorka koyma dahil, Tur 4). */
    private static InteractionResult onUseEntity(Player player, Level level, InteractionHand hand, Entity target, net.minecraft.world.phys.EntityHitResult hit) {
        if (player.isSpectator()) {
            return InteractionResult.PASS;
        }
        if (isHolding(player)) {
            // Tur 4 (orijinal CommonEvents#pickUpVehicle): Shift + sag tik ile kucaktaki araci ARAC ROMORKUNA koy
            if (hand == InteractionHand.MAIN_HAND && player.isShiftKeyDown() && !player.isSpectator()
                    && target instanceof com.mrcrayfish.vehicle.entity.trailer.VehicleEntityTrailer trailer
                    && !trailer.isVehicle() && trailer.isAlive()) {
                if (level.isClientSide()) {
                    return InteractionResult.SUCCESS;
                }
                VehicleEntity held = createVehicle(level, getHeld(player));
                if (held != null && held.canMountTrailer()) {
                    held.absSnapTo(trailer.getX(), trailer.getY(), trailer.getZ(), trailer.getYRot(), trailer.getXRot());
                    clearHeld(player);
                    level.addFreshEntity(held);
                    level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0F, 1.0F);
                    held.startRiding(trailer);
                    return InteractionResult.SUCCESS;
                }
            }
            // Kucak doluyken baska varlikla etkilesim yok (araca binme vb.)
            return InteractionResult.FAIL;
        }
        if (hand != InteractionHand.MAIN_HAND || !player.isShiftKeyDown() || !(target instanceof VehicleEntity vehicle)
                || !com.mrcrayfish.vehicle.VehicleConfig.PICK_UP_VEHICLES) {
            return InteractionResult.PASS;
        }
        if (player.getItemInHand(hand).is(ModItems.SPRAY_CAN)) {
            return InteractionResult.PASS; // Shift + sprey = tekerlek boyama (PoweredVehicleEntity)
        }
        if (vehicle instanceof com.mrcrayfish.vehicle.entity.PoweredVehicleEntity powered && powered.hasKeyInside()
                && player.getItemInHand(hand).isEmpty()) {
            return InteractionResult.PASS; // Tur 2: Shift + bos el + kontakta anahtar = anahtari al (PoweredVehicleEntity)
        }
        if (vehicle instanceof com.mrcrayfish.vehicle.entity.vehicle.ShoppingCartEntity cart && cart.isPushed()) {
            return InteractionResult.PASS; // Tur 2: itilen market arabasi kucaga alinmaz
        }
        if (vehicle.isVehicle() || !vehicle.isAlive()) {
            return InteractionResult.PASS;
        }
        if (!level.isClientSide()) {
            Identifier key = EntityType.getKey(vehicle.getType());
            TagValueOutput output = TagValueOutput.createWithContext(ProblemReporter.DISCARDING, level.registryAccess());
            vehicle.saveWithoutId(output);
            CompoundTag tag = output.buildResult();
            tag.putString("id", key.toString());
            player.setAttached(HELD_VEHICLE, tag);
            vehicle.discard();
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.ENTITY_VEHICLE_PICK_UP, SoundSource.PLAYERS, 1.0F, 1.0F);
        }
        return InteractionResult.SUCCESS;
    }

    // ---------------------------------------------------------------- yere / krikoya koy

    /** Orijinal CommonEvents#onPlayerInteract(RightClickBlock). */
    private static InteractionResult onUseBlock(Player player, Level level, InteractionHand hand, BlockHitResult hit) {
        if (!isHolding(player)) {
            return InteractionResult.PASS;
        }
        if (hand != InteractionHand.MAIN_HAND || player.isSpectator() || hit.getType() != HitResult.Type.BLOCK) {
            return InteractionResult.FAIL;
        }
        BlockPos pos = hit.getBlockPos();
        boolean top = hit.getDirection() == Direction.UP;
        boolean jack = top && level.getBlockState(pos).getBlock() instanceof JackBlock;
        if (!jack && !(top && player.isShiftKeyDown())) {
            // Kucak doluyken blok kullanilmaz (orijinal: istemcide FAIL)
            return InteractionResult.FAIL;
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS; // karari sunucu verir
        }
        VehicleEntity vehicle = createVehicle(level, getHeld(player));
        if (vehicle == null) {
            clearHeld(player); // bozuk kayit: kucagi bosalt
            return InteractionResult.FAIL;
        }
        float rotation = (player.getYHeadRot() + 90.0F) % 360.0F;
        if (jack) {
            // Orijinal: krikoya konan arac kriko tarafindan konumlanir. Burada kriko, ustunde duran araci kendisi yakalar
            // (JackBlockEntity); araci krikonun tam ortasina, ustune koymak yeterli.
            vehicle.absSnapTo(pos.getX() + 0.5, pos.getY() + 10.0 / 16.0, pos.getZ() + 0.5, rotation, 0.0F);
        } else {
            Vec3 clicked = hit.getLocation();
            Vec3 offset = heldOffset(vehicle, player);
            vehicle.absSnapTo(clicked.x + offset.x * 0.0625, clicked.y, clicked.z + offset.z * 0.0625, rotation, 0.0F);
            // Arac bir bloga carpiyorsa konmaz (orijinal)
            if (!level.noCollision(vehicle, vehicle.getBoundingBox().inflate(0.0, -0.1, 0.0))) {
                return InteractionResult.FAIL;
            }
        }
        vehicle.setDeltaMovement(Vec3.ZERO);
        vehicle.resetFallDistance();
        clearHeld(player);
        level.addFreshEntity(vehicle);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.PLAYER_ATTACK_STRONG, SoundSource.PLAYERS, 1.0F, 1.0F);
        return InteractionResult.SUCCESS;
    }

    // ---------------------------------------------------------------- firlat / birak

    /** Orijinal MessageThrowVehicle. */
    private static void throwVehicle(ServerPlayer player) {
        if (player == null || !player.isShiftKeyDown() || !isHolding(player)) {
            return;
        }
        Level level = player.level();
        VehicleEntity vehicle = createVehicle(level, getHeld(player));
        clearHeld(player);
        if (vehicle == null) {
            return;
        }
        float rotation = (player.getYHeadRot() + 90.0F) % 360.0F;
        Vec3 offset = heldOffset(vehicle, player);
        Vec3 look = player.getLookAngle();
        vehicle.absSnapTo(player.getX() + offset.x * 0.0625, player.getY() + player.getEyeHeight() + offset.y * 0.0625,
                player.getZ() + offset.z * 0.0625, rotation, 0.0F);
        vehicle.setDeltaMovement(look);
        if (vehicle instanceof com.mrcrayfish.vehicle.entity.PoweredVehicleEntity powered) {
            powered.launch(look);
        }
        vehicle.resetFallDistance();
        level.addFreshEntity(vehicle);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.ENTITY_VEHICLE_PICK_UP, SoundSource.PLAYERS, 1.0F, 1.0F);
    }

    /** Orijinal CommonEvents#dropVehicle: olum / izleyici modu. */
    private static void dropVehicle(Player player) {
        if (!isHolding(player)) {
            return;
        }
        Level level = player.level();
        VehicleEntity vehicle = createVehicle(level, getHeld(player));
        clearHeld(player);
        if (vehicle == null) {
            return;
        }
        float rotation = (player.getYHeadRot() + 90.0F) % 360.0F;
        Vec3 offset = heldOffset(vehicle, player);
        vehicle.absSnapTo(player.getX() + offset.x * 0.0625, player.getY() + player.getEyeHeight() + offset.y * 0.0625,
                player.getZ() + offset.z * 0.0625, rotation, 0.0F);
        level.addFreshEntity(vehicle);
    }
}
