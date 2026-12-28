package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.creature.scene.Land.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.FlightRoom;
import java.util.ArrayDeque;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseFireBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Reads the blocks around a place into a {@link Land}, a few hundred columns a tick, on the game's own thread. It goes out from where one
 * stands as somebody would on foot, so a room is its floor and not its roof, and a ledge is ground only to one who can get up there.
 */
public final class Survey implements Reading {
    /** Columns a tick, blocks one steps up or down at once, how far down it looks and how tall it makes things. */
    private static final int EACH = 420;
    private static final double STEP = 1.05, DEEP = 14, TALL = 6;
    /** Leaves this far up are brushed aside. */
    private static final double LEAVES = 2;

    private enum Is { STEP, DROP, THING }
    /** What a column is, for one who comes from a height: {@code height} is what is stood on, {@code thing} how much stands on that. */
    private record Column(Is is, double height, double thing) {}
    private record Next(int cell, double from) {}

    /** What is there, and whether that is known. */
    record Ground(BlockGetter blocks, Predicate<BlockPos> there) {
        static Ground of(Level level) { return new Ground(level, at -> FlightRoom.there(level, at)); }
    }
    private final Ground level;
    private final int x, z;
    private final double y, clear;
    private final float[] height = new float[SIDE * SIDE], thing = new float[SIDE * SIDE];
    private final boolean[] known = new boolean[SIDE * SIDE];
    /** What can be stepped to, and what is only looked at once there is no more of that. */
    private final ArrayDeque<Next> steps = new ArrayDeque<>(), rest = new ArrayDeque<>();

    /** Around a place it stands at. {@code clear}: blocks over the ground that have to be free. */
    public Survey(Level level, double x, double y, double z, double clear) { this(Ground.of(level), x, y, z, clear); }
    Survey(Ground level, double x, double y, double z, double clear) {
        this.level = level;
        this.x = Mth.floor(x);
        this.y = y;
        this.z = Mth.floor(z);
        this.clear = clear;
        steps.add(new Next(HALF * SIDE + HALF, y));
    }

    @Override public boolean tick() {
        for (int n = 0; n < EACH; n++) if (!next()) return true;
        return false;
    }
    private boolean next() {
        boolean step = !steps.isEmpty();
        Next at = step ? steps.poll() : rest.poll();
        if (at == null) return false;
        int c = at.cell;
        if (known[c]) return true;
        Column is = column(level, x + c % SIDE - HALF, z + c / SIDE - HALF, at.from, clear);
        if (step && is.is != Is.STEP) {
            rest.add(at);
            return true;
        }
        known[c] = true;
        height[c] = (float) (is.height - y);
        thing[c] = (float) is.thing;
        var to = is.is == Is.THING ? rest : steps;
        int i = c % SIDE, j = c / SIDE;
        if (i > 0) near(to, c - 1, is);
        if (i < SIDE - 1) near(to, c + 1, is);
        if (j > 0) near(to, c - SIDE, is);
        if (j < SIDE - 1) near(to, c + SIDE, is);
        return true;
    }
    private void near(ArrayDeque<Next> to, int c, Column from) { if (!known[c]) to.add(new Next(c, from.height)); }

    @Override public void stands(LivingEntity one) {
        double r = one.getBbWidth() / 2 + .3;
        for (int j = Mth.floor(one.getZ() - r); j <= Mth.floor(one.getZ() + r); j++) for (int i = Mth.floor(one.getX() - r); i <= Mth.floor(one.getX() + r); i++) {
            int u = i - x + HALF, v = j - z + HALF;
            if (u >= 0 && v >= 0 && u < SIDE && v < SIDE && Math.abs(height[v * SIDE + u] + y - one.getY()) < 3) thing[v * SIDE + u] = Math.max(thing[v * SIDE + u], Math.min(one.getBbHeight(), (float) TALL));
        }
    }
    @Override public Land land() { return new Land(x, y, z, height, thing); }

