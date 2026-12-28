package dev.zsskayr.merlins_inferno.client.scene;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Grounds;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Scene;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Two of them do what a scene has them do without one going through the other. A few of all there are: {@link DuetTrial} plays the rest. */
class DuetTest {
    @Test void neitherGoesThroughTheOther() {
        record Try(Scene scene, WyvernSpecies a, WyvernSpecies b, Grounds ground) {}
        List.of(new Try(Scene.PLAY, WyvernSpecies.SOLSTICE, WyvernSpecies.TEMPEST, Grounds.FLAT), new Try(Scene.PLAY, WyvernSpecies.VERDANT, WyvernSpecies.BOREAL, Grounds.HILLS),
                new Try(Scene.SLEEP, WyvernSpecies.TEMPEST, WyvernSpecies.SOLSTICE, Grounds.SLOPE), new Try(Scene.SLEEP, WyvernSpecies.BOREAL, WyvernSpecies.VERDANT, Grounds.FLAT),
                new Try(Scene.CONSOLE, WyvernSpecies.SOLSTICE, WyvernSpecies.VERDANT, Grounds.HILLS), new Try(Scene.ASK, WyvernSpecies.TEMPEST, WyvernSpecies.VERDANT, Grounds.FLAT)).parallelStream().forEach(t -> {
            var found = DuetTrial.run(t.scene, t.a, t.b, t.ground, 1);
            assertNotNull(found, t + "");
            assertTrue(found.into().deep() < .45, t + " " + found.into());
            assertTrue(found.jump().deep() < 14, t + " " + found.jump());
            assertTrue(found.bytes() < 60_000, t + " " + found.bytes());
        });
    }
    /** Each species courts in its own way, with room for its wings and without. */
    @Test void norDoTheyCourting() {
        record Try(String kind, Grounds ground) {}
        List.of(new Try("solstice", Grounds.HILLS), new Try("tempest", Grounds.TREES), new Try("boreal", Grounds.FLAT), new Try("verdant", Grounds.SLOPE)).parallelStream().forEach(t -> {
            var found = DuetTrial.run(Scene.COURT, DuetTrial.Who.of(t.kind + ":m50"), DuetTrial.Who.of(t.kind + ":f50"), t.ground, 1);
            assertNotNull(found, t + "");
            assertTrue(found.into().deep() < .45, t + " " + found.into());
            assertTrue(found.jump().deep() < 14, t + " " + found.jump());
            assertTrue(found.bytes() < 60_000, t + " " + found.bytes());
        });
    }
    /** A young one with its mother or its father, of every size either may have, whether she lies there already or not; and two young ones at play. */
    /** The cubs and the pups with a parent of theirs, and two of them with each other. */
    @Test void norDoTheYoungOfTheOthers() {
        record Try(Scene scene, String a, String b, Grounds ground, int seed) {}
        List.of(new Try(Scene.NEST, "hyde:f25", "hyde:m1", Grounds.FLAT, 1), new Try(Scene.NEST, "hyde:m25", "hyde:m7", Grounds.SLOPE, 2), new Try(Scene.TAIL, "hyde:f25", "hyde:f4", Grounds.HILLS, 1), new Try(Scene.TAIL, "hyde:m25", "hyde:m7", Grounds.FLAT, 2),
                new Try(Scene.GROOM, "hyde:f25", "hyde:m1", Grounds.TREES, 1), new Try(Scene.LESSON, "hyde:f25", "hyde:f4", Grounds.SLOPE, 1), new Try(Scene.PLAY, "hyde:f4", "hyde:m4", Grounds.FLAT, 1), new Try(Scene.PLAY, "hyde:m1", "hyde:f7", Grounds.TREES, 1),
                new Try(Scene.NEST, "krandal:f260", "krandal:m8", Grounds.HILLS, 1), new Try(Scene.NEST, "krandal:f260", "krandal:f15", Grounds.TREES, 1), new Try(Scene.NEST, "krandal:m260", "krandal:m28", Grounds.FLAT, 1), new Try(Scene.TAIL, "krandal:f260", "krandal:f15", Grounds.FLAT, 1),
                new Try(Scene.TAIL, "krandal:m260", "krandal:m28", Grounds.TREES, 2), new Try(Scene.GROOM, "krandal:f260", "krandal:m8", Grounds.SLOPE, 1), new Try(Scene.LESSON, "krandal:f120", "krandal:f10", Grounds.HILLS, 1), new Try(Scene.PLAY, "krandal:f20", "krandal:m20", Grounds.FLAT, 1)).parallelStream().forEach(t -> {
            var found = DuetTrial.run(t.scene, DuetTrial.Who.of(t.a), DuetTrial.Who.of(t.b), t.ground, t.seed);
            assertNotNull(found, t + "");
            assertTrue(found.into().deep() < .45, t + " " + found.into());
            assertTrue(found.jump().deep() < 16, t + " " + found.jump());
            assertTrue(found.bytes() < 60_000, t + " " + found.bytes());
        });
    }
    /** A pup that sleeps on its mother's back is up there for the world as well, and lies on her, not in her and not over her. */
    @Test void onItsMothersBack() {
        var take = Scene.NEST.take(Grounds.cast(Scene.NEST, Grounds.FLAT.land(1), DuetTrial.Who.of("krandal:f260").figure(), DuetTrial.Who.of("krandal:m10").figure(), 1));
        assertEquals(0, take.feet(1, 0, 0, .5).y - take.land.y, 1e-3);
        double up = take.feet(1, take.frames - 1, 0, .5).y - take.land.y;
        assertTrue(up > 1.2 && up < 1.8, up + "");
    }
    @Test void norDoTheYoung() {
        record Try(Scene scene, String kind, String a, String b, Grounds ground, int seed) {}
        List.of(new Try(Scene.NEST, "solstice", "f50", "f3", Grounds.HILLS, 1), new Try(Scene.NEST, "tempest", "f50", "m10", Grounds.FLAT, 2), new Try(Scene.NEST, "boreal", "m120", "f3", Grounds.TREES, 2), new Try(Scene.NEST, "verdant", "f50", "m14", Grounds.FLAT, 1),
                new Try(Scene.TAIL, "solstice", "f50", "m10", Grounds.FLAT, 1), new Try(Scene.TAIL, "tempest", "f50", "f3", Grounds.FLAT, 2), new Try(Scene.TAIL, "boreal", "f50", "f0", Grounds.TREES, 2), new Try(Scene.TAIL, "verdant", "f1200", "f3", Grounds.HILLS, 1),
                new Try(Scene.GROOM, "solstice", "f50", "f3", Grounds.TREES, 1), new Try(Scene.GROOM, "tempest", "f300", "m10", Grounds.HILLS, 1), new Try(Scene.GROOM, "boreal", "f50", "m10", Grounds.FLAT, 2), new Try(Scene.GROOM, "verdant", "m50", "f0", Grounds.HILLS, 2),
                new Try(Scene.LESSON, "solstice", "f50", "f14", Grounds.FLAT, 1), new Try(Scene.LESSON, "tempest", "m50", "f3", Grounds.TREES, 1), new Try(Scene.LESSON, "boreal", "f50", "m10", Grounds.HILLS, 2), new Try(Scene.LESSON, "verdant", "f120", "f3", Grounds.FLAT, 2),
                new Try(Scene.PLAY, "solstice", "m10", "f10", Grounds.HILLS, 1), new Try(Scene.PLAY, "boreal", "f3", "m3", Grounds.FLAT, 1), new Try(Scene.PLAY, "verdant", "f3", "m14", Grounds.TREES, 1)).parallelStream().forEach(t -> {
            var found = DuetTrial.run(t.scene, DuetTrial.Who.of(t.kind + ":" + t.a), DuetTrial.Who.of(t.kind + ":" + t.b), t.ground, t.seed);
            assertNotNull(found, t + "");
            assertTrue(found.into().deep() < .45, t + " " + found.into());
            assertTrue(found.jump().deep() < 14, t + " " + found.jump());
            assertTrue(found.bytes() < 60_000, t + " " + found.bytes());
        });
    }
    /** The larger or the smaller one of them lies down before the other, and they lean on each other after. */
    @Test void norDoHydesCourting() {
        record Try(String a, String b, Grounds ground) {}
        List.of(new Try("m25", "f25", Grounds.HILLS), new Try("m90", "f25", Grounds.TREES), new Try("m25", "f90", Grounds.SLOPE), new Try("m60", "f60", Grounds.FLAT)).parallelStream().forEach(t -> {
            var found = DuetTrial.run(Scene.COURT, DuetTrial.Who.of("hyde:" + t.a), DuetTrial.Who.of("hyde:" + t.b), t.ground, 1);
            assertNotNull(found, t + "");
            assertTrue(found.into().deep() < .3, t + " " + found.into());
            assertTrue(found.jump().deep() < 14, t + " " + found.jump());
            assertTrue(found.bytes() < 60_000, t + " " + found.bytes());
        });
    }
    /** She lies with her chin on his snout, and presses it down where the ground is uneven. */
    @Test void norDoKrandalsCourting() {
        record Try(String a, String b, Grounds ground) {}
        List.of(new Try("m260", "f260", Grounds.HILLS), new Try("m260", "f260", Grounds.TREES), new Try("m400", "f120", Grounds.SLOPE), new Try("m120", "f400", Grounds.FLAT)).parallelStream().forEach(t -> {
            var found = DuetTrial.run(Scene.COURT, DuetTrial.Who.of("krandal:" + t.a), DuetTrial.Who.of("krandal:" + t.b), t.ground, 1);
            assertNotNull(found, t + "");
            assertTrue(found.into().deep() < .3, t + " " + found.into());
            assertTrue(found.jump().deep() < 14, t + " " + found.jump());
            assertTrue(found.bytes() < 60_000, t + " " + found.bytes());
        });
    }
    /** On their hind legs they hold each other, paws in each other's fur; the rest of what they do takes less than that. */
    @Test void norDoTheHydes() {
        record Try(Scene scene, String a, String b, Grounds ground) {}
        List.of(new Try(Scene.PLAY, "m25", "f25", Grounds.HILLS), new Try(Scene.PLAY, "m90", "m25", Grounds.FLAT), new Try(Scene.SLEEP, "f25", "m90", Grounds.SLOPE), new Try(Scene.SLEEP, "m25", "f45", Grounds.TREES),
                new Try(Scene.CONSOLE, "m90", "f45", Grounds.HILLS), new Try(Scene.CONSOLE, "m25", "f25", Grounds.HOLLOW), new Try(Scene.ASK, "f25", "m25", Grounds.FLAT)).parallelStream().forEach(t -> {
            var found = DuetTrial.run(t.scene, DuetTrial.Who.of("hyde:" + t.a), DuetTrial.Who.of("hyde:" + t.b), t.ground, 1);
            assertNotNull(found, t + "");
            assertTrue(found.into().deep() < (t.scene == Scene.PLAY ? .58 : .45), t + " " + found.into());
            assertTrue(found.jump().deep() < 16, t + " " + found.jump());
            assertTrue(found.bytes() < 60_000, t + " " + found.bytes());
        });
    }
    /** They lean on each other with all they weigh and sleep piled up, so more of the one gives way to the other. */
    @Test void norDoTheKrandals() {
        record Try(Scene scene, String a, String b, Grounds ground) {}
        List.of(new Try(Scene.PLAY, "m260", "f260", Grounds.HILLS), new Try(Scene.PLAY, "f400", "m120", Grounds.FLAT), new Try(Scene.SLEEP, "f260", "m260", Grounds.SLOPE), new Try(Scene.SLEEP, "m400", "f120", Grounds.TREES),
                new Try(Scene.CONSOLE, "m260", "f400", Grounds.FLAT), new Try(Scene.CONSOLE, "f120", "m400", Grounds.HILLS), new Try(Scene.ASK, "m260", "f260", Grounds.SLOPE)).parallelStream().forEach(t -> {
            var found = DuetTrial.run(t.scene, DuetTrial.Who.of("krandal:" + t.a), DuetTrial.Who.of("krandal:" + t.b), t.ground, 1);
            assertNotNull(found, t + "");
            assertTrue(found.into().deep() < (t.scene == Scene.SLEEP ? .8 : .55), t + " " + found.into());
            assertTrue(found.jump().deep() < 16, t + " " + found.jump());
            assertTrue(found.bytes() < 60_000, t + " " + found.bytes());
        });
    }
    /** The Coursers do what the wyverns do, but for how they court; with each other, with their young and with others. */
    @Test void norDoTheCoursers() {
        record Try(Scene scene, String a, String b, Grounds ground, int seed) {}
        List.of(new Try(Scene.COURT, "courser:m25", "courser:f25", Grounds.SLOPE, 1), new Try(Scene.COURT, "courser:m60", "courser:f25", Grounds.TREES, 1), new Try(Scene.PLAY, "courser:m25", "courser:f25", Grounds.HILLS, 1),
                new Try(Scene.SLEEP, "courser:m25", "courser:f25", Grounds.HILLS, 1), new Try(Scene.SLEEP, "courser:f25", "krandal:f260", Grounds.FLAT, 2), new Try(Scene.CONSOLE, "courser:m25", "courser:f25", Grounds.FLAT, 1),
                new Try(Scene.ASK, "courser:m25", "verdant:f50", Grounds.FLAT, 1), new Try(Scene.PLAY, "courser:f25", "hyde:m25", Grounds.FLAT, 1), new Try(Scene.GREET, "courser:f25", "hyde:m25", Grounds.SLOPE, 2),
                new Try(Scene.DISPUTE, "courser:m25", "courser:m40", Grounds.FLAT, 1), new Try(Scene.HIDE, "solstice:m50", "courser:m25", Grounds.FLAT, 1), new Try(Scene.NEST, "courser:f25", "courser:f1", Grounds.HILLS, 1),
                new Try(Scene.TAIL, "courser:f25", "courser:m5", Grounds.FLAT, 1), new Try(Scene.GROOM, "courser:f25", "courser:f1", Grounds.SLOPE, 1), new Try(Scene.LESSON, "courser:m40", "courser:f11", Grounds.TREES, 2),
                new Try(Scene.PLAY, "courser:f1", "courser:m1", Grounds.FLAT, 1), new Try(Scene.PLAY, "courser:f5", "courser:m5", Grounds.HILLS, 1), new Try(Scene.PLAY, "courser:m1", "courser:f11", Grounds.TREES, 1)).parallelStream().forEach(t -> {
            var found = DuetTrial.run(t.scene, DuetTrial.Who.of(t.a), DuetTrial.Who.of(t.b), t.ground, t.seed);
            assertNotNull(found, t + "");
            assertTrue(found.into().deep() < .45, t + " " + found.into());
            assertTrue(found.jump().deep() < 14, t + " " + found.jump());
            assertTrue(found.bytes() < 60_000, t + " " + found.bytes());
        });
    }
    /** Two that have never met, each with another mind about it, and neither walks over their owner. */
    @Test void norDoTwoThatMeet() {
        record Try(Scene scene, String a, String b, Grounds ground) {}
        List.of(new Try(Scene.GUARD, "tempest:m50", "hyde:m25", Grounds.HILLS), new Try(Scene.GUARD, "verdant:f50", "krandal:m260", Grounds.FLAT), new Try(Scene.DISPUTE, "verdant:f50", "tempest:m50", Grounds.FLAT),
                new Try(Scene.DISPUTE, "hyde:m25", "hyde:f25", Grounds.SLOPE), new Try(Scene.CIRCLE, "hyde:f25", "boreal:m50", Grounds.FLAT), new Try(Scene.CIRCLE, "krandal:m260", "solstice:f50", Grounds.HILLS),
                new Try(Scene.HIDE, "tempest:m50", "hyde:m25", Grounds.FLAT), new Try(Scene.HIDE, "hyde:m25", "krandal:m260", Grounds.TREES), new Try(Scene.GREET, "verdant:f50", "krandal:m260", Grounds.SLOPE),
                new Try(Scene.GREET, "krandal:m260", "krandal:f260", Grounds.FLAT)).parallelStream().forEach(t -> {
            var found = DuetTrial.run(t.scene, DuetTrial.Who.of(t.a), DuetTrial.Who.of(t.b), t.ground, 2);
            assertNotNull(found, t + "");
            assertTrue(found.into().deep() < .3, t + " " + found.into());
            assertTrue(found.jump().deep() < 16, t + " " + found.jump());
            assertTrue(found.bytes() < 60_000, t + " " + found.bytes());
        });
    }
    /** Nor do two that are not of one kind. */
    @Test void norDoTwoOfDifferentKinds() {
        record Try(Scene scene, String a, String b, Grounds ground, int seed) {}
        List.of(new Try(Scene.PLAY, "tempest:m50", "hyde:f25", Grounds.TREES, 1), new Try(Scene.PLAY, "hyde:m25", "krandal:f260", Grounds.FLAT, 1), new Try(Scene.PLAY, "solstice:f50", "krandal:m260", Grounds.HILLS, 1),
                new Try(Scene.SLEEP, "hyde:m25", "boreal:f50", Grounds.FLAT, 2), new Try(Scene.SLEEP, "krandal:m260", "hyde:f25", Grounds.SLOPE, 2), new Try(Scene.SLEEP, "verdant:f50", "krandal:m260", Grounds.FLAT, 2),
                new Try(Scene.CONSOLE, "krandal:f260", "hyde:m25", Grounds.HILLS, 1), new Try(Scene.CONSOLE, "hyde:f25", "tempest:m50", Grounds.TREES, 1), new Try(Scene.CONSOLE, "solstice:m50", "krandal:f260", Grounds.SLOPE, 1),
                new Try(Scene.ASK, "verdant:f50", "hyde:m25", Grounds.FLAT, 1), new Try(Scene.ASK, "krandal:m260", "solstice:f50", Grounds.FLAT, 1), new Try(Scene.ASK, "hyde:m25", "krandal:f260", Grounds.SLOPE, 1)).parallelStream().forEach(t -> {
            var found = DuetTrial.run(t.scene, DuetTrial.Who.of(t.a), DuetTrial.Who.of(t.b), t.ground, t.seed);
            assertNotNull(found, t + "");
            assertTrue(found.into().deep() < .5, t + " " + found.into());
            assertTrue(found.jump().deep() < 16, t + " " + found.jump());
            assertTrue(found.bytes() < 60_000, t + " " + found.bytes());
        });
    }
}
