package com.mrcrayfish.vehicle.entity;

import com.mrcrayfish.vehicle.ModItems;
import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.block.JackBlock;
import java.util.Optional;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityDimensions;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Tum araclarin ortak tabani. Orijinal 1.16.X VehicleEntity'nin (766 satir) kademeli portu.
 * Adim 2: binme (sag tik), koltuk sayisi, surucu. Yakit, hasar, boyama vb. sonraki adimlarda.
 */
public abstract class VehicleEntity extends Entity {
    /** Orijinal varsayilan renk (beyaz boya). 0xRRGGBB. */
    public static final int DEFAULT_COLOR = 16383998;
    private static final EntityDataAccessor<Integer> COLOR =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT);

    // Kriko (ADIM 11): arac hangi krikonun ustunde (yoksa bos) ve kaldirma ilerlemesi (0..JackBlockEntity.MAX_LIFT).
    // Orijinalde arac gorunmez bir "EntityJack" varligina biniyordu; burada iki senkron alanla ayni is yapilir.
    private static final EntityDataAccessor<Optional<BlockPos>> JACK_POS =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.OPTIONAL_BLOCK_POS);
    private static final EntityDataAccessor<Integer> JACK_LIFT =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT);
    // Tur 1: koltuk takibi (orijinal SeatTracker). "uuid=koltuk;uuid=koltuk" bicimli metin, sunucu yazar, istemciye senkron.
    private static final EntityDataAccessor<String> SEAT_MAP =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.STRING);
    // Tur 2: arac cani (orijinal HEALTH / MAX_HEALTH 100). Sunucu yazar, istemciye senkron.
    private static final EntityDataAccessor<Float> HEALTH =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.FLOAT);
    public static final float MAX_HEALTH = 100F;
    // Tur 4: romork baglantisi (orijinal VehicleEntity TRAILER + trailerId). Sunucu yazar, istemciye senkron.
    private static final EntityDataAccessor<Integer> TRAILER =
            SynchedEntityData.defineId(VehicleEntity.class, EntityDataSerializers.INT);
    /** Orijinal Config.trailerSyncCooldown varsayilani. */
    private static final int TRAILER_SYNC_COOLDOWN = 100;
    protected java.util.UUID trailerId;
    protected TrailerEntity trailer;
    private int trailerSearchDelay;
    private String seatMapKey;
    private java.util.Map<java.util.UUID, Integer> seatMapCache = new java.util.HashMap<>();
    /** Orijinal JackTileEntity.MAX_LIFT_PROGRESS. */
    public static final int MAX_JACK_LIFT = 20;
    private int prevJackLift;
    private int jackLiftSeen; // son tick'te gorulen ilerleme (istemcide deger paketle gelir)

    protected VehicleEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        builder.define(COLOR, DEFAULT_COLOR);
        builder.define(JACK_POS, Optional.empty());
        builder.define(JACK_LIFT, 0);
        builder.define(SEAT_MAP, "");
        builder.define(HEALTH, MAX_HEALTH);
        builder.define(TRAILER, -1);
    }

    // ---------------------------------------------------------------- romork (Tur 4, orijinal VehicleEntity#tick / setTrailer)

    /** Orijinal canTowTrailer: varsayilan false (ATV, smart car, traktor, cim bicme, minibus, depo romorku true). */
    public boolean canTowTrailer() {
        return false;
    }

    /** Orijinal canMountTrailer: bu arac vehicle romorkuna binebilir mi (varsayilan true). */
    public boolean canMountTrailer() {
        return true;
    }

    public TrailerEntity getTrailer() {
        return this.trailer;
    }

    public java.util.UUID getTrailerId() {
        return this.trailerId;
    }

    public void setTrailer(TrailerEntity trailer) {
        if (trailer != null) {
            this.trailer = trailer;
            this.trailerId = trailer.getUUID();
            trailer.setPullingEntity(this);
            this.entityData.set(TRAILER, trailer.getId());
        } else {
            if (this.trailer != null && this.trailer.getPullingEntity() == this) {
                this.trailer.setPullingEntity(null);
            }
            this.trailer = null;
            this.trailerId = null;
            this.entityData.set(TRAILER, -1);
        }
    }

    /** Orijinal VehicleEntity#tick (romork kismi): baglantiyi periyodik esler, istemcide romorku bulur, kopuk baglantiyi temizler. */
    @Override
    public void tick() {
        if (this.level().isClientSide() && this.clientHitTime > 0) {
            this.clientHitTime--; // sallanma sayaci (ADIM 49d)
        }
        if (!this.level().isClientSide()) {
            if (this.trailerSearchDelay <= 0) {
                if (this.trailer != null) {
                    // Istemci baglantiyi bilsin (dunya yuklenirken senkron bozulabiliyor): periyodik yenile
                    this.entityData.set(TRAILER, this.trailer.getId());
                    this.trailer.setPullingEntityId(this.getId());
                    this.trailerSearchDelay = TRAILER_SYNC_COOLDOWN;
                } else {
                    this.findTrailer();
                }
            } else {
                this.trailerSearchDelay--;
            }
        } else {
            int entityId = this.entityData.get(TRAILER);
            if (entityId != -1) {
                Entity entity = this.level().getEntity(entityId);
                if (entity instanceof TrailerEntity t) {
                    this.trailer = t;
                    this.trailerId = t.getUUID();
                } else if (this.trailer != null) {
                    this.trailer = null;
                    this.trailerId = null;
                }
            } else if (this.trailer != null) {
                this.trailer = null;
                this.trailerId = null;
            }
        }
        if (!this.level().isClientSide() && this.trailer != null && (!this.trailer.isAlive() || this.trailer.getPullingEntity() != this)) {
            this.setTrailer(null);
        }
        super.tick();
    }

    private void findTrailer() {
        if (this.trailerId != null && this.trailer == null && this.level() instanceof ServerLevel server) {
            Entity entity = server.getEntity(this.trailerId);
            if (entity instanceof TrailerEntity t) {
                this.setTrailer(t);
                return;
            }
            this.trailerId = null;
        }
    }

    /** Romorkun baglanti noktasi (dunya konumu): orijinal updatePullingMotion / MessageHitchTrailer ayni hesap. */
    public Vec3 getTowBarWorldPos() {
        VehicleProperties p = this.getProperties();
        if (p == null) {
            return this.position();
        }
        double[] tb = p.getTowBar();
        Vec3 bar = new Vec3(tb[0] * 0.0625, tb[1] * 0.0625, tb[2] * 0.0625 + p.getBodyZ());
        // orijinal: -yRot + additionalYaw (drift ek acisi)
        float additional = this instanceof PoweredVehicleEntity powered ? powered.getAdditionalYaw() : 0F;
        return this.position().add(bar.yRot((float) Math.toRadians(-this.getYRot() + additional)));
    }

    /** ADIM 50h: orta tik (yaratici) = orijinal getPickedResult: bu aracin sandigi (renk + motor + tekerlek). */
    @Override
    public net.minecraft.world.item.ItemStack getPickResult() {
        net.minecraft.resources.Identifier key = net.minecraft.world.entity.EntityType.getKey(this.getType());
        net.minecraft.world.item.ItemStack engine = net.minecraft.world.item.ItemStack.EMPTY;
        net.minecraft.world.item.ItemStack wheel = net.minecraft.world.item.ItemStack.EMPTY;
        if (this instanceof PoweredVehicleEntity powered) {
            engine = powered.getEditEngineStack();
            wheel = powered.getEditWheelStack();
        }
        return com.mrcrayfish.vehicle.block.VehicleCrateBlock.create(key.getPath(), this.getColor(), engine, wheel, false);
    }

    /**
     * ADIM 50e: cekme noktasi, CIZIM karesindeki (araya girilmis) konumda. Romork cizimi buna yapistirilir; romork ve arac
     * farkli sirayla guncellense bile hizli giderken romorkun ayrik durmasi onlenir (orijinalde yok, ek duzeltme).
     */
    public Vec3 getTowBarRenderPos(float partialTick) {
        VehicleProperties p = this.getProperties();
        Vec3 base = new Vec3(Mth.lerp(partialTick, this.xo, this.getX()), Mth.lerp(partialTick, this.yo, this.getY()),
                Mth.lerp(partialTick, this.zo, this.getZ()));
        if (p == null) {
            return base;
        }
        double[] tb = p.getTowBar();
        Vec3 bar = new Vec3(tb[0] * 0.0625, tb[1] * 0.0625, tb[2] * 0.0625 + p.getBodyZ());
        float yaw = this instanceof PoweredVehicleEntity powered ? powered.getRenderYaw(partialTick)
                : Mth.rotLerp(partialTick, this.yRotO, this.getYRot());
        return base.add(bar.yRot((float) Math.toRadians(-yaw)));
    }

    // ---------------------------------------------------------------- can / hasar (Tur 2, orijinal VehicleEntity#hurt)

    public float getHealth() {
        return this.entityData.get(HEALTH);
    }

    public void setHealth(float health) {
        this.entityData.set(HEALTH, Math.min(MAX_HEALTH, health));
    }

    public float getMaxHealth() {
        return MAX_HEALTH;
    }

    /** Orijinal getDestroyedStage: 0 (saglam) .. 9 (cok hasarli; 9'da motor calismaz). */
    public int getDestroyedStage() {
        return 10 - (int) Math.max(1.0F, (int) Math.ceil(10.0F * (this.getHealth() / this.getMaxHealth())));
    }

    /** Orijinal onVehicleDestroyed: kirilma sesi; parcalar (motor/tekerlek/anahtar) alt sinifta birakilir. */
    protected void onVehicleDestroyed(ServerLevel level, Entity attacker) {
        level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.ENTITY_VEHICLE_DESTROYED, SoundSource.AMBIENT, 1.0F, 0.5F);
        boolean creative = attacker instanceof Player p && p.isCreative();
        if (!creative && level.getGameRules().get(net.minecraft.world.level.gamerules.GameRules.ENTITY_DROPS)) {
            this.dropParts(level);
        }
    }

    /** Arac kirilinca dusen parcalar. Orijinalde aracin kendisi dusmez (orijinal kod "TODO"). Alt sinif doldurur. */
    protected void dropParts(ServerLevel level) {
    }

    /** Orijinal causeFallDamage: 4 bloktan yuksekten duserse yukseklik/2 hasar + carpma sesi. Yolculara hasar verilmez. */
    @Override
    public boolean causeFallDamage(double distance, float multiplier, DamageSource source) {
        if (distance >= 4.0 && this.level() instanceof ServerLevel level) {
            this.hurtServer(level, source, (float) (distance / 2.0));
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.ENTITY_VEHICLE_IMPACT, SoundSource.AMBIENT, 1.0F, 1.0F);
        }
        return false;
    }

    // ---------------------------------------------------------------- koltuklar (Tur 1, orijinal SeatTracker)

    private java.util.Map<java.util.UUID, Integer> seatMap() {
        String raw = this.entityData.get(SEAT_MAP);
        if (!raw.equals(this.seatMapKey)) {
            java.util.Map<java.util.UUID, Integer> map = new java.util.HashMap<>();
            for (String part : raw.split(";")) {
                int eq = part.indexOf('=');
                if (eq > 0) {
                    try {
                        map.put(java.util.UUID.fromString(part.substring(0, eq)), Integer.parseInt(part.substring(eq + 1)));
                    } catch (IllegalArgumentException ignored) {
                        // bozuk parca: atla
                    }
                }
            }
            this.seatMapKey = raw;
            this.seatMapCache = map;
        }
        return this.seatMapCache;
    }

    private void writeSeatMap(java.util.Map<java.util.UUID, Integer> map) {
        StringBuilder sb = new StringBuilder();
        map.forEach((uuid, index) -> {
            if (sb.length() > 0) {
                sb.append(';');
            }
            sb.append(uuid).append('=').append(index);
        });
        this.entityData.set(SEAT_MAP, sb.toString());
    }

    /** Binenin oturdugu koltuk (0 = ilk koltuk). Kayit henuz gelmediyse ilk bos koltuk tahmin edilir. */
    public int getSeatIndex(Entity passenger) {
        int count = this.getSeatCount();
        java.util.Map<java.util.UUID, Integer> map = this.seatMap();
        Integer index = map.get(passenger.getUUID());
        if (index != null && index >= 0 && index < count) {
            return index;
        }
        for (int i = 0; i < count; i++) {
            if (!map.containsValue(i)) {
                return i;
            }
        }
        return 0;
    }

    /** Surucu koltugu mu (ayar dosyasi seats[].driver; hic isaret yoksa ilk koltuk). */
    private boolean isDriverSeat(int index) {
        if (this.properties == null || this.properties.getSeats().isEmpty()) {
            return index == 0;
        }
        java.util.List<VehicleProperties.Seat> seats = this.properties.getSeats();
        boolean anyDriver = false;
        for (VehicleProperties.Seat seat : seats) {
            anyDriver |= seat.driver();
        }
        if (!anyDriver) {
            return index == 0;
        }
        return index >= 0 && index < seats.size() && seats.get(index).driver();
    }

    /** Sunucu: yeni binen ilk bos koltuga oturur (surucu koltugu bossa oraya; eski davranisla ayni). */
    @Override
    protected void addPassenger(Entity passenger) {
        super.addPassenger(passenger);
        if (!this.level().isClientSide()) {
            java.util.Map<java.util.UUID, Integer> map = new java.util.HashMap<>(this.seatMap());
            map.keySet().removeIf(uuid -> this.getPassengers().stream().noneMatch(p -> p.getUUID().equals(uuid)));
            for (int i = 0; i < this.getSeatCount(); i++) {
                if (!map.containsValue(i)) {
                    map.put(passenger.getUUID(), i);
                    break;
                }
            }
            this.writeSeatMap(map);
        }
    }

    @Override
    protected void removePassenger(Entity passenger) {
        super.removePassenger(passenger);
        if (!this.level().isClientSide()) {
            java.util.Map<java.util.UUID, Integer> map = new java.util.HashMap<>(this.seatMap());
            map.remove(passenger.getUUID());
            this.writeSeatMap(map);
        }
    }

    /**
     * Orijinal MessageCycleSeats: binen bir sonraki BOS koltuga gecer (arac doluysa bir sey olmaz).
     * Surucu koltugundan kalkan artik aracı suremez; surucu koltuguna gecen surer.
     */
    public void cycleSeat(Entity passenger) {
        if (this.level().isClientSide() || !this.hasPassenger(passenger)) {
            return;
        }
        int count = this.getSeatCount();
        if (this.getPassengers().size() >= count) {
            return;
        }
        java.util.Map<java.util.UUID, Integer> map = new java.util.HashMap<>(this.seatMap());
        int current = this.getSeatIndex(passenger);
        for (int i = 0; i < count - 1; i++) {
            int next = (current + i + 1) % count;
            boolean taken = false;
            for (Entity other : this.getPassengers()) {
                if (other != passenger && this.getSeatIndex(other) == next) {
                    taken = true;
                }
            }
            if (!taken) {
                map.put(passenger.getUUID(), next);
                this.writeSeatMap(map);
                return;
            }
        }
    }

    // ---------------------------------------------------------------- kriko

    /** Arac bir krikonun ustunde mi (tekerlek/motor sadece o zaman takilip cikarilir). */
    public boolean isOnJack() {
        return this.entityData.get(JACK_POS).isPresent();
    }

    public Optional<BlockPos> getJackPos() {
        return this.entityData.get(JACK_POS);
    }

    /** Krikoya koy (pos) veya krikodan al (null). Sadece sunucu (JackBlockEntity) cagirir. */
    public void setJack(BlockPos pos) {
        this.entityData.set(JACK_POS, Optional.ofNullable(pos));
        if (pos == null) {
            this.entityData.set(JACK_LIFT, 0);
        }
    }

    public void setJackLift(int lift) {
        this.entityData.set(JACK_LIFT, lift);
    }

    /** Kriko basinin yuksekligi (0..0.5 blok), cizim icin aralikli. */
    public float getJackHeight(float partialTick) {
        return 0.5F * Mth.lerp(partialTick, this.prevJackLift, this.jackLiftSeen) / MAX_JACK_LIFT;
    }

    /**
     * Arac krikodaysa konumunu krikoya gore ayarlar ve true doner (fizik calismaz).
     * Formul orijinal EntityJack#positionRider + JackTileEntity: kriko noktasi = blok ortasi, y + 11/16 + 0.5*ilerleme;
     * arac bu noktadan "display.held" kadar kaydirilir (yatayda aracin yonune gore dondurulerek), ayrica 2/16 asagi.
     */
    protected boolean tickOnJack() {
        int lift = this.entityData.get(JACK_LIFT);
        this.prevJackLift = this.jackLiftSeen;
        this.jackLiftSeen = lift;
        Optional<BlockPos> jack = this.entityData.get(JACK_POS);
        if (jack.isEmpty()) {
            return false;
        }
        BlockPos pos = jack.get();
        if (!this.level().isClientSide() && !(this.level().getBlockState(pos).getBlock() instanceof JackBlock)) {
            // Kriko kirildi: araci birak (yercekimiyle duser)
            this.setJack(null);
            return false;
        }
        double[] held = this.properties != null ? this.properties.getHeldOffset() : new double[]{0, 0, 0};
        Vec3 h = new Vec3(held[0], held[1], held[2]).yRot(this.getYRot() * ((float) Math.PI / 180F));
        double jx = pos.getX() + 0.5;
        double jy = pos.getY() + 11.0 / 16.0 + 0.5 * lift / (double) MAX_JACK_LIFT;
        double jz = pos.getZ() + 0.5;
        this.setPos(jx - h.z / 16.0, jy - h.y / 16.0 - 2.0 / 16.0, jz - h.x / 16.0);
        this.setDeltaMovement(Vec3.ZERO);
        this.resetFallDistance();
        return true;
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        this.entityData.set(COLOR, input.getIntOr("Color", DEFAULT_COLOR));
        this.trailerId = input.getString("Trailer").map(s -> {
            try {
                return java.util.UUID.fromString(s);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }).orElse(null);
        this.setHealth(input.getFloatOr("Health", MAX_HEALTH));
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        output.putInt("Color", this.entityData.get(COLOR));
        if (this.trailerId != null) {
            output.putString("Trailer", this.trailerId.toString());
        }
        output.putFloat("Health", this.getHealth());
    }

    public int getColor() {
        return this.entityData.get(COLOR);
    }

    public void setColor(int color) {
        this.entityData.set(COLOR, color & 0xFFFFFF);
    }

    /** Arac ayar dosyasi (assets/vehicle/vehicles/<arac>.json). Arac sinifi yapicida applyProperties ile verir. */
    private VehicleProperties properties;

    /** Ayar dosyasindaki degerleri araca uygular. Alt siniflar (kara araci vb.) kendi degerlerini de okur. */
    protected void applyProperties(VehicleProperties properties) {
        this.properties = properties;
    }

    /** ADIM 49d, orijinal timeSinceHit: vurulunca/hasar alinca 10 tick sallanir (istemci sayaci, sunucu olay gonderir). */
    public static final byte HIT_EVENT = 61;
    public int clientHitTime;

    @Override
    public void handleEntityEvent(byte id) {
        if (id == HIT_EVENT) {
            this.clientHitTime = 10;
        } else {
            super.handleEntityEvent(id);
        }
    }

    /** Orijinal EntityVehicleRenderer#setupBreakAnimation: Z ekseninde sin(t)*t derece. */
    public float getHitShakeAngle(float partialTick) {
        float t = this.clientHitTime - partialTick;
        return t > 0.0F ? net.minecraft.util.Mth.sin(t) * t : 0.0F;
    }

    public VehicleProperties getProperties() {
        return this.properties;
    }

    /** Orijinal: boyanabilir mi (ayar dosyasi "general.canBeColored"). */
    public boolean canBeColored() {
        return this.properties == null || this.properties.canBeColored();
    }

    /**
     * Tur 2, orijinal VehicleEntity#hurt: vurulunca can azalir; can 0'in altina inince arac kirilir.
     * Yaratici moddaki oyuncu tek vurusta kirar (orijinal, vanilla tekne gibi). Araca binenler kendi aracini vuramaz
     * (orijinalde sadece ok vb. icin vardi; kazara kirilmasin diye tum vuruslara genisletildi).
     */
    @Override
    public boolean hurtServer(ServerLevel level, DamageSource source, float amount) {
        if (this.isRemoved()) {
            return false;
        }
        Entity attacker = source.getEntity();
        if (attacker != null && this.hasPassenger(attacker)) {
            return false;
        }
        if (com.mrcrayfish.vehicle.VehicleConfig.VEHICLE_DAMAGE) {
            this.setHealth(this.getHealth() - amount);
        }
        boolean creative = attacker instanceof Player p && p.isCreative();
        if (creative || this.getHealth() <= 0.0F) {
            this.onVehicleDestroyed(level, attacker);
            this.ejectPassengers();
            this.discard();
        } else {
            if (com.mrcrayfish.vehicle.VehicleConfig.VEHICLE_DAMAGE) {
                level.broadcastEntityEvent(this, HIT_EVENT);
            }
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.ENTITY_VEHICLE_THUD, SoundSource.PLAYERS, 0.6F, 1.0F);
            if (attacker instanceof net.minecraft.server.level.ServerPlayer sp) {
                sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable("vehicle.status.health",
                        Math.max(0, Math.round(this.getHealth())), Math.round(this.getMaxHealth())), true);
            }
        }
        return true;
    }

    /**
     * Orijinal: elde Cekic (Hammer) + arac KRIKODAYKEN sag tik = +5 can, cekic 1 yipranir, "thud" sesi;
     * can dolunca yesil parcaciklar + seviye sesi.
     */
    private InteractionResult repairWithHammer(Player player, InteractionHand hand, ItemStack hammer) {
        if (!this.isOnJack()) {
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable("vehicle.status.repair_needs_jack"), true);
            }
            return InteractionResult.SUCCESS;
        }
        if (this.level() instanceof ServerLevel level && this.getHealth() < this.getMaxHealth()) {
            hammer.hurtAndBreak(1, player, hand);
            this.setHealth(this.getHealth() + 5F);
            level.playSound(null, this.getX(), this.getY(), this.getZ(), ModSounds.ENTITY_VEHICLE_THUD, SoundSource.PLAYERS,
                    1.0F, 0.8F + 0.4F * this.random.nextFloat());
            if (player instanceof net.minecraft.server.level.ServerPlayer sp) {
                sp.sendSystemMessage(net.minecraft.network.chat.Component.translatable("vehicle.status.health",
                        Math.round(this.getHealth()), Math.round(this.getMaxHealth())), true);
            }
            if (this.getHealth() >= this.getMaxHealth()) {
                int count = (int) (50 * (this.getBbWidth() * this.getBbHeight()));
                for (int i = 0; i < count; i++) {
                    double width = this.getBbWidth() * 2;
                    double height = this.getBbHeight() * 1.5;
                    double x = this.getX() + width * this.random.nextFloat() - width / 2;
                    double y = this.getY() + height * this.random.nextFloat();
                    double z = this.getZ() + width * this.random.nextFloat() - width / 2;
                    level.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, x, y, z, 1,
                            this.random.nextGaussian() * 0.02, this.random.nextGaussian() * 0.02, this.random.nextGaussian() * 0.02, 1.0);
                }
                level.playSound(null, this.getX(), this.getY(), this.getZ(), net.minecraft.sounds.SoundEvents.PLAYER_LEVELUP,
                        SoundSource.PLAYERS, 1.0F, 1.5F);
            }
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Araclar katidir (ADIM 14): oyuncu/varliklar icinden gecemez, ustune cikabilir (vanilla tekne gibi). Kendi yolculari haric:
     * Entity#canCollideWith "ayni aracin yolcusu" kontrolunu zaten yapar. (Kullanici once geri aldirdi, sonra tekrar istedi.)
     */
    @Override
    public boolean canBeCollidedWith(Entity other) {
        return true;
    }

    /** Nisangah hedefleyebilsin (sag tik icin gerekli). */
    @Override
    public boolean isPickable() {
        return !this.isRemoved();
    }

    /** Sag tik: bin. Shift basiliyken binme (orijinalde de boyle). Mantik vanilla Boat ile ayni.
     * 26.3: interact artik tiklanan noktayi (Vec3) da alir (eski interactAt buna katildi). */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (player.isShiftKeyDown()) {
            return InteractionResult.PASS;
        }
        // Tur 4 (orijinal VehicleEntity#interact): oyuncu romork cekiyorsa ve bu arac cekebiliyorsa romorku araca verir
        if (!this.level().isClientSide()) {
            TrailerEntity pulled = TrailerEntity.pulledBy(player);
            if (pulled != null) {
                if (this.getVehicle() == null && this.canTowTrailer() && this.getTrailer() == null && pulled != this) {
                    this.setTrailer(pulled);
                }
                return InteractionResult.SUCCESS;
            }
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.is(ModItems.HAMMER)) {
            return this.repairWithHammer(player, hand, held);
        }
        if (held.is(ModItems.SPRAY_CAN)) {
            // Orijinal: sprey kutusunda renk varsa ve puskurtme kaldiysa arac o renge boyanir, 1 puskurtme harcanir.
            DyedItemColor dyed = held.get(DataComponents.DYED_COLOR);
            if (this.canBeColored() && dyed != null && held.getDamageValue() < held.getMaxDamage()) {
                int color = dyed.rgb() & 0xFFFFFF;
                if (!this.level().isClientSide() && this.getColor() != color) {
                    this.setColor(color);
                    this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                            ModSounds.ITEM_SPRAY_CAN_SPRAY, SoundSource.PLAYERS, 1.0F, 1.0F);
                    held.setDamageValue(held.getDamageValue() + 1);
                }
            }
            return InteractionResult.SUCCESS;
        }
        if (!this.level().isClientSide()) {
            return player.startRiding(this) ? InteractionResult.CONSUME : InteractionResult.PASS;
        }
        return InteractionResult.SUCCESS;
    }

    /**
     * Orijinal VehicleEntity#applyYawToEntity: binenin GOVDESI aracin yonune kilitlenir (arac donunce karakter yana kalmaz),
     * bakis (kafa) araca gore en fazla +-120 derece donebilir.
     */
    protected void applyYawToEntity(Entity passenger) {
        // Koltuk "yawOffset" (orijinal Seat#getYawOffset): golf arabasinin arka koltuklari geriye (180) bakar.
        float seatYaw = this.getYRot() - (this instanceof PoweredVehicleEntity powered ? powered.getAdditionalYaw() : 0F) + this.getSeatYawOffset(passenger);
        passenger.setYBodyRot(seatYaw);
        // ADIM 50d: istemcide surucunun bakis sinirini (+-120) VehicleInputHandler kamera donusunden SONRA uygular (cift duzeltme titremesi olmasin)
        if (this.level().isClientSide() && passenger == this.getControllingPassenger() && com.mrcrayfish.vehicle.VehicleConfig.ROTATE_CAMERA_WITH_VEHICLE) {
            passenger.setYHeadRot(passenger.getYRot());
            return;
        }
        float diff = Mth.wrapDegrees(passenger.getYRot() - seatYaw);
        float clamped = Mth.clamp(diff, -120.0F, 120.0F);
        passenger.yRotO += clamped - diff;
        passenger.setYRot(passenger.getYRot() + clamped - diff);
        passenger.setYHeadRot(passenger.getYRot());
    }

    /** Binenin koltugunun yon farki (derece, ayar dosyasi seats[].yawOffset). */
    private float getSeatYawOffset(Entity passenger) {
        if (this.properties == null || this.properties.getSeats().isEmpty()) {
            return 0.0F;
        }
        int index = this.getSeatIndex(passenger); // Tur 1: koltuk takibi
        java.util.List<VehicleProperties.Seat> seats = this.properties.getSeats();
        return index >= 0 && index < seats.size() ? seats.get(index).yawOffset() : 0.0F;
    }

    @Override
    protected void positionRider(Entity passenger, Entity.MoveFunction move) {
        super.positionRider(passenger, move);
        this.applyYawToEntity(passenger);
    }

    @Override
    public void onPassengerTurned(Entity passenger) {
        this.applyYawToEntity(passenger);
    }

    /** Koltuk sayisi: ayar dosyasi "seats" listesi (en az 1). */
    protected int getSeatCount() {
        return this.properties != null ? Math.max(1, this.properties.getSeats().size()) : 1;
    }

    /**
     * Oturma noktasi yuksekligine eklenen sabit (blok). Orijinal formul koltuk YUZEYINI verir; oyuncunun oturma noktasi
     * bundan biraz yukarida. Go-kart'ta gorerek bulunan deger (0.3 - formul) = 0.38; ATV ayni farkla dogru oturdu.
     */
    private static final double SEAT_LIFT = 0.28; // 0.38 idi; kullanici "karakter yuksekte, onumu goremiyorum" dedi (2026-12-03): 0.1 indirildi

    /** Oturma noktasi yuksekligi sabiti. Kara araclari 0.38; tekne (koltuk y'si gercek oturak yuzeyi) kendi degerini verir. */
    protected double getSeatLift() {
        return SEAT_LIFT;
    }

    /** Ayar dosyasi koltuk x'inin isareti: kara araclarinda -1 (yukaridaki aciklama); tekne modelinde dogrudan model yonu (+1). */
    protected double getSeatXSign() {
        return -1.0;
    }

    /**
     * Her binen kendi koltuguna oturur (ilk binen surucu). Tekne (AbstractBoat) ile ayni yontem.
     * Koltuk konumu ayar dosyasindan, orijinal formul: (koltuk + aksOffset + tekerlekOffset) * govdeOlcegi / 16.
     */
    @Override
    protected Vec3 getPassengerAttachmentPoint(Entity passenger, EntityDimensions dimensions, float scale) {
        if (this.properties == null || this.properties.getSeats().isEmpty()) {
            return super.getPassengerAttachmentPoint(passenger, dimensions, scale);
        }
        java.util.List<VehicleProperties.Seat> seats = this.properties.getSeats();
        int index = Math.max(0, Math.min(seats.size() - 1, this.getSeatIndex(passenger)));
        VehicleProperties.Seat seat = seats.get(index);
        double s = this.properties.getBodyScale() / 16.0;
        double lift = this.properties.getAxleOffset() + this.properties.getWheelOffset();
        // x eksi isaretli: dosyadaki +x (golf arabasi surucusu 5.5) direksiyonun oldugu tarafa denk gelir.
        // Isaretsizken surucu ters (sol) koltuga oturuyordu (kullanici testi 2026-12-03). Go-kart/ATV koltuklarinda x = 0, etkilenmez.
        Vec3 point = new Vec3(this.getSeatXSign() * seat.x() * s, (seat.y() + lift) * s + this.getSeatLift(), seat.z() * s);
        // ADIM 49: drift sirasinda govde cizimi (yRot - ekAci) kadar doner; koltuk da ayni aciyla donmeli (karakter kaymasin)
        float seatYaw = this.getYRot() - (this instanceof PoweredVehicleEntity powered ? powered.getAdditionalYaw() : 0F);
        return point.yRot(-seatYaw * ((float) Math.PI / 180F));
    }

    @Override
    protected boolean canAddPassenger(Entity passenger) {
        return this.getPassengers().size() < this.getSeatCount();
    }

    /** Orijinal: SURUCU KOLTUGUNDAKI binen surer (Tur 1: koltuk degistirince surucu koltugundan kalkan suremez). */
    @Override
    public LivingEntity getControllingPassenger() {
        for (Entity passenger : this.getPassengers()) {
            if (this.isDriverSeat(this.getSeatIndex(passenger))) {
                return passenger instanceof LivingEntity living ? living : null;
            }
        }
        return null;
    }
}
