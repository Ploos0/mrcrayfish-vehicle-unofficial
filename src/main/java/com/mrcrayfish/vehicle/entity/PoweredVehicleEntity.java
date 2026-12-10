package com.mrcrayfish.vehicle.entity;

import com.mrcrayfish.vehicle.ModItems;
import com.mrcrayfish.vehicle.item.EngineItem;
import com.mrcrayfish.vehicle.item.WheelItem;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.item.component.DyedItemColor;
import com.mrcrayfish.vehicle.ModSounds;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.network.syncher.EntityDataAccessor;
import net.minecraft.network.syncher.EntityDataSerializers;
import net.minecraft.network.syncher.SynchedEntityData;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.InterpolationHandler;
import net.minecraft.world.entity.LinearInterpolationHandler;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.storage.ValueInput;
import net.minecraft.world.level.storage.ValueOutput;
import net.minecraft.world.phys.Vec3;

/**
 * Motorlu arac. Orijinal 1.16.X PoweredVehicleEntity'den ivme / hiz / direksiyon formulleri BIREBIR.
 *
 * Mimari (vanilla tekne gibi): suruculu aracin fizigini SURUCUNUN ISTEMCISI hesaplar
 * (isLocalInstanceAuthoritative), konumu vanilla "arac hareketi" paketi sunucuya iletir. Ozel ag paketi yok.
 * Surucusuz arac fizigini sunucu hesaplar (yercekimi, surtunme).
 *
 * Adim 2'de GECICI: motor / yakit / tekerlek gerekmez (canDrive hep true). Adim 4'te baglanacak.
 */
public abstract class PoweredVehicleEntity extends VehicleEntity {
    public enum TurnDirection {
        LEFT(1), FORWARD(0), RIGHT(-1);

        private final int dir;

        TurnDirection(int dir) {
            this.dir = dir;
        }

        public int getDir() {
            return dir;
        }
    }

    public enum AccelerationDirection {
        FORWARD, NONE, REVERSE, CHARGING
    }

    private static final double DEG_TO_RAD = 0.017453292519943295;

