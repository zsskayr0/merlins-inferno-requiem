package dev.zsskayr.merlins_inferno.covenant;

import static org.junit.jupiter.api.Assertions.assertEquals;

import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.covenant.CovenantRules.Result;
import dev.zsskayr.merlins_inferno.covenant.CovenantRules.Verdict;

class CovenantRulesTest {
    private static Result eval(boolean sworn, boolean same, int tier, int stone, int world, boolean place) {
        return CovenantRules.evaluate(sworn, same, tier, stone, world, place);
    }

    @Test
    void stonesSleepUntilTheirCircle() {
        assertEquals(Verdict.DORMANT, eval(false, false, 0, 2, 1, true).verdict());
        assertEquals(Verdict.DORMANT, eval(false, false, 0, 3, 2, true).verdict());
        assertEquals(Verdict.DORMANT, eval(true, true, 2, 3, 2, true).verdict());
    }

    @Test
    void unswornTakesTheStonesTier() {
        assertEquals(new Result(Verdict.SWEAR, 2), eval(false, false, 0, 2, 2, true));
        assertEquals(new Result(Verdict.SWEAR, 2), eval(false, false, 0, 2, 3, true));
        // swearing straight at a Third Circle stone gives tier III
        assertEquals(new Result(Verdict.SWEAR, 3), eval(false, false, 0, 3, 3, true));
    }

    @Test
    void deepeningOnlyAtTheHigherStone() {
        assertEquals(new Result(Verdict.REAPPLY, 3), eval(true, true, 2, 3, 3, true));
        assertEquals(new Result(Verdict.ALREADY, 2), eval(true, true, 2, 2, 3, true));
        assertEquals(new Result(Verdict.ALREADY, 3), eval(true, true, 3, 2, 3, true));
        assertEquals(new Result(Verdict.ALREADY, 3), eval(true, true, 3, 3, 3, true));
    }

    @Test
    void anotherRouteIsBound() {
        assertEquals(Verdict.BOUND, eval(true, false, 2, 2, 2, true).verdict());
        assertEquals(Verdict.BOUND, eval(true, false, 3, 3, 3, true).verdict());
    }

    @Test
    void thirdCircleStonesOnlyAnswerAtHome() {
        assertEquals(Verdict.WRONG_PLACE, eval(false, false, 0, 3, 3, false).verdict());
        // the Overworld shrine does not check its place
        assertEquals(Verdict.SWEAR, eval(false, false, 0, 2, 2, false).verdict());
    }

    @Test
    void oldOathsReadAsTierTwo() {
        assertEquals(2, CovenantRules.storedTier(true, 0));
        assertEquals(3, CovenantRules.storedTier(true, 3));
        assertEquals(0, CovenantRules.storedTier(false, 3));
    }

    @Test
    void aLoweredCircleHoldsTheTierDown() {
        assertEquals(3, CovenantRules.effectiveTier(3, 3));
        assertEquals(2, CovenantRules.effectiveTier(3, 2));
        assertEquals(0, CovenantRules.effectiveTier(2, 1));
        assertEquals(0, CovenantRules.effectiveTier(0, 3));
    }

    @Test
    void strengthMatchesTheOldNumbers() {
        assertEquals(0.20F, CovenantRules.strength(2));
        assertEquals(0.30F, CovenantRules.strength(3));
        assertEquals(0F, CovenantRules.strength(0));
    }
}
