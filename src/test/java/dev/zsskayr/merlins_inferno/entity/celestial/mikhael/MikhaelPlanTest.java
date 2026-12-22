package dev.zsskayr.merlins_inferno.entity.celestial.mikhael;

import static dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelMoves.*;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;

import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelPlan.Stance;
import dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelPlan.Wish;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Director;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef.Flag;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Pressure;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Situation;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.TargetRead;

/** How Mikha'el spends a fight: not which blow fits a moment, but what a few minutes of them add up to. */
class MikhaelPlanTest {
    private static final Set<String> FISTS = Set.of(ONSLAUGHT_1, BREAKER, REPRISAL);
    private static final Set<String> LIGHT = Set.of(VOLLEY, VOLLEY_AIR, ORBS, BEAM, REBUKE, REBUKE_AIR, WRATH, VERDICT);

    private static Situation at(double gap, int phase, boolean airborne) {
        return MikhaelMovesTest.situation(gap, 0, phase, airborne, TargetRead.View.NONE);
    }

    // --- the stances ---

    @Test
    void heOpensWithLightWhenGivenTheRoom() {
        MikhaelPlan far = new MikhaelPlan(), near = new MikhaelPlan();
        far.update(at(12, 1, false), 0, true, new SplittableRandom(1));
        near.update(at(2, 1, false), 0, true, new SplittableRandom(1));
        assertEquals(Stance.RANGE, far.stance());
        assertEquals(Stance.PRESS, near.stance());
    }

    @Test
    void noStanceOutlastsItsChains() {
        for (int phase = 1; phase <= 3; phase++) {
            for (Stance stance : new Stance[] {Stance.PRESS, Stance.RANGE}) {
                for (long seed = 0; seed < 40; seed++) {
                    MikhaelPlan plan = MikhaelPlan.in(stance, phase);
                    for (int i = 0; i < plan.budget(); i++) {
                        assertEquals(Wish.NOTHING, plan.update(at(6, phase, false), i, true, new SplittableRandom(seed)), "mid-stance, with room");
                        assertEquals(stance, plan.stance());
                        plan.chainEnded(i);
                    }
                    Wish wish = plan.update(at(6, phase, false), 10, true, new SplittableRandom(seed));
                    assertTrue(wish == Wish.TAKE_OFF || plan.stance() != stance, stance + " went on past its chains in phase " + phase);
                }
            }
        }
    }

    @Test
    void whoeverCrowdsHimWhileHeConjuresIsGivenRoomByHisWings() {
        MikhaelPlan plan = MikhaelPlan.in(Stance.RANGE, 1);
        assertEquals(Wish.HOP_BACK, plan.update(at(2, 1, false), 0, true, new SplittableRandom(1)));
        assertEquals(Wish.NOTHING, plan.update(at(8, 1, false), 1, true, new SplittableRandom(1)));
        assertEquals(Wish.NOTHING, MikhaelPlan.in(Stance.PRESS, 1).update(at(2, 1, false), 0, true, new SplittableRandom(1)), "Pressing, close is where he wants them");
    }

    @Test
    void heFliesOnlyWithRoomOverheadAndOwesTheGroundBetweenFlights() {
        for (int phase = 1; phase <= 3; phase++) {
            for (long seed = 0; seed < 60; seed++) {
                SplittableRandom random = new SplittableRandom(seed);
                MikhaelPlan roofed = MikhaelPlan.in(Stance.PRESS, phase);
                for (int i = 0; i < 400; i++) {
                    roofed.chainEnded(i * 60L);
                    assertNotEquals(Wish.TAKE_OFF, roofed.update(at(3, phase, false), i * 60L, false, random), "Under a roof he stays down");
                }
                // A flight, a landing, and then every chance to fly again at once.
                MikhaelPlan plan = MikhaelPlan.in(Stance.SKY, phase);
                plan.update(at(8, phase, true), 0, false, random);
                long landed = 500;
                plan.update(at(3, phase, false), landed, true, random);
                assertEquals(Stance.PRESS, plan.stance(), "He comes down to fight");
                for (long now = landed; now < landed + MikhaelPlan.GROUND_BETWEEN_FLIGHTS[phase - 1]; now += 10) {
                    plan.chainEnded(now);
                    plan.chainEnded(now);
                    plan.chainEnded(now);
                    assertNotEquals(Wish.TAKE_OFF, plan.update(at(3, phase, false), now, true, random), "Back in the air " + (now - landed) + " ticks after landing");
                }
            }
        }
    }

