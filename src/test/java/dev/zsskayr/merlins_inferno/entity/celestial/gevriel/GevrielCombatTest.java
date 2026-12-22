package dev.zsskayr.merlins_inferno.entity.celestial.gevriel;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.SplittableRandom;
import java.util.random.RandomGenerator;

import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** Gevri'el's combat rules that need no world: blade path and contacts, beam truncation, timings, choices and phases. */
class GevrielCombatTest {

    /** A block world from a set of solid cells; full cubes unless a top is given. */
    static final class Blocks implements BladePath.Terrain {
        final Map<Long, Double> tops = new HashMap<>();
        int loadedMaxX = Integer.MAX_VALUE;

        static long key(int x, int y, int z) {
            return ((long) x & 0xFFFFF) << 40 | ((long) y & 0xFFFFF) << 20 | ((long) z & 0xFFFFF);
        }

        Blocks solid(int x, int y, int z) {
            tops.put(key(x, y, z), y + 1.0);
            return this;
        }

        Blocks slab(int x, int y, int z) {
            tops.put(key(x, y, z), y + .5);
            return this;
        }

        Blocks fill(int x0, int y0, int z0, int x1, int y1, int z1) {
            for (int x = x0; x <= x1; x++) for (int y = y0; y <= y1; y++) for (int z = z0; z <= z1; z++) solid(x, y, z);
            return this;
        }

        Blocks ground(int y, int fromX, int toX) {
            return fill(fromX, y, -3, toX, y, 3);
        }

        @Override
        public boolean loaded(int x, int z) {
            return x <= loadedMaxX;
        }

        @Override
        public double top(int x, int y, int z) {
            Double top = tops.get(key(x, y, z));
            return top == null ? Double.NaN : top;
        }

        @Override
        public boolean open(int x, int y, int z) {
            return !tops.containsKey(key(x, y, z));
        }
    }

    /** A blade along +X from x = 0.5, feet at y = 65 (on a floor at y = 64), locked on a target 10 blocks ahead. */
    static BladePath along(Blocks world, double targetY) {
        return BladePath.trace(world, .5, 65, .5, 1, 0, 10, targetY, GevrielTuning.BLADE_RANGE);
    }

    // --- the blade's path ---

    @Test
    void onFlatGroundTheBladeRunsFlushWithTheFloor() {
        BladePath path = along(new Blocks().ground(64, -2, 40), 65);
        for (double d = 0; d <= 32; d += .5) assertEquals(65, path.baseAt(d), 1e-6, "at " + d);
        assertEquals(GevrielTuning.BLADE_RANGE, path.length(), 1e-6);
    }

    @Test
    void itClimbsStairsAndSlabsOneBlockPerColumn() {
        Blocks world = new Blocks().ground(64, -2, 40).slab(5, 65, 0).solid(6, 65, 0).solid(7, 65, 0).solid(7, 66, 0)
                .fill(8, 65, -1, 40, 66, 1);
        BladePath path = along(world, 67);
        assertEquals(65.5, path.baseAt(4.8), 1e-6, "slab");
        assertEquals(66, path.baseAt(5.8), 1e-6, "first step");
        assertEquals(67, path.baseAt(6.8), 1e-6, "second step");
        assertEquals(67, path.baseAt(20), 1e-6, "upper floor");
    }

    @Test
    void aThickWallIsCrossedAlongTheGuideAndTheFloorIsTakenBackBeyondIt() {
        Blocks world = new Blocks().ground(64, -2, 40).fill(6, 65, -2, 9, 70, 2);
        BladePath path = along(world, 65);
        for (double d = 6; d < 9.4; d += .5) assertEquals(65, path.baseAt(d + .1), 1e-6, "inside the wall at " + d);
        assertEquals(65, path.baseAt(12), 1e-6, "the floor beyond");
    }

