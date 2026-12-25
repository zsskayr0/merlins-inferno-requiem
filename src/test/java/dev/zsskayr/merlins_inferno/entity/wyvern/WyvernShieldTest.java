package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.Gson;
import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernModel;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernOnFoot.Step;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The Wing Shield: the numbers that were settled, the wing as the server knows it against the one that is drawn, and the way to its owner. */
class WyvernShieldTest {
    private static final double TALL = 1.8;
    private static Reader open(WyvernSpecies kind, boolean female) {
        String path = "/assets/merlins_inferno/wyvern/" + kind.id() + (female ? "_female" : "_male") + ".json";
        return new InputStreamReader(Objects.requireNonNull(WyvernShieldTest.class.getResourceAsStream(path), path), StandardCharsets.UTF_8);
    }
    private interface Each { void of(WyvernSpecies kind, boolean female, WingCover cover); }
    private static void each(Each what) {
        for (WyvernSpecies kind : WyvernSpecies.values()) for (boolean female : new boolean[]{false, true}) what.of(kind, female, kind.library.cover(female));
    }

    @Test void howFarHowLongAndHowOften() {
        double[][] table = {{50, 6, 2, 90}, {62, 9, 3, 75}, {100, 16, 5, 30}};
        for (double[] row : table) {
            assertEquals(row[1], WyvernShield.reach(row[0]), 1e-9);
            assertEquals(row[2], WyvernShield.lasts(row[0]), 1e-9);
            assertEquals(row[3], WyvernShield.rests(row[0]), 1e-9);
        }
        assertEquals(0, WyvernShield.reach(49.9), "one that is not brave enough, or does not care enough, does not do it");
        for (double l = 50; l < 100; l++) assertTrue(WyvernShield.reach(l) < WyvernShield.reach(l + 1) && WyvernShield.lasts(l) < WyvernShield.lasts(l + 1) && WyvernShield.rests(l) > WyvernShield.rests(l + 1));
    }

    @Test void everyPartIsThere() {
        for (WyvernSpecies kind : WyvernSpecies.values()) for (String side : new String[]{"right", "left"}) {
            assertEquals(WyvernShield.OPENS, kind.library.clip("shield_" + side + "_start").ticks(), 1);
            assertTrue(kind.library.clip("shield_" + side + "_hold").loop());
            for (String part : new String[]{"start", "arrow", "blow", "end"}) assertFalse(kind.library.clip("shield_" + side + "_" + part).loop());
            assertTrue(kind.library.clips() <= 256, "the clip is told in eight bits");
        }
    }

    /** The three or four corners of every piece of skin on that wing, from the feet, in blocks for size 1. */
    private static double[][] drawn(WyvernSpecies kind, boolean female, WyvernModel model, String clip, double t) {
        JsonObject json = new Gson().fromJson(open(kind, female), JsonObject.class);
        double[][] mats = model.place(model.fit(model.clip(clip, t), 1));
        java.util.List<double[]> all = new java.util.ArrayList<>();
        for (var e : json.getAsJsonArray("skins")) {
            var s = e.getAsJsonObject();
            String name = model.names[s.get("b").getAsInt()];
            if (!name.contains("_R") || name.matches(".*(canard|fin_).*") || kind == WyvernSpecies.BOREAL && !name.startsWith("skin_top")) continue;
            var k = s.getAsJsonArray("k");
            for (int half = 2; half < k.size(); half++) {
                double[] piece = new double[9];
                int n = 0;
                for (int i : new int[]{0, half - 1, half}) {
                    var p = s.getAsJsonArray("p").get(i).getAsJsonArray();
                    double[] at = WyvernModel.at(mats[k.get(i).getAsInt()], p.get(0).getAsDouble(), p.get(1).getAsDouble(), p.get(2).getAsDouble());
                    piece[n++] = at[0] / 16;
                    piece[n++] = at[1] / 16;
                    piece[n++] = (at[2] + 3) / 16;
                }
                all.add(piece);
            }
        }
        return all.toArray(double[][]::new);
    }
    /** What the server stops arrows with is what is seen, and it is over them as soon as the server says so. */
    @Test void theWingIsWhereItIsDrawn() {
        each((kind, female, cover) -> {
            WyvernModel model = new WyvernModel(open(kind, female));
            double size = kind.size(female), off = 0, least = 99, most = 0;
            for (double[] piece : drawn(kind, female, model, "shield_right_hold", 0)) for (int i = 0; i < 9; i += 3) off = Math.max(off, nearest(cover, piece, i));
            for (double t = 0; t < 2.4; t += .1) {
                double roof = new WingCover(cover.right(), cover.back(), drawn(kind, female, model, "shield_right_hold", t)).roof(cover.right(), cover.back()) * size;
                least = Math.min(least, roof);
                most = Math.max(most, roof);
            }
            double[] at = {cover.right(), 0, cover.back()};
            double over = cover.roof(at[0], at[2]) * size, soon = new WingCover(cover.right(), cover.back(), drawn(kind, female, model, "shield_right_start", WyvernShield.COVERS / 20.0)).roof(at[0], at[2]) * size;
            System.out.printf(Locale.ROOT, "%s %s: %.2f m over its owner, %.2f m after %.1f s; from %.2f to %.2f m as it breathes%n", kind, female ? "female" : "male", over, soon, WyvernShield.COVERS / 20.0, least, most);
            assertTrue(off < .01, kind + " is drawn " + off + " elsewhere: run Wing.java and to_mod.py again");
            assertTrue(least > TALL + .1 && most - least < .5, kind + " " + least + " " + most);
            assertTrue(cover.shelters(at, TALL / size) && over < 3.6, kind + " " + over);
            assertTrue(soon > TALL && soon < 4.6, kind + " is not over them in time: " + soon);
        });
    }
    private static double nearest(WingCover cover, double[] piece, int i) {
        double least = 1e9;
        for (double[] own : cover.wing()) for (int k = 0; k < 9; k += 3) least = Math.min(least, Math.hypot(Math.hypot(own[k] - piece[i], own[k + 1] - piece[i + 1]), own[k + 2] - piece[i + 2]));
        return least;
    }

