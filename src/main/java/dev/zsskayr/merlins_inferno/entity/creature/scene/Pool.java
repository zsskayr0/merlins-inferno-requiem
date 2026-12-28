package dev.zsskayr.merlins_inferno.entity.creature.scene;

import java.util.ArrayDeque;
import java.util.Arrays;
import java.util.List;
import java.util.function.IntBinaryOperator;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The open lava about somebody who is in it: how deep it is in every column that can be swum to from there, and how much air there is over it. Read a
 * few hundred columns a tick, on the game's own thread; once it is all read it does not change, and any thread may look at it.
 */
public final class Pool implements Reading {
    /** Columns a tick, and how far down and up a column is looked at. */
    private static final int EACH = 220, DEEP = 16, HIGH = 12;
    /** The farthest it is read from where it begins, in blocks. */
    static final int MOST = 60;

    private final Survey.Ground level;
    private final int x, z, top, reach, side;
    /** Where its surface is. */
    public final double y;
    private final byte[] deep, free;
    private final boolean[] known;
    private final ArrayDeque<Integer> next = new ArrayDeque<>();
    /** The same, each as the least of a cell and those around it. */
    private byte[] depth, air;

    /** Null where there is no lava, or none that lies open. */
    public static Pool at(Level level, double x, double y, double z, double reach) { return at(Survey.Ground.of(level), x, y, z, reach); }
    static Pool at(Survey.Ground level, double x, double y, double z, double reach) {
        var at = new BlockPos.MutableBlockPos(Mth.floor(x), Mth.floor(y), Mth.floor(z));
        for (int up = 0; up < 48; up++, at.move(0, 1, 0)) {
            if (!level.there().test(at)) return null;
            if (!lava(level, at)) {
                // the one below it: the last there was of it, or that right under somebody's feet
                return level.there().test(at.move(0, -1, 0)) && lava(level, at) ? new Pool(level, at, reach) : null;
            }
        }
        return null;
    }
    private Pool(Survey.Ground level, BlockPos surface, double reach) {
        this.level = level;
        this.reach = (int) Math.min(MOST, Math.ceil(reach));
        side = this.reach * 2 + 1;
        x = surface.getX();
        z = surface.getZ();
        top = surface.getY();
        y = top + level.blocks().getFluidState(surface).getHeight(level.blocks(), surface);
        deep = new byte[side * side];
        free = new byte[side * side];
        known = new boolean[side * side];
        add(this.reach * side + this.reach);
    }
    private static boolean lava(Survey.Ground level, BlockPos at) {
        BlockState state = level.blocks().getBlockState(at);
        return state.getFluidState().is(FluidTags.LAVA) && state.getCollisionShape(level.blocks(), at).isEmpty();
    }
    private void add(int c) {
        if (known[c]) return;
        known[c] = true;
        next.add(c);
    }

    @Override public boolean tick() {
        for (int n = 0; n < EACH; n++) {
            Integer c = next.poll();
            if (c == null) {
                if (depth == null) {
                    depth = least(deep);
                    air = least(free);
                }
                return true;
            }
            int i = c % side, j = c / side;
            if (!read(c, x + i - reach, z + j - reach)) continue;
            if (i > 0) add(c - 1);
            if (i < side - 1) add(c + 1);
            if (j > 0) add(c - side);
            if (j < side - 1) add(c + side);
        }
        return false;
    }
    /** Whether that column is of it. */
    private boolean read(int c, int x, int z) {
        var at = new BlockPos.MutableBlockPos(x, top, z);
        if (!level.there().test(at) || !lies(level, at)) return false;
        int down = 1, up = 0;
        while (down < DEEP && lava(level, at.setY(top - down))) down++;
        while (up < HIGH && empty(at.setY(top + 1 + up))) up++;
        deep[c] = (byte) down;
        free[c] = (byte) up;
        return true;
    }
    /** Its surface is there, level and at rest. */
    private static boolean lies(Survey.Ground level, BlockPos.MutableBlockPos at) {
        if (!lava(level, at) || level.blocks().getFluidState(at).getAmount() < 8) return false;
        boolean open = level.blocks().getFluidState(at.move(0, 1, 0)).isEmpty() && level.blocks().getBlockState(at).getCollisionShape(level.blocks(), at).isEmpty();
        at.move(0, -1, 0);
        return open;
    }
    private boolean empty(BlockPos at) {
        BlockState state = level.blocks().getBlockState(at);
        return state.isAir() || state.getFluidState().isEmpty() && state.getCollisionShape(level.blocks(), at).isEmpty();
    }
    private byte[] least(byte[] of) {
        byte[] out = new byte[of.length];
        for (int j = 1; j < side - 1; j++) for (int i = 1; i < side - 1; i++) {
            byte v = Byte.MAX_VALUE;
            for (int k = -1; k <= 1; k++) for (int e = -1; e <= 1; e++) v = (byte) Math.min(v, of[(j + k) * side + i + e]);
            out[j * side + i] = v;
        }
        return out;
    }

    /** Somebody in it who will not get out of the way. */
    @Override public void stands(LivingEntity one) {
        if (one.getY() > y + 1 || one.getY() + one.getBbHeight() < y - DEEP) return;
        double r = one.getBbWidth() / 2 + 1;
        for (int j = Mth.floor(one.getZ() - r); j <= Mth.floor(one.getZ() + r); j++) for (int i = Mth.floor(one.getX() - r); i <= Mth.floor(one.getX() + r); i++) {
            int u = i - x + reach, v = j - z + reach;
            if (u >= 0 && v >= 0 && u < side && v < side) depth[v * side + u] = deep[v * side + u] = 0;
        }
    }
    @Override public Land land() { return Land.lava(x, y, z, this); }

    /** Whether something may be there that goes so far down and so far up from the surface; {@code x} and {@code z} from its middle. */
    boolean holds(double x, double z, double low, double high) {
        int i = Mth.floor(x) + reach, j = Mth.floor(z) + reach;
        if (i < 0 || j < 0 || i >= side || j >= side) return false;
        int c = j * side + i;
        return depth[c] > 0 && -low <= depth[c] && high <= air[c];
    }
    /** The same for each of them, x, z, how far down and how far up, however close it is to something else. */
    boolean takes(List<double[]> all) {
        for (double[] p : all) {
            int i = Mth.floor(p[0]) + reach, j = Mth.floor(p[1]) + reach;
            if (i < 0 || j < 0 || i >= side || j >= side || deep[j * side + i] == 0 || -p[2] > deep[j * side + i] || p[3] > free[j * side + i]) return false;
        }
        return true;
    }
    /** One that is as deep as it is said to be, for a test. */
    static Pool of(int reach, IntBinaryOperator deep, int high) {
        Pool all = new Pool(reach);
        for (int c = 0; c < all.deep.length; c++) all.deep[c] = (byte) deep.applyAsInt(c % all.side - reach, c / all.side - reach);
        Arrays.fill(all.free, (byte) high);
        all.depth = all.least(all.deep);
        all.air = all.least(all.free);
        return all;
    }
    private Pool(int reach) {
        level = null;
        this.reach = reach;
        side = reach * 2 + 1;
        x = z = top = 0;
        y = 0;
        deep = new byte[side * side];
        free = new byte[side * side];
        known = null;
    }

    /** Whether there is still lava where the surface of a scene is. */
    public static boolean still(Level level, Land land, double x, double z) {
        var at = new BlockPos.MutableBlockPos(land.x + Mth.floor(x), Mth.floor(land.y - .01), land.z + Mth.floor(z));
        var ground = Survey.Ground.of(level);
        return ground.there().test(at) && lies(ground, at);
    }
}
