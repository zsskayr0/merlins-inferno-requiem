package dev.zsskayr.merlins_inferno.client.nest;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.nest.EggBirth;
import org.junit.jupiter.api.Test;

class EggLifeTest {
    private static EggLife at(WyvernSpecies s, double day, double birth, double clock, double live) {
        EggLife life = new EggLife(s);
        life.at(new EggLife.Moment(day, birth, clock, live, 1, .7, clock / 2, clock, EggBirth.RAISED, true), true);
        life.glare(new double[]{1, 0, 0}, new double[]{0, 1, 0});
        return life;
    }
    @Test void noScaleMovesUntilItHatches() {
        for (WyvernSpecies s : WyvernSpecies.values()) for (double day = 0; day <= 3; day += .25) for (double b : new double[]{-1, 1})
            for (EggLife.Look w : at(s, day, b, 40 + day, 1).looks()) assertTrue(w.turn == null && w.size == 1, s + " on day " + day);
    }
    @Test void nothingGoesOnWhereItCannotComeAlong() {
        for (WyvernSpecies s : WyvernSpecies.values()) {
            EggLife life = at(s, 2.8, -1, 50, 0);
            assertEquals(0, life.bits.faces());
            for (int i = 0; i < 9; i++) assertEquals(Turn.NONE[i], life.whole()[i], 1e-9);
            for (EggLife.Look w : life.looks()) assertEquals(.5, w.tint[3], 1e-9);
        }
    }
    @Test void allOfItStaysAboutItsNestAndIsGoneInTheEnd() {
        for (WyvernSpecies s : WyvernSpecies.values()) for (double b = 0; b <= EggBirth.GONE; b += .7) {
            EggLife life = at(s, 3, b, 100 + b, 1);
            float[] p = EggDrawing.place(life);
            for (int i = 0; i < p.length; i += 6) assertTrue(Math.hypot(p[i], p[i + 2]) < 2.6 && p[i + 1] > -.3 && p[i + 1] < 3.2, s + " at " + b + ": " + p[i] + " " + p[i + 1] + " " + p[i + 2]);
            for (int i = 0; i < life.bits.length; i++) assertTrue(Float.isFinite(life.bits.all[i]) && Math.abs(life.bits.all[i]) < 40);
        }
        for (WyvernSpecies s : WyvernSpecies.values()) {
            EggLife life = at(s, 3, EggBirth.GONE - .1, 200, 1);
            for (EggLife.Look w : life.looks()) assertEquals(0, w.size, 1e-6);
        }
    }
    @Test void facesGoRoundTheWayTheyLook() {
        for (WyvernSpecies s : WyvernSpecies.values()) for (double b : new double[]{-1, 5, 12}) {
            Bits bits = at(s, 3, b, 77, 1).bits;
            float[] a = bits.all;
            for (int f = 0; f < bits.length; f += Bits.SIZE) {
                double[] p = {a[f + 6] - a[f], a[f + 7] - a[f + 1], a[f + 8] - a[f + 2]}, q = {a[f + 18] - a[f], a[f + 19] - a[f + 1], a[f + 20] - a[f + 2]};
                assertTrue(Turn.dot(Turn.cross(p, q), new double[]{a[f + 24], a[f + 25], a[f + 26]}) >= -1e-9, s + " inside out");
            }
        }
    }
}
