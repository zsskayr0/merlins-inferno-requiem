package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.client.ages.Turn;
import dev.zsskayr.merlins_inferno.client.scene.Duets;
import dev.zsskayr.merlins_inferno.client.scene.Skeleton;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * A Hyde, a Krandal or a Courser at something with another of its owner's: the scene has all of its joints, and gives them back when it is over. It goes from how
 * it was into that, and out of it again, without a jump.
 */
final class MountActing {
    private static final Map<CreatureMount, MountActing> ALL = new WeakHashMap<>();
    /** Seconds that it takes to go into it and out of it. */
    private static final double INTO = .45, OUT = .5;
    /** How its ears stand to a face, for one that has any: forward or back, and how far they hang. */
    private static final Map<String, double[]> EARS = Map.of("tame", new double[]{0, 0}, "calm", new double[]{.02, 0}, "joy", new double[]{.16, 0}, "keen", new double[]{.22, 0},
            "sad", new double[]{-.10, .75}, "anger", new double[]{-.42, 0}, "fear", new double[]{-.30, .30}, "closed", new double[]{-.06, .22}, "howl", new double[]{-.06, .22});
    private static final double[] UP = {0, 1, 0};

    static void forgetAll() { ALL.clear(); }

    private boolean on;
    private double[][] from, drawn;
    private double passed, last = Double.NaN, ears, flop;

    /** Puts it on the bones, which have it as it is without. */
    static void pose(CreatureMount mob, float partial, Function<String, GeoBone> bones) {
        Duets.Part part = !mob.isAlive() || mob.down() ? null : Duets.part(mob, partial);
        MountActing acting = part == null ? ALL.get(mob) : ALL.computeIfAbsent(mob, m -> new MountActing());
        if (acting != null && !acting.pose(mob, partial, part, bones)) ALL.remove(mob);
    }

    private Skeleton model;
    private boolean pose(CreatureMount mob, float partial, Duets.Part part, Function<String, GeoBone> bones) {
        double time = (mob.tickCount + (double) partial) / 20, dt = time - last;
        if (Double.isNaN(dt) || dt < -1 || dt > 1) dt = 1 / 60.0;
        if (dt < 0) dt = 0;
        else last = time;
        if (part != null) model = part.body().model;
        if (model == null) return false;
        GeoBone[] all = new GeoBone[model.names.length];
        double[][] L = new double[all.length][];
        for (int i = 0; i < all.length; i++) {
            all[i] = bones.apply(model.names[i]);
            if (all[i] == null) return false; // a model from a resource pack
            L[i] = read(all[i]);
        }
        if (part != null != on) {
            from = on ? drawn : L.clone();
            passed = 0;
            on = part != null;
            if (on) ears = flop = 0;
        }
        if (from != null && from.length != L.length) from = null;
        if (part == null && from == null) return false;
        if (part != null) {
            L = part.pose(null).clone();
            if (model.jointed("ear_L")) ears(L, part.face(), part.body().flop(), dt);
            stands(L, mob, partial, part);
        }
        if (from != null) {
            passed += dt;
            double over = part != null ? INTO : OUT;
            if (passed >= over) from = null;
            else L = Skeleton.blend(from, L, Vec.smooth(passed / over));
        }
        drawn = L;
        for (int i = 0; i < all.length; i++) write(all[i], L[i]);
        return part != null || from != null;
    }

    private void ears(double[][] L, String face, double hangs, double dt) {
        double[] to = EARS.getOrDefault(face, EARS.get("tame"));
        double soon = Math.min(1, dt * 7);
        ears += (to[0] - ears) * soon;
        flop += (Math.max(to[1], hangs) - flop) * soon;
        if (Math.abs(ears) + flop < 1e-3) return;
        for (String ear : new String[]{"ear_R", "ear_L"}) {
            int e = model.bone(ear), side = model.pivot[e][0] > 0 ? 1 : -1; // a Hyde's _L is on its right
            double[] l = L[e];
            L[e] = Skeleton.local(Skeleton.mul(l, Skeleton.euler(ears * Mth.RAD_TO_DEG - 26 * flop, side * 10 * flop, -side * 34 * flop)), l[9], l[10], l[11]);
        }
    }
    /** From where the entity is drawn to where the scene has it. A page may have turned it: there it stays as that has it. */
    private void stands(double[][] L, CreatureMount mob, float partial, Duets.Part part) {
        float faces = Mth.rotLerp(partial, mob.yBodyRotO, mob.yBodyRot);
        if (Math.abs(Mth.degreesDifference(faces, Duets.yaw(mob))) > 30) return;
        double h = Vec.fromGameYaw(faces), c = Math.cos(h), s = Math.sin(h), units = 16 / Math.max(.05, mob.getScale());
        Vec3 off = part.feet().subtract(mob.getPosition(partial)).scale(units);
        int root = model.bone("root");
        double[] turn = Skeleton.about(UP, Vec.wrap(part.at().heading() - h)), l = L[root], p = Skeleton.apply(turn, new double[]{l[9], l[10], l[11]});
        L[root] = Skeleton.local(Skeleton.mul(turn, l), p[0] + c * off.x - s * off.z, p[1] + off.y, p[2] + s * off.x + c * off.z);
    }

    private static double[] read(GeoBone b) {
        double[] out = new double[12];
        System.arraycopy(Turn.of(b.getRotX(), b.getRotY(), b.getRotZ()), 0, out, 0, 9);
        out[9] = -b.getPosX();
        out[10] = b.getPosY();
        out[11] = b.getPosZ();
        return out;
    }
    private static void write(GeoBone b, double[] l) {
        double[] r = Turn.angles(l, b.getRotX(), b.getRotY(), b.getRotZ());
        b.updateRotation((float) r[0], (float) r[1], (float) r[2]);
        b.updatePosition((float) -l[9], (float) l[10], (float) l[11]);
        b.resetStateChanges(); // also those no clip has: they are put back before the next
    }
}
