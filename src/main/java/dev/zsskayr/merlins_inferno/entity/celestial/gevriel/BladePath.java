package dev.zsskayr.merlins_inferno.entity.celestial.gevriel;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.VoxelShape;

/**
 * Where the blade's base runs, traced once at launch from the frozen shot. A guide height goes from the launch foot height to
 * the locked target's foot height and then stays level; the base hugs the local floor near that guide, changing by at most
 * one block per block column crossed. Inside a wall, over a void or under a missing floor it simply follows the guide (the
 * block hides it) until a compatible floor shows up again, so it never climbs onto a roof nor drops into a cave below.
 * <p>
 * Server and client trace the same path from the same synced shot. Columns are checked for being loaded before any block is
 * read; the path ends at the first unloaded one, and nothing is ever loaded for it.
 */
public final class BladePath {
    /** What the path needs from the world. Coordinates are block coordinates. */
    public interface Terrain {
        boolean loaded(int x, int z);

        /** The top of the cell's collision shape in world height, or {@code NaN} when it has none. */
        double top(int x, int y, int z);

        /** Whether the cell has no collision at all (air, plants, fluids). */
        boolean open(int x, int y, int z);
    }

    public static final double STEP = .25;
    /** How far above or below the guide a floor may be and still be this blade's floor. */
    public static final double SEARCH = 2.5;

    private final double originX, originZ, dirX, dirZ, length;
    private final float[] base;

    private BladePath(double originX, double originZ, double dirX, double dirZ, float[] base, double length) {
        this.originX = originX;
        this.originZ = originZ;
        this.dirX = dirX;
        this.dirZ = dirZ;
        this.base = base;
        this.length = length;
    }

    /**
     * @param dirX,dirZ  horizontal direction, normalised here
     * @param startY     foot height at the launch point
     * @param lockDist   horizontal distance from the launch point to the locked target position
     * @param targetY    the target's foot height when the aim was locked
     */
    public static BladePath trace(Terrain terrain, double originX, double startY, double originZ, double dirX, double dirZ,
                                  double lockDist, double targetY, double range) {
        double norm = Math.hypot(dirX, dirZ);
        dirX /= norm;
        dirZ /= norm;
        int samples = (int) Math.floor(range / STEP) + 1;
        float[] base = new float[samples];
        double length = range;
        double floor = startY;      // the last supported floor height
        int columnsSinceFloor = 0;
        int lastX = Integer.MIN_VALUE, lastZ = Integer.MIN_VALUE;
        double current = startY;
        for (int i = 0; i < samples; i++) {
            double d = i * STEP;
            double x = originX + dirX * d, z = originZ + dirZ * d;
            int bx = (int) Math.floor(x), bz = (int) Math.floor(z);
            if (bx != lastX || bz != lastZ) {
                if (!terrain.loaded(bx, bz)) {
                    length = Math.max(0, d - STEP);
                    float[] cut = new float[i];
                    System.arraycopy(base, 0, cut, 0, i);
                    return new BladePath(originX, originZ, dirX, dirZ, cut.length == 0 ? new float[] {(float) startY} : cut, length);
                }
                lastX = bx;
                lastZ = bz;
                columnsSinceFloor++;
                double guide = guide(d, startY, lockDist, targetY);
                double found = floorNear(terrain, bx, bz, guide, floor, columnsSinceFloor);
                if (Double.isNaN(found)) {
                    current = guide;
                } else {
                    current = found;
                    floor = found;
                    columnsSinceFloor = 0;
                }
            }
            base[i] = (float) current;
        }
        return new BladePath(originX, originZ, dirX, dirZ, base, length);
    }

    static double guide(double d, double startY, double lockDist, double targetY) {
        if (lockDist <= 1e-6 || d >= lockDist) return targetY;
        return startY + (targetY - startY) * (d / lockDist);
    }

    /** The floor in this column closest to the last one, within the guide's band and one block per column crossed. */
    static double floorNear(Terrain terrain, int x, int z, double guide, double lastFloor, int columns) {
        double allowance = columns + 1e-3;
        double best = Double.NaN, bestDelta = Double.MAX_VALUE;
        int top = (int) Math.floor(guide + SEARCH), bottom = (int) Math.floor(guide - SEARCH) - 1;
        for (int y = top; y >= bottom; y--) {
            double surface = terrain.top(x, y, z);
            if (Double.isNaN(surface) || !terrain.open(x, y + 1, z)) continue;
            if (Math.abs(surface - guide) > SEARCH) continue;
            double delta = Math.abs(surface - lastFloor);
            if (delta <= allowance && delta < bestDelta) {
                best = surface;
                bestDelta = delta;
            }
        }
        return best;
    }

    /** The traced length: the full range unless an unloaded column cut it short. */
    public double length() {
        return length;
    }

    public double baseAt(double d) {
        if (base.length == 1) return base[0];
        double index = Math.clamp(d / STEP, 0, base.length - 1);
        int i = (int) Math.floor(index);
        if (i >= base.length - 1) return base[base.length - 1];
        // Step changes stay crisp: a base only changes at a column boundary, so interpolate inside one sample only.
        double t = index - i;
        return base[i] + (base[i + 1] - base[i]) * t;
    }

    public double x(double d) {
        return originX + dirX * d;
    }

    public double z(double d) {
        return originZ + dirZ * d;
    }

    public double dirX() {
        return dirX;
    }

    public double dirZ() {
        return dirZ;
    }

    /** The live world, read without loading anything. */
    public static Terrain terrain(Level level) {
        return new Terrain() {
            private final BlockPos.MutableBlockPos cursor = new BlockPos.MutableBlockPos();

            @Override
            public boolean loaded(int x, int z) {
                return level.hasChunk(x >> 4, z >> 4);
            }

            @Override
            public double top(int x, int y, int z) {
                if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) return Double.NaN;
                BlockState state = level.getBlockState(cursor.set(x, y, z));
                VoxelShape shape = state.getCollisionShape(level, cursor);
                return shape.isEmpty() ? Double.NaN : y + shape.max(net.minecraft.core.Direction.Axis.Y);
            }

            @Override
            public boolean open(int x, int y, int z) {
                if (y < level.getMinBuildHeight() || y >= level.getMaxBuildHeight()) return true;
                return level.getBlockState(cursor.set(x, y, z)).getCollisionShape(level, cursor).isEmpty();
            }
        };
    }
}