    @Test void theSameFromEitherSideAndAnyWay() {
        Random random = new Random(4);
        each((kind, female, cover) -> {
            for (int run = 0; run < 60; run++) {
                double yaw = random.nextDouble() * Vec.TAU, size = kind.size(female) * (1 + random.nextDouble());
                int side = run % 2 == 0 ? 1 : -1;
                Vec3 owner = new Vec3(random.nextDouble() * 40, 64, random.nextDouble() * 40), feet = cover.stands(owner, yaw, size, side);
                double[] at = WingCover.seen(owner, feet, yaw, size, side);
                assertEquals(cover.right(), at[0], 1e-6);
                assertEquals(cover.back(), at[2], 1e-6);
                // they are on the side of the wing that is meant: its right is a quarter turn to the right of its nose
                double[] right = Vec.heading(yaw - Math.PI / 2, 0);
                assertTrue(side * (right[0] * (owner.x - feet.x) + right[2] * (owner.z - feet.z)) > 0);
            }
        });
    }

    /** Arrows from the enemy's side, level and in high bows: those that miss the wing come through its body, and none goes round. */
    @Test void nothingThatFliesAtThemGetsThrough() {
        each((kind, female, cover) -> {
            double size = kind.size(female);
            int all = 0, wing = 0;
            for (int side = -1; side <= 1; side += 2) for (double off = Math.toRadians(35); off <= Math.toRadians(105); off += .2) for (double pitch = 0; pitch <= 1.5; pitch += .1) for (double high : new double[]{.4, 1, 1.6}) {
                Vec3 feet = Vec3.ZERO, owner = cover.stands(feet, 0, size, side).scale(-1);
                double[] from = Vec.heading(side * off, 0);
                Vec3 mark = owner.add(0, high, 0), way = new Vec3(-from[0] * Math.cos(pitch), -Math.sin(pitch), -from[2] * Math.cos(pitch)), at = mark.subtract(way.scale(20));
                assertTrue(WyvernShield.aimed(at, way.scale(2), mark));
                all++;
                boolean hit = !Double.isNaN(cover.meets(WingCover.seen(at, feet, 0, size, side), WingCover.seen(mark, feet, 0, size, side)));
                if (hit) wing++;
                // what is left is the rule's: it comes from where the body is
                else assertTrue(way.x * owner.x + way.z * owner.z > 0, kind + " " + off + " " + pitch);
                if (pitch > 1.35) assertTrue(hit, kind + " from above, " + off + " " + pitch + " " + high);
            }
            System.out.printf(Locale.ROOT, "%s %s: %d of %d end in the wing, the rest in its side%n", kind, female ? "female" : "male", wing, all);
            assertTrue(wing > all * .5, kind + " " + wing + "/" + all);
        });
    }

