package dev.zsskayr.merlins_inferno.entity.hyde;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import org.junit.jupiter.api.Test;
import static dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState.*;
import static org.junit.jupiter.api.Assertions.*;

class HydeLifeTest {
    private static HydeLife.Persona who(int seed, String... tags) { return new HydeLife.Persona(seed, Set.of(tags)); }
    private static HydeLife.Scene near(double owner) { return new HydeLife.Scene(1, 1, owner, false, false, false); }

    /** Clips in the order they began. */
    private static List<String> watch(HydeLife life, HydeMovementState state, int ticks) {
        List<String> begun = new ArrayList<>();
        int serial = -1;
        for (int i = 0; i < ticks; i++) {
            String clip = life.rest(state);
            if (life.serial() != serial) begun.add(clip);
            serial = life.serial();
        }
        return begun;
    }

    @Test void everyPooledClipExistsAndEveryTagIsReal() {
        Set<String> tags = new HashSet<>(Set.of("tiny", "wild", "tame", "near", "tired", "ridden", "equipped", "night"));
        for (var p : Personality.values()) tags.add(p.id());
        for (var t : CreatureTraits.forSpecies(CreatureTraits.HYDE)) tags.add(t.id());
        for (var s : HydeAge.Stage.values()) tags.add(s.id());
        for (var f : CreatureBond.Friendship.values()) tags.add(f.name().toLowerCase());
        for (String pool : HydeLibrary.pools()) for (var e : HydeLibrary.pool(pool)) {
            boolean clips = !Set.of("gait", "gap", "doze").contains(pool);
            if (clips) assertTrue(HydeLibrary.has(e.clip()), pool + " / " + e.clip());
            Set<String> used = new HashSet<>(e.factors().keySet());
            used.addAll(e.only());
            used.addAll(e.needs());
            used.addAll(e.not());
            used.removeAll(tags);
            assertTrue(used.isEmpty(), pool + " / " + e.clip() + ": " + used);
        }
    }

    /** Whoever it is and whatever is going on, there is always something it can do. */
    @Test void noPoolThatMustAnswerIsEverEmpty() {
        for (var p : Personality.values()) for (var age : HydeAge.Stage.values()) for (var f : CreatureBond.Friendship.values())
            for (boolean ridden : new boolean[]{false, true}) for (boolean equipped : new boolean[]{false, true}) {
                Set<String> tags = new HashSet<>(Set.of(p.id(), age.id(), f.name().toLowerCase(), "tame", "near"));
                if (ridden) tags.add("ridden");
                if (age == HydeAge.Stage.BABY && equipped) tags.add("tiny");
                if (equipped) tags.add("equipped");
                for (String pool : new String[]{"stand", "lie", "sleep", "ambient_stand", "ambient_sit", "ambient_lie", "threat", "bite",
                        "eat", "food_stand", "refuse_stand", "refuse_sit", "refuse_lie", "pet_stand", "greet_stand", "greet_sit", "greet_lie", "walk", "land", "gait"})
                    assertFalse(HydeLibrary.weights(pool, tags).isEmpty(), pool + " " + tags);
                if (equipped) assertFalse(HydeLibrary.weights("sleep", tags).containsKey("sleep_side"));
            }
    }

