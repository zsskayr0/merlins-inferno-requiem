package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SkullBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/**
 * Shapes one den out of the ground that is already there. Everything is planned first and written only if the plan
 * passes: no fluid touches the hollow, nothing unbreakable is replaced, a Hyde fits at the resting spot and the way out
 * is open. A failed plan writes nothing. Shapes are noisy ellipsoids, so no two dens share an outline, and new rock
 * is only ever added where there was air (it never replaces terrain, it builds onto it).
 */
public final class HydeDenBuilder {
    /** Read and write access to the world being shaped; {@code inside} is the writable area. */
    public interface Canvas {
        BlockState get(BlockPos pos);
        void set(BlockPos pos, BlockState state);
        boolean inside(BlockPos pos);
    }

    public record Result(boolean built, BlockPos rest, String reason) {
        static Result fail(String reason) { return new Result(false, null, reason); }
    }

    private final Canvas canvas;
    private final HydeDenKind kind;
    private final BlockPos origin;
    private final Direction facing;
    private final long seed;
    private final Map<BlockPos, BlockState> plan = new LinkedHashMap<>();
    private final Map<BlockPos, Boolean> carved = new HashMap<>();
    private BlockState host = Blocks.BLACKSTONE.defaultBlockState();

    public HydeDenBuilder(Canvas canvas, HydeDenKind kind, BlockPos origin, Direction facing, long seed) {
        this.canvas = canvas;
        this.kind = kind;
        this.origin = origin.immutable();
        this.facing = facing.getAxis().isHorizontal() ? facing : Direction.NORTH;
        this.seed = seed;
    }

    /** Where a resident of this kind of den lies down, relative to the entrance floor. */
    public static BlockPos restSpot(HydeDenKind kind, BlockPos origin, Direction facing) {
        Direction back = facing.getOpposite();
        return switch (kind) {
            case CAVERN -> origin.relative(back, 7);
            case ROCK_SHELTER, CLIFFSIDE -> origin.relative(back, 1);
            case EXPOSED -> origin;
        };
    }

    public Result build() {
        host = hostRock();
        BlockPos rest = restSpot(kind, origin, facing);
        switch (kind) {
            case ROCK_SHELTER -> {
                fill(at(0, 1.0, -1.5), 4.2, 3.4, 3.4);
                carve(at(0, 1.2, -0.8), 2.6, 1.9, 2.4);
                carve(at(0, 1.1, 1.6), 2.4, 1.8, 2.2);
            }
            case CAVERN -> {
                if (!solid(origin.relative(facing.getOpposite(), 7).above(5))) return Result.fail("no_overburden");
                for (int t = 0; t <= 6; t++) carve(at(0, 1.25 + .03 * t, -t), 1.9 + .1 * t, 1.55 + .04 * t, 1.4);
                carve(at(0, 1.6, -7), 3.4, 2.3, 3.2);
                carve(at(0, 1.1, 1.2), 2.0, 1.6, 1.6);
            }
            case CLIFFSIDE -> {
                if (!solid(origin.relative(facing.getOpposite(), 3).above(2))) return Result.fail("no_wall");
                fill(at(0, -0.8, 1.5), 2.6, 1.0, 2.0);
                fill(at(0, -2.2, 1.0), 1.8, 1.4, 1.4);
                carve(at(0, 1.2, -1.2), 2.4, 1.8, 2.6);
                carve(at(0, 1.3, 0.6), 2.2, 1.7, 1.6);
            }
            case EXPOSED -> {
                Direction side = facing.getClockWise();
                fill(Vec3.atBottomCenterOf(origin.relative(facing.getOpposite(), 3).relative(side, 1)), 1.7, 1.3, 1.5);
                fill(Vec3.atBottomCenterOf(origin.relative(side, 3)), 1.3, 1.1, 1.2);
                fill(Vec3.atBottomCenterOf(origin.relative(side.getOpposite(), 3).relative(facing.getOpposite(), 1)), 1.5, 1.2, 1.3);
                clearPlants(origin, 2);
            }
        }
        // A hollow cut short at the chunk edge would leave a sheer wall in the middle of the den: refuse it. Added rock
        // and traces outside are merely dropped.
        for (BlockPos p : carved.keySet()) if (!canvas.inside(p)) return Result.fail("clipped");
        String problem = validate(rest);
        if (problem != null) return Result.fail(problem);
        underpin();
        decorate(rest);
        plan.forEach((pos, state) -> { if (canvas.inside(pos)) canvas.set(pos, state); });
        return new Result(true, rest, "ok");
    }

