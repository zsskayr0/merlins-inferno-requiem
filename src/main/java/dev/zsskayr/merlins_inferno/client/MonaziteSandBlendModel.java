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
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Opaque sand grains intrude into mineral faces only where exposed vanilla sand adjoins them. */
public final class MonaziteSandBlendModel extends BakedModelWrapper<BakedModel> {
    private static final ModelProperty<int[]> SAND = new ModelProperty<>();
    private static final ModelProperty<BlockPos> POSITION = new ModelProperty<>();
    private final TextureAtlasSprite sheet;
    private record Key(BakedQuad quad, int mask, int variant) {}
    // Finite cache, discarded with this model on resource reload; no world positions retained.
    private final Map<Key, BakedQuad> cache = new ConcurrentHashMap<>();

    public MonaziteSandBlendModel(BakedModel original, TextureAtlasSprite sheet) {
        super(original);
        this.sheet = sheet;
    }

    private static int bit(int x, int y, int z) {
        return 1 << ((x + 1) + 3 * (y + 1) + 9 * (z + 1));
    }

    @Override
    public @NotNull ModelData getModelData(@NotNull BlockAndTintGetter level, @NotNull BlockPos pos,
            @NotNull BlockState state, @NotNull ModelData data) {
        int[] sand = new int[6];
        for (Direction face : Direction.values()) {
            for (int a = -1; a <= 1; a++) {
                for (int b = -1; b <= 1; b++) {
                    if (a == 0 && b == 0) continue;
                    int dx = face.getAxis() == Direction.Axis.X ? 0 : a;
                    int dy = face.getAxis() == Direction.Axis.Y ? 0 : face.getAxis() == Direction.Axis.X ? a : b;
                    int dz = face.getAxis() == Direction.Axis.Z ? 0 : b;
                    BlockPos other = pos.offset(dx, dy, dz);
                    BlockPos front = other.relative(face);
                    if (level.getBlockState(other).is(Blocks.SAND)
                            && !level.getBlockState(front).isSolidRender(level, front)) {
                        sand[face.ordinal()] |= bit(dx, dy, dz);
                    }
                }
            }
        }
        return super.getModelData(level, pos, state, data).derive()
                .with(SAND, sand).with(POSITION, pos.immutable()).build();
    }

    @Override
    public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side,
            @NotNull RandomSource random, @NotNull ModelData data, @Nullable RenderType renderType) {
        List<BakedQuad> quads = super.getQuads(state, side, random, data, renderType);
        int[] sand = data.get(SAND);
        BlockPos pos = data.get(POSITION);
        // Inventory/falling entity models have no neighbourhood: keep the normal approved texture.
        if (sand == null || pos == null || quads.isEmpty()) return quads;
        List<BakedQuad> out = new ArrayList<>(quads.size());
        for (BakedQuad quad : quads) {
            int neighbours = sand[quad.getDirection().ordinal()];
            if (neighbours == 0) { out.add(quad); continue; }
            Direction[] axes = textureAxes(quad);
            Direction right = axes[0], down = axes[1];
            int mask = 0;
            int[][] offsets = {{-1,0},{1,0},{0,-1},{0,1},{-1,-1},{1,-1},{-1,1},{1,1}};
            for (int i = 0; i < offsets.length; i++) {
                int r = offsets[i][0], d = offsets[i][1];
                if ((neighbours & bit(right.getStepX()*r + down.getStepX()*d,
                        right.getStepY()*r + down.getStepY()*d, right.getStepZ()*r + down.getStepZ()*d)) != 0) mask |= 1 << i;
            }
            int across = Math.floorMod(pos.getX()*right.getStepX()+pos.getY()*right.getStepY()+pos.getZ()*right.getStepZ(), 2);
            int downward = Math.floorMod(pos.getX()*down.getStepX()+pos.getY()*down.getStepY()+pos.getZ()*down.getStepZ(), 2);
            if (mask == 0) out.add(quad);
            else out.add(cache.computeIfAbsent(new Key(quad, mask, across + 2*downward), this::remap));
        }
        return out;
    }

    /** Infer the UV orientation from geometry, so all six cube faces use the right corners. */
    private static Direction[] textureAxes(BakedQuad quad) {
        int[] vertices = quad.getVertices();
        var sprite = quad.getSprite();
        float[] u = new float[4], v = new float[4];
        float mu = 0, mv = 0;
        for (int i = 0; i < 4; i++) {
            u[i] = (Float.intBitsToFloat(vertices[i*8+4])-sprite.getU0())/(sprite.getU1()-sprite.getU0());
            v[i] = (Float.intBitsToFloat(vertices[i*8+5])-sprite.getV0())/(sprite.getV1()-sprite.getV0());
            mu += u[i]/4; mv += v[i]/4;
        }
        float[] du = new float[3], dv = new float[3];
        for (int i = 0; i < 4; i++) for (int axis = 0; axis < 3; axis++) {
            float coordinate = Float.intBitsToFloat(vertices[i*8+axis]);
            du[axis] += (u[i]-mu)*coordinate; dv[axis] += (v[i]-mv)*coordinate;
        }
        return new Direction[] {along(du), along(dv)};
    }

    private static Direction along(float[] vector) {
        int axis = Math.abs(vector[0]) >= Math.abs(vector[1]) ? 0 : 1;
        if (Math.abs(vector[2]) > Math.abs(vector[axis])) axis = 2;
        return switch (axis) {
            case 0 -> vector[0] >= 0 ? Direction.EAST : Direction.WEST;
            case 1 -> vector[1] >= 0 ? Direction.UP : Direction.DOWN;
            default -> vector[2] >= 0 ? Direction.SOUTH : Direction.NORTH;
        };
    }

    private BakedQuad remap(Key key) {
        BakedQuad quad = key.quad();
        int[] vertices = quad.getVertices().clone();
        var sprite = quad.getSprite();
        int index = key.mask()*4 + key.variant(), col = index % 32, row = index / 32;
        for (int i = 0; i < 4; i++) {
            int o = i*8+4;
            float u = (Float.intBitsToFloat(vertices[o])-sprite.getU0())/(sprite.getU1()-sprite.getU0());
            float v = (Float.intBitsToFloat(vertices[o+1])-sprite.getV0())/(sprite.getV1()-sprite.getV0());
            vertices[o] = Float.floatToRawIntBits(sheet.getU0()+(sheet.getU1()-sheet.getU0())*(col+u)/32);
            vertices[o+1] = Float.floatToRawIntBits(sheet.getV0()+(sheet.getV1()-sheet.getV0())*(row+v)/32);
        }
        return new BakedQuad(vertices, quad.getTintIndex(), quad.getDirection(), sheet, quad.isShade(), quad.hasAmbientOcclusion());
    }
}
