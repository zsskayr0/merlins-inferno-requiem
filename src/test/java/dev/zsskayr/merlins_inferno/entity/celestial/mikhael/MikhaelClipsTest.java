package dev.zsskayr.merlins_inferno.entity.celestial.mikhael;

import java.io.IOException;
import java.io.Reader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.client.combat.clip.ClipSet;
import dev.zsskayr.merlins_inferno.client.combat.clip.Poses;
import dev.zsskayr.merlins_inferno.client.combat.clip.Skeleton;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Link;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef.Flag;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.SocketTrack;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Volume;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Window;

import static dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelMoves.*;
import static org.junit.jupiter.api.Assertions.*;

/**
 * The animation file held to the move table, without a client: every clip a move names exists, lasts exactly as long as
 * the move needs it, loops only where it should and says its events on the ticks the server acts on; and the drawn body
 * is where the damage is - the fists on their socket tracks, the palm at the cone's origin, the wings inside their arc.
 */
class MikhaelClipsTest {
    static final Path ASSETS = Path.of("src/main/resources/assets/merlins_inferno");
    static Skeleton skeleton;
    static ClipSet clips;
    static float[] pose;

    @BeforeAll
    static void load() throws IOException {
        try (Reader geo = Files.newBufferedReader(ASSETS.resolve("geo/mikhael.geo.json"), StandardCharsets.UTF_8)) {
            skeleton = Skeleton.read(geo);
        }
        try (Reader animation = Files.newBufferedReader(ASSETS.resolve("animations/mikhael.animation.json"), StandardCharsets.UTF_8)) {
            clips = ClipSet.read(animation, MikhaelClips.PREFIX, skeleton);
        }
        pose = skeleton.newPose();
    }

    /** Where {@code bone} is at {@code tick} of {@code clip}: to the body's right, up from its feet, ahead of it. */
    static Vec3 at(String clip, float tick, String bone) {
        ClipSet.Clip c = clips.get(clip);
        assertNotNull(c, "No clip " + clip);
        ClipSet.pose(c, tick, pose);
        skeleton.pose(pose);
        int index = skeleton.index(bone);
        assertTrue(index >= 0, "No bone " + bone);
        Vector3f p = skeleton.point(index);
        return new Vec3(p.x, p.y, p.z);
    }

    @Test
    void theSkeletonMeasuresWhatTheStudioMeasured() {
        // Three of the animator's own measurements (wing tips at the first tick of the sweep), taken in Blockbench.
        assertNear(new Vec3(3.7962, 1.7647, -.5523), at("wing_reprisal", 13, "wing_tip_upper_R"), .01, "upper right tip");
        assertNear(new Vec3(.6193, 1.0334, -3.2814), at("wing_reprisal", 13, "wing_tip_lower_R"), .01, "lower right tip");
        assertNear(new Vec3(-.8962, 1.7647, -3.2020), at("wing_reprisal", 13, "wing_tip_upper_L"), .01, "upper left tip");
        // And at rest the model is the one the handoff measured.
        java.util.Arrays.fill(pose, 0);
        skeleton.pose(pose);
        Vector3f shoulder = skeleton.point(skeleton.index("upper_arm_R"));
        assertEquals(.89, shoulder.x, .01);
        assertEquals(3.5, shoulder.y, .01);
    }

    static void assertNear(Vec3 expected, Vec3 actual, double tolerance, String what) {
        assertTrue(expected.distanceTo(actual) <= tolerance, what + ": expected " + expected + " but was " + actual + " (" + expected.distanceTo(actual) + ")");
    }

    @Test
    void everyClipFitsTheModel() {
        for (String name : clips.names()) assertEquals(java.util.Set.of(), clips.get(name).strays, name + " keys bones the model does not have");
        for (String locator : List.of("strike_R", "strike_L", "palm_R", "palm_L", "sole_R", "sole_L", "gracious_halo", "balance", "head", "neck",
                "wing_tip_upper_R", "wing_tip_upper_L", "wing_tip_lower_R", "wing_tip_lower_L")) {
            assertTrue(skeleton.index(locator) >= 0, "The effects need " + locator);
        }
        for (String name : clips.names()) {
            ClipSet.Clip clip = clips.get(name);
            assertFalse(clip.keys(skeleton.index("root")) && moved(name, "root"), name + " moves the root: the server owns where he is");
        }
    }

