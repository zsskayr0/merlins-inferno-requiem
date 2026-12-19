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
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.levelgen.Heightmap;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.RoadRuins;

/**
 * Lays the remains of the old roads ({@link RoadRuins} says where) as the land is laid. The pieces are ruins drawn ahead
 * of time, one to six piers each, in {@code data/merlins_inferno/oblivion/road_ruins.bin}; a pier whose foot hangs over
 * the ground is carried down to it.
 */
final class OblivionRoadRuins {
    private static final String FILE = "/data/merlins_inferno/oblivion/road_ruins.bin";
    private static final Rotation[] TURNS = {Rotation.NONE, Rotation.CLOCKWISE_90, Rotation.CLOCKWISE_180, Rotation.COUNTERCLOCKWISE_90};
    /** A foot is not carried further down than this. */
    private static final int DEEPEST = 200;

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
                ModBlocks.GRAVE_SANDSTONE.get().defaultBlockState(), ModBlocks.POLISHED_BLIGHTSTONE.get().defaultBlockState()};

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
                    if (piece.blocks[at] != 0) {
                        OblivionColumn column = OblivionTerrain.column(x, z);
                        for (int y = base - 1; y > column.top && y >= Math.max(low, base - DEEPEST); y--) {
                            long h = (x * 73428767L ^ y * 912931L ^ z * 438289L) * 0x9E3779B97F4A7C15L;
                            set(chunk, floor, surface, x, y, z, Pieces.FOOT[(int) (h >>> 61)]);
                        }
                    }
                }
            }
        }
    }

    private static void set(ChunkAccess chunk, Heightmap floor, Heightmap surface, int x, int y, int z, BlockState state) {
        chunk.getSection(chunk.getSectionIndex(y)).setBlockState(x & 15, y & 15, z & 15, state, false);
        floor.update(x & 15, y, z & 15, state);
        surface.update(x & 15, y, z & 15, state);
    }
}
