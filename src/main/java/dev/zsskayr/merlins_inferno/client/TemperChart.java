package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits;

/** The picture a species' temperament is drawn as, on the sheet of its page: five things to measure by, each as long as its scale is high. */
interface TemperChart {
    TemperChart WING = new TemperChart() {
        /** Marks at the fingertips, from where the finger would end at its longest. */
        private static final int[][] BESIDE = {{12, 2}, {10, -3}, {12, -1}, {12, 2}, {12, -1}};

        @Override public String marks() { return ""; }
        @Override public int left() { return TemperPage.X - TemperWing.wristX(); }
        @Override public int top() { return TemperPage.Y - TemperWing.wristY(TemperPage.R); }
        @Override public int side() { return TemperWing.side(TemperPage.R); }
        @Override public double[] tip(int i, double value) {
            double[] tip = TemperWing.tip(i, value, TemperPage.R);
            return new double[]{TemperPage.X + tip[0], TemperPage.Y + tip[1]};
        }
        @Override public double value(int i, double x, double y) { return TemperWing.value(i, x - TemperPage.X, y - TemperPage.Y, TemperPage.R); }
        @Override public int[] mark(int i) {
            double[] most = TemperWing.tip(i, 100, TemperPage.R);
            return new int[]{TemperPage.X + (int) Math.round(most[0]) + BESIDE[i][0], TemperPage.Y + (int) Math.round(most[1]) + BESIDE[i][1]};
        }
        @Override public int[] legend() { return new int[]{70, 80}; }
        @Override public int[] paint(double dots, int n, int[] now, int[] birth) { return TemperWing.paint(TemperPage.R, dots, n, now, birth); }
    };

    static TemperChart of(String species) {
        return species.equals(CreatureTraits.HYDE) ? TemperFangs.PAW : species.equals(CreatureTraits.KRANDAL) ? TemperFangs.HEAD : species.equals(CreatureTraits.COURSER) ? TemperCrest.CREST : WING;
    }

    /** The folder of its species' marks, from the wyverns'. */
    String marks();
    /** Where the picture lies on the sheet, a square. */
    int left();
    int top();
    int side();
    /** Where one of the five ends, on the sheet. */
    double[] tip(int i, double value);
    /** What one of the five pulled to this point of the sheet comes to: 0 to 100. */
    double value(int i, double x, double y);
    /** The middle of a scale's mark, on the sheet. */
    int[] mark(int i);
    /** The two lines that tell now from birth: how far down each is. */
    int[] legend();
    /** The picture, {@code n} by {@code n}, ARGB, {@code dots} of its pixels to one of the sheet's units. {@code birth} may be null. */
    int[] paint(double dots, int n, int[] now, int[] birth);
}