    @Test
    void itNeverClimbsOntoARoofNorDropsIntoACaveBelow() {
        // A house: floor 64, roof slab at 69 (top 70); a cave floor at 58 under part of the way.
        Blocks world = new Blocks().ground(64, -2, 4).fill(5, 69, -2, 15, 69, 2).ground(64, 5, 15)
                .ground(58, 16, 40).ground(64, 25, 40);
        BladePath path = along(world, 65);
        for (double d = 5; d < 15; d += .5) assertEquals(65, path.baseAt(d + .1), 1e-6, "under the roof at " + d);
        for (double d = 16.1; d < 25; d += .5) assertEquals(65, path.baseAt(d), 1e-6, "over the cave at " + d);
        assertEquals(65, path.baseAt(28), 1e-6, "floor again");
    }

    @Test
    void aDropBeyondOneBlockPerColumnIsNotFollowed() {
        Blocks world = new Blocks().ground(64, -2, 10).ground(61, 11, 40);
        BladePath path = along(world, 65);
        assertEquals(65, path.baseAt(11.6), 1e-6, "three blocks down in one column: keep the guide");
    }

    @Test
    void itRisesAlongTheGuideTowardsATargetOnHigherGround() {
        Blocks world = new Blocks().fill(-2, 64, -3, 4, 64, 3).fill(5, 64, -3, 7, 65, 3).fill(8, 64, -3, 40, 66, 3);
        BladePath path = along(world, 67);
        assertEquals(66, path.baseAt(5.6), 1e-6);
        assertEquals(67, path.baseAt(8.6), 1e-6);
    }

    @Test
    void anUnloadedColumnEndsThePathWithoutReadingIt() {
        Blocks world = new Blocks().ground(64, -2, 40);
        world.loadedMaxX = 12;
        BladePath path = along(world, 65);
        assertTrue(path.length() < 13 && path.length() > 11.5, "ends at the last loaded column: " + path.length());
    }

    // --- the blade's contacts ---

    static BladeSweep.Candidate body(int id, Object root, double x) {
        return new BladeSweep.Candidate(id, root, new AABB(x - .3, 65, -.3, x + .3, 66.8, .3));
    }

    /** Runs a whole shot tick by tick, as the controller does, and returns who was struck in order. */
    static List<Object> shoot(BladePath path, List<BladeSweep.Candidate> candidates, double[] stop) {
        Set<Object> struck = new HashSet<>();
        List<Object> order = new ArrayList<>();
        double front = 0, end = Math.min(GevrielTuning.BLADE_RANGE, path.length());
        while (front < end) {
            double to = Math.min(front + GevrielTuning.BLADE_SPEED, end);
            BladeSweep.Result result = BladeSweep.sweep(path, front, to, candidates, struck,
                    GevrielTuning.BLADE_MAX_HITS - struck.size());
            for (BladeSweep.Contact contact : result.contacts()) {
                struck.add(contact.root());
                order.add(contact.root());
            }
            if (result.exhausted()) end = result.stop();
            front = Math.min(to, end);
        }
        stop[0] = end;
        return order;
    }

    @Test
    void throughAFourBlockWallTwoInLineAndThenThePlayerTheFourthIsSpared() {
        Blocks world = new Blocks().ground(64, -2, 40).fill(4, 65, -2, 7, 70, 2);
        BladePath path = along(world, 65);
        double[] stop = new double[1];
        List<Object> order = shoot(path, List.of(body(4, "fourth", 13.0), body(3, "player", 12.5), body(1, "first", 10),
                body(2, "second", 11)), stop);
        assertEquals(List.of("first", "second", "player"), order);
        assertEquals(12.5 - .3 - GevrielTuning.BLADE_HALF_WIDTH - .5, stop[0], 1e-6, "stops exactly at the third contact");
    }

    @Test
    void withOneTargetTheBladeGoesOnToItsFullRange() {
        BladePath path = along(new Blocks().ground(64, -2, 40), 65);
        double[] stop = new double[1];
        assertEquals(List.of("player"), shoot(path, List.of(body(1, "player", 10)), stop));
        assertEquals(GevrielTuning.BLADE_RANGE, stop[0], 1e-6);
    }

