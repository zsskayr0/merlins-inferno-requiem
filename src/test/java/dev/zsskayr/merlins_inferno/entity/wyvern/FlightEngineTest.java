package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernModel;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightBody;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightFigure;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightMind;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightState;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Gestures;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.WyvernPose;
import java.io.InputStreamReader;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;
import java.util.function.DoubleSupplier;
import org.junit.jupiter.api.Test;

/** Holds the flight engine and the rig to the approved prototype, number by number (docs: v05/source/mod_trace.js). */
class FlightEngineTest {
    private static Reader open(String path) {
        return new InputStreamReader(Objects.requireNonNull(FlightEngineTest.class.getResourceAsStream(path), path), StandardCharsets.UTF_8);
    }
    private static JsonObject json(String path) { return new Gson().fromJson(open(path), JsonObject.class); }
    private static final JsonObject TRACE = json("/wyvern/solstice_trace.json");
    private static final WyvernModel MALE = new WyvernModel(open("/assets/merlins_inferno/wyvern/solstice_male.json"));

    private static void same(JsonArray want, double[] got, double tolerance, String what) {
        assertEquals(want.size(), got.length, what);
        for (int i = 0; i < got.length; i++) assertEquals(want.get(i).getAsDouble(), got[i], tolerance, what + " [" + i + "]");
    }
    private static double[] shot(double[][] local) {
        double[][] m = MALE.place(local);
        JsonArray watch = TRACE.getAsJsonArray("watch");
        java.util.List<double[]> seen = new java.util.ArrayList<>();
        for (var name : watch) if (java.util.Arrays.asList(MALE.names).contains(name.getAsString())) seen.add(m[MALE.bone(name.getAsString())]);
        return seen.stream().flatMapToDouble(java.util.Arrays::stream).toArray();
    }

    @Test
    void fliesLikeThePrototype() {
        long[] seed = {7};
        DoubleSupplier random = () -> (seed[0] = seed[0] * 16807 % 2147483647L) / 2147483647.0;
        // the prototype was slower and its breath shorter
        FlightSim sim = new FlightSim(new FlightSpecies(18, 30, 46, 68, 60, 54, 11, 10.5, 5.2, 80, 6, .0017, .0021, 3.4), random);
        sim.body = new FlightBody();
        sim.p = Vec.of(0, 220, 0);
        Gestures.Layers layers = new Gestures(json("/assets/merlins_inferno/wyvern/solstice_gestures.json"), WyvernSpecies.SOLSTICE.library).new Layers();
        FlightMind mind = new FlightMind(sim, WyvernSpecies.SOLSTICE.library, random, layers::play);
        JsonArray want = TRACE.getAsJsonArray("flight");
        double yaw = 0;
        int step = 0, sample = 0;
        for (var row : TRACE.getAsJsonArray("plan")) {
            JsonArray r = row.getAsJsonArray();
            if (r.size() > 9 && r.get(9).getAsString().equals("bolt")) assertTrue(sim.bolt());
            else if (r.size() > 9) sim.perform(FlightFigure.valueOf(r.get(9).getAsString().toUpperCase(Locale.ROOT)), r.get(10).getAsInt());
            for (int i = 0; i < r.get(0).getAsDouble() * 60; i++) {
                yaw += r.get(1).getAsDouble() / 60;
                sim.step(new FlightInput(yaw, r.get(2).getAsDouble(), r.get(3).getAsInt() > 0, r.get(4).getAsInt() > 0, r.get(5).getAsInt() > 0,
                        r.get(6).getAsInt() > 0, r.get(7).getAsDouble(), r.get(8).getAsDouble(), r.get(4).getAsInt() == 2), 1 / 60.0);
                layers.advance(1 / 60.0);
                mind.tick(1 / 60.0);
                if (++step % 45 != 0) continue;
                JsonObject o = want.get(sample++).getAsJsonObject();
                String at = "at " + step / 60.0 + " s ";
                same(o.getAsJsonArray("p"), sim.p, 1e-5, at + "place");
                same(o.getAsJsonArray("v"), sim.v, 1e-5, at + "speed");
                same(o.getAsJsonArray("q"), sim.q, 1e-6, at + "heading");
                same(o.getAsJsonArray("s"), new double[]{sim.stamina, sim.fatigue, sim.awake, sim.hover, sim.tuck.x, sim.gFelt.x, sim.buffet, sim.phase}, 1e-5, at + "state");
                assertEquals(o.get("now").getAsString(), mind.now() == null ? "" : mind.now(), at);
                if (o.has("m")) same(o.getAsJsonArray("m"), shot(MALE.pose(layers.over(sim.body.pose(), sim.tuck.x))), 2e-3, at + "bones");
            }
        }
        assertEquals(want.size(), sample);
    }

