package dev.zsskayr.merlins_inferno.entity.krandal;

import static dev.zsskayr.merlins_inferno.entity.krandal.KrandalClip.*;
import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Medium;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalMotion.Frame;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.EnumSet;
import java.util.Set;
import java.util.regex.Pattern;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

/** The 87 clips of Motion 01: each one is in the files as approved, and each one has something that plays it. */
class KrandalMotionTest {
    private final KrandalMotion motion = new KrandalMotion();
    private final Set<KrandalClip> seen = EnumSet.noneOf(KrandalClip.class);
    private int action;

    private void run(int ticks, Medium medium, double pace, double lift, float turned, double climb, KrandalMood mood, boolean heat) {
        for (int i = 0; i < ticks; i++) {
            motion.tick(new Frame(medium, pace, lift, turned, climb, mood, false, action, heat, 7));
            seen.add(motion.clip());
        }
    }
    private void land(int ticks, double pace) { run(ticks, Medium.LAND, pace, 0, 0, 0, KrandalMood.NEUTRAL, false); }
    private void lava(int ticks, Medium medium, double pace, double lift, float turned) {
        run(ticks, medium, pace, lift, turned, 0, KrandalMood.NEUTRAL, false);
    }
    private void name(KrandalClip clip) { action = (action >> 8) + 1 << 8 | clip.ordinal() + 1; }

    private static JsonObject animations(String file) throws IOException {
        try (var in = KrandalMotionTest.class.getResourceAsStream("/assets/merlins_inferno/animations/" + file + ".animation.json")) {
            assertNotNull(in);
            return JsonParser.parseReader(new InputStreamReader(in, StandardCharsets.UTF_8)).getAsJsonObject().getAsJsonObject("animations");
        }
    }

    @Test void theAnimationFileHoldsExactlyTheEightySevenClipsAtTheirLengths() throws IOException {
        JsonObject animations = animations("krandal");
        assertEquals(87, animations.size());
        for (KrandalClip clip : KrandalClip.values()) {
            if (clip.group == Group.YOUNG || clip.group == Group.FALLEN) continue;
            assertTrue(clip.ordinal() < 87, "the first keep their numbers: " + clip);
            JsonObject a = animations.getAsJsonObject(clip.animation());
            assertNotNull(a, clip.id());
            assertEquals(a.get("animation_length").getAsDouble() * 20, clip.ticks, .51, clip.id());
            var loop = a.get("loop");
            switch (clip.mode) {
                case LOOP -> assertTrue(loop.getAsBoolean(), clip.id());
                case HOLD -> assertEquals("hold_on_last_frame", loop.getAsString(), clip.id());
                case ONCE -> assertTrue(loop == null || "false".equals(loop.getAsString()), clip.id());
            }
            assertTrue(clip.cue < clip.ticks, clip.id());
        }
    }

    @Test void theYoungOnesClipsAreThereToo() throws IOException {
        JsonObject animations = animations("krandal_young");
        int young = 0;
        for (KrandalClip clip : KrandalClip.values()) if (clip.group == Group.YOUNG) {
            young++;
            double ticks = animations.getAsJsonObject(clip.animation()).get("animation_length").getAsDouble() * 20;
            if (clip == HATCH_CHASE || clip == TAD_CHASE) assertTrue(clip.ticks > ticks * 2, "round and round");
            else assertEquals(ticks, clip.ticks, .51, clip.id());
        }
        assertEquals(27, young);
        assertEquals(27, animations.size());
    }

