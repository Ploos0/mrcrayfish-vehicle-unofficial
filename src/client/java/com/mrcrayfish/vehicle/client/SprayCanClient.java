package com.mrcrayfish.vehicle.client;

import com.mojang.blaze3d.platform.InputConstants;
import com.mrcrayfish.vehicle.ModItems;
import com.mrcrayfish.vehicle.ModSounds;
import com.mrcrayfish.vehicle.item.SprayCanItem;
import net.fabricmc.fabric.api.client.item.v1.ItemTooltipCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.FormattedText;
import net.minecraft.network.chat.Style;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;

/**
 * Sprey boya istemci tarafi (orijinal SprayCanItem#appendHoverText + SprayCanHandler):
 * - Ipucu: renk varsa mavi "#RRGGBB", yoksa kirmizi "No Color"; SHIFT basiliyken aciklama (150 piksel genislikte, gri).
 * - Kutuyu sicak cubukta secince "salla" sesi (perde = 0.85 + 0.15 * kalan puskurtme orani, ses 0.75).
 */
public final class SprayCanClient {
    private SprayCanClient() {}

    private static int lastSlot = -1;

    public static void init() {
        ItemTooltipCallback.EVENT.register((stack, context, flag, lines) -> {
            if (!(stack.getItem() instanceof SprayCanItem)) {
                return;
            }
            if (InputConstants.isKeyDown(InputConstants.KEY_LSHIFT) || InputConstants.isKeyDown(InputConstants.KEY_RSHIFT)) {
                addDyeNames(stack, lines);
                for (FormattedText line : Minecraft.getInstance().font.getSplitter().splitLines(
                        Component.translatable("item.vehicle.spray_can.info"), 150, Style.EMPTY)) {
                    lines.add(Component.literal(line.getString()).withStyle(ChatFormatting.GRAY));
                }
            } else {
                if (SprayCanItem.hasColor(stack)) {
                    lines.add(Component.literal(String.format("#%06X", SprayCanItem.getColor(stack))).withStyle(ChatFormatting.BLUE));
                } else {
                    lines.add(Component.translatable("item.vehicle.spray_can.empty").withStyle(ChatFormatting.RED));
                }
                lines.add(Component.translatable("vehicle.info_help").withStyle(ChatFormatting.YELLOW));
            }
        });
    }

    /** Yeni ozellik: kutuya karistirilan boyalarin adlari ("Boyalar: Red x2, Yellow"). */
    private static void addDyeNames(ItemStack stack, java.util.List<Component> lines) {
        String names = SprayCanItem.getDyeNames(stack);
        if (names.isEmpty()) {
            return;
        }
        java.util.Map<String, Integer> counts = new java.util.LinkedHashMap<>();
        for (String name : names.split(",")) {
            counts.merge(name, 1, Integer::sum);
        }
        net.minecraft.network.chat.MutableComponent list = Component.empty();
        boolean first = true;
        for (java.util.Map.Entry<String, Integer> e : counts.entrySet()) {
            if (!first) {
                list.append(Component.literal(", "));
            }
            first = false;
            list.append(Component.translatable("color.minecraft." + e.getKey()));
            if (e.getValue() > 1) {
                list.append(Component.literal(" x" + e.getValue()));
            }
        }
        lines.add(Component.translatable("item.vehicle.spray_can.dyes", list).withStyle(ChatFormatting.AQUA));
    }
    /** Orijinal SprayCanHandler#onClientTick (her tick; sadece secili yuva degisince). */
    public static void onClientTick(Minecraft mc) {
        Player player = mc.player;
        if (player == null) {
            return;
        }
        int slot = player.getInventory().getSelectedSlot();
        if (lastSlot == slot) {
            return;
        }
        lastSlot = slot;
        ItemStack held = player.getInventory().getSelectedItem();
        if (held.isEmpty() || !held.is(ModItems.SPRAY_CAN)) {
            return;
        }
        float pitch = 0.85F + 0.15F * SprayCanItem.getRemainingFraction(held);
        mc.getSoundManager().play(SimpleSoundInstance.forUI(ModSounds.ITEM_SPRAY_CAN_SHAKE, pitch, 0.75F));
    }
}