    // Adim 4: motor (kademe sirasi, -1 = motor yok) ve yakit. Sunucu ile istemci arasinda senkron.
    private static final EntityDataAccessor<Integer> ENGINE_TIER =
            SynchedEntityData.defineId(PoweredVehicleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> WHEEL_TYPE =
            SynchedEntityData.defineId(PoweredVehicleEntity.class, EntityDataSerializers.INT); // -1 = tekerlek yok
    private static final EntityDataAccessor<Integer> WHEEL_COLOR =
            SynchedEntityData.defineId(PoweredVehicleEntity.class, EntityDataSerializers.INT); // -1 = boyasiz (varsayilan gorunum)
    private static final EntityDataAccessor<Float> FUEL =
            SynchedEntityData.defineId(PoweredVehicleEntity.class, EntityDataSerializers.FLOAT);
    // Tur 1: korna (orijinal PoweredVehicleEntity.HORN). Surucunun istemcisi H tusuyla paket yollar, sunucu ayarlar, herkes duyar.
    private static final EntityDataAccessor<Boolean> HORN =
            SynchedEntityData.defineId(PoweredVehicleEntity.class, EntityDataSerializers.BOOLEAN);
    // Tur 2: anahtar/kilit (orijinal NEEDS_KEY + KEY_STACK). Istemci (surucu fizigi) icin "kilitli" ve "kontakta anahtar var" senkron.
    /** Depo kapagi takili mi (YENI OZELLIK, SORUNLAR 18 / 3. parca). Varsayilan takili; takili degilse arac yakit almaz. */
    private static final EntityDataAccessor<Boolean> FUEL_CAP_ON =
            SynchedEntityData.defineId(PoweredVehicleEntity.class, EntityDataSerializers.BOOLEAN);
    /** 3c (YENI OZELLIK): araca takili bidon. CAN_TYPE: -1 yok, 0 bidon, 1 endustriyel; CAN_PCT: doluluk yuzdesi (bar icin). */
    private static final EntityDataAccessor<Integer> CAN_TYPE =
            SynchedEntityData.defineId(PoweredVehicleEntity.class, EntityDataSerializers.INT);
    private static final EntityDataAccessor<Integer> CAN_PCT =
            SynchedEntityData.defineId(PoweredVehicleEntity.class, EntityDataSerializers.INT);
    private ItemStack attachedCan = ItemStack.EMPTY; // sadece sunucu (kaydedilir)
    private boolean attachedCanInfinite;             // yaratici oyuncunun bidonu bitmez (onayli eski karar)
    private int canFlowTick;
    private static final EntityDataAccessor<Boolean> NEEDS_KEY =
            SynchedEntityData.defineId(PoweredVehicleEntity.class, EntityDataSerializers.BOOLEAN);
    private static final EntityDataAccessor<Boolean> HAS_KEY =
            SynchedEntityData.defineId(PoweredVehicleEntity.class, EntityDataSerializers.BOOLEAN);
    private ItemStack keyStack = ItemStack.EMPTY; // kontaktaki anahtar (sadece sunucu)
    private java.util.UUID owner; // orijinal: araca ilk dokunan sahip olur

    // Tur 2: sahlanma (orijinal wheelieCount: hiz pedinde surucu varken 4 tick'te kalkar, sonra iner). Istemcide sayilir.
    public int wheelieCount;
    public int prevWheelieCount;

    // Orijinal 1.16.X degerleri: yakit kapasitesi 15000 mB (PoweredVehicleEntity), bidon dolum hizi 500 mB/tik (Config jerryCanFillRate).
    public static final float FUEL_CAPACITY = 15000F;
    private static final float JERRY_CAN_FILL_RATE = com.mrcrayfish.vehicle.VehicleConfig.JERRY_CAN_FILL_RATE;
    // Orijinal varsayilan 0.25F; araclar setFuelConsumption ile degistirir (go-kart 0.5F).
    private float fuelConsumption = 0.25F;

    // Orijinal varsayilanlar (PoweredVehicleEntity.defineSynchedData)
    private float maxSpeed = 10F;
    private float accelerationSpeed = 0.5F;
    private float power = 1.0F;
    private int turnSensitivity = 6;
    private int maxTurnAngle = 35;

    public float currentSpeed;
    public float turnAngle;
    public float wheelAngle;

    // Cizim icin onceki tick degerleri (aralik hesabi / interpolasyon)
    private float prevRenderYaw;
    public float prevWheelAngle;
    public float frontWheelRotation;
    public float renderWheelAngle;
    public float prevRenderWheelAngle;
    public float prevFrontWheelRotation;
    public float rearWheelRotation;
    public float prevRearWheelRotation;

    /** Son tick'te yRot'a eklenen aci (derece). Istemci kamerayi araca gore dondurmek icin kullanir. */
    protected float yawChange;
    protected double vehicleMotionX;
    protected double vehicleMotionZ;
    protected double verticalSpeed;
    // Cizim icin onceki tick hiz/donus (tekne yatmasi, ADIM 14)
    public float prevCurrentSpeed;
    public float prevTurnAngle;
    private double thrownX;
    private double thrownZ;

    /** Kucaktan firlatilan arac (ADIM 13): bu fizik kendi hareketini kullandigi icin vanilla hareket (setDeltaMovement) yok sayilir. */
    public void launch(Vec3 motion) {
        this.thrownX = motion.x;
        this.thrownZ = motion.z;
        this.verticalSpeed = motion.y;
    }

    // Fizigi baska taraf hesaplarken hizi gercek hareketten olcmek icin (inme/binme tutarliligi)
    private double lastX;
    private double lastZ;
    private boolean hasLastPosition;
    // Son 4 tick'te aracin ileri yondeki yer degistirmesi (blok/tick): paket zamanlamasi duzensizligini (0, 2x, 0, 2x...) ortalamayla giderir
    private final double[] recentForward = new double[4];
    private int recentIndex;

    // Surucu girdisi (istemci tarafinda VehicleInputHandler ayarlar)
    private AccelerationDirection acceleration = AccelerationDirection.NONE;
    private TurnDirection turnDirection = TurnDirection.FORWARD;

    protected PoweredVehicleEntity(EntityType<?> type, Level level) {
        super(type, level);
    }

    /** Sunucudan gelen konumu istemcide yumusatir (inince "30 fps" kasmasi). Tekne (AbstractBoat) ile ayni: 3 adim. DOGRULANDI (javap). */
    @Override
    protected InterpolationHandler createInterpolationHandler() {
        return LinearInterpolationHandler.create(this, 3);
    }

    // ---------------------------------------------------------------- motor / yakit (Adim 4)

    @Override
    protected void defineSynchedData(SynchedEntityData.Builder builder) {
        super.defineSynchedData(builder);
        builder.define(ENGINE_TIER, -1);
        builder.define(WHEEL_TYPE, -1);
        builder.define(WHEEL_COLOR, -1);
        builder.define(FUEL, 0.0F);
        builder.define(HORN, false);
        builder.define(FUEL_CAP_ON, true);
        builder.define(CAN_TYPE, -1);
        builder.define(CAN_PCT, 0);
        builder.define(NEEDS_KEY, false);
        builder.define(HAS_KEY, false);
    }

    // ---------------------------------------------------------------- anahtar / kilit (Tur 2)

    /** Orijinal isLockable: varsayilan false; ATV, golf arabasi, arazi araci, traktor, minibus true (orijinalde bunlar kilitlenebilir). */
    public boolean isLockable() {
        return false;
    }

    public boolean isKeyNeeded() {
        return this.entityData.get(NEEDS_KEY);
    }

    public boolean hasKeyInside() {
        return this.entityData.get(HAS_KEY);
    }

    private void setKeyStack(ItemStack stack) {
        this.keyStack = stack;
        this.entityData.set(HAS_KEY, !stack.isEmpty());
    }

    /** Anahtar esyasinin bagli oldugu arac (orijinal "VehicleId"); bagli degilse bos metin. */
    private static String keyVehicleId(ItemStack key) {
        net.minecraft.world.item.component.CustomData data = key.get(DataComponents.CUSTOM_DATA);
        return data == null ? "" : data.copyTag().getStringOr("VehicleId", "");
    }

    /** Tur 3 (arac sandigi): sahibi sandigi acan oyuncu olur (orijinal setOwner). */
    public void setOwner(java.util.UUID owner) {
        this.owner = owner;
    }

    /** Tur 3 (arac sandigi): motor ve tekerlekleri dogrudan tak (orijinal setEngineStack / setWheelStack). */
    public void installParts(EngineTier engine, WheelType wheels, int wheelColor) {
        this.entityData.set(ENGINE_TIER, engine != null ? engine.ordinal() : -1);
        this.entityData.set(WHEEL_TYPE, wheels != null ? wheels.ordinal() : -1);
        this.entityData.set(WHEEL_COLOR, wheels != null ? wheelColor : -1);
    }

    /** Aracin kabul ettigi motor turu (is tezgahi / sandik icin). */
    public EngineType getEngineTypeForCrafting() {
        return this.getRequiredEngineType();
    }

    public boolean canChangeWheelsPublic() {
        return this.canChangeWheels();
    }

    private boolean isOwner(Player player) {
        return this.owner == null || this.owner.equals(player.getUUID());
    }

    /**
     * Orijinal anahtar kurallari (PoweredVehicleEntity#interact + MessageInteractKey), anahtar deligi tiklama yerine sag tikla:
     *  - bos anahtar + sag tik (sahip): anahtar bu araca baglanir, arac KILITLENIR (zaten kilitliyse yedek anahtar olur);
     *  - bu aracin anahtari + sag tik: kontak bossa anahtar takilir (arac calisir), doluysa kontaktaki anahtar cikar;
     *  - baska aracin anahtari: "uymuyor".
     */
    private InteractionResult useKey(Player player, ItemStack held) {
        if (this.level().isClientSide()) {
            return InteractionResult.SUCCESS;
        }
        if (this.owner == null) {
            this.owner = player.getUUID();
        }
        if (!this.isLockable()) {
            this.tell(player, "not_lockable");
            return InteractionResult.SUCCESS;
        }
        String id = keyVehicleId(held);
        String mine = this.getUUID().toString();
        if (id.isEmpty() || (id.equals(mine) && !this.isKeyNeeded())) {
            if (!this.isOwner(player)) {
                this.tell(player, "invalid_owner");
                return InteractionResult.SUCCESS;
            }
            net.minecraft.world.item.component.CustomData.update(DataComponents.CUSTOM_DATA, held, tag -> tag.putString("VehicleId", mine));
            held.set(DataComponents.CUSTOM_NAME, Component.translatable("item.vehicle.key.bound", this.getType().getDescription()));
            if (!this.isKeyNeeded()) {
                this.entityData.set(NEEDS_KEY, true);
                this.tell(player, "key_added");
            } else {
                this.tell(player, "key_created");
            }
            return InteractionResult.SUCCESS;
        }
        if (!id.equals(mine)) {
            this.tell(player, "key_invalid");
            return InteractionResult.SUCCESS;
        }
        if (!this.hasKeyInside()) {
            this.setKeyStack(held.copyWithCount(1));
            if (!player.hasInfiniteMaterials()) {
                held.shrink(1);
            }
            this.tell(player, "key_inserted");
        } else {
            this.ejectKey(player);
        }
        return InteractionResult.SUCCESS;
    }

    /** Kontaktaki anahtari oyuncuya (yoksa yere) verir. */
    private void ejectKey(Player player) {
        if (this.keyStack.isEmpty()) {
            return;
        }
        ItemStack key = this.keyStack;
        this.setKeyStack(ItemStack.EMPTY);
        if (player == null || !player.getInventory().add(key)) {
            this.level().addFreshEntity(new ItemEntity(this.level(), this.getX(), this.getY() + 0.5, this.getZ(), key));
        }
        if (player != null) {
            this.tell(player, "key_ejected");
        }
    }

    /** Tur 2: arac kirilinca motor, tekerlek ve kontaktaki anahtar (bagi cozulmus) yere duser (orijinal onVehicleDestroyed). */
    @Override
    protected void dropParts(net.minecraft.server.level.ServerLevel level) {
        EngineTier engine = this.getEngineTier();
        if (engine != null) {
            this.spawnAtLocation(level, new ItemStack(ModItems.engineItem(this.getRequiredEngineType(), engine)));
        }
        if (!this.keyStack.isEmpty()) {
            ItemStack key = this.keyStack.copy();
            key.remove(DataComponents.CUSTOM_DATA);
            key.remove(DataComponents.CUSTOM_NAME);
            this.spawnAtLocation(level, key);
            this.setKeyStack(ItemStack.EMPTY);
        }
        if (!this.attachedCan.isEmpty()) {
            if (!this.attachedCanInfinite) {
                this.spawnAtLocation(level, this.attachedCan.copy()); // takili bidon da yere duser
            }
            this.attachedCan = ItemStack.EMPTY;
            this.syncCan();
        }
        WheelType wheels = this.getWheelType();
        if (wheels != null && this.canChangeWheels()) {
            ItemStack stack = this.makeWheelStack(wheels, this.getWheelColor());
            // orijinal: tek tekerlek esyasi tum tekerlekleri temsil eder
            this.spawnAtLocation(level, stack);
        }
    }

    // ---- Tur 4: arac duzenleme ekrani (orijinal openEditInventory / updateSlots) ----

    private void openEditMenu(net.minecraft.server.level.ServerPlayer player) {
        PoweredVehicleEntity self = this;
        player.openMenu(new net.fabricmc.fabric.api.menu.v1.ExtendedMenuProvider<Integer>() {
            @Override
            public Integer getScreenOpeningData(net.minecraft.server.level.ServerPlayer p) {
                return self.getId();
            }

            @Override
            public Component getDisplayName() {
                return self.getType().getDescription();
            }

            @Override
            public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inv, Player p) {
                return new com.mrcrayfish.vehicle.inventory.EditVehicleMenu(id, inv, self);
            }
        });
    }

    public EngineType getEditEngineType() {
        return this.getRequiredEngineType();
    }

    public ItemStack getEditEngineStack() {
        EngineTier tier = this.getEngineTier();
        return tier != null && this.getRequiredEngineType() != EngineType.NONE
                ? new ItemStack(ModItems.engineItem(this.getRequiredEngineType(), tier)) : ItemStack.EMPTY;
    }

    public ItemStack getEditWheelStack() {
        WheelType wheels = this.getWheelType();
        return wheels != null && this.canChangeWheels() ? this.makeWheelStack(wheels, this.getWheelColor()) : ItemStack.EMPTY;
    }