    /** The flame leaves the mouth exactly where it is aimed, from any pose, and no joint of the neck takes it all. */
    @Test
    void neckAimsTheFlame() {
        int head = MALE.bone("head"), jaw = MALE.bone("jaw");
        for (String clip : new String[]{"breath", "breath_sweep", "idle"}) for (double yaw = -1.3; yaw <= 1.3; yaw += .325) for (double pitch : new double[]{-1.1, -.4, 0, .5, .9}) {
            double[][] rest = MALE.clip(clip, .6), bent = rest.clone();
            double[] way = Vec.heading(yaw, pitch);
            MALE.aim(bent, way, 1);
            double[][] m = MALE.place(bent);
            double[] blown = Vec.unit(new double[]{-m[head][2] - m[jaw][2], -m[head][6] - m[jaw][6], -m[head][10] - m[jaw][10]});
            assertTrue(Vec.dot(blown, way) > .9999, clip + " aimed at " + yaw + " " + pitch + " blows " + java.util.Arrays.toString(blown));
            for (String joint : new String[]{"neck_1", "neck_2", "neck_3", "neck_4", "neck_5", "head"}) {
                double[] a = rest[MALE.bone(joint)], b = bent[MALE.bone(joint)];
                double trace = 0;
                for (int i = 0; i < 9; i++) trace += a[i] * b[i];
                assertTrue(Math.toDegrees(Math.acos(Vec.clamp((trace - 1) / 2, -1, 1))) < 34, joint + " is wrung at " + yaw + " " + pitch);
            }
        }
    }

    /** Each foot and hand goes to its own block, lying as it lay, and the body stays where it is. */
    @Test
    void itFindsTheGroundWithEachFoot() {
        for (String clip : new String[]{"idle", "walk", "breath"}) for (int which = 0; which < 4; which++) for (double by : new double[]{-6, -3, 4, 9}) {
            double[][] was = MALE.clip(clip, .3), now = was.clone();
            MALE.hold(now, which, new double[]{0, by, 0});
            for (int i = 0; i < 4; i++) {
                int bone = MALE.bone(WyvernModel.HOLDS[i]);
                double[] a = MALE.joint(was, bone), b = MALE.joint(now, bone);
                for (int c = 0; c < 3; c++) assertEquals(a[c] + (i == which && c == 1 ? by : 0), b[c], .6, clip + " " + WyvernModel.HOLDS[i] + " by " + by + " axis " + c);
            }
            double[] a = MALE.place(was)[MALE.bone(WyvernModel.HOLDS[which])], b = MALE.place(now)[MALE.bone(WyvernModel.HOLDS[which])];
            for (int r : new int[]{0, 1, 2, 4, 5, 6, 8, 9, 10}) assertEquals(a[r], b[r], 1e-6);
        }
        double[][] tail = MALE.clip("idle", 0);
        double low = MALE.joint(tail, MALE.bone("tail_7"))[1];
        MALE.tip(tail, "tail_1", .3);
        assertTrue(MALE.joint(tail, MALE.bone("tail_7"))[1] > low + 8);
    }

