package dev.zsskayr.merlins_inferno.entity;

import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;

import software.bernie.geckolib.animation.RawAnimation;

/**
 * Client-side choice of the Starved's clip and of how fast it plays, one decision per tick.
 * <p>
 * Strides are authored at a known ground speed ({@code scripts/starved/starved_motion.py}, SPEED), so the rate is
 * the entity's real speed over that: planted hands and feet stay planted at any hunger. The posture (on all fours or
 * risen on its hind legs) is synced from the server; changing it plays a rise or a drop, in place or mid-stride.
 * Idles rotate between variants whenever one has played through, so it never repeats on a beat.
 */
public final class StarvedMotion {
    private static final String ANIM = "animation.starved.";
    // Authored ground speed of each stride, model pixels per second (16 per block).
    private static final double WALK_PX = 28, RUN_PX = 72, CHARGE_PX = 200, BIPED_PX = 25, MORPH_PX = 26.5;
    /** Blocks per tick of real movement below which it is standing. */
    private static final float MOVING = .018F;
    /** Into a gallop above this speed, back to a walk below the second. */
    private static final float RUN_IN = .152F, RUN_OUT = .132F;

    private final StarvedEntity starved;
    private final RandomSource random = RandomSource.create();
    private float speed;
    private boolean running;
    private boolean shownBiped;
    private String clip = "";
    private RawAnimation animation = RawAnimation.begin().thenLoop(ANIM + "idle");
    private int serial;
    private int lockTicks;
    private int idleTicks;
    private int idleLength;
    private String idle = "";
    private double rate = 1;
    private int blend = 3;
    private float previousTurn, turn;
    private float previousBodyYaw;
    // The jaw rests ajar; now and then it strains to close, shakes, and slips open again.
    private int strainCooldown = 60;
    private int strainTicks;
    private int strainLength;
    private float strainDepth;

    public StarvedMotion(StarvedEntity starved) {
        this.starved = starved;
    }

    /** Client tick: measure, then decide. */
    public void tick(boolean playingStrike) {
        float moved = (float) Math.hypot(this.starved.getX() - this.starved.xo, this.starved.getZ() - this.starved.zo);
        this.speed += (moved - this.speed) * .35F;
        this.previousTurn = this.turn;
        float yawStep = Mth.wrapDegrees(this.starved.yBodyRot - this.previousBodyYaw);
        this.previousBodyYaw = this.starved.yBodyRot;
        this.turn += (Mth.clamp(yawStep, -20, 20) - this.turn) * .3F;
        this.running = this.running ? this.speed > RUN_OUT : this.speed > RUN_IN;
        boolean biped = this.starved.isBiped();
        this.tickStrain(playingStrike);
        if (this.starved.isDeadOrDying()) {
            this.blend = 2;
            this.lockTicks = 0;
            this.play("death", false, 1);
            return;
        }
        // A strike from upright ends on all fours by itself.
        if (playingStrike) {
            this.shownBiped = biped;
            this.lockTicks = 0;
            return;
        }
        if (this.lockTicks > 0) {
            this.lockTicks--;
            return;
        }
        boolean moving = this.speed > MOVING;
        this.blend = 3;
        if (this.starved.getState() == StarvedEntity.STATE_WINDUP) {
            this.shownBiped = false;
            this.play("charge_windup", false, 1);
        } else if (this.starved.getState() == StarvedEntity.STATE_CHARGING) {
            this.shownBiped = false;
            this.play("charge", true, this.cadence(CHARGE_PX, .7, 1.5));
            this.blend = 2;
        } else if (biped != this.shownBiped) {
            // Rise or drop: mid-stride while walking, in place otherwise. Then hold it until it is done.
            String change = (biped ? "rise" : "drop") + (moving ? "_walk" : "");
            String after = biped ? (moving ? "walk_biped" : "idle_biped") : (moving ? (this.running ? "run" : "walk") : "idle");
            double r = moving ? this.cadence(MORPH_PX, .8, 1.35) : 1;
            this.clip = change;
            this.animation = RawAnimation.begin().thenPlay(ANIM + change).thenLoop(ANIM + after);
            this.serial++;
            this.rate = r;
            this.lockTicks = (int) Math.ceil(ticks(change) / r);
            this.shownBiped = biped;
            this.idle = "";
            this.blend = 4;
        } else if (moving) {
            this.idle = "";
            if (biped) {
                this.play("walk_biped", true, this.cadence(BIPED_PX, .6, 1.5));
            } else if (this.running) {
                this.play("run", true, this.cadence(RUN_PX, .6, 1.6));
            } else {
                this.play("walk", true, this.cadence(WALK_PX, .6, 1.6));
            }
        } else {
            this.chooseIdle(biped);
            this.play(this.idle, true, 1);
        }
    }