    /** Menu yuvasi degisti (sunucu): motor yuvasindaki esyaya gore motor takilir / cikar. */
    public void editEngineChanged(ItemStack stack) {
        int tier = -1;
        if (stack.getItem() instanceof EngineItem engine && engine.getEngineType() == this.getRequiredEngineType()
                && engine.getEngineTier() instanceof EngineTier t) {
            tier = t.ordinal();
        }
        if (this.entityData.get(ENGINE_TIER) != tier) {
            this.entityData.set(ENGINE_TIER, tier);
        }
    }

    /** Menu yuvasi degisti (sunucu): tekerlek yuvasindaki esyaya gore tekerlekler takilir / cikar (orijinal ses ve kural). */
    public void editWheelsChanged(ItemStack stack) {
        if (!this.canChangeWheels()) {
            return;
        }
        if (stack.getItem() instanceof WheelItem wheelItem && wheelItem.getWheelType() instanceof WheelType type) {
            if (!this.hasWheels()) {
                this.playAirWrench(1.1F);
                this.entityData.set(WHEEL_TYPE, type.ordinal());
                DyedItemColor itemColor = stack.get(DataComponents.DYED_COLOR);
                this.entityData.set(WHEEL_COLOR, itemColor != null ? itemColor.rgb() & 0xFFFFFF : -1);
            }
        } else if (this.hasWheels()) {
            this.playAirWrench(0.8F);
            this.entityData.set(WHEEL_TYPE, -1);
            this.entityData.set(WHEEL_COLOR, -1);
        }
    }
    /** Korna caliyor mu (orijinal getHorn). */
    public boolean getHorn() {
        return this.entityData.get(HORN);
    }

    /** Orijinal setHorn. Sunucu (paketten) ve surucunun istemcisi (aninda tepki icin) cagirir. */
    public void setHorn(boolean activated) {
        this.entityData.set(HORN, activated);
    }

    @Override
    protected void readAdditionalSaveData(ValueInput input) {
        super.readAdditionalSaveData(input);
        this.entityData.set(ENGINE_TIER, input.getIntOr("EngineTier", -1));
        this.entityData.set(WHEEL_TYPE, input.getIntOr("WheelType", -1));
        this.entityData.set(WHEEL_COLOR, input.getIntOr("WheelColor", -1));
        this.entityData.set(FUEL, input.getFloatOr("Fuel", 0.0F));
        this.entityData.set(NEEDS_KEY, input.getBooleanOr("KeyNeeded", false));
        this.entityData.set(FUEL_CAP_ON, input.getBooleanOr("FuelCapOn", true));
        this.setKeyStack(input.read("KeyStack", ItemStack.CODEC).orElse(ItemStack.EMPTY));
        this.attachedCan = input.read("AttachedCan", ItemStack.CODEC).orElse(ItemStack.EMPTY);
        this.attachedCanInfinite = input.getBooleanOr("AttachedCanInfinite", false);
        this.syncCan();
        this.owner = input.getString("Owner").map(s -> {
            try {
                return java.util.UUID.fromString(s);
            } catch (IllegalArgumentException e) {
                return null;
            }
        }).orElse(null);
    }

    @Override
    protected void addAdditionalSaveData(ValueOutput output) {
        super.addAdditionalSaveData(output);
        output.putInt("EngineTier", this.entityData.get(ENGINE_TIER));
        output.putInt("WheelType", this.entityData.get(WHEEL_TYPE));
        output.putInt("WheelColor", this.entityData.get(WHEEL_COLOR));
        output.putFloat("Fuel", this.entityData.get(FUEL));
        output.putBoolean("KeyNeeded", this.isKeyNeeded());
        output.putBoolean("FuelCapOn", this.isFuelCapOn());
        if (!this.keyStack.isEmpty()) {
            output.store("KeyStack", ItemStack.CODEC, this.keyStack);
        }
        if (!this.attachedCan.isEmpty()) {
            output.store("AttachedCan", ItemStack.CODEC, this.attachedCan);
            output.putBoolean("AttachedCanInfinite", this.attachedCanInfinite);
        }
        if (this.owner != null) {
            output.putString("Owner", this.owner.toString());
        }
    }

    protected void setFuelConsumption(float consumption) {
        this.fuelConsumption = consumption;
    }

    /** Kabul edilen motor turu: ayar dosyasi "general.engineType" (go-kart, ATV: small_motor). */
    protected EngineType getRequiredEngineType() {
        VehicleProperties p = this.getProperties();
        return p != null ? p.getEngineType() : EngineType.SMALL_MOTOR;
    }

    /** Motor sesi perdesi (orijinal varsayilanlar 0.5 - 1.2). */
    public float getMinEnginePitch() {
        return 0.5F;
    }

    public float getMaxEnginePitch() {
        return 1.2F;
    }

    /**
     * Orijinal PoweredVehicleEntity yapicisi: maxUpStep = 1.0 (tam blok). Sadece carpisan araba (0.625), buggy (0.5),
     * go-kart (0.625) kendi degerini verir; smart car 1.0. 26.3'te vanilla Entity#maxUpStep ayni adli metot.
     */
    public float maxUpStep() {
        return 1.0F;
    }

    /** Ayar dosyasi "general.canChangeWheels" (go-kart, ATV: true). Tekerlek takilmadan surulmez. */
    protected boolean canChangeWheels() {
        VehicleProperties p = this.getProperties();
        return p == null || p.canChangeWheels();
    }

    public boolean hasWheels() {
        return this.entityData.get(WHEEL_TYPE) >= 0;
    }

    /** Takili tekerlek turu; yoksa null. TODO Adim 4c: zemin carpani (SurfaceHelper) ve renk. */
    public WheelType getWheelType() {
        int index = this.entityData.get(WHEEL_TYPE);
        WheelType[] types = WheelType.values();
        return index >= 0 && index < types.length ? types[index] : null;
    }

    /** Tekerlek rengi (0xRRGGBB); -1 = boyasiz. Orijinalde renk tekerlek esyasinin uzerindeydi; burada tekerlekle birlikte gelir/gider. */
    public int getWheelColor() {
        return this.entityData.get(WHEEL_COLOR);
    }

    /** Tekerlek esyasi (varsa rengiyle). Cikarma icin. */
    private ItemStack makeWheelStack(WheelType type, int color) {
        ItemStack stack = new ItemStack(ModItems.wheelItem(type));
        if (color >= 0) {
            stack.set(DataComponents.DYED_COLOR, new DyedItemColor(color & 0xFFFFFF));
        }
        return stack;
    }

    /** Orijinal: renkli sprey kutusu. Kutudaki renk + kalan puskurtme varsa 1 puskurtme harcayip tekerlekleri boyar. */
    private InteractionResult paintWheels(ItemStack can) {
        DyedItemColor dyed = can.get(DataComponents.DYED_COLOR);
        if (!this.hasWheels() || dyed == null || can.getDamageValue() >= can.getMaxDamage()) {
            return InteractionResult.SUCCESS;
        }
        int color = dyed.rgb() & 0xFFFFFF;
        if (!this.level().isClientSide() && this.getWheelColor() != color) {
            this.entityData.set(WHEEL_COLOR, color);
            this.level().playSound(null, this.getX(), this.getY(), this.getZ(),
                    ModSounds.ITEM_SPRAY_CAN_SPRAY, SoundSource.PLAYERS, 1.0F, 1.0F);
            can.setDamageValue(can.getDamageValue() + 1);
        }
        return InteractionResult.SUCCESS;
    }

    public boolean hasEngine() {
        return this.entityData.get(ENGINE_TIER) >= 0;
    }

    /** Takili motorun kademesi; motor yoksa null. */
    public EngineTier getEngineTier() {
        int index = this.entityData.get(ENGINE_TIER);
        EngineTier[] tiers = EngineTier.values();
        return index >= 0 && index < tiers.length ? tiers[index] : null;
    }

    /** Yakit kapasitesi (mB). Orijinal varsayilan 15000; ATV 20000. */
    public float getFuelCapacity() {
        return FUEL_CAPACITY;
    }

    public float getFuel() {
        return this.entityData.get(FUEL);
    }

    public void setFuel(float fuel) {
        this.entityData.set(FUEL, Mth.clamp(fuel, 0.0F, this.getFuelCapacity()));
    }

    /** Motor takili ve yakit var mi (motor sesi ve surus icin). */
    public boolean isEnginePowered() {
        // Tur 2 (orijinal): cok hasarliyken (asama 9) ve kilitli + kontakta anahtar yokken calismaz
        return this.hasEngine() && (!com.mrcrayfish.vehicle.VehicleConfig.FUEL_ENABLED || this.isControllingPassengerCreative() || this.getFuel() > 0.0F)
                && this.getDestroyedStage() < 9 && (!this.isKeyNeeded() || this.hasKeyInside());
    }