    /** What only a young one does is only done young, and all of it is: the days when it is tiny, a baby, a child. */
    @Test void youngOnesHaveWaysOfTheirOwn() {
        Set<String> all = new HashSet<>();
        for (int seed = 1; seed < 6; seed++) {
            var life = new HydeLife();
            life.persona(who(seed, "curious", "baby", "tiny", "wild"));
            var baby = watch(life, IDLE, 60000);
            all.addAll(baby);
            for (int i = 0; i < baby.size() - 1; i++) if (baby.get(i).equals("baby_chase")) assertEquals("baby_dizzy", baby.get(i + 1));
            assertFalse(baby.contains("idle"));
            var asleep = watch(life, LIE, 60000);
            assertTrue(asleep.contains("baby_sleep"));
            assertFalse(asleep.contains("sleep_curl") || asleep.contains("sleep_side") || asleep.contains("sleep_chin"));
            var other = new HydeLife();
            other.persona(who(seed, "curious", "child", "wild"));
            all.addAll(watch(other, IDLE, 60000));
            var grown = new HydeLife();
            grown.persona(who(seed, "curious", "adult", "wild"));
            assertTrue(watch(grown, IDLE, 60000).stream().noneMatch(c -> c.startsWith("baby_") || c.startsWith("child_")));
        }
        assertTrue(all.containsAll(Set.of("baby_idle", "baby_look", "baby_play", "baby_hop", "baby_howl", "baby_chase", "baby_dizzy", "child_look", "child_roar")), all.toString());
    }

    @Test void standingForHoursNeverRepeatsItselfAtOnce() {
        for (var p : Personality.values()) {
            var life = new HydeLife();
            life.persona(who(7, p.id(), "adult", "wild"));
            var gestures = watch(life, IDLE, 20 * 60 * 60).stream().filter(c -> !HydeLibrary.loops(c)).toList();
            for (int i = 1; i < gestures.size(); i++) assertNotEquals(gestures.get(i - 1), gestures.get(i));
            assertTrue(new HashSet<>(gestures).size() >= 10, p + " " + new HashSet<>(gestures));
        }
    }

    @Test void temperamentsStandDifferently() {
        Map<String, String> favourite = new HashMap<>();
        for (var p : Personality.values()) {
            var life = new HydeLife();
            life.persona(who(11, p.id(), "adult", "wild"));
            Map<String, Integer> time = new HashMap<>();
            for (int i = 0; i < 20 * 60 * 60 * 4; i++) {
                String clip = life.rest(IDLE);
                if (HydeLibrary.loops(clip)) time.merge(clip, 1, Integer::sum);
            }
            favourite.put(p.id(), time.entrySet().stream().max(Map.Entry.comparingByValue()).orElseThrow().getKey());
        }
        assertEquals("idle_tense", favourite.get("aggressive"));
        assertEquals("idle_wary", favourite.get("cautious"));
        assertEquals("idle", favourite.get("curious"));
        assertTrue(Set.of("idle", "idle_hipshot").contains(favourite.get("calm")));
        assertTrue(Set.of("idle", "idle_proud").contains(favourite.get("bold")));
    }

    @Test void aStanceOutlastsTheGesturesInIt() {
        for (int seed = 1; seed < 30; seed++) {
            var life = new HydeLife();
            life.persona(who(seed, "curious", "baby", "wild"));
            String stance = life.rest(IDLE);
            int since = 0;
            for (int i = 0; i < 20000; i++, since++) {
                String clip = life.rest(IDLE);
                if (!HydeLibrary.loops(clip) || clip.equals(stance)) continue;
                assertTrue(since >= 390, stance + " left after " + since);
                stance = clip;
                since = 0;
            }
        }
    }

    @Test void aRiderEndsWhatDoesNotSuitThemAtOnce() {
        for (int seed = 1; seed < 60; seed++) {
            var life = new HydeLife();
            life.persona(who(seed, "cautious", "adult", "tame", "bonded"));
            for (int i = 0; i < 200 + seed * 7; i++) life.rest(IDLE);
            life.scene(new HydeLife.Scene(1, 1, 0, true, true, false));
            String clip = life.rest(IDLE);
            assertTrue(HydeLibrary.weights("stand", life.tags()).containsKey(clip), clip);
        }
    }