    /** Whether the ground there is still as it was read. */
    public static boolean still(Level level, Land land, double x, double z, double clear) {
        double was = land.y + land.floor(x, z);
        Column is = column(Ground.of(level), land.x + Mth.floor(x), land.z + Mth.floor(z), was, clear);
        return is.is == Is.STEP && Math.abs(is.height - was) < .3 || land.thing(x, z) > 0;
    }

    // ---- one column

    private static Column column(Ground ground, int x, int z, double from, double clear) {
        var at = new BlockPos.MutableBlockPos(x, Mth.floor(from), z);
        BlockGetter level = ground.blocks;
        if (!ground.there.test(at)) return new Column(Is.THING, from, TALL);
        int top = Mth.floor(from + STEP - 1e-4);
        for (int by = top; by >= from - DEEP; by--) {
            BlockState state = level.getBlockState(at.setY(by));
            if (state.isAir()) continue;
            if (!state.getFluidState().isEmpty()) return new Column(Is.THING, by + state.getFluidState().getHeight(level, at), .1);
            if (harms(state)) return new Column(Is.THING, by, 1);
            boolean leaves = leaves(state);
            if (leaves && by >= from + LEAVES) continue;
            VoxelShape shape = state.getCollisionShape(level, at);
            if (shape.isEmpty()) continue;
            double is = by + shape.max(Direction.Axis.Y);
            if (leaves || !ground(state, shape)) return new Column(Is.THING, Math.min(from, by), Math.min(TALL, top(level, at, by) - Math.min(from, by)));
            if (is > from + STEP) return new Column(Is.THING, from, Math.min(TALL, top(level, at, by) - from)); // a wall, whatever there is on top of it
            if (!open(level, at, is, clear)) return new Column(Is.THING, is, TALL);
            return new Column(is < from - STEP ? Is.DROP : Is.STEP, is, 0);
        }
        return new Column(Is.DROP, from - DEEP, 0);
    }
    /** How high what begins there goes on. */
    private static double top(BlockGetter level, BlockPos.MutableBlockPos at, int from) {
        double top = from;
        for (int by = from; by <= from + TALL + 1; by++) {
            VoxelShape shape = level.getBlockState(at.setY(by)).getCollisionShape(level, at);
            if (shape.isEmpty()) break;
            top = by + shape.max(Direction.Axis.Y);
        }
        return top;
    }
    /** Nothing over it that a back or a head would be in. */
    private static boolean open(BlockGetter level, BlockPos.MutableBlockPos at, double floor, double clear) {
        for (int by = Mth.ceil(floor - 1e-4); by < floor + clear; by++) {
            BlockState state = level.getBlockState(at.setY(by));
            if (state.isAir()) continue;
            if (harms(state) || !state.getFluidState().isEmpty()) return false;
            if (leaves(state) && by >= floor + LEAVES) continue;
            if (!state.getCollisionShape(level, at).isEmpty()) return false;
        }
        return true;
    }
    /** What one stands on, and not what stands there itself: it goes from edge to edge, and holds nothing. */
    private static boolean ground(BlockState state, VoxelShape shape) {
        return !state.hasBlockEntity() && shape.min(Direction.Axis.X) < .01 && shape.max(Direction.Axis.X) > .99 && shape.min(Direction.Axis.Z) < .01 && shape.max(Direction.Axis.Z) > .99;
    }
    private static boolean leaves(BlockState state) { return state.is(BlockTags.LEAVES) || state.getBlock() instanceof LeavesBlock; }
    private static boolean harms(BlockState state) {
        Block block = state.getBlock();
        return block instanceof BaseFireBlock || block instanceof CampfireBlock || block == Blocks.MAGMA_BLOCK || block == Blocks.CACTUS || block == Blocks.POWDER_SNOW || block == Blocks.SWEET_BERRY_BUSH || block == Blocks.COBWEB;
    }
}
