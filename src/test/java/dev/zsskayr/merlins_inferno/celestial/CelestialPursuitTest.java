package dev.zsskayr.merlins_inferno.celestial;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

import com.google.gson.JsonElement;
import com.mojang.serialization.JsonOps;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.celestial.CelestialPursuit.DayResult;

/** The Sin Counter's rules (handoff RC-C2), without the game. */
class CelestialPursuitTest {
    static final PursuitSettings S = PursuitSettings.DEFAULTS;
    static final UUID ALICE = UUID.nameUUIDFromBytes("alice".getBytes());
    static final UUID BOB = UUID.nameUUIDFromBytes("bob".getBytes());
    static final double ALWAYS = 0.0;
    static final double NEVER_ROLLS = 0.999;

    static CelestialPursuit enabledOnDay(long day) {
        CelestialPursuit p = new CelestialPursuit();
        assertTrue(p.addSins(ALICE, S.sinThreshold(), day, S));
        return p;
    }

    // --- settings ---

    @Test
    void curveFollowsTheHandoffThenStepsUpToTheCeiling() {
        assertEquals(0.03, S.chanceAfter(0), 1e-9);
        assertEquals(0.05, S.chanceAfter(1), 1e-9);
        assertEquals(0.10, S.chanceAfter(2), 1e-9);
        assertEquals(0.13, S.chanceAfter(3), 1e-9);
        assertEquals(0.17, S.chanceAfter(4), 1e-9);
        assertEquals(0.20, S.chanceAfter(5), 1e-9);
        assertEquals(0.23, S.chanceAfter(6), 1e-9);
        assertEquals(1.0, S.chanceAfter(1000), 1e-9, "no ceiling by default: it reaches 100%");
        PursuitSettings capped = new PursuitSettings(20, Map.of(), 1, List.of(0.03, 0.05), 0.5, 0.4, 25, 3, 0, 0, 96, 12000, 0, Set.of());
        assertEquals(0.4, capped.chanceAfter(5), 1e-9);
        assertEquals(0.0, capped.chanceAfter(-3) - 0.03, 1e-9, "negative days read as zero");
    }

    @Test
    void weightsAreProvisionalAndConfigurable() {
        assertEquals(20, S.sinThreshold());
        assertEquals(1, S.weightOf("merlins_inferno:sacred_cultist"));
        assertEquals(3, S.weightOf("merlins_inferno:sacred_priest"));
        assertEquals(2, S.weightOf("merlins_inferno:templar"));
        assertEquals(1, S.weightOf("othermod:zealot"), "a tagged entity without an entry weighs the default");
        Map<String, Integer> parsed = PursuitSettings.parseWeights(List.of("a:b=4", "broken", "c:d=x", " e:f = 2 "));
        assertEquals(Map.of("a:b", 4, "e:f", 2), parsed);
    }

    // --- sins ---

    @Test
    void sinsOnlySwitchThePursuitOnOnceAndForGood() {
        CelestialPursuit p = new CelestialPursuit();
        assertFalse(p.addSins(ALICE, 19, 5, S));
        assertFalse(p.enabled());
        assertTrue(p.addSins(BOB, 1, 5, S), "the threshold is world-wide");
        assertTrue(p.enabled());
        assertFalse(p.addSins(ALICE, 100, 5, S), "only the switching call reports it");
        assertEquals(0.03, p.currentChance(S), 1e-9, "more sins never raise the chance");
        p.clearSins();
        assertTrue(p.enabled(), "clearing the count never switches it off");
    }

    @Test
    void onlyContributorsAreSinners() {
        CelestialPursuit p = new CelestialPursuit();
        p.addSins(ALICE, 3, 0, S);
        assertTrue(p.isSinner(ALICE));
        assertFalse(p.isSinner(BOB));
        assertEquals(3, p.sinsOf(ALICE));
        assertFalse(p.addSins(BOB, 0, 0, S));
        assertFalse(p.isSinner(BOB), "a zero-weight kill makes nobody a sinner");
    }

    // --- the daily roll ---

    @Test
    void oneRollPerDayAndTheFirstComesTheDayAfterSwitchingOn() {
        CelestialPursuit p = enabledOnDay(10);
        assertEquals(DayResult.ALREADY_EVALUATED, p.evaluateDay(10, ALWAYS, 0, S));
        assertEquals(DayResult.QUIET, p.evaluateDay(11, NEVER_ROLLS, 0, S));
        assertEquals(DayResult.ALREADY_EVALUATED, p.evaluateDay(11, ALWAYS, 0, S), "relogs and re-ticks never re-roll the day");
        assertEquals(1, p.quietDays());
    }