    private static boolean moved(String clip, String bone) {
        ClipSet.Clip c = clips.get(clip);
        int at = skeleton.index(bone) * Skeleton.CHANNELS;
        for (float t = 0; t <= c.ticks; t++) {
            ClipSet.pose(c, t, pose);
            for (int i = 0; i < Skeleton.CHANNELS; i++) if (Math.abs(pose[at + i]) > 1e-3) return true;
        }
        return false;
    }

    @Test
    void everyMoveHasItsClipsCutToItsTicks() {
        // How long each clip is needed for, by every move that plays it; the clip is as long as its longest use.
        Map<String, Integer> longest = new HashMap<>();
        Map<String, Boolean> loops = new HashMap<>();
        for (MoveDef move : SET.all()) {
            for (int side : move.is(Flag.SIDED) ? new int[] {-1, 1} : new int[] {1}) {
                for (int i = 0; i < move.clips.size(); i++) {
                    MoveDef.Clip part = move.clips.get(i);
                    String name = part.resolved(side);
                    int until = i + 1 < move.clips.size() ? move.clips.get(i + 1).from() : move.end;
                    longest.merge(name, until - part.from() - part.holdTicks(), Math::max);
                    assertTrue(loops.merge(name, part.loop(), (a, b) -> a) == part.loop(), name + " is used both as a loop and as a one-shot");
                }
            }
        }
        // The breaker's two hands are two moves of different lengths sharing one sided name.
        longest.put("judgment_breaker_r", SET.get(BREAKER).end);
        longest.put("judgment_breaker_l", SET.get(BREAKER_2).end);
        List<String> problems = new ArrayList<>();
        for (Map.Entry<String, Integer> need : longest.entrySet()) {
            ClipSet.Clip clip = clips.get(need.getKey());
            if (clip == null) {
                problems.add("missing " + need.getKey());
                continue;
            }
            if (clip.loop != loops.get(need.getKey())) problems.add(need.getKey() + (clip.loop ? " loops" : " does not loop"));
            if (!clip.loop && Math.round(clip.ticks) != need.getValue()) problems.add(need.getKey() + " lasts " + clip.ticks + ", the move needs " + need.getValue());
        }
        assertEquals(List.of(), problems);
        assertEquals(MikhaelTuning.DEATH_TICKS, Math.round(clips.get("death").ticks));
        assertEquals(6, Math.round(clips.get("execution_dash_loop").ticks), "The charge's stride");
    }

    @Test
    void theClipsSayWhatTheServerDoes() {
        List<String> problems = new ArrayList<>();
        for (MoveDef move : SET.all()) {
            int side = move.name.equals(BREAKER_2) ? -1 : 1;
            for (int i = 0; i < move.windows.size(); i++) {
                Window window = move.windows.get(i);
                // A blow that is sustained hurts again and again through windows laid end to end: one blow to the eye.
                Window before = i > 0 ? move.windows.get(i - 1) : null, after = i + 1 < move.windows.size() ? move.windows.get(i + 1) : null;
                boolean goesOn = before != null && before.volume().equals(window.volume()) && before.to() + 1 == window.from();
                boolean willGoOn = after != null && after.volume().equals(window.volume()) && window.to() + 1 == after.from();
                MoveDef.Clip opens = move.clipAt(window.from()), closes = move.clipAt(window.to());
                ClipSet.Clip first = clips.get(opens.resolved(side)), last = clips.get(closes.resolved(side));
                if (!goesOn && !first.says("hit_start", window.from() - opens.from())) problems.add(move.name + ": no hit_start at " + window.from());
                // A charge's loop is cut wherever it ends; what follows it says the hit is over.
                if (!willGoOn && !last.loop && !last.says("hit_end", window.to() - closes.from())) problems.add(move.name + ": no hit_end at " + window.to());
            }
            if (!move.windows.isEmpty() && move.lock > 0) {
                MoveDef.Clip locks = move.clipAt(move.lock);
                if (!clips.get(locks.resolved(side)).says("lock", move.lock - locks.from())) problems.add(move.name + ": no lock at " + move.lock);
            }
            int open = Integer.MAX_VALUE, close = -1;
            for (Link link : move.links) {
                if (link.structural()) continue;
                open = Math.min(open, link.from());
                close = Math.max(close, link.to());
            }
            if (close >= 0) {
                MoveDef.Clip part = move.clipAt(open);
                ClipSet.Clip clip = clips.get(part.resolved(side));
                if (!clip.says("link_open", open - part.from()) || !clip.says("link_close", close - part.from())) {
                    problems.add(move.name + ": link window " + open + "-" + close + " is not marked");
                }
            }
        }
        assertEquals(List.of(), problems);
        MikhaelClips.GROUND_TICK.forEach((clip, tick) -> assertTrue(clips.get(clip).says("ground", tick), clip + " assumes the ground at " + tick));
        for (int mark : SET.get(VERDICT_COLUMNS).markTicks) assertTrue(clips.get(VERDICT_COLUMNS).says("halo_flare", mark), "A gesture for the column marked at " + mark);
    }