    /** From wherever it stands, however it is turned and wherever the enemy is: it gets between them in time, by the same steps it takes in the world. */
    @Test void itIsThereInTime() {
        each((kind, female, cover) -> {
            Random random = new Random(11);
            for (double grown : new double[]{1, 1.65, 2.21}) {
                double size = kind.size(female) * grown, goes = grown == 1 ? 1 : grown < 2 ? 1.28 : 1.5, sum = 0, worst = 0;
                int late = 0, runs = 300;
                for (int run = 0; run < runs; run++) {
                    double far = (run % 3 == 0 ? 6 : run % 3 == 1 ? 9 : 16) * (.4 + .6 * random.nextDouble()) + size, a = random.nextDouble() * Vec.TAU, e = random.nextDouble() * Vec.TAU;
                    double t = arrives(cover, size, goes, Math.cos(a) * far, Math.sin(a) * far, random.nextDouble() * Vec.TAU, e, run % 4 == 0 ? 2 : 0, random.nextDouble() * Vec.TAU);
                    if (Double.isNaN(t)) late++;
                    else {
                        sum += t;
                        worst = Math.max(worst, t);
                    }
                }
                System.out.printf(Locale.ROOT, "%s %s, %.2f of its size: there after %.1f s, %.1f s at the most, %d of %d too late%n", kind, female ? "female" : "male", grown, sum / (runs - late), worst, late, runs);
                assertTrue(late < runs * .05, kind + " " + late);
            }
        });
    }
    /** Seconds until its wing begins to open; NaN when it gave up. The owner is at 0, 0 and walks on at so many blocks a second. */
    private static double arrives(WingCover cover, double size, double goes, double x, double z, double yaw, double foeward, double walks, double walk) {
        double pace = 0, ox = 0, oz = 0, vx = Math.cos(walk) * walks / 20, vz = Math.sin(walk) * walks / 20, facing = 0;
        boolean turns = false;
        Vec3 place = null;
        int side = 1;
        for (int t = 0; t < WyvernShield.COMES; t++) {
            if (t % 4 == 0) {
                double soon = WyvernShield.leads(Math.hypot(x - ox, z - oz) - 2 * size);
                double best = 1e9;
                place = null;
                for (int s = -1; s <= 1; s += 2) for (int i = -12; i <= 12; i++) {
                    double turned = yaw + i * Math.PI / 24, cost = Math.abs(i) * Math.PI / 24 + .1;
                    if (cost >= best || !fits(cover, size, x, z, turned, s, foeward, ox, oz, vx, vz)) continue;
                    best = cost;
                    facing = i == 0 ? yaw : yaw + Math.signum(i) * Math.max(cost, .4);
                    side = s;
                }
                for (int s = -1; s <= 1; s += 2) for (double off : WyvernShield.WAYS) {
                    double faces = Vec.wrap(foeward - s * off);
                    Vec3 at = new Vec3(ox + vx * soon, 0, oz + vz * soon), spot = cover.stands(at, faces, size, s);
                    double cost = WyvernShield.takes(x, z, yaw, spot.x, spot.z, faces) + Math.abs(off - WyvernShield.WAYS[0]) * .15 + (WyvernShield.passes(x, z, spot.x, spot.z, at.x, at.z) < size + .4 ? 1 : 0);
                    if (cost >= best) continue;
                    best = cost;
                    facing = faces;
                    side = s;
                    place = spot;
                }
            }
            double[] ahead = Vec.heading(yaw, 0);
            double on = pace * goes * WyvernShield.SLIDES;
            if (pace * goes < 7 && fits(cover, size, x + ahead[0] * on, z + ahead[2] * on, yaw, side, foeward, ox, oz, vx, vz)) return t / 20.0;
            Step s = place == null ? WyvernShield.round(yaw, facing) : WyvernShield.way(place.x - x, place.z - z, yaw, facing);
            // as WyvernOnFoot walks and turns
            boolean run = s.speed() > WyvernTuning.WALK * 1.6;
            pace += (s.speed() - pace) * (s.speed() > pace ? run ? .2 : .3 : run ? .12 : .25);
            double off = Vec.wrap(s.yaw() - yaw);
            if (s.speed() != 0) yaw += Vec.clamp(off * 4, -2.3, 2.3) * .05 * (run ? .8 : 1);
            else if (s.turn() && Math.abs(off) > (turns ? .05 : .3)) yaw += Vec.clamp(off * 6, -1.007, 1.007) * .05;
            turns = s.speed() == 0 && s.turn();
            ahead = Vec.heading(yaw, 0);
            x += ahead[0] * pace * goes * .05;
            z += ahead[2] * pace * goes * .05;
            ox += vx;
            oz += vz;
        }
        return Double.NaN;
    }
    private static boolean fits(WingCover cover, double size, double x, double z, double yaw, int side, double foeward, double ox, double oz, double vx, double vz) {
        double soon = WyvernShield.COVERS * .7;
        return WyvernShield.between(yaw, foeward, side) && cover.shelters(WingCover.seen(new Vec3(ox + vx * soon, 0, oz + vz * soon), new Vec3(x, 0, z), yaw, size, side), TALL / size);
    }
}
