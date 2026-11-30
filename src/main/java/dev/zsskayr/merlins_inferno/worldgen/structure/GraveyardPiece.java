package dev.zsskayr.merlins_inferno.worldgen.structure;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModStructurePieceTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.StructureManager;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.IronBarsBlock;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkGenerator;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.StructurePiece;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceSerializationContext;
import net.minecraft.world.level.storage.loot.LootTable;

/**
 * A Gloommire burial ground, laid out from one seed and fitted to the ground column by column.
 *
 * <p>The large one is an old walled graveyard: iron railings between stone posts, rusted away in places, a broken
 * gate to the south and a stone path, overgrown, up to a mausoleum at the north end; rows of headstones on both sides
 * of the path, some tall, some sunk, some fallen, with sarcophagi among them and weathered statues. The mausoleum is a
 * stone house with a gabled roof and a stair in the floor down to a crypt of deepslate, where the old coffins lie,
 * with a chest at each end. The small one is a handful of graves alone in the woods, perhaps with a broken statue.
 *
 * <p>Everything is weathered: mossy and cracked stone, missing blocks, cobwebs. No light is placed, so the dead rise
 * here as anywhere in the Gloommire.
 *
 * <p>The plan comes from one random stream seeded by the piece, drawn in the same order in every chunk, and each
 * block reads the ground of its own column only (never a column outside the chunk being built), so the parts of the
 * graveyard that fall in different chunks agree. The mausoleum stands at one height for the whole house.
 */