    /** From the egg to the grown one: everything made for a young one is played by one, and nothing of it by a grown one. */
    @Test void eachAgeHasItsWays() {
        Set<KrandalClip> done = EnumSet.noneOf(KrandalClip.class);
        for (double day : new double[]{1, 7, 9, 13, 20, 32, 60}) {
            KrandalMotion m = new KrandalMotion();
            double size = KrandalAge.scale(Math.round(day * KrandalAge.DAY), false), going = KrandalAge.pace(size);
            m.age(day, false, size);
            Set<KrandalClip> here = EnumSet.noneOf(KrandalClip.class);
            int serial = 0;
            for (int round = 0; round < 120; round++) {
                serial++;
                boolean lava = round % 2 == 0;
                Medium at = lava ? Medium.DEEP : Medium.LAND;
                KrandalClip named = new KrandalClip[]{ROAR, SURVEY, DEATH_ROLL_LEFT, BITE}[round / 2 % 4];
                int action = serial << 8 | named.ordinal() + 1;
                for (int i = 0; i < 700; i++) {
                    double pace = i < 400 ? 0 : i < 500 ? lava ? KrandalTuning.SWIM : round % 4 == 1 ? KrandalTuning.CREEP : KrandalTuning.WALK : i < 600 ? lava ? KrandalTuning.SWIM_FAST : KrandalTuning.LAND_SPRINT : 0;
                    m.tick(new Frame(at, pace * going, 0, 0, 0, round % 5 == 4 ? KrandalMood.REST : KrandalMood.NEUTRAL, false, i > 640 ? action : (serial - 1) << 8, false, 3));
                    here.add(m.clip());
                    assertTrue(Math.abs(m.spin(1) - m.spin(0)) < 100 && m.shut(1, true) >= 0 && m.shut(1, true) <= 1);
                }
            }
            if (day < 8) assertTrue(here.stream().noneMatch(c -> c.id().startsWith("hatch_") && !Set.of(HATCH_SWIM, HATCH_ROLL).contains(c) || c == WALK || c == SPRINT), here.toString());
            if (day > 35) assertTrue(here.stream().noneMatch(c -> c.group == Group.YOUNG), here.toString());
            done.addAll(here);
        }
        Set<KrandalClip> missing = EnumSet.noneOf(KrandalClip.class);
        for (KrandalClip clip : KrandalClip.values()) if (clip.group == Group.YOUNG && !done.contains(clip)) missing.add(clip);
        assertEquals(Set.of(), missing);
    }

    @Test void theModelAndTheThreeCoatsAreThere() throws IOException {
        try (var in = getClass().getResourceAsStream("/assets/merlins_inferno/geo/krandal.geo.json")) {
            assertNotNull(in);
            String geo = new String(in.readAllBytes(), StandardCharsets.UTF_8);
            for (String bone : new String[]{"root", "body", "mount_anchor"}) assertTrue(geo.contains("\"" + bone + "\""), bone);
        }
        int width = -1, height = -1;
        for (KrandalVariant variant : KrandalVariant.values()) {
            var coat = getClass().getResource("/assets/merlins_inferno/textures/entity/krandal/" + variant.id() + ".png");
            assertNotNull(coat, variant.id());
            var image = ImageIO.read(coat);
            if (width < 0) {
                width = image.getWidth();
                height = image.getHeight();
            }
            assertEquals(width, image.getWidth());
            assertEquals(height, image.getHeight());
            for (String piece : new String[]{"banner", "ribbon"})
                assertNotNull(getClass().getResource("/assets/merlins_inferno/textures/gui/mount_hud/" + piece + "/krandal/" + variant.id() + ".png"));
            assertEquals(variant, KrandalVariant.fromId(variant.id()));
        }
        assertEquals(3, KrandalVariant.values().length);
        assertNotNull(getClass().getResource("/assets/merlins_inferno/textures/gui/mount_hud/symbol/krandal.png"));
        assertNotNull(getClass().getResource("/assets/merlins_inferno/textures/gui/mount_hud/symbol/charge/krandal.png"));
    }

