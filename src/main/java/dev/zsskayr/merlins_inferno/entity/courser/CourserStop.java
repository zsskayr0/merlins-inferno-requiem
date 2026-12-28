package dev.zsskayr.merlins_inferno.entity.courser;

/** When a Courser that ran is heard digging its feet in: as soon as it is plain that it means to stop, and once. */
final class CourserStop {
    /** Ticks it has to have been stopping, and fewest from one stop heard to the next. */
    static final int SURE = 3, REST = 30;
    private int stopping, rest;
    private boolean ran;

    /** {@code pace}: blocks a tick before this one; {@code runs}: the least of it that is a run; {@code stops}: it is asked to stand. True when it is to be heard. */
    boolean tick(double pace, double runs, boolean stops, boolean grounded) {
        if (rest > 0) rest--;
        if (!stops || !grounded) {
            stopping = 0;
            return false;
        }
        if (stopping++ == 0) ran = pace >= runs;
        if (!ran || stopping != SURE || rest > 0) return false;
        rest = REST;
        return true;
    }
}
