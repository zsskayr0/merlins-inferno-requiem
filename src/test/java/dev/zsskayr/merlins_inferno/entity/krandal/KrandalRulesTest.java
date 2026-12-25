package dev.zsskayr.merlins_inferno.entity.krandal;

import static dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits.*;
import static dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Trait;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeTuning;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalAttack.Situation;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Drive;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Medium;
import java.util.EnumSet;
import java.util.List;
import org.junit.jupiter.api.Test;

/** Traits, breath, movement and the choice of blow, measured on the code the game runs. */
class KrandalRulesTest {
    private static KrandalTuning tuning(Trait... traits) { return new KrandalTuning(StatSheet.of(List.of(traits))); }

    // ---- individuality

    @Test void theKrandalTakesTheSameSixteenTraitsAsTheHyde() {
        assertEquals(CreatureTraits.forSpecies(HYDE), CreatureTraits.forSpecies(KRANDAL));
        assertEquals(16, CreatureTraits.forSpecies(KRANDAL).size());
        assertEquals(5, Personality.values().length);
    }

    @Test void relentlessMakesTheRollCheaperAsItMakesTheHydesChargeCheaper() {
        assertEquals(ROLL_COST, BASE.rollCost());
        KrandalTuning relentless = tuning(RELENTLESS);
        assertTrue(relentless.rollCost() < ROLL_COST);
        // The same share off, for both animals.
        HydeTuning hyde = new HydeTuning(StatSheet.of(List.of(RELENTLESS)));
        assertEquals(hyde.chargeCost() / (double) HydeTuning.BASE_CHARGE_COST, relentless.rollCost() / (double) ROLL_COST, .01);
        // No trait without the charge's cost touches it.
        for (Trait t : CreatureTraits.forSpecies(KRANDAL))
            if (!t.effects().containsKey(CreatureStat.CHARGE_COST)) assertEquals(ROLL_COST, tuning(t).rollCost(), t.id());
    }

    @Test void everyTraitChangesSomethingTheKrandalUses() {
        double[] base = readings(BASE);
        for (Trait t : CreatureTraits.forSpecies(KRANDAL)) {
            double[] now = readings(tuning(t));
            boolean moved = false;
            for (int i = 0; i < base.length; i++) moved |= Math.abs(base[i] - now[i]) > 1e-9;
            assertTrue(moved, t.id());
        }
    }

    private static double[] readings(KrandalTuning t) {
        var s = t.sheet();
        return new double[]{t.capacity(), t.rollCost(), t.speed(), t.acceleration(), t.braking(), t.turn(), t.keep(GLIDE_KEEP),
                t.landPace(), t.locomotion(), t.vertical(), t.breach(), t.recovery(), t.healing(), t.strength(),
                s.apply(CreatureStat.MAX_HEALTH, MAX_HEALTH), s.apply(CreatureStat.ARMOR_TOUGHNESS, TOUGHNESS),
                s.apply(CreatureStat.KNOCKBACK_RESISTANCE, KNOCKBACK_RESISTANCE)};
    }

    // ---- breath

    @Test void cruisingInLavaIsFreeAndRunningOnLandIsNot() {
        KrandalEffort effort = new KrandalEffort();
        for (int i = 0; i < 400; i++) effort.tick(false, false, false, SWIM, false);
        assertEquals(effort.capacity(), effort.reserve());
        for (int i = 0; i < 100; i++) effort.tick(true, true, false, LAND_SPRINT, false);
        int land = effort.capacity() - effort.reserve();
        KrandalEffort swim = new KrandalEffort();
        for (int i = 0; i < 100; i++) swim.tick(false, true, false, SWIM_FAST, false);
        assertTrue(land > 2 * (swim.capacity() - swim.reserve()));
    }

    @Test void spentItRefusesTheRollUntilItHasAFifthBack() {
        KrandalEffort effort = new KrandalEffort();
        while (effort.reserve() > 0) effort.tick(true, true, false, LAND_SPRINT, false);
        assertTrue(effort.winded());
        assertFalse(effort.spend(BASE.rollCost()));
        int ticks = 0;
        while (effort.winded() && ticks++ < 4000) effort.tick(false, false, false, 0, false);
        assertFalse(effort.winded());
        assertTrue(effort.reserve() >= effort.capacity() / 5);
        assertTrue(effort.spend(BASE.rollCost()));
    }

