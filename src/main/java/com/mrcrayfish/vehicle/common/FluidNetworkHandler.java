package com.mrcrayfish.vehicle.common;

import com.mrcrayfish.vehicle.block.FluidPipeBlock;
import com.mrcrayfish.vehicle.block.PipeBlockEntity;
import com.mrcrayfish.vehicle.block.PumpBlockEntity;
import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * Boru acik/kapali gorunumunu gunceller (orijinal FluidNetworkHandler): her tick sonunda, pompasi olmayan ya da kizil tas
 * sinyali alan borular "disabled" olur. Tick sonunda yapilir ki yaris durumu olmasin.
 */
public final class FluidNetworkHandler {
    private FluidNetworkHandler() {}

    private static Map<ResourceKey<Level>, Set<BlockPos>> pipeUpdateMap = new HashMap<>();

    public static void addPipeForUpdate(PipeBlockEntity pipe) {
        if (pipe instanceof PumpBlockEntity || pipe.getLevel() == null) {
            return;
        }
        pipeUpdateMap.computeIfAbsent(pipe.getLevel().dimension(), key -> new HashSet<>()).add(pipe.getBlockPos());
    }

    /** Bu boruyu kullanan pompalarin agini gecersiz kil. */
    public static void invalidatePumps(Level level, PipeBlockEntity pipe) {
        for (BlockPos pumpPos : new HashSet<>(pipe.getPumps())) {
            if (level.getBlockEntity(pumpPos) instanceof PumpBlockEntity pump) {
                pump.invalidatePipeNetwork();
            }
        }
    }

    public static void onServerTickEnd(MinecraftServer server) {
        if (pipeUpdateMap.isEmpty()) {
            return;
        }
        Map<ResourceKey<Level>, Set<BlockPos>> pending = pipeUpdateMap;
        pipeUpdateMap = new HashMap<>();
        pending.forEach((dimension, positions) -> {
            ServerLevel level = server.getLevel(dimension);
            if (level == null) {
                return;
            }
            for (BlockPos pos : positions) {
                if (level.getBlockEntity(pos) instanceof PipeBlockEntity pipe) {
                    BlockState state = pipe.getBlockState();
                    if (!state.hasProperty(FluidPipeBlock.DISABLED)) {
                        continue;
                    }
                    boolean disabled = pipe.getPumps().isEmpty() || level.hasNeighborSignal(pos);
                    if (state.getValue(FluidPipeBlock.DISABLED) != disabled) {
                        level.setBlock(pos, state.setValue(FluidPipeBlock.DISABLED, disabled), 3);
                    }
                }
            }
        });
    }
}
