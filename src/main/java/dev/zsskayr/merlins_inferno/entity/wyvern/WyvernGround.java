package dev.zsskayr.merlins_inferno.entity.wyvern;

import java.util.HashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.shapes.CollisionContext;

/** The land as a wyvern on its feet can go over it, read from the blocks there are; what was read is kept for two seconds. */
final class WyvernGround implements WyvernWay.Land {
    /** How deep a drop it steps down: from a deeper one it would take to its wings. */
    private static final double DROP = 4;
    /** What a block in water is worth in blocks on dry land, and how deep the body lies in it, in its own size. */
    private static final double WATER = 3, SWIMS = 1;
    private static final int KEEPS = 40;

    private record Place(int x, int z, int from) {}
    private record Found(double y, double toll) {}

    private final WyvernEntity mob;
    private final BlockPos.MutableBlockPos pos = new BlockPos.MutableBlockPos();
    private final Map<Place, Found> places = new HashMap<>();
    private int read;
    private boolean wet;

    WyvernGround(WyvernEntity mob) { this.mob = mob; }

    @Override public boolean known(int x, int z) {
        int r = Mth.ceil(half());
        return there(x - r, z - r) && there(x + r, z - r) && there(x - r, z + r) && there(x + r, z + r);
    }
    private boolean there(int x, int z) { return FlightRoom.there(mob.level(), pos.set(x, 0, z)); }
    @Override public double wide() { return mob.getBbWidth(); }
    @Override public double stand(int x, int z, double from) { return at(x, z, from).y; }
    @Override public double toll(int x, int z, double y) { return at(x, z, y).toll; }
    private Found at(int x, int z, double from) {
        if (mob.tickCount - read > KEEPS || mob.tickCount < read) {
            places.clear();
            read = mob.tickCount;
        }
        return places.computeIfAbsent(new Place(x, z, Mth.floor(from * 8 + .5)), p -> {
            double y = stands(x + shift(), z + shift(), from);
            return new Found(y, wet ? WATER : 1);
        });
    }

    private double half() { return mob.getBbWidth() / 2 - .02; }
    @Override public double stands(double x, double z, double from) {
        wet = false;
        double half = half(), highest = Double.NaN;
        int x1 = Mth.floor(x + half), z1 = Mth.floor(z + half);
        for (int bx = Mth.floor(x - half); bx <= x1; bx++) for (int bz = Mth.floor(z - half); bz <= z1; bz++) {
            if (!there(bx, bz)) return Double.NaN;
            double top = bears(bx, bz, from);
            if (top == LAVA) return Double.NaN;
            if (!Double.isNaN(top) && !(top <= highest)) highest = top;
        }
        if (Double.isNaN(highest)) return highest;
        var body = new AABB(x - half, highest + .02, z - half, x + half, highest + mob.getBbHeight() - .02, z + half);
        return mob.level().noBlockCollision(mob, body) ? highest : Double.NaN;
    }
    private static final double LAVA = Double.NEGATIVE_INFINITY;
    /** What bears it in one column, from a step above there down to the deepest drop; not a number for nothing. */
    private double bears(int x, int z, double from) {
        Level level = mob.level();
        double step = from + mob.maxUpStep() + .02;
        for (int y = Mth.floor(step), low = Mth.floor(from - DROP); y >= low; y--) {
            BlockState state = level.getBlockState(pos.set(x, y, z));
            if (state.isAir()) continue;
            var shape = state.getCollisionShape(level, pos, CollisionContext.of(mob));
            if (!shape.isEmpty()) {
                double top = y + shape.max(Direction.Axis.Y);
                if (top <= step) return top; // higher than that it is a wall, and the body will not fit there
            }
            var fluid = state.getFluidState();
            if (fluid.is(FluidTags.LAVA) && !mob.isInLava()) return LAVA;
            if (fluid.isEmpty()) continue;
            wet = true;
            // it swims in what is deep, and wades through what is not
            double swims = y + fluid.getOwnHeight() - SWIMS * mob.getScale();
            for (int under = y; under >= swims - 1; under--) {
                BlockState bed = level.getBlockState(pos.set(x, under, z));
                var firm = bed.getCollisionShape(level, pos, CollisionContext.of(mob));
                if (!firm.isEmpty()) return Math.max(swims, under + firm.max(Direction.Axis.Y));
            }
            return swims;
        }
        return Double.NaN;
    }
}
