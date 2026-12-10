package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.network.chat.Component;

/**
 * Benzin pompasi (Tur 3, orijinal GasPumpBlock + GasPumpTileEntity + GasPumpTankTileEntity). Iki blok boyunda:
 * alt = depo (50000 mB, orijinal Config), ust = pompa.
 *  - Depoya Fuelium: Fuelium kovasiyla sag tik (alt blok). Bos kova = 1000 mB al; bidon = bidonu doldur.
 *  - Pompa tabancasi (orijinal use): UST bloga, pompanin saat yonundeki yanindan (tabancanin asili durdugu yan) sag tik = tabancayi al;
 *    tabanca elindeyken pompaya tekrar sag tik = geri as. Tabanca elde iken araca BAKIP sag tik BASILI TUTUNCA her 2 tikte 200 mB dolar
 *    (VehiclePackets.FuelVehiclePayload). 10 bloktan fazla uzaklasinca ya da oyuncu olunce tabanca yerine doner (kirilma sesiyle).
 * Hortum/tabanca/sivi cizimi istemcide (client/render/GasPump*Renderer).
 */
public class GasPumpBlock extends BaseEntityBlock {
    public static final EnumProperty<Direction> FACING = HorizontalDirectionalBlock.FACING;
    public static final BooleanProperty TOP = BooleanProperty.create("top");
    public static final int CAPACITY = com.mrcrayfish.vehicle.VehicleConfig.GAS_PUMP_CAPACITY;
    public static final double MAX_HOSE_DISTANCE = com.mrcrayfish.vehicle.VehicleConfig.MAX_HOSE_DISTANCE;

    /** Sunucu: hangi oyuncu hangi pompanin tabancasini tutuyor (orijinal SyncedPlayerData GAS_PUMP). */
    private static final Map<UUID, Nozzle> NOZZLES = new HashMap<>();

    private record Nozzle(ResourceKey<Level> dimension, BlockPos pumpTop) {}

    /** YENI OZELLIK (3b): araca TAKILI tabanca (pompa ust blogu + arac). Gecici (kaydedilmez), oyun kapaninca ayrilir. */
    private record Attach(ResourceKey<Level> dimension, BlockPos pumpTop, UUID vehicle) {}

    private static final java.util.List<Attach> ATTACHED = new ArrayList<>();
    /** Akis hizi: ~2 L/sn = 200 mB/sn = 10 mB/tik (kullanici onayi). */
    public static final int FLOW_MB_PER_TICK = 10;