public class GraveyardPiece extends StructurePiece {
    public static final ResourceKey<LootTable> CRYPT_LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "chests/gloommire_crypt"));
    private static final int HALF_W = 13, HALF_D = 11, SMALL = 7;

    private final int cx, cz, baseY;
    private final boolean large;
    private final long seed;

    public GraveyardPiece(int cx, int baseY, int cz, boolean large, long seed) {
        super(ModStructurePieceTypes.GRAVEYARD.get(), 0, box(cx, baseY, cz, large));
        this.cx = cx;
        this.cz = cz;
        this.baseY = baseY;
        this.large = large;
        this.seed = seed;
    }

    public GraveyardPiece(CompoundTag tag) {
        super(ModStructurePieceTypes.GRAVEYARD.get(), tag);
        this.cx = tag.getInt("CX");
        this.cz = tag.getInt("CZ");
        this.baseY = tag.getInt("BaseY");
        this.large = tag.getBoolean("Large");
        this.seed = tag.getLong("Seed");
    }

    private static BoundingBox box(int cx, int y, int cz, boolean large) {
        int w = large ? HALF_W + 1 : SMALL, d = large ? HALF_D + 1 : SMALL;
        return new BoundingBox(cx - w, y - 16, cz - d, cx + w, y + 24, cz + d);
    }

    @Override
    protected void addAdditionalSaveData(StructurePieceSerializationContext context, CompoundTag tag) {
        tag.putInt("CX", cx);
        tag.putInt("CZ", cz);
        tag.putInt("BaseY", baseY);
        tag.putBoolean("Large", large);
        tag.putLong("Seed", seed);
    }

    // ------------------------------------------------------------------------------------------------- placement

    private WorldGenLevel level;
    private BoundingBox clip;
    private RandomSource rng;

    private void put(int x, int y, int z, BlockState state) {
        if (clip.isInside(x, y, z)) {
            level.setBlock(new BlockPos(x, y, z), state, Block.UPDATE_CLIENTS);
        }
    }

    private boolean ours(int x, int z) {
        return x >= clip.minX() && x <= clip.maxX() && z >= clip.minZ() && z <= clip.maxZ();
    }

    /** The top solid block of a column; a column outside the chunk being built answers the base height. */
    private int ground(int x, int z) {
        return ours(x, z) ? level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, x, z) - 1 : baseY;
    }

    private boolean wet(int x, int z) {
        return ours(x, z) && !level.getFluidState(new BlockPos(x, ground(x, z) + 1, z)).isEmpty();
    }

    /** Places a block {@code dy} above the ground of its own column, unless that column stands in water. */
    private void putOn(int x, int dy, int z, BlockState state) {
        if (ours(x, z) && !wet(x, z)) {
            put(x, ground(x, z) + dy, z, state);
        }
    }

    private BlockState weathered(Block clean, Block mossy, Block cracked) {
        float f = rng.nextFloat();
        return (f < 0.35F ? mossy : f < 0.55F && cracked != null ? cracked : clean).defaultBlockState();
    }

    private BlockState stoneBrick() {
        return weathered(Blocks.STONE_BRICKS, Blocks.MOSSY_STONE_BRICKS, Blocks.CRACKED_STONE_BRICKS);
    }

    private BlockState wallPost() {
        return weathered(Blocks.STONE_BRICK_WALL, Blocks.MOSSY_STONE_BRICK_WALL, null);
    }

    @Override
    public void postProcess(WorldGenLevel level, StructureManager structureManager, ChunkGenerator generator, RandomSource random,
            BoundingBox chunkBox, ChunkPos chunkPos, BlockPos pos) {
        this.level = level;
        this.clip = chunkBox;
        this.rng = RandomSource.create(seed);
        if (large) {
            graveyard();
        } else {
            graves();
        }
        this.level = null;
    }

    // ------------------------------------------------------------------------------------------------- layouts

    private void graveyard() {
        int north = cz - HALF_D, south = cz + HALF_D;
        railing(cx - HALF_W, cx + HALF_W, north, south);
        int doorZ = north + 8;
        path(south, doorZ + 1);
        for (int side = -1; side <= 1; side += 2) {
            for (int col = 0; col < 3; col++) {
                int x = cx + side * (4 + col * 3);
                for (int z = doorZ + 2; z <= south - 3; z += 3) {
                    float pick = rng.nextFloat();
                    if (pick < 0.62F) {
                        grave(x, z);
                    } else if (pick < 0.78F) {
                        sarcophagus(x, z);
                    }
                }
            }
        }
        statue(cx - 2, cz + 2);
        statue(cx + 2, cz + 2);
        statue(cx - HALF_W + 2, north + 2);
        statue(cx + HALF_W - 2, north + 2);
        mausoleum(north + 1);
    }

    private void graves() {
        int n = 2 + rng.nextInt(5);
        for (int i = 0; i < n; i++) {
            int x = cx - SMALL + 2 + rng.nextInt(2 * SMALL - 3), z = cz - SMALL + 2 + rng.nextInt(2 * SMALL - 4);
            if (rng.nextFloat() < 0.2F) {
                sarcophagus(x, z);
            } else {
                grave(x, z);
            }
        }
        if (rng.nextFloat() < 0.4F) {
            statue(cx + rng.nextInt(5) - 2, cz + rng.nextInt(5) - 2);
        }
    }

    // ------------------------------------------------------------------------------------------------- parts

    /** Iron railings between stone posts, rusted through in places, with a broken gate in the south side. */
    private void railing(int x0, int x1, int z0, int z1) {
        for (int x = x0; x <= x1; x++) {
            railCell(x, z0, true, false);
            railCell(x, z1, true, Math.abs(x - cx) <= 1);
        }
        for (int z = z0 + 1; z < z1; z++) {
            railCell(x0, z, false, false);
            railCell(x1, z, false, false);
        }
        for (int side = -1; side <= 1; side += 2) {
            int x = cx + side * 2;
            for (int y = 1; y <= 3; y++) {
                putOn(x, y, z1, y == 3 ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : stoneBrick());
            }
        }
    }

    private void railCell(int x, int z, boolean alongX, boolean gate) {
        float gap = rng.nextFloat(), top = rng.nextFloat();
        BlockState low = wallPost(), high = wallPost();
        if (gate) {
            return;
        }
        if ((alongX ? x - cx : z - cz) % 4 == 0) {
            putOn(x, 1, z, low);
            if (top < 0.75F) {
                putOn(x, 2, z, high);
            }
            return;
        }
        if (gap < 0.18F) {
            return; // rusted away
        }
        BlockState bars = Blocks.IRON_BARS.defaultBlockState()
                .setValue(alongX ? IronBarsBlock.EAST : IronBarsBlock.NORTH, true)
                .setValue(alongX ? IronBarsBlock.WEST : IronBarsBlock.SOUTH, true);
        putOn(x, 1, z, bars);
        if (top < 0.6F) {
            putOn(x, 2, z, bars);
        }
    }

    /** A worn stone path three wide, overgrown in places, from the gate up to the mausoleum's door. */
    private void path(int fromZ, int toZ) {
        for (int z = toZ; z <= fromZ; z++) {
            for (int x = cx - 1; x <= cx + 1; x++) {
                float f = rng.nextFloat();
                if (f < 0.2F) {
                    continue;
                }
                Block b = f < 0.45F ? Blocks.MOSSY_COBBLESTONE : f < 0.7F ? Blocks.COBBLESTONE : f < 0.85F ? Blocks.GRAVEL : Blocks.COARSE_DIRT;
                putOn(x, 0, z, b.defaultBlockState());
            }
        }
    }

    /** A headstone with its plot before it: standing, tall, sunk, or fallen flat over the plot. */
    private void grave(int x, int z) {
        float kind = rng.nextFloat(), stone = rng.nextFloat(), plot = rng.nextFloat();
        Block[] walls = {Blocks.COBBLESTONE_WALL, Blocks.MOSSY_COBBLESTONE_WALL, Blocks.STONE_BRICK_WALL,
                Blocks.MOSSY_STONE_BRICK_WALL, Blocks.ANDESITE_WALL, Blocks.TUFF_WALL};
        BlockState head = walls[Math.min(walls.length - 1, (int) (stone * walls.length))].defaultBlockState();
        if (kind < 0.55F) {
            putOn(x, 1, z, head);
        } else if (kind < 0.75F) {
            putOn(x, 1, z, head);
            putOn(x, 2, z, head);
        } else if (kind < 0.9F) {
            putOn(x, 1, z, Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState()); // sunk: only the top shows
        } else {
            putOn(x, 1, z + 1, Blocks.STONE_BRICK_SLAB.defaultBlockState()); // fallen over its own plot
        }
        Block mound = plot < 0.4F ? Blocks.COARSE_DIRT : plot < 0.7F ? Blocks.PODZOL : plot < 0.9F ? Blocks.ROOTED_DIRT : Blocks.MUD;
        putOn(x, 0, z + 1, mound.defaultBlockState());
    }

    /** A stone coffin three long under a slab lid, the lid broken off now and then. */
    private void sarcophagus(int x, int z) {
        float lid = rng.nextFloat();
        BlockState middle = stoneBrick();
        for (int i = 0; i < 3; i++) {
            putOn(x, 1, z + i, i == 1 ? middle : Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            if (lid > 0.25F || i != 1) {
                putOn(x, 2, z + i, Blocks.STONE_BRICK_SLAB.defaultBlockState());
            }
        }
    }

    /** A weathered figure on a plinth; some have lost their head, some lie broken at their feet. */
    private void statue(int x, int z) {
        float state = rng.nextFloat();
        BlockState body = wallPost();
        putOn(x, 1, z, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
        putOn(x, 2, z, body);
        if (state < 0.75F) {
            putOn(x, 3, z, Blocks.MOSSY_STONE_BRICK_WALL.defaultBlockState());
        }
        if (state < 0.45F) {
            putOn(x, 4, z, Blocks.POLISHED_ANDESITE.defaultBlockState());
        } else if (state >= 0.75F) {
            putOn(x + 1, 1, z, Blocks.MOSSY_STONE_BRICK_SLAB.defaultBlockState());
        }
    }

    /** The mausoleum (7 by 8, gabled) over its crypt; z0 is its north wall. */
    private void mausoleum(int z0) {
        int x0 = cx - 3, x1 = cx + 3, z1 = z0 + 7;
        int floor = baseY;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                // foundation down to the ground (or the floor sunk into it), then walls five high with a south doorway
                for (int y = Math.min(floor, ground(x, z)); y <= floor; y++) {
                    put(x, y, z, wall ? stoneBrick() : Blocks.POLISHED_ANDESITE.defaultBlockState());
                }
                for (int y = floor + 1; y <= floor + 5; y++) {
                    boolean door = z == z1 && x == cx && y <= floor + 2;
                    float decay = rng.nextFloat();
                    BlockState brick = (x == x0 || x == x1) && (z == z0 || z == z1)
                            ? Blocks.CHISELED_STONE_BRICKS.defaultBlockState() : stoneBrick();
                    if (wall && !door && decay > 0.06F) {
                        put(x, y, z, brick);
                    } else {
                        put(x, y, z, !wall && y == floor + 5 && decay < 0.15F ? Blocks.COBWEB.defaultBlockState() : Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
        // the gable: stairs rising from both eaves to a ridge of slabs, a stone fill under them
        for (int z = z0 - 1; z <= z1 + 1; z++) {
            boolean eave = z < z0 || z > z1;
            for (int k = 0; k <= 3; k++) {
                int y = floor + 6 + k;
                boolean gone = rng.nextFloat() < 0.08F;
                BlockState fill = stoneBrick();
                if (k < 3) {
                    if (!gone) {
                        put(x0 - 1 + k, y, z, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.EAST));
                        put(x1 + 1 - k, y, z, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.WEST));
                    }
                    if (!eave) {
                        for (int x = x0 + k; x <= x1 - k; x++) {
                            put(x, y, z, fill);
                        }
                    }
                } else if (!gone) {
                    for (int x = cx - 1; x <= cx + 1; x++) {
                        put(x, y, z, Blocks.STONE_BRICK_SLAB.defaultBlockState());
                    }
                }
            }
        }
        // inside: a sarcophagus against the west wall; the stair down to the crypt runs along the east wall
        for (int i = 0; i < 2; i++) {
            put(x0 + 1, floor + 1, z0 + 2 + i, Blocks.CHISELED_STONE_BRICKS.defaultBlockState());
            put(x0 + 1, floor + 2, z0 + 2 + i, Blocks.STONE_BRICK_SLAB.defaultBlockState());
        }
        crypt(x0, x1, z0, z1, floor);
    }

    private void crypt(int x0, int x1, int z0, int z1, int floor) {
        int bottom = floor - 6;
        for (int x = x0; x <= x1; x++) {
            for (int z = z0; z <= z1; z++) {
                boolean wall = x == x0 || x == x1 || z == z0 || z == z1;
                for (int y = bottom; y < floor; y++) {
                    boolean shell = wall || y == bottom || y == floor - 1;
                    float f = rng.nextFloat();
                    if (shell) {
                        put(x, y, z, (f < 0.3F ? Blocks.CRACKED_DEEPSLATE_BRICKS : f < 0.45F ? Blocks.DEEPSLATE_TILES : Blocks.DEEPSLATE_BRICKS).defaultBlockState());
                    } else {
                        put(x, y, z, y == floor - 2 && f < 0.2F ? Blocks.COBWEB.defaultBlockState() : Blocks.AIR.defaultBlockState());
                    }
                }
            }
        }
        // the stair: from the mausoleum floor down along the east side, heading north
        int sx = x1 - 1;
        for (int i = 0; i <= 4; i++) {
            int y = floor - i, z = z1 - 2 - i;
            put(sx, y, z, Blocks.STONE_BRICK_STAIRS.defaultBlockState().setValue(StairBlock.FACING, Direction.SOUTH));
            for (int h = 1; h <= 3; h++) {
                put(sx, y + h, z, Blocks.AIR.defaultBlockState());
            }
        }
        // coffins along the west wall, a chest at each end of the crypt
        for (int z = z0 + 1; z <= z1 - 1; z += 2) {
            put(x0 + 1, bottom + 1, z, Blocks.POLISHED_DEEPSLATE.defaultBlockState());
            put(x0 + 1, bottom + 2, z, Blocks.POLISHED_DEEPSLATE_SLAB.defaultBlockState());
        }
        chest(cx, bottom + 1, z0 + 1, Direction.SOUTH);
        chest(cx - 1, bottom + 1, z1 - 1, Direction.NORTH);
    }

    private void chest(int x, int y, int z, Direction facing) {
        if (!clip.isInside(x, y, z)) {
            return;
        }
        BlockPos at = new BlockPos(x, y, z);
        level.setBlock(at, Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, facing), Block.UPDATE_CLIENTS);
        if (level.getBlockEntity(at) instanceof RandomizableContainerBlockEntity chest) {
            chest.setLootTable(CRYPT_LOOT, seed ^ at.asLong());
        }
    }
}