    /** It gets to the ground and back up by the clips made for it, and only those. */
    @Test void posturesAreOnlyReachedByTheirOwnRoads() {
        Map<String, String> from = Map.ofEntries(Map.entry("sit_down", "stand"), Map.entry("sit_rise", "sit"), Map.entry("lie_down", "sit"),
                Map.entry("lie_rise", "lie chin"), Map.entry("doze_off", "lie"), Map.entry("wake", "chin"), Map.entry("roll_side", "lie"),
                Map.entry("side_rise", "side"), Map.entry("curl_up", "lie"), Map.entry("curl_rise", "curl"), Map.entry("sleep_twitch", "side"));
        Map<String, String> to = Map.ofEntries(Map.entry("sit_down", "sit"), Map.entry("sit_rise", "stand"), Map.entry("lie_down", "lie"),
                Map.entry("lie_rise", "stand"), Map.entry("doze_off", "chin"), Map.entry("wake", "lie"), Map.entry("roll_side", "side"),
                Map.entry("side_rise", "lie"), Map.entry("curl_up", "curl"), Map.entry("curl_rise", "lie"), Map.entry("sleep_twitch", "side"));
        for (int seed = 1; seed <= 20; seed++) {
            var life = new HydeLife();
            life.persona(who(seed, "calm", "baby", "tame", "bonded"));
            var order = new ArrayList<String>();
            var plan = new java.util.Random(seed);
            int serial = -1;
            HydeMovementState state = IDLE;
            for (int i = 0; i < 40000; i++) {
                if (plan.nextInt(3000) == 0) state = new HydeMovementState[]{IDLE, SIT, LIE}[plan.nextInt(3)];
                if (plan.nextInt(900) == 0) life.on(HydeLife.Event.values()[plan.nextInt(2)]);
                String clip = life.rest(state);
                if (life.serial() != serial) order.add(clip);
                serial = life.serial();
            }
            String at = "stand";
            for (String clip : order) {
                if (from.containsKey(clip)) {
                    assertTrue(from.get(clip).contains(at), clip + " from " + at + " in " + order);
                    at = to.get(clip);
                } else if (clip.startsWith("sleep_")) assertEquals(at, clip.substring(6));
                else if (clip.endsWith("_sit") || clip.equals("sit")) assertEquals("sit", at, clip);
                else if (clip.endsWith("_lie") || clip.startsWith("lie")) assertEquals("lie", at, clip);
                else assertEquals("stand", at, clip);
            }
            assertTrue(order.stream().anyMatch(c -> c.startsWith("sleep_")), order.toString());
        }
    }

    @Test void firstSeenAsleepInTheGrassItDoesNotLieDownAgain() {
        var life = new HydeLife();
        assertTrue(HydeLibrary.loops(life.rest(LIE)));
    }

    @Test void aHandIsTakenAsTheBondHasIt() {
        Map<String, Set<String>> answers = new HashMap<>();
        for (String bond : new String[]{"uneasy", "bonded"}) for (int seed = 1; seed < 80; seed++) {
            var life = new HydeLife();
            life.persona(who(seed, "calm", "adult", "tame", bond));
            life.rest(IDLE);
            life.on(HydeLife.Event.PETTED);
            answers.computeIfAbsent(bond, b -> new HashSet<>()).add(life.rest(IDLE));
        }
        assertEquals(Set.of("pet_refuse", "pet_tolerate"), answers.get("uneasy"));
        assertEquals(Set.of("pet_lean", "pet_bask", "nuzzle"), answers.get("bonded"));
    }

    /** Full, it will not have the meat: turned down wherever it happens to be, and never mistaken for a greeting. */
    @Test void aFullOneTurnsTheMeatDown() {
        Map<HydeMovementState, Set<String>> answers = new HashMap<>();
        for (var state : new HydeMovementState[]{IDLE, SIT, LIE}) for (String bond : new String[]{"uneasy", "bonded"})
            for (int seed = 1; seed < 60; seed++) {
                var life = new HydeLife();
                life.persona(who(seed, "calm", "adult", "tame", bond));
                life.rest(state);
                life.on(HydeLife.Event.REFUSED);
                String clip = life.rest(state);
                answers.computeIfAbsent(state, s -> new HashSet<>()).add(clip);
                if (bond.equals("uneasy")) assertNotEquals("food_refuse_nudge", clip);
            }
        assertEquals(Set.of("food_refuse", "food_refuse_nudge"), answers.get(IDLE));
        assertEquals(Set.of("food_refuse_sit"), answers.get(SIT));
        assertEquals(Set.of("food_refuse_lie"), answers.get(LIE));
    }