    @Test
    void theFistsAreWhereTheDamageIs() {
        // Each fist's centre against the socket the server sweeps, on every tick of the sweep.
        check(ONSLAUGHT_1, ONSLAUGHT_1, 1, "strike_R");
        check(ONSLAUGHT_2, ONSLAUGHT_2, 1, "strike_L");
        check(ONSLAUGHT_2_DELAYED, ONSLAUGHT_2_DELAYED, 1, "strike_L");
        check(HAMMER, HAMMER, 1, "strike_R", "strike_L");
        check(BREAKER, "judgment_breaker_r", 1, "strike_R");
        check(BREAKER_2, "judgment_breaker_l", -1, "strike_L");
    }

    private static void check(String moveName, String clip, int side, String... fists) {
        MoveDef move = SET.get(moveName);
        Window window = move.windows.get(0);
        SocketTrack track = ((Volume.Sweep) window.volume()).track();
        if (side < 0) track = track.mirrored();
        double radius = ((Volume.Sweep) window.volume()).radius();
        for (int t = window.from() - 1; t <= window.to(); t++) {
            Vec3 drawn = Vec3.ZERO;
            for (String fist : fists) drawn = drawn.add(at(clip, t, fist));
            drawn = drawn.scale(1.0 / fists.length);
            double off = drawn.distanceTo(track.at(t));
            assertTrue(off <= .45, clip + " at " + t + ": the fist is " + off + " from its socket (" + drawn + " vs " + track.at(t) + ")");
            assertTrue(off <= radius * .5, "and well inside the sphere that hurts");
        }
    }

    @Test
    void thePalmIsWhereTheConeBegins() {
        for (String name : List.of(REBUKE, REBUKE_AIR, VERDICT_REBUKE)) {
            MoveDef move = SET.get(name);
            Window window = move.windows.get(0);
            Volume.Cone cone = (Volume.Cone) window.volume();
            Vec3 palm = at(move.clips.get(0).name(), window.from(), "palm_R");
            assertNear(new Vec3(0, cone.originUp(), cone.originForward()), palm, .1, name + "'s palm");
        }
    }

    @Test
    void theWingsSweepLowAndLeaveTheFrontFree() {
        for (String name : List.of(REPRISAL, REPRISAL_FAST)) {
            Window window = SET.get(name).windows.get(0);
            Volume.Arc arc = (Volume.Arc) window.volume();
            double farthest = 0;
            for (int t = window.from(); t <= window.to(); t++) {
                for (String tip : List.of("wing_tip_upper_R", "wing_tip_upper_L", "wing_tip_lower_R", "wing_tip_lower_L")) {
                    Vec3 p = at(name, t, tip);
                    double reach = Math.hypot(p.x, p.z);
                    farthest = Math.max(farthest, reach);
                    assertTrue(reach <= arc.radius(), name + " at " + t + ": " + tip + " is drawn past what hurts (" + reach + ")");
                    assertTrue(p.y >= .4 && p.y <= 2.2, name + " at " + t + ": " + tip + " sweeps at " + p.y + ", not at a player's height");
                    double bearing = Math.abs(Math.toDegrees(Math.atan2(p.x, p.z)));
                    assertTrue(bearing >= REPRISAL_BLIND_HALF, name + " at " + t + ": " + tip + " crosses the safe wedge in front (" + bearing + ")");
                }
            }
            // What hurts beyond the feathers is the gust, and it is short.
            assertTrue(arc.radius() - farthest <= 1.0, name + " hurts " + (arc.radius() - farthest) + " past its wings");
        }
    }

