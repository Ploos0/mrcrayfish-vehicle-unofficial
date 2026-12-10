package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import com.mrcrayfish.vehicle.common.FluidNetworkHandler;
import com.mrcrayfish.vehicle.fluid.FluidAccess;
import com.mrcrayfish.vehicle.fluid.FluidHandler;
import java.lang.ref.WeakReference;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Iterator;
import java.util.List;
import java.util.Map;
import java.util.Queue;
import java.util.Set;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;

/**
 * Sivi pompasi blok varligi (orijinal PumpTileEntity). Pompanin ARKASINDAKI depodan, boru agindaki ve yanindaki depolara
 * sivi tasir (tick basina en cok 50 mB, depolara esit bolunerek). Guc modu: hep acik / sinyal varken / sinyal yokken.
 */
public class PumpBlockEntity extends PipeBlockEntity {
    /** Orijinal Config pumpTransferAmount. */
    public static final int TRANSFER_PER_TICK = com.mrcrayfish.vehicle.VehicleConfig.PUMP_TRANSFER_AMOUNT;

    private record Target(BlockPos pos, Direction side) {}

    private static final class PipeNode {
        private WeakReference<PipeBlockEntity> blockEntity;
    }

    private boolean validatedNetwork;
    private int lastHandlerIndex;
    private final Map<BlockPos, PipeNode> fluidNetwork = new HashMap<>();
    private final List<Target> fluidHandlers = new ArrayList<>();
    private PowerMode powerMode = PowerMode.ALWAYS_ACTIVE;