    @Test void aTrustedRiderDrivesItPastEmptyAtTheCostOfHealth() {
        KrandalEffort effort = new KrandalEffort();
        while (effort.reserve() > 0) effort.tick(false, true, false, SWIM_FAST, false);
        effort.pushable(true);
        assertFalse(effort.winded());
        effort.collect();
        assertTrue(effort.spend(BASE.rollCost()));
        assertTrue(effort.collect() > 0);
    }

    @Test void breathSurvivesSavingAndAChangeOfCapacity() {
        KrandalEffort effort = new KrandalEffort();
        effort.spend(1000);
        KrandalEffort loaded = new KrandalEffort();
        loaded.initialize(tuning(TIRELESS));
        loaded.load(effort.save());
        assertEquals(effort.share(), loaded.share(), .01);
    }

    // ---- movement

    private static KrandalLocomotion run(Medium medium, Drive drive, int ticks) {
        KrandalLocomotion l = new KrandalLocomotion();
        for (int i = 0; i < ticks; i++) l.step(drive, medium, BASE, false, 1);
        return l;
    }

    private static Drive ahead(boolean sprint) { return new Drive(1, 0, sprint, false, false, false, false); }

    @Test void itIsFarQuickerInLavaThanOnLand() {
        assertEquals(WALK, run(Medium.LAND, ahead(false), 200).pace(), 1e-6);
        assertEquals(LAND_SPRINT, run(Medium.LAND, ahead(true), 200).pace(), 1e-6);
        assertEquals(SWIM, run(Medium.DEEP, ahead(false), 200).pace(), 1e-6);
        assertEquals(SWIM_FAST, run(Medium.DEEP, ahead(true), 200).pace(), 1e-6);
        assertTrue(SWIM_FAST > 3 * LAND_SPRINT);
        // And it gets there sooner.
        assertTrue(run(Medium.DEEP, ahead(true), 10).pace() > 3 * run(Medium.LAND, ahead(true), 10).pace());
    }

    @Test void theLandGaitsMatchTheStridesOfTheirClips() {
        assertEquals(KrandalClip.WALK_SLOW.pace(), CREEP, CREEP * .35);
        assertEquals(KrandalClip.WALK.pace(), WALK, WALK * .45);
        assertEquals(KrandalClip.SPRINT.pace(), LAND_SPRINT, LAND_SPRINT * .45);
    }

    @Test void theBurstThrowsItPastTheFastSwimThenRests() {
        KrandalLocomotion l = run(Medium.DEEP, ahead(true), 100);
        assertTrue(l.burst(Medium.DEEP));
        l.step(ahead(true), Medium.DEEP, BASE, false, 1);
        assertTrue(l.pace() > SWIM_FAST * 1.25 && l.pace() <= BURST);
        assertFalse(l.burst(Medium.DEEP));
        for (int i = 0; i < BURST_COOLDOWN + BURST_TICKS; i++) l.step(ahead(true), Medium.DEEP, BASE, false, 1);
        assertEquals(SWIM_FAST, l.pace(), .02);
        assertTrue(l.burstReady());
        assertFalse(new KrandalLocomotion().burst(Medium.LAND));
    }

    @Test void lettingGoItGlidesAndBrakingStopsIt() {
        KrandalLocomotion glide = run(Medium.DEEP, ahead(true), 100);
        Drive nothing = Drive.idle(0), brake = new Drive(0, 0, false, false, true, false, false);
        KrandalLocomotion braked = run(Medium.DEEP, ahead(true), 100);
        for (int i = 0; i < 20; i++) {
            glide.step(nothing, Medium.DEEP, BASE, false, 1);
            braked.step(brake, Medium.DEEP, BASE, false, 1);
        }
        assertTrue(glide.pace() > SWIM_FAST * .7);
        // The brake takes it down steadily, not at a stroke: well slowed by now, stopped a little later.
        assertTrue(braked.pace() < glide.pace() * .5);
        for (int i = 0; i < 20; i++) braked.step(brake, Medium.DEEP, BASE, false, 1);
        assertEquals(0, braked.pace(), 1e-6);
    }