    @Test
    void aFlightEndsByItselfAndNothingIsThrownOnTheWayDown() {
        MikhaelPlan plan = MikhaelPlan.in(Stance.SKY, 2);
        SplittableRandom random = new SplittableRandom(3);
        MoveDef volley = SET.get(VOLLEY_AIR);
        assertEquals(Wish.NOTHING, plan.update(at(8, 2, true), 10, false, random));
        assertEquals(1, plan.weight(volley, at(8, 2, true), 10));
        for (int i = 0; i < plan.budget(); i++) plan.chainEnded(15);
        assertEquals(Wish.COME_DOWN, plan.update(at(8, 2, true), 20, false, random));
        assertEquals(0, plan.weight(volley, at(8, 2, true), 20));
        MikhaelPlan idle = MikhaelPlan.in(Stance.SKY, 2);
        assertEquals(Wish.NOTHING, idle.update(at(8, 2, true), MikhaelPlan.PATIENCE - 1, false, random));
        assertEquals(Wish.COME_DOWN, idle.update(at(8, 2, true), MikhaelPlan.PATIENCE, false, random), "With nothing worth throwing he does not hang there");
        idle.stayUp(2, 1000);
        assertEquals(Wish.NOTHING, idle.update(at(8, 2, true), 1001, false, random), "With no ground to come down to it starts over");
    }

    @Test
    void heDoesNotStandAndStareWhileHisLightComesBack() {
        MikhaelPlan plan = MikhaelPlan.in(Stance.RANGE, 1);
        SplittableRandom random = new SplittableRandom(5);
        assertEquals(Wish.NOTHING, plan.update(at(8, 1, false), MikhaelPlan.PATIENCE - 1, false, random));
        assertEquals(Stance.RANGE, plan.stance());
        plan.update(at(8, 1, false), MikhaelPlan.PATIENCE, false, random);
        assertEquals(Stance.PRESS, plan.stance(), "Nothing to throw: he goes in");
        MikhaelPlan pressing = MikhaelPlan.in(Stance.PRESS, 1);
        pressing.update(at(8, 1, false), 5000, false, random);
        assertEquals(Stance.PRESS, pressing.stance(), "Walking someone down takes as long as it takes");
    }

    @Test
    void theSecondPhaseOpensOverhead() {
        MikhaelPlan plan = MikhaelPlan.in(Stance.PRESS, 2);
        plan.demandSky();
        assertEquals(Wish.TAKE_OFF, plan.update(at(3, 2, false), 0, true, new SplittableRandom(1)));
        assertNotEquals(Wish.TAKE_OFF, plan.update(at(3, 2, false), 1, false, new SplittableRandom(1)), "unless there is no sky over him");
    }

    @Test
    void aStanceWeighsAndNeverForbidsOnTheGround() {
        Situation close = at(3, 2, false);
        for (Stance stance : new Stance[] {Stance.PRESS, Stance.RANGE}) {
            MikhaelPlan plan = MikhaelPlan.in(stance, 2);
            for (MoveDef move : SET.openers()) assertTrue(plan.weight(move, close, 0) > 0, stance + " forbids " + move.name);
        }
        MikhaelPlan press = MikhaelPlan.in(Stance.PRESS, 2), range = MikhaelPlan.in(Stance.RANGE, 2);
        assertTrue(press.weight(SET.get(ONSLAUGHT_1), close, 0) > range.weight(SET.get(ONSLAUGHT_1), close, 0));
        assertTrue(press.weight(SET.get(VOLLEY), close, 0) < range.weight(SET.get(VOLLEY), close, 0));
    }

    // --- minutes of it ---

    /** What a simulated fight came to. */
    private record Tally(Map<String, Integer> openers, int flights, long airTicks, long ticks) {
        int count(Set<String> names) {
            int total = 0;
            for (String name : names) total += openers.getOrDefault(name, 0);
            return total;
        }

        int offensive() {
            int total = 0;
            for (Map.Entry<String, Integer> entry : openers.entrySet()) if (SET.get(entry.getKey()).is(Flag.OFFENSIVE)) total += entry.getValue();
            return total;
        }
    }

