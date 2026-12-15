package dev.zsskayr.merlins_inferno.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicReferenceArray;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import dev.zsskayr.merlins_inferno.registry.ModBlocks;

/**
 * The border lines of Polished Tarmac. Nothing is stored in the blocks: the top face picks, from the eight blocks around,
 * one of the 256 tiles tools/gen_polished_tarmac.py draws, so a road looks the same however it was laid or pasted.
 * Only neighbours one block away are read, which is as far as a block change makes the game redraw.
 */
public final class PolishedTarmacModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<Integer> ROAD = new ModelProperty<>();
    /** The generator's key bits, in order: N E S W NW NE SW SE, as x and z steps. */
    private static final int[][] AROUND = {{0, -1}, {1, 0}, {0, 1}, {-1, 0}, {-1, -1}, {1, -1}, {-1, 1}, {1, 1}};
    private static final int VERTEX_SIZE = 8; // DefaultVertexFormat.BLOCK, in ints
    private static final int UV_OFFSET = 4;
    private static final int GRID = 16;

    private final TextureAtlasSprite sheet;
    private final Map<BakedQuad, AtomicReferenceArray<BakedQuad>> tiles = new ConcurrentHashMap<>();

    public PolishedTarmacModel(BakedModel original, TextureAtlasSprite sheet) {
        super(original);
        this.sheet = sheet;
    }

    @Override
    public @NotNull ModelData getModelData(@NotNull BlockAndTintGetter level, @NotNull BlockPos pos, @NotNull BlockState state,
                                           @NotNull ModelData data) {
        int key = 0;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        for (int i = 0; i < AROUND.length; i++) {
            at.setWithOffset(pos, AROUND[i][0], 0, AROUND[i][1]);
            if (roadGoesOn(level, at)) {
                key |= 1 << i;
            }
        }
        return super.getModelData(level, pos, state, data).derive().with(ROAD, key).build();
    }

    /** More Polished Tarmac, or a tarmac slab or stair carrying the road up or down, which gets no line across it. */
    private static boolean roadGoesOn(BlockAndTintGetter level, BlockPos.MutableBlockPos at) {
        BlockState state = level.getBlockState(at);
        if (state.is(ModBlocks.POLISHED_TARMAC.get())) {
            return true;
        }
        if (state.isAir()) {
            state = level.getBlockState(at.move(Direction.DOWN));
        }
        return state.is(ModBlocks.TARMAC_SLAB.get()) || state.is(ModBlocks.TARMAC_STAIRS.get());
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource rand,
                                             @NotNull ModelData data, @Nullable RenderType renderType) {
        List<BakedQuad> quads = super.getQuads(state, side, rand, data, renderType);
        Integer key = data.get(ROAD);
        if (key == null || quads.isEmpty()) {
            return quads; // the item and other places without a neighbourhood keep the framed texture
        }
        List<BakedQuad> out = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            out.add(quad.getDirection() == Direction.UP ? tile(quad, key) : quad);
        }
        return out;
    }

    private BakedQuad tile(BakedQuad quad, int key) {
        AtomicReferenceArray<BakedQuad> made = tiles.computeIfAbsent(quad, q -> new AtomicReferenceArray<>(GRID * GRID));
        BakedQuad done = made.get(key);
        if (done == null) {
            done = remap(quad, key);
            made.set(key, done);
        }
        return done;
    }

    private BakedQuad remap(BakedQuad quad, int key) {
        int[] vertices = quad.getVertices().clone();
        TextureAtlasSprite from = quad.getSprite();
        for (int i = 0; i < 4; i++) {
            int o = i * VERTEX_SIZE + UV_OFFSET;
            float u = (Float.intBitsToFloat(vertices[o]) - from.getU0()) / (from.getU1() - from.getU0());
            float v = (Float.intBitsToFloat(vertices[o + 1]) - from.getV0()) / (from.getV1() - from.getV0());
            vertices[o] = Float.floatToRawIntBits(sheet.getU0() + (sheet.getU1() - sheet.getU0()) * (key % GRID + u) / GRID);
            vertices[o + 1] = Float.floatToRawIntBits(sheet.getV0() + (sheet.getV1() - sheet.getV0()) * (key / GRID + v) / GRID);
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), sheet, quad.isShade(), quad.hasAmbientOcclusion());
    }
}
