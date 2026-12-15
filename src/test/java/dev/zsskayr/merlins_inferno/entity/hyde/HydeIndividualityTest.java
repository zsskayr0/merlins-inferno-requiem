package dev.zsskayr.merlins_inferno.entity.hyde;

import static dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.IndividualityWeights;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.StatSheet;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Trait;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Intent;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Motion;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

/** The individuality system measured on the same code the game runs: sheet, tuning, effort and locomotion. */
class HydeIndividualityTest {
    private static HydeTuning tuning(Trait... traits) { return new HydeTuning(StatSheet.of(List.of(traits))); }

    // ---- catalogue, rules, distribution

    @Test void catalogueIdsAreStableAndEveryTraitFitsTheHyde() {
        assertEquals(16, CreatureTraits.forSpecies(HYDE).size());
        assertEquals(10, CreatureTraits.forSpecies(HYDE).stream().filter(t -> !t.negative()).count());
        for (Trait t : CreatureTraits.all()) {
            assertSame(t, CreatureTraits.byId(t.id()));
            assertTrue(t.id().matches("[a-z_]+"));
            assertFalse(t.effects().isEmpty());
        }
        // A ground trait is not on offer to a species that flies.
        assertFalse(SUREFOOTED.fits("wyvern"));
        assertTrue(ATHLETIC.fits("wyvern"));
    }

    @Test void contradictoryPairsAndDuplicatesAreRefusedFromAnyDirection() {
        Trait[][] pairs = {{ROBUST, FRAGILE}, {ATHLETIC, EASILY_WINDED}, {POWERFUL, FRAIL}, {EXPLOSIVE, SLUGGISH},
                {NIMBLE, CLUMSY}, {SECOND_WIND, RESTLESS}};
        for (Trait[] p : pairs) {
            assertTrue(CreatureTraits.conflicts(p[0], p[1]) && CreatureTraits.conflicts(p[1], p[0]));
            assertFalse(CreatureTraits.compatible(List.of(p[0]), p[1], HYDE));
            assertEquals(List.of(p[1]), CreatureTraits.sanitize(List.of(p[1], p[0]), HYDE));
        }
        assertFalse(CreatureTraits.compatible(List.of(ATHLETIC), ATHLETIC, HYDE));
        assertFalse(CreatureTraits.compatible(List.of(ATHLETIC, TIRELESS), ROBUST, HYDE));
        assertTrue(CreatureTraits.compatible(List.of(ATHLETIC), TIRELESS, HYDE));
        assertEquals(List.of(ATHLETIC, TIRELESS), CreatureTraits.sanitize(List.of(ATHLETIC, ATHLETIC, TIRELESS, ROBUST), HYDE));
    }

    @Test void rollsGiveOneOrTwoValidTraitsLedByAStrengthInTheConfiguredProportions() {
        var weights = IndividualityWeights.DEFAULT;
        var random = RandomSource.create(42);
        int n = 40_000, two = 0, flawed = 0;
        Map<Personality, Integer> personalities = new EnumMap<>(Personality.class);
        Map<Trait, Integer> firsts = new HashMap<>();
        for (int i = 0; i < n; i++) {
            Individuality ind = weights.roll(HYDE, random);
            var traits = ind.traits();
            assertTrue(traits.size() >= MIN && traits.size() <= MAX);
            assertFalse(traits.getFirst().negative(), "the first trait is always a strength");
            assertEquals(traits, CreatureTraits.sanitize(traits, HYDE), "never a duplicate or contradiction");
            personalities.merge(ind.personality(), 1, Integer::sum);
            firsts.merge(traits.getFirst(), 1, Integer::sum);
            if (traits.size() == 2) two++;
            if (traits.stream().anyMatch(Trait::negative)) flawed++;
        }
        assertEquals(.40, two / (double)n, .01);
        assertEquals(.40 * .35, flawed / (double)n, .01);
        for (Personality p : Personality.values()) assertEquals(.2, personalities.get(p) / (double)n, .01);
        assertEquals(10, firsts.size());
        for (int count : firsts.values()) assertEquals(.1, count / (double)n, .01);
    }

