package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.block.BorealFrostBlock;
import dev.zsskayr.merlins_inferno.block.BreathMarkBlock;
import dev.zsskayr.merlins_inferno.block.SolarScorchBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.ToDoubleFunction;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * Leaves that a breath has struck show it themselves, rather than under a crust of embers or of ice: under a Solstice's scorch
 * they are charred, under a Boreal's frost pale with rime. It is done to the leaves' own quads, so every tree keeps its own in
 * every pack, and they go on moving in the wind of a shader. It is the stronger the more of the breath has come there, and runs
 * out towards the leaves next to them that were spared.
 */
public final class StruckLeavesModel extends BakedModelWrapper<BakedModel> {
    /**
     * How hard each corner of the block is struck, 0 to 1, x being the first bit, then y, then z; the colours that the living
     * leaves have there, by their tint; and how much rime lies on them, -1 for none.
     */
    private record Struck(boolean frost, float[] corners, int[] tints, int rime) {}
    private static final ModelProperty<Struck> STRUCK = new ModelProperty<>();
    private static final int TINTS = 4;
    private static final int VERTEX_SIZE = 8, COLOR_OFFSET = 3, UV_OFFSET = 4; // DefaultVertexFormat.BLOCK, in ints
    /** The red, green and blue that leaves of any colour come to on the whole once they are burnt through. */
    static final float[] COAL = {47, 40, 36};
    /** And those they come to when they are frozen, under the rime. */
    static final float[] COLD = {115, 140, 144};
    /** How hard leaves are struck by how much of the breath they got: singed at its edge, black in its middle. */
    static final float[] HEAT = {.3F, .55F, .8F, 1};
    /** Where rime that is going has none left, the leaves are still this cold. */
    private static final float CHILLED = .15F;
    /** What is left of each colour of a texture for the one and for the other. */
    private final Map<TextureAtlasSprite, float[]> coal = new ConcurrentHashMap<>(), cold = new ConcurrentHashMap<>();
    /** The rime, from a sprinkle to all white. */
    private final TextureAtlasSprite[] rime;

    public StruckLeavesModel(BakedModel original, TextureAtlasSprite[] rime) {
        super(original);
        this.rime = rime;
    }

