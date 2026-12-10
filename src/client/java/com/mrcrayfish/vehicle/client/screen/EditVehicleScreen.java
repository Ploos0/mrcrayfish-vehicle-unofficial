package com.mrcrayfish.vehicle.client.screen;

import com.google.common.collect.Lists;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.entity.EngineTier;
import com.mrcrayfish.vehicle.entity.EngineType;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import com.mrcrayfish.vehicle.entity.WheelType;
import com.mrcrayfish.vehicle.inventory.EditVehicleMenu;
import com.mrcrayfish.vehicle.item.EngineItem;
import com.mrcrayfish.vehicle.item.WheelItem;
import net.minecraft.ChatFormatting;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.DyedItemColor;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Arac duzenleme ekrani (orijinal client/screen/EditVehicleScreen, ayni olculer ve konumlar): 176x184, motor ve tekerlek yuvalari
 * (gerekli olmayan yuvada capraz isareti ve "Not applicable"), ortada 142x70'lik arac penceresi:
 * sol tik surukle = tasi, sag tik surukle = dondur, tekerlek = yakinlastir. Yuvaya motor / tekerlek konunca pencerede araca takilir.
 */
public class EditVehicleScreen extends AbstractContainerScreen<EditVehicleMenu> {
    private static final Identifier GUI = VehicleMod.id("textures/gui/edit_vehicle.png");

    private static final int WIN_X = 26;
    private static final int WIN_Y = 17;
    private static final int WIN_W = 142;
    private static final int WIN_H = 70;

    private final VehicleProperties properties;
    private final VehicleEntity preview;

    private boolean showHelp = true;
    private int windowZoom = 10;
    private int windowX;
    private int windowY;
    private float windowRotationX;
    private float windowRotationY;
    private boolean mouseGrabbed;
    private int mouseGrabbedButton;
    private int mouseClickedX;
    private int mouseClickedY;

