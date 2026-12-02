package dev.zsskayr.merlins_inferno.client;

import java.util.concurrent.atomic.AtomicInteger;
import java.util.function.Predicate;

import it.unimi.dsi.fastutil.HashCommon;
import it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * Which half of its 2x2 pair a Tiled Porcelain block is along an axis: an odd number of blocks above the start of its unbroken
 * line. Finding the start walks the line, and every block on the walk learns its own answer from it, so a line is walked
 * once however long it is.
 *
 * <p>A block change ({@code LevelRendererMixin}) only forgets the answers it can move: those of the blocks at most
 * {@link #MAX_RUN} above it on each axis, the only walks that pass through it. A chunk loading or unloading on the client
 * forgets everything, cheaply, by moving to a new epoch. The answers sit in primitive maps split in shards, each guarded by
 * its own lock, since chunk meshing asks from several threads at once.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class TiledLines {
    /**
     * The longest walk. A walk only ever reads the region being meshed, whose blocks stop well within this, so it costs
     * nothing in looks and bounds what a block change has to forget.
     */
    static final int MAX_RUN = 64;
    private static final int SHARDS = 64;
    /** Per shard; a full shard is emptied, which only costs walking those lines again. */
    private static final int SHARD_LIMIT = (1 << 16) / SHARDS;
    private static final int ABSENT = -1;
    private static final int EPOCH_MASK = 0x3FFFFFFF;

    /** Per axis, per shard: position to {@code epoch << 1 | answer}. */
    private static final Long2IntOpenHashMap[][] SECOND = new Long2IntOpenHashMap[3][SHARDS];
    /** Moves on every client chunk load or unload; an answer from an older epoch is stale. */
    private static final AtomicInteger EPOCH = new AtomicInteger();
    /** Moves on every forgetting, so a walk that raced one does not store what it found. */
    private static final AtomicInteger CHANGES = new AtomicInteger();
    private static volatile boolean empty = true;

    static {
        for (Long2IntOpenHashMap[] axis : SECOND) {
            for (int i = 0; i < SHARDS; i++) {
                axis[i] = new Long2IntOpenHashMap();
                axis[i].defaultReturnValue(ABSENT);
            }
        }
    }

    private TiledLines() {
    }

    private static Long2IntOpenHashMap shard(Long2IntOpenHashMap[] axis, long key) {
        return axis[(int) HashCommon.mix(key) & (SHARDS - 1)];
    }

    /** Forgets everything. */
    public static void invalidate() {
        CHANGES.incrementAndGet();
        EPOCH.incrementAndGet();
    }

    /** A block changed: forgets the answers of the blocks whose walk passes through it. */
    public static void blockChanged(BlockPos pos) {
        if (empty) {
            return;
        }
        CHANGES.incrementAndGet();
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (Direction.Axis axis : Direction.Axis.VALUES) {
            Long2IntOpenHashMap[] known = SECOND[axis.ordinal()];
            Direction up = Direction.get(Direction.AxisDirection.POSITIVE, axis);
            at.set(pos);
            for (int step = 0; step <= MAX_RUN; step++) {
                long key = at.asLong();
                Long2IntOpenHashMap shard = shard(known, key);
                synchronized (shard) {
                    shard.remove(key);
                }
                at.move(up);
            }
        }
    }

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (event.getLevel().isClientSide()) {
            invalidate();
        }
    }

    @SubscribeEvent
    public static void onChunkUnload(ChunkEvent.Unload event) {
        if (event.getLevel().isClientSide()) {
            invalidate();
        }
    }

    /**
     * @param same whether the block at a position belongs to the line
     * @param cache false when the answer depends on more than the world (an AE2 facade is drawn from a side of its cable)
     */
    public static boolean secondHalf(BlockPos pos, Direction.Axis axis, Predicate<BlockPos> same, boolean cache) {
        Long2IntOpenHashMap[] known = SECOND[axis.ordinal()];
        int epoch = EPOCH.get() & EPOCH_MASK;
        if (cache) {
            long key = pos.asLong();
            Long2IntOpenHashMap shard = shard(known, key);
            int hit;
            synchronized (shard) {
                hit = shard.get(key);
            }
            if (hit != ABSENT && (hit >>> 1) == epoch) {
                return (hit & 1) == 1;
            }
        }
        int changes = CHANGES.get();
        Direction down = Direction.get(Direction.AxisDirection.NEGATIVE, axis);
        BlockPos.MutableBlockPos at = pos.mutable();
        int above = 0;
        while (above < MAX_RUN) {
            at.move(down);
            if (!same.test(at)) {
                break;
            }
            above++;
        }
        if (cache && changes == CHANGES.get()) {
            empty = false;
            BlockPos.MutableBlockPos on = pos.mutable();
            for (int walked = 0; walked <= above; walked++) {
                long key = on.asLong();
                Long2IntOpenHashMap shard = shard(known, key);
                synchronized (shard) {
                    if (changes != CHANGES.get()) {
                        break; // a block changed meanwhile and may have forgotten part of this line already
                    }
                    if (shard.size() >= SHARD_LIMIT) {
                        shard.clear();
                    }
                    shard.put(key, epoch << 1 | ((above - walked) & 1));
                }
                on.move(down);
            }
        }
        return (above & 1) == 1;
    }
}