    static boolean leaves(BlockState state) { return state.getBlock() instanceof LeavesBlock; }
    /** How much rime lies under that mark: less when it goes, and none in the end. */
    static int rime(BreathMarkBlock.Stage stage, int depth) { return switch (stage) { case FRESH -> depth; case FADING -> depth - 1; case LAST -> -1; }; }
    private static float heat(BlockState mark, boolean frost) {
        int depth = mark.getValue(BreathMarkBlock.DEPTH);
        if (!frost) return HEAT[depth];
        if (!BreathMarkBlock.active(mark)) return 0;
        int rime = rime(mark.getValue(BreathMarkBlock.STAGE), depth);
        return rime < 0 ? CHILLED : HEAT[rime];
    }
    /** How hard leaves are struck there, by the marks of that kind that lie on them. -1 for what is no leaves, or lies too deep among them to be seen. */
    private static double struck(BlockAndTintGetter level, BlockPos pos, boolean frost) {
        if (!leaves(level.getBlockState(pos))) return -1;
        double most = 0;
        boolean open = false;
        for (Direction side : Direction.values()) {
            BlockState over = level.getBlockState(pos.relative(side));
            open |= !leaves(over);
            if ((frost ? over.getBlock() instanceof BorealFrostBlock : over.getBlock() instanceof SolarScorchBlock) && MultifaceBlock.hasFace(over, side.getOpposite())) most = Math.max(most, heat(over, frost));
        }
        return open ? most : -1;
    }
    /** The corners of struck leaves: between all those that meet there, and the less the more of these were spared. */
    static float[] corners(BlockPos pos, double own, ToDoubleFunction<BlockPos> others) {
        double[] about = new double[27];
        for (int i = 0; i < 27; i++) about[i] = i == 13 ? own : others.applyAsDouble(pos.offset(i % 3 - 1, i / 3 % 3 - 1, i / 9 - 1));
        float[] out = new float[8];
        for (int c = 0; c < 8; c++) {
            double sum = 0;
            int leaves = 0, struck = 0;
            for (int k = 0; k < 8; k++) {
                double there = about[(c & 1) + (k & 1) + ((c >> 1 & 1) + (k >> 1 & 1)) * 3 + ((c >> 2) + (k >> 2)) * 9];
                if (there < 0) continue;
                sum += there;
                leaves++;
                if (there > 0) struck++;
            }
            out[c] = struck == 0 ? 0 : (float) (sum / struck * Mth.clamp(1.5 * struck / leaves - .5, 0, 1));
        }
        return out;
    }
    /** How hard a place of the block is struck, 0 to 1 each way. */
    static float struck(float[] corners, float x, float y, float z) {
        return (float) Mth.lerp3(Mth.clamp(x, 0, 1), Mth.clamp(y, 0, 1), Mth.clamp(z, 0, 1), corners[0], corners[1], corners[2], corners[3], corners[4], corners[5], corners[6], corners[7]);
    }
    /** One colour of leaves so burnt, 0 to 1, out of what it is while they live and what it is as coal: singed brown half way, and black in the end. */
    static float colour(float burnt, float living, float coal) {
        float singed = Mth.lerp(.7F, living, Math.min(1, coal * 1.15F));
        return burnt < .5F ? Mth.lerp(burnt * 2, living, singed) : Mth.lerp(burnt * 2 - 1, singed, coal * .5F);
    }
    /** The same for leaves that freeze. */
    static float frozen(float cold, float living, float pale) { return Mth.lerp(Math.min(1, cold * 1.25F), living, pale); }
    /** What is left of red, green and blue for leaves of that colour on the whole, 0 to 255, to come to the other. */
    static float[] left(float red, float green, float blue, float[] to) {
        return new float[]{Math.min(1, to[0] / Math.max(1, red)), Math.min(1, to[1] / Math.max(1, green)), Math.min(1, to[2] / Math.max(1, blue))};
    }
    private static float[] left(TextureAtlasSprite sprite, float[] to) {
        long red = 0, green = 0, blue = 0, seen = 0;
        for (int y = 0; y < sprite.contents().height(); y++) for (int x = 0; x < sprite.contents().width(); x++) {
            int colour = sprite.getPixelRGBA(0, x, y); // red is the lowest byte
            if (colour >>> 24 < 128) continue;
            red += colour & 0xFF;
            green += colour >> 8 & 0xFF;
            blue += colour >> 16 & 0xFF;
            seen++;
        }
        return seen == 0 ? left(255, 255, 255, to) : left(red / (float) seen, green / (float) seen, blue / (float) seen, to);
    }