    @Test
    void aTargetThatLeftTheLineIsNotStruckAndTheBladeFindsTheNext() {
        BladePath path = along(new Blocks().ground(64, -2, 40), 65);
        BladeSweep.Candidate aside = new BladeSweep.Candidate(1, "player", new AABB(9.7, 65, 1.4, 10.3, 66.8, 2.0));
        double[] stop = new double[1];
        assertEquals(List.of("zombie"), shoot(path, List.of(aside, body(2, "zombie", 20)), stop));
    }

    @Test
    void contactsAreOrderedByDistanceAndIdNotByTheQueryOrder() {
        BladePath path = along(new Blocks().ground(64, -2, 40), 65);
        List<BladeSweep.Candidate> sameTick = List.of(body(9, "late id", 2.0), body(2, "early id", 2.0), body(5, "nearer", 1.9));
        BladeSweep.Result result = BladeSweep.sweep(path, 0, 1.25, sameTick, Set.of(), 2);
        assertEquals(List.of("nearer", "early id"), result.contacts().stream().map(BladeSweep.Contact::root).toList());
        assertTrue(result.exhausted());
    }

    @Test
    void aCreatureOfManyPartsTakesOneSlotAndAStruckBodyIsNeverStruckAgain() {
        BladePath path = along(new Blocks().ground(64, -2, 40), 65);
        double[] stop = new double[1];
        List<Object> order = shoot(path, List.of(body(1, "dragon", 5), body(2, "dragon", 5.5), body(3, "dragon", 6),
                body(4, "a", 8), body(5, "b", 9), body(6, "c", 10)), stop);
        assertEquals(List.of("dragon", "a", "b"), order);
    }

    @Test
    void aSecondBladeStartsWithItsOwnCount() {
        BladePath path = along(new Blocks().ground(64, -2, 40), 65);
        List<BladeSweep.Candidate> line = List.of(body(1, "a", 5), body(2, "b", 6), body(3, "c", 7), body(4, "d", 8));
        double[] stop = new double[1];
        assertEquals(List.of("a", "b", "c"), shoot(path, line, stop));
        assertEquals(List.of("a", "b", "c"), shoot(path, line, stop), "a new shot, a new count");
    }

    @Test
    void theSheetRespectsItsHeightAboveTheBase() {
        BladePath path = along(new Blocks().ground(64, -2, 40), 65);
        BladeSweep.Candidate flying = new BladeSweep.Candidate(1, "bat", new AABB(4.7, 68, -.3, 5.3, 68.8, .3));
        assertTrue(BladeSweep.sweep(path, 4, 5.25, List.of(flying), Set.of(), 3).contacts().isEmpty());
    }

    // --- the beam ---

    @Test
    void theBeamTouchesWithinItsRadiusAndNeverBehindTheFaceThatStoppedIt() {
        Vec3 origin = new Vec3(0, 66, 0), axis = new Vec3(1, 0, 0);
        AABB beside = new AABB(9.7, 65, .6, 10.3, 66.8, 1.2);
        assertFalse(Double.isNaN(BeamGeometry.contact(beside, origin, axis, 36, GevrielTuning.BEAM_RADIUS)), "within .75 of the axis");
        AABB far = new AABB(9.7, 65, 1.6, 10.3, 66.8, 2.2);
        assertTrue(Double.isNaN(BeamGeometry.contact(far, origin, axis, 36, GevrielTuning.BEAM_RADIUS)));
        // A wall face at x = 12: a body pressed against its far side is not touched by the rounded end.
        AABB behind = new AABB(12.05, 65, -.3, 12.65, 66.8, .3);
        assertTrue(Double.isNaN(BeamGeometry.contact(behind, origin, axis, 12, GevrielTuning.BEAM_RADIUS)));
        AABB before = new AABB(11.2, 65, -.3, 11.8, 66.8, .3);
        assertFalse(Double.isNaN(BeamGeometry.contact(before, origin, axis, 12, GevrielTuning.BEAM_RADIUS)));
    }

