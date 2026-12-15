package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import java.util.Arrays;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.level.block.Rotation;

/**
 * Fits a den template onto the noise terrain around a chunk centre. Only base heights are read (a few dozen columns),
 * plus the fluid at a handful; nothing is loaded. The mouth is turned to the lowest side, so dens open downhill and their
 * bulk sits against the rise. How the den is seated depends on its category: rock shelters and exposed dens sit on fairly
 * level ground, cliffside dens stand at the foot of a rise as high as their ledge, caverns put their mouth on the surface
 * and their chamber under the hill. Pure, so it is tested without a world (see HydeDenStructure for the worldgen side).
 */
public final class HydeDenSites {
    private HydeDenSites() {}

    /** Height sampler over the noise terrain. */
    public interface Terrain {
        /** First free block above the surface. */
        int height(int x, int z);
        boolean solid(int x, int y, int z);
        boolean fluid(int x, int y, int z);
    }

    /**
     * A placed template: {@code corner} is where its local origin lands before rotation (vanilla's template position),
     * {@code rest} and {@code mouth} are in world coordinates. {@code foot} is where the way in starts on the outside ground:
     * the mouth itself, or the foot of the cliff below a ledge.
     */
    public record Site(HydeDenTemplate template, Direction facing, Rotation rotation, BlockPos corner, BlockPos rest, BlockPos mouth,
                       BlockPos foot) {
        public HydeDenKind kind() { return template.kind(); }
        public HydeDenCategory category() { return template.category(); }
        public BlockPos pivot() { return template.pivot(); }
    }

    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    /** The rotation that turns a template's {@code from} facing into {@code to}. */
    public static Rotation rotation(Direction from, Direction to) {
        int steps = Math.floorMod(to.get2DDataValue() - from.get2DDataValue(), 4);
        // 2D data values run S, W, N, E: one step is a quarter turn clockwise.
        return switch (steps) {
            case 1 -> Rotation.CLOCKWISE_90;
            case 2 -> Rotation.CLOCKWISE_180;
            case 3 -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
    }

    /** Vanilla's template transform (no mirror): where local {@code pos} goes when the template turns around {@code pivot}. */
    public static BlockPos transform(BlockPos pos, Rotation rotation, BlockPos pivot) {
        int x = pos.getX(), y = pos.getY(), z = pos.getZ(), px = pivot.getX(), pz = pivot.getZ();
        return switch (rotation) {
            case COUNTERCLOCKWISE_90 -> new BlockPos(px - pz + z, y, px + pz - x);
            case CLOCKWISE_90 -> new BlockPos(px + pz - z, y, pz - px + x);
            case CLOCKWISE_180 -> new BlockPos(px + px - x, y, pz + pz - z);
            default -> pos;
        };
    }

    /** Lays the template out with its middle over ({@code cx}, {@code cz}), its ground layer at {@code groundY}, mouth to {@code facing}. */
    public static Site place(HydeDenTemplate t, int cx, int cz, int groundY, Direction facing) {
        Rotation rotation = rotation(t.facing(), facing);
        BlockPos pivot = t.pivot();
        BlockPos corner = new BlockPos(cx - pivot.getX(), groundY - t.ground(), cz - pivot.getZ());
        BlockPos mouth = corner.offset(transform(t.mouth(), rotation, pivot));
        BlockPos foot = mouth.getY() - 1 > groundY + 2 ? mouth.atY(groundY + 1).relative(facing, 2) : mouth;
        return new Site(t, facing, rotation, corner, corner.offset(transform(t.rest(), rotation, pivot)), mouth, foot);
    }

    /**
     * Where {@code t} goes around this chunk centre, or {@code null}. {@code turn} picks which side wins a tie, so dens on
     * level ground do not all face the same way.
     */
    public static Site fit(HydeDenTemplate t, Terrain terrain, int cx, int cz, int sea, int minY, int maxY, int turn) {
        int reach = t.reach(), low = Math.max(minY, sea + 3);
        int h0 = terrain.height(cx, cz);
        if (h0 < low || h0 > maxY || terrain.fluid(cx, h0 - 1, cz)) return null;
        // The mouth faces the lowest ground just past the footprint.
        Direction facing = null;
        int lowest = Integer.MAX_VALUE;
        for (int i = 0; i < 4; i++) {
            Direction d = HORIZONTAL[Math.floorMod(i + turn, 4)];
            int h = terrain.height(cx + d.getStepX() * (reach + 3), cz + d.getStepZ() * (reach + 3));
            if (h < lowest) { lowest = h; facing = d; }
        }
        return switch (t.category()) {
            case CLIFFSIDE -> cliff(t, terrain, cx, cz, facing, low, maxY);
            case CAVERN -> cavern(t, terrain, cx, cz, facing, sea, low, maxY);
            default -> surface(t, terrain, cx, cz, facing, low, maxY);
        };
    }

    /** Footprint depth along the facing and width across it, after the turn. */
    private static int along(HydeDenTemplate t, Direction facing) {
        boolean turned = facing.getAxis() != t.facing().getAxis();
        return turned ? t.size().getX() : t.size().getZ();
    }

    private static Site surface(HydeDenTemplate t, Terrain terrain, int cx, int cz, Direction facing, int low, int maxY) {
        // Nine samples over the footprint: it must be near enough to level for the terrain adaptation to bridge.
        boolean turned = facing.getAxis() != t.facing().getAxis();
        int hx = (turned ? t.size().getZ() : t.size().getX()) / 2 - 1, hz = (turned ? t.size().getX() : t.size().getZ()) / 2 - 1;
        int[] heights = new int[9];
        int n = 0;
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) heights[n++] = terrain.height(cx + a * hx, cz + b * hz);
        Arrays.sort(heights);
        if (heights[8] - heights[0] > t.relief()) return null;
        if (heights[0] < low || heights[8] > maxY) return null;
        int ground = heights[4] - 1;
        Site site = place(t, cx, cz, ground, facing);
        // The mouth must not open onto a lava pool.
        BlockPos m = site.mouth();
        int hm = terrain.height(m.getX(), m.getZ());
        if (terrain.fluid(m.getX(), hm - 1, m.getZ())) return null;
        // Nor end up buried: in front of it the ground may not stand above its floor by more than two blocks.
        if (hm - m.getY() > 2) {
            site = place(t, cx, cz, ground + hm - m.getY() - 2, facing);
            if (site.rest().getY() + 4 > maxY) return null;
        }
        return site;
    }

