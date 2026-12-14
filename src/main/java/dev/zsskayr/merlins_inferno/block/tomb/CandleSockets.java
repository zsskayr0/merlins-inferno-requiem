package dev.zsskayr.merlins_inferno.block.tomb;

import java.util.Arrays;

import net.minecraft.core.particles.ParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.AbstractCandleBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.state.BlockState;

import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightCandleBlock;
import dev.zsskayr.merlins_inferno.registry.ModParticles;

/**
 * The candles a player stood on the wax stubs of a tomb or sarcophagus: one candle per socket, lit or not. Any candle
 * block works (the sixteen colours, the Witchlight candle, other mods' candles), so the tomb remembers the item and draws
 * that candle's own model.
 */
public final class CandleSockets {
    private Item[] candles = new Item[0];
    private boolean[] lit = new boolean[0];

    private void ensure(int size) {
        if (this.candles.length < size) {
            int old = this.candles.length;
            this.candles = Arrays.copyOf(this.candles, size);
            this.lit = Arrays.copyOf(this.lit, size);
            Arrays.fill(this.candles, old, size, Items.AIR);
        }
    }

    public int size() {
        return this.candles.length;
    }

    public boolean has(int socket) {
        return socket < this.candles.length && this.candles[socket] != Items.AIR;
    }

    public Item get(int socket) {
        return has(socket) ? this.candles[socket] : Items.AIR;
    }

    public boolean isLit(int socket) {
        return has(socket) && this.lit[socket];
    }

    public boolean anyLit() {
        for (int i = 0; i < this.candles.length; i++) {
            if (isLit(i)) {
                return true;
            }
        }
        return false;
    }

    public void put(int socket, Item candle) {
        ensure(socket + 1);
        this.candles[socket] = candle;
        this.lit[socket] = false;
    }

    public void setLit(int socket, boolean lit) {
        if (has(socket)) {
            this.lit[socket] = lit;
        }
    }

    public Item take(int socket) {
        Item item = get(socket);
        if (socket < this.candles.length) {
            this.candles[socket] = Items.AIR;
            this.lit[socket] = false;
        }
        return item;
    }

    // --- what counts as a candle and how it looks ---

    public static boolean isCandle(ItemStack stack) {
        return Block.byItem(stack.getItem()) instanceof AbstractCandleBlock;
    }

    /** The candle block a socket draws: a single candle, lit or not. */
    public static BlockState candleState(Item item, boolean lit) {
        BlockState state = Block.byItem(item).defaultBlockState();
        if (state.hasProperty(CandleBlock.CANDLES)) {
            state = state.setValue(CandleBlock.CANDLES, 1);
        }
        if (state.hasProperty(AbstractCandleBlock.LIT)) {
            state = state.setValue(AbstractCandleBlock.LIT, lit);
        }
        return state;
    }

    /** The flame of a candle: green for the Witchlight one, blue for soul candles, the vanilla small flame otherwise. */
    public static ParticleOptions flame(Item item) {
        Block block = Block.byItem(item);
        if (block instanceof WitchlightCandleBlock) {
            return ModParticles.SMALL_WITCHLIGHT_FLAME_TYPE;
        }
        return BuiltInRegistries.BLOCK.getKey(block).getPath().contains("soul") ? ParticleTypes.SOUL_FIRE_FLAME : ParticleTypes.SMALL_FLAME;
    }

    // --- saving ---

    public void load(CompoundTag tag) {
        this.candles = new Item[0];
        this.lit = new boolean[0];
        if (!tag.contains("Candles", Tag.TAG_LIST)) {
            return;
        }
        for (Tag t : tag.getList("Candles", Tag.TAG_COMPOUND)) {
            CompoundTag c = (CompoundTag) t;
            ResourceLocation id = ResourceLocation.tryParse(c.getString("Item"));
            Item item = id == null ? Items.AIR : BuiltInRegistries.ITEM.get(id);
            if (item != Items.AIR) {
                int socket = c.getByte("Socket");
                put(socket, item);
                setLit(socket, c.getBoolean("Lit"));
            }
        }
    }

    public void save(CompoundTag tag) {
        ListTag list = new ListTag();
        for (int i = 0; i < this.candles.length; i++) {
            if (has(i)) {
                CompoundTag c = new CompoundTag();
                c.putByte("Socket", (byte) i);
                c.putString("Item", BuiltInRegistries.ITEM.getKey(this.candles[i]).toString());
                c.putBoolean("Lit", this.lit[i]);
                list.add(c);
            }
        }
        if (!list.isEmpty()) {
            tag.put("Candles", list);
        }
    }
}
