package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;

/**
 * Reads a den site from the noise terrain around one chunk centre: heights first, a couple of noise columns only to
 * confirm rock and the absence of lava. Pure, so it is tested without a world (see HydeDenStructure for the worldgen side).
 */
public final class HydeDenSites {
    private HydeDenSites() {}

    /** Height sampler over the noise terrain. */
    public interface Terrain {
        int height(int x, int z);
        /** True when the noise has solid rock at this block (no surface rules or carvers). */
        boolean solid(int x, int y, int z);
        boolean fluid(int x, int y, int z);
    }

    public record Site(HydeDenKind kind, BlockPos origin, Direction facing) {}

    private static final Direction[] HORIZONTAL = {Direction.NORTH, Direction.EAST, Direction.SOUTH, Direction.WEST};

    /**
     * Where a den of {@code kind} can go around this chunk centre, or {@code null}. Every shape stays within six blocks of
     * the centre so it never leaves the chunk.
     */
    public static Site site(HydeDenKind kind, Terrain t, int cx, int cz, int sea, int minY, int maxY) {
        int h0 = t.height(cx, cz);
        if (h0 < Math.max(minY, sea + 3) || h0 > maxY) return null;
        if (t.fluid(cx, h0 - 1, cz)) return null;
        switch (kind) {
            case EXPOSED, ROCK_SHELTER -> {
                int limitNear = kind == HydeDenKind.EXPOSED ? 1 : 3, limitFar = kind == HydeDenKind.EXPOSED ? 2 : 5;
                Direction open = null;
                int lowest = Integer.MAX_VALUE;
                for (Direction d : HORIZONTAL) {
                    int near = t.height(cx + d.getStepX() * 3, cz + d.getStepZ() * 3);
                    int far = t.height(cx + d.getStepX() * 5, cz + d.getStepZ() * 5);
                    if (Math.abs(near - h0) > limitNear || Math.abs(far - h0) > limitFar) return null;
                    if (t.fluid(cx + d.getStepX() * 3, near - 1, cz + d.getStepZ() * 3)) return null;
                    if (far < lowest) { lowest = far; open = d; }
                }
                // On level ground the open side is the downhill one; ties keep the first, which the seed rotates.
                return new Site(kind, new BlockPos(cx, h0, cz), open);
            }
            case CAVERN -> {
                for (Direction back : HORIZONTAL) {
                    // Tunnel along this axis, centred on the chunk: the mouth sits four blocks in front of the centre.
                    Direction front = back.getOpposite();
                    int ox = cx + front.getStepX() * 4, oz = cz + front.getStepZ() * 4;
                    int floor = t.height(ox, oz);
                    if (floor < Math.max(minY, sea + 3) || floor > maxY || t.fluid(ox, floor - 1, oz)) continue;
                    int hill = t.height(ox + back.getStepX() * 7, oz + back.getStepZ() * 7);
                    int mid = t.height(ox + back.getStepX() * 3, oz + back.getStepZ() * 3);
                    int ahead = t.height(ox + front.getStepX() * 2, oz + front.getStepZ() * 2);
                    // The hill rises behind the mouth and keeps rising; the ground in front is open.
                    if (hill - floor < 7 || mid - floor < 3 || ahead > floor + 1) continue;
                    // Rock all the way in at head height: the noise has no hollow or lava there.
                    boolean rock = true;
                    for (int k = 2; k <= 8 && rock; k++) {
                        int x = ox + back.getStepX() * k, z = oz + back.getStepZ() * k;
                        rock = t.solid(x, floor + 2, z) && !t.fluid(x, floor, z);
                    }
                    if (rock) return new Site(kind, new BlockPos(ox, floor, oz), front);
                }
                return null;
            }
            case CLIFFSIDE -> {
                for (Direction into : HORIZONTAL) {
                    // Walk across the chunk centre looking for a face of at least ten blocks.
                    for (int k = -3; k <= 3; k++) {
                        int bx = cx + into.getStepX() * (k - 1), bz = cz + into.getStepZ() * (k - 1);
                        int wx = cx + into.getStepX() * k, wz = cz + into.getStepZ() * k;
                        int below = t.height(bx, bz), wall = t.height(wx, wz);
                        int top = t.height(cx + into.getStepX() * (k + 2), cz + into.getStepZ() * (k + 2));
                        if (wall - below < 4 || top - below < 10) continue;
                        // Halfway up, at least four above the foot and three under the top.
                        int y = below + Math.max(4, Math.min((top - below) / 2, top - below - 4));
                        if (y < minY || y > maxY) continue;
                        if (!t.solid(wx, y, wz) || !t.solid(wx, y + 2, wz) || t.solid(bx, y, bz) || t.solid(bx, y + 1, bz)) continue;
                        if (t.fluid(wx, y - 1, wz) || t.fluid(bx, y - 1, bz)) continue;
                        return new Site(kind, new BlockPos(wx, y, wz), into.getOpposite());
                    }
                }
                return null;
            }
        }
        return null;
    }

}
