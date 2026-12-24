package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.client.renderer.BiomeColors;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.GrassColor;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.DoublePlantBlock;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RegisterColorHandlersEvent;

/**
 * Wild Grass and the leaves of the wild flora take the grass colour of their biome, in any dimension, and go half the way to
 * moss where they grow on some. Seed heads, petals and wood have no tint index and keep their own colour.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class WildGrassTint {
    /** The tint that makes the grass look like the moss block, a shade darker, and how far a plant on moss goes to it. */
    static final int MOSS = 0x9CB954;
    static final float TO_MOSS = .5F;
    /** Blocks round the root that count. Sodium shows a chunk builder no more than 2 beyond its section. */
    static final int REACH = 2;
    /** How long an answer holds, in nanoseconds: for the faces of one plant, never for the next build of its section. */
    private static final long HOLDS = 1_000_000L;
    private static final ThreadLocal<Last> LAST = ThreadLocal.withInitial(Last::new);

    private WildGrassTint() {}

    /** Whether there is moss so many blocks from a plant's soil. */
    interface Moss {
        boolean at(int dx, int dy, int dz);
    }

    /** The share asked for last on this thread. A plant asks once per face. */
    private static final class Last {
        private long root, time;
        private int level;
        private float share;
    }

    @SubscribeEvent
    public static void blockColors(RegisterColorHandlersEvent.Block event) {
        event.register((state, level, pos, tintIndex) -> level == null || pos == null
                ? GrassColor.getDefaultColor() : colour(level, pos),
                ModBlocks.WILD_GRASS.get(), ModBlocks.WILDFLOWERS.get(), ModBlocks.WILD_FERN.get(), ModBlocks.WILD_SHRUB.get());
        // Both halves read the colour at the root, or a biome border would cut the plant in two.
        event.register((state, level, pos, tintIndex) -> level == null || pos == null
                ? GrassColor.getDefaultColor() : colour(level,
                        state.getValue(DoublePlantBlock.HALF) == DoubleBlockHalf.UPPER ? pos.below() : pos),
                ModBlocks.TALL_WILD_GRASS.get(), ModBlocks.TALL_WILDFLOWERS.get(), ModBlocks.REEDS.get());
    }

    private static int colour(BlockAndTintGetter level, BlockPos root) {
        Last last = LAST.get();
        long key = root.asLong(), now = System.nanoTime();
        int id = System.identityHashCode(level);
        if (last.root != key || last.level != id || now - last.time > HOLDS) {
            BlockPos.MutableBlockPos by = new BlockPos.MutableBlockPos();
            last.share = mossShare((dx, dy, dz) -> level.getBlockState(by.setWithOffset(root, dx, dy - 1, dz)).is(Blocks.MOSS_BLOCK));
            last.root = key;
            last.level = id;
            last.time = now;
        }
        return towardsMoss(BiomeColors.getAverageGrassColor(level, root), last.share * TO_MOSS);
    }

    /**
     * All of it on moss; beside moss, the part of the ground round the plant that is. It looks at the soil's own height and the step
     * above, never below: there the upper half of a tall plant could see less than the lower one, and take another colour.
     */
    static float mossShare(Moss moss) {
        if (moss.at(0, 0, 0)) return 1;
        int found = 0;
        for (int dz = -REACH; dz <= REACH; dz++) {
            for (int dx = -REACH; dx <= REACH; dx++) if (moss.at(dx, 0, dz) || moss.at(dx, 1, dz)) found++;
        }
        return found / (float) ((2 * REACH + 1) * (2 * REACH + 1));
    }

    static int towardsMoss(int colour, float share) {
        if (share <= 0) return colour;
        int mixed = colour & 0xFF000000;
        for (int shift = 0; shift <= 16; shift += 8) {
            int from = colour >> shift & 255, to = MOSS >> shift & 255;
            mixed |= Math.round(from + (to - from) * share) << shift;
        }
        return mixed;
    }

    @SubscribeEvent
    public static void itemColors(RegisterColorHandlersEvent.Item event) {
        event.register((stack, tintIndex) -> 0xFF000000 | GrassColor.getDefaultColor(),
                ModItems.WILD_GRASS_ITEM.get(), ModItems.TALL_WILD_GRASS_ITEM.get(), ModItems.WILDFLOWERS_ITEM.get(),
                ModItems.WILD_FERN_ITEM.get(), ModItems.REEDS_ITEM.get(), ModItems.WILD_SHRUB_ITEM.get());
    }
}
