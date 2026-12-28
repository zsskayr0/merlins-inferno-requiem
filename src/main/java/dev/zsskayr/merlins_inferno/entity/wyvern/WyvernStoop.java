package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;

/** Throwing itself down on something out of the air, worked out by the moment. */
interface WyvernStoop {
    /** A moment of that, this many seconds into the tick; {@code low} is where its core is as it stands. */
    void stoop(FlightSim sim, double late, double low, double dt);
}