    /** On the flat it stands as it always did; on stairs it lies to them, up or down, with every foot on its step. */
    @Test
    void itLiesToTheSlope() {
        double size = 1.3, k = size / 16;
        for (int way = -1; way <= 1; way++) {
            int to = way;
            java.util.function.DoubleBinaryOperator land = (x, z) -> -to * Math.floor((z + 1.2) / 2);
            var ground = new dev.zsskayr.merlins_inferno.client.wyvern.WyvernGround();
            double[][] mats = MALE.place(MALE.clip("idle", 0));
            for (int t = 0; t < 60; t++) {
                ground.tick(true, true, size, 0, land, MALE, mats);
                double[][] L = MALE.clip("idle", 0);
                double[] n = ground.normal(1);
                double c = n[1], s = n[2];
                ground.raise(MALE, L, 1);
                ground.settle(MALE, L, new double[]{1, 0, 0, 0, c, -s, 0, s, c}, size, 1);
                mats = MALE.place(L);
            }
            double[] n = ground.normal(1);
            double slope = n[2] / n[1];
            assertTrue(way == 0 ? Math.abs(slope) < 1e-6 && Math.abs(ground.up(1)) < .02 : slope * way > .3 && slope * way < .6, way + ": " + slope);
            for (String name : WyvernModel.HOLDS) {
                int bone = MALE.bone(name);
                double[] p = WyvernModel.at(mats[bone], MALE.pivot[bone][0], MALE.pivot[bone][1], MALE.pivot[bone][2]);
                double y = ground.up(1) + (n[1] * p[1] - n[2] * (p[2] + 3)) * k, z = (n[2] * p[1] + n[1] * (p[2] + 3)) * k;
                double stands = (name.startsWith("foot") ? 1.9 : 3.5) * k;
                double step = Math.max(land.applyAsDouble(0, z), land.applyAsDouble(0, z - 8 * k));
                assertEquals(step + stands, y, .45, way + " " + name);
            }
        }
    }

    /** Blowing at a walk, the legs step and the neck stays at the fire. */
    @Test
    void itWalksUnderItsFire() {
        double[][] fire = MALE.clip("breath", .3), step = MALE.clip("walk", .5), both = MALE.stepping(fire, step, 1);
        for (String bone : new String[]{"thigh_R", "wing_arm_L", "tail_2", "body"}) assertEquals(step[MALE.bone(bone)], both[MALE.bone(bone)], bone);
        for (String bone : new String[]{"neck_1", "head", "jaw"}) assertEquals(fire[MALE.bone(bone)], both[MALE.bone(bone)], bone);
    }

    /** The fire that throws it hands over to a held one with the mouth open from first to last, in degrees, and without a jump. */
    @Test
    void theFireGoesOnAfterItThrowsIt() {
        WyvernLibrary library = WyvernSpecies.SOLSTICE.library;
        WyvernPose still = new FlightBody().pose();
        for (String fire : library.pool("air_breath")) {
            Gestures.Layers acts = new Gestures(json("/assets/merlins_inferno/wyvern/solstice_gestures.json"), library).new Layers();
            FlightMind mind = new FlightMind(new FlightSim(FlightSpecies.SOLSTICE, () -> .5), library, () -> .5, name -> { });
            mind.play(WyvernTuning.BOLT);
            acts.play(WyvernTuning.BOLT);
            mind.holding = true;
            double jaw = 0;
            for (int i = 1; i < 300; i++) {
                if (i == 66) { // 1.1 s
                    mind.goOn("air_breath");
                    assertTrue(library.pool("air_breath").contains(mind.now()));
                    assertTrue(mind.age() > WyvernSpecies.SOLSTICE.draws());
                    acts.goOn(fire);
                }
                acts.advance(1 / 60.0);
                if (i % 3 == 0) mind.tick(.05);
                double now = acts.over(still, 0).jaw;
                if (i > 24) assertTrue(now > 20 && Math.abs(now - jaw) < 4, fire + " at " + i / 60.0 + " s: " + jaw + " to " + now);
                jaw = now;
            }
            assertEquals(fire, acts.current());
            assertTrue(mind.now() != null && !mind.now().equals(WyvernTuning.BOLT));
        }
    }

