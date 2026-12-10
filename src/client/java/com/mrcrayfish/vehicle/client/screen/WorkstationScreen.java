package com.mrcrayfish.vehicle.client.screen;

import com.google.common.collect.Lists;
import com.mrcrayfish.vehicle.VehicleMod;
import com.mrcrayfish.vehicle.common.VehiclePackets;
import com.mrcrayfish.vehicle.common.WorkstationRecipes;
import com.mrcrayfish.vehicle.entity.EngineTier;
import com.mrcrayfish.vehicle.entity.EngineType;
import com.mrcrayfish.vehicle.entity.PoweredVehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleEntity;
import com.mrcrayfish.vehicle.entity.VehicleProperties;
import com.mrcrayfish.vehicle.entity.WheelType;
import com.mrcrayfish.vehicle.inventory.WorkstationMenu;
import com.mrcrayfish.vehicle.item.EngineItem;
import com.mrcrayfish.vehicle.item.WheelItem;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.Collectors;
import net.fabricmc.fabric.api.client.networking.v1.ClientPlayNetworking;
import net.minecraft.ChatFormatting;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphicsExtractor;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.input.MouseButtonEvent;
import net.minecraft.client.renderer.RenderPipelines;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.state.EntityRenderState;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.Identifier;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.DyeItem;
import net.minecraft.world.item.ItemStack;
import org.joml.Quaternionf;
import org.joml.Vector3f;

/**
 * Is tezgahi ekrani (orijinal client/screen/WorkstationScreen, ayni olculer ve konumlar): 256x184 envanterli ekran, kendi dokusu,
 * sol ustte donen 3B arac onizlemesi (motor / tekerlek / boya yuvaya konunca onizlemede araca takilir) ve arac degistirirken
 * kucultup buyutme gecisi, < > dugmeleri, "Craft" dugmesi, "Show Remaining" kutusu, boya / motor / tekerlek yuvalari
 * (gerekli olmayanda capraz isareti, uzerine gelince aciklama), sagda malzeme kutulari (yesil = var, kirmizi = eksik).
 */
public class WorkstationScreen extends AbstractContainerScreen<WorkstationMenu> {
    private static final Identifier GUI = VehicleMod.id("textures/gui/workstation.png");

    private static CachedVehicle cachedVehicle;
    private static CachedVehicle prevCachedVehicle;
    private static int currentVehicle = 0;
    private static boolean showRemaining = false;

    /** Onizleme icin arac: ayar dosyasi + dunyaya eklenmeyen sahte arac (cizici bunu cizer). */
    private static final class CachedVehicle {
        private final String name;
        private final EntityType<?> type;
        private final VehicleProperties properties;
        private final VehicleEntity entity;

        private CachedVehicle(String name) {
            this.name = name;
            this.type = BuiltInRegistries.ENTITY_TYPE.getValue(VehicleMod.id(name));
            this.properties = VehicleProperties.get(name);
            Minecraft mc = Minecraft.getInstance();
            VehicleEntity created = null;
            if (mc.level != null && this.type.create(mc.level, EntitySpawnReason.LOAD) instanceof VehicleEntity v) {
                created = v;
                created.setId(-7000 - Math.abs(name.hashCode() % 1000));
            }
            this.entity = created;
        }
    }

    private final List<String> vehicleNames;
    private final List<MaterialItem> materials = new ArrayList<>();
    private List<MaterialItem> filteredMaterials = new ArrayList<>();
    private Button btnCraft;
    private CheckBox checkBoxMaterials;
    private boolean validEngine;
    private boolean transitioning;
    private int vehicleScale = 30;
    private int prevVehicleScale = 30;

    public WorkstationScreen(WorkstationMenu menu, Inventory playerInventory, Component title) {
        super(menu, playerInventory, title, 256, 184);
        this.inventoryLabelY = this.imageHeight - 93;
        // Orijinal: tariflerdeki araclar, kayit adina (yola) gore alfabetik
        this.vehicleNames = WorkstationRecipes.all().keySet().stream().sorted().collect(Collectors.toList());
    }