    @Test
    void theBackhandIsAnArmsLength() {
        Window window = SET.get(BACKHAND).windows.get(0);
        double radius = ((Volume.Arc) window.volume()).radius();
        for (String[] hand : new String[][] {{"onslaught_3_backhand_r", "strike_R"}, {"onslaught_3_backhand_l", "strike_L"}}) {
            double sign = hand[1].endsWith("_R") ? 1 : -1, farthest = 0;
            for (int t = window.from(); t <= window.to(); t++) {
                Vec3 fist = at(hand[0], t, hand[1]);
                farthest = Math.max(farthest, Math.hypot(fist.x, fist.z));
            }
            assertTrue(at(hand[0], window.from() + 1, hand[1]).x * sign > .5, hand[0] + " swings to its own side");
            assertTrue(farthest <= radius, hand[0] + " is drawn past what hurts (" + farthest + ")");
            assertTrue(radius - farthest <= 1.3, hand[0] + " hurts " + (radius - farthest) + " past the fist");
        }
    }

    @Test
    void aHeldClipStandsStillAndThenGoesOn() {
        // What a move does with a clip made for something shorter: stop it on one pose, then let it run out.
        MoveDef.Clip held = new MoveDef.Clip(0, REBUKE, false, 23, 36);
        assertEquals(10, held.local(10));
        assertEquals(23, held.local(23));
        assertEquals(23, held.local(40));
        assertEquals(23, held.local(59));
        assertEquals(24, held.local(60));
        assertEquals(clips.get(REBUKE).ticks, held.local(86));
    }

    @Test
    void theRayLeavesFromHisPalmForAsLongAsItLasts() {
        MoveDef move = SET.get(BEAM);
        Volume.Beam ray = (Volume.Beam) move.windows.get(0).volume();
        Vec3 origin = new Vec3(0, ray.originUp(), ray.originForward());
        for (int tick = move.windows.get(0).from(); tick <= move.windows.get(move.windows.size() - 1).to(); tick++) {
            assertNear(origin, at(BEAM, tick, "palm_R"), .1, "the ray's palm at " + tick);
        }
        assertNear(origin, at(BEAM, move.lock, "palm_R"), .1, "and the hand is already out when the line is drawn");
    }

    @Test
    void conjuredLightIsThrownOnTheBeatAndNeverHiddenByAWing() {
        for (String name : List.of(VOLLEY, VOLLEY_AIR)) {
            ClipSet.Clip clip = clips.get(name);
            assertTrue(clip.says("lock", SET.get(name).lock), name + " says when the blades stop turning");
            for (int wave : VOLLEY_WAVES) assertTrue(clip.says("whoosh", wave), name + " throws at " + wave);
            // The fan's lowest blades hang 5 blocks up, beyond the wing tips: the wings stay under them.
            for (int tick = 2; tick <= 54; tick++) {
                for (String tip : List.of("wing_tip_upper_R", "wing_tip_upper_L", "wing_tip_lower_R", "wing_tip_lower_L")) {
                    assertTrue(at(name, tick, tip).y < 5, name + ": " + tip + " covers the fan at " + tick);
                }
            }
        }
        assertTrue(clips.get(ORBS).says("lock", ORBS_LOOSED) && clips.get(ORBS).says("whoosh", ORBS_LOOSED), "the lights are let go on the beat");
    }

    @Test
    void theHeadTurnsTheWayTheEntityLooks() {
        int head = skeleton.index("head");
        java.util.Arrays.fill(pose, 0);
        skeleton.pose(pose);
        Vector3f ahead = skeleton.forward(head);
        assertEquals(1, ahead.z, .05, "At rest he looks straight ahead");
        Poses.look(pose, head, 40, 0);
        skeleton.pose(pose);
        assertTrue(skeleton.forward(head).x > .5, "A positive yaw is to his right, as an entity's is");
        java.util.Arrays.fill(pose, 0);
        Poses.look(pose, head, 0, 30);
        skeleton.pose(pose);
        assertTrue(skeleton.forward(head).y < -.4, "A positive pitch is downwards, as an entity's is");
    }

