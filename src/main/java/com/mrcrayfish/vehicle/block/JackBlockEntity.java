package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleEntity;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * Kriko blok varligi (orijinal JackTileEntity'nin sade hali; gorunmez EntityJack YOK).
 * Her tick (sunucu):
 *  - krikoda arac yoksa: ustunde DURAN, kimsenin binmedigi bir arac arar (aracin merkezi blogun icinde); bulursa krikoya alir;
 *  - arac varsa: biri binerse veya arac yok olursa birakir;
 *  - kaldirma ilerlemesi orijinaldeki gibi 0..20 (tick basina 1), sesler head_up / head_down, ENABLED durumu.
 * Aracin konumunu arac kendisi ayarlar (VehicleEntity#tickOnJack).
 */
public class JackBlockEntity extends BlockEntity {
    private VehicleEntity vehicle; // kaydedilmez: dunya yeniden acilinca arac duser ve kriko onu yeniden yakalar
    private boolean activated;
    private int liftProgress;
    private int prevLiftProgress;

    public JackBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.JACK_BLOCK_ENTITY, pos, state);
    }

    public static void serverTick(Level level, BlockPos pos, BlockState state, JackBlockEntity jack) {
        jack.tick(level, pos, state);
    }

    private void tick(Level level, BlockPos pos, BlockState state) {
        // Orijinal: kriko tamamen inince "kapali" gorunume doner
        if (!this.activated && this.liftProgress == 0 && this.prevLiftProgress == 1 && state.getValue(JackBlock.ENABLED)) {
            level.setBlock(pos, state.setValue(JackBlock.ENABLED, false), Block.UPDATE_ALL);
        }
        this.prevLiftProgress = this.liftProgress;

        // Mevcut araci kontrol et
        if (this.vehicle != null) {
            boolean gone = this.vehicle.isRemoved() || this.vehicle.getJackPos().map(p -> !p.equals(pos)).orElse(true);
            if (gone) {
                this.vehicle = null;
            } else if (this.vehicle.isVehicle()) {
                // Biri bindi: kriko araci birakir (arac yere iner, surulebilir)
                this.vehicle.setJack(null);
                this.vehicle = null;
            }
        }

        // Yeni arac ara
        if (this.vehicle == null) {
            AABB area = new AABB(pos).expandTowards(0.0, 1.0, 0.0).inflate(0.5, 0.0, 0.5);
            List<VehicleEntity> list = level.getEntitiesOfClass(VehicleEntity.class, area, v -> this.canCapture(v, pos));
            if (!list.isEmpty()) {
                this.vehicle = list.get(0);
                this.vehicle.setJack(pos);
                this.vehicle.setJackLift(this.liftProgress);
            }
        }

        // Ses + durum (orijinal JackTileEntity)
        boolean shouldBeActive = this.vehicle != null;
        if (shouldBeActive && !this.activated) {
            level.playSound(null, pos, ModSounds.BLOCK_JACK_HEAD_UP, SoundSource.BLOCKS, 1.0F, 1.0F);
            this.activated = true;
            BlockState current = level.getBlockState(pos);
            if (current.getBlock() instanceof JackBlock && !current.getValue(JackBlock.ENABLED)) {
                level.setBlock(pos, current.setValue(JackBlock.ENABLED, true), Block.UPDATE_ALL);
            }
        } else if (!shouldBeActive && this.activated) {
            level.playSound(null, pos, ModSounds.BLOCK_JACK_HEAD_DOWN, SoundSource.BLOCKS, 1.0F, 1.0F);
            this.activated = false;
        }

        if (this.activated) {
            if (this.liftProgress < VehicleEntity.MAX_JACK_LIFT) {
                this.liftProgress++;
            }
        } else if (this.liftProgress > 0) {
            this.liftProgress--;
        }

        if (this.vehicle != null) {
            this.vehicle.setJackLift(this.liftProgress);
        }
    }

    /** Krikoya alinabilir mi: kimse binmemis, baska krikoda degil, neredeyse duruyor, merkezi blogun ustunde. */
    private boolean canCapture(VehicleEntity v, BlockPos pos) {
        // Bu krikoya zaten bagli arac (ornegin chunk yeniden yuklendi) tekrar alinabilir; baska krikodaki alinmaz.
        boolean otherJack = v.getJackPos().map(p -> !p.equals(pos)).orElse(false);
        if (v.isRemoved() || v.isVehicle() || otherJack || v.isPassenger()) {
            return false;
        }
        if (v instanceof PoweredVehicleEntity powered && Math.abs(powered.currentSpeed) > 1.0F) {
            return false;
        }
        double dx = Math.abs(v.getX() - (pos.getX() + 0.5));
        double dz = Math.abs(v.getZ() - (pos.getZ() + 0.5));
        double dy = v.getY() - pos.getY();
        return dx < 0.5 && dz < 0.5 && dy >= 0.0 && dy < 1.5;
    }

    /** Kriko basinin cizim icin yuksekligi istemcide aractan okunur; bu deger sadece sunucuda anlamli. */
    public int getLiftProgress() {
        return this.liftProgress;
    }
}
