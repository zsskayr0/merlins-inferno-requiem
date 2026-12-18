package dev.zsskayr.merlins_inferno.entity.hyde;

/** Stable wire identifiers; append new states rather than reordering these. */
public enum HydeMovementState {
    IDLE, WALK, TROT, RUN, SPRINT, BRAKE, DRIFT_LEFT, DRIFT_RIGHT, JUMP, GLIDE, LANDING,
    CHARGE, IMPACT, EXHAUSTED, THREAT, SUBMITTED,
    SWIM, SWIM_IDLE, CLIMB, CLIMB_IDLE, CLIMB_DOWN, CLIMB_LEFT, CLIMB_RIGHT, EXHAUSTED_EXTREME,
    SIT, LIE, CLIMB_SLIDE, EAT, DRINK;

    public boolean swimming() { return this == SWIM || this == SWIM_IDLE; }
    public boolean climbing() {
        return switch (this) {
            case CLIMB, CLIMB_IDLE, CLIMB_DOWN, CLIMB_LEFT, CLIMB_RIGHT, CLIMB_SLIDE -> true;
            default -> false;
        };
    }

    private static final HydeMovementState[] BY_ID = values();
    public static HydeMovementState fromId(int id) {
        return id >= 0 && id < BY_ID.length ? BY_ID[id] : IDLE;
    }
    public String animation() {
        return switch (this) {
            case THREAT -> "growl";
            case SUBMITTED -> "exhausted";
            default -> name().toLowerCase(java.util.Locale.ROOT);
        };
    }
}
