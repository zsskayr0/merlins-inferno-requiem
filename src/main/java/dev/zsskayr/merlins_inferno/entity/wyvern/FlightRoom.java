package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * The world around a flying wyvern. It slides along whatever it grazes and turns its nose down the way that is left, bursts
 * through leaves, and is stopped only by what it meets head on.
 */
public final class FlightRoom {
    /** The part of the body that has to fit, about its core. Smaller than what it stands in, so that nothing snags. */
    private static final double SIDE = .85, UNDER = 1, OVER = .7;
    /** Blocks a second straight into something before it is a crash. */
    private static final double CRASH = 22;
    /** What it goes over without a stop, in blocks. */
    private static final double[] STEPS = {.55, 1.05, 1.55, 2.05};

    private FlightRoom() {}

    /**
     * Whether the land of a place is there to be looked at. The level's own answer will not do: a server's is yes as soon as
     * the land is wanted, and whoever then looks at it waits until it is made; a client's is always yes.
     */
    public static boolean there(Level level, BlockPos at) { return level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) != null; }

    private static double size(Entity self) { return self instanceof LivingEntity body ? body.getScale() : 1; }

    private static AABB box(double[] core, double size) {
        double side = SIDE * size, under = UNDER * size, over = OVER * size;
        return new AABB(core[0] - side, core[1] - under, core[2] - side, core[0] + side, core[1] + over, core[2] + side);
    }
    private static boolean yields(BlockState state) { return state.isAir() || state.is(BlockTags.LEAVES); }

    private static List<VoxelShape> solids(Level level, Entity self, AABB in) {
        List<VoxelShape> out = new ArrayList<>();
        CollisionContext context = CollisionContext.of(self);
        for (BlockPos at : BlockPos.betweenClosed(BlockPos.containing(in.minX, in.minY - .5, in.minZ), BlockPos.containing(in.maxX, in.maxY, in.maxZ))) {
            if (!there(level, at)) continue;
            BlockState state = level.getBlockState(at);
            if (yields(state)) continue;
            VoxelShape shape = state.getCollisionShape(level, at, context);
            if (!shape.isEmpty()) out.add(shape.move(at.getX(), at.getY(), at.getZ()));
        }
        return out;
    }
    /** Whether the body fits this far above where it stands. */
    public static boolean clear(Level level, Entity self, double[] core, double over) {
        AABB box = box(core, size(self)).expandTowards(0, over, 0).deflate(.05);
        for (VoxelShape shape : solids(level, self, box)) for (AABB part : shape.toAabbs()) if (part.intersects(box)) return false;
        return true;
    }

    /** Whether nothing but leaves stands between two places. */
    static boolean open(Level level, Entity self, Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        int n = (int) Math.ceil(way.length() * 1.5);
        for (int i = 1; i < n; i++) {
            BlockPos at = BlockPos.containing(from.add(way.scale(i / (double) n)));
            if (!there(level, at)) return false;
            BlockState state = level.getBlockState(at);
            if (!yields(state) && !state.getCollisionShape(level, at, CollisionContext.of(self)).isEmpty()) return false;
        }
        return true;
    }

    /** Takes the body where the flight went, as far as the blocks let it. True when it came down on something. */
    public static boolean carry(Level level, Entity self, FlightSim sim, double[] before, double dt) {
        boolean down = slide(sim, before, dt, size(self), in -> solids(level, self, in));
        // water bears it up
        if (there(level, BlockPos.containing(sim.p[0], sim.p[1], sim.p[2]))
                && !level.getFluidState(BlockPos.containing(sim.p[0], sim.p[1] - 1.1 * size(self), sim.p[2])).isEmpty()) {
            double[] v = scale(sim.v, Math.exp(-dt * .8));
            v[1] = Math.max(v[1], Math.min(3, v[1] + 40 * dt));
            sim.v = v;
        }
        return down;
    }

    /** As far as each axis goes, up and down first and then the longer way. */
    private static double[] reach(AABB box, List<VoxelShape> solids, double[] want) {
        double[] got = want.clone();
        if (solids.isEmpty()) return got;
        got[1] = Shapes.collide(Direction.Axis.Y, box, solids, want[1]);
        box = box.move(0, got[1], 0);
        boolean first = Math.abs(want[0]) > Math.abs(want[2]);
        for (int i = 0; i < 2; i++) {
            boolean x = first == (i == 0);
            int a = x ? 0 : 2;
            got[a] = Shapes.collide(x ? Direction.Axis.X : Direction.Axis.Z, box, solids, want[a]);
            box = box.move(x ? got[a] : 0, 0, x ? 0 : got[a]);
        }
        return got;
    }
    static boolean slide(FlightSim sim, double[] before, double dt, double size, Function<AABB, List<VoxelShape>> world) {
        double[] want = mad(sim.p, before, -1);
        AABB box = box(before, size);
        double[] got = reach(box, world.apply(box.expandTowards(want[0], want[1], want[2])), want);
        double level = Math.hypot(want[0], want[2]);
        if (level > 1e-6 && Math.hypot(got[0], got[2]) < level - 1e-6) for (double up : STEPS) {
            // a ledge under its breast is no wall: it goes over it
            List<VoxelShape> over = world.apply(box.expandTowards(want[0], up, want[2]));
            if (Shapes.collide(Direction.Axis.Y, box, over, up) < up - 1e-6) break;
            double[] on = reach(box.move(0, up, 0), over, of(want[0], 0, want[2]));
            if (Math.hypot(on[0], on[2]) < level - 1e-6) continue;
            sim.p = of(before[0] + want[0], before[1] + up, before[2] + want[2]);
            sim.hop += up - want[1];
            sim.v = of(sim.v[0], Math.max(sim.v[1], 1), sim.v[2]);
            return false;
        }
        sim.p = mad(before, got, 1);
        double into = 0, fast = len(sim.v);
        boolean[] met = new boolean[3];
        for (int a = 0; a < 3; a++) if (met[a] = Math.abs(got[a] - want[a]) > 1e-6) into += sim.v[a] * sim.v[a];
        into = Math.sqrt(into);
        if (met[0] || met[1] || met[2]) {
            boolean crash = into > CRASH && into > .72 * fast;
            double keep = crash ? 1 : 1 - .2 * into / Math.max(fast, 1);
            double[] v = sim.v.clone();
            for (int a = 0; a < 3; a++) v[a] *= met[a] ? crash ? -.3 : -.06 : keep;
            sim.v = v;
            if (crash) sim.scrape(into);
            else follow(sim, dt);
        }
        return met[1] && want[1] < 0;
    }
    /** The nose comes round to where it is still going. */
    private static void follow(FlightSim sim, double dt) {
        if (len(sim.v) < 4) return;
        double[] f = sim.axes()[2], way = unit(sim.v), axis = cross(f, way);
        double s = len(axis), angle = Math.atan2(s, dot(f, way));
        if (s > 1e-4 && angle < 2) sim.q = qunit(qmul(qaxis(scale(axis, 1 / s), angle * (1 - Math.exp(-dt * 7))), sim.q));
    }

    /** What lies ahead: which way it faces, and how near it is, 0 at the end of what was looked at and 1 at the nose. */
    public record Ahead(double[] normal, double near) {
        /** The same wish, bent along what is in its way. */
        public FlightInput bend(FlightInput in) {
            double[] g = heading(in.yaw(), in.pitch());
            double into = -dot(g, normal);
            if (into <= -.2) return in;
            double k = smooth(near * 1.5);
            g = unit(mad(g, normal, k * (Math.max(0, into) + .22)));
            double yaw = Math.hypot(g[0], g[2]) > .05 ? yawOf(g) : in.yaw();
            return new FlightInput(yaw, Math.asin(clamp(g[1], -1, 1)), in.go(), in.brake(), in.sprint(), in.dive(), in.side(), in.lift());
        }
    }
    /** Feels for the next half second of its way. Null when it is open. */
    public static Ahead ahead(Level level, Entity self, FlightSim sim) {
        double fast = len(sim.v);
        if (fast < 6) return null;
        double reach = Math.max(5, fast * .55);
        double[] way = scale(sim.v, reach / fast);
        Ahead nearest = null;
        for (double low : new double[]{0, -UNDER * size(self)}) {
            Vec3 from = new Vec3(sim.p[0], sim.p[1] + low, sim.p[2]), to = from.add(way[0], way[1], way[2]);
            if (!there(level, BlockPos.containing(to))) continue;
            var hit = level.clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.ANY, self));
            if (hit.getType() == HitResult.Type.MISS || level.getBlockState(hit.getBlockPos()).is(BlockTags.LEAVES)) continue;
            double near = 1 - hit.getLocation().distanceTo(from) / reach;
            var n = hit.getDirection();
            if (nearest == null || near > nearest.near) nearest = new Ahead(of(n.getStepX(), n.getStepY(), n.getStepZ()), near);
        }
        return nearest;
    }
}