    @Test
    void quietDaysClimbTheCurve() {
        CelestialPursuit p = enabledOnDay(0);
        double[] expected = {0.03, 0.05, 0.10, 0.13, 0.17, 0.20};
        for (int day = 1; day <= expected.length; day++) {
            assertEquals(expected[day - 1], p.currentChance(S), 1e-9);
            assertEquals(DayResult.QUIET, p.evaluateDay(day, NEVER_ROLLS, 0, S));
        }
    }

    @Test
    void theRollIsComparedWithTodaysChance() {
        CelestialPursuit p = enabledOnDay(0);
        assertEquals(DayResult.QUIET, p.evaluateDay(1, 0.03, 0, S), "a roll equal to the chance misses");
        assertEquals(DayResult.MANIFEST, p.evaluateDay(2, 0.049, 0, S), "day two's chance is 5%");
        assertTrue(p.pending());
        assertEquals(0.05, p.currentChance(S), 1e-9, "a roll alone never resets the chance: only a kill or a fall does");
    }

    @Test
    void neverTwoManifestationsAtOnce() {
        CelestialPursuit p = enabledOnDay(0);
        assertEquals(DayResult.MANIFEST, p.evaluateDay(1, ALWAYS, 100, S));
        int before = p.quietDays();
        assertEquals(DayResult.BUSY, p.evaluateDay(2, ALWAYS, 0, S), "pending: no roll");
        assertEquals(before, p.quietDays(), "a busy day is not a quiet day");
        assertTrue(p.pending());
        assertEquals(100, p.pendingSince(), "waiting never changes the original roll");
        assertFalse(p.forcePending(200));
        p.beginHunt(UUID.randomUUID(), ALICE, 300);
        assertFalse(p.pending());
        assertEquals(DayResult.BUSY, p.evaluateDay(3, ALWAYS, 0, S), "an angel is out: no roll");
        assertFalse(p.forcePending(400));
    }

    @Test
    void aRewoundClockNeverGrantsExtraRolls() {
        CelestialPursuit p = enabledOnDay(0);
        p.evaluateDay(5, NEVER_ROLLS, 0, S);
        assertEquals(DayResult.CLOCK_REWOUND, p.evaluateDay(2, ALWAYS, 0, S));
        assertEquals(DayResult.ALREADY_EVALUATED, p.evaluateDay(2, ALWAYS, 0, S));
        assertFalse(p.pending());
        assertEquals(DayResult.QUIET, p.evaluateDay(3, NEVER_ROLLS, 0, S));
    }

    @Test
    void nothingRollsWhileSwitchedOff() {
        CelestialPursuit p = new CelestialPursuit();
        assertEquals(DayResult.DISABLED, p.evaluateDay(1, ALWAYS, 0, S));
        assertEquals(0.0, p.currentChance(S));
    }

    // --- outcomes ---

    @Test
    void theAngelKillingItsPreyKeepsTheSameAngelAndResetsTheChance() {
        UUID gevriel = UUID.randomUUID();
        CelestialPursuit p = huntingAfterFourQuietDays(gevriel, 0);
        assertTrue(p.isHunter(gevriel));
        assertTrue(p.endHunt());
        assertTrue(p.enabled());
        assertEquals(CelestialStage.GEVRIEL, p.stage());
        assertEquals(0.03, p.currentChance(S), 1e-9);
        assertFalse(p.gevrielDefeated());
        assertTrue(p.hunted().isEmpty());
        assertEquals(DayResult.QUIET, p.evaluateDay(6, NEVER_ROLLS, 0, S), "the pursuit goes on");
    }

    @Test
    void defeatsMoveTheWholeWorldAlongTheSequence() {
        CelestialPursuit p = enabledOnDay(0);
        p.evaluateDay(1, ALWAYS, 0, S);
        p.beginHunt(UUID.randomUUID(), ALICE, 0);
        p.onDefeated(CelestialStage.GEVRIEL);
        assertTrue(p.gevrielDefeated());
        assertEquals(CelestialStage.MIKHAEL, p.stage());
        assertEquals(0.03, p.currentChance(S), 1e-9);
        assertTrue(p.hunter().isEmpty());

        p.evaluateDay(2, ALWAYS, 0, S);
        p.beginHunt(UUID.randomUUID(), BOB, 0);
        p.onDefeated(CelestialStage.MIKHAEL);
        assertTrue(p.mikhaelDefeated());
        assertEquals(CelestialStage.DONE, p.stage());
        assertEquals(0.0, p.currentChance(S));
        assertEquals(DayResult.DONE, p.evaluateDay(3, ALWAYS, 0, S), "no named angels after Mîkha'el");
        assertFalse(p.pending());
        assertFalse(p.forcePending(0));
    }

