package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import com.mrcrayfish.vehicle.ModItems;
import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.EngineTier;
import com.mrcrayfish.vehicle.entity.EngineType;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleEntity;
import com.mrcrayfish.vehicle.entity.WheelType;
import com.mrcrayfish.vehicle.item.EngineItem;
import com.mrcrayfish.vehicle.item.WheelItem;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Arac sandigi blok varligi (orijinal VehicleCrateTileEntity). Acildiktan sonra zamanlayici tick basina 5 artar:
 * 90/110/130/150'de panel sesi, 150'de patlama sesi + efekti (istemci), 250'yi gecince arac cikar ve sandik kaybolur (sunucu).
 */
public class VehicleCrateBlockEntity extends BlockEntity {
    private String vehicle = "";
    private int color = VehicleEntity.DEFAULT_COLOR;
    private String engine = "";
    private String wheel = "";
    private int wheelColor = -1;
    private boolean creative;
    private Entity clientEntity; // sadece istemci: cizim icin sahte arac (orijinal VehicleCrateTileEntity#entity)
    private String opener = "";
    private int timer;

    public VehicleCrateBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.VEHICLE_CRATE_BLOCK_ENTITY, pos, state);
    }

    public boolean hasVehicle() {
        return !this.vehicle.isEmpty() && BuiltInRegistries.ENTITY_TYPE.getOptional(VehicleMod.id(this.vehicle)).isPresent();
    }

    public Component getVehicleName() {
        return BuiltInRegistries.ENTITY_TYPE.getOptional(VehicleMod.id(this.vehicle))
                .map(EntityType::getDescription).orElse(Component.translatable("vehicle.status.crate_empty"));
    }

    public int getTimer() {
        return this.timer;
    }

    public String getVehicleId() {
        return this.vehicle;
    }

    /**
     * Istemci: sandigin icinde cizilecek arac (orijinal: acilista bir kez olusturulur, renk + motor + tekerlek verilir).
     * Dunyaya EKLENMEZ. Sandik acilmadan ya da arac yoksa null.
     */
    public Entity getClientEntity() {
        if (this.clientEntity == null && this.level != null && this.level.isClientSide() && this.hasVehicle()) {
            Entity entity = this.buildEntity(this.level);
            if (entity != null) {
                // Dunyaya eklenmeyen sahte aracin numarasi yok; cizici numara istiyor (HeldVehicleClient ile ayni cozum)
                entity.setId(-5000 - (this.worldPosition.hashCode() & 0xFFFFF));
                entity.setPos(this.worldPosition.getX() + 0.5, this.worldPosition.getY(), this.worldPosition.getZ() + 0.5);
                this.clientEntity = entity;
            }
        }
        return this.clientEntity;
    }

    public void setOpener(UUID uuid) {
        this.opener = uuid.toString();
        this.setChanged();
    }

    void readFromItem(CompoundTag tag) {
        this.vehicle = tag.getStringOr("Vehicle", "");
        this.color = tag.getIntOr("Color", VehicleEntity.DEFAULT_COLOR);
        this.engine = tag.getStringOr("Engine", "");
        this.wheel = tag.getStringOr("Wheel", "");
        this.wheelColor = tag.getIntOr("WheelColor", -1);
        this.creative = tag.getBooleanOr("Creative", false);
        this.setChanged();
    }

    ItemStack toItem() {
        ItemStack engineStack = this.engine.isEmpty() ? ItemStack.EMPTY : new ItemStack(item(this.engine));
        ItemStack wheelStack = this.wheel.isEmpty() ? ItemStack.EMPTY : new ItemStack(item(this.wheel));
        if (!wheelStack.isEmpty() && this.wheelColor >= 0) {
            wheelStack.set(net.minecraft.core.component.DataComponents.DYED_COLOR,
                    new net.minecraft.world.item.component.DyedItemColor(this.wheelColor));
        }
        return VehicleCrateBlock.create(this.vehicle, this.color, engineStack, wheelStack, this.creative);
    }

    private static Item item(String id) {
        return BuiltInRegistries.ITEM.getValue(Identifier.parse(id));
    }

    public static void tick(Level level, BlockPos pos, BlockState state, VehicleCrateBlockEntity crate) {
        if (!state.getValue(VehicleCrateBlock.OPENED)) {
            return;
        }
        crate.timer += 5;
        if (level.isClientSide()) {
            if (crate.timer == 5) {
                level.playLocalSound(pos, SoundEvents.ITEM_BREAK.value(), SoundSource.BLOCKS, 1.0F, 0.5F, false);
            }
            if (crate.timer == 90 || crate.timer == 110 || crate.timer == 130 || crate.timer == 150) {
                float pitch = 0.9F + 0.2F * level.getRandom().nextFloat();
                level.playLocalSound(pos, ModSounds.BLOCK_VEHICLE_CRATE_PANEL_LAND, SoundSource.BLOCKS, 1.0F, pitch, false);
            }
            if (crate.timer == 150) {
                level.playLocalSound(pos, SoundEvents.GENERIC_EXPLODE.value(), SoundSource.BLOCKS, 1.0F, 1.0F, false);
                level.addParticle(ParticleTypes.EXPLOSION_EMITTER, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, 0, 0, 0);
            }
            return;
        }
        if (crate.timer > 250) {
            crate.spawnVehicle(level, pos, state);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
        }
    }

    private void spawnVehicle(Level level, BlockPos pos, BlockState state) {
        Entity entity = this.buildEntity(level);
        if (entity == null) {
            return;
        }
        if (entity instanceof PoweredVehicleEntity powered && !this.opener.isEmpty()) {
            try {
                powered.setOwner(UUID.fromString(this.opener));
            } catch (IllegalArgumentException ignored) {
                // gecersiz kayit
            }
        }
        // Orijinal: yon = sandigin yonu * 90 + 180 (on yuz sandigi koyan oyuncuya bakar)
        float yaw = state.getValue(VehicleCrateBlock.FACING).get2DDataValue() * 90F + 180F;
        entity.snapTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, yaw, 0F);
        entity.setYHeadRot(yaw);
        level.addFreshEntity(entity);
    }

    /** Arac nesnesi: renk, motor, tekerlek (sunucuda gercek arac, istemcide sandik ici cizim araci). Sahip ve konum burada verilmez. */
    private Entity buildEntity(Level level) {
        EntityType<?> type = BuiltInRegistries.ENTITY_TYPE.getOptional(VehicleMod.id(this.vehicle)).orElse(null);
        if (type == null) {
            return null;
        }
        Entity entity = type.create(level, EntitySpawnReason.LOAD);
        if (entity == null) {
            return null;
        }
        if (entity instanceof VehicleEntity vehicleEntity) {
            vehicleEntity.setColor(this.color);
        }
        if (entity instanceof PoweredVehicleEntity powered) {
            EngineTier tier = null;
            WheelType wheels = null;
            if (!this.engine.isEmpty() && item(this.engine) instanceof EngineItem engineItem
                    && engineItem.getEngineTier() instanceof EngineTier t) {
                tier = t;
            } else if (this.creative && powered.getEngineTypeForCrafting() != EngineType.NONE) {
                tier = EngineTier.IRON; // orijinal: yaratici sandik = demir motor
            }
            if (!this.wheel.isEmpty() && item(this.wheel) instanceof WheelItem wheelItem && wheelItem.getWheelType() instanceof WheelType w) {
                wheels = w;
            } else if (this.creative) {
                wheels = WheelType.STANDARD; // orijinal: yaratici sandik = standart tekerlek
            }
            if (!powered.canChangeWheelsPublic()) {
                wheels = null;
            }
            powered.installParts(tier, wheels, this.wheelColor);
        }
        return entity;
    }
    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.vehicle = input.getStringOr("Vehicle", "");
        this.color = input.getIntOr("Color", VehicleEntity.DEFAULT_COLOR);
        this.engine = input.getStringOr("Engine", "");
        this.wheel = input.getStringOr("Wheel", "");
        this.wheelColor = input.getIntOr("WheelColor", -1);
        this.creative = input.getBooleanOr("Creative", false);
        this.opener = input.getStringOr("Opener", "");
        this.timer = input.getIntOr("Timer", 0);
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putString("Vehicle", this.vehicle);
        output.putInt("Color", this.color);
        output.putString("Engine", this.engine);
        output.putString("Wheel", this.wheel);
        output.putInt("WheelColor", this.wheelColor);
        output.putBoolean("Creative", this.creative);
        output.putString("Opener", this.opener);
        output.putInt("Timer", this.timer);
    }

    // Istemci de arac adini gostersin diye (sag tik mesaji sunucuda, ama ileride cizici icin) veriyi senkronla
    @Override
    public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() {
        return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(net.minecraft.core.HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
    }
}