    @Test
    void aFadeGoesTheShortWayRoundAndAFlinchIsOnlyAdded() {
        float[] from = skeleton.newPose(), to = skeleton.newPose(), out = skeleton.newPose();
        from[0] = 170;
        to[0] = -170;
        from[3] = 2;
        to[3] = 6;
        Poses.blend(from, to, .5f, out);
        assertEquals(180, Math.abs(out[0]), 1e-3, "An angle crosses the half turn, it does not unwind through zero");
        assertEquals(4, out[3], 1e-6);
        Poses.blend(from, to, 1, out);
        assertArrayEquals(to, out);
        assertEquals(0, Poses.ease(0));
        assertEquals(1, Poses.ease(1));
        assertEquals(.5f, Poses.ease(.5f), 1e-6);

        ClipSet.Clip walk = clips.get("walk"), flinch = clips.get("flinch_ground");
        ClipSet.pose(walk, 5, pose);
        float[] before = pose.clone(), scratch = skeleton.newPose();
        Poses.add(flinch, 2, 1, pose, scratch);
        int head = skeleton.index("head") * Skeleton.CHANNELS, thigh = skeleton.index("thigh_R") * Skeleton.CHANNELS;
        assertNotEquals(before[head], pose[head], "The flinch shows on the head");
        assertEquals(before[thigh], pose[thigh], "and leaves the stride alone");
        Poses.add(flinch, flinch.ticks, 1, before.clone(), scratch);
        for (float value : scratch) assertEquals(0, value, 1e-4, "A flinch ends where it began");
    }

    @Test
    void aLoopWrapsAndAOneShotHolds() {
        ClipSet.Clip walk = clips.get("walk"), hit = clips.get("onslaught_1");
        assertEquals(walk.local(3), walk.local(3 + walk.ticks * 4), 1e-3);
        assertEquals(hit.ticks, hit.local(hit.ticks + 50));
        assertEquals(0, hit.local(-3));
        float[] a = skeleton.newPose(), b = skeleton.newPose();
        ClipSet.pose(walk, 0, a);
        ClipSet.pose(walk, walk.ticks - .001f, b);
        for (int i = 0; i < a.length; i++) assertEquals(a[i], b[i], .5, "The stride closes on itself at " + skeleton.name(i / Skeleton.CHANNELS));
        // Between two keyed ticks the pose is between the two.
        int fist = skeleton.index("upper_arm_R") * Skeleton.CHANNELS;
        float[] c = skeleton.newPose();
        ClipSet.pose(hit, 13, a);
        ClipSet.pose(hit, 14, b);
        ClipSet.pose(hit, 13.5f, c);
        assertEquals((a[fist] + b[fist]) / 2, c[fist], 1e-3);
    }

    @Test
    void heHasAClipForEveryWayOfCarryingHimself() {
        double[] speeds = {0, 2, 4.2, 5, 6.5};
        for (boolean air : new boolean[] {false, true}) {
            for (boolean fighting : new boolean[] {false, true}) {
                for (double forward : new double[] {-3, 0, 2, 4.2, 5, 6.5}) {
                    for (double right : new double[] {-4, 0, 4}) {
                        for (double up : new double[] {-3, 0, 3}) {
                            for (double turn : new double[] {-6, 0, 6}) {
                                MikhaelClips.Gait gait = MikhaelClips.locomotion(air, fighting, forward, right, up, turn);
                                ClipSet.Clip clip = clips.get(gait.clip());
                                assertNotNull(clip, "No clip " + gait.clip());
                                assertTrue(clip.loop, gait.clip() + " must loop");
                            }
                        }
                    }
                }
            }
        }
        assertEquals("walk", MikhaelClips.locomotion(false, true, 4, 0, 0, 0).clip());
        assertEquals("sprint", MikhaelClips.locomotion(false, true, 6.3, 0, 0, 0).clip());
        assertEquals("combat_idle", MikhaelClips.locomotion(false, true, 0, 0, 0, 0).clip());
        assertEquals("turn_right", MikhaelClips.locomotion(false, true, 0, 0, 0, 6).clip());
        assertEquals("fly_forward", MikhaelClips.locomotion(true, true, 6, 0, 0, 0).clip());
        assertEquals(1, new MikhaelClips.Gait("walk", 4).tempo(4), 1e-9, "At the authored pace the stride plays as authored");
        for (String name : List.of("flinch_ground", "flinch_air", "death")) assertNotNull(clips.get(name), name);
        assertTrue(speeds.length > 0);
    }
}
