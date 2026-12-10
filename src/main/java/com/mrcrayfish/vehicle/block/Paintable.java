package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModItems;
import com.mrcrayfish.vehicle.ModSounds;
import java.util.function.IntConsumer;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import net.minecraft.world.level.Level;

/**
 * Boyanabilir blok varligi (is tezgahi, benzin pompasi). YENI OZELLIK (kullanici istedi; orijinalde bu bloklar boyanamaz):
 * sprey kutusuyla sag tik = sari/turuncu govde kisimlari kutunun rengini alir. Renk blok kirilinca esyada (DYED_COLOR) korunur,
 * esya yerlestirilince geri gelir; yeni renkle tekrar boyanarak degistirilebilir.
 */
public interface Paintable {
    /** Boyanmamis (orijinal) turuncu; kaplama dokusu bu renge gore gri tonlanmistir. */
    int DEFAULT_COLOR = 0xFFC26A;

    /** Boya rengi (0xRRGGBB) ya da -1 (boyanmamis = orijinal turuncu). */
    int getPaint();

    void setPaint(int rgb);

    /** Gorunen renk (boyanmamissa orijinal turuncu). */
    static int effective(int paint) {
        return paint < 0 ? DEFAULT_COLOR : paint;
    }

    /** Sprey kutusuyla sag tik (sunucuda): renkli ve puskurtmesi kalan kutu rengi degistirirse boyar, 1 puskurtme harcar. */
    static InteractionResult useCan(Level level, BlockPos pos, ItemStack can, int currentPaint, IntConsumer setter) {
        if (level.isClientSide() || !can.is(ModItems.SPRAY_CAN)) {
            return InteractionResult.SUCCESS;
        }
        DyedItemColor dyed = can.get(DataComponents.DYED_COLOR);
        if (dyed != null && can.getDamageValue() < can.getMaxDamage()) {
            int color = dyed.rgb() & 0xFFFFFF;
            if (effective(currentPaint) != color) {
                setter.accept(color);
                level.playSound(null, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5,
                        ModSounds.ITEM_SPRAY_CAN_SPRAY, SoundSource.PLAYERS, 1.0F, 1.0F);
                can.setDamageValue(can.getDamageValue() + 1);
            }
        }
        return InteractionResult.SUCCESS;
    }
}