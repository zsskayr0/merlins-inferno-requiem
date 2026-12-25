package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.block.MoltenStoneBlock;
import dev.zsskayr.merlins_inferno.block.SolarScorchBlock;
import dev.zsskayr.merlins_inferno.block.BreathMarkBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Function;
import java.util.function.ToIntFunction;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.client.renderer.texture.TextureAtlasSprite;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.Vec3i;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.BlockAndTintGetter;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.ChunkRenderTypeSet;
import net.neoforged.neoforge.client.model.BakedModelWrapper;
import net.neoforged.neoforge.client.model.data.ModelData;
import net.neoforged.neoforge.client.model.data.ModelProperty;
import net.neoforged.neoforge.client.model.pipeline.QuadBakingVertexConsumer;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/**
 * The mark of a wyvern's breath. Every stage is a sheet of its own, drawn over the later one under it, and each corner of a
 * block is in a stage or out of it by the blocks that meet there: so its edge crumbles away across blocks and never follows
 * their grid. The cracks go over three blocks by three before they come round again. The sheets hold, for every set of
 * corners and four ways to crumble, those nine pieces; docs/wyvern/solstice/scorch and boreal/frost draw them.
 */
public final class BreathMarkModel extends BakedModelWrapper<BakedModel> {
    /** Pieces along a side of a sheet, ways to crumble, and blocks until the cracks come round. */
    static final int GRID = 24, WAYS = 4, ROUND = 3;
    /** What {@link #look} is told of a place: something that cuts the mark off where it would go on, or no mark at all. */
    static final int SOLID = -1, NONE = 9;
    private static final int STAGES = 3, LAST = 2;
    /** How far off the face the last is, and each next one from it, in blocks. */
    private static final float LIFT = 1 / 160F;
    private static final ModelProperty<int[]> LOOK = new ModelProperty<>();
    /** Apart, as it wants the whole game about it. */
    private static final class Types { static final ChunkRenderTypeSet ALL = ChunkRenderTypeSet.of(RenderType.cutoutMipped(), RenderType.translucent()), BURNING = ChunkRenderTypeSet.union(ALL, ChunkRenderTypeSet.of(RenderType.cutout())); }
    private boolean burns(@Nullable BlockState state) { return fire != null && state != null && state.getValue(SolarScorchBlock.FLAMES); }

    private final TextureAtlasSprite[] sheets;
    /** The first stage that one sees through, and the first that does not shine by itself. */
    private final int clear, dull;
    /** The game's own fire, by its state; null for a mark that never has flames. */
    @Nullable private final Function<BlockState, BakedModel> fire;
    private final Map<Integer, BakedQuad> quads = new ConcurrentHashMap<>();

    /** {@code sheets}: one for each stage */
    public BreathMarkModel(BakedModel original, TextureAtlasSprite[] sheets, int clear, int dull, @Nullable Function<BlockState, BakedModel> fire) {
        super(original);
        this.sheets = sheets;
        this.clear = clear;
        this.dull = dull;
        this.fire = fire;
    }

    // ---- which pieces

    /** To the right and downward on a face, as one looks at it. */
    static Vec3i right(Direction facing) {
        return switch (facing) { case UP, DOWN, SOUTH -> new Vec3i(1, 0, 0); case NORTH -> new Vec3i(-1, 0, 0); case WEST -> new Vec3i(0, 0, 1); case EAST -> new Vec3i(0, 0, -1); };
    }
    static Vec3i down(Direction facing) {
        return switch (facing) { case UP -> new Vec3i(0, 0, 1); case DOWN -> new Vec3i(0, 0, -1); default -> new Vec3i(0, -1, 0); };
    }
    private static int along(BlockPos pos, Vec3i way) { return pos.getX() * way.getX() + pos.getY() * way.getY() + pos.getZ() * way.getZ(); }

    /**
     * What is drawn on the face of a block that {@code facing} is the way out of, as stage * 1024 + piece. {@code seen} gives the
     * stage of the mark on the like face of another place in the same plane, or {@link #SOLID} or {@link #NONE}.
     */
    static List<Integer> look(int own, Direction facing, BlockPos pos, boolean molten, ToIntFunction<BlockPos> seen) {
        Vec3i right = right(facing), down = down(facing);
        int[] about = new int[9];
        for (int i = 0; i < 9; i++) about[i] = i == 4 ? own : seen.applyAsInt(pos.offset(right.multiply(i % 3 - 1)).offset(down.multiply(i / 3 - 1)));
        int a = Math.floorMod(along(pos, right), ROUND), b = Math.floorMod(along(pos, down), ROUND);
        int way = Math.floorMod(pos.getX() * 7 + pos.getZ() * 13 + pos.getY() * 5 + facing.ordinal(), WAYS);
        List<Integer> all = new ArrayList<>(STAGES);
        for (int stage = LAST; stage >= own; stage--) {
            if (molten && stage > 0) continue; // that glows by itself
            int corners = 0;
            for (int c = 0; c < 4; c++) {
                int x = c % 2, y = c / 2;
                if (about[y * 3 + x] <= stage && about[y * 3 + x + 1] <= stage && about[y * 3 + x + 3] <= stage && about[y * 3 + x + 4] <= stage) corners |= 1 << c;
            }
            if (corners == 0 && stage != own) continue;
            if (corners == 15) all.clear(); // nothing is seen of what is under a whole one
            all.add(stage * 1024 + (corners * WAYS + way) * ROUND * ROUND + b * ROUND + a);
        }
        return all;
    }