    @Override public @NotNull ModelData getModelData(@NotNull BlockAndTintGetter level, @NotNull BlockPos pos, @NotNull BlockState state, @NotNull ModelData data) {
        ModelData base = super.getModelData(level, pos, state, data);
        double burnt = struck(level, pos, false), chilled = burnt < 0 ? -1 : struck(level, pos, true), own = Math.max(burnt, chilled);
        if (own <= 0) return base;
        boolean frost = chilled > burnt;
        int[] tints = new int[TINTS];
        for (int i = 0; i < TINTS; i++) tints[i] = Minecraft.getInstance().getBlockColors().getColor(state, level, pos, i);
        int rime = -1;
        if (frost) for (int i = 0; i < HEAT.length; i++) if (own >= HEAT[i] - .01) rime = i;
        return base.derive().with(STRUCK, new Struck(frost, corners(pos, own, at -> struck(level, at, frost)), tints, rime)).build();
    }
    /** The rime needs what lets it be seen through, which leaves have not where the graphics are fast; and it comes after them. */
    private static RenderType over(ChunkRenderTypeSet own) { return own.contains(RenderType.cutout()) ? RenderType.cutout() : RenderType.cutoutMipped(); }
    private static boolean rimed(ModelData data) {
        Struck struck = data.get(STRUCK);
        return struck != null && struck.rime() >= 0;
    }
    @Override public @NotNull ChunkRenderTypeSet getRenderTypes(@NotNull BlockState state, @NotNull RandomSource random, @NotNull ModelData data) {
        ChunkRenderTypeSet own = super.getRenderTypes(state, random, data);
        return rimed(data) ? ChunkRenderTypeSet.union(own, ChunkRenderTypeSet.of(over(own))) : own;
    }
    @Override public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource random, @NotNull ModelData data, @Nullable RenderType type) {
        Struck struck = data.get(STRUCK);
        if (struck == null || state == null) return super.getQuads(state, side, random, data, type);
        ChunkRenderTypeSet own = super.getRenderTypes(state, random, data);
        boolean leaves = type == null || own.contains(type), rimed = struck.rime() >= 0 && (type == null || type == over(own));
        // where the rime has a layer to itself, it still lies on the leaves of the other
        List<BakedQuad> quads = super.getQuads(state, side, random, data, leaves ? type : null);
        if (quads.isEmpty()) return quads;
        List<BakedQuad> out = new ArrayList<>(quads.size() * 2);
        for (BakedQuad quad : quads) {
            int tint = quad.getTintIndex();
            if (leaves) out.add(tint >= TINTS ? quad : struck(quad, struck.frost(), struck.corners(), tint < 0 ? -1 : struck.tints()[tint],
                    (struck.frost() ? cold : coal).computeIfAbsent(quad.getSprite(), sprite -> left(sprite, struck.frost() ? COLD : COAL))));
            if (rimed) out.add(rimed(quad, rime[struck.rime()]));
        }
        return out;
    }
    /** The living colour is in the quad itself from here on, for a biome tints neither coal nor ice. */
    static BakedQuad struck(BakedQuad quad, boolean frost, float[] corners, int tint, float[] left) {
        int[] vertices = quad.getVertices().clone();
        for (int o = 0; o + VERTEX_SIZE <= vertices.length; o += VERTEX_SIZE) {
            float x = Float.intBitsToFloat(vertices[o]), y = Float.intBitsToFloat(vertices[o + 1]), z = Float.intBitsToFloat(vertices[o + 2]);
            int was = vertices[o + COLOR_OFFSET], now = was & 0xFF000000;
            float struck = struck(corners, x, y, z);
            for (int c = 0; c < 3; c++) {
                float living = (tint >> 16 - c * 8 & 0xFF) / 255F;
                now |= Math.round((was >> c * 8 & 0xFF) * (frost ? frozen(struck, living, left[c]) : colour(struck, living, left[c]))) << c * 8;
            }
            vertices[o + COLOR_OFFSET] = now;
        }
        return new BakedQuad(vertices, -1, quad.getDirection(), quad.getSprite(), quad.isShade(), quad.hasAmbientOcclusion());
    }
    /** Rime in the very place of a quad, as the green lies over the sides of a grass block. */
    static BakedQuad rimed(BakedQuad quad, TextureAtlasSprite rime) {
        int[] vertices = quad.getVertices().clone();
        for (int o = 0; o + VERTEX_SIZE <= vertices.length; o += VERTEX_SIZE) {
            vertices[o + COLOR_OFFSET] = -1;
            vertices[o + UV_OFFSET] = Float.floatToRawIntBits(rime.getU(quad.getSprite().getUOffset(Float.intBitsToFloat(vertices[o + UV_OFFSET]))));
            vertices[o + UV_OFFSET + 1] = Float.floatToRawIntBits(rime.getV(quad.getSprite().getVOffset(Float.intBitsToFloat(vertices[o + UV_OFFSET + 1]))));
        }
        return new BakedQuad(vertices, -1, quad.getDirection(), rime, quad.isShade(), quad.hasAmbientOcclusion());
    }
}
