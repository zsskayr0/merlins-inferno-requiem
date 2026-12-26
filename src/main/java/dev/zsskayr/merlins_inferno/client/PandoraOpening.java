package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.paper.PaperMotion.unit;

/**
 * One moment of the Box's opening or closing; every share runs from 0 (shut, where it was) to 1 (open, at rest).
 *
 * @param rise  from where it was to the middle of the screen
 * @param grow  only from the hand: from there to its full size
 * @param clip  seconds into the Box's own opening clip
 * @param light what shines out of it
 * @param sheet how far the sheet has come up
 * @param ink   how much of the circle is written
 * @param aside the inventory out from behind the sheet
 * @param dusk  the world darkened and blurred
 */
record PandoraOpening(float rise, float grow, float clip, float light, float sheet, float ink, float aside, float dusk) {
    static final float CLIP = .65F, CLOSING = 1.05F;
    /** Taken from the hand, it is on its way for this long before the rest begins. */
    private static final float FROM_HAND = .28F;

    /** Seconds until all of it is done. */
    static float length(boolean stands) { return 1.55F + (stands ? 0 : FROM_HAND); }

    /** {@code t} seconds after it was opened, where it {@code stands} in the world or from the hand. */
    static PandoraOpening at(boolean stands, float t) {
        float s = stands ? t : t - FROM_HAND, clip = CLIP * part(s, .12F, .12F + CLIP);
        return new PandoraOpening(ease(part(t, 0, stands ? 1 : .5F)), stands ? 1 : ease(part(t, .4F, 1.25F)), clip, light(clip),
                ease(part(s, .58F, .98F)), part(s, .55F, 1.4F), ease(part(s, 1.15F, 1.55F)), ease(part(s, .1F, 1.1F)));
    }

    /** {@code t} seconds after it was closed: the inventory goes first, then the sheet, the lid, and the Box goes home. */
    static PandoraOpening closing(boolean stands, float t) {
        float home = 1 - ease(part(t, .4F, CLOSING)), clip = CLIP * (1 - part(t, .3F, .62F));
        return new PandoraOpening(home, stands ? 1 : home, clip, light(clip), 1 - ease(part(t, .08F, .34F)), 1, 1 - ease(part(t, 0, .24F)), 1 - ease(part(t, .4F, 1)));
    }

    private static float light(float clip) { return ease(part(clip, .4F, .62F)); }
    static float part(float v, float from, float to) { return unit((v - from) / (to - from)); }
    static float ease(float v) { return v * v * (3 - 2 * v); }
}