    @Test void movementAloneReachesEveryLandLavaAndCrossingClip() {
        // On land: the watch and its habits, the gaits, their passages, turns and steps.
        run(1500, Medium.LAND, 0, 0, 0, 0, KrandalMood.NEUTRAL, false);
        run(1500, Medium.LAND, 0, 0, 0, 0, KrandalMood.NEUTRAL, true);
        land(60, .03);
        land(60, .075);
        land(40, .23);
        land(40, .075);
        land(60, 0);
        land(30, .23);
        land(40, 0);
        land(30, -.04);
        land(10, 0);
        run(30, Medium.LAND, 0, 0, -3, 0, KrandalMood.NEUTRAL, false);
        run(30, Medium.LAND, 0, 0, 3, 0, KrandalMood.NEUTRAL, false);
        run(40, Medium.LAND, .075, 0, 0, .2, KrandalMood.NEUTRAL, false);
        run(40, Medium.LAND, .075, 0, 0, -.2, KrandalMood.NEUTRAL, false);
        land(40, 0);
        // Its moods (the entity plays the way in and out of each as an action).
        for (KrandalMood mood : KrandalMood.values()) run(20, Medium.LAND, 0, 0, 0, 0, mood, false);
        land(80, 0);
        // Into the lava and about in it.
        land(30, .075);
        lava(60, Medium.SURFACE, .1, 0, 0);
        lava(120, Medium.SURFACE, 0, 0, 0);
        lava(40, Medium.SURFACE, 1.0, 0, 0);
        lava(40, Medium.SURFACE, 2.05, 0, 0);
        lava(40, Medium.SURFACE, 1.0, 0, 0);
        lava(30, Medium.SURFACE, 1.0, 0, -5);
        lava(30, Medium.SURFACE, 1.0, 0, 5);
        lava(30, Medium.SURFACE, 2.05, 0, -9);
        lava(30, Medium.SURFACE, 2.05, 0, 9);
        lava(40, Medium.SURFACE, 2.05, 0, 0);
        for (int i = 1; i <= 3; i++) lava(1, Medium.SURFACE, 2.05 - .06 * i, 0, 0); // hauled up short
        lava(30, Medium.SURFACE, 1.65, 0, 0);
        lava(40, Medium.SURFACE, .3, 0, 0);
        lava(60, Medium.SURFACE, .1, 0, 0);
        lava(40, Medium.SURFACE, 1.0, 0, 0);
        for (int i = 1; i <= 12; i++) lava(1, Medium.SURFACE, 1.0 - .005 * i, 0, 0); // let go to glide
        lava(40, Medium.SURFACE, .94, 0, 0);
        // Down, along the bottom, up again.
        // The set pieces of going under, coming up and tipping over belong to a slow animal.
        lava(30, Medium.SURFACE, .3, 0, 0);
        lava(40, Medium.DEEP, .3, -.3, 0);
        lava(40, Medium.DEEP, .1, -.34, 0);
        lava(40, Medium.DEEP, 1.0, 0, 0);
        lava(40, Medium.DEEP, .1, .3, 0);
        lava(40, Medium.DEEP, .3, 0, 0);
        lava(40, Medium.DEEP, .3, -.3, 0);
        lava(40, Medium.DEEP, .3, 0, 0);
        lava(40, Medium.SURFACE, .3, .2, 0);
        lava(60, Medium.SURFACE, 0, 0, 0);
        lava(60, Medium.DEEP, 0, 0, 0);
        lava(120, Medium.DEEP, 0, 0, 0);
        lava(60, Medium.SURFACE, 0, 0, 0);
        // Out over the bank.
        lava(20, Medium.SURFACE, .1, 0, 0);
        land(80, .075);
        Set<KrandalClip> expected = EnumSet.noneOf(KrandalClip.class);
        for (KrandalClip clip : KrandalClip.values())
            if (clip.group == Group.LAND || clip.group == Group.LAVA || clip.group == Group.CROSSING) expected.add(clip);
        // Played by the server on the moment itself, not read off the movement.
        expected.removeAll(EnumSet.of(LIE_DOWN, RISE, UNDERWATER_BURST, SNAP_TURN_LEFT, SNAP_TURN_RIGHT, BREACH));
        expected.removeAll(seen);
        assertEquals(Set.of(), expected);
        assertTrue(seen.containsAll(EnumSet.of(ALERT, THREAT, BELLY_REST, REST_WATCH, TAMED_IDLE)));
    }