    public EditVehicleScreen(EditVehicleMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 176, 184);
        this.inventoryLabelY = this.imageHeight - 96 + 2;
        PoweredVehicleEntity vehicle = menu.getVehicle();
        String name = vehicle != null ? net.minecraft.core.registries.BuiltInRegistries.ENTITY_TYPE.getKey(vehicle.getType()).getPath() : "atv";
        this.properties = VehicleProperties.get(name);
        VehicleEntity created = null;
        if (vehicle != null && this.minecraft != null && this.minecraft.level != null
                && vehicle.getType().create(this.minecraft.level, EntitySpawnReason.LOAD) instanceof VehicleEntity v) {
            created = v;
            created.setId(-8000);
            created.setColor(vehicle.getColor());
        }
        this.preview = created;
    }

    private ItemStack slotItem(int slot) {
        return this.menu.getSlot(slot).getItem();
    }

    /** Onizleme araci yuvalardaki parcalari takar. */
    @Override
    protected void containerTick() {
        super.containerTick();
        if (this.preview instanceof PoweredVehicleEntity powered) {
            EngineTier tier = null;
            ItemStack engine = this.slotItem(0);
            if (engine.getItem() instanceof EngineItem item && item.getEngineTier() instanceof EngineTier t) {
                tier = t;
            }
            WheelType wheels = null;
            int color = -1;
            ItemStack wheel = this.slotItem(1);
            if (wheel.getItem() instanceof WheelItem item && item.getWheelType() instanceof WheelType w) {
                wheels = w;
                DyedItemColor dyed = wheel.get(DataComponents.DYED_COLOR);
                color = dyed != null ? dyed.rgb() & 0xFFFFFF : -1;
            }
            powered.installParts(tier, wheels, color);
        }
    }

    private boolean inWindow(double x, double y) {
        return x >= this.leftPos + WIN_X && x < this.leftPos + WIN_X + WIN_W && y >= this.topPos + WIN_Y && y < this.topPos + WIN_Y + WIN_H;
    }

    @Override
    public boolean mouseScrolled(double mouseX, double mouseY, double scrollX, double scrollY) {
        if (this.inWindow(mouseX, mouseY)) {
            if (scrollY < 0 && this.windowZoom > 0) {
                this.showHelp = false;
                this.windowZoom--;
            } else if (scrollY > 0) {
                this.showHelp = false;
                this.windowZoom++;
            }
            return true;
        }
        return super.mouseScrolled(mouseX, mouseY, scrollX, scrollY);
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        if (this.inWindow(event.x(), event.y()) && !this.mouseGrabbed && (event.button() == 0 || event.button() == 1)) {
            this.mouseGrabbed = true;
            this.mouseGrabbedButton = event.button();
            this.mouseClickedX = (int) event.x();
            this.mouseClickedY = (int) event.y();
            this.showHelp = false;
            return true;
        }
        return super.mouseClicked(event, doubleClick);
    }

    @Override
    public boolean mouseReleased(MouseButtonEvent event) {
        if (this.mouseGrabbed) {
            if (this.mouseGrabbedButton == 0 && event.button() == 0) {
                this.mouseGrabbed = false;
                this.windowX -= (int) (event.x() - this.mouseClickedX);
                this.windowY -= (int) (event.y() - this.mouseClickedY);
            } else if (this.mouseGrabbedButton == 1 && event.button() == 1) {
                this.mouseGrabbed = false;
                this.windowRotationX += (float) (event.x() - this.mouseClickedX);
                this.windowRotationY -= (float) (event.y() - this.mouseClickedY);
            }
        }
        return super.mouseReleased(event);
    }

    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);
        int left = this.leftPos;
        int top = this.topPos;
        g.blit(RenderPipelines.GUI_TEXTURED, GUI, left, top, 0.0F, 0.0F, this.imageWidth, this.imageHeight, 256, 256);

        if (this.slotItem(0).isEmpty()) {
            boolean needsEngine = this.properties.getEngineType() != EngineType.NONE;
            g.blit(RenderPipelines.GUI_TEXTURED, GUI, left + 8, top + 17, 176.0F, needsEngine ? 0.0F : 32.0F, 16, 16, 256, 256);
        }
        if (this.slotItem(1).isEmpty()) {
            g.blit(RenderPipelines.GUI_TEXTURED, GUI, left + 8, top + 35, 176.0F, this.properties.canChangeWheels() ? 16.0F : 32.0F, 16, 16, 256, 256);
        }

        this.drawVehicle(g, mouseX, mouseY, partialTick);

        if (this.showHelp) {
            g.text(this.font, Component.translatable("container.edit_vehicle.window_help"), left + WIN_X + 4, top + WIN_Y + 4, 0xFFFFFFFF, true);
        }
    }

    /** Orijinal renderLabels'daki arac cizimi: tasima, dondurme ve yakinlastirma uygulanir; pencereyle kirpilir (g.entity bolgesi). */
    private void drawVehicle(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        if (this.preview == null) {
            return;
        }
        boolean moving = this.mouseGrabbed && this.mouseGrabbedButton == 0;
        boolean rotating = this.mouseGrabbed && this.mouseGrabbedButton == 1;
        float panX = this.windowX - (moving ? mouseX - this.mouseClickedX : 0);
        float panY = this.windowY - (moving ? mouseY - this.mouseClickedY : 0);
        float rotX = this.windowRotationX + (rotating ? mouseX - this.mouseClickedX : 0);
        float rotY = this.windowRotationY - (rotating ? mouseY - this.mouseClickedY : 0);

        double[] rot = this.properties.getGuiRotation();
        double[] tr = this.properties.getGuiTranslate();
        float guiScale = (float) this.properties.getGuiScale();
        float scale = 22.0F * this.windowZoom / 10.0F * guiScale;

        // Ekran y'si asagi dogru: Z(180) ters cevirme, sonra orijinaldeki donusler (Y isaretleri ters)
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI)
                .rotateX((float) Math.toRadians(-10.0))
                .rotateX((float) Math.toRadians(rotY))
                .rotateY((float) Math.toRadians(-rotX))
                .rotateY((float) Math.toRadians(-135.0))
                .rotateX((float) Math.toRadians(rot[0]))
                .rotateY((float) Math.toRadians(rot[1]))
                .rotateZ((float) Math.toRadians(rot[2]));
        Vector3f translation = new Vector3f((float) tr[0], (float) tr[1], (float) tr[2]);
        rotation.transform(translation);
        // Ekranda tasima (piksel -> birim): yatay + sag, dikey + asagi
        // Orijinalde arac pencerenin ortasina degil 26 piksel asagisina (y = 78) oturur
        translation.add(-panX / scale, (-panY + 26.0F) / scale, 0.0F);

        @SuppressWarnings("unchecked")
        EntityRenderer<VehicleEntity, EntityRenderState> renderer = (EntityRenderer<VehicleEntity, EntityRenderState>)
                (EntityRenderer<?, ?>) this.minecraft.getEntityRenderDispatcher().getRenderer(this.preview);
        EntityRenderState state = renderer.createRenderState(this.preview, partialTick);
        state.x = 0.0;
        state.y = 0.0;
        state.z = 0.0;
        state.lightCoords = 15728880;
        state.nameTag = null;
        state.scoreText = null;
        state.displayFireAnimation = false;
        state.outlineColor = 0;
        state.shadowRadius = 0.0F;
        state.shadowPieces.clear();

        int x0 = this.leftPos + WIN_X;
        int y0 = this.topPos + WIN_Y;
        g.entity(state, scale, translation, rotation, new Quaternionf(), x0, y0, x0 + WIN_W, y0 + WIN_H);
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);
        if (this.slotItem(0).isEmpty() && this.isHovering(7, 16, 18, 18, mouseX, mouseY)) {
            if (this.properties.getEngineType() != EngineType.NONE) {
                g.setComponentTooltipForNextFrame(this.font, Lists.newArrayList(Component.translatable("vehicle.tooltip.engine")), mouseX, mouseY);
            } else {
                g.setComponentTooltipForNextFrame(this.font, Lists.newArrayList(Component.translatable("vehicle.tooltip.engine"),
                        Component.translatable("vehicle.tooltip.not_applicable").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            }
        }
        if (this.slotItem(1).isEmpty() && this.isHovering(7, 34, 18, 18, mouseX, mouseY)) {
            if (this.properties.canChangeWheels()) {
                g.setComponentTooltipForNextFrame(this.font, Lists.newArrayList(Component.translatable("vehicle.tooltip.wheels")), mouseX, mouseY);
            } else {
                g.setComponentTooltipForNextFrame(this.font, Lists.newArrayList(Component.translatable("vehicle.tooltip.wheels"),
                        Component.translatable("vehicle.tooltip.not_applicable").withStyle(ChatFormatting.GRAY)), mouseX, mouseY);
            }
        }
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFF404040, false);
        g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
    }
}
