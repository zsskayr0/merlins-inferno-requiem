package dev.zsskayr.merlins_inferno.celestial;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraft.world.level.pathfinder.PathType;
import net.minecraft.world.level.pathfinder.WalkNodeEvaluator;
import net.minecraft.world.phys.AABB;

/**
 * Where an angel may descend: about {@link PursuitSettings#manifestDistance} blocks from its prey, on solid, walkable ground,
 * with room for its whole body, no liquid, and a path that leads to the prey (or at least up to the building the prey is in).
 * Open sky is tried first; only if no such spot exists is a covered one accepted. A player inside a building is therefore
 * met outside it. Only loaded chunks are considered, so a descent never generates terrain.
 */
public final class CelestialManifestation {
    private static final int TRIES_PER_PASS = 40;
    private static final int VERTICAL_SEARCH = 12;
    /** A path may end this close to the prey and still count: a closed house is reached at its walls. */
    private static final double PATH_END_TOLERANCE = 8.0;
    private static final double MIN_DISTANCE = 12.0;

    private CelestialManifestation() {
    }

    /** A spot for {@code mob} near {@code prey}, or {@code null}. Moves {@code mob} around while it searches (it is not in the world yet). */
    @Nullable
    public static BlockPos findSpot(ServerLevel level, ServerPlayer prey, Mob mob, PursuitSettings settings) {
        for (int pass = 0; pass < 2; pass++) {
            boolean needSky = pass == 0;
            for (int i = 0; i < TRIES_PER_PASS; i++) {
                double angle = level.random.nextDouble() * Math.PI * 2.0;
                int jitter = settings.manifestJitter();
                double distance = settings.manifestDistance() + (jitter == 0 ? 0 : level.random.nextIntBetweenInclusive(-jitter, jitter));
                int x = Mth.floor(prey.getX() + Math.cos(angle) * distance);
                int z = Mth.floor(prey.getZ() + Math.sin(angle) * distance);
                if (!level.hasChunk(x >> 4, z >> 4)) {
                    continue;
                }
                int baseY = prey.getBlockY();
                for (int step = 0; step <= VERTICAL_SEARCH * 2; step++) {
                    int dy = (step % 2 == 0 ? 1 : -1) * ((step + 1) / 2);
                    BlockPos pos = new BlockPos(x, baseY + dy, z);
                    if (standable(level, mob, pos, needSky) && reaches(mob, pos, prey)) {
                        return pos;
                    }
                }
            }
        }
        return null;
    }

    static boolean standable(ServerLevel level, Mob mob, BlockPos pos, boolean needSky) {
        // The whole body has to be inside the world, whatever its height.
        if (!level.isInWorldBounds(pos) || !level.isInWorldBounds(pos.above(Math.max(3, (int) Math.ceil(mob.getType().getDimensions().height()))))) {
            return false;
        }
        BlockPos below = pos.below();
        if (!level.getBlockState(below).isFaceSturdy(level, below, Direction.UP) || !level.getFluidState(below).isEmpty()) {
            return false;
        }
        if (needSky && !level.canSeeSky(pos.above())) {
            return false;
        }
        AABB body = mob.getType().getDimensions().makeBoundingBox(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5);
        if (!level.noCollision(mob, body) || level.containsAnyLiquid(body)) {
            return false;
        }
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
        return WalkNodeEvaluator.getPathTypeStatic(mob, pos) == PathType.WALKABLE;
    }

    static boolean reaches(Mob mob, BlockPos pos, ServerPlayer prey) {
        if (pos.getCenter().distanceTo(prey.position()) < MIN_DISTANCE) {
            return false;
        }
        mob.moveTo(pos.getX() + 0.5, pos.getY(), pos.getZ() + 0.5, 0.0F, 0.0F);
        mob.setOnGround(true); // ground navigation only plans for a mob standing on something
        Path path = mob.getNavigation().createPath(prey.blockPosition(), 1);
        mob.getNavigation().stop();
        if (path == null) {
            return false;
        }
        return path.canReach()
                || path.getEndNode() != null && path.getEndNode().asBlockPos().getCenter().distanceTo(prey.position()) <= PATH_END_TOLERANCE;
    }
}