    @Override public @NotNull ModelData getModelData(@NotNull BlockAndTintGetter level, @NotNull BlockPos pos, @NotNull BlockState state, @NotNull ModelData data) {
        int own = state.getValue(BreathMarkBlock.STAGE).ordinal();
        List<Integer> all = new ArrayList<>();
        for (Direction face : Direction.values()) {
            if (!MultifaceBlock.hasFace(state, face)) continue;
            BlockState behind = level.getBlockState(pos.relative(face));
            if (StruckLeavesModel.leaves(behind)) continue; // they show it themselves
            boolean molten = behind.getBlock() instanceof MoltenStoneBlock;
            for (int piece : look(own, face.getOpposite(), pos, molten, at -> {
                BlockState there = level.getBlockState(at);
                if (there.is(state.getBlock())) return MultifaceBlock.hasFace(there, face) ? there.getValue(BreathMarkBlock.STAGE).ordinal() : NONE;
                // it goes on to the foot of a wall and to the edge of the water, and crumbles only where it ends by itself
                return there.isSolidRender(level, at) || there.isAir() && !level.getFluidState(at.relative(face)).isEmpty() ? SOLID : NONE;
            })) all.add(face.getOpposite().ordinal() * STAGES * 1024 + piece);
        }
        return super.getModelData(level, pos, state, data).derive().with(LOOK, all.stream().mapToInt(Integer::intValue).toArray()).build();
    }

    // ---- and how they are drawn

    @Override public ChunkRenderTypeSet getRenderTypes(@NotNull BlockState state, @NotNull RandomSource random, @NotNull ModelData data) { return burns(state) ? Types.BURNING : Types.ALL; }
    @Override public @NotNull List<BakedQuad> getQuads(@Nullable BlockState state, @Nullable Direction side, @NotNull RandomSource random, @NotNull ModelData data, @Nullable RenderType type) {
        if (type == RenderType.cutout()) {
            if (side != null || !burns(state)) return List.of();
            BlockState flames = SolarScorchBlock.flames(state);
            BakedModel model = fire.apply(flames);
            return model == null ? List.of() : model.getQuads(flames, null, random, ModelData.EMPTY, null);
        }
        int[] look = data.get(LOOK);
        if (side != null || look == null) return List.of();
        List<BakedQuad> out = new ArrayList<>(look.length);
        for (int code : look)
            if (type == null || (code / 1024 % STAGES >= clear) == (type == RenderType.translucent())) out.add(quads.computeIfAbsent(code, c -> quad(c, sheets[c / 1024 % STAGES], c / 1024 % STAGES >= dull)));
        return out;
    }
    /** The place of a corner of the face within its block, a and b being 0 or 1 to the right and downward. */
    static float[] corner(Direction facing, int stage, int a, int b) {
        Vec3i right = right(facing), down = down(facing), out = facing.getNormal();
        float off = LIFT * (STAGES - stage) - .5F;
        return new float[]{.5F + right.getX() * (a - .5F) + down.getX() * (b - .5F) + out.getX() * off, .5F + right.getY() * (a - .5F) + down.getY() * (b - .5F) + out.getY() * off,
                .5F + right.getZ() * (a - .5F) + down.getZ() * (b - .5F) + out.getZ() * off};
    }
    static BakedQuad quad(int code, TextureAtlasSprite sheet, boolean shaded) {
        int piece = code % 1024, stage = code / 1024 % STAGES;
        Direction facing = Direction.values()[code / 1024 / STAGES];
        var baker = new QuadBakingVertexConsumer();
        baker.setSprite(sheet);
        baker.setDirection(facing);
        baker.setShade(shaded);
        baker.setHasAmbientOcclusion(shaded);
        for (int i = 0; i < 4; i++) { // counter-clockwise as one looks at it, or shaders take it for its back
            int a = i / 2, b = i == 1 || i == 2 ? 1 : 0;
            float[] at = corner(facing, stage, a, b);
            baker.addVertex(at[0], at[1], at[2]).setColor(255, 255, 255, 255).setUv(sheet.getU((piece % GRID + a) / (float) GRID), sheet.getV((piece / GRID + b) / (float) GRID))
                    .setUv2(0, 0).setNormal(facing.getStepX(), facing.getStepY(), facing.getStepZ());
        }
        return baker.bakeQuad();
    }
}
