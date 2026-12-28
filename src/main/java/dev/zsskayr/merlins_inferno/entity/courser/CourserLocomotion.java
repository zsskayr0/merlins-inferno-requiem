package dev.zsskayr.merlins_inferno.entity.courser;

import static dev.zsskayr.merlins_inferno.entity.courser.CourserTuning.*;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;

/**
 * How a Courser goes over the ground, apart from the game: it goes where it faces, and turns the wider the faster it is. Blocks a tick.
 */
public final class CourserLocomotion {
    public enum Gait { STAND, WALK, TROT, RUN, SPRINT }
    /** What is asked of it: a pace, back when {@code back}, towards a heading; {@code most} holds it under so many blocks a tick, or is 0. */
    public record Drive(Gait gait, boolean back, float heading, boolean brake, double most) {
        public static Drive idle(float heading) { return new Drive(Gait.STAND, false, heading, false, 0); }
        public static Drive go(Gait gait, float heading) { return new Drive(gait, false, heading, false, 0); }
    }

    private double pace, rise;
    private float yaw;
    private Jump arc = Jump.NONE;

    public double pace() { return pace; }
    public double rise() { return rise; }
    public float yaw() { return yaw; }
    public boolean leaping() { return arc != Jump.NONE; }
    public void reset(float yaw) {
        this.yaw = yaw;
        pace = rise = 0;
        arc = Jump.NONE;
    }

    /** {@code grip}: 1 on firm ground, less on ice. {@code winded}: it will not hurry. */
    public void step(Drive asked, CourserTuning own, boolean grounded, boolean swims, double grip, boolean winded) {
        Gait gait = winded && asked.gait.ordinal() > Gait.WALK.ordinal() ? Gait.WALK : asked.gait;
        double bend = wrap(asked.heading - yaw), was = Math.abs(pace);
        double top = asked.back ? -BACK * own.stride() : swims ? switch (gait) {
            case STAND -> 0;
            case WALK, TROT -> SWIM * own.stride();
            default -> SWIM_FAST * own.stride();
        } : switch (gait) {
            case STAND -> 0;
            case WALK -> winded ? WEARY * own.stride() : own.walk();
            case TROT -> own.trot();
            case RUN -> own.run();
            case SPRINT -> own.sprint();
        };
        if (asked.brake) top = 0;
        if (asked.most > 0) top = Math.min(top, asked.most);
        if (grounded || swims) {
            double turns = own.turn(was) * (swims ? .6 : 1) * Math.min(1, .4 + .6 * grip), by = Math.clamp(bend, -turns, turns);
            yaw = (float) wrap(yaw + by);
            // the more it has to come round the less it has left to go ahead with
            double left = Math.abs(bend - by);
            if (top > own.walk() && left > 25) top = Math.max(own.walk(), top * own.keep(Math.max(.25, 1 - (left - 25) / 110)));
            double step;
            if (pace < top) step = (pace >= own.run() * .98 ? SPRINT_GAIN : GAIN) * own.acceleration();
            else step = (asked.brake ? BRAKE : top <= 0 ? COAST : EASE) * own.braking();
            step *= grip * (swims ? .4 : 1);
            pace = pace < top ? Math.min(top, pace + step) : Math.max(top, pace - step);
        } else yaw = (float) wrap(yaw + Math.clamp(bend, -3, 3));
    }
    /** Off the ground, one tick of it. */
    public void falls() {
        rise = arc != Jump.NONE && rise > -arc.launch() ? rise - arc.gravity() : (rise - .08) * .98;
    }
    public void leaps(Jump jump) {
        arc = jump;
        rise = jump.launch();
    }
    public void rise(double next) { rise = next; }
    public void landed() {
        rise = 0;
        arc = Jump.NONE;
    }
    /** What came of it: a wall takes its pace away. */
    public void moved(double along) {
        if (Math.abs(along) < Math.abs(pace) * .7) pace = Math.abs(along) < .004 ? pace * .5 : along;
    }
    public void push(double pace) { this.pace = pace; }

    public static double wrap(double angle) { return ((angle + 180) % 360 + 360) % 360 - 180; }
}