    @Test void aZeroWeightTakesATraitOutOfTheDraw() {
        var weights = new IndividualityWeights(Map.of(Personality.CALM, 0), Map.of("athletic", 0, "fragile", 0), 1, 1);
        var random = RandomSource.create(7);
        for (int i = 0; i < 5000; i++) {
            var ind = weights.roll(HYDE, random);
            assertNotEquals(Personality.CALM, ind.personality());
            assertFalse(ind.has(ATHLETIC) || ind.has(FRAGILE));
        }
    }

    // ---- persistence and migration

    @Test void individualityRoundTripsAndInvalidSavesAreRepairedNotRerolled() {
        var ind = new Individuality(Personality.CURIOUS, List.of(ATHLETIC, TIRELESS));
        assertEquals(ind, Individuality.load(ind.save(), HYDE));
        assertEquals(ind, Individuality.decode(ind.encode(), HYDE));
        assertEquals(ind, Individuality.load(Individuality.load(ind.save(), HYDE).save(), HYDE), "idempotent");
        CompoundTag bad = new Individuality(Personality.BOLD, List.of(ROBUST)).save();
        var list = bad.getList("Traits", 8);
        list.add(net.minecraft.nbt.StringTag.valueOf("fragile"));
        list.add(net.minecraft.nbt.StringTag.valueOf("no_such_trait"));
        assertEquals(List.of(ROBUST), Individuality.load(bad, HYDE).traits());
        assertNull(Individuality.load(new CompoundTag(), HYDE), "nothing to read means migrate, not reroll");
    }

    @Test void oldTemperamentsKeepTheirMeaning() {
        assertEquals(Personality.CAUTIOUS, Personality.fromId("WARY"));
        assertEquals(Personality.CALM, Personality.fromId("CALM"));
        assertEquals("WARY", Personality.CAUTIOUS.legacyName());
        // One saved with no temper took it from its UUID among the old three; it still does.
        for (int i = 0; i < 50; i++) {
            UUID id = UUID.randomUUID();
            Personality[] old = {Personality.CALM, Personality.BOLD, Personality.CAUTIOUS};
            assertSame(old[Math.floorMod(id.hashCode(), 3)], Personality.legacy("", id));
        }
    }

    @Test void legacyReservesKeepTheirShareWhenCapacityChanges() {
        var old = new CompoundTag();
        old.putString("Build", "BALANCED");
        old.putInt("Reserve", 750);
        var effort = new HydeEffort();
        effort.initialize(tuning(TIRELESS));
        effort.load(old);
        assertEquals(1725, effort.capacity());
        assertEquals(863, effort.reserve(), 1, "half of the old 1500 is half of the new 1725");
        var again = new HydeEffort();
        again.initialize(tuning(TIRELESS));
        again.load(effort.save());
        assertEquals(effort.reserve(), again.reserve(), "a second load changes nothing");
    }

    // ---- quantitative effects, as played

    @Test void sheetAddsUpAndClampsSoNoMixRunsAway() {
        assertEquals(25.2, tuning(ATHLETIC).sprintSpeed() * 20, 1e-9);
        assertEquals(1.15, StatSheet.of(List.of(ROBUST)).multiplier(CreatureStat.MAX_HEALTH), 1e-9);
        assertEquals(2, StatSheet.of(List.of(RESILIENT)).flat(CreatureStat.ARMOR_TOUGHNESS), 1e-9);
        assertEquals(153, tuning(RELENTLESS).chargeCost());
        for (Trait a : CreatureTraits.all()) for (Trait b : CreatureTraits.all()) {
            var sheet = StatSheet.of(List.of(a, b)); // even pairs the rules forbid
            for (CreatureStat s : CreatureStat.values()) {
                double v = s.flat ? sheet.flat(s) : sheet.multiplier(s);
                assertTrue(v >= s.min && v <= s.max, s + " out of bounds");
            }
            var t = new HydeTuning(sheet);
            assertTrue(t.chargeCost() >= HydeTuning.BASE_CHARGE_COST * .8, "a charge always costs");
            assertTrue(t.sprintSpeed() <= HydeTuning.BASE_SPRINT * 1.06, "a party still travels together");
        }
    }