    @Test void aReversalAtSpeedIsOneSnapTurnThatKeepsThePace() {
        KrandalLocomotion l = run(Medium.DEEP, ahead(true), 100);
        Drive back = new Drive(1, 170, true, false, false, false, false);
        l.step(back, Medium.DEEP, BASE, false, 1);
        assertEquals(1, l.snapStarted());
        int ticks = 1;
        while (l.snapping() && ticks++ < 40) {
            l.step(back, Medium.DEEP, BASE, false, 1);
            assertEquals(0, l.snapStarted());
        }
        assertTrue(ticks <= SNAP_TICKS + 1);
        assertEquals(170, l.yaw(), 2.5);
        assertTrue(l.pace() > SWIM_FAST * .75);
        // On land it walks round instead.
        KrandalLocomotion land = run(Medium.LAND, ahead(true), 200);
        land.step(back, Medium.LAND, BASE, false, 1);
        assertEquals(0, land.snapStarted());
        for (int i = 0; i < 20; i++) land.step(back, Medium.LAND, BASE, false, 1);
        assertTrue(land.pace() <= CREEP + 1e-6 || Math.abs(KrandalLocomotion.wrap(170 - land.yaw())) <= 60);
    }

    @Test void itRisesDivesAndBreachesOnlyAtSpeed() {
        Drive up = new Drive(1, 0, false, false, false, true, false), down = new Drive(1, 0, false, false, false, false, true);
        assertEquals(ASCEND, run(Medium.DEEP, up, 60).lift(), 1e-6);
        assertEquals(-DIVE, run(Medium.DEEP, down, 60).lift(), 1e-6);
        assertEquals(0, run(Medium.DEEP, ahead(false), 60).lift(), 1e-6);
        assertFalse(run(Medium.SURFACE, up, 60).breached());
        KrandalLocomotion fast = run(Medium.DEEP, ahead(true), 100);
        fast.step(new Drive(1, 0, true, false, false, true, false), Medium.SURFACE, BASE, false, 1);
        assertTrue(fast.breached());
        assertEquals(BREACH_LIFT, fast.lift(), 1e-6);
    }

    @Test void theViewsTiltClimbsAndDivesItAndTheKeysStillRule() {
        Drive climb = new Drive(1, 0, false, false, false, false, false, 1);
        Drive sink = new Drive(1, 0, false, false, false, false, false, -1);
        Drive half = new Drive(1, 0, false, false, false, false, false, .5F);
        // The line it swims is the line of the view: the pace it has, at that many degrees.
        assertEquals(SWIM * Math.sin(Math.toRadians(TILT_CLIMB)), run(Medium.DEEP, climb, 100).lift(), 1e-6);
        assertEquals(-SWIM * Math.sin(Math.toRadians(TILT_CLIMB)), run(Medium.DEEP, sink, 100).lift(), 1e-6);
        assertEquals(SWIM * Math.sin(Math.toRadians(TILT_CLIMB / 2)), run(Medium.DEEP, half, 100).lift(), 1e-6);
        // Standing still, looking up or down moves nothing.
        assertEquals(0, run(Medium.DEEP, new Drive(0, 0, false, false, false, false, false, 1), 60).lift(), 1e-6);
        // A key held is the last word, whatever the view says.
        assertEquals(ASCEND, run(Medium.DEEP, new Drive(1, 0, false, false, false, true, false, -1), 100).lift(), 1e-6);
        // Looking up alone never throws it out of the lava.
        assertFalse(run(Medium.SURFACE, new Drive(1, 0, true, false, false, false, false, 1), 100).breached());
    }

    @Test void theHeldRollBurnsBreathUntilThereIsNoneAndRelentlessBurnsLess() {
        assertEquals(300, MAX_HEALTH);
        assertEquals(3200, STAMINA);
        KrandalEffort effort = new KrandalEffort();
        effort.initialize(BASE);
        assertTrue(effort.spend(BASE.rollCost()));
        int ticks = 0;
        while (effort.burn(ROLL_BURN * BASE.rollBurn()) && ticks < 10_000) ticks++;
        assertEquals((STAMINA - ROLL_COST) / ROLL_BURN, ticks, 2);
        assertFalse(effort.spend(BASE.rollCost()));
        assertTrue(tuning(RELENTLESS).rollBurn() < BASE.rollBurn());
        // The closer the two are, the longer a rider's stomach lasts; bonded, it never turns.
        for (int stage = 1; stage < 4; stage++) assertTrue(queasyAfter(stage) > queasyAfter(stage - 1));
        assertEquals(-1, queasyAfter(4));
    }

    @Test void windedItNeitherRunsNorSwimsFast() {
        KrandalLocomotion land = new KrandalLocomotion(), lava = new KrandalLocomotion();
        for (int i = 0; i < 200; i++) {
            land.step(ahead(true), Medium.LAND, BASE, true, 1);
            lava.step(ahead(true), Medium.DEEP, BASE, true, 1);
        }
        assertEquals(WALK, land.pace(), 1e-6);
        assertEquals(SWIM, lava.pace(), 1e-6);
        assertFalse(land.hard() || lava.hard());
    }

