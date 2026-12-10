package com.mrcrayfish.vehicle.client.screen;

import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.block.FluidMixerBlockEntity;
import com.mrcrayfish.vehicle.fluid.FluidRecipes;
import com.mrcrayfish.vehicle.inventory.FluidMixerMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;

/**
 * Sivi karistirici ekrani (orijinal FluidMixerScreen, ayni olculer ve ayni animasyon): 176x180, iki kucuk giris deposu (29 piksel),
 * buyuk cikis deposu (59 piksel), yakit alevi ve karistirma animasyonu (iki sivi borudan birlesip Fuelium'a doner).
 */
public class FluidMixerScreen extends AbstractContainerScreen<FluidMixerMenu> {
    private static final Identifier GUI = VehicleMod.id("textures/gui/fluid_mixer.png");

    public FluidMixerScreen(FluidMixerMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 180);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        if (this.isHovering(33, 17, 16, 29, mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, FluidGui.tankTooltip(this.menu.getBlazeFluid(), this.menu.getBlazeLevel(),
                    FluidMixerBlockEntity.INPUT_CAPACITY), mouseX, mouseY);
        }
        if (this.isHovering(33, 52, 16, 29, mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, FluidGui.tankTooltip(this.menu.getEnderSapFluid(), this.menu.getEnderSapLevel(),
                    FluidMixerBlockEntity.INPUT_CAPACITY), mouseX, mouseY);
        }
        if (this.isHovering(151, 20, 16, 59, mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, FluidGui.tankTooltip(this.menu.getFueliumFluid(), this.menu.getFueliumLevel(),
                    FluidMixerBlockEntity.OUTPUT_CAPACITY), mouseX, mouseY);
        }
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int startX = this.leftPos;
        int startY = this.topPos;