    @Test void anActionPlaysOutOverTheMovementAndAFullTurnIsNeverBlendedAway() {
        land(20, 0);
        for (KrandalClip clip : new KrandalClip[]{BITE, TAIL_SPIN, DEATH_ROLL_LEFT, DEATH_ROLL_RIGHT, HURT_HEAVY_LEFT, FEED, ROAR}) {
            name(clip);
            land(1, 0);
            assertEquals(clip, motion.clip());
            assertTrue(motion.acting());
            // Moving under it does not cut it short.
            land(clip.ticks - 2, .075);
            assertEquals(clip, motion.clip(), clip.id());
            land(3, 0);
            assertNotEquals(clip, motion.clip(), clip.id());
            if (KrandalMotion.fullTurn(clip)) assertEquals(0, motion.blend(), clip.id());
            else assertTrue(motion.blend() > 0, clip.id());
            land(40, 0);
        }
        // The same blow twice starts over.
        name(BITE);
        land(1, 0);
        int first = motion.serial();
        name(BITE);
        land(1, 0);
        assertTrue(motion.serial() > first);
    }

    @Test void itDiesByTheClipOfWhereItIs() {
        KrandalMotion onLand = new KrandalMotion(), inLava = new KrandalMotion();
        onLand.tick(new Frame(Medium.LAND, 0, 0, 0, 0, KrandalMood.NEUTRAL, true, 0, false, 0));
        inLava.tick(new Frame(Medium.DEEP, 0, 0, 0, 0, KrandalMood.NEUTRAL, true, 0, false, 0));
        assertEquals(DEATH_LAND, onLand.clip());
        assertEquals(DEATH_DEEP, inLava.clip());
        // And stays there.
        onLand.tick(new Frame(Medium.LAND, .2, 0, 0, 0, KrandalMood.NEUTRAL, false, 0, false, 0));
        assertEquals(DEATH_LAND, onLand.clip());
    }

    @Test void aGaitPlaysAsFastAsTheGroundGoesBy() {
        land(80, KrandalTuning.WALK);
        assertEquals(WALK, motion.clip());
        assertEquals(KrandalTuning.WALK / WALK.pace(), motion.rate(), .01);
        land(60, KrandalTuning.LAND_SPRINT);
        assertEquals(SPRINT, motion.clip());
        assertEquals(KrandalTuning.LAND_SPRINT / SPRINT.pace(), motion.rate(), .01);
    }

    @Test void everyClipHasSomethingThatPlaysIt() throws IOException {
        Set<KrandalClip> played = EnumSet.noneOf(KrandalClip.class);
        for (KrandalAttack attack : KrandalAttack.values()) played.add(attack.clip);
        for (KrandalTaming.Phase phase : KrandalTaming.Phase.values()) if (phase.clip != null) played.add(phase.clip);
        for (KrandalMood from : KrandalMood.values()) {
            played.add(from.loop);
            for (KrandalMood to : KrandalMood.values()) {
                KrandalClip passage = KrandalMood.passage(from, to);
                if (passage != null) played.add(passage);
            }
        }
        // What the entity, its combat and its behaviour play by name.
        Path sources = Path.of("src/main/java/dev/zsskayr/merlins_inferno/entity/krandal");
        StringBuilder text = new StringBuilder();
        for (String file : new String[]{"KrandalEntity.java", "KrandalCombat.java", "KrandalBehaviour.java"})
            text.append(Files.readString(sources.resolve(file)));
        var named = Pattern.compile("KrandalClip\\.([A-Z][A-Z_]+)\\b(?!\\()").matcher(text);
        while (named.find()) played.add(KrandalClip.valueOf(named.group(1)));
        // What the movement shows by itself (movementAloneReachesEveryLandLavaAndCrossingClip).
        for (KrandalClip clip : KrandalClip.values())
            if ((clip.group == Group.LAND || clip.group == Group.LAVA || clip.group == Group.CROSSING)
                    && !EnumSet.of(LIE_DOWN, RISE, UNDERWATER_BURST, SNAP_TURN_LEFT, SNAP_TURN_RIGHT, BREACH).contains(clip))
                played.add(clip);
        // A young one's are what it makes of those (eachAgeHasItsWays).
        for (KrandalClip clip : KrandalClip.values()) if (clip.group == Group.YOUNG || clip.group == Group.FALLEN) played.add(clip);
        played.add(DEATH_LAND);
        played.add(DEATH_DEEP);
        Set<KrandalClip> idle = EnumSet.allOf(KrandalClip.class);
        idle.removeAll(played);
        assertEquals(Set.of(), idle);
    }

