package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import com.mrcrayfish.vehicle.common.FluidNetworkHandler;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Sivi borusu blok varligi (orijinal PipeTileEntity): hangi yonlerdeki baglantilar kapatildi (Wrench ile) ve bu boruyu
 * kullanan pompalarin konumlari. Boru sivi saklamaz.
 */
public class PipeBlockEntity extends BlockEntity {
    private final Set<BlockPos> pumps = new HashSet<>();
    protected final boolean[] disabledConnections = new boolean[Direction.values().length];

    public PipeBlockEntity(BlockPos pos, BlockState state) {
        this(ModBlocks.FLUID_PIPE_BLOCK_ENTITY, pos, state);
    }

    protected PipeBlockEntity(BlockEntityType<?> type, BlockPos pos, BlockState state) {
        super(type, pos, state);
    }

    public void addPump(BlockPos pos) {
        this.pumps.add(pos);
    }

    public void removePump(BlockPos pos) {
        this.pumps.remove(pos);
    }

    public Set<BlockPos> getPumps() {
        return this.pumps;
    }

    public boolean[] getDisabledConnections() {
        return this.disabledConnections;
    }

    public void setConnectionState(Direction direction, boolean state) {
        this.disabledConnections[direction.get3DDataValue()] = state;
        this.setChanged();
        this.syncToClient();
    }

    public boolean isConnectionDisabled(Direction direction) {
        return this.disabledConnections[direction.get3DDataValue()];
    }

    protected void syncToClient() {
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        int[] connections = input.getIntArray("DisabledConnections").orElse(new int[0]);
        for (int i = 0; i < this.disabledConnections.length; i++) {
            this.disabledConnections[i] = i < connections.length && connections[i] == 1;
        }
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        int[] connections = new int[this.disabledConnections.length];
        for (int i = 0; i < connections.length; i++) {
            connections[i] = this.disabledConnections[i] ? 1 : 0;
        }
        output.putIntArray("DisabledConnections", connections);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        return this.saveCustomOnly(registries);
    }

    /** Orijinal onRemove: bu boruyu kullanan pompalarin agi yeniden kurulsun. */
    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        super.preRemoveSideEffects(pos, state);
        if (this.level != null && !this.level.isClientSide()) {
            FluidNetworkHandler.invalidatePumps(this.level, this);
        }
    }
}
