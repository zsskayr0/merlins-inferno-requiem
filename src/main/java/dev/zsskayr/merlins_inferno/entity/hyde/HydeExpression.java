package dev.zsskayr.merlins_inferno.entity.hyde;

import java.util.Random;

/**
 * What lies over every clip: where it looks, what its ears are doing, how it carries its head, whether its eyes are
 * shut. Degrees, as in the animation file; the model adds them to the pose, so no clip has to know about them.
 */
public final class HydeExpression {
    /** Neck and head pitch, how far the ears sit from neutral, and how quick it is to turn its head. */
    private record Bearing(float neck, float head, float ears, float quickness) {}

    private static final int VALUES = 8;
    private static final int YAW = 0, PITCH = 1, EAR_LEFT = 2, EAR_RIGHT = 3, NECK = 4, HEAD = 5, EARS = 6, PANT = 7;

    private final float[] was = new float[VALUES], now = new float[VALUES];
    private Random random;
    private int flick, flickEar, blink = 60, shut;
    private float flickTo;
    private boolean asleep;

    private static Bearing bearing(HydeLife.Persona p) {
        float neck = 0, head = 0, ears = 0, quick = .16F;
        if (p.is("bold")) { neck = -4; head = 2; ears = 2; }
        else if (p.is("calm")) { neck = 3; head = -1; ears = -4; quick = .09F; }
        else if (p.is("aggressive")) { neck = 5; head = -6; ears = -7; quick = .22F; }
        else if (p.is("cautious")) { neck = 4; head = -5; ears = 6; quick = .26F; }
        else if (p.is("curious")) { neck = -1; ears = 5; quick = .2F; }
        if (p.is("senior")) { neck += 4; head -= 3; quick *= .65F; }
        else if (p.is("baby") || p.is("child")) { neck -= 3; ears += 2; quick *= 1.3F; }
        else if (p.is("teen")) neck -= 2;
        return new Bearing(neck, head, ears, quick);
    }

    /**
     * @param yaw     to what it is watching, positive to its right; meaningless unless {@code watching}
     * @param pitch   positive downwards
     * @param carried whether the clip leaves its bearing to it: standing, sitting, lying awake, or on the move
     */
    void tick(HydeLife life, boolean watching, float yaw, float pitch, boolean carried, boolean winded, boolean dead) {
        var persona = life.persona();
        if (random == null) random = new Random(persona.seed() * 127L);
        System.arraycopy(now, 0, was, 0, VALUES);
        Bearing b = bearing(persona);
        asleep = dead || life.asleep();
        boolean look = watching && !asleep;
        ease(YAW, look ? clamp(yaw, 62) : 0, b.quickness);
        ease(PITCH, look ? clamp(pitch, 28) : 0, b.quickness);
        ease(NECK, carried ? b.neck : 0, .12F);
        ease(HEAD, carried ? b.head : 0, .12F);
        ease(EARS, carried ? b.ears : 0, .12F);
        ease(PANT, winded && carried ? 1 : 0, .08F);

        // One ear at a time goes off to check something, more often when it has reason to.
        if (flick > 0 && --flick > 0) ease(flickEar, flickTo, .55F);
        else {
            ease(EAR_LEFT, 0, .4F);
            ease(EAR_RIGHT, 0, .4F);
        }
        if (flick <= 0 && !dead && random.nextInt(asleep ? 260 : persona.is("cautious") ? 45 : persona.is("calm") ? 130 : 80) == 0) {
            flick = 4 + random.nextInt(asleep ? 4 : 14);
            flickEar = random.nextBoolean() ? EAR_LEFT : EAR_RIGHT;
            flickTo = (random.nextBoolean() ? 1 : -.6F) * (14 + random.nextInt(18));
        }
        if (shut > 0) shut--;
        else if (--blink <= 0) {
            shut = 3;
            blink = random.nextInt(6) == 0 ? 5 : 50 + random.nextInt(120);
        }
    }

    private void ease(int value, float target, float by) { now[value] += by * (target - now[value]); }
    private static float clamp(float v, float limit) { return Math.max(-limit, Math.min(limit, v)); }
    private float at(int value, float partial) { return was[value] + partial * (now[value] - was[value]); }

    public boolean eyesShut() { return asleep || shut > 0; }
    public float yaw(float partial) { return at(YAW, partial); }
    public float pitch(float partial) { return at(PITCH, partial); }
    public float neck(float partial) { return at(NECK, partial); }
    public float head(float partial) { return at(HEAD, partial); }
    public float ears(float partial) { return at(EARS, partial); }
    public float ear(boolean right, float partial) { return at(right ? EAR_RIGHT : EAR_LEFT, partial); }
    /** 0 to 1: how hard it is breathing through its mouth while it carries on. */
    public float panting(float partial) { return at(PANT, partial); }
}