    @Test
    void aLateGevrielDefeatNeverSendsTheSequenceBack() {
        CelestialPursuit p = enabledOnDay(0);
        p.onDefeated(CelestialStage.GEVRIEL);
        p.onDefeated(CelestialStage.GEVRIEL);
        assertEquals(CelestialStage.MIKHAEL, p.stage());
        p.onDefeated(CelestialStage.MIKHAEL);
        p.onDefeated(CelestialStage.GEVRIEL);
        assertEquals(CelestialStage.DONE, p.stage());
    }

    @Test
    void resetGoesBackToBeforeTheFirstSin() {
        CelestialPursuit p = enabledOnDay(0);
        p.onDefeated(CelestialStage.GEVRIEL);
        p.reset();
        assertFalse(p.enabled());
        assertEquals(0, p.sins());
        assertFalse(p.isSinner(ALICE));
        assertEquals(CelestialStage.GEVRIEL, p.stage());
        assertFalse(p.gevrielDefeated());
        assertEquals(CelestialPursuit.NEVER, p.lastEvaluatedDay());
    }

    /** Reaches the 5th quiet day (17%) and has Gevri'el out hunting Alice since {@code at}. */
    static CelestialPursuit huntingAfterFourQuietDays(UUID hunter, long at) {
        CelestialPursuit p = enabledOnDay(0);
        for (int day = 1; day <= 4; day++) {
            p.evaluateDay(day, NEVER_ROLLS, 0, S);
        }
        assertEquals(DayResult.MANIFEST, p.evaluateDay(5, ALWAYS, at, S));
        assertTrue(p.mayDescend(at), "a fresh roll has no cooldown");
        p.beginHunt(hunter, ALICE, at);
        return p;
    }

    @Test
    void anInterruptionKeepsTheChanceAndBringsTheAngelBackAfterTheCooldown() {
        UUID gevriel = UUID.randomUUID();
        CelestialPursuit p = huntingAfterFourQuietDays(gevriel, 1000);
        double chance = p.currentChance(S);
        assertEquals(0.17, chance, 1e-9);
        assertTrue(p.interruptHunt(2000, 6000));
        assertTrue(p.pending(), "the same angel is pending again");
        assertTrue(p.hunter().isEmpty());
        assertTrue(p.hunted().isEmpty());
        assertEquals(CelestialStage.GEVRIEL, p.stage());
        assertEquals(chance, p.currentChance(S), 1e-9, "escape, logout, dimension change, time limit: the chance is untouched");
        assertFalse(p.mayDescend(7999), "not before the cooldown");
        assertTrue(p.mayDescend(8000));
        assertEquals(DayResult.BUSY, p.evaluateDay(6, ALWAYS, 0, S), "no new roll while it waits");
        assertFalse(p.interruptHunt(9000, 6000), "nothing to interrupt twice");
    }

    @Test
    void repeatedEscapesNeverWearThePursuitDown() {
        CelestialPursuit p = huntingAfterFourQuietDays(UUID.randomUUID(), 0);
        assertTrue(p.interruptHunt(0, 6000));
        long now = 0;
        for (int i = 0; i < 10; i++) {
            now += 10_000;
            assertTrue(p.mayDescend(now));
            p.beginHunt(UUID.randomUUID(), ALICE, now);
            p.interruptHunt(now + 100, 6000);
        }
        assertTrue(p.pending());
        assertEquals(0.17, p.currentChance(S), 1e-9);
        assertFalse(p.gevrielDefeated());
    }

    @Test
    void onlyAKillOrAFallResetsTheChance() {
        CelestialPursuit killed = huntingAfterFourQuietDays(UUID.randomUUID(), 0);
        killed.interruptHunt(10, 0);
        killed.beginHunt(UUID.randomUUID(), ALICE, 20);
        assertTrue(killed.endHunt());
        assertEquals(0.03, killed.currentChance(S), 1e-9, "the angel killed its prey");
        assertFalse(killed.pending(), "a kill ends the manifestation outright");
        assertEquals(CelestialStage.GEVRIEL, killed.stage());

        CelestialPursuit fell = huntingAfterFourQuietDays(UUID.randomUUID(), 0);
        fell.onDefeated(CelestialStage.GEVRIEL);
        assertEquals(0.03, fell.currentChance(S), 1e-9, "Mîkha'el's cycle starts from the beginning");
        assertEquals(CelestialStage.MIKHAEL, fell.stage());
        assertFalse(fell.pending());
    }

