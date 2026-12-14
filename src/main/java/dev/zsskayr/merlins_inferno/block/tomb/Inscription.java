package dev.zsskayr.merlins_inferno.block.tomb;

import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;

/**
 * The write-once epitaph of a tomb or sarcophagus. It is set by a structure ({@code Epitaph}, or {@code EpitaphPool}
 * drawn when the block entity first loads) or by a player with a Book and Quill; after that it is sealed.
 */
public final class Inscription {
    @Nullable
    private TombEpitaph epitaph;
    @Nullable
    private ResourceLocation pool;

    @Nullable
    public TombEpitaph epitaph() {
        return this.epitaph;
    }

    public boolean isSealed() {
        return this.epitaph != null || this.pool != null;
    }

    /** Carves the text unless something was ever written; returns whether it did. */
    boolean carve(boolean ancient, List<String> lines) {
        if (isSealed()) {
            return false;
        }
        TombEpitaph carved = new TombEpitaph(ancient, lines);
        if (carved.isEmpty()) {
            return false;
        }
        this.epitaph = carved;
        return true;
    }

    /** Draws from the pool, if any. Same position, same pick: a regenerated or copied structure keeps its inscriptions. */
    boolean resolvePool(BlockPos pos) {
        if (this.pool == null || this.epitaph != null) {
            return false;
        }
        this.epitaph = TombEpitaphs.pick(this.pool, RandomSource.create(pos.asLong() ^ this.pool.hashCode()));
        if (this.epitaph == null) {
            return false;
        }
        this.pool = null;
        return true;
    }

    void load(CompoundTag tag) {
        this.epitaph = tag.contains("Epitaph", CompoundTag.TAG_COMPOUND) ? TombEpitaph.load(tag.getCompound("Epitaph")) : null;
        this.pool = tag.contains("EpitaphPool", CompoundTag.TAG_STRING) ? ResourceLocation.tryParse(tag.getString("EpitaphPool")) : null;
    }

    void save(CompoundTag tag) {
        saveForClient(tag);
        if (this.pool != null) {
            tag.putString("EpitaphPool", this.pool.toString());
        }
    }

    /** Clients only ever need the text. */
    void saveForClient(CompoundTag tag) {
        if (this.epitaph != null) {
            tag.put("Epitaph", this.epitaph.save());
        }
    }
}