    private static int sprintTicks(HydeTuning t, int ticks) {
        var e = new HydeEffort();
        e.initialize(t);
        for (int i = 0; i < ticks; i++) e.tick(true, 1, true, false, false);
        return e.capacity() - e.reserve();
    }

    @Test void locomotionCostMovesSprintBreathByTheStatedPercent() {
        int base = sprintTicks(HydeTuning.BASE, 500);
        assertEquals(1000, base);
        assertEquals(900, sprintTicks(tuning(ATHLETIC), 500), 1);
        assertEquals(1120, sprintTicks(tuning(EASILY_WINDED), 500), 1);
        assertEquals(50, tuning(ATHLETIC).jumpCost());
        assertEquals(62, tuning(EASILY_WINDED).jumpCost());
    }

    private static int recovered(HydeTuning t, int ticks) {
        var e = new HydeEffort();
        e.initialize(t);
        e.spend(1000);
        int before = e.reserve();
        for (int i = 0; i < ticks; i++) e.tick(true, 0, false, false, false);
        return e.reserve() - before;
    }

    @Test void recoveryOnlyComesWhereItAlreadyDidAndScales() {
        assertEquals(500, recovered(HydeTuning.BASE, 50));
        assertEquals(600, recovered(tuning(SECOND_WIND), 50), 1);
        assertEquals(425, recovered(tuning(RESTLESS), 50));
        var e = new HydeEffort();
        e.initialize(tuning(SECOND_WIND));
        e.spend(500);
        int before = e.reserve();
        for (int i = 0; i < 50; i++) e.tick(true, 1, true, false, false);
        assertTrue(e.reserve() < before, "no recovery at a sprint, whatever the trait");
    }

    @Test void climbAndChargeCostsScaleButNeverVanishAndHealthStillPaysForOverdraw() {
        var base = new HydeEffort();
        var sure = new HydeEffort();
        sure.initialize(tuning(SUREFOOTED));
        for (int i = 0; i < 200; i++) { base.grip(true, i); sure.grip(true, i); }
        assertEquals(400, base.capacity() - base.reserve());
        assertEquals(340, sure.capacity() - sure.reserve(), 1);
        var relentless = new HydeEffort();
        relentless.initialize(tuning(RELENTLESS));
        var plain = new HydeEffort();
        for (int i = 0; i < 100; i++) { relentless.burn(); plain.burn(); }
        assertEquals(600, plain.capacity() - plain.reserve());
        assertEquals(510, relentless.capacity() - relentless.reserve(), 1);
        // Pushed past empty, a Relentless charger still owes health every tick.
        relentless.pushable(true);
        relentless.spend(relentless.reserve());
        relentless.collect();
        for (int i = 0; i < 20; i++) { relentless.burn(); relentless.settle(); }
        assertTrue(relentless.collect() > 3.9F);
    }

    private static double speedAfter(HydeTuning t, int ticks) {
        var m = new Motion(0, 0, 0, 0, HydeMovementState.IDLE, false, 0);
        var sprint = new Intent(1, 0, 0, true, false, false, false, false);
        for (int i = 0; i < ticks; i++)
            m = HydeLocomotion.step(m, sprint, true, 1, 1, HydeLocomotion.Jump.NONE, t.sprintSpeed(), false, t.handling());
        return Math.hypot(m.x(), m.z());
    }

