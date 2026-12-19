package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.block.tarmac.TarmacWear;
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
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The wear of tarmac ({@link TarmacWear}), drawn over the top faces. Each stage has a few cutout sprites holding only the
 * cracks and holes; the block's position picks which one and which way it is turned, so a road never repeats itself and a
 * block keeps the same cracks as it wears on. The same wrapper serves the block, the slab, the stairs and Polished Tarmac
 * (whose border lines it leaves alone where the sprite is clear); nothing is stored beyond the stage in the block state.
 */
public final class TarmacWearOverlayModel extends BakedModelWrapper<BakedModel> {
    /** Stage, sprite and turn of the overlay: {@code ((stage - 1) * VARIANTS + variant) * TURNS + turn}. */
    private static final ModelProperty<Integer> WORN = new ModelProperty<>();
    public static final int VARIANTS = 4;
    private static final int TURNS = 4;
    /** Just over the face, so the overlay never fights the block for the depth buffer. */
    private static final float LIFT = 0.002f;
    private static final int VERTEX_SIZE = 8; // DefaultVertexFormat.BLOCK, in ints
    private static final int COLOR_OFFSET = 3, UV_OFFSET = 4;

    private record Key(BakedQuad quad, int code) {}
    private record Union(ChunkRenderTypeSet from, ChunkRenderTypeSet to) {}

    /** {@code sprites[stage - 1][variant]} */
    private final TextureAtlasSprite[][] sprites;
    private final Map<Key, BakedQuad> cache = new ConcurrentHashMap<>();
    private volatile Union union;

    public TarmacWearOverlayModel(BakedModel original, TextureAtlasSprite[][] sprites) {
        super(original);
        this.sprites = sprites;
    }

    @Override
    public @NotNull ModelData getModelData(@NotNull BlockAndTintGetter level, @NotNull BlockPos pos, @NotNull BlockState state,
                                           @NotNull ModelData data) {
        ModelData base = super.getModelData(level, pos, state, data);
        int stage = state.getValue(TarmacWear.WEAR);
        if (stage == 0) {
            return base;
        }
        long h = pos.asLong() * 0x9E3779B97F4A7C15L;
        h ^= h >>> 32;
        int variant = (int) (h & (VARIANTS - 1)), turn = (int) (h >>> 8 & (TURNS - 1));
        return base.derive().with(WORN, ((stage - 1) * VARIANTS + variant) * TURNS + turn).build();
    }

    @Override
    public ChunkRenderTypeSet getRenderTypes(@NotNull BlockState state, @NotNull RandomSource random, @NotNull ModelData data) {
        ChunkRenderTypeSet original = super.getRenderTypes(state, random, data);
        if (data.get(WORN) == null) {
            return original;
        }
        Union memo = union;
        if (memo == null || memo.from() != original) {
            memo = new Union(original, ChunkRenderTypeSet.union(original, ChunkRenderTypeSet.of(RenderType.cutout())));
            union = memo;
        }
        return memo.to();
    }

    /** In the cutout pass only the overlay is drawn; the block itself stays in its own pass. */
    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource random,
                                             @NotNull ModelData data, @Nullable RenderType renderType) {
        Integer code = data.get(WORN);
        if (code == null || renderType != RenderType.cutout()) {
            return super.getQuads(state, side, random, data, renderType);
        }
        if (side != null && side != Direction.UP) {
            return List.of();
        }
        List<BakedQuad> out = new ArrayList<>(2);
        for (BakedQuad quad : super.getQuads(state, side, random, data, null)) {
            if (quad.getDirection() == Direction.UP) {
                out.add(cache.computeIfAbsent(new Key(quad, code), this::overlay));
            }
        }
        return out;
    }

    private BakedQuad overlay(Key key) {
        int turn = key.code() % TURNS, variant = key.code() / TURNS % VARIANTS, stage = key.code() / TURNS / VARIANTS;
        TextureAtlasSprite sprite = sprites[stage][variant];
        int[] vertices = key.quad().getVertices().clone();
        for (int i = 0; i < 4; i++) {
            int o = i * VERTEX_SIZE;
            float x = Float.intBitsToFloat(vertices[o]);
            float y = Float.intBitsToFloat(vertices[o + 1]);
            float z = Float.intBitsToFloat(vertices[o + 2]);
            float u, v;
            switch (turn) {
                case 0 -> { u = x; v = z; }
                case 1 -> { u = z; v = 1 - x; }
                case 2 -> { u = 1 - x; v = 1 - z; }
                default -> { u = 1 - z; v = x; }
            }
            vertices[o + 1] = Float.floatToRawIntBits(y + LIFT);
            vertices[o + COLOR_OFFSET] = -1;
            vertices[o + UV_OFFSET] = Float.floatToRawIntBits(sprite.getU0() + (sprite.getU1() - sprite.getU0()) * u);
            vertices[o + UV_OFFSET + 1] = Float.floatToRawIntBits(sprite.getV0() + (sprite.getV1() - sprite.getV0()) * v);
        }
        BakedQuad quad = key.quad();
        return new BakedQuad(vertices, -1, Direction.UP, sprite, quad.isShade(), quad.hasAmbientOcclusion());
    }
}