    // ---- planning

    private Vec3 at(double lateral, double up, double forward) {
        Direction side = facing.getClockWise();
        return Vec3.atBottomCenterOf(origin).add(facing.getStepX() * forward + side.getStepX() * lateral, up,
                facing.getStepZ() * forward + side.getStepZ() * lateral);
    }

    private BlockState state(BlockPos pos) { return plan.containsKey(pos) ? plan.get(pos) : canvas.get(pos); }

    private boolean solid(BlockPos pos) {
        BlockState s = state(pos);
        return !s.isAir() && s.getFluidState().isEmpty() && !s.canBeReplaced();
    }

    private double jitter(BlockPos p) {
        long h = seed ^ p.asLong() * 0x9E3779B97F4A7C15L;
        h ^= h >>> 29; h *= 0xBF58476D1CE4E5B9L; h ^= h >>> 32;
        return ((h & 1023) / 1023.0 - .5) * .45;
    }

    /** Inside the noisy ellipsoid; axes are local (side, up, facing). */
    private void ellipsoid(Vec3 c, double rl, double ru, double rf, java.util.function.Consumer<BlockPos> action) {
        int reach = (int) Math.ceil(Math.max(rl, Math.max(ru, rf))) + 1;
        Direction side = facing.getClockWise();
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -reach; dx <= reach; dx++) for (int dy = -reach; dy <= reach; dy++) for (int dz = -reach; dz <= reach; dz++) {
            m.set(Math.floor(c.x) + dx, Math.floor(c.y) + dy, Math.floor(c.z) + dz);
            double ox = m.getX() + .5 - c.x, oy = m.getY() + .5 - c.y, oz = m.getZ() + .5 - c.z;
            double l = ox * side.getStepX() + oz * side.getStepZ();
            double f = ox * facing.getStepX() + oz * facing.getStepZ();
            double d = (l * l) / (rl * rl) + (oy * oy) / (ru * ru) + (f * f) / (rf * rf);
            if (d <= 1 + jitter(m)) action.accept(m.immutable());
        }
    }

    private void fill(Vec3 c, double rl, double ru, double rf) {
        ellipsoid(c, rl, ru, rf, p -> {
            BlockState s = state(p);
            if ((s.isAir() || s.canBeReplaced() && s.getFluidState().isEmpty()) && !carved.containsKey(p)) plan.put(p, host);
        });
    }

    private void carve(Vec3 c, double rl, double ru, double rf) {
        // Never dig below the entrance floor: the shelter keeps the ground it stands on.
        ellipsoid(c, rl, ru, rf, p -> {
            if (p.getY() < origin.getY()) return;
            plan.put(p, Blocks.AIR.defaultBlockState());
            carved.put(p, Boolean.TRUE);
        });
    }

    private void clearPlants(BlockPos centre, int r) {
        for (int dx = -r; dx <= r; dx++) for (int dz = -r; dz <= r; dz++) for (int dy = 0; dy <= 1; dy++) {
            BlockPos p = centre.offset(dx, dy, dz);
            BlockState s = state(p);
            if (!s.isAir() && s.canBeReplaced() && s.getFluidState().isEmpty()) plan.put(p, Blocks.AIR.defaultBlockState());
        }
    }

    /** The most common solid block around the entrance floor, so added rock looks like the local rock. */
    private BlockState hostRock() {
        Map<BlockState, Integer> count = new HashMap<>();
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -4; dy <= -1; dy++) {
            BlockState s = canvas.get(origin.offset(dx, dy, dz));
            if (s.isAir() || !s.getFluidState().isEmpty() || s.canBeReplaced() || s.hasBlockEntity()) continue;
            if (s.getBlock().defaultDestroyTime() < 0) continue;
            count.merge(s.getBlock().defaultBlockState(), 1, Integer::sum);
        }
        return count.entrySet().stream().max(Map.Entry.comparingByValue()).map(Map.Entry::getKey)
                .orElse(Blocks.BLACKSTONE.defaultBlockState());
    }

    private String validate(BlockPos rest) {
        for (var entry : plan.entrySet()) {
            BlockPos p = entry.getKey();
            BlockState before = canvas.get(p);
            if (before.getBlock().defaultDestroyTime() < 0 || before.hasBlockEntity()) return "protected_block";
            if (!before.getFluidState().isEmpty()) return "fluid";
            if (entry.getValue().isAir()) {
                for (Direction d : Direction.values()) {
                    if (!state(p.relative(d)).getFluidState().isEmpty()) return "fluid_contact";
                }
            }
        }
        // A Hyde is 1.35 wide and 1.55 tall: two by two columns, two blocks high, over solid ground.
        Direction side = facing.getClockWise();
        for (int a = 0; a <= 1; a++) for (int b = 0; b <= 1; b++) {
            BlockPos column = rest.relative(side, a).relative(facing, b);
            if (!state(column).isAir() && !state(column).canBeReplaced()) return "no_room";
            if (!state(column.above()).isAir() && !state(column.above()).canBeReplaced()) return "no_room";
        }
        if (!solid(rest.below()) && !plan.containsKey(rest.below())) {
            BlockState below = canvas.get(rest.below());
            if (below.isAir() || !below.getFluidState().isEmpty()) return "no_floor";
        }
        // The way out: straight from the resting spot through the mouth.
        int open = 0;
        for (int k = 1; k <= (kind == HydeDenKind.CAVERN ? 9 : 4); k++) {
            BlockPos step = rest.relative(facing, k);
            if (state(step).isAir() || state(step).canBeReplaced()) open++;
        }
        if (open < (kind == HydeDenKind.CAVERN ? 7 : 3)) return "blocked_exit";
        return null;
    }

    /** Fills air under the hollow so the floor never hangs over a gap. */
    private void underpin() {
        Map<BlockPos, BlockState> extra = new LinkedHashMap<>();
        for (var e : plan.entrySet()) {
            if (!e.getValue().isAir() || e.getKey().getY() != origin.getY()) continue;
            BlockPos below = e.getKey().below();
            BlockState s = state(below);
            if ((s.isAir() || s.canBeReplaced()) && s.getFluidState().isEmpty() && !carved.containsKey(below)) extra.put(below, host);
        }
        plan.putAll(extra);
    }

    /** Signs of life, kept sparse: worn ground where it sleeps, a few bones near the mouth, a trodden path out. */
    private void decorate(BlockPos rest) {
        Direction side = facing.getClockWise();
        int roll = (int) (seed & 0xff);
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
            if (dx * dx + dz * dz > 5) continue;
            BlockPos floor = rest.offset(dx, -1, dz);
            if (!solid(floor) || !state(floor.above()).isAir()) continue;
            int pick = (int) ((jitter(floor) + .225) / .45 * 100);
            if (pick < 55) plan.put(floor, Blocks.SOUL_SOIL.defaultBlockState());
            else if (pick < 80) plan.put(floor, Blocks.GRAVEL.defaultBlockState());
        }
        int bones = 1 + roll % 3;
        for (int i = 0; i < bones; i++) {
            BlockPos floor = rest.relative(facing, 2 + i % 2).relative(side, (i % 2 == 0 ? 1 : -1) * (1 + i / 2)).below();
            if (solid(floor) && state(floor.above()).isAir()) plan.put(floor, Blocks.BONE_BLOCK.defaultBlockState()
                    .setValue(RotatedPillarBlock.AXIS, (roll + i) % 2 == 0 ? Direction.Axis.X : Direction.Axis.Z));
        }
        if (roll % 3 == 0) {
            BlockPos skull = rest.relative(side, -1).relative(facing.getOpposite(), kind == HydeDenKind.EXPOSED ? -1 : 0);
            if (state(skull).isAir() && solid(skull.below())) plan.put(skull, Blocks.SKELETON_SKULL.defaultBlockState()
                    .setValue(SkullBlock.ROTATION, roll % 16));
        }
        // A trodden way out: plants along it are flattened, a few steps of bare gravel.
        BlockPos mouth = kind == HydeDenKind.CAVERN ? origin : rest.relative(facing, 2);
        for (int k = 0; k <= 5; k++) {
            BlockPos step = mouth.relative(facing, k);
            for (int dy = -1; dy <= 1; dy++) {
                BlockPos p = step.above(dy);
                BlockState s = state(p);
                if (!s.isAir() && s.canBeReplaced() && s.getFluidState().isEmpty()) plan.put(p, Blocks.AIR.defaultBlockState());
            }
            BlockPos floor = step.below();
            if (k % 2 == 1 && solid(floor) && state(floor.above()).isAir() && jitter(floor) > 0) plan.put(floor, Blocks.GRAVEL.defaultBlockState());
        }
    }
}
