package com.mrcrayfish.vehicle.entity;

import com.mrcrayfish.vehicle.common.VehiclePackets;
import com.mrcrayfish.vehicle.inventory.TrailerStorageMenu;
import java.util.ArrayList;
import java.util.List;
import net.fabricmc.fabric.api.networking.v1.PlayerLookup;
import net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking;
import net.minecraft.network.chat.Component;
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
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Esya depolayan romorkun ortak tabani (orijinal IStorage + StorageInventory, 27 yuva). Depo, ekici, gubreleyici bunu kullanir.
 * Cizim icin envanter istemciye periyodik gonderilir (orijinal Config.trailerInventorySyncCooldown = 20 tick).
 */
public abstract class InventoryTrailerEntity extends TrailerEntity {
    private static final int SYNC_COOLDOWN = com.mrcrayfish.vehicle.VehicleConfig.TRAILER_INVENTORY_SYNC_COOLDOWN;

    private final SimpleContainer inventory = new SimpleContainer(27) {
        @Override
        public boolean stillValid(Player player) {
            return !InventoryTrailerEntity.this.isRemoved() && InventoryTrailerEntity.this.distanceToSqr(player) < 64.0;
        }

        @Override
        public boolean canPlaceItem(int slot, ItemStack stack) {
            return InventoryTrailerEntity.this.isStorageItem(stack);
        }
    };
    private int inventoryTimer;

    protected InventoryTrailerEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    public SimpleContainer getInventory() {
        return this.inventory;
    }

    /** Orijinal IStorage#isStorageItem: bu yuvaya konabilir mi. */
    public boolean isStorageItem(ItemStack stack) {
        return true;
    }

    /** Depoyu oyuncuya ac (sadece sunucu). */
    public void openStorage(ServerPlayer player) {
        this.playOpenSound();
        player.openMenu(new SimpleMenuProvider(
                (id, playerInventory, p) -> new TrailerStorageMenu(id, playerInventory, this.inventory, this::isStorageItem),
                this.getDisplayName()));
    }

    /** Istemci: sunucudan gelen envanter kopyasi (cizim icin). */
    public void setClientItems(List<ItemStack> items) {
        for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            this.inventory.setItem(i, i < items.size() ? items.get(i) : ItemStack.EMPTY);
        }
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        return super.interact(player, hand, location);
    }

    @Override
    public void tick() {
        super.tick();
        if (!this.level().isClientSide() && ++this.inventoryTimer >= SYNC_COOLDOWN) {
            this.inventoryTimer = 0;
            List<ItemStack> items = new ArrayList<>(this.inventory.getContainerSize());
            for (int i = 0; i < this.inventory.getContainerSize(); i++) {
                items.add(this.inventory.getItem(i).copy());
            }
            VehiclePackets.TrailerInventoryPayload payload = new VehiclePackets.TrailerInventoryPayload(this.getId(), items);
            for (ServerPlayer tracking : PlayerLookup.tracking(this)) {
                ServerPlayNetworking.send(tracking, payload);
            }
        }
    }

    /** Orijinal onVehicleDestroyed: icindekiler yere dusar. */
    @Override
    protected void onVehicleDestroyed(ServerLevel level, Entity attacker) {
        super.onVehicleDestroyed(level, attacker);
        Containers.dropContents(level, this, this.inventory);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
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
        net.minecraft.world.level.storage.ValueOutput.TypedOutputList<ItemStack> list = output.list("Inventory", ItemStack.OPTIONAL_CODEC);
        for (int i = 0; i < this.inventory.getContainerSize(); i++) {
            list.add(this.inventory.getItem(i));
        }
    }

    protected void playOpenSound() {
        this.level().playSound(null, this.getX(), this.getY(), this.getZ(), SoundEvents.CHEST_OPEN, SoundSource.NEUTRAL, 0.5F, 0.9F);
    }

    @Override
    public Component getDisplayName() {
        return super.getDisplayName();
    }
}
