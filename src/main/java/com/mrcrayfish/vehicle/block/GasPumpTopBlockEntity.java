package com.mrcrayfish.vehicle.block;

import com.mrcrayfish.vehicle.ModBlocks;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.storage.ValueInput;

/**
 * Benzin pompasinin UST blogu (orijinal GasPumpTileEntity): tabancayi su an kimin tuttugunu (oyuncu kimligi) tutar ve
 * istemcilere gonderir; hortum ve eldeki tabanca bu bilgiyle cizilir. Kayitli (diske yazilan) bir sey YOK: oyun kapaninca
 * tabanca yerine doner (orijinalde de oyuncu kimligi gecici).
 */
public class GasPumpTopBlockEntity extends BlockEntity implements Paintable {
    private int paint = -1;
    /** Istemci: pompa konumu -> tabancayi tutan oyuncunun kimligi (orijinal SyncedPlayerData GAS_PUMP karsiligi). */
    private static final Map<BlockPos, Integer> CLIENT_HOLDERS = new ConcurrentHashMap<>();

    private int fuelingEntityId = -1;

    // --- Ekran tuslari (YENI OZELLIK, SORUNLAR 18 / 2. parca) ---
    /** Secili dolum miktari, litre (ekranda yazar). */
    private int amountL = 10;
    /** En son basilan tus: 0 = Doldur, 1 = Durdur, 2 = Miktar; -1 = henuz basilmadi (turuncu renk bunda kalir). */
    private int lastButton = -1;
    /** Doldur basildi, Durdur basilana kadar true (gercek akis 3. parcada araca baglanincaya kadar sadece durum). */
    private boolean filling = false;
    /** Basma animasyonu (sadece istemciye senkron, kaydedilmez): hangi tus ve oyun zamani. */
    private int pressButton = -1;
    private long pressTime = -1L;

    // --- 3b: araca takili tabanca + dolum ilerlemesi (ekranda "4,3 / 7 L") ---
    /** Istemciye senkron: tabancanin takili oldugu aracin kimligi, -1 = takili degil (kaydedilmez). */
    private int attachedEntityId = -1;
    /** Bu dolumda gecen mB ve hedef mB (senkron, kaydedilmez). */
    private int deliveredMb = 0;
    private int targetMb = 0;

    public int getAttachedEntityId() {
        return this.attachedEntityId;
    }

    public int getDeliveredMb() {
        return this.deliveredMb;
    }

    public int getTargetMb() {
        return this.targetMb;
    }

    /** Sunucu: takili araci ayarla (-1 = ayir); dolum ilerlemesi sifirlanir, dolum durur. */
    public void setAttached(int entityId) {
        this.attachedEntityId = entityId;
        this.filling = false;
        this.deliveredMb = 0;
        this.targetMb = 0;
        this.syncToClients();
    }

    /** Sunucu: dolumu baslat (hedef mB). */
    public void startFilling(int targetMb) {
        this.filling = true;
        this.deliveredMb = 0;
        this.targetMb = targetMb;
        this.syncToClients();
    }

    /** Sunucu: dolumu durdur; autoStop ise son basilan tus DUR olur (kirmizi renk DUR tusunda). */
    public void stopFilling(boolean autoStop) {
        this.filling = false;
        if (autoStop) {
            this.lastButton = 1;
        }
        this.syncToClients();
    }

    public void setDelivered(int deliveredMb) {
        this.deliveredMb = deliveredMb;
    }

