package com.mrcrayfish.vehicle.common;

import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleEntity;
import net.fabricmc.fabric.api.networking.v1.PayloadTypeRegistry;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerPlayer;

/**
 * Tur 1: istemci -> sunucu paketleri. Orijinal: MessageHorn, MessageCycleSeats.
 */
public final class VehiclePackets {
    private VehiclePackets() {}

    /** Orijinal MessageDrift yerine: surucunun istemcisi drift ek acisini (derece) bildirir; sunucu herkese esitler. */
    public record DriftPayload(float additionalYaw) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<DriftPayload> TYPE =
                new CustomPacketPayload.Type<>(VehicleMod.id("drift"));
        public static final StreamCodec<RegistryFriendlyByteBuf, DriftPayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.FLOAT, DriftPayload::additionalYaw, DriftPayload::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Ucak: surucunun donus acisi (baska oyuncular yana yatisi gorsun). */
    public record PlaneTurnPayload(float turnAngle) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<PlaneTurnPayload> TYPE =
                new CustomPacketPayload.Type<>(VehicleMod.id("plane_turn"));
        public static final StreamCodec<RegistryFriendlyByteBuf, PlaneTurnPayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.FLOAT, PlaneTurnPayload::turnAngle, PlaneTurnPayload::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Orijinal MessageHorn: surucu kornaya basiyor mu. */
    public record HornPayload(boolean horn) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<HornPayload> TYPE =
                new CustomPacketPayload.Type<>(VehicleMod.id("horn"));
        public static final StreamCodec<RegistryFriendlyByteBuf, HornPayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.BOOL, HornPayload::horn, HornPayload::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Orijinal MessageCycleSeats: bir sonraki bos koltuga gec. */
    public record CycleSeatsPayload() implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<CycleSeatsPayload> TYPE =
                new CustomPacketPayload.Type<>(VehicleMod.id("cycle_seats"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CycleSeatsPayload> CODEC =
                StreamCodec.unit(new CycleSeatsPayload());

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Orijinal MessageFuelVehicle: depo kapagina nisan alip sag tik basili (her 2 tikte bir); hand = bidonun eli (0 ana, 1 yan). */
    public record FuelVehiclePayload(int entityId, int hand) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<FuelVehiclePayload> TYPE =
                new CustomPacketPayload.Type<>(VehicleMod.id("fuel_vehicle"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FuelVehiclePayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.INT, FuelVehiclePayload::entityId, ByteBufCodecs.INT, FuelVehiclePayload::hand, FuelVehiclePayload::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** YENI OZELLIK: depo kapagina sag tik (kapagi cikar / geri tak); hand = kapagi tutan el. */
    public record FuelPortUsePayload(int entityId, int hand) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<FuelPortUsePayload> TYPE =
                new CustomPacketPayload.Type<>(VehicleMod.id("fuel_port_use"));
        public static final StreamCodec<RegistryFriendlyByteBuf, FuelPortUsePayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.INT, FuelPortUsePayload::entityId, ByteBufCodecs.INT, FuelPortUsePayload::hand, FuelPortUsePayload::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Tur 3, orijinal MessageCraftVehicle: is tezgahinda arac yap. */
    public record CraftVehiclePayload(String vehicle, net.minecraft.core.BlockPos pos) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<CraftVehiclePayload> TYPE =
                new CustomPacketPayload.Type<>(VehicleMod.id("craft_vehicle"));
        public static final StreamCodec<RegistryFriendlyByteBuf, CraftVehiclePayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.STRING_UTF8, CraftVehiclePayload::vehicle,
                        net.minecraft.core.BlockPos.STREAM_CODEC, CraftVehiclePayload::pos, CraftVehiclePayload::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /**
     * Orijinal MessageCraftVehicle#handle (ayni sira ve kurallar): oyuncunun acik menusu bu tezgahin menusu olmali; arac ve tarif olmali;
     * malzemeler envanterde olmali (yaratici modda da, orijinalde bedava yapim YOK); motorlu aracta tezgahin motor yuvasinda
     * dogru turde motor, tekerlegi degisebilen aracta tekerlek yuvasinda tekerlek olmali. Sonra malzemeler harcanir,
     * boya/motor/tekerlek yuvalari bosalir ve arac SANDIGI tezgahin ustune birakilir.
     */
    private static void onCraft(ServerPlayer player, CraftVehiclePayload payload) {
        if (player == null) {
            return;
        }
        net.minecraft.world.level.Level level = player.level();
        if (!(player.containerMenu instanceof com.mrcrayfish.vehicle.inventory.WorkstationMenu menu)) {
            return;
        }
        net.minecraft.core.BlockPos pos = payload.pos();
        if (!menu.getPos().equals(pos)) {
            return;
        }
        WorkstationRecipes.Recipe recipe = WorkstationRecipes.get(payload.vehicle());
        if (recipe == null || recipe.entityType().isEmpty() || !recipe.hasMaterials(player)) {
            return;
        }
        net.minecraft.world.entity.Entity probe = recipe.entityType().get().create(level, net.minecraft.world.entity.EntitySpawnReason.LOAD);
        if (!(probe instanceof VehicleEntity vehicle)) {
            return;
        }
        net.minecraft.world.Container bench = menu.getWorkstation();
        com.mrcrayfish.vehicle.entity.EngineType engineType = com.mrcrayfish.vehicle.entity.EngineType.NONE;
        boolean needsWheels = false;
        if (vehicle instanceof PoweredVehicleEntity powered) {
            engineType = powered.getEngineTypeForCrafting();
            // FARK (orijinalde market arabasi hic yapilamiyordu: motor yuvasi bos diye sunucu reddediyordu, ekran ise motor istemiyordu):
            // motor sadece aracin motor turu NONE degilse sart (ekranin kuraliyla ayni).
            if (engineType != com.mrcrayfish.vehicle.entity.EngineType.NONE) {
                net.minecraft.world.item.ItemStack benchEngine = bench.getItem(1);
                if (benchEngine.isEmpty() || !(benchEngine.getItem() instanceof com.mrcrayfish.vehicle.item.EngineItem engineItem)
                        || engineType != engineItem.getEngineType()) {
                    return;
                }
            }
            if (powered.canChangeWheelsPublic()) {
                needsWheels = true;
                if (!(bench.getItem(2).getItem() instanceof com.mrcrayfish.vehicle.item.WheelItem)) {
                    return;
                }
            }
        }

        // Dogrulama bitti: geri alinamaz islemler
        recipe.consumeMaterials(player);

        // Boyaya gore renk (orijinal: DYE_TO_COLOR[0] = beyaz = varsayilan renk)
        int color = VehicleEntity.DEFAULT_COLOR;
        if (vehicle.canBeColored()) {
            net.minecraft.world.item.ItemStack dye = bench.getItem(0);
            if (dye.getItem() instanceof net.minecraft.world.item.DyeItem) {
                net.minecraft.world.item.DyeColor dyeColor = dye.get(net.minecraft.core.component.DataComponents.DYE);
                if (dyeColor != null) {
                    color = dyeColor.getTextureDiffuseColor() & 0xFFFFFF;
                    bench.setItem(0, net.minecraft.world.item.ItemStack.EMPTY);
                }
            }
        }

        net.minecraft.world.item.ItemStack engine = net.minecraft.world.item.ItemStack.EMPTY;
        if (engineType != com.mrcrayfish.vehicle.entity.EngineType.NONE) {
            net.minecraft.world.item.ItemStack benchEngine = bench.getItem(1);
            if (benchEngine.getItem() instanceof com.mrcrayfish.vehicle.item.EngineItem) {
                engine = benchEngine.copy();
                bench.setItem(1, net.minecraft.world.item.ItemStack.EMPTY);
            }
        }

        net.minecraft.world.item.ItemStack wheel = net.minecraft.world.item.ItemStack.EMPTY;
        if (needsWheels) {
            net.minecraft.world.item.ItemStack benchWheel = bench.getItem(2);
            if (benchWheel.getItem() instanceof com.mrcrayfish.vehicle.item.WheelItem) {
                wheel = benchWheel.copy();
                bench.setItem(2, net.minecraft.world.item.ItemStack.EMPTY);
            }
        }

        net.minecraft.world.item.ItemStack crate = com.mrcrayfish.vehicle.block.VehicleCrateBlock.create(
                payload.vehicle(), color, engine, wheel, false);
        level.addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level, pos.getX() + 0.5, pos.getY() + 1.125, pos.getZ() + 0.5, crate));
        menu.broadcastChanges();
    }

    // ---------------------------------------------------------------- romork (Tur 4)

    /** Orijinal MessageHitchTrailer: Sol Ctrl. hitch=true: yakindaki romorku bagla, false: ayir. */
    public record HitchTrailerPayload(boolean hitch) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<HitchTrailerPayload> TYPE =
                new CustomPacketPayload.Type<>(VehicleMod.id("hitch_trailer"));
        public static final StreamCodec<RegistryFriendlyByteBuf, HitchTrailerPayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.BOOL, HitchTrailerPayload::hitch, HitchTrailerPayload::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Orijinal MessageAttachTrailer + MessageOpenStorage: part 0 = cekme dili (romork oyuncuya baglanir), 1 = depo kutusu (depo acilir). */
    public record TrailerUsePayload(int entityId, int part) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<TrailerUsePayload> TYPE =
                new CustomPacketPayload.Type<>(VehicleMod.id("trailer_use"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TrailerUsePayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.INT, TrailerUsePayload::entityId, ByteBufCodecs.INT, TrailerUsePayload::part, TrailerUsePayload::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Orijinal MessageSyncInventory: romorkun envanteri (cizim icin) sunucudan istemciye. */
    public record TrailerInventoryPayload(int entityId, java.util.List<net.minecraft.world.item.ItemStack> items) implements CustomPacketPayload {
        public static final CustomPacketPayload.Type<TrailerInventoryPayload> TYPE =
                new CustomPacketPayload.Type<>(VehicleMod.id("trailer_inventory"));
        public static final StreamCodec<RegistryFriendlyByteBuf, TrailerInventoryPayload> CODEC =
                StreamCodec.composite(ByteBufCodecs.INT, TrailerInventoryPayload::entityId,
                        net.minecraft.world.item.ItemStack.OPTIONAL_LIST_STREAM_CODEC, TrailerInventoryPayload::items, TrailerInventoryPayload::new);

        @Override
        public CustomPacketPayload.Type<? extends CustomPacketPayload> type() {
            return TYPE;
        }
    }

    /** Orijinal MessageHitchTrailer#handle (ayni kurallar ve sesler). */
    private static void onHitch(ServerPlayer player, boolean hitch) {
        if (player == null || !(player.getVehicle() instanceof VehicleEntity vehicle) || !vehicle.canTowTrailer()) {
            return;
        }
        if (!hitch) {
            if (vehicle.getTrailer() != null) {
                vehicle.setTrailer(null);
                player.level().playSound(null, vehicle.blockPosition(), net.minecraft.sounds.SoundEvents.ITEM_BREAK.value(),
                        net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.0F);
            }
            return;
        }
        net.minecraft.world.phys.Vec3 bar = vehicle.getTowBarWorldPos();
        net.minecraft.world.phys.AABB towBarBox = new net.minecraft.world.phys.AABB(bar, bar).inflate(0.25);
        for (com.mrcrayfish.vehicle.entity.TrailerEntity trailer : player.level().getEntitiesOfClass(
                com.mrcrayfish.vehicle.entity.TrailerEntity.class, vehicle.getBoundingBox().inflate(5), t -> t.getPullingEntity() == null)) {
            if (trailer == vehicle || trailer.getPullingEntity() != null) {
                continue;
            }
            net.minecraft.world.phys.Vec3 hitchVec = new net.minecraft.world.phys.Vec3(0, 0, -trailer.getHitchOffset() / 16.0)
                    .yRot((float) Math.toRadians(-trailer.getYRot()));
            net.minecraft.world.phys.Vec3 trailerVec = trailer.position().add(hitchVec);
            net.minecraft.world.phys.AABB hitchBox = new net.minecraft.world.phys.AABB(trailerVec, trailerVec).inflate(0.25);
            if (towBarBox.intersects(hitchBox)) {
                vehicle.setTrailer(trailer);
                player.level().playSound(null, vehicle.blockPosition(), net.minecraft.sounds.SoundEvents.ANVIL_PLACE,
                        net.minecraft.sounds.SoundSource.PLAYERS, 1.0F, 1.5F);
                return;
            }
        }
    }

    /** Romork dilini ya da deposunu sag tiklama (sunucu: mesafe kontrolu). */
    private static void onTrailerUse(ServerPlayer player, TrailerUsePayload payload) {
        if (player == null || !(player.level().getEntity(payload.entityId()) instanceof com.mrcrayfish.vehicle.entity.TrailerEntity trailer)
                || trailer.isRemoved() || trailer.distanceTo(player) > 8.0F || player.isSpectator()) {
            return;
        }
        if (payload.part() == 0) {
            if (player.getVehicle() == null) {
                trailer.setPullingEntity(player);
            }
        } else if (payload.part() == 1 && trailer instanceof com.mrcrayfish.vehicle.entity.InventoryTrailerEntity storage) {
            storage.openStorage(player);
        }
    }

    public static void init() {
        PayloadTypeRegistry.serverboundPlay().register(HitchTrailerPayload.TYPE, HitchTrailerPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(HitchTrailerPayload.TYPE,
                (payload, context) -> context.server().execute(() -> onHitch(context.player(), payload.hitch())));
        PayloadTypeRegistry.serverboundPlay().register(TrailerUsePayload.TYPE, TrailerUsePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(TrailerUsePayload.TYPE,
                (payload, context) -> context.server().execute(() -> onTrailerUse(context.player(), payload)));
        PayloadTypeRegistry.clientboundPlay().register(TrailerInventoryPayload.TYPE, TrailerInventoryPayload.CODEC);
        PayloadTypeRegistry.serverboundPlay().register(CraftVehiclePayload.TYPE, CraftVehiclePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CraftVehiclePayload.TYPE,
                (payload, context) -> context.server().execute(() -> onCraft(context.player(), payload)));
        PayloadTypeRegistry.serverboundPlay().register(FuelVehiclePayload.TYPE, FuelVehiclePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(FuelVehiclePayload.TYPE,
                (payload, context) -> context.server().execute(() -> {
                    ServerPlayer player = context.player();
                    if (player != null && player.level().getEntity(payload.entityId()) instanceof PoweredVehicleEntity vehicle) {
                        vehicle.fuelVehicle(player, payload.hand() == 1 ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND);
                    }
                }));
        PayloadTypeRegistry.serverboundPlay().register(FuelPortUsePayload.TYPE, FuelPortUsePayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(FuelPortUsePayload.TYPE,
                (payload, context) -> context.server().execute(() -> {
                    ServerPlayer player = context.player();
                    if (player != null && player.level().getEntity(payload.entityId()) instanceof PoweredVehicleEntity vehicle) {
                        vehicle.fuelPortUse(player, payload.hand() == 1 ? net.minecraft.world.InteractionHand.OFF_HAND : net.minecraft.world.InteractionHand.MAIN_HAND);
                    }
                }));
        PayloadTypeRegistry.serverboundPlay().register(CycleSeatsPayload.TYPE, CycleSeatsPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(CycleSeatsPayload.TYPE,
                (payload, context) -> context.server().execute(() -> {
                    ServerPlayer player = context.player();
                    if (player != null && player.getVehicle() instanceof VehicleEntity vehicle) {
                        vehicle.cycleSeat(player);
                    }
                }));
        PayloadTypeRegistry.serverboundPlay().register(PlaneTurnPayload.TYPE, PlaneTurnPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(PlaneTurnPayload.TYPE, (payload, context) -> context.server().execute(() -> {
            if (context.player() != null && context.player().getVehicle() instanceof com.mrcrayfish.vehicle.entity.PlaneEntity plane
                    && plane.getControllingPassenger() == context.player()) {
                plane.setSyncedTurn(payload.turnAngle());
            }
        }));
        PayloadTypeRegistry.serverboundPlay().register(DriftPayload.TYPE, DriftPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(DriftPayload.TYPE, (payload, context) -> context.server().execute(() -> {
            if (context.player() != null && context.player().getVehicle() instanceof com.mrcrayfish.vehicle.entity.LandVehicleEntity land
                    && land.getControllingPassenger() == context.player()) {
                land.setSyncedAdditionalYaw(payload.additionalYaw());
            }
        }));
        PayloadTypeRegistry.serverboundPlay().register(HornPayload.TYPE, HornPayload.CODEC);
        ServerPlayNetworking.registerGlobalReceiver(HornPayload.TYPE,
                (payload, context) -> context.server().execute(() -> onHorn(context.player(), payload.horn())));
    }

    /** Orijinal MessageHorn#handle: sadece aracin SURUCUSU korna calabilir. */
    private static void onHorn(ServerPlayer player, boolean horn) {
        if (player != null && player.getVehicle() instanceof PoweredVehicleEntity vehicle
                && vehicle.getControllingPassenger() == player) {
            vehicle.setHorn(horn);
        }
    }
}
