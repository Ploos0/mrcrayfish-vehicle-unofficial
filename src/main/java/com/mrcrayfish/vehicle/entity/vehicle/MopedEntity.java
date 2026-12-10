package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.ModItems;
import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.inventory.TrailerStorageMenu;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.level.Level;

/**
 * Moped (motosiklet), ADIM 16. Orijinal: MopedEntity -> MotorcycleEntity -> LandVehicleEntity.
 * Ayar dosyasi moped.json (kucuk motor, boyanabilir). Orijinal siniftan: maxSpeed 12, donus hassasiyeti 5, en cok donus 45, yakit 12000, tuketim 0.225,
 * motor sesi moped, perde 0.5-1.2.
 * ADIM 49: orijinal arka sandik (IAttachableChest): arka bolgeye sandikla sag tik = takilir (sandik harcanir), sandiga sag tik = 27 yuvalik depo,
 * Ingiliz anahtariyla sandiga sag tik = sandigi icindekilerle yere dusurur. Sapma: parca bazli tiklama yok (arka bolge kutusu), kapak animasyonu yok.
 */
public class MopedEntity extends LandVehicleEntity {
    private static final EntityDataAccessor<Boolean> CHEST = SynchedEntityData.defineId(MopedEntity.class, EntityDataSerializers.BOOLEAN);

    private final SimpleContainer inventory = new SimpleContainer(27) {
        @Override
        public boolean stillValid(Player player) {
            return !MopedEntity.this.isRemoved() && MopedEntity.this.distanceToSqr(player) < 64.0;
        }
    };

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(CHEST, false);
    }

    public boolean hasChest() {
        return this.entityData.get(CHEST);
    }

    /** Arka sandik bolgesi (aracin yerel ekseni, blok): aracin arka yarisi. */
    private boolean isChestArea(Vec3 location) {
        double yaw = Math.toRadians(this.getYRot());
        double localZ = location.x * -Math.sin(yaw) + location.z * Math.cos(yaw);
        double localX = location.x * Math.cos(yaw) + location.z * Math.sin(yaw);
        // Arac kutusu 1x1x1 oldugu icin (tiklama sadece kutunun icine dusebilir) arka yari tamamen sandik bolgesi: eskisi kutunun disina tasiyordu
        return localZ < -0.05 && Math.abs(localX) <= 0.6 && location.y > 0.1;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (hand == InteractionHand.MAIN_HAND && !player.isShiftKeyDown() && this.isChestArea(location)) {
            ItemStack held = player.getItemInHand(hand);
            if (!this.hasChest() && held.is(Items.CHEST)) {
                if (!this.level().isClientSide()) {
                    this.entityData.set(CHEST, true);
                    if (!player.isCreative()) {
                        held.shrink(1);
                    }
                    this.level().playSound(null, this.getX(), this.getY(), this.getZ(), net.minecraft.world.level.block.SoundType.WOOD.getPlaceSound(), SoundSource.BLOCKS, 1.0F, 1.0F);
                }
                return InteractionResult.SUCCESS;
            }
            if (this.hasChest()) {
                if (!this.level().isClientSide() && player instanceof ServerPlayer sp) {
                    if (held.is(ModItems.WRENCH)) {
                        this.removeChest();
                    } else {
                        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CHEST_OPEN, SoundSource.NEUTRAL, 0.5F, 0.9F);
                        sp.openMenu(new SimpleMenuProvider(
                                (id, playerInventory, p) -> new TrailerStorageMenu(id, playerInventory, this.inventory, s -> true),
                                this.getDisplayName()));
                    }
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.interact(player, hand, location);
    }

    /** Orijinal removeChest: icindekiler ve sandik yere duser. */
    private void removeChest() {
        double yaw = Math.toRadians(this.getYRot());
        double x = this.getX() + Math.sin(yaw) * 0.75;
        double z = this.getZ() - Math.cos(yaw) * 0.75;
        Containers.dropContents(this.level(), net.minecraft.core.BlockPos.containing(x, this.getY() + 1.0, z), this.inventory);
        this.entityData.set(CHEST, false);
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.ITEM_BREAK.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
        this.level().addFreshEntity(new ItemEntity(this.level(), x, this.getY() + 1.0, z, new ItemStack(Items.CHEST)));
    }

    @Override
    protected void onVehicleDestroyed(ServerLevel level, Entity attacker) {
        super.onVehicleDestroyed(level, attacker);
        if (this.hasChest()) {
            Containers.dropContents(level, this, this.inventory);
        }
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(CHEST, input.getBooleanOr("Chest", false));
        int slot = 0;
        for (ItemStack stack : input.listOrEmpty("Inventory", ItemStack.OPTIONAL_CODEC)) {
            if (slot < this.inventory.getContainerSize()) {
                this.inventory.setItem(slot++, stack);
            }
        }
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putBoolean("Chest", this.hasChest());
        if (this.hasChest()) {
            ValueOutput.TypedOutputList<ItemStack> list = output.list("Inventory", ItemStack.OPTIONAL_CODEC);
            for (int i = 0; i < this.inventory.getContainerSize(); i++) {
                list.add(this.inventory.getItem(i));
            }
        }
    }

    public MopedEntity(EntityType<? extends MopedEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("moped"));
        this.setMaxSpeed(12F);
        this.setTurnSensitivity(5);
        this.setMaxTurnAngle(45);
        this.setFuelConsumption(0.225F);
    }

    @Override
    public float getFuelCapacity() {
        return 12000F;
    }

    /** Tur 2: sahlanma (orijinal canWheelie; hiz pedinde on tekerlek kalkar). */
    @Override
    public boolean canWheelie() {
        return true;
    }
}
