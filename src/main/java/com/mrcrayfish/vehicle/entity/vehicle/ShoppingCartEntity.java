package com.mrcrayfish.vehicle.entity.vehicle;

import com.mrcrayfish.vehicle.entity.LandVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import net.minecraft.network.chat.Component;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * Market arabasi, ADIM 16. Orijinal: ShoppingCartEntity -> LandVehicleEntity.
 * Ayar dosyasi shopping_cart.json (motor YOK, boyanabilir, tekerlekler). Orijinal siniftan: en cok donus 90, donus hassasiyeti 15, yakit yok, ses yok.
 * Binip WASD ile de surulur (motor/yakit gerekmez).
 *
 * Tur 2: ITME. Orijinal sinifta "pusher" alani ve konum formulu vardi (oyuncunun 1.3 blok onunde, oyuncunun yonunde)
 * ama hicbir yer onu ayarlamiyordu (orijinalde calismayan yarim ozellik). Burada baglandi:
 * arabanin ARKASINA (sapina) sag tik = itmeye basla; tekrar sag tik, Shift, 4 bloktan uzaklasma veya bir seye binme = birak.
 * Itilirken arabaya biri binmis olabilir (arkadasini tasiyabilirsin).
 */
public class ShoppingCartEntity extends LandVehicleEntity {
    private static final EntityDataAccessor<Integer> PUSHER =
            SynchedEntityData.defineId(ShoppingCartEntity.class, EntityDataSerializers.INT); // iten oyuncunun varlik numarasi, -1 = yok

    public ShoppingCartEntity(EntityType<? extends ShoppingCartEntity> type, Level level) {
        super(type, level);
        this.applyProperties(VehicleProperties.get("shopping_cart"));
        this.setMaxTurnAngle(90);
        this.setTurnSensitivity(15);
        this.setFuelConsumption(0.0F);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(PUSHER, -1);
    }

    public boolean isPushed() {
        return this.entityData.get(PUSHER) >= 0;
    }

    /** Arabayi iten oyuncu (yoksa null). Istemci de bilir (senkron). */
    public Player getPusher() {
        int id = this.entityData.get(PUSHER);
        if (id < 0) {
            return null;
        }
        Entity entity = this.level().getEntity(id);
        return entity instanceof Player player ? player : null;
    }

    /** Motor/yakit yok: her zaman "calisir" durumda (sadece tekerlek gerekir). */
    @Override
    public boolean isEnginePowered() {
        return true;
    }

    @Override
    public float getFuelCapacity() {
        return 0F;
    }

    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (!player.isShiftKeyDown() && !player.isPassenger()) {
            if (this.isPushed()) {
                // itilirken sag tik = birak
                if (!this.level().isClientSide()) {
                    this.entityData.set(PUSHER, -1);
                    this.tellPusher(player, "vehicle.status.cart_released");
                }
                return InteractionResult.SUCCESS;
            }
            if (player.getItemInHand(hand).isEmpty() && !this.isOnJack() && this.isRearClick(location)) {
                if (!this.level().isClientSide()) {
                    this.entityData.set(PUSHER, player.getId());
                    this.tellPusher(player, "vehicle.status.cart_pushing");
                }
                return InteractionResult.SUCCESS;
            }
        }
        return super.interact(player, hand, location);
    }

    /** Tiklanan nokta arabanin arka yarisinda mi (sap tarafi). Konum araca gore (eski interactAt); mutlaksa cevrilir. */
    private boolean isRearClick(Vec3 location) {
        Vec3 local = location;
        if (local.lengthSqr() > 25.0) {
            local = location.subtract(this.position());
        }
        double yawRad = Math.toRadians(this.getYRot());
        double forward = -Math.sin(yawRad) * local.x + Math.cos(yawRad) * local.z;
        return forward < -0.15;
    }

    private void tellPusher(Player player, String key) {
        if (player instanceof ServerPlayer sp) {
            sp.sendSystemMessage(Component.translatable(key), true);
        }
    }

    @Override
    public void tick() {
        super.tick();
        Player pusher = this.getPusher();
        if (!this.level().isClientSide() && this.isPushed()) {
            if (pusher == null || !pusher.isAlive() || pusher.isRemoved() || pusher.isShiftKeyDown() || pusher.isPassenger()
                    || pusher.distanceToSqr(this) > 16.0 || this.isOnJack()) {
                this.entityData.set(PUSHER, -1);
                pusher = null;
            }
        }
        if (pusher != null) {
            // Orijinal formul: oyuncunun 1.3 blok onu, oyuncunun yonu
            double oldX = this.getX();
            double oldZ = this.getZ();
            float yaw = pusher.getYRot();
            double x = Math.sin(-yaw * 0.017453292F) * 1.3;
            double z = Math.cos(-yaw * 0.017453292F) * 1.3;
            // SORUNLAR 13: isinlama (setPos) yerine carpismali hareket; araba duvara/bloga takilir.
            double targetX = pusher.getX() + x;
            double targetZ = pusher.getZ() + z;
            double dy = pusher.getY() - this.getY();
            if (dy <= 0.001) {
                dy -= 0.04; // hafif asagi bastir: zeminde sayilsin (1 blok cikma icin gerekli) ve bosluga insin
            }
            this.move(MoverType.SELF, new Vec3(targetX - this.getX(), dy, targetZ - this.getZ()));
            // Takilip hedeften 1.5 bloktan fazla geride kaldiysa itmeyi birak
            double lagX = targetX - this.getX();
            double lagZ = targetZ - this.getZ();
            if (!this.level().isClientSide() && lagX * lagX + lagZ * lagZ > 1.5 * 1.5) {
                this.entityData.set(PUSHER, -1);
                this.tellPusher(pusher, "vehicle.status.cart_released");
            }
            this.setYRot(yaw);
            this.setDeltaMovement(Vec3.ZERO);
            this.resetFallDistance();
            // tekerlekler donsun ve birakinca biraz kaysin: hiz = ileri yer degistirme
            double yawRad = Math.toRadians(yaw);
            double forward = -(this.getX() - oldX) * Math.sin(yawRad) + (this.getZ() - oldZ) * Math.cos(yawRad);
            this.currentSpeed = (float) Math.max(-10.0, Math.min(10.0, forward * 20.0));
        }
    }
}
