package com.mrcrayfish.vehicle.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mrcrayfish.vehicle.VehicleConfig;
import com.mrcrayfish.vehicle.item.EngineItem;
import com.mrcrayfish.vehicle.item.JerryCanItem;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.locale.Language;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.Identifier;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;

import java.util.List;

/**
 * Esya ipuclari (orijinal appendHoverText'ler: HammerItem, WrenchItem, KeyItem, JerryCanItem, EngineItem, FuelDrumBlock,
 * ObjectBlock, ItemTrafficCone): SHIFT basiliyken aciklama (150 piksel, gri); degilken "Hold SHIFT for Info" (sari).
 * Motor: ivme + ek azami hiz. Bidon ve varil: sivi adi (mavi) + "miktar / kapasite mb" (gri) ya da "Empty" (kirmizi).
 * Sprey kutusu ve arac sandigi kendi yerinde (SprayCanClient / VehicleCrateBlock).
 */
public final class ItemTooltips {
    private ItemTooltips() {}

    public static void init() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            Identifier id = BuiltInRegistries.ITEM.getKey(stack.getItem());
            if (!"vehicle".equals(id.getNamespace())) {
                return;
            }
            String path = id.getPath();
            if (path.equals("spray_can") || path.equals("vehicle_crate")) {
                return;
            }

            if (stack.getItem() instanceof EngineItem engine) {
                lines.add(Component.translatable("vehicle.engine_info.acceleration").append(": ").withStyle(ChatFormatting.YELLOW)
                        .append(Component.literal(engine.getEngineTier().getAccelerationMultiplier() + "x").withStyle(ChatFormatting.GRAY)));
                lines.add(Component.translatable("vehicle.engine_info.additional_max_speed").append(": ").withStyle(ChatFormatting.YELLOW)
                        .append(Component.literal(engine.getEngineTier().getAdditionalMaxSpeed() + "bps").withStyle(ChatFormatting.GRAY)));
                return;
            }

            String infoPath = path.equals("industrial_fuel_drum") ? "fuel_drum" : path;
            String infoKey = "item.vehicle." + infoPath + ".info";
            if (!Language.getInstance().has(infoKey)) {
                infoKey = "block.vehicle." + infoPath + ".info";
                if (!Language.getInstance().has(infoKey)) {
                    return;
                }
            }

            if (InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT)) {
                for (FormattedText line : Minecraft.getInstance().font.getSplitter().splitLines(
                        Component.translatable(infoKey), 150, Style.EMPTY)) {
                    lines.add(Component.literal(line.getString()).withStyle(ChatFormatting.GRAY));
                }
                return;
            }

            if (stack.getItem() instanceof JerryCanItem can) {
                int fuel = JerryCanItem.getFuel(stack);
                if (fuel > 0) {
                    lines.add(Component.translatable("fluid.vehicle.fuelium").withStyle(ChatFormatting.BLUE));
                    lines.add(Component.literal(fuel + " / " + can.getCapacity() + "mb").withStyle(ChatFormatting.GRAY));
                } else {
                    lines.add(Component.translatable("item.vehicle.jerry_can.empty").withStyle(ChatFormatting.RED));
                }
            } else if (path.equals("fuel_drum") || path.equals("industrial_fuel_drum")) {
                addDrumFluid(stack, path.equals("fuel_drum") ? VehicleConfig.FUEL_DRUM_CAPACITY : VehicleConfig.INDUSTRIAL_FUEL_DRUM_CAPACITY, lines);
            }
            lines.add(Component.translatable("vehicle.info_help").withStyle(ChatFormatting.YELLOW));
        });
    }

    private static void addDrumFluid(ItemStack stack, int capacity, List<Component> lines) {
        CustomData data = stack.get(DataComponents.CUSTOM_DATA);
        if (data == null) {
            return;
        }
        CompoundTag tag = data.copyTag();
        String fluid = tag.getStringOr("Fluid", "");
        int amount = tag.getIntOr("Amount", 0);
        if (fluid.isEmpty() || amount <= 0) {
            return;
        }
        // "vehicle:fuelium" -> "fluid.vehicle.fuelium"
        lines.add(Component.translatable("fluid." + fluid.replace(':', '.')).withStyle(ChatFormatting.BLUE));
        lines.add(Component.literal(amount + " / " + capacity + "mb").withStyle(ChatFormatting.GRAY));
    }
}