    /**
     * The template's foot goes on the ground at its front edge, and the ground behind must rise at least as high as the
     * ledge, so the face backs onto the hill instead of standing alone, while the ground in front stays open. The Hyde
     * climbs the face.
     */
    private static Site cliff(HydeDenTemplate t, Terrain terrain, int cx, int cz, Direction facing, int low, int maxY) {
        int half = along(t, facing) / 2;
        int fx = cx + facing.getStepX() * half, fz = cz + facing.getStepZ() * half;
        int bx = cx - facing.getStepX() * (half + 2), bz = cz - facing.getStepZ() * (half + 2);
        int front = terrain.height(fx, fz), behind = terrain.height(bx, bz);
        if (terrain.fluid(fx, front - 1, fz)) return null;
        int ground = Math.min(front, terrain.height(cx, cz)) - 1;
        if (ground + 1 < low) return null;
        if (behind < ground + 1 + Math.max(t.drop(), t.floor() - t.ground())) return null;
        // And look out over open ground: a ledge at the back of a slot between two walls is no cliff den.
        Direction side = facing.getClockWise();
        for (int ahead = 4; ahead <= 10; ahead += 6) for (int off = -6; off <= 6; off += 6) {
            int x = fx + facing.getStepX() * ahead + side.getStepX() * off, z = fz + facing.getStepZ() * ahead + side.getStepZ() * off;
            if (terrain.height(x, z) > ground + 1 + Math.max(3, t.drop() / 2)) return null;
        }
        Site site = place(t, cx, cz, ground, facing);
        if (site.corner().getY() + t.size().getY() > maxY + 16) return null;
        return site;
    }

    /**
     * The mouth on the surface, the tunnel and chamber under the rise behind it. The chamber stays clear of the lava sea,
     * has ground over it and no fluid in it.
     */
    private static Site cavern(HydeDenTemplate t, Terrain terrain, int cx, int cz, Direction facing, int sea, int low, int maxY) {
        BlockPos m = place(t, cx, cz, 0, facing).mouth();
        int hm = terrain.height(m.getX(), m.getZ());
        if (hm - 1 < low || hm > maxY || terrain.fluid(m.getX(), hm - 1, m.getZ())) return null;
        Site site = place(t, cx, cz, hm - 1, facing);
        BlockPos rest = site.rest();
        if (rest.getY() - 1 <= sea + 2) return null;
        if (terrain.height(rest.getX(), rest.getZ()) < rest.getY() + 4) return null;
        for (int a = -1; a <= 1; a++) for (int b = -1; b <= 1; b++) {
            int x = rest.getX() + a * 4, z = rest.getZ() + b * 4;
            for (int y = rest.getY() - 1; y <= rest.getY() + 3; y += 2) if (terrain.fluid(x, y, z)) return null;
        }
        return site;
    }
}