    @Test void whatItDoesFallenIsThereToo() throws IOException {
        JsonObject animations = animations("krandal_fallen");
        for (KrandalClip clip : KrandalClip.values()) if (clip.group == Group.FALLEN)
            assertEquals(animations.getAsJsonObject(clip.animation()).get("animation_length").getAsDouble() * 20, clip.ticks, .51, clip.id());
        assertEquals(6, animations.size());
        // Belly up as it lies, on land and in the lava.
        for (KrandalClip clip : new KrandalClip[]{LIE_FALLEN, ADRIFT}) {
            var turned = animations.getAsJsonObject(clip.animation()).getAsJsonObject("bones").getAsJsonObject("body").get("rotation");
            var first = turned.isJsonArray() ? turned.getAsJsonArray() : turned.getAsJsonObject().get("0.0").getAsJsonArray();
            assertEquals(-180, first.get(2).getAsDouble(), 12, clip.id());
        }
    }
    private static void tick(KrandalMotion m, int ticks, Medium medium, boolean dead) {
        for (int i = 0; i < ticks; i++) m.tick(new Frame(medium, 0, 0, 0, 0, KrandalMood.NEUTRAL, dead, 0, false, 3));
    }
    @Test void fallenItLiesUntilItIsSavedOrDies() {
        for (Medium medium : new Medium[]{Medium.LAND, Medium.SURFACE}) for (double day : new double[]{2, 20, 260}) {
            if (day == 2 && medium == Medium.LAND) continue;
            KrandalClip falls = medium == Medium.LAND ? COLLAPSE : FOUNDER, lies = medium == Medium.LAND ? LIE_FALLEN : ADRIFT, rises = medium == Medium.LAND ? HAUL_UP : RIGHT_ITSELF;
            KrandalMotion m = new KrandalMotion();
            m.age(day, false, KrandalAge.scale(Math.round(day * KrandalAge.DAY), false));
            tick(m, 60, medium, false);
            m.fallen(true, false);
            tick(m, 1, medium, false);
            assertEquals(falls, m.clip());
            tick(m, falls.ticks - 2, medium, false);
            assertEquals(falls, m.clip());
            tick(m, 4, medium, false);
            assertEquals(lies, m.clip());
            tick(m, 900, medium, false);
            assertEquals(lies, m.clip());
            m.fallen(false, false);
            tick(m, 1, medium, false);
            assertEquals(rises, m.clip());
            tick(m, KrandalMotion.RISES - 3, medium, false);
            assertEquals(rises, m.clip());
            tick(m, 6, medium, false);
            assertNotEquals(Group.FALLEN, m.clip().group);
            // The young blink when they please: over more ticks than a blink lasts, the eye is open at some point.
            float open = m.shut(1, true);
            for (int i = 0; i < 8; i++) {
                tick(m, 1, medium, false);
                open = Math.min(open, m.shut(1, true));
            }
            assertTrue(open < .5);
        }
    }
    @Test void nobodyCameAndItDoesNotFallTwice() {
        KrandalMotion m = new KrandalMotion();
        tick(m, 20, Medium.LAND, false);
        m.fallen(true, false);
        tick(m, 200, Medium.LAND, false);
        int serial = m.serial();
        tick(m, 40, Medium.LAND, true);
        assertEquals(LIE_FALLEN, m.clip());
        assertEquals(serial, m.serial());
        assertEquals(0, m.rate());
        assertTrue(m.shut(1, true) > .9);
    }
    @Test void theLavaLeavesItOnTheBank() {
        KrandalMotion m = new KrandalMotion();
        m.fallen(true, false);
        tick(m, 1, Medium.SURFACE, false);
        assertEquals(ADRIFT, m.clip(), "it lay there when it came into sight");
        tick(m, 20, Medium.SURFACE, false);
        tick(m, 2, Medium.LAND, false);
        assertEquals(LIE_FALLEN, m.clip());
        assertTrue(m.blend() > 8);
    }
    /** Somebody on its back is not held under. */
    @Test void withARiderItOnlyLists() {
        KrandalMotion m = new KrandalMotion();
        tick(m, 40, Medium.SURFACE, false);
        m.fallen(true, true);
        tick(m, 100, Medium.SURFACE, false);
        assertTrue(m.over(1) < .15);
        m.fallen(true, false);
        tick(m, 100, Medium.SURFACE, false);
        assertTrue(m.over(1) > .98);
    }