    /** Orijinal: yaratici moddaki surucu yakit harcamaz ve yakitsiz da surebilir. */
    private boolean isControllingPassengerCreative() {
        return this.getControllingPassenger() instanceof Player player && player.isCreative();
    }

    /**
     * Sag tik: elde motor varsa tak, elde bidon varsa yakit doldur, yoksa bin.
     * GECICI: yakit kaynagi (Fuelium sivisi, benzin pompasi) henuz yok; bidon icindeki sivi yok sayilir,
     * her tikta orijinal dolum hizi (500 mB) kadar yakit eklenir.
     */
    @Override
    public InteractionResult interact(Player player, InteractionHand hand, Vec3 location) {
        if (player.isShiftKeyDown() && player.getItemInHand(hand).is(ModItems.SPRAY_CAN)) {
            // Shift + sag tik + sprey kutusu = TEKERLEKLERI boya (Shift'siz = govde, VehicleEntity)
            return this.paintWheels(player.getItemInHand(hand));
        }
        if (player.isShiftKeyDown() && player.getItemInHand(hand).isEmpty() && this.hasKeyInside()) {
            // Tur 2: Shift + bos el = kontaktaki anahtari al (bu durumda arac kucaga alinmaz, HeldVehicle)
            if (!this.level().isClientSide()) {
                this.ejectKey(player);
            }
            return InteractionResult.SUCCESS;
        }
        if (!player.isShiftKeyDown()) {
            ItemStack held = player.getItemInHand(hand);
            if (held.is(ModItems.KEY)) {
                return this.useKey(player, held);
            }
            if (held.is(ModItems.WRENCH) && this.isKeyNeeded() && !this.isOnJack()) {
                // Orijinal: Wrench ile anahtar deligine = kilidi kaldir + anahtari cikar (sadece sahip)
                if (!this.level().isClientSide()) {
                    if (!this.isOwner(player)) {
                        this.tell(player, "invalid_owner");
                    } else {
                        this.ejectKey(player);
                        this.entityData.set(NEEDS_KEY, false);
                        this.tell(player, "key_removed");
                    }
                }
                return InteractionResult.SUCCESS;
            }
            if (held.is(ModItems.WRENCH)) {
                // Orijinal: Wrench + kriko = arac duzenleme ekrani (motor / tekerlek yuvalari); sadece sahip
                if (!this.isOnJack()) {
                    this.tell(player, "needs_jack");
                } else if (!this.level().isClientSide()) {
                    if (this.owner == null) {
                        this.owner = player.getUUID();
                    }
                    if (!this.isOwner(player)) {
                        this.tell(player, "invalid_owner");
                    } else {
                        this.openEditMenu((net.minecraft.server.level.ServerPlayer) player);
                    }
                }
                return InteractionResult.SUCCESS;
            }            // Bidonla dolum artik burada degil: orijinal gibi depo kapagina nisan alip sag tik BASILI tutarak (fuelVehicle, istemci paketi).
        }
        InteractionResult result = super.interact(player, hand, location);
        // ADIM 50: elde cekic / sprey varken (tamir/boya) yakit bilgisi yazilmaz, saglik yazisi ezilmesin
        ItemStack heldNow = player.getItemInHand(hand);
        boolean repairing = heldNow.is(ModItems.HAMMER) || heldNow.is(ModItems.SPRAY_CAN);
        if (result != InteractionResult.PASS && !player.isShiftKeyDown() && !repairing) {
            // Bilgi (gosterge gelene kadar): binerken durumu yaz
            if (this.owner == null && !this.level().isClientSide()) {
                this.owner = player.getUUID(); // orijinal: sahibi olmayan araca ilk dokunan sahip olur
            }
            if (this.getDestroyedStage() >= 9) {
                this.tell(player, "too_damaged");
            } else if (this.isKeyNeeded() && !this.hasKeyInside()) {
                this.tell(player, "locked");
            } else if (!this.hasEngine()) {
                this.tell(player, "no_engine");
            } else if (this.canChangeWheels() && !this.hasWheels()) {
                this.tell(player, "no_wheels");
            } else {
                this.tell(player, "fuel_info", Math.round(this.getFuel() / this.getFuelCapacity() * 1000.0F) / 10.0F, Math.round(this.getFuel()));
            }
        }
        return result;
    }

    /** SADECE istemci cizimi icin: kapak acik sesi calindi mi (orijinal "fueling" bayragi). Kaydedilmez. */
    public boolean fuelPortOpenClient;

    public boolean isFuelCapOn() {
        return this.entityData.get(FUEL_CAP_ON);
    }

    public void setFuelCapOn(boolean on) {
        this.entityData.set(FUEL_CAP_ON, on);
    }

    /** Dokulme hizi: 1 mB/tik = ~0,2 L/sn (150 L depo ~12,5 dakikada biter). */
    private static final float LEAK_MB_PER_TICK = 1.0F;
    /** Bu hizin altinda arac "duruyor" sayilir, dokulme olmaz. */
    private static final float LEAK_MIN_SPEED = 1.0F;

    /** Kapak acik, girise bidon takili degil, depoda yakit var ve arac hareket ediyor. */
    public boolean isLeakingFuel() {
        return this.hasFuelPort() && !this.isFuelCapOn() && !this.hasAttachedCan() && this.getFuel() > 0.0F
                && Math.abs(this.currentSpeed) > LEAK_MIN_SPEED;
    }

    /**
     * YENI OZELLIK: depo kapagina sag tik (istemci nisan alinca paket yollar).
     * Kapak takiliysa: kapagi cikarir, oyuncunun eline (bossa) ya da envanterine verir.
     * Kapak takili degilse ve elde herhangi bir depo kapagi varsa: kapagi geri takar (kapaklar araca ozgu degil).
     */
    public void fuelPortUse(ServerPlayer player, InteractionHand hand) {
        if (!this.hasFuelPort() || player.distanceTo(this) > 8.0F) {
            return;
        }
        if (this.isFuelCapOn()) {
            this.setFuelCapOn(false);
            ItemStack cap = com.mrcrayfish.vehicle.item.FuelCapItem.create(this.getUUID());
            if (player.getMainHandItem().isEmpty()) {
                player.setItemInHand(InteractionHand.MAIN_HAND, cap);
            } else if (!player.getInventory().add(cap)) {
                this.level().addFreshEntity(new ItemEntity(this.level(), player.getX(), player.getY() + 0.5, player.getZ(), cap));
            }
            this.tell(player, "fuel_cap_removed");
            return;
        }
        if (com.mrcrayfish.vehicle.block.GasPumpBlock.hasNozzle(player)) {
            // 3b: elde pompa tabancasi + kapak acik: tabanca girise takilir (girise bidon takiliysa yer yok)
            if (this.hasAttachedCan()) {
                this.tell(player, "port_busy");
                return;
            }
            com.mrcrayfish.vehicle.block.GasPumpBlock.attachNozzle(player, this);
            return;
        }
        ItemStack held = player.getItemInHand(hand);
        if (held.getItem() instanceof com.mrcrayfish.vehicle.item.FuelCapItem) {
            // Kapaklar araca ozgu DEGIL: her kapak her araca takilir (kullanici karari)
            com.mrcrayfish.vehicle.block.GasPumpBlock.detachVehicle(player.level().getServer(), this.getUUID()); // takili tabanca ayrilir
            this.releaseCan(player); // takili bidon da ele/envantere gelir
            held.shrink(1);
            this.setFuelCapOn(true);
            this.tell(player, "fuel_cap_installed");
        } else if (held.getItem() instanceof com.mrcrayfish.vehicle.item.JerryCanItem) {
            this.attachCan(player, hand, held);
        } else if (this.hasAttachedCan()) {
            this.releaseCan(player); // elde bir sey yok: takili bidonu geri al
            this.tell(player, "can_removed");
        } else {
            // elde kapak yok: araca takili tabanca varsa geri alinir (eline gelir)
            com.mrcrayfish.vehicle.block.GasPumpBlock.retrieveNozzle(player, this);
        }
    }

    // ---------------------------------------------------------------- 3c: araca takili bidon (YENI OZELLIK)

    /** Bidon akis hizi: ~1 L/sn = 100 mB/sn = 5 mB/tik (kullanici karari). */
    private static final int CAN_FLOW_MB_PER_TICK = 5;