    @Test void itNoticesItsOwnerComingBackOnce() {
        var life = new HydeLife();
        life.persona(who(3, "bold", "adult", "tame", "bonded"));
        life.scene(near(5));
        life.rest(SIT);
        for (int i = 0; i < 300; i++) {
            life.scene(near(40));
            life.rest(SIT);
        }
        // Whatever it was in the middle of comes first.
        int greeted = 0, serial = life.serial();
        for (int i = 0; i < 300; i++) {
            life.scene(near(5));
            String clip = life.rest(SIT);
            if (life.serial() != serial && clip.equals("greet_sit")) greeted++;
            serial = life.serial();
        }
        assertEquals(1, greeted);
    }

    /** A build shows in the gait, and it is the same gait for life. */
    @Test void gaitBelongsToTheAnimal() {
        assertEquals(Set.of("plain"), styles("calm", "adult", "wild"));
        assertEquals(Set.of("fluid"), styles("bold", "adult", "athletic"));
        assertEquals(Set.of("heavy"), styles("bold", "adult", "robust"));
        assertEquals(Set.of("plain", "heavy"), styles("calm", "senior"));
        assertEquals(Set.of("loose"), styles("bold", "adult", "clumsy"));
        assertEquals(Set.of("loose"), styles("curious", "baby"));
        assertEquals(Set.of("plain", "loose"), styles("curious", "child"));
        var life = new HydeLife();
        life.persona(who(5, "calm", "senior"));
        String style = life.style();
        for (int i = 0; i < 20; i++) {
            life.persona(who(5, "calm", "senior", i % 2 == 0 ? "tolerant" : "friends"));
            assertEquals(style, life.style());
        }
    }
    private static Set<String> styles(String... tags) {
        Set<String> styles = new HashSet<>();
        for (int seed = 1; seed < 60; seed++) {
            var life = new HydeLife();
            life.persona(who(seed, tags));
            styles.add(life.style());
        }
        return styles;
    }

    @Test void aWalkKeepsItsMoodUntilItStops() {
        Set<String> moods = new HashSet<>();
        for (int seed = 1; seed < 40; seed++) {
            var motion = new HydeMotion();
            motion.persona(who(seed, "curious", "adult", "wild"));
            motion.tick(IDLE, 0, 0, 0, 0);
            motion.tick(WALK, .08F, 0, 0, 0);
            String clip = motion.clip();
            moods.add(clip);
            for (int i = 0; i < 400; i++) {
                motion.tick(WALK, .08F, 0, 0, 0);
                assertEquals(clip, motion.clip());
            }
        }
        assertTrue(moods.contains("walk") && moods.contains("walk_sniff"), moods.toString());
    }

    @Test void underARiderNothingSwingsItsHeadIntoThem() {
        var motion = new HydeMotion();
        motion.persona(who(9, "cautious", "adult", "tame", "bonded"));
        Set<String> seen = new HashSet<>();
        for (int i = 0; i < 20 * 60 * 60; i++) {
            motion.scene(new HydeLife.Scene(1, 1, 0, true, true, false));
            motion.tick(IDLE, 0, 0, 0, 0);
            seen.add(motion.clip());
        }
        for (String clip : List.of("idle_wary", "nuzzle", "curious_muzzle", "stretch", "play_bow", "idle_hipshot")) assertFalse(seen.contains(clip), clip);
    }
}
