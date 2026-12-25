package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.*;
import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.TemplarEntity;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** How long a grown one takes over a Templar with its breath alone, every blow of it landing, and how far off it can do so. */
class WyvernBreathTest {
    private static final double ARMOR = 8;
    /** What the game's armour lets through, without toughness. */
    private static double through(double blow) { return blow * (1 - Math.clamp(ARMOR - blow / 2, ARMOR * .2, 20) / 25); }
    private static double scorch(double blow) { return through(blow * .4) + blow * .6; }
    /** Seconds until the last blow it takes, the first of them at once. */
    private static double fells(double blow, double every) { return (Math.ceil(TemplarEntity.MAX_HEALTH / blow) - 1) * every; }

    @Test void aHeldBreathFellsATemplarInAFewSeconds() {
        for (boolean flying : new boolean[]{true, false}) {
            double f = BreathShape.of(20, flying).force(), fire = fells(scorch(BREATH * f), .25), round = fells(scorch(BREATH * f * AROUND_SHARE), .25),
                    gust = fells(through(GUST[0] * WIND_BEAT * f), .5), storm = fells(through(GUST[2] * WIND_BEAT * f), .5), frost = fells(through(FROST * f), .25), gas = fells(through(GAS * f), .25);
            System.out.printf("Templar, %s: fire %.2f s, all round %.2f s, gust %.2f s, in a thunderstorm %.2f s, frost %.2f s, gas %.2f s%n", flying ? "flying" : "standing", fire, round, gust, storm, frost, gas);
            assertTrue(fire > 1.5 && fire < 3.5 && gust > 1 && gust < 3.5, fire + " " + gust);
            assertTrue(storm <= gust && round < 7 && frost > fire && frost < 7 && gas > frost && gas < 9, "what holds its prey takes longer over it");
        }
    }
    @Test void soDoSingleShots() {
        for (boolean flying : new boolean[]{true, false}) {
            double f = BreathShape.of(20, flying).force(), shot = fells(through(SHOT[0] * f), SHOT_WAIT / 20.0), spines = fells(4 * through(SPINE * f), SPINES_WAIT / 20.0), thorns = fells(through(THORNS * f), THORNS_WAIT / 20.0);
            System.out.printf("Templar, %s: shot %.2f s, spines %.2f s, thorns %.2f s%n", flying ? "flying" : "standing", shot, spines, thorns);
            assertTrue(shot < 4 && spines < 2 && thorns < 8, shot + " " + spines + " " + thorns);
        }
    }
    @Test void aWildOneIsHardlyWorseForAPlayer() {
        double most = BreathShape.HARDER * SPARES;
        assertTrue(BREATH * most < 7.5 && GUST[0] * most < 6.5 && SHOT[0] * most < 20.5);
    }
    @Test void onTheWingItGoesFarAndWideAndOnTheGroundItIsNarrow() {
        Vec3 ahead = new Vec3(0, 0, 1);
        for (var kind : WyvernSpecies.values()) {
            BreathShape air = BreathShape.of(kind.breath.reach(), true), land = BreathShape.of(kind.breath.reach(), false);
            assertTrue(air.reach() >= 45 && air.reach() <= 60, kind + " " + air.reach());
            assertTrue(air.wide(air.reach()) > 3.5 * land.wide(land.reach()), "at their ends");
            assertTrue(land.force() > air.force());
            assertTrue(air.holds(new Vec3(8, 0, 44), ahead, .3) && !land.holds(new Vec3(3, 0, 15), ahead, .3) && land.holds(new Vec3(1.5, 0, 15), ahead, .3));
            assertFalse(air.holds(new Vec3(0, 0, -2), ahead, .3));
            System.out.printf("%s: %.0f m and %.1f m wide on the ground, %.0f m and %.1f m flying%n", kind, land.reach(), 2 * land.wide(land.reach()), air.reach(), 2 * air.wide(air.reach()));
        }
    }
}
