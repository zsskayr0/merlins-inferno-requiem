package dev.zsskayr.merlins_inferno.covenant;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.LongArrayTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.saveddata.SavedData;
import net.neoforged.bus.api.SubscribeEvent;

import dev.zsskayr.merlins_inferno.attachment.CircleChangedEvent;
import dev.zsskayr.merlins_inferno.block.CovenantStoneBlock;

/**
 * The Covenant Stones known in one dimension (their middle blocks), so a change of the world's Circle can wake or lull the loaded
 * ones at once. Stones join when placed, touched or randomly ticked (shrines built by worldgen join on their first tick); the rest
 * catch up through their random tick.
 */
public class CovenantStoneIndex extends SavedData {
    private static final String KEY = "merlins_inferno_covenant_stones";
    private static final SavedData.Factory<CovenantStoneIndex> FACTORY = new SavedData.Factory<>(CovenantStoneIndex::new, CovenantStoneIndex::load, null);

    private final Set<Long> stones = new HashSet<>();

    public static CovenantStoneIndex get(ServerLevel level) {
        return level.getDataStorage().computeIfAbsent(FACTORY, KEY);
    }

    private static CovenantStoneIndex load(CompoundTag tag, HolderLookup.Provider registries) {
        CovenantStoneIndex index = new CovenantStoneIndex();
        for (long pos : tag.getLongArray("stones")) index.stones.add(pos);
        return index;
    }

    @Override
    public CompoundTag save(CompoundTag tag, HolderLookup.Provider registries) {
        tag.put("stones", new LongArrayTag(stones.stream().mapToLong(Long::longValue).toArray()));
        return tag;
    }

    public void add(BlockPos pos) {
        if (stones.add(pos.asLong())) setDirty();
    }

    public void remove(BlockPos pos) {
        if (stones.remove(pos.asLong())) setDirty();
    }

    /** Wakes or lulls every loaded stone of every dimension when the Circle changes. Registered on the NeoForge bus. */
    public static final class Waker {
        @SubscribeEvent
        public void onCircleChanged(CircleChangedEvent event) {
            for (ServerLevel level : event.getServer().getAllLevels()) {
                CovenantStoneIndex index = get(level);
                List<Long> known = new ArrayList<>(index.stones);
                for (long packed : known) {
                    BlockPos pos = BlockPos.of(packed);
                    if (!level.isLoaded(pos)) continue;
                    BlockState state = level.getBlockState(pos);
                    if (state.getBlock() instanceof CovenantStoneBlock stone) stone.refresh(level, pos, state);
                    else index.remove(pos);
                }
            }
        }
    }
}