    /** Held, a breath goes round without a jump; let go, it is over. */
    @Test
    void aBreathLastsWhileItIsHeld() {
        WyvernLibrary library = WyvernSpecies.SOLSTICE.library;
        for (String fire : library.pool("air_breath")) {
            assertTrue(library.gesture(fire).held(), fire);
            FlightMind mind = new FlightMind(new FlightSim(FlightSpecies.SOLSTICE, () -> .5), library, () -> .5, name -> { });
            mind.play(fire);
            mind.holding = true;
            for (int i = 0; i < 400; i++) {
                mind.tick(.05);
                assertEquals(fire, mind.now());
                assertTrue(i < 8 || mind.age() >= library.gesture(fire).from() - 1e-6 && mind.age() <= library.gesture(fire).seconds());
            }
            mind.holding = false;
            mind.tick(.05);
            assertEquals(null, mind.now());
        }
    }

    @Test
    void clipsPoseTheSameBones() {
        for (var e : TRACE.getAsJsonArray("clips")) {
            JsonObject c = e.getAsJsonObject();
            String name = c.get("n").getAsString();
            same(c.getAsJsonArray("m"), shot(MALE.clip(name, c.get("t").getAsDouble())), 2e-3, name);
        }
        same(TRACE.getAsJsonArray("blend"), shot(WyvernModel.blend(MALE.clip("idle", 1), MALE.clip("roar", 1), .4)), 2e-3, "blend");
    }

    /** At twenty states a second, drawn between ticks, the body must stay where the finely stepped one is. */
    @Test
    void bodyFollowsStatesSentOnceATick() {
        FlightSim sim = new FlightSim(FlightSpecies.SOLSTICE, () -> .5);
        sim.p = Vec.of(0, 200, 0);
        FlightBody drawn = new FlightBody();
        FlightState last = sim.state();
        double worst = 0, before = 0;
        for (int tick = 0; tick < 400; tick++) {
            double yaw = tick < 100 ? 0 : (tick - 100) * .04;
            sim.step(new FlightInput(yaw, tick > 250 ? -1 : 0, true, false, tick > 60, tick > 250, 0, 0), .05);
            FlightState now = sim.state();
            for (int f = 1; f <= 6; f++) {
                FlightState s = FlightState.between(last, now, f / 6.0);
                drawn.step(.05 / 6, FlightBody.Moment.of(s, sim.wind), sim.k, sim.wind);
                double flap = drawn.pose().wing[0][0];
                if (tick > 20) worst = Math.max(worst, Math.abs(flap - before));
                before = flap;
            }
            last = now;
        }
        assertTrue(worst < 6, "the wing jumped " + worst + " degrees in one frame");
        assertTrue(sim.supersonic || sim.speed > 45, "a full dive must come near the barrier: " + sim.speed);
    }

    @Test
    void everyAnswerExistsInBothBodies() {
        WyvernModel female = new WyvernModel(open("/assets/merlins_inferno/wyvern/solstice_female.json"));
        WyvernLibrary library = WyvernSpecies.SOLSTICE.library;
        for (int i = 0; i < library.clips(); i++) {
            String name = library.clip(i).name();
            assertTrue(MALE.has(name) && female.has(name), name);
        }
        for (String pool : library.pools()) for (String name : library.pool(pool)) {
            if (pool.startsWith("air")) library.gesture(name);
            else library.clip(name);
        }
        assertEquals("land_tired", library.pick("land", .9, java.util.Set.of("spent")));
        for (String face : new String[]{"tame", "wild", "calm", "anger", "closed"}) MALE.expression(face);
    }
}