    @Test void accelerationChangesTheRunUpNotTheTopSpeed() {
        double base = speedAfter(HydeTuning.BASE, 10), quick = speedAfter(tuning(EXPLOSIVE), 10),
                slow = speedAfter(tuning(SLUGGISH), 10);
        assertEquals(.45, base, 1e-9);
        assertEquals(.45 * 1.12, quick, 1e-9);
        assertEquals(.45 * .88, slow, 1e-9);
        assertEquals(HydeTuning.BASE_SPRINT, speedAfter(tuning(EXPLOSIVE), 200), 1e-9);
        assertEquals(HydeTuning.BASE_SPRINT, speedAfter(tuning(SLUGGISH), 200), 1e-9);
    }

    private static double driftKept(HydeTuning t) {
        var m = new Motion(0, 0, 1, 0, HydeMovementState.SPRINT, false, 0);
        var drift = new Intent(1, 0, 90, true, true, false, false, false);
        // Four ticks: still mid-slide for every handling (14 degrees a tick at most +15%), so only retention shows.
        for (int i = 0; i < 4; i++) {
            m = HydeLocomotion.step(m, drift, true, 1, 1, HydeLocomotion.Jump.NONE, t.sprintSpeed(), false, t.handling());
            assertTrue(m.state() == HydeMovementState.DRIFT_LEFT || m.state() == HydeMovementState.DRIFT_RIGHT, m.state().name());
        }
        return Math.hypot(m.x(), m.z());
    }

    @Test void nimbleTurnsAndKeepsMomentumClumsyLosesIt() {
        double base = driftKept(HydeTuning.BASE), nimble = driftKept(tuning(NIMBLE)), clumsy = driftKept(tuning(CLUMSY));
        assertTrue(nimble > base && base > clumsy, nimble + " " + base + " " + clumsy);
        // Turning: after five ticks of asking for a right angle the nimble one has come further round.
        var still = new Motion(0, 0, .2, 0, HydeMovementState.WALK, false, 0);
        var turn = new Intent(1, 0, 90, false, false, false, false, false);
        var a = HydeLocomotion.step(still, turn, true, 1, 1, HydeLocomotion.Jump.NONE, HydeTuning.BASE_SPRINT, false,
                HydeTuning.BASE.handling());
        var b = HydeLocomotion.step(still, turn, true, 1, 1, HydeLocomotion.Jump.NONE, HydeTuning.BASE_SPRINT, false,
                tuning(NIMBLE).handling());
        assertEquals(24, a.yaw(), 1e-4);
        assertEquals(27.6, b.yaw(), 1e-4);
    }

    @Test void explosiveJumpsTenPercentHigherAndSurefootedHoldsPoorGround() {
        var full = HydeLocomotion.Jump.LONG;
        assertEquals(8, full.height(), 1e-6);
        assertEquals(8.8, full.scaled(tuning(EXPLOSIVE).jumpPower()).height(), 1e-6);
        assertSame(full, full.scaled(1));
        assertEquals(.5, HydeTuning.BASE.traction(.5), 1e-9);
        assertEquals(.6, tuning(SUREFOOTED).traction(.5), 1e-9);
        assertEquals(1.1, tuning(SUREFOOTED).traction(1.1), 1e-9, "firm ground is never improved on");
    }

    @Test void chargeAccelerationFollowsTheTraitNotItsTopSpeed() {
        var m = new Motion(0, 0, 0, 0, HydeMovementState.IDLE, false, 0);
        var plain = HydeLocomotion.charge(m, 0, HydeTuning.BASE_SPRINT, 1, false, HydeTuning.BASE.handling());
        var quick = HydeLocomotion.charge(m, 0, HydeTuning.BASE_SPRINT, 1, false, tuning(EXPLOSIVE).handling());
        assertEquals(.12, Math.hypot(plain.x(), plain.z()), 1e-9);
        assertEquals(.1344, Math.hypot(quick.x(), quick.z()), 1e-9);
    }
}