    // --- timings ---

    @Test
    void theTimelinesMatchTheHandoff() {
        // The handoff's ticks, played faster.
        assertEquals(GevrielTempo.at(38), GevrielAction.BEAM.lock);
        assertEquals(GevrielTempo.at(104), GevrielAction.BEAM.decide);
        assertEquals(GevrielTempo.at(150), GevrielAction.BEAM.cooldown);
        assertTrue(GevrielAction.BEAM.lock < 38 && GevrielAction.PALM.decide < 32, "faster than authored");
        int previous = -1000;
        for (int pulse : GevrielTuning.BEAM_PULSES) {
            assertTrue(pulse >= GevrielTuning.BEAM_ACTIVE_START && pulse <= GevrielTuning.BEAM_ACTIVE_END);
            assertTrue(pulse - previous >= 10, "pulses outlast the victim's hurt immunity");
            previous = pulse;
        }
        assertTrue(GevrielTuning.BLADE_LOCK < GevrielTuning.BLADE_RELEASE_CUE
                && GevrielTuning.BLADE_RELEASE_CUE < GevrielTuning.BLADE_LAUNCH);
        assertTrue(GevrielTuning.PALM_LOCK < GevrielTuning.PALM_HIT_FROM && GevrielTuning.PALM_HIT_TO < GevrielAction.PALM.decide);
        assertTrue(GevrielTuning.DESCENT_MARK < GevrielTuning.DESCENT_IMPACT_FROM
                && GevrielTuning.DESCENT_IMPACT_TO < GevrielAction.DESCENT.decide);
        // Every blow of a Circle II angel fells an ordinary unarmoured mob (a piglin has 16 health) by itself.
        for (GevrielAction action : GevrielAction.values()) {
            if (action.offensive) assertTrue(action.damage >= 16, action + " deals " + action.damage);
        }
        // A blade of full range is gone before the next action may begin.
        double end = GevrielTuning.BLADE_LAUNCH + GevrielTuning.bladeTicksTo(GevrielTuning.BLADE_RANGE);
        assertTrue(end <= GevrielAction.BLADE.decide - 1, "the blade ends at " + end);
        assertEquals(32, GevrielTuning.bladeFront(GevrielTuning.BLADE_LAUNCH + 30), 1e-9);
        assertEquals(0, GevrielTuning.bladeFront(GevrielTuning.BLADE_LAUNCH - 3));
        // The phase shift is the wing flap and its recovery, sixty ticks.
        assertEquals(GevrielTempo.at(60), GevrielAction.PHASE_SHIFT.decide);
        for (GevrielAction action : GevrielAction.values()) {
            assertTrue(action.cooldown == 0 || action.cooldown >= action.decide, action + ": cooldown covers its own recovery");
        }
    }

    @Test
    void thePalmOriginSitsOnTheLeftOfTheBody() {
        Vec3 south = GevrielTuning.palmOrigin(Vec3.ZERO, 0);
        assertTrue(south.z > 0, "in front when facing south");
        assertTrue(south.x > 0, "the body's left is east when facing south");
        assertTrue(south.y > 3, "the raised palm, levitation included");
    }

    // --- choices ---

    static final RandomGenerator RANDOM = new SplittableRandom(7);

    static GevrielTactics.Situation at(double distance, boolean sight) {
        return new GevrielTactics.Situation(distance, distance - .85, 0, sight, true, true, true);
    }