    @Override
    protected void init() {
        super.init();

        this.addRenderableWidget(Button.builder(Component.literal("<"), button -> {
            this.loadVehicle(Math.floorMod(currentVehicle - 1, this.vehicleNames.size()));
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }).bounds(this.leftPos + 9, this.topPos + 18, 15, 20).build());

        this.addRenderableWidget(Button.builder(Component.literal(">"), button -> {
            this.loadVehicle(Math.floorMod(currentVehicle + 1, this.vehicleNames.size()));
            Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.UI_BUTTON_CLICK, 1.0F));
        }).bounds(this.leftPos + 153, this.topPos + 18, 15, 20).build());

        this.btnCraft = this.addRenderableWidget(Button.builder(Component.translatable("gui.vehicle.craft"), button -> {
            String vehicle = this.vehicleNames.get(currentVehicle);
            ClientPlayNetworking.send(new VehiclePackets.CraftVehiclePayload(vehicle, this.menu.getPos()));
        }).bounds(this.leftPos + 172, this.topPos + 6, 97, 20).build());

        this.btnCraft.active = false;
        this.checkBoxMaterials = this.addRenderableWidget(new CheckBox(this.leftPos + 172, this.topPos + 51,
                Component.translatable("gui.vehicle.show_remaining")));
        this.checkBoxMaterials.setToggled(WorkstationScreen.showRemaining);
        this.loadVehicle(currentVehicle);
    }

    private ItemStack slotItem(int slot) {
        return this.menu.getSlot(slot).getItem();
    }

    @Override
    protected void containerTick() {
        super.containerTick();

        this.validEngine = true;

        for (MaterialItem material : this.materials) {
            material.tick();
        }

        boolean canCraft = true;
        for (MaterialItem material : this.materials) {
            if (!material.isEnabled()) {
                canCraft = false;
                break;
            }
        }

        VehicleProperties properties = cachedVehicle.properties;
        if (cachedVehicle.entity instanceof PoweredVehicleEntity powered) {
            EngineTier tier = null;
            WheelType wheels = null;
            int wheelColor = -1;
            if (properties.getEngineType() != EngineType.NONE) {
                ItemStack engine = this.slotItem(1);
                if (!engine.isEmpty() && engine.getItem() instanceof EngineItem engineItem) {
                    if (properties.getEngineType() == engineItem.getEngineType()) {
                        if (engineItem.getEngineTier() instanceof EngineTier t) {
                            tier = t;
                        }
                    } else {
                        canCraft = false;
                        this.validEngine = false;
                    }
                } else {
                    canCraft = false;
                    this.validEngine = false;
                }
            }

            if (properties.canChangeWheels()) {
                ItemStack wheel = this.slotItem(2);
                if (!wheel.isEmpty() && wheel.getItem() instanceof WheelItem wheelItem) {
                    if (wheelItem.getWheelType() instanceof WheelType w) {
                        wheels = w;
                    }
                    net.minecraft.world.item.component.DyedItemColor dyed = wheel.get(DataComponents.DYED_COLOR);
                    wheelColor = dyed != null ? dyed.rgb() & 0xFFFFFF : -1;
                } else {
                    canCraft = false;
                }
            }
            powered.installParts(tier, wheels, wheelColor);
        }
        this.btnCraft.active = canCraft;

        this.prevVehicleScale = this.vehicleScale;
        if (this.transitioning) {
            if (this.vehicleScale > 0) {
                this.vehicleScale = Math.max(0, this.vehicleScale - 6);
            } else {
                this.transitioning = false;
            }
        } else if (this.vehicleScale < 30) {
            this.vehicleScale = Math.min(30, this.vehicleScale + 6);
        }

        this.updateVehicleColor();
    }

    /** Boya yuvasindaki boya aracin rengini belirler; yoksa varsayilan renk (orijinal DYE_TO_COLOR[0]). */
    private void updateVehicleColor() {
        if (cachedVehicle.properties.canBeColored() && cachedVehicle.entity != null) {
            ItemStack dyeStack = this.slotItem(0);
            int color = VehicleEntity.DEFAULT_COLOR;
            if (dyeStack.getItem() instanceof DyeItem) {
                net.minecraft.world.item.DyeColor dyeColor = dyeStack.get(DataComponents.DYE);
                if (dyeColor != null) {
                    color = dyeColor.getTextureDiffuseColor() & 0xFFFFFF;
                }
            }
            cachedVehicle.entity.setColor(color);
        }
    }

    @Override
    public boolean mouseClicked(MouseButtonEvent event, boolean doubleClick) {
        boolean result = super.mouseClicked(event, doubleClick);
        WorkstationScreen.showRemaining = this.checkBoxMaterials.isToggled();
        return result;
    }

    private void loadVehicle(int index) {
        prevCachedVehicle = cachedVehicle;
        cachedVehicle = new CachedVehicle(this.vehicleNames.get(index));
        currentVehicle = index;

        this.materials.clear();

        WorkstationRecipes.Recipe recipe = WorkstationRecipes.get(cachedVehicle.name);
        if (recipe != null) {
            for (WorkstationRecipes.Material material : recipe.materials()) {
                MaterialItem item = new MaterialItem(material);
                item.updateEnabledState();
                this.materials.add(item);
            }
        }

        // Orijinal Config.CLIENT.workstationAnimation (varsayilan acik)
        if (com.mrcrayfish.vehicle.VehicleConfig.WORKSTATION_ANIMATION && prevCachedVehicle != null && !prevCachedVehicle.name.equals(cachedVehicle.name)) {
            this.transitioning = true;
        }
    }

    @Override
    public void extractRenderState(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractRenderState(g, mouseX, mouseY, partialTick);

        int startX = this.leftPos;
        int startY = this.topPos;
        for (int i = 0; i < this.filteredMaterials.size(); i++) {
            int itemX = startX + 172;
            int itemY = startY + i * 19 + 63;
            if (this.isHovering(172, i * 19 + 63, 80, 19, mouseX, mouseY)) {
                MaterialItem materialItem = this.filteredMaterials.get(i);
                if (materialItem != MaterialItem.EMPTY) {
                    g.setTooltipForNextFrame(this.font, materialItem.getDisplayStack(), mouseX, mouseY);
                }
            }
        }

        VehicleProperties properties = cachedVehicle.properties;
        if (properties.canBeColored()) {
            this.drawSlotTooltip(g, Lists.newArrayList(Component.translatable("vehicle.tooltip.optional").withStyle(ChatFormatting.AQUA),
                    Component.translatable("vehicle.tooltip.paint_color").withStyle(ChatFormatting.GRAY)), 172, 29, mouseX, mouseY, 0);
        } else {
            this.drawSlotTooltip(g, Lists.newArrayList(Component.translatable("vehicle.tooltip.paint_color"),
                    Component.translatable("vehicle.tooltip.not_applicable").withStyle(ChatFormatting.GRAY)), 172, 29, mouseX, mouseY, 0);
        }

        if (properties.getEngineType() != EngineType.NONE) {
            Component engineName = properties.getEngineType().getEngineName();
            this.drawSlotTooltip(g, Lists.newArrayList(Component.translatable("vehicle.tooltip.required").withStyle(ChatFormatting.RED),
                    engineName), 192, 29, mouseX, mouseY, 1);
        } else {
            this.drawSlotTooltip(g, Lists.newArrayList(Component.translatable("vehicle.tooltip.engine"),
                    Component.translatable("vehicle.tooltip.not_applicable").withStyle(ChatFormatting.GRAY)), 192, 29, mouseX, mouseY, 1);
        }

        if (properties.canChangeWheels()) {
            this.drawSlotTooltip(g, Lists.newArrayList(Component.translatable("vehicle.tooltip.required").withStyle(ChatFormatting.RED),
                    Component.translatable("vehicle.tooltip.wheels")), 212, 29, mouseX, mouseY, 2);
        } else {
            this.drawSlotTooltip(g, Lists.newArrayList(Component.translatable("vehicle.tooltip.wheels"),
                    Component.translatable("vehicle.tooltip.not_applicable").withStyle(ChatFormatting.GRAY)), 212, 29, mouseX, mouseY, 2);
        }
    }

    /** Orijinal renderBg: dokular, yuva cerceveleri, arac adi, malzeme kutulari ve 3B arac. */
    @Override
    public void extractBackground(GuiGraphicsExtractor g, int mouseX, int mouseY, float partialTick) {
        super.extractBackground(g, mouseX, mouseY, partialTick);

        int startX = this.leftPos;
        int startY = this.topPos;

        g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX, startY, 0.0F, 0.0F, 173, 184, 256, 256);
        g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX + 173, startY, 173.0F, 0.0F, 78, 184, 1, 184, 256, 256);
        g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX + 251, startY, 174.0F, 0.0F, 24, 184, 256, 256);
        g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX + 256, startY + 64, 12.0F, 241.0F, 12, 15, 256, 256);

        // Yuvalar
        VehicleProperties properties = cachedVehicle.properties;
        this.drawSlot(g, startX, startY, 172, 29, 164, 184, 0, false, properties.canBeColored());
        boolean needsEngine = properties.getEngineType() != EngineType.NONE;
        this.drawSlot(g, startX, startY, 192, 29, 164, 200, 1, !this.validEngine, needsEngine);
        boolean needsWheels = properties.canChangeWheels();
        this.drawSlot(g, startX, startY, 212, 29, 164, 216, 2, needsWheels && this.slotItem(2).isEmpty(), needsWheels);

        g.centeredText(this.font, cachedVehicle.type.getDescription(), startX + 88, startY + 22, 0xFFFFFFFF);

        this.filteredMaterials = this.getMaterials();
        Inventory inventory = this.minecraft.player.getInventory();
        for (int i = 0; i < this.filteredMaterials.size(); i++) {
            MaterialItem materialItem = this.filteredMaterials.get(i);
            ItemStack stack = materialItem.getDisplayStack();
            if (!stack.isEmpty()) {
                int rowY = startY + i * 19 + 63;
                g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX + 172, rowY, 0.0F, materialItem.isEnabled() ? 184.0F : 222.0F, 80, 19, 256, 256);

                String name = stack.getHoverName().getString();
                if (this.font.width(name) > 55) {
                    name = this.font.plainSubstrByWidth(stack.getHoverName().getString(), 50).trim() + "...";
                }
                g.text(this.font, name, startX + 172 + 22, rowY + 6, 0xFFFFFFFF, false);

                g.item(stack, startX + 172 + 2, rowY + 1);

                if (this.checkBoxMaterials.isToggled()) {
                    int count = 0;
                    for (int s = 0; s < 36; s++) {
                        ItemStack held = inventory.getItem(s);
                        if (!held.isEmpty() && ItemStack.isSameItemSameComponents(held, stack)) {
                            count += held.getCount();
                        }
                    }
                    stack = stack.copy();
                    stack.setCount(stack.getCount() - count);
                }

                g.itemDecorations(this.font, stack, startX + 172 + 2, rowY + 1);
            }
        }

        // Orijinal: 'partialTicks = minecraft.getFrameTime()' (0..1). 26.3'te ekrana gelen deger kare suresi (tick), 0..1 degil;
        // onu kullanmak donusu/olcegi kare basina yaklasik ayni yerde birakip takilma yaratiyordu.
        this.drawVehicle(g, this.minecraft.getDeltaTracker().getGameTimeDeltaPartialTick(false));
    }

    /**
     * Orijinal drawVehicle: arac (-5 derece egik) yavasca doner; olcek 30 (gecis animasyonunda 30 -> 0 -> 30), aracin
     * ayar dosyasindaki "display.gui" konumu/olcegi/donusu uygulanir. Arac ekranda (88, 90) noktasina oturur.
     */
    private void drawVehicle(GuiGraphicsExtractor g, float partialTick) {
        CachedVehicle transitionVehicle = this.transitioning ? prevCachedVehicle : cachedVehicle;
        if (transitionVehicle == null || transitionVehicle.entity == null) {
            return;
        }
        float scale = this.prevVehicleScale + (this.vehicleScale - this.prevVehicleScale) * partialTick;
        if (scale <= 0.01F) {
            return;
        }

        VehicleProperties display = transitionVehicle.properties;
        double[] rot = display.getGuiRotation();
        double[] tr = display.getGuiTranslate();
        float guiScale = (float) display.getGuiScale();

        float spin = this.minecraft.player.tickCount + partialTick;
        // Ekran y'si asagi dogru: Z(180) ters cevirme, sonra orijinaldeki egim + donus, sonra konum donusleri
        Quaternionf rotation = new Quaternionf().rotateZ((float) Math.PI)
                .rotateX((float) Math.toRadians(-5.0))
                .rotateY((float) Math.toRadians(-spin))
                .rotateX((float) Math.toRadians(rot[0]))
                .rotateY((float) Math.toRadians(rot[1]))
                .rotateZ((float) Math.toRadians(rot[2]));
        // Orijinalde translate donusun ICINDE uygulaniyordu; burada dis tarafa ayni sonucu veren vektor
        Vector3f translation = new Vector3f((float) tr[0], (float) tr[1], (float) tr[2]);
        rotation.transform(translation);

        @SuppressWarnings("unchecked")
        EntityRenderer<VehicleEntity, EntityRenderState> renderer = (EntityRenderer<VehicleEntity, EntityRenderState>)
                (EntityRenderer<?, ?>) this.minecraft.getEntityRenderDispatcher().getRenderer(transitionVehicle.entity);
        EntityRenderState state = renderer.createRenderState(transitionVehicle.entity, partialTick);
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

        // Bolge: siyah onizleme kutusunun ortasi x = 88; dikeyde bolgenin ortasi y = 90 (arac tabani burada)
        int x0 = this.leftPos + 8;
        int x1 = this.leftPos + 168;
        int y0 = this.topPos + 16;
        int y1 = this.topPos + 164;
        // ORIJINALDEN SAPMA (SORUNLAR 15, kullanici istedi): arac basina kucultme ve yukari alma
        float[] adjust = previewAdjust(transitionVehicle.name);
        float size = guiScale * adjust[0];
        translation.y -= adjust[1] / (30.0F * size); // ekran y'si asagi dogru: eksi = yukari
        g.entity(state, scale * size, translation, rotation, new Quaternionf(), x0, y0, x1, y1);
    }

    /** { boyut carpani, yukari kaydirma (ekran pikseli) }. Listede olmayan arac orijinal gibi. */
    private static float[] previewAdjust(String name) {
        return switch (name) {
            case "golf_cart", "mini_bus", "off_roader", "smart_car" -> new float[]{0.75F, 0.0F};
            case "dirt_bike", "jet_ski" -> new float[]{0.85F, 0.0F};
            case "lawn_mower" -> new float[]{0.92F, 0.0F};
            case "atv" -> new float[]{0.95F, 0.0F};
            case "bumper_car" -> new float[]{0.85F, 8.0F};
            case "speed_boat" -> new float[]{0.9F, 8.0F};
            case "go_kart", "aluminum_boat" -> new float[]{1.0F, 8.0F};
            default -> new float[]{1.0F, 0.0F};
        };
    }

    private void drawSlot(GuiGraphicsExtractor g, int startX, int startY, int x, int y, int iconX, int iconY, int slot, boolean required, boolean applicable) {
        int textureOffset = required ? 18 : 0;
        g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX + x, startY + y, 198.0F, (float) (20 + textureOffset), 18, 18, 256, 256);
        if (this.slotItem(slot).isEmpty()) {
            if (applicable) {
                g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX + x + 1, startY + y + 1, (float) (iconX + (required ? 16 : 0)), (float) iconY, 16, 16, 256, 256);
            } else {
                g.blit(RenderPipelines.GUI_TEXTURED, GUI, startX + x + 1, startY + y + 1, (float) (iconX + (required ? 16 : 0)), 232.0F, 16, 16, 256, 256);
            }
        }
    }

    private void drawSlotTooltip(GuiGraphicsExtractor g, List<Component> text, int x, int y, int mouseX, int mouseY, int slot) {
        if (this.slotItem(slot).isEmpty()) {
            if (this.isHovering(x, y, 18, 18, mouseX, mouseY)) {
                g.setComponentTooltipForNextFrame(this.font, text, mouseX, mouseY);
            }
        }
    }

    /** Orijinal getMaterials: 7 satir; "Show Remaining" aciksa sadece eksik olanlar. */
    private List<MaterialItem> getMaterials() {
        List<MaterialItem> rows = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            rows.add(MaterialItem.EMPTY);
        }
        List<MaterialItem> filtered = this.materials.stream()
                .filter(materialItem -> this.checkBoxMaterials.isToggled() ? !materialItem.isEnabled() : materialItem != MaterialItem.EMPTY)
                .collect(Collectors.toList());
        for (int i = 0; i < filtered.size() && i < rows.size(); i++) {
            rows.set(i, filtered.get(i));
        }
        return rows;
    }

    @Override
    protected void extractLabels(GuiGraphicsExtractor g, int mouseX, int mouseY) {
        g.text(this.font, this.title, this.titleLabelX, this.titleLabelY, 0xFF404040, false);
        g.text(this.font, this.playerInventoryTitle, this.inventoryLabelX, this.inventoryLabelY, 0xFF404040, false);
    }

    /** Orijinal MaterialItem: bir malzeme satiri; birden fazla esya kabul edilirse saniyede bir sirayla gosterilir. */
    public static class MaterialItem {
        public static final MaterialItem EMPTY = new MaterialItem();

        private long lastTime = System.currentTimeMillis();
        private int displayIndex;
        private boolean enabled = false;
        private WorkstationRecipes.Material ingredient = null;
        private final List<ItemStack> displayStacks = new ArrayList<>();

        public MaterialItem() {}

        public MaterialItem(WorkstationRecipes.Material ingredient) {
            this.ingredient = ingredient;
            this.displayStacks.addAll(ingredient.displayStacks());
        }

        public void tick() {
            if (this.ingredient == null) {
                return;
            }

            this.updateEnabledState();
            long currentTime = System.currentTimeMillis();
            if (currentTime - this.lastTime >= 1000) {
                this.displayIndex = (this.displayIndex + 1) % this.displayStacks.size();
                this.lastTime = currentTime;
            }
        }

        public ItemStack getDisplayStack() {
            return this.ingredient != null ? this.displayStacks.get(this.displayIndex) : ItemStack.EMPTY;
        }

        public void updateEnabledState() {
            if (this.ingredient != null) {
                Minecraft mc = Minecraft.getInstance();
                this.enabled = mc.player != null && this.ingredient.countIn(mc.player.getInventory()) >= this.ingredient.count();
            }
        }

        public boolean isEnabled() {
            return this.ingredient == null || this.enabled;
        }
    }
}