        g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX, startY, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);

        // Yakit alevi
        int fuelMax = this.menu.getFuelMaxProgress();
        int remainingFuel = fuelMax > 0 ? (int) (14 * (this.menu.getRemainingFuel() / (double) fuelMax)) : 0;
        g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX + 9, startY + 31 + 14 - remainingFuel, 176.0F, (float) (14 - remainingFuel), 14, remainingFuel + 1, 256, 256);

        FluidRecipes.Mix recipe = this.menu.getActiveRecipe();
        if (recipe != null) {
            int blazeColorRGB = FluidRecipes.averageColor(this.menu.getBlazeFluid());
            int sapColorRGB = FluidRecipes.averageColor(this.menu.getEnderSapFluid());
            int blazeColor = (130 << 24) | blazeColorRGB;
            int sapColor = (130 << 24) | sapColorRGB;
            int redBlaze = blazeColor >> 16 & 255;
            int greenBlaze = blazeColor >> 8 & 255;
            int blueBlaze = blazeColor & 255;
            int redSap = sapColor >> 16 & 255;
            int greenSap = sapColor >> 8 & 255;
            int blueSap = sapColor & 255;
            int startColorRGB = ((((redBlaze + redSap) / 2) & 255) << 16)
                    | ((((greenBlaze + greenSap) / 2) & 255) << 8) | ((((blueBlaze + blueSap) / 2) & 255));
            int startColor = (130 << 24) | startColorRGB;
            int fluidColor = (130 << 24) | FluidRecipes.averageColor(recipe.result());
            double extractionPercentage = this.menu.getExtractionProgress() / (double) FluidMixerBlockEntity.MIX_TIME;

            double lenghtItem = 76;
            double lenghtHorizontal = 12;
            double lenghtVerticle = 8;
            double lenghtNode = 10;
            double lenghtTotal = lenghtItem + lenghtHorizontal + lenghtVerticle + lenghtNode * 2;
            double percentageStart = 0;

            double percentageHorizontal = Mth.clamp((extractionPercentage - percentageStart) / (lenghtHorizontal / lenghtTotal), 0, 1);
            int left = startX + 51;
            int top = startY + 27;
            FluidGui.fillHorizontalGradient(g, left, top, (int) (left + 12 * percentageHorizontal), top + 8, blazeColor, blazeColor);
            top += 36;
            FluidGui.fillHorizontalGradient(g, left, top, (int) (left + 12 * percentageHorizontal), top + 8, sapColor, sapColor);
            percentageStart += lenghtHorizontal / lenghtTotal;

            left += 12;
            top -= 37;
            int colorFade;
            if (extractionPercentage >= percentageStart) {
                int alpha = (int) (130 * Mth.clamp((extractionPercentage - percentageStart) / (lenghtNode / lenghtTotal), 0, 1));
                colorFade = (alpha << 24) | blazeColorRGB;
                FluidGui.fillHorizontalGradient(g, left, top, left + 10, top + 10, colorFade, colorFade);
                colorFade = (alpha << 24) | sapColorRGB;
                top += 36;
                FluidGui.fillHorizontalGradient(g, left, top, left + 10, top + 10, colorFade, colorFade);
            }
            percentageStart += lenghtNode / lenghtTotal;

            left += 1;
            top -= 26;
            if (extractionPercentage >= percentageStart) {
                double percentageVerticle = Mth.clamp((extractionPercentage - percentageStart) / (lenghtVerticle / lenghtTotal), 0, 1);
                FluidGui.fillHorizontalGradient(g, left, top, left + 8, (int) (top + 8 * percentageVerticle), blazeColor, blazeColor);
                top += 26;
                FluidGui.fillHorizontalGradient(g, left, (int) (top - 8 * percentageVerticle), left + 8, top, sapColor, sapColor);
            }
            percentageStart += lenghtVerticle / lenghtTotal;

            left -= 1;
            top -= 18;
            if (extractionPercentage >= percentageStart) {
                int alpha = (int) (130 * Mth.clamp((extractionPercentage - percentageStart) / (lenghtNode / lenghtTotal), 0, 1));
                colorFade = (alpha << 24) | startColorRGB;
                FluidGui.fillHorizontalGradient(g, left, top, left + 10, top + 10, colorFade, colorFade);
            }
            percentageStart += lenghtNode / lenghtTotal;

            if (extractionPercentage >= percentageStart) {
                left = startX + 73;
                top = startY + 36;
                int right = left + 76;
                int bottom = top + 26;
                double percentageItem = Mth.clamp((extractionPercentage - percentageStart) / (lenghtItem / lenghtTotal), 0, 1);
                FluidGui.fillHorizontalGradient(g, left, top, right, bottom, startColor, fluidColor);
                g.blit(RenderPipelines.GUI_TEXTURED, GUI, left, top, 176.0F, 14.0F, 76, 26, 256, 256);
                int extractionProgress = (int) (76 * percentageItem + 1);
                if (extractionProgress < 76) {
                    g.blit(RenderPipelines.GUI_TEXTURED, GUI, left + extractionProgress, top, (float) (73 + extractionProgress), 36.0F,
                            76 - extractionProgress, 26, 256, 256);
                }
            }
        }

        this.drawSmallFluidTank(g, this.menu.getBlazeFluid(), startX + 33, startY + 17,
                this.menu.getBlazeLevel() / (double) FluidMixerBlockEntity.INPUT_CAPACITY);
        this.drawSmallFluidTank(g, this.menu.getEnderSapFluid(), startX + 33, startY + 52,
                this.menu.getEnderSapLevel() / (double) FluidMixerBlockEntity.INPUT_CAPACITY);
        FluidGui.drawFluidTank(g, this.menu.getFueliumFluid(), startX + 151, startY + 20,
                this.menu.getFueliumLevel() / (double) FluidMixerBlockEntity.OUTPUT_CAPACITY, 59);
        g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX + 151, startY + 20, 176.0F, 44.0F, 16, 59, 256, 256);
    }

    private void drawSmallFluidTank(GuiGraphicsExtractor g, String fluid, int x, int y, double level) {
        FluidGui.drawFluidTank(g, fluid, x, y, level, 29);
        g.blit(RenderPipelines.GUI_TEXTURED, GUI, x, y, 176.0F, 44.0F, 16, 29, 256, 256);
    }
}
