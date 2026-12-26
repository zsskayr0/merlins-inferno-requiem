package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.PandoraOpening.ease;
import static dev.zsskayr.merlins_inferno.client.PandoraOpening.part;

/**
 * One moment of the Hell Forge's screen opening or closing; every share runs from 0 (not there) to 1 (at rest).
 *
 * @param sheet   how much of the sheet the fire has written
 * @param bag     the same of the inventory's
 * @param forge   the forge itself, growing where it stands
 * @param ribbons how far they hang out
 * @param rise    how far heat and fuel have climbed to where they are
 * @param boxes   how much of the channels' boxes is there
 * @param dusk    the world darkened and blurred
 */
record ForgeOpening(float sheet, float bag, float forge, float ribbons, float rise, float boxes, float dusk) {
    static final float CLOSING = .55F, LENGTH = CLOSING;

    static ForgeOpening at(float t) {
        return new ForgeOpening(part(t, 0, .4F), part(t, .06F, .45F), ease(part(t, 0, .4F)), ease(part(t, .37F, LENGTH)),
                ease(part(t, .37F, LENGTH)), part(t, .37F, LENGTH), ease(part(t, 0, .45F)));
    }

    static ForgeOpening closing(float t) {
        float left = 1 - part(t, 0, .45F);
        return new ForgeOpening(left, left, ease(left), 1 - ease(part(t, 0, .18F)), 1, 1, 1 - ease(part(t, .1F, CLOSING)));
    }
}
