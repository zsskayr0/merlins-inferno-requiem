package dev.zsskayr.merlins_inferno.block;

import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.MultifaceBlock;
import net.minecraft.world.level.block.MultifaceSpreader;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * What a wyvern's breath leaves on whatever it strikes: a skin over the faces of the blocks there, which are not touched
 * themselves. It goes through three stages and is gone, its edge before its middle. It is never in the way: one builds, digs
 * and clicks right through it. How it looks is client/BreathMarkModel's.
 */
public abstract class BreathMarkBlock extends MultifaceBlock {
    public enum Stage implements StringRepresentable {
        FRESH, FADING, LAST;
        @Override public String getSerializedName() { return name().toLowerCase(Locale.ROOT); }
    }
    public static final EnumProperty<Stage> STAGE = EnumProperty.create("stage", Stage.class);
    /** How much of the breath has come down there, from its edge to its middle. What it lies on may show it. */
    public static final IntegerProperty DEPTH = IntegerProperty.create("depth", 0, 3);
    /** How likely one more lick goes a step deeper than one alone does. */
    private static final float DEEPENS = .12F;
    private static final int QUIET = UPDATE_CLIENTS | UPDATE_KNOWN_SHAPE;

    /** Seconds each stage lasts where the breath was at about two thirds of its strength. */
    private final int[] seconds;

    protected BreathMarkBlock(Properties properties, int... seconds) {
        super(properties);
        this.seconds = seconds;
    }
    /** Ticks a stage lasts, by how strong the breath was there, 0 to 1. */
    public static int ticks(int seconds, float strength) { return Math.round(seconds * 20 * (.35F + Mth.clamp(strength, 0, 1))); }
    protected int ticks(Stage stage, float strength) { return ticks(seconds[stage.ordinal()], strength); }
    /** Whether it still does to the land and to whoever steps on it what its breath does. */
    public static boolean active(BlockState state) { return state.getBlock() instanceof BreathMarkBlock && state.getValue(STAGE) != Stage.LAST; }
    /** Whether an active one of this kind lies on any side of that block. */
    protected static boolean kept(ServerLevel level, BlockPos pos, Class<? extends BreathMarkBlock> kind) {
        for (Direction side : Direction.values()) {
            BlockPos at = pos.relative(side);
            if (!level.isLoaded(at)) continue;
            BlockState over = level.getBlockState(at);
            if (kind.isInstance(over.getBlock()) && active(over) && hasFace(over, side.getOpposite())) return true;
        }
        return false;
    }
    /** One more lick of the breath on it: what it is to be, from what it was there. */
    public BlockState licked(BlockState now, BlockState was, ServerLevel level, BlockPos pos, float strength) {
        return now.setValue(DEPTH, deeper(was.is(this) ? was.getValue(DEPTH) : -1, strength, level.random.nextFloat() < DEEPENS));
    }
    /** How deep it is after a lick of that strength, 0 to 1, {@code was} being -1 where there was none before: never less, and one step more at the most for going on. */
    public static int deeper(int was, float strength, boolean on) {
        int own = Math.clamp((int) (strength * 4), 0, 3);
        return Math.max(was, was >= 0 && on ? Math.min(3, own + 1) : own);
    }
    /** Whether it can lie on that at all. */
    protected abstract boolean holds(BlockState on);
    /** What is behind it goes back to what it was, unless something else still keeps it so. */
    public abstract void release(ServerLevel level, BlockPos behind);
    /** Somebody stands on it. */
    protected abstract void touch(Level level, LivingEntity who, Stage stage);

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> builder) {
        super.createBlockStateDefinition(builder);
        builder.add(STAGE, DEPTH);
    }
    @Override public MultifaceSpreader getSpreader() { return new MultifaceSpreader(this); }

    /** It, fresh, over every face about that place that {@code struck} is true of. Null when there is none it could lie on. */
    public BlockState over(BlockGetter level, BlockPos pos, Predicate<Direction> struck) {
        BlockState state = defaultBlockState().setValue(STAGE, Stage.FRESH);
        for (Direction face : Direction.values()) {
            if (!struck.test(face)) continue;
            BlockPos behind = pos.relative(face);
            BlockState on = level.getBlockState(behind);
            if (holds(on) && canAttachTo(level, face, behind, on)) state = state.setValue(getFaceProperty(face), true);
        }
        return hasAnyFace(state) ? state : null;
    }
    /** What it has left to last begins now, whatever it had before. */
    public void renew(ServerLevel level, BlockPos pos, float strength) {
        level.getBlockTicks().clearArea(new BoundingBox(pos));
        level.scheduleTick(pos.immutable(), this, ticks(Stage.FRESH, strength));
    }
    @Override protected void onPlace(BlockState state, Level level, BlockPos pos, BlockState before, boolean moved) {
        if (!level.isClientSide && !before.is(this)) level.scheduleTick(pos, this, ticks(state.getValue(STAGE), .5F)); // comes to nothing where it was told already
    }
    @Override protected void tick(BlockState state, ServerLevel level, BlockPos pos, RandomSource random) {
        Stage was = state.getValue(STAGE);
        if (was == Stage.LAST) {
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), QUIET);
            return;
        }
        Stage now = was == Stage.FRESH ? Stage.FADING : Stage.LAST;
        level.setBlock(pos, state.setValue(STAGE, now), QUIET);
        if (now == Stage.LAST) releaseAll(level, pos, state);
        level.scheduleTick(pos, this, Math.round(ticks(now, amid(level, pos, state)) * (.92F + random.nextFloat() * .16F)));
    }
    /** The breath that undoes it is on it: a stage of it goes at once, and what is left of it goes soon. */
    public void quench(ServerLevel level, BlockPos pos, BlockState state) {
        Stage was = state.getValue(STAGE), now = was == Stage.FRESH ? Stage.FADING : Stage.LAST;
        if (now != was) level.setBlock(pos, state.setValue(STAGE, now), QUIET);
        if (now == Stage.LAST) releaseAll(level, pos, state);
        level.getBlockTicks().clearArea(new BoundingBox(pos));
        level.scheduleTick(pos.immutable(), this, ticks(now, 0));
    }
    /** Told of a mark that is there no more, or does nothing any more. */
    public void releaseAll(ServerLevel level, BlockPos pos, BlockState state) {
        for (Direction face : Direction.values()) if (hasFace(state, face)) release(level, pos.relative(face));
    }
    /** How far in the middle of the mark that is: 0 all alone, 1 with nothing but more of it two blocks about. */
    private float amid(BlockGetter level, BlockPos pos, BlockState state) {
        for (Direction face : Direction.values()) {
            if (!hasFace(state, face)) continue;
            int more = 0;
            Direction.Axis off = face.getAxis();
            for (int a = -2; a <= 2; a++) for (int b = -2; b <= 2; b++)
                if (level.getBlockState(off == Direction.Axis.X ? pos.offset(0, a, b) : off == Direction.Axis.Y ? pos.offset(a, 0, b) : pos.offset(a, b, 0)).is(this)) more++;
            return (more - 1) / 24F;
        }
        return 0;
    }

    @Override protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!level.isClientSide && active(state) && hasFace(state, Direction.DOWN) && entity.onGround() && entity instanceof LivingEntity who) touch(level, who, state.getValue(STAGE));
    }

    // never in the way
    @Override protected VoxelShape getShape(BlockState state, BlockGetter level, BlockPos pos, CollisionContext context) { return Shapes.empty(); }
    @Override protected boolean canBeReplaced(BlockState state, BlockPlaceContext context) { return true; }
}
