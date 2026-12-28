package dev.zsskayr.merlins_inferno.entity.creature;

/** Colours in OKLab, where as far is as different to the eye: lightness, green to red, blue to yellow. */
public final class Oklab {
    private Oklab() {}

    public static double[] of(int rgb) {
        double r = linear(rgb >> 16 & 255), g = linear(rgb >> 8 & 255), b = linear(rgb & 255);
        double l = Math.cbrt(.4122214708 * r + .5363325363 * g + .0514459929 * b), m = Math.cbrt(.2119034982 * r + .6806995451 * g + .1073969566 * b),
                s = Math.cbrt(.0883024619 * r + .2817188376 * g + .6299787005 * b);
        return new double[]{.2104542553 * l + .793617785 * m - .0040720468 * s, 1.9779984951 * l - 2.428592205 * m + .4505937099 * s,
                .0259040371 * l + .7827717662 * m - .808675766 * s};
    }

    /** Red, green and blue from 0 to 1, held to what can be shown. */
    public static double[] rgb(double[] lab) {
        double l = cube(lab[0] + .3963377774 * lab[1] + .2158037573 * lab[2]), m = cube(lab[0] - .1055613458 * lab[1] - .0638541728 * lab[2]),
                s = cube(lab[0] - .0894841775 * lab[1] - 1.291485548 * lab[2]);
        return new double[]{shown(4.0767416621 * l - 3.3077115913 * m + .2309699292 * s), shown(-1.2684380046 * l + 2.6097574011 * m - .3413193965 * s),
                shown(-.0041960863 * l - .7034186147 * m + 1.707614701 * s)};
    }

    /** How far apart two colours are to the eye. */
    public static double apart(int a, int b) {
        double[] one = of(a), other = of(b);
        return Math.hypot(Math.hypot(one[0] - other[0], one[1] - other[1]), one[2] - other[2]);
    }

    private static double linear(int part) {
        double c = part / 255.0;
        return c <= .04045 ? c / 12.92 : Math.pow((c + .055) / 1.055, 2.4);
    }
    private static double shown(double part) {
        double c = Math.clamp(part, 0, 1);
        return Math.clamp(c <= .0031308 ? c * 12.92 : 1.055 * Math.pow(c, 1 / 2.4) - .055, 0, 1);
    }
    private static double cube(double v) { return v * v * v; }
}
