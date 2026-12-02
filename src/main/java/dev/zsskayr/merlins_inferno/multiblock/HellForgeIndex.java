package dev.zsskayr.merlins_inferno.multiblock;

import java.util.Map;
import java.util.WeakHashMap;

import javax.annotation.Nullable;

import it.unimi.dsi.fastutil.longs.Long2LongOpenHashMap;
import it.unimi.dsi.fastutil.longs.LongArrayList;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.BlockEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.blockentity.HellForgeBlockEntity;

/**
 * Server side: every block of a formed Hell Forge (its whole box, shell and hollow, plus the spot above its corner where a taller
 * tower would grow) mapped to the forge's Controller. A Vault, a pipe or a block change then finds its forge with one lookup
 * instead of searching the blocks around it.
 *
 * <p>A Controller claims its box when it forms and releases it when it unforms, is broken or unloads. An entry is only a hint:
 * whoever reads it still asks the Controller (formed, and owning that position), so a stale entry costs a miss, never the wrong
 * forge. A block changing inside a claimed box asks its forge to check the structure on its next tick.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class HellForgeIndex {
    private static final long NONE = Long.MAX_VALUE;
    private static final long[] EMPTY = new long[0];
    /** Per level; only the server thread touches it. */
    private static final Map<Level, Long2LongOpenHashMap> BY_LEVEL = new WeakHashMap<>();

    private HellForgeIndex() {
    }

    @Nullable
    private static Long2LongOpenHashMap map(Level level, boolean create) {
        Long2LongOpenHashMap map = BY_LEVEL.get(level);
        if (map == null && create) {
            map = new Long2LongOpenHashMap();
            map.defaultReturnValue(NONE);
            BY_LEVEL.put(level, map);
        }
        return map;
    }

    /**
     * Claims the box of a forge for its Controller and returns the positions taken, to be handed back to {@link #release}. The box
     * is taken over from whatever held it; the spot above the corner only when it is free, since it may be the floor of a forge
     * built on top of this one.
     */
    public static long[] claim(Level level, BlockPos controller, BlockPos core, HellForgeStructure.Shape shape) {
        if (level.isClientSide) {
            return EMPTY;
        }
        Long2LongOpenHashMap map = map(level, true);
        long owner = controller.asLong();
        int r = shape.radius();
        LongArrayList taken = new LongArrayList((2 * r + 1) * (2 * r + 1) * shape.height() + 1);
        for (int dx = -r; dx <= r; dx++) {
            for (int dy = shape.yMin(); dy <= shape.yMax(); dy++) {
                for (int dz = -r; dz <= r; dz++) {
                    long key = BlockPos.asLong(core.getX() + dx, core.getY() + dy, core.getZ() + dz);
                    map.put(key, owner);
                    taken.add(key);
                }
            }
        }
        long above = BlockPos.asLong(core.getX() + r, core.getY() + shape.yMax() + 1, core.getZ() + r);
        if (map.putIfAbsent(above, owner) == NONE) {
            taken.add(above);
        }
        return taken.toLongArray();
    }

    /** Gives back what {@link #claim} took, leaving alone any position another Controller has taken since. */
    public static void release(Level level, BlockPos controller, long[] claimed) {
        if (claimed.length == 0) {
            return;
        }
        Long2LongOpenHashMap map = map(level, false);
        if (map == null) {
            return;
        }
        long owner = controller.asLong();
        for (long key : claimed) {
            map.remove(key, owner);
        }
        if (map.isEmpty()) {
            BY_LEVEL.remove(level);
        }
    }

    /** The loaded Controller that claims this position, or null. Not checked against the structure: the caller does that. */
    @Nullable
    public static HellForgeBlockEntity controllerFor(Level level, BlockPos pos) {
        Long2LongOpenHashMap map = level.isClientSide ? null : map(level, false);
        if (map == null) {
            return null;
        }
        long owner = map.get(pos.asLong());
        if (owner == NONE) {
            return null;
        }
        BlockPos controller = BlockPos.of(owner);
        return level.hasChunkAt(controller) && level.getBlockEntity(controller) instanceof HellForgeBlockEntity forge ? forge : null;
    }

    /** A block changed: if it belongs to a forge, that forge looks at its structure again on its next tick. */
    @SubscribeEvent
    static void onNeighbourNotify(BlockEvent.NeighborNotifyEvent event) {
        if (BY_LEVEL.isEmpty() || !(event.getLevel() instanceof ServerLevel level)) {
            return;
        }
        HellForgeBlockEntity forge = controllerFor(level, event.getPos());
        if (forge != null) {
            forge.requestStructureCheck();
        }
    }
}
