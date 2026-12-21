package dev.zsskayr.merlins_inferno.worldgen.oblivion;

import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.util.ArrayList;
import java.util.List;
import java.util.zip.GZIPInputStream;

import com.mojang.brigadier.exceptions.CommandSyntaxException;
import net.minecraft.commands.arguments.blocks.BlockStateParser;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.storage.loot.LootTable;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.RoadRuins;

/**
 * Lays the remains of the old roads ({@link RoadRuins} says where) as the land is laid. The pieces are ruins drawn ahead
 * of time, one to six piers each, in {@code data/merlins_inferno/oblivion/road_ruins.bin}; a pier whose foot hangs over
 * the ground is carried down to it. Some ruins keep a chest somebody left on the road.
 */
final class OblivionRoadRuins {
    private static final String FILE = "/data/merlins_inferno/oblivion/road_ruins.bin";
    private static final Rotation[] TURNS = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};
    /** A foot is not carried further down than this. */
    private static final int DEEPEST = 200;
    private static final ResourceKey<LootTable> CHEST_LOOT = ResourceKey.create(Registries.LOOT_TABLE,
            ResourceLocation.fromNamespaceAndPath("merlins_inferno", "chests/road_ruin"));
    /** How many places on the road are tried for the chest before the ruin goes without. */
    private static final int CHEST_TRIES = 64;
    /** Where the road runs between its kerbs, across a piece. */
    private static final int ROAD_LEFT = 11, ROAD_WIDTH = 7;

    /** One ruin: {@code blocks[(y * length + z) * width + x]} indexes its states, 0 for nothing; the states once per turn. */
    private record Piece(int piers, int height, int length, int width, byte[] blocks, BlockState[][] states) {
    }

    /** Read on first use, once the blocks are registered. */
    private static final class Pieces {
        static final Piece[][] BY_PIERS = read();
        static final BlockState[] FOOT = {
                ModBlocks.BLIGHTSTONE_BRICKS.get().defaultBlockState(), ModBlocks.BLIGHTSTONE_BRICKS.get().defaultBlockState(),
                ModBlocks.BLIGHTSTONE_BRICKS.get().defaultBlockState(), ModBlocks.CRACKED_BLIGHTSTONE_BRICKS.get().defaultBlockState(),
                ModBlocks.CRACKED_BLIGHTSTONE_BRICKS.get().defaultBlockState(), ModBlocks.BLIGHTSTONE.get().defaultBlockState(),
                ModBlocks.GRAVE_SANDSTONE.get().defaultBlockState(), ModBlocks.BLIGHTSTONE_BRICKS.get().defaultBlockState()};

        private static Piece[][] read() {
            List<List<Piece>> found = new ArrayList<>();
            for (int i = 0; i <= RoadRuins.MAX_PIERS; i++) {
                found.add(new ArrayList<>());
            }
            try (InputStream raw = OblivionRoadRuins.class.getResourceAsStream(FILE)) {
                if (raw == null) {
                    throw new IOException("missing " + FILE);
                }
                DataInputStream in = new DataInputStream(new GZIPInputStream(raw));
                for (int count = in.readInt(); count > 0; count--) {
                    int piers = in.readByte(), height = in.readShort(), length = in.readShort(), width = in.readShort();
                    BlockState[][] states = new BlockState[TURNS.length][in.readShort()];
                    for (int i = 0; i < states[0].length; i++) {
                        BlockState state = BlockStateParser.parseForBlock(BuiltInRegistries.BLOCK.asLookup(), in.readUTF(), false).blockState();
                        for (int turn = 0; turn < TURNS.length; turn++) {
                            states[turn][i] = state.rotate(TURNS[turn]);
                        }
                    }
                    byte[] blocks = new byte[height * length * width];
                    in.readFully(blocks);
                    if (width != RoadRuins.WIDTH || length != piers * RoadRuins.SPAN) {
                        throw new IOException("a road ruin of " + piers + " piers measures " + length + " by " + width);
                    }
                    found.get(piers).add(new Piece(piers, height, length, width, blocks, states));
                }
            } catch (IOException e) {
                throw new UncheckedIOException(e);
            } catch (CommandSyntaxException e) {
                throw new IllegalStateException("road ruins name a block that does not exist", e);
            }
            Piece[][] pieces = new Piece[found.size()][];
            for (int i = 0; i < pieces.length; i++) {
                pieces[i] = found.get(i).toArray(Piece[]::new);
            }
            return pieces;
        }
    }

    private OblivionRoadRuins() {
    }

    /** The masonry of a pier's foot at a place; the tower a road stands on wears the same. */
    static BlockState foot(int x, int y, int z) {
        long h = (x * 73428767L ^ y * 912931L ^ z * 438289L) * 0x9E3779B97F4A7C15L;
        return Pieces.FOOT[(int) (h >>> 61)];
    }

    static void place(ChunkAccess chunk, Heightmap floor, Heightmap surface) {
        RoadRuins roads = OblivionTerrain.core().roads();
        long seed = OblivionTerrain.core().seed();
        ChunkPos pos = chunk.getPos();
        List<RoadRuins.Group> groups = new ArrayList<>(2);
        roads.near(pos.getMinBlockX(), pos.getMinBlockZ(), pos.getMaxBlockX(), pos.getMaxBlockZ(), groups);
        int low = chunk.getMinBuildHeight(), high = chunk.getMaxBuildHeight();
        for (RoadRuins.Group group : groups) {
            int deck = roads.deck(group);
            Piece[] choice = Pieces.BY_PIERS[group.piers()];
            if (deck == RoadRuins.NONE || choice.length == 0) {
                continue;
            }
            Piece piece = choice[group.pick() % choice.length];
            BlockState[] states = piece.states[group.turns()];
            int base = deck - RoadRuins.DECK, layer = piece.length * piece.width;
            int chest = group.hasChest() ? chestCell(piece, group.chest()) : -1;
            for (int x = Math.max(pos.getMinBlockX(), group.minX()); x <= Math.min(pos.getMaxBlockX(), group.maxX()); x++) {
                for (int z = Math.max(pos.getMinBlockZ(), group.minZ()); z <= Math.min(pos.getMaxBlockZ(), group.maxZ()); z++) {
                    int at = group.pieceZ(x, z) * piece.width + group.pieceX(x, z);
                    for (int py = 0; py < piece.height; py++) {
                        int block = piece.blocks[py * layer + at] & 0xFF, y = base + py;
                        if (block != 0 && y >= low && y < high) {
                            BlockState state = py == RoadRuins.DECK ? RuinedTarmac.lay(states[block], x, z, seed) : states[block];
                            set(chunk, floor, surface, x, y, z, state);
                        }
                    }
                    if (at == chest) {
                        placeChest(chunk, floor, surface, x, base + RoadRuins.DECK + 1, z, group, at % piece.width);
                    }
                    if (piece.blocks[at] != 0) {
                        OblivionColumn column = OblivionTerrain.column(x, z);
                        for (int y = base - 1; y > column.top && y >= Math.max(low, base - DEEPEST); y--) {
                            set(chunk, floor, surface, x, y, z, foot(x, y, z));
                        }
                    }
                }
            }
        }
    }

    /**
     * The cell of a piece ({@code z * width + x}) that holds the group's chest, or -1: a place where the road surface is
     * still there with nothing standing on it. The group alone decides it, so every chunk agrees.
     */
    private static int chestCell(Piece piece, long hash) {
        int layer = piece.length * piece.width;
        if (piece.height <= RoadRuins.DECK + 1) {
            return -1;
        }
        for (int i = 0; i < CHEST_TRIES; i++) {
            long h = (hash + i) * 0x9E3779B97F4A7C15L;
            h ^= h >>> 29;
            int x = ROAD_LEFT + (int) Math.floorMod(h, (long) ROAD_WIDTH), z = (int) Math.floorMod(h >>> 24, (long) piece.length);
            int at = z * piece.width + x, road = piece.blocks[RoadRuins.DECK * layer + at] & 0xFF;
            if (road != 0 && piece.states[0][road].is(ModBlocks.TARMAC.get()) && piece.blocks[(RoadRuins.DECK + 1) * layer + at] == 0) {
                return at;
            }
        }
        return -1;
    }

    /** The chest stands square to the road: its back to the nearer kerb, opening towards the middle of the road. */
    private static void placeChest(ChunkAccess chunk, Heightmap floor, Heightmap surface, int x, int y, int z, RoadRuins.Group group, int pieceX) {
        long hash = group.chest();
        int middle = ROAD_LEFT + ROAD_WIDTH / 2;
        boolean east = pieceX == middle ? (hash >>> 3 & 1) == 0 : pieceX < middle; // a piece runs south, so its road is crossed east-west
        if (y < chunk.getMinBuildHeight() || y >= chunk.getMaxBuildHeight()) {
            return;
        }
        BlockState state = Blocks.CHEST.defaultBlockState().setValue(ChestBlock.FACING, east ? Direction.EAST : Direction.WEST)
                .rotate(TURNS[group.turns()]);
        set(chunk, floor, surface, x, y, z, state);
        ChestBlockEntity entity = new ChestBlockEntity(new BlockPos(x, y, z), state);
        entity.setLootTable(CHEST_LOOT, hash);
        chunk.setBlockEntity(entity);
    }

    private static void set(ChunkAccess chunk, Heightmap floor, Heightmap surface, int x, int y, int z, BlockState state) {
        chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x & 15, y & 15, z & 15, state, false);
        floor.update(x & 15, y, z & 15, state);
        surface.update(x & 15, y, z & 15, state);
    }
}
