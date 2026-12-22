package dev.zsskayr.merlins_inferno.entity.combat.runtime;

/** The server's side of a {@link CombatActor}: the entity lends the brain its body. */
public interface CombatHost extends CombatActor {
    CombatBrain brain();

    /** Switches the body between walking and flying: navigation, move control and gravity. */
    void setAirborne(boolean air);
}
