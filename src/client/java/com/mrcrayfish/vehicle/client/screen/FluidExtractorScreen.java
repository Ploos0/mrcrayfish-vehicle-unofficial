package com.mrcrayfish.vehicle.client.screen;

import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.block.FluidExtractorBlockEntity;
import com.mrcrayfish.vehicle.fluid.FluidRecipes;
import com.mrcrayfish.vehicle.inventory.FluidExtractorMenu;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.player.Inventory;

/**
 * Sivi cikarici ekrani (orijinal FluidExtractorScreen, ayni olculer): 176x166, yakit alevi, ilerleme oku (sivi rengine boyanir),
 * sagda sivi sutunu (59 piksel) ve uzerine gelince sivi adi + miktar.
 */
public class FluidExtractorScreen extends AbstractContainerScreen<FluidExtractorMenu> {
    private static final Identifier GUI = VehicleMod.id("textures/gui/fluid_extractor.png");

    public FluidExtractorScreen(FluidExtractorMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 166);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        if (this.isHovering(127, 14, 16, 59, mouseX, mouseY)) {
            g.setComponentTooltipForNextFrame(this.font, FluidGui.tankTooltip(this.menu.getFluidName(), this.menu.getFluidLevel(),
                    FluidExtractorBlockEntity.CAPACITY), mouseX, mouseY);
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
        g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX + 64, startY + 53 + 14 - remainingFuel, 176.0F, (float) (14 - remainingFuel), 14, remainingFuel + 1, 256, 256);

        // Ilerleme oku
        FluidRecipes.Extract recipe = this.menu.getActiveRecipe();
        if (recipe != null) {
            int left = startX + 93 + 1;
            int top = startY + 34;
            int right = left + 23 - 1;
            int bottom = top + 16;
            int fluidColor = (255 << 24) | FluidRecipes.averageColor(recipe.fluid());
            FluidGui.fillHorizontalGradient(g, left, top, right, bottom, -1, fluidColor);
            g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX + 93, startY + 34, 176.0F, 14.0F, 23, 16, 256, 256);
            double extractionPercentage = this.menu.getExtractionProgress() / (double) FluidExtractorBlockEntity.EXTRACT_TIME;
            int extractionProgress = (int) (22 * extractionPercentage + 1);
            if (extractionProgress < 23) {
                g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX + 93 + extractionProgress, startY + 34, (float) (93 + extractionProgress), 34.0F,
                        23 - extractionProgress, 17, 256, 256);
            }
        }

        // Sivi sutunu
        FluidGui.drawFluidTank(g, this.menu.getFluidName(), startX + 127, startY + 14,
                this.menu.getFluidLevel() / (double) FluidExtractorBlockEntity.CAPACITY, 59);
        g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX + 127, startY + 14, 176.0F, 44.0F, 16, 59, 256, 256);
    }
}