    @Test
    void aRestartDuringAHuntCannotShakeTheAngelOff() {
        UUID gevriel = UUID.randomUUID();
        CelestialPursuit p = huntingAfterFourQuietDays(gevriel, 500);
        // the server stops with the angel out: the save still names it
        CelestialPursuit loaded = CelestialPursuit.CODEC.parse(JsonOps.INSTANCE,
                CelestialPursuit.CODEC.encodeStart(JsonOps.INSTANCE, p).getOrThrow()).getOrThrow();
        assertTrue(loaded.isHunter(gevriel));
        // the angel is never saved, so the watchdog finds it missing and interrupts
        assertTrue(loaded.interruptHunt(900, 6000));
        CelestialPursuit again = CelestialPursuit.CODEC.parse(JsonOps.INSTANCE,
                CelestialPursuit.CODEC.encodeStart(JsonOps.INSTANCE, loaded).getOrThrow()).getOrThrow();
        assertTrue(again.pending());
        assertEquals(6900, again.retryAfter(), "the cooldown survives a second restart");
        assertFalse(again.mayDescend(6899));
        assertTrue(again.mayDescend(6900));
        assertEquals(0.17, again.currentChance(S), 1e-9);
    }

    // --- persistence ---

    @Test
    void everyFieldSurvivesASaveAndLoad() {
        CelestialPursuit p = enabledOnDay(7);
        p.addSins(BOB, 4, 7, S);
        for (int day = 8; day <= 10; day++) {
            p.evaluateDay(day, NEVER_ROLLS, 0, S);
        }
        p.onDefeated(CelestialStage.GEVRIEL);
        p.evaluateDay(11, NEVER_ROLLS, 0, S);
        p.evaluateDay(12, ALWAYS, 4242, S);
        UUID hunter = UUID.randomUUID();
        p.beginHunt(hunter, BOB, 5000);

        JsonElement json = CelestialPursuit.CODEC.encodeStart(JsonOps.INSTANCE, p).getOrThrow();
        CelestialPursuit loaded = CelestialPursuit.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(p.sins(), loaded.sins());
        assertEquals(p.contributions(), loaded.contributions());
        assertTrue(loaded.enabled());
        assertEquals(CelestialStage.MIKHAEL, loaded.stage());
        assertEquals(p.quietDays(), loaded.quietDays());
        assertEquals(12, loaded.lastEvaluatedDay());
        assertEquals(4242, loaded.pendingSince());
        assertEquals(p.retryAfter(), loaded.retryAfter());
        assertTrue(loaded.isHunter(hunter));
        assertEquals(BOB, loaded.hunted().orElseThrow());
        assertEquals(5000, loaded.manifestedAt());
        assertTrue(loaded.gevrielDefeated());
        assertFalse(loaded.mikhaelDefeated());
        assertEquals(DayResult.ALREADY_EVALUATED, loaded.evaluateDay(12, ALWAYS, 0, S), "a restart never re-rolls the day");
    }

    @Test
    void aPendingManifestationSurvivesARestartWithoutAnotherRoll() {
        CelestialPursuit p = enabledOnDay(0);
        p.evaluateDay(1, ALWAYS, 77, S);
        CelestialPursuit loaded = CelestialPursuit.CODEC.parse(JsonOps.INSTANCE,
                CelestialPursuit.CODEC.encodeStart(JsonOps.INSTANCE, p).getOrThrow()).getOrThrow();
        assertTrue(loaded.pending());
        assertEquals(77, loaded.pendingSince());
        assertEquals(DayResult.BUSY, loaded.evaluateDay(2, ALWAYS, 0, S));
    }

    @Test
    void anOldOrEmptySaveLoadsAsAFreshWorld() {
        CelestialPursuit loaded = CelestialPursuit.CODEC.parse(JsonOps.INSTANCE, new com.google.gson.JsonObject()).getOrThrow();
        assertFalse(loaded.enabled());
        assertEquals(CelestialStage.GEVRIEL, loaded.stage());
        assertEquals(CelestialPursuit.NEVER, loaded.lastEvaluatedDay());
    }

    @Test
    void aHandEditedSaveCannotPutTheStageBehindItsDefeats() {
        com.google.gson.JsonObject json = new com.google.gson.JsonObject();
        json.addProperty("mikhael_defeated", true);
        json.addProperty("current_target", "gevriel");
        CelestialPursuit loaded = CelestialPursuit.CODEC.parse(JsonOps.INSTANCE, json).getOrThrow();
        assertEquals(CelestialStage.DONE, loaded.stage());
    }
}