    @Test
    void onlyActionsInRangeAndReadyAreChosen() {
        for (int i = 0; i < 200; i++) {
            GevrielTactics tactics = new GevrielTactics();
            GevrielTactics.Choice far = tactics.choose(at(25, true), 0, RANDOM);
            assertNotNull(far);
            assertTrue(far.action() == GevrielAction.BEAM || far.action() == GevrielAction.BLADE, "at 25 blocks: " + far);
        }
        GevrielTactics tactics = new GevrielTactics();
        assertNull(tactics.choose(at(40, true), 0, RANDOM), "nothing reaches: hold the distance, never force a shot");
    }

    @Test
    void aHiddenTargetMeetsTheBladeNeverTheBeam() {
        for (int i = 0; i < 200; i++) {
            GevrielTactics.Choice choice = new GevrielTactics().choose(at(20, false), 0, RANDOM);
            assertEquals(GevrielAction.BLADE, choice.action());
        }
    }

    @Test
    void theSameOffensiveActionIsNeverRepeatedInARow() {
        GevrielTactics tactics = new GevrielTactics();
        long now = 0;
        GevrielAction last = null;
        int chosen = 0;
        for (int i = 0; i < 400; i++) {
            GevrielTactics.Choice choice = tactics.choose(at(8, true), now, RANDOM);
            if (choice != null) {
                if (choice.action().offensive && last != null) assertNotEquals(last, choice.action());
                if (choice.action().offensive) last = choice.action();
                tactics.started(choice.action(), now);
                chosen++;
            }
            now += 10;
        }
        assertTrue(chosen > 20);
    }

    @Test
    void cooldownsRunFromTheStartAndTheRecoveryIsNeverCut() {
        GevrielTactics tactics = new GevrielTactics();
        int decide = 100 + GevrielAction.BEAM.decide, ready = 100 + GevrielAction.BEAM.cooldown;
        tactics.started(GevrielAction.BEAM, 100);
        assertFalse(tactics.canDecide(decide - 1));
        assertTrue(tactics.canDecide(decide));
        assertFalse(tactics.ready(GevrielAction.BEAM, ready - 1));
        assertTrue(tactics.ready(GevrielAction.BEAM, ready));
        tactics.hurry(150, 0);
        assertFalse(tactics.canDecide(decide - 1), "being struck never shortens the recovery");
        tactics.observe(decide, 10);
        assertFalse(tactics.canDecide(decide + 6));
        tactics.hurry(decide + 1, 2);
        assertTrue(tactics.canDecide(decide + 3), "but it may shorten the observation that follows");
    }

    @Test
    void theFirstPhaseShowsEachFamilyBeforeRepeatingOne() {
        int introducedFirst = 0, trials = 300;
        for (int i = 0; i < trials; i++) {
            GevrielTactics tactics = new GevrielTactics();
            tactics.started(GevrielAction.BLADE, -1000);
            tactics.started(GevrielAction.PALM, -900); // blade shown long ago, palm last
            GevrielTactics.Choice choice = tactics.choose(at(8, true), 0, RANDOM);
            if (choice.action() == GevrielAction.BEAM || choice.action() == GevrielAction.DESCENT) introducedFirst++;
        }
        assertTrue(introducedFirst > trials * .7, "unseen families first: " + introducedFirst);
    }

    @Test
    void theSecondPhaseBeginsOnceAtHalfHealth() {
        GevrielTactics tactics = new GevrielTactics();
        assertFalse(tactics.shouldEnterPhaseTwo(.51f));
        assertTrue(tactics.shouldEnterPhaseTwo(.5f));
        tactics.enterPhaseTwo();
        assertEquals(2, tactics.phase());
        assertFalse(tactics.shouldEnterPhaseTwo(.2f), "only once");
    }

    @Test
    void chainsOnlyComeInTheSecondPhase() {
        for (int i = 0; i < 200; i++) {
            GevrielTactics tactics = new GevrielTactics();
            GevrielTactics.Choice choice = tactics.choose(at(20, false), 0, RANDOM);
            assertEquals(GevrielAction.BLADE, choice.action());
            assertTrue(tactics.pendingChain().isEmpty());
        }
    }