    @Test void traitsReachTheWater() {
        KrandalLocomotion quick = new KrandalLocomotion(), slow = new KrandalLocomotion();
        KrandalTuning explosive = tuning(EXPLOSIVE), sluggish = tuning(SLUGGISH);
        for (int i = 0; i < 6; i++) {
            quick.step(ahead(true), Medium.DEEP, explosive, false, 1);
            slow.step(ahead(true), Medium.DEEP, sluggish, false, 1);
        }
        assertTrue(quick.pace() > slow.pace());
    }

    // ---- the choice of blow

    private static Situation at(double ahead, double aside, Medium medium, double roll) {
        return new Situation(ahead, aside, .3, medium, false, false, 1, 1, 1, Personality.BOLD, true, roll);
    }

    @Test void whereTheTargetStandsDecidesTheBlow() {
        assertEquals(KrandalAttack.BITE, KrandalAttack.choose(at(5.4, 0, Medium.LAND, .5)));
        assertEquals(KrandalAttack.BITE_HEAVY, KrandalAttack.choose(at(5.4, 0, Medium.LAND, .95)));
        assertEquals(KrandalAttack.BITE_SIDE_LEFT, KrandalAttack.choose(at(4, -3.4, Medium.LAND, .99)));
        assertEquals(KrandalAttack.BITE_SIDE_RIGHT, KrandalAttack.choose(at(4, 3.4, Medium.LAND, .99)));
        assertEquals(KrandalAttack.TAIL_WHIP_LEFT, KrandalAttack.choose(at(-5, -2.6, Medium.LAND, .99)));
        assertEquals(KrandalAttack.TAIL_WHIP_RIGHT, KrandalAttack.choose(at(-5, 2.6, Medium.LAND, .99)));
        assertEquals(KrandalAttack.LUNGE_BITE, KrandalAttack.choose(at(8.5, 0, Medium.LAND, .1)));
        assertEquals(KrandalAttack.SWIM_BITE, KrandalAttack.choose(at(5.4, 0, Medium.DEEP, .5)));
        assertNull(KrandalAttack.choose(at(30, 0, Medium.LAND, .1)));
    }

    @Test void surroundingsTemperAndBreathDecideTheRest() {
        Situation crowd = new Situation(3, 3, .3, Medium.LAND, false, false, 4, 1, 1, Personality.BOLD, true, .1);
        assertEquals(KrandalAttack.TAIL_SPIN, KrandalAttack.choose(crowd));
        Situation above = new Situation(5.4, 0, .3, Medium.DEEP, true, false, 1, 1, 1, Personality.CALM, true, .5);
        assertEquals(KrandalAttack.AMBUSH, KrandalAttack.choose(above));
        Situation small = new Situation(5.4, 0, .3, Medium.LAND, false, true, 1, 1, 1, Personality.AGGRESSIVE, true, .1);
        assertEquals(KrandalAttack.SEIZE, KrandalAttack.choose(small));
        Situation held = new Situation(5.4, 0, .3, Medium.LAND, false, true, 1, 1, 1, Personality.AGGRESSIVE, false, .1);
        assertEquals(KrandalAttack.BITE, KrandalAttack.choose(held));
        // Out of breath it only snaps.
        Situation spent = new Situation(5.4, 0, .3, Medium.LAND, false, true, 4, .05, 1, Personality.AGGRESSIVE, true, .99);
        assertEquals(KrandalAttack.BITE, KrandalAttack.choose(spent));
        // The eager lunge where the wary wait.
        Situation far = new Situation(8.5, 0, .3, Medium.LAND, false, false, 1, 1, 1, Personality.AGGRESSIVE, true, .6);
        assertEquals(KrandalAttack.LUNGE_BITE, KrandalAttack.choose(far));
        Situation wary = new Situation(8.5, 0, .3, Medium.LAND, false, false, 1, 1, 1, Personality.CAUTIOUS, true, .6);
        assertNull(KrandalAttack.choose(wary));
    }