    public boolean hasAttachedCan() {
        return this.entityData.get(CAN_TYPE) >= 0;
    }

    /** Istemci cizimi icin: -1 yok, 0 bidon, 1 endustriyel. */
    public int getCanType() {
        return this.entityData.get(CAN_TYPE);
    }

    /** Istemci cizimi icin: bidonun doluluk yuzdesi (0..100). */
    public int getCanPercent() {
        return this.entityData.get(CAN_PCT);
    }

    private void syncCan() {
        if (this.attachedCan.isEmpty() || !(this.attachedCan.getItem() instanceof com.mrcrayfish.vehicle.item.JerryCanItem can)) {
            this.entityData.set(CAN_TYPE, -1);
            this.entityData.set(CAN_PCT, 0);
            return;
        }
        this.entityData.set(CAN_TYPE, this.attachedCan.is(ModItems.INDUSTRIAL_JERRY_CAN) ? 1 : 0);
        int pct = this.attachedCanInfinite ? 100 : Math.round(100.0F * com.mrcrayfish.vehicle.item.JerryCanItem.getFuel(this.attachedCan) / (float) can.getCapacity());
        this.entityData.set(CAN_PCT, Mth.clamp(pct, 0, 100));
    }

    private void attachCan(ServerPlayer player, InteractionHand hand, ItemStack held) {
        if (this.hasAttachedCan() || com.mrcrayfish.vehicle.block.GasPumpBlock.isVehicleAttached(this.getUUID())) {
            this.tell(player, "port_busy");
            return;
        }
        boolean creative = player.hasInfiniteMaterials();
        if (!creative && com.mrcrayfish.vehicle.item.JerryCanItem.getFuel(held) <= 0) {
            this.tell(player, "can_empty");
            return;
        }
        this.attachedCan = held.copy();
        this.attachedCanInfinite = creative;
        if (!creative) {
            player.setItemInHand(hand, ItemStack.EMPTY);
        }
        this.canFlowTick = 0;
        this.syncCan();
        this.level().playSound(null, this.blockPosition(), ModSounds.ITEM_JERRY_CAN_LIQUID_GLUG, SoundSource.BLOCKS, 0.8F, 1.2F);
        this.tell(player, "can_attached");
    }

    /** Takili bidonu oyuncunun eline (bossa) ya da envanterine verir. Yaratici modda verilmez (kopya olmasin). */
    private void releaseCan(ServerPlayer player) {
        if (this.attachedCan.isEmpty()) {
            return;
        }
        ItemStack can = this.attachedCan;
        boolean infinite = this.attachedCanInfinite;
        this.attachedCan = ItemStack.EMPTY;
        this.attachedCanInfinite = false;
        this.syncCan();
        if (infinite) {
            return;
        }
        if (player.getMainHandItem().isEmpty()) {
            player.setItemInHand(InteractionHand.MAIN_HAND, can);
        } else if (!player.getInventory().add(can)) {
            this.level().addFreshEntity(new ItemEntity(this.level(), player.getX(), player.getY() + 0.5, player.getZ(), can));
        }
    }

    /** Sunucu tiki: takili bidondan araca akis (kapak cikikken; kapak takiliysa durur). */
    private void tickCanFlow() {
        if (this.attachedCan.isEmpty() || this.isFuelCapOn()) {
            return;
        }
        int space = (int) Math.floor(this.getFuelCapacity() - this.getFuel());
        int inCan = this.attachedCanInfinite ? Integer.MAX_VALUE : com.mrcrayfish.vehicle.item.JerryCanItem.getFuel(this.attachedCan);
        int amount = Math.min(Math.min(inCan, CAN_FLOW_MB_PER_TICK), space);
        if (amount <= 0) {
            this.canFlowTick = 0;
            return;
        }
        if (!this.attachedCanInfinite) {
            com.mrcrayfish.vehicle.item.JerryCanItem.setFuel(this.attachedCan, inCan - amount);
        }
        this.setFuel(this.getFuel() + amount);
        if (this.canFlowTick++ % 20 == 0) {
            this.level().playSound(null, this.blockPosition(), ModSounds.ITEM_JERRY_CAN_LIQUID_GLUG, SoundSource.BLOCKS, 0.6F, 1.0F);
        }
        this.syncCan();
    }

    /** Orijinal getFuelPortType: depo kapagi turu (ATV, dirt bike, jet ski, hiz teknesi KUCUK). */
    public FuelPortType getFuelPortType() {
        return FuelPortType.DEFAULT;
    }

    /** Orijinal shouldRenderFuelPort + requiresFuel: ayar dosyasinda kapak konumu var ve arac yakit istiyorsa kapak cizilir/kullanilir. */
    public boolean hasFuelPort() {
        return com.mrcrayfish.vehicle.VehicleConfig.FUEL_ENABLED && this.getProperties() != null && this.getProperties().hasFuelPort() && this.getFuelCapacity() > 0F;
    }

    /**
     * Orijinal PoweredVehicleEntity#fuelVehicle (MessageFuelVehicle; istemci kapaga nisan alip sag tik basiliyken her 2 tikte bir yollar).
     * Pompa tabancasi elde ise pompadan (GasPumpBlock.fuelVehicle), degilse verilen elde tutulan bidondan aktarir:
     * en cok 500 mB (orijinal fillRate), arac alabildigi kadar. Yaratici modda bidon bitmez (onayli eski karar).
     */
    public void fuelVehicle(ServerPlayer player, InteractionHand hand) {
        if (true) {
            return; // 3c: elle basili tutarak bidon dolumu KALKTI (bidon araca takilir, yakit kendi akar; bkz. attachCan/tickCanFlow)
        }
        if (this.getFuelCapacity() <= 0F || player.distanceTo(this) > 16.0F || this.isFuelCapOn()) {
            return; // kapak takiliyken arac yakit almaz
        }
        if (com.mrcrayfish.vehicle.block.GasPumpBlock.isHoldingNozzle(player)) {
            return; // 3b: elle basili tutarak dolum KALKTI; tabanca girise takilir, dolum pompa ekranindan baslar
        }
        ItemStack held = player.getItemInHand(hand);
        if (!(held.getItem() instanceof com.mrcrayfish.vehicle.item.JerryCanItem)) {
            return;
        }
        int space = (int) Math.floor(this.getFuelCapacity() - this.getFuel());
        if (player.hasInfiniteMaterials()) {
            this.setFuel(this.getFuel() + Math.min(space, (int) JERRY_CAN_FILL_RATE));
            return;
        }
        int inCan = com.mrcrayfish.vehicle.item.JerryCanItem.getFuel(held);
        int amount = Math.min(Math.min(inCan, (int) JERRY_CAN_FILL_RATE), space);
        if (amount <= 0) {
            return;
        }
        com.mrcrayfish.vehicle.item.JerryCanItem.setFuel(held, inCan - amount);
        this.setFuel(this.getFuel() + amount);
    }

    /** Cikarilan parcayi oyuncuya verir (envanter doluysa yere atar). Yaratici modda parca verilmez (cogaltma olmasin). */
    private void giveToPlayer(Player player, ItemStack stack) {
        if (player.hasInfiniteMaterials()) {
            return;
        }
        if (!player.getInventory().add(stack)) {
            // 26.3: Player#drop yeni bir "Prediction" parametresi istiyor; bunun yerine esyayi dogrudan arac konumuna birakiriz.
            this.level().addFreshEntity(new ItemEntity(this.level(), this.getX(), this.getY() + 0.5, this.getZ(), stack));
        }
    }

    private void playAirWrench(float pitch) {
        this.level().playSound(null, this.blockPosition(), ModSounds.BLOCK_JACK_AIR_WRENCH_GUN, SoundSource.BLOCKS, 1.0F, pitch);
    }

    /** SORUNLAR 8: orijinal CommonUtils.sendInfoMessage gibi: durum yazisi esya cubugunun ustundeki satira (action bar) gider.
     *  Yazi dil dosyasindan gelir: anahtar "vehicle.status.<key>" (en_us varsayilan). */
    private void tell(Player player, String key, Object... args) {
        if (player instanceof ServerPlayer serverPlayer) {
            serverPlayer.sendSystemMessage(Component.translatable("vehicle.status." + key, args), true);
        }
    }

    /** Arac sessiz: varlik adim sesi (yurume sesi) calmasin. Motor sesi istemcideki ozel ses ornegiyle calinir. */
    @Override
    public boolean isSilent() {
        return true;
    }