    private void tickStrain(boolean playingStrike) {
        boolean calm = !playingStrike && !this.starved.isDeadOrDying() && this.starved.getState() == StarvedEntity.STATE_IDLE;
        if (this.strainTicks > 0) {
            if (++this.strainTicks > this.strainLength || !calm) {
                this.strainTicks = 0;
            }
            return;
        }
        if (calm && --this.strainCooldown <= 0) {
            this.strainTicks = 1;
            this.strainLength = 16 + this.random.nextInt(14);
            this.strainDepth = 7 + this.random.nextFloat() * 4;
            this.strainCooldown = 50 + this.random.nextInt(110);
        }
    }

    /**
     * Degrees (animation file, negative closes) the jaw is pulled towards shut: a slow effort, a trembling hold
     * short of closing, then it gives and falls open again.
     */
    public float jawStrain(float partial) {
        if (this.strainTicks <= 0) {
            return 0;
        }
        float u = Math.min(1, (this.strainTicks + partial) / this.strainLength);
        float effort = u < .45F ? smooth(u / .45F) : u < .8F ? 1 : 1 - smooth((u - .8F) / .2F) * 1.2F;
        float shake = u > .3F && u < .82F ? Mth.sin((this.strainTicks + partial) * 2.6F) * .18F : 0;
        return -this.strainDepth * (effort + shake);
    }

    private static float smooth(float u) {
        u = Mth.clamp(u, 0, 1);
        return u * u * (3 - 2 * u);
    }

    private void chooseIdle(boolean biped) {
        boolean fresh = this.idle.isEmpty() || this.idle.contains("biped") != biped;
        if (!fresh && ++this.idleTicks < this.idleLength) {
            return;
        }
        String next;
        float roll = this.random.nextFloat();
        if (biped) {
            next = roll < .62F ? "idle_biped" : "idle_biped_watch";
        } else if (this.starved.getHunger() >= StarvedEntity.CHARGE_HUNGER) {
            next = roll < .6F ? "idle_hungry" : roll < .85F ? "idle_twitch" : "idle";
        } else {
            next = roll < .5F ? "idle" : roll < .75F ? "idle_twitch" : "idle_sniff";
        }
        // A variant that has just played is not picked twice in a row, except the plain idle.
        if (next.equals(this.idle) && !next.equals("idle") && !next.equals("idle_biped")) {
            next = biped ? "idle_biped" : "idle";
        }
        if (!fresh) {
            this.blend = 6;
        }
        this.idle = next;
        this.idleTicks = 0;
        this.idleLength = ticks(next);
        if (!next.equals(this.clip)) {
            return;
        }
        // The same idle again: restart it so its own variation is not lost.
        this.serial++;
    }

    private void play(String name, boolean loop, double rate) {
        this.rate = rate;
        if (name.equals(this.clip)) {
            return;
        }
        this.clip = name;
        this.animation = loop ? RawAnimation.begin().thenLoop(ANIM + name) : RawAnimation.begin().thenPlay(ANIM + name);
        this.serial++;
    }

    /** Playback rate that keeps a stride authored at {@code px} pixels per second on the ground. */
    private double cadence(double px, double min, double max) {
        return Mth.clamp(this.speed * 320.0 / px, min, max);
    }

    /** Clip lengths in ticks, as generated. */
    private static int ticks(String clip) {
        return switch (clip) {
            case "idle" -> 120;
            case "idle_twitch" -> 90;
            case "idle_sniff" -> 104;
            case "idle_hungry" -> 64;
            case "idle_biped" -> 100;
            case "idle_biped_watch" -> 80;
            case "rise" -> 22;
            case "drop" -> 16;
            case "rise_walk", "drop_walk" -> 20;
            default -> 20;
        };
    }

    public RawAnimation animation() { return this.animation; }
    public String clip() { return this.clip; }
    public int serial() { return this.serial; }
    public double rate() { return this.rate; }
    public int blend() { return this.blend; }
    /** Degrees per tick the body is turning, smoothed. */
    public float turn(float partial) { return Mth.lerp(partial, this.previousTurn, this.turn); }
    public float speed() { return this.speed; }
    public boolean shownBiped() { return this.shownBiped; }
}