    public GasPumpBlock(Properties properties) {
        super(properties);
        this.registerDefaultState(this.getStateDefinition().any().setValue(FACING, Direction.NORTH).setValue(TOP, false));
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FACING, TOP);
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext context) {
        BlockPos above = context.getClickedPos().above();
        if (!context.getLevel().getBlockState(above).canBeReplaced(context)) {
            return null; // ust tarafta yer yok
        }
        return this.defaultBlockState().setValue(FACING, context.getHorizontalDirection()).setValue(TOP, false);
    }

    @Override
    public void setPlacedBy(Level level, BlockPos pos, BlockState state, LivingEntity placer, ItemStack stack) {
        super.setPlacedBy(level, pos, state, placer, stack);
        level.setBlock(pos.above(), state.setValue(TOP, true), Block.UPDATE_ALL);
        if (level.getBlockEntity(pos) instanceof GasPumpBlockEntity tank) {
            tank.readFromItem(stack);
            if (level.getBlockEntity(pos.above()) instanceof GasPumpTopBlockEntity top) {
                top.setPaint(tank.getPaint()); // renk (esyadan gelen) ust yariya da
            }
        }
    }

    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState state) {
        return state.getValue(TOP) ? new GasPumpTopBlockEntity(pos, state) : new GasPumpBlockEntity(pos, state);
    }

    private static BlockPos bottom(BlockPos pos, BlockState state) {
        return state.getValue(TOP) ? pos.below() : pos;
    }

    @Override
    protected InteractionResult useItemOn(ItemStack stack, BlockState state, Level level, BlockPos pos, Player player,
                                          InteractionHand hand, BlockHitResult hit) {
        if (stack.is(com.mrcrayfish.vehicle.ModItems.SPRAY_CAN)) {
            // Yeni ozellik: sprey kutusuyla sag tik = pompanin sari/turuncu kisimlari (alt + ust yari) ve tabanca sapi boyanir
            BlockPos bottomPos = bottom(pos, state);
            if (level.getBlockEntity(bottomPos) instanceof GasPumpBlockEntity tank && level.getBlockEntity(bottomPos.above()) instanceof GasPumpTopBlockEntity top) {
                return Paintable.useCan(level, pos, stack, tank.getPaint(), color -> {
                    tank.setPaint(color);
                    top.setPaint(color);
                });
            }
            return InteractionResult.SUCCESS;
        }
        if (state.getValue(TOP)) {
            // Orijinal use(): ust blokta elde ne olursa olsun tabanca islemi (kova vb. sadece alt blokta)
            return this.useNozzle(state, level, pos, player, hit);
        }
        if (stack.isEmpty()) {
            return InteractionResult.TRY_WITH_EMPTY_HAND;
        }
        if (level.getBlockEntity(pos) instanceof GasPumpBlockEntity tank) {
            return tank.interact(player, hand, stack);
        }
        return InteractionResult.PASS;
    }

    @Override
    protected InteractionResult useWithoutItem(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (state.getValue(TOP)) {
            return this.useNozzle(state, level, pos, player, hit);
        }
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof GasPumpBlockEntity tank) {
            tell(player, tank.describe());
        }
        return InteractionResult.SUCCESS;
    }

    /** Orijinal GasPumpBlock#use (ust blok): tabancayi tutuyorsa birak; degilse ve tabancanin asili durdugu yana tiklandiysa al. */
    private InteractionResult useNozzle(BlockState state, Level level, BlockPos pos, Player player, BlockHitResult hit) {
        if (level.isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (level.getBlockEntity(pos) instanceof GasPumpTopBlockEntity top) {
            int button = buttonAt(state, pos, player, hit);
            if (button >= 0) {
                // YENI OZELLIK: ekran altindaki 3 tus (Doldur / Durdur / Miktar; Miktar + shift = azalt)
                top.pressButton(button, player.isShiftKeyDown());
                if (button == 0) {
                    startFill((ServerLevel) level, pos, top, player);
                }
                level.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6F, 1.0F);
                return InteractionResult.SUCCESS;
            }
            Nozzle mine = NOZZLES.get(player.getUUID());
            if (mine != null && mine.pumpTop().equals(pos) && mine.dimension() == level.dimension()) {
                dropNozzle(level.getServer(), player.getUUID());
                level.playSound(null, pos, ModSounds.BLOCK_GAS_PUMP_NOZZLE_PUT_DOWN, SoundSource.BLOCKS, 1.0F, 1.0F);
            } else if (state.getValue(FACING).getClockWise().equals(hit.getDirection()) || isAttachedPump(level.dimension(), pos)) {
                // SORUNLAR 24a (kullanici istegi, orijinalden sapma): dolum surerken tabanca alinmaz; once DURDUR tusuna basilmali
                if (top.isFilling() && isAttachedPump(level.dimension(), pos)) {
                    tell(player, Component.translatable("vehicle.status.pump_stop_first"));
                    return InteractionResult.SUCCESS;
                }
                // Araca takili tabanca varsa once ayrilir; sonra oyuncu tabancayi eline alir (3b)
                detachByPump(level.getServer(), level.dimension(), pos, false);
                // Orijinal setFuelingEntity: baska biri tutuyorsa onun tabancasi alinir; bu oyuncunun eski pompasi da birakilir
                dropNozzle(level.getServer(), player.getUUID());
                for (UUID other : new ArrayList<>(NOZZLES.keySet())) {
                    Nozzle n = NOZZLES.get(other);
                    if (n != null && n.pumpTop().equals(pos) && n.dimension() == level.dimension()) {
                        dropNozzle(level.getServer(), other);
                    }
                }
                NOZZLES.put(player.getUUID(), new Nozzle(level.dimension(), pos));
                top.setFuelingEntityId(player.getId());
                level.playSound(null, pos, ModSounds.BLOCK_GAS_PUMP_NOZZLE_PICK_UP, SoundSource.BLOCKS, 1.0F, 1.0F);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Ekran yuzundeki tus: tiklanan nokta, bakis dogrultusunda ekran duzlemine (blok icinde 14/16 derinlik) tasinir;
     * dokudaki dugme alani model x 3.2..12.8, y 0.3..4.2 (3 tus yan yana). -1 = tus degil.
     */
    private static int buttonAt(BlockState state, BlockPos pos, Player player, BlockHitResult hit) {
        Direction d = state.getValue(FACING).getOpposite(); // ekranin baktigi yon
        if (hit.getDirection() != d) {
            return -1;
        }
        Vec3 eye = player.getEyePosition();
        Vec3 dir = hit.getLocation().subtract(eye);
        double nd = dir.x * d.getStepX() + dir.z * d.getStepZ();
        if (Math.abs(nd) < 1.0E-6) {
            return -1;
        }
        double planeX = pos.getX() + 0.5 + d.getStepX() * 0.375;
        double planeZ = pos.getZ() + 0.5 + d.getStepZ() * 0.375;
        double s = ((planeX - eye.x) * d.getStepX() + (planeZ - eye.z) * d.getStepZ()) / nd;
        Vec3 p = eye.add(dir.scale(s));
        double rx = d.getStepZ();   // bakan kisinin sagi (modelin +x yonu)
        double rz = -d.getStepX();
        double mx = 8.0 + 16.0 * ((p.x - pos.getX() - 0.5) * rx + (p.z - pos.getZ() - 0.5) * rz);
        double my = (p.y - pos.getY()) * 16.0;
        if (my < 0.3 || my > 4.2 || mx < 3.2 || mx > 12.8) {
            return -1;
        }
        return mx < 6.6 ? 0 : mx < 9.7 ? 1 : 2;
    }

    /** Sunucu: oyuncunun tabancasini yerine koy (pompanin tutan-kimligi de silinir). */
    private static void dropNozzle(MinecraftServer server, UUID player) {
        Nozzle nozzle = NOZZLES.remove(player);
        if (nozzle == null || server == null) {
            return;
        }
        ServerLevel level = server.getLevel(nozzle.dimension());
        if (level != null && level.getBlockEntity(nozzle.pumpTop()) instanceof GasPumpTopBlockEntity top) {
            top.setFuelingEntityId(-1);
        }
    }

    /**
     * Sunucu her tik (orijinal GasPumpTileEntity#tick + CommonEvents): pompa yok olduysa, oyuncu olduyse ya da
     * 10 bloktan fazla uzaklastiysa tabanca yerine doner; oyuncu hayattaysa kirilma sesi calar.
     */
    public static void tickNozzles(MinecraftServer server) {
        tickAttached(server);
        if (NOZZLES.isEmpty()) {
            return;
        }
        for (UUID id : new ArrayList<>(NOZZLES.keySet())) {
            Nozzle nozzle = NOZZLES.get(id);
            ServerPlayer player = server.getPlayerList().getPlayer(id);
            ServerLevel level = server.getLevel(nozzle.dimension());
            if (player == null || level == null || !(level.getBlockEntity(nozzle.pumpTop()) instanceof GasPumpTopBlockEntity)) {
                dropNozzle(server, id);
                continue;
            }
            boolean otherLevel = player.level() != level;
            boolean tooFar = !otherLevel && Math.sqrt(player.distanceToSqr(nozzle.pumpTop().getX() + 0.5,
                    nozzle.pumpTop().getY() + 0.5, nozzle.pumpTop().getZ() + 0.5)) > MAX_HOSE_DISTANCE;
            if (otherLevel || tooFar || !player.isAlive()) {
                if (player.isAlive() && !otherLevel) {
                    level.playSound(null, player.blockPosition(), SoundEvents.ITEM_BREAK.value(), SoundSource.PLAYERS, 1.0F, 1.0F);
                }
                dropNozzle(server, id);
            }
        }
    }

    // ---------- 3b: tabancayi araca takma ve akis ----------

    /** Sunucu: oyuncunun elindeki tabancayi bu aracin (acik) depo girisine takar. Basarili mi. */
    public static boolean attachNozzle(ServerPlayer player, PoweredVehicleEntity vehicle) {
        Nozzle mine = NOZZLES.get(player.getUUID());
        if (mine == null || player.level().dimension() != mine.dimension()
                || !(player.level().getBlockEntity(mine.pumpTop()) instanceof GasPumpTopBlockEntity top)) {
            return false;
        }
        if (Math.sqrt(vehicle.distanceToSqr(mine.pumpTop().getX() + 0.5, mine.pumpTop().getY() + 0.5, mine.pumpTop().getZ() + 0.5)) > MAX_HOSE_DISTANCE) {
            tell(player, Component.translatable("vehicle.status.pump_too_far"));
            return false;
        }
        BlockPos pumpTop = mine.pumpTop();
        MinecraftServer server = player.level().getServer();
        dropNozzle(server, player.getUUID()); // tabanca elden cikar
        detachByPump(server, mine.dimension(), pumpTop, false);
        ATTACHED.removeIf(a -> a.vehicle().equals(vehicle.getUUID())); // bir araca tek tabanca
        ATTACHED.add(new Attach(mine.dimension(), pumpTop, vehicle.getUUID()));
        top.setAttached(vehicle.getId());
        player.level().playSound(null, pumpTop, ModSounds.BLOCK_GAS_PUMP_NOZZLE_PUT_DOWN, SoundSource.BLOCKS, 1.0F, 1.0F);
        tell(player, Component.translatable("vehicle.status.pump_attached"));
        return true;
    }

    /** Bu araca bir pompa tabancasi takili mi (3c: bidon ve tabanca ayni girise ayni anda takilmaz). */
    public static boolean isVehicleAttached(UUID vehicle) {
        for (Attach a : ATTACHED) {
            if (a.vehicle().equals(vehicle)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isAttachedPump(ResourceKey<Level> dimension, BlockPos pumpTop) {
        for (Attach a : ATTACHED) {
            if (a.pumpTop().equals(pumpTop) && a.dimension() == dimension) {
                return true;
            }
        }
        return false;
    }

    /** Sunucu: bu araca takili tabanca varsa ayirip oyuncunun eline verir (araca sag tik). Basarili mi. */
    public static boolean retrieveNozzle(ServerPlayer player, PoweredVehicleEntity vehicle) {
        for (Attach a : new ArrayList<>(ATTACHED)) {
            if (a.vehicle().equals(vehicle.getUUID()) && a.dimension() == player.level().dimension()
                    && player.level().getBlockEntity(a.pumpTop()) instanceof GasPumpTopBlockEntity top) {
                if (top.isFilling()) {
                    // SORUNLAR 24a (kullanici istegi, orijinalden sapma): dolum surerken tabanca alinmaz
                    tell(player, Component.translatable("vehicle.status.pump_stop_first"));
                    return true;
                }
                dropNozzle(player.level().getServer(), player.getUUID()); // elindeki baska tabanca varsa yerine doner
                detach(player.level().getServer(), a, false);
                NOZZLES.put(player.getUUID(), new Nozzle(a.dimension(), a.pumpTop()));
                top.setFuelingEntityId(player.getId());
                player.level().playSound(null, a.pumpTop(), ModSounds.BLOCK_GAS_PUMP_NOZZLE_PICK_UP, SoundSource.BLOCKS, 1.0F, 1.0F);
                return true;
            }
        }
        return false;
    }

    /** Sunucu: bu pompaya takili tabanca varsa ayir (ses calar). */
    public static void detachByPump(MinecraftServer server, ResourceKey<Level> dimension, BlockPos pumpTop, boolean sound) {
        for (Attach a : new ArrayList<>(ATTACHED)) {
            if (a.pumpTop().equals(pumpTop) && a.dimension() == dimension) {
                detach(server, a, sound);
            }
        }
    }

    /** Sunucu: bu araca takili tabanca varsa ayir (kapak geri takilinca). */
    public static void detachVehicle(MinecraftServer server, UUID vehicle) {
        for (Attach a : new ArrayList<>(ATTACHED)) {
            if (a.vehicle().equals(vehicle)) {
                detach(server, a, true);
            }
        }
    }

    private static void detach(MinecraftServer server, Attach a, boolean sound) {
        ATTACHED.remove(a);
        ServerLevel level = server == null ? null : server.getLevel(a.dimension());
        if (level != null && level.getBlockEntity(a.pumpTop()) instanceof GasPumpTopBlockEntity top) {
            top.setAttached(-1);
            if (sound) {
                level.playSound(null, a.pumpTop(), SoundEvents.ITEM_BREAK.value(), SoundSource.BLOCKS, 1.0F, 1.0F);
            }
        }
    }

    /** DOLDUR tusu: takili arac, kapak acik, depoda Fuelium varsa dolumu baslatir (hedef = secili litre). */
    private static void startFill(ServerLevel level, BlockPos pumpTop, GasPumpTopBlockEntity top, Player player) {
        Attach attach = null;
        for (Attach a : ATTACHED) {
            if (a.pumpTop().equals(pumpTop) && a.dimension() == level.dimension()) {
                attach = a;
            }
        }
        if (attach == null || !(level.getEntity(attach.vehicle()) instanceof PoweredVehicleEntity vehicle)) {
            top.stopFilling(false);
            tell(player, Component.translatable("vehicle.status.pump_no_vehicle"));
            return;
        }
        if (!(level.getBlockEntity(pumpTop.below()) instanceof GasPumpBlockEntity tank)
                || !"fuelium".equals(tank.getFluidName()) || tank.getAmount() <= 0) {
            top.stopFilling(false);
            tell(player, Component.translatable("vehicle.status.pump_empty"));
            return;
        }
        if (vehicle.getFuel() >= vehicle.getFuelCapacity()) {
            top.stopFilling(false);
            tell(player, Component.translatable("vehicle.status.vehicle_full"));
            return;
        }
        top.startFilling(top.getAmountL() * 100);
    }

    /** Her tik: takili tabancalar (mesafe, kapak, akis). */
    private static void tickAttached(MinecraftServer server) {
        if (ATTACHED.isEmpty()) {
            return;
        }
        for (Attach a : new ArrayList<>(ATTACHED)) {
            ServerLevel level = server.getLevel(a.dimension());
            if (level == null || !(level.getBlockEntity(a.pumpTop()) instanceof GasPumpTopBlockEntity top)) {
                ATTACHED.remove(a);
                continue;
            }
            if (!(level.getEntity(a.vehicle()) instanceof PoweredVehicleEntity vehicle) || vehicle.isRemoved() || vehicle.isFuelCapOn()
                    || Math.sqrt(vehicle.distanceToSqr(a.pumpTop().getX() + 0.5, a.pumpTop().getY() + 0.5, a.pumpTop().getZ() + 0.5)) > MAX_HOSE_DISTANCE) {
                detach(server, a, true); // arac gitti / kapak takildi / hortum yetmedi
                continue;
            }
            if (!top.isFilling()) {
                continue;
            }
            if (!(level.getBlockEntity(a.pumpTop().below()) instanceof GasPumpBlockEntity tank) || !"fuelium".equals(tank.getFluidName())) {
                top.stopFilling(true);
                continue;
            }
            int remaining = top.getTargetMb() - top.getDeliveredMb();
            int space = (int) Math.floor(vehicle.getFuelCapacity() - vehicle.getFuel());
            int amount = Math.min(Math.min(FLOW_MB_PER_TICK, remaining), Math.min(space, tank.getAmount()));
            int taken = amount > 0 ? tank.drain("fuelium", amount) : 0;
            if (taken > 0) {
                vehicle.setFuel(vehicle.getFuel() + taken);
                top.setDelivered(top.getDeliveredMb() + taken);
            }
            boolean done = taken <= 0 || top.getDeliveredMb() >= top.getTargetMb()
                    || vehicle.getFuel() >= vehicle.getFuelCapacity() - 0.5F || tank.getAmount() <= 0;
            long time = level.getGameTime();
            if (done) {
                top.stopFilling(true);
                level.playSound(null, a.pumpTop(), ModSounds.ITEM_JERRY_CAN_LIQUID_GLUG, SoundSource.BLOCKS, 0.8F, 0.8F);
            } else {
                if (time % 4 == 0) {
                    top.syncToClients();
                }
                if (time % 20 == 0) {
                    level.playSound(null, a.pumpTop(), ModSounds.ITEM_JERRY_CAN_LIQUID_GLUG, SoundSource.BLOCKS, 0.6F, 1.0F);
                }
            }
        }
    }

    /** Sunucu: oyuncu bir pompa tabancasi tutuyor mu. */
    public static boolean hasNozzle(Player player) {
        return !player.level().isClientSide() && NOZZLES.containsKey(player.getUUID());
    }

    /** Iki taraf: oyuncu tabanca tutuyor mu (istemcide pompanin senkron verisinden). */
    public static boolean isHoldingNozzle(Player player) {
        if (player.level().isClientSide()) {
            return GasPumpTopBlockEntity.findHolderPos(player.level(), player.getId()) != null;
        }
        return NOZZLES.containsKey(player.getUUID());
    }

    /**
     * Orijinal PoweredVehicleEntity#fuelVehicle (pompa kolu), MessageFuelVehicle ile istemci her 2 tikte bir cagirir:
     * depodan 200 mB cekilir, arac ne kadar alabilirse o kadari eklenir, fazlasi depoya geri doner (burada: sadece alinabilen cekilir).
     */
    public static void fuelVehicle(ServerPlayer player, PoweredVehicleEntity vehicle) {
        Nozzle nozzle = NOZZLES.get(player.getUUID());
        if (nozzle == null || player.level().dimension() != nozzle.dimension()
                || !(player.level().getBlockEntity(nozzle.pumpTop().below()) instanceof GasPumpBlockEntity tank)) {
            return;
        }
        if (vehicle.getFuelCapacity() <= 0F || player.distanceTo(vehicle) > 16.0F) {
            return;
        }
        int space = (int) Math.floor(vehicle.getFuelCapacity() - vehicle.getFuel());
        int amount = Math.min(200, space);
        if (amount <= 0) {
            return;
        }
        int taken = tank.drain("fuelium", amount);
        if (taken > 0) {
            vehicle.setFuel(vehicle.getFuel() + taken);
        }
    }

    private static void tell(Player player, Component text) {
        if (player instanceof ServerPlayer sp) {
            sp.sendSystemMessage(text, true);
        }
    }

    /** Bir yarisi kirilinca digeri de gider; esya (depodaki sivisiyla) bir kez duser. Yaratici modda dusmez. */
    @Override
    public BlockState playerWillDestroy(Level level, BlockPos pos, BlockState state, Player player) {
        if (!level.isClientSide()) {
            BlockPos bottomPos = bottom(pos, state);
            BlockPos other = state.getValue(TOP) ? pos.below() : pos.above();
            if (!player.isCreative() && level.getBlockEntity(bottomPos) instanceof GasPumpBlockEntity tank) {
                ItemStack drop = tank.toItem(ModBlocks.GAS_PUMP_ITEM);
                if (tank.getPaint() >= 0) {
                    drop.set(net.minecraft.core.component.DataComponents.DYED_COLOR, new net.minecraft.world.item.component.DyedItemColor(tank.getPaint()));
                }
                Block.popResource(level, pos, drop);
            }
            if (level.getBlockState(other).getBlock() instanceof GasPumpBlock) {
                level.setBlock(other, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL | Block.UPDATE_SUPPRESS_DROPS);
            }
        }
        return super.playerWillDestroy(level, pos, state, player);
    }
}