    @Test void everyBlowIsChosenBySomethingAndTheRiderReachesThemAll() {
        var seen = EnumSet.noneOf(KrandalAttack.class);
        for (Medium medium : Medium.values())
            for (Personality p : Personality.values())
                for (double ahead = -9; ahead <= 12; ahead += .5)
                    for (double aside = -6; aside <= 6; aside += .5)
                        for (int flags = 0; flags < 8; flags++)
                            for (double roll = .05; roll < 1; roll += .15) {
                                Situation s = new Situation(ahead, aside, .4, medium, (flags & 1) != 0, (flags & 2) != 0,
                                        (flags & 4) != 0 ? 4 : 1, 1, 1, p, true, roll);
                                KrandalAttack chosen = KrandalAttack.choose(s);
                                if (chosen != null) seen.add(chosen);
                            }
        assertEquals(EnumSet.allOf(KrandalAttack.class), seen);
        var ridden = EnumSet.noneOf(KrandalAttack.class);
        for (Medium medium : Medium.values())
            for (double ahead = -9; ahead <= 12; ahead += .5)
                for (double aside = -6; aside <= 6; aside += .5)
                    for (int flags = 0; flags < 64; flags++) {
                        Situation s = new Situation(ahead, aside, .4, medium, (flags & 1) != 0, (flags & 2) != 0, 1, 1, 1,
                                Personality.CALM, true, .5);
                        ridden.add(KrandalAttack.mounted(s, (flags & 4) != 0, (flags & 8) != 0, (flags & 16) != 0, (flags & 32) != 0));
                    }
        assertEquals(EnumSet.allOf(KrandalAttack.class), ridden);
    }

    @Test void everyBlowLandsInsideItsClipOnItsCue() {
        for (KrandalAttack a : KrandalAttack.values()) {
            assertTrue(a.strike() > 0, a.name());
            assertTrue(a.strike() + a.window() <= a.clip.ticks, a.name());
            assertFalse(a.live(a.strike() - 1));
            assertTrue(a.live(a.strike()));
            assertFalse(a.live(a.strike() + a.window()));
            assertTrue(a.cost > 0 && a.cost < ROLL_COST, a.name());
        }
        // The roll's three passes fit its two turns.
        assertTrue(28 < KrandalClip.DEATH_ROLL_LEFT.ticks);
        assertEquals(KrandalClip.DEATH_ROLL_LEFT.ticks, KrandalClip.DEATH_ROLL_RIGHT.ticks);
    }
    /** One no server speaks for, as the Grimmorium's, has the size of the drawn model: it has to have its body too. */
    @Test void untilItIsToldItsAgeItIsTheDrawnOne() {
        assertEquals(260, KrandalAge.told(KrandalAge.drawnAge()) / 100.0, 1);
        assertFalse(KrandalAge.tadpole(KrandalAge.told(KrandalAge.YOUNGEST_MET * KrandalAge.DAY) / 100.0));
        assertEquals(0, KrandalAge.told(0));
        assertEquals(Integer.MAX_VALUE, KrandalAge.told(Long.MAX_VALUE / 100));
    }
    @Test void itComesOutATadpoleOfTwoBlocksAndEndsAtThirty() {
        assertEquals(2, KrandalAge.length(0), 1e-9);
        assertEquals(30, KrandalAge.length(KrandalAge.OLDEST), 1e-9);
        assertEquals(30, KrandalAge.length(5000), 1e-9);
        assertEquals(260, KrandalAge.drawnAge() / (double) KrandalAge.DAY, 1);
        assertEquals(1, KrandalAge.scale(KrandalAge.drawnAge(), false), 1e-6);
        assertEquals(.9, KrandalAge.scale(KrandalAge.drawnAge(), true), 1e-6);
        assertEquals(KrandalAge.scale(8 * KrandalAge.DAY, false), KrandalAge.scale(8 * KrandalAge.DAY, true), 1e-9);
        for (boolean female : new boolean[]{false, true}) for (double before = 0, day = 0; day <= 1000; day += .25) {
            double now = KrandalAge.scale(Math.round(day * KrandalAge.DAY), female);
            assertTrue(now >= before && (day == 0 || now - before < .02), "day " + day + " " + before + " -> " + now);
            before = now;
        }
        assertTrue(KrandalAge.tadpole(7.9) && !KrandalAge.tadpole(8));
    }

    @Test void aTamedOneShedsMoreTheOlderTheStageAndNothingBeforeItIsYoung() {
        int last = 0;
        for (KrandalAge.Stage stage : KrandalAge.Stage.values()) {
            int plates = KrandalAge.moult(stage);
            assertEquals(KrandalAge.rideable(stage.fromDay), plates > 0, stage.name());
            assertTrue(plates >= last, stage.name());
            last = plates;
        }
    }
}
