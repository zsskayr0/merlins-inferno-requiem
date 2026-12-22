package dev.zsskayr.merlins_inferno.entity.celestial.gevriel;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import net.minecraft.world.phys.AABB;

/**
 * The blade's continuous collision for one tick of travel. The blade is a vertical sheet {@link GevrielTuning#BLADE_HEIGHT}
 * tall and {@link GevrielTuning#BLADE_HALF_WIDTH} to each side, swept from {@code from} to {@code to} along the traced path.
 * Every candidate box is intersected with the whole swept volume; contacts are ordered by first contact distance, the id
 * breaking ties, so the order the world returned them in never decides who is struck.
 * <p>
 * A body counts once per shot, under its root (all parts of one creature share it); bodies already struck by this shot
 * neither count again nor take a slot.
 */
public final class BladeSweep {
    private BladeSweep() {
    }

    /** @param root what makes two candidates the same body (the root entity's UUID in game) */
    public record Candidate(int id, Object root, AABB box) {}

    public record Contact(int id, Object root, double distance) {}

    /** @param stop where the front ends this tick: {@code to}, or exactly the last contact once the slots ran out */
    public record Result(List<Contact> contacts, double stop, boolean exhausted) {}

    public static Result sweep(BladePath path, double from, double to, List<Candidate> candidates, Set<Object> alreadyHit,
                               int slotsLeft) {
        double half = GevrielTuning.BLADE_HALF_WIDTH, height = GevrielTuning.BLADE_HEIGHT;
        List<Contact> found = new ArrayList<>();
        for (Candidate candidate : candidates) {
            if (alreadyHit.contains(candidate.root())) continue;
            double d = firstContact(path, from, to, candidate.box(), half, height);
            if (!Double.isNaN(d)) found.add(new Contact(candidate.id(), candidate.root(), d));
        }
        found.sort(Comparator.comparingDouble(Contact::distance).thenComparingInt(Contact::id));
        List<Contact> taken = new ArrayList<>();
        Set<Object> roots = new HashSet<>();
        for (Contact contact : found) {
            if (taken.size() >= slotsLeft) break;
            if (roots.add(contact.root())) taken.add(contact);
        }
        boolean exhausted = slotsLeft <= 0 || taken.size() >= slotsLeft;
        double stop = exhausted && !taken.isEmpty() ? taken.get(taken.size() - 1).distance() : to;
        return new Result(taken, stop, exhausted);
    }

    /** First distance in [from, to] at which the sheet touches the box, or NaN. */
    static double firstContact(BladePath path, double from, double to, AABB box, double half, double height) {
        // Horizontal: the front's line through the box grown by the sheet's half width.
        double x0 = path.x(from), z0 = path.z(from);
        double dx = path.dirX(), dz = path.dirZ();
        double enter = 0, exit = to - from;
        double[] range = {enter, exit};
        if (!slab(x0, dx, box.minX - half, box.maxX + half, range) || !slab(z0, dz, box.minZ - half, box.maxZ + half, range)) {
            return Double.NaN;
        }
        double a = from + range[0], b = from + range[1];
        // Vertical: the sheet stands on the path's base, which may change inside the overlap.
        for (double d = a; ; d = Math.min(b, d + BladePath.STEP / 2)) {
            double base = path.baseAt(d);
            if (box.minY < base + height && box.maxY > base) return d;
            if (d >= b) return Double.NaN;
        }
    }

    private static boolean slab(double start, double dir, double min, double max, double[] range) {
        if (Math.abs(dir) < 1e-9) return start >= min && start <= max;
        double t1 = (min - start) / dir, t2 = (max - start) / dir;
        if (t1 > t2) {
            double s = t1;
            t1 = t2;
            t2 = s;
        }
        range[0] = Math.max(range[0], t1);
        range[1] = Math.min(range[1], t2);
        return range[0] <= range[1];
    }
}