    public void syncToClients() {
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    public static final int MIN_AMOUNT_L = 5;
    public static final int MAX_AMOUNT_L = 500;

    public int getAmountL() {
        return this.amountL;
    }

    public int getLastButton() {
        return this.lastButton;
    }

    public boolean isFilling() {
        return this.filling;
    }

    public int getPressButton() {
        return this.pressButton;
    }

    public long getPressTime() {
        return this.pressTime;
    }

    /** Sunucu: bir tusa basildi. shift = Miktar tusunda azalt. */
    public void pressButton(int button, boolean shift) {
        if (this.level == null || this.level.isClientSide()) {
            return;
        }
        this.lastButton = button;
        if (button == 1) {
            this.filling = false;
        } else if (button == 2) {
            this.deliveredMb = 0; // yeni miktar: eski dolum yazisi silinir
            if (shift) {
                int step = this.amountL <= 50 ? 5 : this.amountL <= 200 ? 10 : 50;
                this.amountL = Math.max(MIN_AMOUNT_L, this.amountL - step);
            } else {
                int step = this.amountL < 50 ? 5 : this.amountL < 200 ? 10 : 50;
                this.amountL = Math.min(MAX_AMOUNT_L, this.amountL + step);
            }
        }
        this.pressButton = button;
        this.pressTime = this.level.getGameTime();
        this.setChanged();
        this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
    }

    public GasPumpTopBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlocks.GAS_PUMP_TOP_BLOCK_ENTITY, pos, state);
    }

    public int getFuelingEntityId() {
        return this.fuelingEntityId;
    }

    /** Sunucu: tabanca sahibini degistir ve istemcilere bildir. */
    public void setFuelingEntityId(int id) {
        this.fuelingEntityId = id;
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    /** Istemci: bu oyuncu (kimlik) su an bir pompa tabancasi tutuyor mu; tutuyorsa pompanin konumu. */
    public static BlockPos findHolderPos(Level level, int playerId) {
        for (Map.Entry<BlockPos, Integer> entry : CLIENT_HOLDERS.entrySet()) {
            if (entry.getValue() == playerId && level.getBlockEntity(entry.getKey()) instanceof GasPumpTopBlockEntity be
                    && be.fuelingEntityId == playerId) {
                return entry.getKey();
            }
        }
        return null;
    }

    @Override
    public int getPaint() {
        return this.paint;
    }

    @Override
    public void setPaint(int rgb) {
        this.paint = rgb;
        this.setChanged();
        if (this.level != null && !this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 3);
        }
    }

    @Override
    protected void saveAdditional(net.minecraft.world.level.storage.ValueOutput output) {
        super.saveAdditional(output);
        output.putInt("Paint", this.paint); // tabanca sahibi kayitli degil (sadece renk)
        output.putInt("AmountL", this.amountL);
        output.putInt("LastButton", this.lastButton);
    }

    @Override
    protected void loadAdditional(ValueInput input) {
        super.loadAdditional(input);
        int oldPaint = this.paint;
        this.paint = input.getIntOr("Paint", -1);
        if (oldPaint != this.paint && this.level != null && this.level.isClientSide()) {
            this.level.sendBlockUpdated(this.worldPosition, this.getBlockState(), this.getBlockState(), 8); // gorunumu yenile
        }
        this.amountL = input.getIntOr("AmountL", 10);
        this.lastButton = input.getIntOr("LastButton", -1);
        this.filling = input.getBooleanOr("Filling", false);
        this.attachedEntityId = input.getIntOr("AttachedEntity", -1);
        this.deliveredMb = input.getIntOr("DeliveredMb", 0);
        this.targetMb = input.getIntOr("TargetMb", 0);
        this.pressButton = input.getIntOr("PressButton", -1);
        this.pressTime = input.getLongOr("PressTime", -1L);
        this.fuelingEntityId = input.getIntOr("FuelingEntity", -1);
        if (this.fuelingEntityId >= 0) {
            CLIENT_HOLDERS.put(this.worldPosition, this.fuelingEntityId);
        } else {
            CLIENT_HOLDERS.remove(this.worldPosition);
        }
    }

    @Override
    public void setRemoved() {
        super.setRemoved();
        CLIENT_HOLDERS.remove(this.worldPosition);
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        tag.putInt("FuelingEntity", this.fuelingEntityId);
        tag.putInt("Paint", this.paint);
        tag.putInt("AmountL", this.amountL);
        tag.putInt("LastButton", this.lastButton);
        tag.putBoolean("Filling", this.filling);
        tag.putInt("AttachedEntity", this.attachedEntityId);
        tag.putInt("DeliveredMb", this.deliveredMb);
        tag.putInt("TargetMb", this.targetMb);
        tag.putInt("PressButton", this.pressButton);
        tag.putLong("PressTime", this.pressTime);
        return tag;
    }
}