    public PumpBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.FLUID_PUMP_BLOCK_ENTITY, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, PumpBlockEntity pump) {
        if (!pump.validatedNetwork) {
            pump.validatedNetwork = true;
            pump.generatePipeNetwork();
        }
        pump.pumpFluid();
    }

    public PowerMode getPowerMode() {
        return this.powerMode;
    }

    public void invalidatePipeNetwork() {
        this.validatedNetwork = false;
    }

    /** Hedef depo + degisince haber verilecek blok varligi. */
    private record Resolved(FluidHandler handler, FluidAccess access) {}

    private Resolved resolve(BlockPos pos, Direction side) {
        if (this.level == null || !this.level.isLoaded(pos)) {
            return null;
        }
        BlockEntity be = this.level.getBlockEntity(pos);
        if (be instanceof FluidAccess access) {
            FluidHandler handler = access.getFluidHandler(side);
            if (handler != null) {
                return new Resolved(handler, access);
            }
        }
        return null;
    }

    private Resolved getSource() {
        Direction direction = this.getBlockState().getValue(FluidPumpBlock.FACING);
        return this.resolve(this.worldPosition.relative(direction.getOpposite()), direction);
    }

    /** Orijinal pumpFluid(): ayni dagitim algoritmasi. */
    private void pumpFluid() {
        if (this.fluidHandlers.isEmpty() || this.level == null) {
            return;
        }
        if (!this.powerMode.test(this)) {
            return;
        }

        List<Resolved> targets = new ArrayList<>();
        for (Target target : this.fluidHandlers) {
            Resolved resolved = this.resolve(target.pos(), target.side());
            if (resolved != null) {
                targets.add(resolved);
            }
        }
        if (targets.isEmpty()) {
            return;
        }

        Resolved source = this.getSource();
        if (source == null) {
            return;
        }

        FluidHandler sourceHandler = source.handler();
        List<Resolved> handlers = new ArrayList<>(targets);
        int outputCount = handlers.size();
        int remainingAmount = Math.min(sourceHandler.getAmount(), TRANSFER_PER_TICK);
        int moved = 0;
        int splitAmount = remainingAmount / outputCount;
        if (splitAmount > 0) {
            Iterator<Resolved> it = handlers.listIterator();
            while (it.hasNext()) {
                int transferredAmount = FluidHandler.transfer(sourceHandler, it.next().handler(), splitAmount);
                remainingAmount -= transferredAmount;
                moved += transferredAmount;
                if (transferredAmount < splitAmount) {
                    it.remove();
                }
            }
        }

        if (remainingAmount > 0) {
            if (handlers.size() == 1) {
                // Tek depo kaldiysa kalan tum sivi ona
                moved += FluidHandler.transfer(sourceHandler, handlers.get(0).handler(), remainingAmount);
            } else {
                // Kalan siviyi depolara 1'er mB dagit
                while (remainingAmount > 0 && !handlers.isEmpty()) {
                    int index = this.lastHandlerIndex++ % handlers.size();
                    int transferred = FluidHandler.transfer(sourceHandler, handlers.get(index).handler(), 1);
                    remainingAmount -= transferred;
                    moved += transferred;
                    if (transferred == 0) {
                        this.lastHandlerIndex--;
                        handlers.remove(index);
                    }
                }
            }
        }

        if (moved > 0) {
            source.access().fluidChanged();
            for (Resolved target : targets) {
                target.access().fluidChanged();
            }
        }
    }

    /** Orijinal generatePipeNetwork(): pompadan baslayip bagli borulari bulur, uclardaki depolari listeler. */
    private void generatePipeNetwork() {
        if (this.level == null) {
            return;
        }

        // Pompayi eski borulardan cikar
        this.removePumpFromPipes();

        this.lastHandlerIndex = 0;
        this.fluidHandlers.clear();
        this.fluidNetwork.clear();

        if (!this.powerMode.test(this)) {
            return;
        }

        // Aginin tum borularini bul
        Set<BlockPos> visited = new HashSet<>();
        Queue<BlockPos> queue = new ArrayDeque<>();
        queue.add(this.worldPosition);
        while (!queue.isEmpty()) {
            BlockPos pos = queue.poll();

            for (Direction direction : Direction.values()) {
                BlockPos relativePos = pos.relative(direction);
                if (visited.contains(relativePos)) {
                    continue;
                }

                BlockState selfState = this.level.getBlockState(pos);
                if (selfState.getBlock() instanceof FluidPipeBlock) {
                    if (!(selfState.getBlock() instanceof FluidPumpBlock) && this.level.hasNeighborSignal(pos)) {
                        continue;
                    }
                    if (!selfState.getValue(FluidPipeBlock.CONNECTED_PIPES[direction.get3DDataValue()])) {
                        continue;
                    }
                    if (selfState.getBlock() instanceof FluidPumpBlock && selfState.getValue(FluidPipeBlock.DISABLED)) {
                        continue;
                    }
                }

                if (relativePos.equals(this.worldPosition)) {
                    continue;
                }

                BlockState relativeState = this.level.getBlockState(relativePos);
                if (relativeState.getBlock() instanceof FluidPipeBlock) {
                    if (relativeState.getValue(FluidPipeBlock.CONNECTED_PIPES[direction.getOpposite().get3DDataValue()])) {
                        visited.add(relativePos);
                        queue.add(relativePos);
                    }
                }
            }
        }

        // Boru dugumlerini hazirla
        visited.forEach(pos -> this.fluidNetwork.put(pos, new PipeNode()));

        // Dugumleri bagla, uclardaki depolari bul
        this.fluidNetwork.forEach((pos, node) -> {
            BlockState state = this.level.getBlockState(pos);
            for (Direction direction : Direction.values()) {
                if (state.getValue(FluidPipeBlock.CONNECTED_PIPES[direction.get3DDataValue()])) {
                    BlockEntity selfBlockEntity = this.level.getBlockEntity(pos);
                    if (selfBlockEntity instanceof PipeBlockEntity pipe) {
                        pipe.addPump(this.worldPosition);
                        node.blockEntity = new WeakReference<>(pipe);
                        FluidNetworkHandler.addPipeForUpdate(pipe);
                    }

                    if (!(state.getBlock() instanceof FluidPumpBlock) && this.level.hasNeighborSignal(pos)) {
                        continue;
                    }
                    if (state.getBlock() instanceof FluidPumpBlock && state.getValue(FluidPipeBlock.DISABLED)) {
                        continue;
                    }

                    BlockPos relativePos = pos.relative(direction);
                    if (this.level.getBlockEntity(relativePos) instanceof FluidAccess access && access.getFluidHandler(direction.getOpposite()) != null) {
                        this.fluidHandlers.add(new Target(relativePos, direction.getOpposite()));
                    }
                }
            }
        });

        // Pompanin hemen yanindaki depolar
        BlockState state = this.getBlockState();
        for (Direction direction : Direction.values()) {
            if (direction == state.getValue(FluidPumpBlock.FACING).getOpposite()) {
                continue;
            }
            BlockPos relativePos = this.worldPosition.relative(direction);
            if (this.level.getBlockEntity(relativePos) instanceof FluidAccess access && access.getFluidHandler(direction.getOpposite()) != null) {
                this.fluidHandlers.add(new Target(relativePos, direction.getOpposite()));
            }
        }
    }

    public void removePumpFromPipes() {
        this.fluidNetwork.forEach((pos, node) -> {
            PipeBlockEntity pipe = node.blockEntity == null ? null : node.blockEntity.get();
            if (pipe != null) {
                pipe.removePump(this.worldPosition);
                FluidNetworkHandler.addPipeForUpdate(pipe);
            }
        });
    }

    @Override
    public void preRemoveSideEffects(BlockPos pos, BlockState state) {
        this.removePumpFromPipes();
        super.preRemoveSideEffects(pos, state);
    }

    /** Wrench ile guc modunu degistir (orijinal cyclePowerMode). */
    public void cyclePowerMode() {
        this.powerMode = PowerMode.values()[(this.powerMode.ordinal() + 1) % PowerMode.values().length];
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.syncToClient();
            BlockState state = this.getBlockState();
            state = ((FluidPumpBlock) state.getBlock()).getDisabledState(state, this.level, this.worldPosition);
            this.level.setBlock(this.worldPosition, state, 3);
        }
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        this.powerMode = PowerMode.fromOrdinal(input.getIntOr("PowerMode", 0));
    }

    @Override
    protected void saveAdditional(ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("PowerMode", this.powerMode.ordinal());
    }

    public enum PowerMode {
        ALWAYS_ACTIVE("always", pump -> true),
        REQUIRES_SIGNAL_ON("on", pump -> pump.level.hasNeighborSignal(pump.worldPosition)),
        REQUIRES_SIGNAL_OFF("off", pump -> !pump.level.hasNeighborSignal(pump.worldPosition));

        private final String key;
        private final Predicate<PumpBlockEntity> function;

        PowerMode(String key, Predicate<PumpBlockEntity> function) {
            this.key = "vehicle.chat.pump.power." + key;
            this.function = function;
        }

        public boolean test(PumpBlockEntity pump) {
            return this.function.test(pump);
        }

        public String getKey() {
            return this.key;
        }

        public static PowerMode fromOrdinal(int ordinal) {
            return ordinal < 0 || ordinal >= values().length ? ALWAYS_ACTIVE : values()[ordinal];
        }
    }
}