    // ---------------------------------------------------------------- girdi

    /** Sadece istemcide, surucunun klavye durumuyla cagrilir. */
    public void setDriverInput(boolean forward, boolean backward, boolean left, boolean right) {
        if (forward && backward) {
            this.acceleration = AccelerationDirection.CHARGING;
        } else if (forward) {
            this.acceleration = AccelerationDirection.FORWARD;
        } else if (backward) {
            this.acceleration = AccelerationDirection.REVERSE;
        } else {
            this.acceleration = AccelerationDirection.NONE;
        }

        if (left && !right) {
            this.turnDirection = TurnDirection.LEFT;
        } else if (right && !left) {
            this.turnDirection = TurnDirection.RIGHT;
        } else {
            this.turnDirection = TurnDirection.FORWARD;
        }
    }

    public float getYawChange() {
        return this.yawChange;
    }

    // ---------------------------------------------------------------- tick

    @Override
    public void tick() {
        this.prevCurrentSpeed = this.currentSpeed;
        this.prevTurnAngle = this.turnAngle;
        this.prevRenderYaw = this.getYRot();
        this.prevWheelAngle = this.wheelAngle;
        this.prevFrontWheelRotation = this.frontWheelRotation;
        this.prevRearWheelRotation = this.rearWheelRotation;
        super.tick();
        if (!this.level().isClientSide()) {
            this.tickCanFlow();
        }
        this.recordMotion();
        if (this.tickOnJack()) {
            // Krikoda: konum krikodan gelir, fizik/surus yok
            this.currentSpeed = 0F;
            this.turnAngle = 0F;
            this.wheelAngle = 0F;
            this.yawChange = 0F;
            this.verticalSpeed = 0.0;
        } else if (this.isLocalInstanceAuthoritative()) {
            this.tickVehicle();
        } else {
            this.followExternalMotion();
        }
        this.updateWheelRotations();
        this.prevRenderWheelAngle = this.renderWheelAngle;
        this.updateRenderWheelAngle();
        // Tur 2: sahlanma sayaci (orijinal onClientUpdate): hiz pedinde surucu varken kalkar (en cok 4), sonra iner
        this.prevWheelieCount = this.wheelieCount;
        // ADIM 51e: elle on kaldirma (Sol Ctrl + gaz; ORIJINALDE YOK, kullanici istedi). Sadece surucunun istemcisinde tus basili.
        boolean manualWheelie = this.wheelieInput && this.canWheelie() && this.acceleration == AccelerationDirection.FORWARD
                && this.currentSpeed > 0.5F && this.isLocalInstanceAuthoritative();
        if ((this.isBoosting() || manualWheelie) && this.getControllingPassenger() != null) {
            if (this.wheelieCount < 4) {
                this.wheelieCount++;
            }
        } else if (this.wheelieCount > 0) {
            this.wheelieCount--;
        }
        // Tur 1: parcaciklar (orijinal: surucu varken createParticles). Sadece istemcide gorunur.
        if (this.level().isClientSide() && this.getControllingPassenger() != null) {
            this.createParticles();
        }
        // Korna: surucu inince susar
        if (!this.level().isClientSide() && this.getHorn() && this.getControllingPassenger() == null) {
            this.setHorn(false);
        }
        // Yakit sunucuda tuketilir (sunucu hizi gercek hareketten olcuyor). Orijinal formul:
        // tuketim * max(0.05, |hiz| / maxHiz) her tick (gaz birakilsa da bos calisma tuketimi var); yaratici modda tuketmez.
        if (!this.level().isClientSide() && this.getControllingPassenger() instanceof Player driver
                && com.mrcrayfish.vehicle.VehicleConfig.FUEL_ENABLED && !driver.isCreative() && this.isEnginePowered()) {
            float speed = Math.abs(Math.min(this.currentSpeed, this.getMaxSpeed()));
            float normalSpeed = Math.max(0.05F, speed / this.getMaxSpeed());
            this.setFuel(this.getFuel() - this.fuelConsumption * (float) com.mrcrayfish.vehicle.VehicleConfig.FUEL_CONSUMPTION_FACTOR * normalSpeed);
        }
        // Kapak acik arac yolda yakit dokar (YENI OZELLIK, SORUNLAR 18 / 4. parca)
        if (!this.level().isClientSide() && this.isLeakingFuel()
                && !com.mrcrayfish.vehicle.block.GasPumpBlock.isVehicleAttached(this.getUUID())) {
            this.setFuel(this.getFuel() - LEAK_MB_PER_TICK);
        }
        this.lastX = this.getX();
        this.lastZ = this.getZ();
        this.hasLastPosition = true;
    }

    // ---------------------------------------------------------------- parcaciklar (Tur 1)

    /**
     * Gaza basiliyor mu. Surucunun istemcisi tusu bilir; diger oyuncularin istemcisi hizin artmasindan tahmin eder
     * (orijinalde gaz durumu ayri paketle herkese gidiyordu).
     */
    protected boolean isAcceleratingForward() {
        if (this.isLocalInstanceAuthoritative()) {
            return this.acceleration == AccelerationDirection.FORWARD;
        }
        return this.currentSpeed > 0.5F && this.currentSpeed >= this.prevCurrentSpeed - 0.05F;
    }

    /** Orijinal shouldShowEngineSmoke: egzoz dumani (go-kart, mini bike, dirt bike, traktor). */
    protected boolean shouldShowEngineSmoke() {
        return false;
    }

    /** Orijinal getEngineSmokePosition (blok, aracin yerel ekseni: +z = on). */
    protected Vec3 getEngineSmokePosition() {
        return Vec3.ZERO;
    }

    /**
     * Orijinal PoweredVehicleEntity#createParticles (+ LandVehicleEntity: sadece arac calisirken):
     *  - gaza basilinca "particles" isaretli tekerleklerin altindaki zeminden toz/blok parcasi (orijinal DiggingParticle);
     *  - egzoz dumani her 2 tick'te bir.
     * Tekne kendi su parcaciklarini yapar (BoatEntity).
     */
    protected void createParticles() {
        if (!this.canDrive()) {
            return;
        }
        double yawRad = this.getYRot() * DEG_TO_RAD;
        if ((this.isAcceleratingForward() || this.charging) && this.getProperties() != null) {
            VehicleProperties p = this.getProperties();
            double s = p.getBodyScale() / 16.0;
            double fx = -Math.sin(yawRad), fz = Math.cos(yawRad); // one
            double lx = Math.cos(yawRad), lz = Math.sin(yawRad);  // sola
            // Orijinal yon: aracin arkasina dogru + biraz yukari
            Vec3 dir = new Vec3(-fx, 0.5, -fz);
            if (this.charging) {
                dir = dir.scale(this.currentSpeed / 3F); // orijinal: sarjda parcaciklar hizla firlar
            }
            for (VehicleProperties.Wheel wheel : p.getWheels()) {
                if (!wheel.particles()) {
                    continue;
                }
                double side = (wheel.left() ? 1.0 : -1.0) * wheel.offsetX() * s;
                double forward = wheel.offsetZ() * s;
                if (this.canWheelie() && this.wheelieCount > 0 && wheel.offsetZ() > 0) {
                    continue; // ADIM 51f: on kalkikken toprak on tekerlekten degil arka tekerlekten gelir
                }
                double wx = this.getX() + lx * side + fx * forward;
                double wz = this.getZ() + lz * side + fz * forward;
                BlockPos pos = BlockPos.containing(wx, this.getY() - 0.2, wz);
                BlockState state = this.level().getBlockState(pos);
                if (!state.isAir() && state.isSolid()) { // orijinal: Material.isSolid()
                    this.level().addParticle(new BlockParticleOption(ParticleTypes.BLOCK, state),
                            wx, this.getY() + 0.1, wz, dir.x, dir.y, dir.z);
                }
            }
        }
        if (this.shouldShowEngineSmoke() && this.tickCount % 2 == 0) {
            Vec3 smoke = this.getEngineSmokePosition().yRot((float) -yawRad);
            // Orijinal hiz: aracin hareketinin tersi (bu fizik vanilla hareketi kullanmadigi icin hizdan hesaplanir)
            double step = this.currentSpeed / 20.0;
            this.level().addParticle(ParticleTypes.SMOKE, this.getX() + smoke.x, this.getY() + smoke.y, this.getZ() + smoke.z,
                    Math.sin(yawRad) * step, 0.0, -Math.cos(yawRad) * step);
            if (this.charging && this.getRealSpeed() > 0.95F) { // orijinal: sarj dolunca CRIT parcacigi
                this.level().addParticle(ParticleTypes.CRIT, this.getX() + smoke.x, this.getY() + smoke.y, this.getZ() + smoke.z,
                        Math.sin(yawRad) * step, 0.0, -Math.cos(yawRad) * step);
            }
        }
    }

