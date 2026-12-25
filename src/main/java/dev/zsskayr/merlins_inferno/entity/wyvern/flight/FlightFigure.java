package dev.zsskayr.merlins_inferno.entity.wyvern.flight;

import java.util.List;
import java.util.Locale;

/** Whole-body figures. Each is a list of stages; a stage ends by time or by its own test. Rates are turns over the stage. */
public enum FlightFigure {
    ROLL_SNAP(.8, 0, 0, stage(.78).roll(1)),
    ROLL_BARREL(0, 0, 0, stage(2.0).roll(1).pull(.55)),
    ROLL_CORKSCREW(1, 0, 0, stage(2.1).roll(3)),
    ROLL_LAZY(.15, 0, 0, stage(1.0).roll(.5), stage(1.5).belly(), stage(1.0).roll(.5)),
    LOOP(.12, 18, 9, arc(1).pitch(1)),
    IMMELMANN(.12, 0, 7, arc(.5).pitch(.5), stage(.8).roll(.5)),
    SPLIT_S(.5, 60, 0, stage(.6).roll(.5), arc(.5).pitch(.5)),
    STALL_TURN(0, 45, 0, stage(1.0).pitch(.235), untilStalled(3.2), stage(1.15).yaw(.5).coast(), stage(.8).coast().tucked(1)),
    KNIFE_EDGE(.1, 0, 0, stage(.5).roll(.25), stage(1.3).hold(), stage(.5).roll(-.25));

    /** Wings drawn in, the height it needs under it in blocks, and the push it gives itself. */
    public final double tuck, room, boost;
    final List<Stage> stages;

    FlightFigure(double tuck, double room, double boost, Stage... stages) {
        this.tuck = tuck;
        this.room = room;
        this.boost = boost;
        this.stages = List.of(stages);
    }
    public String id() { return name().toLowerCase(Locale.ROOT); }

    private static Stage stage(double seconds) { Stage s = new Stage(); s.seconds = seconds; return s; }
    private static Stage arc(double arc) { Stage s = new Stage(); s.arc = arc; return s; }
    private static Stage untilStalled(double most) { Stage s = new Stage(); s.stall = true; s.most = most; s.coast = true; return s; }

    static final class Stage {
        double seconds, arc, most, roll, pitch, yaw, pull, tuck = Double.NaN;
        boolean belly, hold, coast, stall;
        Stage roll(double v) { roll = v; return this; }
        Stage pitch(double v) { pitch = v; return this; }
        Stage yaw(double v) { yaw = v; return this; }
        Stage pull(double v) { pull = v; return this; }
        Stage tucked(double v) { tuck = v; return this; }
        Stage belly() { belly = true; return this; }
        Stage hold() { hold = true; return this; }
        Stage coast() { coast = true; return this; }
    }
}