    @Test void onTheBedOfTheLavaItWalksStandsAndLiesAsOnLand() {
        KrandalMotion m = new KrandalMotion();
        for (int i = 0; i < 40; i++) m.tick(new Frame(Medium.DEEP, KrandalTuning.SWIM, 0, 0, 0, KrandalMood.NEUTRAL, false, 0, true, 3));
        assertEquals(KrandalClip.SWIM, m.clip());
        // Touching down is no hauling out: straight to the walk.
        for (int i = 0; i < 30; i++) m.tick(new Frame(Medium.DEEP, KrandalTuning.WALK, 0, 0, 0, KrandalMood.NEUTRAL, false, 0, true, 3, true));
        assertEquals(KrandalClip.WALK, m.clip());
        for (int i = 0; i < 60; i++) m.tick(new Frame(Medium.DEEP, 0, 0, 0, 0, KrandalMood.WATCH, false, 0, true, 3, true));
        assertEquals(KrandalClip.REST_WATCH, m.clip());
        // And lifting off is no hauling in.
        for (int i = 0; i < 3; i++) m.tick(new Frame(Medium.DEEP, 0, 0, 0, 0, KrandalMood.NEUTRAL, false, 0, true, 3));
        assertEquals(KrandalClip.SUBMERGED_IDLE, m.clip());
    }
    /** Beside another one it does what the scene has it do, with one eye shut if that is how it is, and goes back to its own ways after. */
    @Test void aSceneLeadsIt() {
        KrandalMotion m = new KrandalMotion();
        KrandalMotion.Frame stands = new KrandalMotion.Frame(KrandalLocomotion.Medium.LAND, 0, 0, 0, 0, KrandalMood.NEUTRAL, false, 0, false, 1),
                runs = new KrandalMotion.Frame(KrandalLocomotion.Medium.LAND, .3, 0, 0, 0, KrandalMood.NEUTRAL, false, 0, false, 1);
        for (int i = 0; i < 10; i++) m.tick(stands);
        m.led(SPRINT, false, false);
        for (int i = 0; i < 10; i++) m.tick(runs);
        assertEquals(SPRINT, m.clip());
        assertEquals(.3 / SPRINT.pace(), m.rate(), .01);
        m.led(BELLY_REST, true, false);
        for (int i = 0; i < 20; i++) m.tick(stands);
        assertEquals(BELLY_REST, m.clip());
        assertTrue(m.shut(1, true) > .95 && m.shut(1, false) == 0, "one eye only");
        m.led(null, false, false);
        for (int i = 0; i < 40; i++) m.tick(stands);
        assertEquals(IDLE, m.clip());
        assertEquals(0, m.shut(1, true));
    }
}
