package com.mrcrayfish.vehicle;

import com.mrcrayfish.vehicle.entity.vehicle.AluminumBoatEntity;
import com.mrcrayfish.vehicle.entity.vehicle.AtvEntity;
import com.mrcrayfish.vehicle.entity.vehicle.BumperCarEntity;
import com.mrcrayfish.vehicle.entity.vehicle.DirtBikeEntity;
import com.mrcrayfish.vehicle.entity.vehicle.MiniBikeEntity;
import com.mrcrayfish.vehicle.entity.vehicle.MopedEntity;
import com.mrcrayfish.vehicle.entity.vehicle.LawnMowerEntity;
import com.mrcrayfish.vehicle.entity.vehicle.MiniBusEntity;
import com.mrcrayfish.vehicle.entity.vehicle.ShoppingCartEntity;
import com.mrcrayfish.vehicle.entity.vehicle.TractorEntity;
import com.mrcrayfish.vehicle.entity.vehicle.DuneBuggyEntity;
import com.mrcrayfish.vehicle.entity.vehicle.GoKartEntity;
import com.mrcrayfish.vehicle.entity.vehicle.GolfCartEntity;
import com.mrcrayfish.vehicle.entity.vehicle.JetSkiEntity;
import com.mrcrayfish.vehicle.entity.vehicle.SpeedBoatEntity;
import com.mrcrayfish.vehicle.entity.vehicle.OffRoaderEntity;
import com.mrcrayfish.vehicle.entity.vehicle.SmartCarEntity;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;

/** Varlik turleri. Boyutlar orijinal 1.16.X ModEntities'ten (go-kart 1.5 x 0.5). */
public final class ModEntities {
    private ModEntities() {}

