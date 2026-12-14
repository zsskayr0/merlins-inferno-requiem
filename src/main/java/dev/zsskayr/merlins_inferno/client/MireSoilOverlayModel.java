package dev.zsskayr.merlins_inferno.client;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * A thin, cutout fringe of mire on the exposed upper faces of adjacent ground. One wrapper carries every fringe (mire soil,
 * quicksilt): the four neighbours are read once for all of them, the block above a neighbour only when that neighbour is a
 * source, and a block with no fringe gets its model data back untouched.
 */
public final class MireSoilOverlayModel extends BakedModelWrapper<BakedModel> {
    /**
     * One fringe: the ground it spreads from, its 16-frame sprite strip, how far above the face it floats (each fringe its own
     * height, so they never z-fight) and the blocks that never wear it besides the source itself.
     */
    public record Layer(Block source, TextureAtlasSprite sprite, float lift, List<Block> exempt) {
        boolean skips(BlockState state) {
            if (state.is(source)) return true;
            for (Block block : exempt) if (state.is(block)) return true;
            return false;
        }
    }

    /** Four bits per layer, layer {@code i} at bits {@code 4i..4i+3}: which of N, E, S, W hold its source with open sky above. */
    private static final ModelProperty<Integer> MASKS = new ModelProperty<>();
    private static final Direction[] DIRECTIONS = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};
    private record Key(BakedQuad quad, int layer, int mask) {}
    private record Union(ChunkRenderTypeSet from, ChunkRenderTypeSet to) {}

    private final Layer[] layers;
    private final Map<Key, BakedQuad> cache = new ConcurrentHashMap<>();
    private volatile Union union;

    public MireSoilOverlayModel(BakedModel original, List<Layer> layers) {
        super(original);
        if (layers.isEmpty() || layers.size() > 8) throw new IllegalArgumentException("1 to 8 layers");
        this.layers = layers.toArray(Layer[]::new);
    }

    @Override
    public @NotNull ModelData getModelData(@NotNull BlockAndTintGetter level, @NotNull BlockPos pos,
            @NotNull BlockState state, @NotNull ModelData data) {
        ModelData base = super.getModelData(level, pos, state, data);
        int open = 0;
        for (int i = 0; i < layers.length; i++) if (!layers[i].skips(state)) open |= 1 << i;
        if (open == 0) return base;
        BlockPos.MutableBlockPos at = new BlockPos.MutableBlockPos();
        int masks = 0;
        for (int d = 0; d < DIRECTIONS.length; d++) {
            at.setWithOffset(pos, DIRECTIONS[d]);
            BlockState neighbour = level.getBlockState(at);
            int hit = 0;
            for (int i = 0; i < layers.length; i++) {
                if ((open >> i & 1) != 0 && neighbour.is(layers[i].source())) hit |= 1 << i;
            }
            if (hit == 0) continue;
            at.move(Direction.UP);
            if (level.getBlockState(at).isSolidRender(level, at)) continue;
            for (int i = 0; i < layers.length; i++) if ((hit >> i & 1) != 0) masks |= 1 << (4 * i + d);
        }
        return masks == 0 ? base : base.derive().with(MASKS, masks).build();
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(BlockState state, RandomSource random, ModelData data) {
        ChunkRenderTypeSet original = super.getRenderTypes(state, random, data);
        Integer masks = data.get(MASKS);
        if (masks == null || masks == 0) return original;
        Union memo = union;
        if (memo == null || memo.from() != original) {
            memo = new Union(original, ChunkRenderTypeSet.union(original, ChunkRenderTypeSet.of(RenderType.cutout())));
            union = memo;
        }
        return memo.to();
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
            @NotNull RandomSource random, @NotNull ModelData data, @Nullable RenderType renderType) {
        List<BakedQuad> original = super.getQuads(state, side, random, data, renderType);
        Integer masks = data.get(MASKS);
        if (masks == null || masks == 0 || side != Direction.UP || renderType != RenderType.cutout()) return original;
        List<BakedQuad> tops = super.getQuads(state, side, random, data, null);
        List<BakedQuad> out = new ArrayList<>(original.size() + tops.size() * layers.length);
        out.addAll(original);
        for (int i = 0; i < layers.length; i++) {
            int mask = masks >> (4 * i) & 15;
            if (mask == 0) continue;
            for (BakedQuad quad : tops) {
                if (quad.getDirection() == Direction.UP) out.add(cache.computeIfAbsent(new Key(quad, i, mask), this::overlay));
            }
        }
        return out;
    }

    private BakedQuad overlay(Key key) {
        Layer layer = layers[key.layer()];
        TextureAtlasSprite sprite = layer.sprite();
        int[] vertices = key.quad().getVertices().clone();
        for (int i = 0; i < 4; i++) {
            int o = i * 8;
            float x = Float.intBitsToFloat(vertices[o]);
            float y = Float.intBitsToFloat(vertices[o + 1]);
            float z = Float.intBitsToFloat(vertices[o + 2]);
            vertices[o + 1] = Float.floatToRawIntBits(y + layer.lift());
            vertices[o + 4] = Float.floatToRawIntBits(sprite.getU0() + (sprite.getU1() - sprite.getU0()) * (key.mask() + x) / 16f);
            vertices[o + 5] = Float.floatToRawIntBits(sprite.getV0() + (sprite.getV1() - sprite.getV0()) * z);
            vertices[o + 3] = -1;
        }
        BakedQuad quad = key.quad();
        return new BakedQuad(vertices, -1, Direction.UP, sprite, quad.isShade(), quad.hasAmbientOcclusion());
    }
}