    /**
     * The plan, the director and every move's own fit, run against a target that does one thing: stays {@code keeps}
     * blocks away, walking back to that distance at five blocks a second whenever he moves it. Links are left out, so
     * every chain here is its opener.
     */
    private static Tally fight(int phase, double keeps, long seed, int ticks) {
        SplittableRandom random = new SplittableRandom(seed);
        MikhaelPlan plan = new MikhaelPlan();
        Director director = new Director();
        Map<String, Integer> openers = new HashMap<>();
        double gap = keeps;
        boolean air = false;
        int flights = 0;
        long now = 0, airTicks = 0;
        while (now < ticks) {
            Situation s = at(air ? MikhaelTuning.SKY_DISTANCE - 1.1 : gap, phase, air);
            Wish wish = plan.update(s, now, true, random);
            long spent;
            if (wish == Wish.TAKE_OFF) {
                air = true;
                flights++;
                spent = SET.get(TAKEOFF).end + Pressure.minBreather(phase) / 2;
            } else if (wish == Wish.HOP_BACK && director.ready(SET.get(WING_HOP), now)) {
                director.started(SET.get(WING_HOP), now);
                gap += 6;
                // He lands already conjuring: no time for the target to close.
                now += 18;
                continue;
            } else if (wish == Wish.COME_DOWN) {
                MoveDef wrath = SET.get(WRATH);
                if (plan.dives() && director.ready(wrath, now)) {
                    director.started(wrath, now);
                    openers.merge(WRATH, 1, Integer::sum);
                    plan.chainEnded(now + wrath.end);
                    spent = wrath.end + Pressure.breather(phase, random);
                    gap = 2;
                } else {
                    spent = 40 + SET.get(LANDING).end + Pressure.minBreather(phase) / 2;
                    gap = MikhaelTuning.LOW_DISTANCE;
                }
                airTicks += spent;
                air = false;
                now += spent;
                gap = settle(gap, keeps, spent);
                continue;
            } else {
                long at = now;
                MoveDef chosen = director.choose(SET, s, now, random, move -> plan.weight(move, s, at));
                if (chosen == null) {
                    spent = 5;
                    // Pressing, he walks his target down.
                    if (!air && plan.stance() == Stance.PRESS) gap = Math.max(2, gap - 6.2 / 20 * spent);
                } else {
                    director.started(chosen, now);
                    openers.merge(chosen.name, 1, Integer::sum);
                    spent = chosen.end;
                    if (chosen.is(Flag.OFFENSIVE)) {
                        plan.chainEnded(now + spent);
                        spent += Pressure.breather(phase, random);
                    }
                    switch (chosen.name) {
                        case DASH -> gap = 2;
                        case WING_HOP -> gap += 6;
                        case WRATH -> {
                            air = false;
                            gap = 2;
                        }
                        case VERDICT -> {
                            spent += 257;
                            gap = 2;
                        }
                        default -> {
                        }
                    }
                }
            }
            if (air) airTicks += spent;
            now += spent;
            if (!air) gap = settle(gap, keeps, spent);
        }
        return new Tally(openers, flights, airTicks, now);
    }

    /** The target walking back to the distance it likes. */
    private static double settle(double gap, double keeps, long ticks) {
        double walked = 5.0 / 20 * ticks;
        return gap > keeps ? Math.max(keeps, gap - walked) : Math.min(keeps, gap + walked);
    }

    @Test
    void againstSomeoneInHisFaceHeIsStillAnArchangel() {
        for (int phase = 1; phase <= 3; phase++) {
            for (long seed = 0; seed < 12; seed++) {
                Tally tally = fight(phase, 2, seed, 20 * 60 * 5);
                String told = "phase " + phase + " seed " + seed + ": " + tally;
                int fists = tally.count(FISTS), light = tally.count(LIGHT), all = tally.offensive();
                assertTrue(fists <= all * .5, "More than half fists. " + told);
                assertTrue(fists >= all * .1, "He forgot his fists. " + told);
                assertTrue(light >= all * .4, "Too little light. " + told);
                assertTrue(tally.flights() >= 3, "He barely flew. " + told);
                double inAir = (double) tally.airTicks() / tally.ticks();
                assertTrue(inAir >= .1 && inAir <= .5, "In the air " + Math.round(inAir * 100) + "% of the fight. " + told);
                // The ray wants five blocks of room, which this target only gives him when his wings take it.
                for (String name : Set.of(VOLLEY, ORBS, VOLLEY_AIR, REBUKE_AIR)) {
                    assertTrue(tally.openers().getOrDefault(name, 0) > 0, "Never used " + name + ". " + told);
                }
            }
        }
    }

    @Test
    void againstSomeoneWhoKeepsAwayHeClosesConjuresAndFlies() {
        for (int phase = 1; phase <= 3; phase++) {
            for (long seed = 0; seed < 12; seed++) {
                Tally tally = fight(phase, 13, seed, 20 * 60 * 5);
                String told = "phase " + phase + " seed " + seed + ": " + tally;
                assertTrue(tally.count(LIGHT) >= tally.offensive() * .4, "Too little light. " + told);
                assertTrue(tally.count(Set.of(DASH, AERIAL_DASH, WRATH, VERDICT)) >= 8, "He never ran them down. " + told);
                assertTrue(tally.flights() >= 3, "He barely flew. " + told);
                assertTrue(phase == 1 || tally.openers().getOrDefault(BEAM, 0) > 0, "With all that room, never the ray. " + told);
                assertFalse(tally.openers().isEmpty());
            }
        }
    }
}