    /**
     * Fizigi bu tarafta hesaplamiyoruz (surucu araci kendi istemcisinde suruyor). Yine de aracin GERCEK hareketinden
     * hizi olcup currentSpeed'e yaziyoruz. Boylece:
     *  - surucu inince, fizigi devralan sunucu dogru hizla surunerek durur (orijinaldeki gibi, aniden durmaz);
     *  - tekrar binince istemci eski/bayat hizla degil gercek hizla devam eder.
     * Yon: aracin baktigi yon vektoru (-sin(yaw), cos(yaw)). Hiz = blok/tick * 20 (fizikteki birim).
     */
    private void followExternalMotion() {
        this.turnAngle = 0F;
        this.wheelAngle = 0F;
        this.yawChange = 0F;
        double sum = 0.0;
        for (double d : this.recentForward) {
            sum += d;
        }
        float measured = (float) (sum / this.recentForward.length * 20.0);
        // isinma/ucma (teleport, yeni chunk) gibi anormal sicramalara karsi sinirla
        float limit = this.getActualMaxSpeed() * 2.0F;
        this.currentSpeed = Math.max(-limit, Math.min(limit, measured));
    }

    /** Her tick, aracin gercek ileri yer degistirmesini halka bellege yazar (surucu da olsa olmasa da). */
    private void recordMotion() {
        double forward = 0.0;
        if (this.hasLastPosition) {
            double dx = this.getX() - this.lastX;
            double dz = this.getZ() - this.lastZ;
            double yawRad = this.getYRot() * DEG_TO_RAD;
            forward = -dx * Math.sin(yawRad) + dz * Math.cos(yawRad);
        }
        this.recentForward[this.recentIndex] = forward;
        this.recentIndex = (this.recentIndex + 1) % this.recentForward.length;
    }

    // ---------------------------------------------------------------- hiz pedi (Tur 1, orijinal speedMultiplier / boosting / boostTimer)

    /** Hiz carpani eki (orijinal speedMultiplier): kara fiziginde hiz x (1 + carpan). */
    protected float speedMultiplier;
    private boolean boosting;
    private int boostTimer;

    // ---- ADIM 51c: SARJ (orijinal charging / releaseCharge; ileri+geri birlikte = gaz yigma)
    protected boolean charging;
    /** ADIM 51e: surucunun istemcisinde "on kaldir" tusu (Sol Ctrl) basili mi. */
    public boolean wheelieInput;
    private AccelerationDirection prevAcceleration = AccelerationDirection.NONE;

    /** Orijinal canCharge: sadece kara araclari. */
    protected boolean canCharge() {
        return false;
    }

    public boolean isCharging() {
        return this.charging;
    }

    /** Orijinal getRealSpeed: hiz / (azami hiz x zemin x guc). */
    public float getRealSpeed() {
        float denom = this.getActualMaxSpeed() * this.getSurfaceModifier() * this.power;
        return denom == 0F ? 0F : this.currentSpeed / denom;
    }

    /** Orijinal releaseCharge: 20 tick, hiz carpani 0.5. */
    protected void releaseCharge() {
        this.boosting = true;
        this.boostTimer = 20;
        this.speedMultiplier = 0.5F;
    }

    public boolean isBoosting() {
        return this.boosting;
    }

    /** Orijinal canWheelie: on tekerlegi kaldirabilen arac (burada motosikletler: moped, mini bike, dirt bike). */
    public boolean canWheelie() {
        return false;
    }

    /** Cizim icin sahlanma orani 0..1 (orijinal: 1 - (1 - t)^2, en cok -30 derece). */
    public float getWheelieProgress(float partialTick) {
        float t = Mth.lerp(partialTick, this.prevWheelieCount, this.wheelieCount) / 4F;
        return (float) (1.0 - Math.pow(1.0 - t, 2));
    }

    /** Hiz pedi (BoostPadBlock) cagirir: azami hiza cikar, carpan uygular, 10 tick boyunca surer (sonra %15 azalarak soner). */
    public void boost(float multiplier) {
        this.boosting = true;
        this.boostTimer = 10;
        this.currentSpeed = this.getActualMaxSpeed();
        this.speedMultiplier = multiplier;
    }

    private void tickBoost() {
        if (this.boostTimer > 0) {
            this.boostTimer--;
        } else {
            this.boosting = false;
            this.speedMultiplier *= 0.85F;
            if (this.speedMultiplier < 0.001F) {
                this.speedMultiplier = 0.0F;
            }
        }
    }

    private void tickVehicle() {
        this.tickBoost();
        if (this.getControllingPassenger() != null) {
            com.mrcrayfish.vehicle.block.BoostPadBlock.tryBoost(this); // Tur 1: hiz pedi
        }
        boolean driven = this.getControllingPassenger() != null;
        if (!driven) {
            this.acceleration = AccelerationDirection.NONE;
            this.turnDirection = TurnDirection.FORWARD;
        }

        this.yawChange = 0F;
        this.updateVehicleState();
        this.updateDrifting(driven);
        // ADIM 51c SARJ (orijinal): sarj birakilinca (hiz tavanda) kisa hiz patlamasi
        if (this.charging && this.prevAcceleration == AccelerationDirection.CHARGING
                && this.acceleration != this.prevAcceleration && this.getRealSpeed() > 0.95F) {
            this.releaseCharge();
        }
        this.updateSpeed(driven);
        this.updateTurning(driven);
        this.updateVehicleMotion();

        // Orijinal: her tick -0.08 yercekimi, yerdeyken sifirlanir (tekne: suda yuzer, BoatEntity)
        this.prevAcceleration = this.acceleration;
        this.applyGravity();
        this.move(MoverType.SELF, new Vec3(this.vehicleMotionX + this.thrownX, this.verticalSpeed, this.vehicleMotionZ + this.thrownZ));
        // Firlatma (ADIM 13): yatay ivme havada az, yerde hizli sonar
        double drag = this.onGround() ? 0.6 : 0.98;
        this.thrownX *= drag;
        this.thrownZ *= drag;
        if (this.onGround()) {
            this.verticalSpeed = 0.0;
        } else {
            this.verticalSpeed *= 0.98;
        }
    }

    /** Her tick, fizikten once (tekne: suda mi / havada mi hesaplar). Varsayilan: bos. */
    protected void updateVehicleState() {
    }

    /** Dikey hiz guncellemesi. Varsayilan (kara): yercekimi. Tekne suda yuzdurur. */
    protected void applyGravity() {
        this.verticalSpeed -= 0.08;
    }

    /** Hizlanabilmek icin tutunma var mi (orijinal wheelsOnGround). Kara: yerde. Tekne: suda. */
    protected boolean hasTraction() {
        return this.onGround();
    }

    public int getMaxTurnAngle() {
        return this.maxTurnAngle;
    }

    protected void setMaxTurnAngle(int angle) {
        this.maxTurnAngle = angle;
    }

    protected void setTurnSensitivity(int sensitivity) {
        this.turnSensitivity = sensitivity;
    }

    /** Tur 4 (ucak): surucu girdisi ve donus hassasiyeti, alt siniflar icin. */
    protected int getTurnSensitivity() {
        return this.turnSensitivity;
    }

    protected AccelerationDirection getAcceleration() {
        return this.acceleration;
    }

    protected TurnDirection getTurnDirection() {
        return this.turnDirection;
    }

    /** Tekerlek konumlari (aracin yerel x/z'si, blok biriminde). Bos = zemin etkisi yok. Kara araclari doldurur. */
    protected double[][] getWheelOffsets() {
        return new double[0][];
    }

    private enum Surface { SOLID, DIRT, SNOW, NONE }