    @Test
    void bladeStepBeamChainsAfterEachRecoveryAndDropsTheBeamWithoutSight() {
        int chained = 0, dropped = 0;
        for (int i = 0; i < 300; i++) {
            GevrielTactics tactics = new GevrielTactics();
            tactics.enterPhaseTwo();
            GevrielTactics.Choice blade = tactics.choose(at(20, false), 0, RANDOM);
            assertEquals(GevrielAction.BLADE, blade.action());
            if (tactics.pendingChain().isEmpty()) continue;
            assertEquals(List.of(GevrielAction.STEP, GevrielAction.BEAM), tactics.pendingChain());
            tactics.started(GevrielAction.BLADE, 0);
            int bladeEnd = GevrielAction.BLADE.decide, stepEnd = bladeEnd + GevrielAction.STEP.decide;
            assertNull(tactics.choose(at(20, true), bladeEnd - 1, RANDOM), "no link inside the blade's recovery");
            GevrielTactics.Choice step = tactics.choose(at(20, true), bladeEnd, RANDOM);
            assertEquals(GevrielAction.STEP, step.action());
            assertTrue(step.chained());
            tactics.started(GevrielAction.STEP, bladeEnd);
            boolean sight = i % 2 == 0;
            GevrielTactics.Choice next = tactics.choose(at(20, sight), stepEnd, RANDOM);
            if (sight) {
                assertEquals(GevrielAction.BEAM, next.action());
                assertTrue(next.chained());
                chained++;
            } else {
                assertTrue(next == null || !next.chained(), "no sight after the step: the beam is cancelled");
                assertNotEquals(GevrielAction.BEAM, next == null ? null : next.action());
                dropped++;
            }
        }
        assertTrue(chained > 0 && dropped > 0);
    }

    @Test
    void theBeamCanBeFollowedByTheDescentOnlyWhenTheDescentFits() {
        GevrielTactics tactics = new GevrielTactics();
        tactics.enterPhaseTwo();
        GevrielTactics.Choice beam = null;
        for (int i = 0; i < 100 && (beam == null || tactics.pendingChain().isEmpty()); i++) {
            tactics = new GevrielTactics();
            tactics.enterPhaseTwo();
            tactics.started(GevrielAction.BLADE, -500);
            tactics.started(GevrielAction.DESCENT, -400);
            tactics.started(GevrielAction.PALM, -300); // only the beam is both ready and not the last one... and the blade
            beam = tactics.choose(new GevrielTactics.Situation(20, 19, 0, true, false, false, false), 0, RANDOM);
            if (beam.action() != GevrielAction.BEAM) beam = null;
        }
        assertNotNull(beam);
        assertEquals(List.of(GevrielAction.DESCENT), tactics.pendingChain());
        tactics.started(GevrielAction.BEAM, 0);
        GevrielTactics.Choice next = tactics.choose(new GevrielTactics.Situation(6, 5, -3.5, true, false, false, true),
                GevrielAction.BEAM.decide, RANDOM);
        assertEquals(GevrielAction.DESCENT, next.action());
        assertTrue(next.chained());
    }

    @Test
    void theStepNeedsAFreeSideAndPicksIt() {
        GevrielTactics tactics = new GevrielTactics();
        tactics.started(GevrielAction.PALM, -100); // the palm was last; only the step fits up close
        GevrielTactics.Situation onlyRight = new GevrielTactics.Situation(2, 1, 0, true, false, true, false);
        GevrielTactics.Choice choice = tactics.choose(onlyRight, 0, RANDOM);
        assertEquals(GevrielAction.STEP, choice.action());
        assertEquals(1, choice.side());
        GevrielTactics blocked = new GevrielTactics();
        blocked.started(GevrielAction.PALM, -100);
        assertNull(blocked.choose(new GevrielTactics.Situation(2, 1, 0, true, false, false, false), 0, RANDOM));
    }
}
