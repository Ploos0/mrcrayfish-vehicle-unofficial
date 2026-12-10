package com.mrcrayfish.vehicle.client.screen;

import com.mrcrayfish.vehicle.VehicleMod;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.narration.NarrationElementOutput;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;

/**
 * Kucuk isaret kutusu (orijinal client/screen/CheckBox): 8x8 kutu, isaretliyken kutunun ustunden tik isareti (9x8) cikar,
 * sagina yazi cizilir (x + 12). Doku: textures/gui/components.png.
 */
public class CheckBox extends AbstractWidget {
    private static final Identifier GUI = VehicleMod.id("textures/gui/components.png");

    private boolean toggled = false;

    public CheckBox(int left, int top, Component title) {
        super(left, top, 8, 8, title);
    }

    public void setToggled(boolean toggled) {
        this.toggled = toggled;
    }

    public boolean isToggled() {
        return this.toggled;
    }

    @Override
    protected void extractWidgetRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        g.blit(RenderPipelines.GUI_TEXTURED, GUI, this.getX(), this.getY(), 0.0F, 0.0F, 8, 8, 256, 256);
        if (this.toggled) {
            g.blit(RenderPipelines.GUI_TEXTURED, GUI, this.getX(), this.getY() - 1, 8.0F, 0.0F, 9, 8, 256, 256);
        }
        g.text(Minecraft.getInstance().font, this.getMessage().getString(), this.getX() + 12, this.getY(), 0xFFFFFFFF, false);
    }

    @Override
    public void onClick(MouseButtonEvent event, boolean doubleClick) {
        this.toggled = !this.toggled;
    }

    @Override
    protected void updateWidgetNarration(NarrationElementOutput output) {
        this.defaultButtonNarrationText(output);
    }
}