    /**
     * Orijinal 1.16.X "Material -> yuzey" tablosu 26.3'te yok; yerine blogun SES TURU kullanilir:
     * yumusak/toprak benzeri sesler = DIRT, kar = SNOW, digerleri (tas, tahta, metal, cam...) = SOLID. Hava = NONE.
     */
    private static Surface surfaceOf(BlockState state) {
        if (state.isAir()) {
            return Surface.NONE;
        }
        SoundType s = state.getSoundType();
        if (s == SoundType.SNOW || s == SoundType.POWDER_SNOW) {
            return Surface.SNOW;
        }
        if (s == SoundType.GRASS || s == SoundType.GRAVEL || s == SoundType.SAND || s == SoundType.WOOL
                || s == SoundType.MUD || s == SoundType.SOUL_SAND || s == SoundType.SOUL_SOIL
                || s == SoundType.MOSS || s == SoundType.WET_GRASS || s == SoundType.ROOTED_DIRT) {
            return Surface.DIRT;
        }
        return Surface.SOLID;
    }

    /** Orijinal SurfaceHelper#getSurfaceModifier: her tekerlegin altindaki zemine gore tekerlek turunun carpani, ortalamasi. */
    public float getSurfaceModifier() {
        WheelType wheel = this.getWheelType();
        double[][] offsets = this.getWheelOffsets();
        if (wheel == null || offsets.length == 0) {
            return 1.0F;
        }
        double yawRad = this.getYRot() * DEG_TO_RAD;
        double fx = -Math.sin(yawRad), fz = Math.cos(yawRad); // one
        double lx = Math.cos(yawRad), lz = Math.sin(yawRad);  // yana
        int count = 0;
        float sum = 0F;
        for (double[] o : offsets) {
            double wx = this.getX() + lx * o[0] + fx * o[1];
            double wz = this.getZ() + lz * o[0] + fz * o[1];
            BlockPos pos = BlockPos.containing(wx, this.getY() - 0.2, wz);
            Surface surface = surfaceOf(this.level().getBlockState(pos));
            float mult = switch (surface) {
                case SOLID -> wheel.getRoadMultiplier();
                case DIRT -> wheel.getDirtMultiplier();
                case SNOW -> wheel.getSnowMultiplier();
                case NONE -> 1.0F;
            };
            if (surface == Surface.NONE) {
                continue;
            }
            sum += 1.0F - mult;
            count++;
        }
        return 1.0F - sum / Math.max(1F, count);
    }

    /** Orijinal PoweredVehicleEntity#updateSpeed. Yuzey carpani: tekerlek turu x zemin (getSurfaceModifier). */
    protected void updateSpeed(boolean driven) {
        float surfaceModifier = this.getSurfaceModifier();
        boolean grounded = this.hasTraction();

        // ADIM 51c SARJ (orijinal): sarj tusu birakilinca bayrak sifirlanir
        if (this.acceleration != AccelerationDirection.CHARGING) {
            this.charging = false;
        }

        if (driven) {
            if (this.canDrive()) {
                boolean chargeStart = this.canCharge() && this.acceleration == AccelerationDirection.CHARGING
                        && Math.abs(this.currentSpeed) < 0.5F;
                if (this.acceleration == AccelerationDirection.FORWARD || chargeStart || this.charging) {
                    if (!this.charging) {
                        this.charging = chargeStart;
                    }
                    if (grounded || this.canAccelerateInAir()) {
                        float max = this.getActualMaxSpeed() * surfaceModifier * this.power;
                        if (this.currentSpeed < max) {
                            this.currentSpeed += this.getModifiedAccelerationSpeed() * this.getAccelerationMultiplier();
                            if (this.currentSpeed > max) {
                                this.currentSpeed = max;
                            }
                        }
                        if (this.currentSpeed > max) {
                            this.currentSpeed *= 0.975F;
                        }
                        return;
                    }
                } else if (this.acceleration == AccelerationDirection.REVERSE) {
                    if (grounded || this.canAccelerateInAir()) {
                        float min = -(4.0F + this.getAdditionalMaxSpeed() / 2) * surfaceModifier * this.power;
                        if (this.currentSpeed > min) {
                            this.currentSpeed -= this.getModifiedAccelerationSpeed() * this.getAccelerationMultiplier();
                            if (this.currentSpeed < min) {
                                this.currentSpeed = min;
                            }
                        }
                        if (this.currentSpeed < min) {
                            this.currentSpeed *= 0.975F;
                        }
                        return;
                    }
                }
                // TODO: CHARGING (iki tus birden, burnout) - orijinalde LandVehicleEntity'de, sonra.
            }

            if (grounded || this.canAccelerateInAir()) {
                this.currentSpeed *= 0.9F;
            } else {
                this.currentSpeed *= 0.98F;
            }
        } else if (grounded) {
            this.currentSpeed *= 0.85F;
        } else {
            this.currentSpeed *= 0.98F;
        }
    }

    /** Drift (orijinal LandVehicleEntity): sadece kara araclari doldurur. */
    protected void updateDrifting(boolean driven) {
    }

    protected boolean isDrifting() {
        return false;
    }

    /** Orijinal LandVehicleEntity#additionalYaw: drift ek acisi (derece). Cizim ve romork baglantisi kullanir. */
    public float getAdditionalYaw() {
        return 0F;
    }

    public float getRenderAdditionalYaw(float partialTick) {
        return 0F;
    }

    /** Cizim icin on tekerlek acisi (orijinal renderWheelAngle); varsayilan = tekerlek acisi. */
    protected void updateRenderWheelAngle() {
        this.renderWheelAngle = this.wheelAngle;
    }

    /** Orijinal getTargetTurnAngle (VehicleHelper) + updateTurning (drift dahil). */
    protected void updateTurning(boolean driven) {
        float target;
        if (driven && this.turnDirection != TurnDirection.FORWARD) {
            int dir = this.turnDirection.getDir();
            float amount = dir * this.turnSensitivity * Math.max(0.65F, 1.0F - Math.abs(this.currentSpeed / 20F));
            if (this.isDrifting()) {
                amount *= 0.45F; // orijinal VehicleHelper#getTargetTurnAngle: driftte donus yavas
            }
            float next = this.turnAngle + amount;
            target = Math.abs(next) > this.maxTurnAngle ? this.maxTurnAngle * dir : next;
        } else {
            target = this.turnAngle * (this.isDrifting() ? 0.95F : 0.85F);
        }
        this.turnAngle = target;
        this.wheelAngle = this.turnAngle * Math.max(0.45F, 1.0F - Math.abs(this.currentSpeed / 20F));
    }

    /** Aracin turune gore yatay hareketi (vehicleMotionX/Z) ve donusu (yRot) hesaplar. */
    protected abstract void updateVehicleMotion();

    /** Tekerlek donus acisini (yuvarlanma) gunceller. Orijinal LandVehicleEntity#updateWheels. Varsayilan: tekerlek yok. */
    protected void updateWheelRotations() {
    }

    // ---------------------------------------------------------------- cizim yardimcilari (istemci)

    public float getRenderYaw(float partialTick) {
        return Mth.rotLerp(partialTick, this.prevRenderYaw, this.getYRot()) - this.getRenderAdditionalYaw(partialTick);
    }

    public float getRenderWheelAngle(float partialTick) {
        return Mth.lerp(partialTick, this.prevRenderWheelAngle, this.renderWheelAngle);
    }

    public float getRenderFrontWheelRotation(float partialTick) {
        return Mth.lerp(partialTick, this.prevFrontWheelRotation, this.frontWheelRotation);
    }

    public float getRenderRearWheelRotation(float partialTick) {
        return Mth.lerp(partialTick, this.prevRearWheelRotation, this.rearWheelRotation);
    }

    // ---------------------------------------------------------------- ozellikler

    /** Orijinal: (tekerlek degistirilebiliyorsa tekerlek takili) ve motor calisir. Anahtar go-kart icin gerekmez (kilitlenemez). */
    public boolean canDrive() {
        return (!this.canChangeWheels() || this.hasWheels()) && this.isEnginePowered();
    }

    protected boolean canAccelerateInAir() {
        return false;
    }

    /** Motor kademesinden (orijinal EngineTier degerleri). */
    protected float getAccelerationMultiplier() {
        EngineTier tier = this.getEngineTier();
        return tier != null ? tier.getAccelerationMultiplier() : 1.0F;
    }

    protected float getAdditionalMaxSpeed() {
        EngineTier tier = this.getEngineTier();
        return tier != null ? tier.getAdditionalMaxSpeed() : 0.0F;
    }

    protected float getModifiedAccelerationSpeed() {
        return this.accelerationSpeed;
    }

    public float getActualMaxSpeed() {
        return this.maxSpeed + this.getAdditionalMaxSpeed();
    }

    public void setMaxSpeed(float maxSpeed) {
        this.maxSpeed = maxSpeed;
    }

    public float getMaxSpeed() {
        return this.maxSpeed;
    }
}