    public static final EntityType<GoKartEntity> GO_KART = register("go_kart",
            EntityType.Builder.<GoKartEntity>of(GoKartEntity::new, MobCategory.MISC)
                    .sized(1.5F, 0.5F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** ATV: orijinal boyut 1.5 x 1.0. Koltuklar (tum araclar) ayar dosyasindan: VehicleEntity#getPassengerAttachmentPoint. */
    public static final EntityType<AtvEntity> ATV = register("atv",
            EntityType.Builder.<AtvEntity>of(AtvEntity::new, MobCategory.MISC)
                    .sized(1.8F, 1.0F) // orijinal 1.5 (ADIM 14)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Golf arabasi: orijinal boyut 2.0 x 1.0. */
    public static final EntityType<GolfCartEntity> GOLF_CART = register("golf_cart",
            EntityType.Builder.<GolfCartEntity>of(GolfCartEntity::new, MobCategory.MISC)
                    .sized(2.4F, 1.0F) // orijinal 2.0 (ADIM 14)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Arazi araci: orijinal boyut 2.0 x 1.0. */
    public static final EntityType<OffRoaderEntity> OFF_ROADER = register("off_roader",
            EntityType.Builder.<OffRoaderEntity>of(OffRoaderEntity::new, MobCategory.MISC)
                    .sized(2.6F, 1.0F) // orijinal 2.0 (ADIM 14)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Smart car: orijinal boyut 1.85 x 1.15. */
    public static final EntityType<SmartCarEntity> SMART_CAR = register("smart_car",
            EntityType.Builder.<SmartCarEntity>of(SmartCarEntity::new, MobCategory.MISC)
                    .sized(2.2F, 1.15F) // orijinal 1.85 (ADIM 14)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Buggy (dune buggy): orijinal boyut 0.75 x 0.75. */
    public static final EntityType<DuneBuggyEntity> DUNE_BUGGY = register("dune_buggy",
            EntityType.Builder.<DuneBuggyEntity>of(DuneBuggyEntity::new, MobCategory.MISC)
                    .sized(0.75F, 0.75F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Aluminyum tekne: orijinal boyut 2.25 x 0.875. */
    public static final EntityType<AluminumBoatEntity> ALUMINUM_BOAT = register("aluminum_boat",
            EntityType.Builder.<AluminumBoatEntity>of(AluminumBoatEntity::new, MobCategory.MISC)
                    .sized(2.6F, 0.875F) // orijinal 2.25 (ADIM 14)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Hiz teknesi: orijinal boyut 1.5 x 1.0 (ADIM 15: genisletilmedi). */
    public static final EntityType<SpeedBoatEntity> SPEED_BOAT = register("speed_boat",
            EntityType.Builder.<SpeedBoatEntity>of(SpeedBoatEntity::new, MobCategory.MISC)
                    .sized(1.5F, 1.0F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Jet ski: orijinal boyut 1.5 x 1.0 (ADIM 15: genisletilmedi). */
    public static final EntityType<JetSkiEntity> JET_SKI = register("jet_ski",
            EntityType.Builder.<JetSkiEntity>of(JetSkiEntity::new, MobCategory.MISC)
                    .sized(1.5F, 1.0F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Carpisan araba 1.5 x 1.0 (ADIM 16: orijinal boyut, genisletilmedi). */
    public static final EntityType<BumperCarEntity> BUMPER_CAR = register("bumper_car",
            EntityType.Builder.<BumperCarEntity>of(BumperCarEntity::new, MobCategory.MISC)
                    .sized(1.5F, 1.0F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Cim bicme makinesi 1.2 x 1.0 (ADIM 16: orijinal boyut, genisletilmedi). */
    public static final EntityType<LawnMowerEntity> LAWN_MOWER = register("lawn_mower",
            EntityType.Builder.<LawnMowerEntity>of(LawnMowerEntity::new, MobCategory.MISC)
                    .sized(1.2F, 1.0F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Traktor 1.5 x 1.5 (ADIM 16: orijinal boyut, genisletilmedi). */
    public static final EntityType<TractorEntity> TRACTOR = register("tractor",
            EntityType.Builder.<TractorEntity>of(TractorEntity::new, MobCategory.MISC)
                    .sized(1.5F, 1.5F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Market arabasi 1.0 x 1.0 (ADIM 16: orijinal boyut, genisletilmedi). */
    public static final EntityType<ShoppingCartEntity> SHOPPING_CART = register("shopping_cart",
            EntityType.Builder.<ShoppingCartEntity>of(ShoppingCartEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Minibus 2.0 x 2.0 (ADIM 16: orijinal boyut, genisletilmedi). */
    public static final EntityType<MiniBusEntity> MINI_BUS = register("mini_bus",
            EntityType.Builder.<MiniBusEntity>of(MiniBusEntity::new, MobCategory.MISC)
                    .sized(2.0F, 2.0F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Moped 1.0 x 1.0 (ADIM 16: orijinal boyut, genisletilmedi). */
    public static final EntityType<MopedEntity> MOPED = register("moped",
            EntityType.Builder.<MopedEntity>of(MopedEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Mini bike 1.0 x 1.0 (ADIM 16: orijinal boyut, genisletilmedi). */
    public static final EntityType<MiniBikeEntity> MINI_BIKE = register("mini_bike",
            EntityType.Builder.<MiniBikeEntity>of(MiniBikeEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    /** Dirt bike 1.0 x 1.5 (ADIM 16: orijinal boyut, genisletilmedi). */
    public static final EntityType<DirtBikeEntity> DIRT_BIKE = register("dirt_bike",
            EntityType.Builder.<DirtBikeEntity>of(DirtBikeEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.5F)
                    .clientTrackingRange(10)
                    .updateInterval(1)
                    .fireImmune());

    // Tur 4: romorklar (orijinal boyutlar, genisletilmedi)
    public static final EntityType<com.mrcrayfish.vehicle.entity.trailer.VehicleEntityTrailer> VEHICLE_TRAILER = register("vehicle_trailer",
            EntityType.Builder.<com.mrcrayfish.vehicle.entity.trailer.VehicleEntityTrailer>of(com.mrcrayfish.vehicle.entity.trailer.VehicleEntityTrailer::new, MobCategory.MISC)
                    .sized(1.5F, 0.75F).clientTrackingRange(10).updateInterval(1).fireImmune());
    public static final EntityType<com.mrcrayfish.vehicle.entity.trailer.StorageTrailerEntity> STORAGE_TRAILER = register("storage_trailer",
            EntityType.Builder.<com.mrcrayfish.vehicle.entity.trailer.StorageTrailerEntity>of(com.mrcrayfish.vehicle.entity.trailer.StorageTrailerEntity::new, MobCategory.MISC)
                    .sized(1.0F, 1.0F).clientTrackingRange(10).updateInterval(1).fireImmune());
    public static final EntityType<com.mrcrayfish.vehicle.entity.trailer.FluidTrailerEntity> FLUID_TRAILER = register("fluid_trailer",
            EntityType.Builder.<com.mrcrayfish.vehicle.entity.trailer.FluidTrailerEntity>of(com.mrcrayfish.vehicle.entity.trailer.FluidTrailerEntity::new, MobCategory.MISC)
                    .sized(1.5F, 1.5F).clientTrackingRange(10).updateInterval(1).fireImmune());
    public static final EntityType<com.mrcrayfish.vehicle.entity.trailer.SeederTrailerEntity> SEEDER = register("seeder",
            EntityType.Builder.<com.mrcrayfish.vehicle.entity.trailer.SeederTrailerEntity>of(com.mrcrayfish.vehicle.entity.trailer.SeederTrailerEntity::new, MobCategory.MISC)
                    .sized(1.5F, 1.0F).clientTrackingRange(10).updateInterval(1).fireImmune());
    public static final EntityType<com.mrcrayfish.vehicle.entity.trailer.FertilizerTrailerEntity> FERTILIZER = register("fertilizer",
            EntityType.Builder.<com.mrcrayfish.vehicle.entity.trailer.FertilizerTrailerEntity>of(com.mrcrayfish.vehicle.entity.trailer.FertilizerTrailerEntity::new, MobCategory.MISC)
                    .sized(1.5F, 1.0F).clientTrackingRange(10).updateInterval(1).fireImmune());

    /** Spor ucagi (Tur 4): orijinal boyut 3.0 x 1.6875. */
    public static final EntityType<com.mrcrayfish.vehicle.entity.vehicle.SportsPlaneEntity> SPORTS_PLANE = register("sports_plane",
            EntityType.Builder.<com.mrcrayfish.vehicle.entity.vehicle.SportsPlaneEntity>of(com.mrcrayfish.vehicle.entity.vehicle.SportsPlaneEntity::new, MobCategory.MISC)
                    .sized(3.0F, 1.6875F).clientTrackingRange(10).updateInterval(1).fireImmune());

    private static <T extends Entity> EntityType<T> register(String name, EntityType.Builder<T> builder) {
        ResourceKey<EntityType<?>> key = ResourceKey.create(Registries.ENTITY_TYPE, VehicleMod.id(name));
        return Registry.register(BuiltInRegistries.ENTITY_TYPE, key, builder.build(key));
    }

    /** Sinif yuklemesini tetikler. */
    public static void init() {}
}

