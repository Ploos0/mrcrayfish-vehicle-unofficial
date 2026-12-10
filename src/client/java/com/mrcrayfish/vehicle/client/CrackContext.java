package com.mrcrayfish.vehicle.client;

import net.minecraft.client.renderer.item.ItemStackRenderState;
import java.lang.reflect.Field;
import java.util.HashMap;
import java.util.Map;

/** ADIM 50: hasar catlagi cizimi icin o an cizilen aracin govde modeli ve asamasi (VehicleShakeDispatcherMixin ayarlar). */
public final class CrackContext {
    private CrackContext() {}

    public static ItemStackRenderState body;
    public static int stage; // 0 = catlak yok, 1..9

    private static final Map<Class<?>, Field> FIELDS = new HashMap<>();

    public static void begin(Object state, int crackStage) {
        body = null;
        stage = 0;
        if (crackStage <= 0) {
            return;
        }
        try {
            Field f = FIELDS.computeIfAbsent(state.getClass(), c -> {
                try {
                    return c.getField("body");
                } catch (ReflectiveOperationException e) {
                    return null;
                }
            });
            if (f != null && f.get(state) instanceof ItemStackRenderState s) {
                body = s;
                stage = crackStage;
            }
        } catch (ReflectiveOperationException ignored) {
            // catlak cizilmez
        }
    }

    public static void end() {
        body = null;
        stage = 0;
    }
}
