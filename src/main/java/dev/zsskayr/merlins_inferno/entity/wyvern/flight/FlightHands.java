package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

/**
 * What a rider's keys mean to a flying wyvern. Slow, the keys move it a little any way;
 * ahead, held, it gathers way until it is flying. Then the view is the way; ahead keeps it beating its wings and, let go, it glides on;
 * drive speeds it up and up bends its way. Down, high in the air, is the dive, wherever the view points; near the ground it lands.
 */
public final class FlightHands {
    public record Keys(boolean ahead, boolean brake, boolean drive, boolean down, boolean up, double side, boolean back) {}
    /** How steeply it throws itself down. */
    private static final double STEEP = -1.05;
    private double tilt, bend;
    private boolean landing, diving;

    /** Down is held near the ground: it means to stand on it. */
    public boolean landing() { return landing; }

    public FlightInput ask(Keys k, double yaw, double pitch, FlightSim sim, double low, double dt) {
        // the room it needs to come out of whatever it is doing with the ground still under it
        double room = 6 + Math.max(0, -sim.v[1]) * 1.1 + sim.speed * .16;
        diving = k.down && !k.brake && !landing && sim.hover < .5 && low > room + (diving ? 0 : 8);
        tilt += ((diving ? 1 : 0) - tilt) * (1 - Math.exp(-dt * 7));
        bend += ((k.down && !diving ? -.75 : 0) + (k.up ? .7 : 0) - bend) * (1 - Math.exp(-dt * 7));
        pitch = lerp(pitch + bend, Math.min(pitch, STEEP), tilt);
        double sink = -clamp(.35 + low / 22, .45, 2.6);
        if (sim.spent()) {
            // nothing left and no more to give: it glides down, whatever is asked
            sim.drop();
            landing = low < 26;
            return low > 26 && sim.hover < .5 ? new FlightInput(yaw, -.32, false, false, false, false, 0, 0)
                    : new FlightInput(yaw, 0, false, true, false, false, 0, sink);
        }
        boolean brake = k.brake, go = !brake && (k.ahead || k.drive || k.up && sim.hover < .5);
        landing = k.down && !k.drive && sim.figure() == null && (landing || low < room);
        if (landing) {
            go = false;
            // held ahead as well it comes in running; otherwise wings out, feet forward
            brake = !k.ahead || sim.speed > 19;
            pitch = k.ahead ? clamp(pitch, -.24, -.12) : clamp(pitch, -.25, .3);
        }
        // gliding it has only the way it brought: as that runs out its nose comes down, and it never hangs still
        if (!go && !brake && !landing && sim.hover < .5) pitch = Math.min(pitch, (sim.speed - 16) * .07);
        double lift = k.up ? 1 : landing || brake ? k.down || k.brake && !k.back ? sink : 0 : k.down ? sink : 0;
        if (sim.hover > .5 && k.drive) lift = Math.max(lift, .25);
        return new FlightInput(yaw, clamp(pitch, -1.35, 1.3), go, brake && sim.figure() == null, k.drive && !brake, diving, k.side, lift, k.back && !landing);
    }
}
