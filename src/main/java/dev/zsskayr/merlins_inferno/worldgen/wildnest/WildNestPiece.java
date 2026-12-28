package dev.zsskayr.merlins_inferno.worldgen.wildnest;

import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestFit;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestSite;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Stuff;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.WildNests.Kind;
import java.util.EnumSet;
import java.util.Locale;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;

/** All of one wild nest. Every chunk takes its own columns out of the nest grown for that place ({@link GrownNests}), and what lives in them. */
public class WildNestPiece extends StructurePiece {
    private static final int SEA_TOP = 62, DEEP = 60, HIGH = 156;
    private final NestSite site;

    WildNestPiece(NestSite site) {
        super(WildNestContent.PIECE.get(), 0, box(site));
        this.site = site;
        setOrientation(Direction.SOUTH);
    }
    public WildNestPiece(CompoundTag tag) {
        super(WildNestContent.PIECE.get(), tag);
        this.site = new NestSite(Kind.valueOf(tag.getString("Kind").toUpperCase(Locale.ROOT)), tag.getInt("Size"), tag.getInt("Seed"), tag.getInt("X"), tag.getInt("Y"), tag.getInt("Z"), tag.getInt("Turn"));
    }
    private static BoundingBox box(NestSite site) {
        int reach = site.reach();
        return new BoundingBox(site.x() - reach, site.y() - DEEP, site.z() - reach, site.x() + reach, site.y() + HIGH, site.z() + reach);
    }
    @Override protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putString("Kind", site.kind().name().toLowerCase(Locale.ROOT));
        tag.putInt("Size", site.size());
        tag.putInt("Seed", site.seed());
        tag.putInt("X", site.x());
        tag.putInt("Y", site.y());
        tag.putInt("Z", site.z());
        tag.putInt("Turn", site.turn());
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structures, ChunkGenerator generator, RandomSource random, BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pos) {
        NestFit nest = GrownNests.of(level.getSeed(), site, level.getLevel().getServer().getResourceManager());
        int fromX = Math.max(chunkBox.minX(), boundingBox.minX()), fromZ = Math.max(chunkBox.minZ(), boundingBox.minZ());
        nest.build(new Land(level), fromX, fromZ, Math.min(chunkBox.maxX(), boundingBox.maxX()), Math.min(chunkBox.maxZ(), boundingBox.maxZ()));
        NestDwellers.settle(level, nest, chunkBox);
        // grass and flowers come later and look for the ground in these, which setBlock does not keep up
        Heightmap.primeHeightmaps(level.getChunk(chunkPos.x, chunkPos.z), EnumSet.of(Heightmap.Types.WORLD_SURFACE_WG, Heightmap.Types.OCEAN_FLOOR_WG));
    }

    static final class Land implements NestFit.Canvas {
        private final WorldGenLevel level;
        private final BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        private int columnX = Integer.MAX_VALUE, columnZ, surface;

        Land(WorldGenLevel level) { this.level = level; }

        /** The highest place in that column that is not air by nature: what stands over that are the trees of the chunks beside it. */
        private int surface(int x, int z) {
            if (x != columnX || z != columnZ) {
                columnX = x;
                columnZ = z;
                surface = level.getHeight(Heightmap.Types.WORLD_SURFACE_WG, x, z) - 1;
            }
            return surface;
        }

        @Override public void set(int x, int y, int z, Stuff b) {
            if (b == Stuff.AIR) {
                if (y <= surface(x, z) && !level.isEmptyBlock(at.set(x, y, z))) level.setBlock(at, Blocks.AIR.defaultBlockState(), Block.UPDATE_CLIENTS);
                return;
            }
            at.set(x, y, z);
            BlockState state = NestBlocks.of(b, y);
            level.setBlock(at, state, Block.UPDATE_CLIENTS);
            if (b == Stuff.VINE && level.getBlockState(at.move(0, 1, 0)).is(Blocks.CAVE_VINES)) level.setBlock(at, Blocks.CAVE_VINES_PLANT.defaultBlockState(), Block.UPDATE_CLIENTS);
        }

        @Override public void keep(int x, int z, int y) {
            int natural = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1;
            BlockState top = level.getBlockState(at.set(x, natural, z)), soil = top.is(Blocks.GRASS_BLOCK) || top.is(Blocks.PODZOL) || top.is(Blocks.SNOW_BLOCK) ? Blocks.DIRT.defaultBlockState() : top;
            boolean sea = natural < SEA_TOP && surface(x, z) >= natural + 1;
            for (int j = natural; j > y; j--) level.setBlock(at.set(x, j, z), (sea && j <= SEA_TOP ? Blocks.WATER : Blocks.AIR).defaultBlockState(), Block.UPDATE_CLIENTS);
            for (int j = natural; j < y; j++) level.setBlock(at.set(x, j, z), j < y - 3 ? NestBlocks.of(Stuff.STONE, j) : soil, Block.UPDATE_CLIENTS);
            for (int j = y - 1; j > y - 4 && j < natural; j--) if (level.getBlockState(at.set(x, j, z)).canOcclude()) level.setBlock(at, soil, Block.UPDATE_CLIENTS);
            level.setBlock(at.set(x, y, z), top, Block.UPDATE_CLIENTS);
        }

        @Override public void fill(int x, int y, int z, Stuff b) {
            for (int j = y; j > y - DEEP && j > level.getMinBuildHeight(); j--) {
                BlockState there = level.getBlockState(at.set(x, j, z));
                if (!there.isAir() && there.getFluidState().isEmpty() && !there.canBeReplaced()) return;
                level.setBlock(at, NestBlocks.of(b, j), Block.UPDATE_CLIENTS);
            }
        }
    }
}
