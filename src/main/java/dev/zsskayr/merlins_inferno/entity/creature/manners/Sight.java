package dev.zsskayr.merlins_inferno.entity.creature.manners;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;

/** Something worth pointing out. {@code who} is null for what does not move, and {@code key} is what it is remembered by. */
public record Sight(Kind kind, String key, Vec3 at, Entity who) {
    public enum Kind { KIN, BEAST, PREY, PEOPLE, PLACE, PEAK, LAND, SKY, HOME, LAVA, DEN }

    public Vec3 place() { return who == null ? at : who.position().add(0, who.getBbHeight() * .7, 0); }
    /** Not something one can get to. */
    public boolean endless() { return kind == Kind.SKY; }
}
