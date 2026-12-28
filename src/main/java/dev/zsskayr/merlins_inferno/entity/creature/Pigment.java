package dev.zsskayr.merlins_inferno.entity.creature;

/**
 * What becomes of a body's colours without melanin, and with nothing but melanin. An albino keeps a trace of the colours it
 * would have had, and its marks are only the ghost of them; a melanistic one is black all over, its marks a deeper black. All
 * in OKLab. As in the approved preview, merlins_inferno_docs/docs/mount_ties/albino_melanistic/v04.
 */
public enum Pigment {
    OWN, ALBINO, MELANISTIC;

    /** What a part of a body is, whichever animal it is of. */
    public enum Part { BODY, BELLY, SKIN, HORN, MARKS, EYES, TEETH, MOUTH, ICE, BONE, BONE_WORN, BONE_END, BARE }

    /** Lightness, red, yellow of each part. */
    private static final double[][] WHITE = {
            {.880, .002, .005}, {.905, .002, .006}, {.845, .017, .010}, {.850, .003, .012}, {.825, .004, .006}, {.540, .165, .060}, {0, 0, 0}, {.690, .062, .024},
            {.840, -.018, -.026}, {.860, .002, .010}, {.780, .003, .010}, {.690, .004, .010}, {.850, .010, .008}};
    private static final double[][] BLACK = {
            {.210, .000, -.004}, {.240, .000, -.004}, {.205, .000, -.004}, {.185, .000, -.004}, {.150, .000, -.004}, {0, 0, 0}, {0, 0, 0}, {.215, .010, .000},
            {0, 0, 0}, {.250, .000, -.004}, {.215, .000, -.004}, {.180, .000, -.004}, {.215, .000, -.004}};

    /** What one of them is called, whatever its colours would be. */
    public String translationKey() { return "pigment.merlins_inferno." + word(); }
    /** After what a coat looks like: nothing for one with its own colours. */
    public String look() { return this == OWN ? "" : "." + word(); }
    private String word() { return name().toLowerCase(java.util.Locale.ROOT); }

    /** The colour of a part that would have been of this one. */
    public double[] of(double[] own, Part part) {
        if (this == OWN || part == Part.TEETH || this == MELANISTIC && (part == Part.EYES || part == Part.ICE)) return own;
        double[] to = (this == ALBINO ? WHITE : BLACK)[part.ordinal()];
        if (this == MELANISTIC || part == Part.EYES || part == Part.MOUTH) return to.clone();
        return new double[]{to[0] + Math.clamp(own[0] - .45, -.3, .4) * .10, to[1] + own[1] * .02, to[2] + own[2] * .02};
    }
    /**
     * The same for a texel of a hide that is drawn light by light, not as one colour with a shade: {@code at} is its place from
     * the darkest of its part, 0, to the lightest, 1. The shadows of a white one are never black.
     */
    public double[] of(double[] c, double at, Part part) {
        if (this == OWN || part == Part.TEETH) return c;
        double[] to = of(c, part);
        if (this == MELANISTIC) return new double[]{to[0] - .085 + .11 * at + .09 * at * at, to[1], to[2] * .5};
        double low = Math.max(0, .55 - at) / .55, up = Math.max(0, at - .55) / .45;
        return new double[]{to[0] - .03 - low * .22 + up * (.93 - to[0]) * .55, to[1] - up * to[1] * .3, to[2]};
    }

    /** That colour on one just born: an albino has nothing to be born dark with, it is only a little rosier. */
    public double[] born(double[] c) { return this == ALBINO ? new double[]{c[0] * .975, c[1] + .006, c[2] + .002} : new double[]{c[0] * .72, c[1] * .5, c[2] * .5}; }
    /** And on a very old one: the white a little dull, the black without its shine. */
    public double[] old(double[] c) { return this == ALBINO ? new double[]{c[0] * .955, c[1] * .8, c[2] + .004} : new double[]{c[0] + .018, c[1], c[2]}; }
}
