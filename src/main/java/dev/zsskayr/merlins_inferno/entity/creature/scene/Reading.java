package dev.zsskayr.merlins_inferno.entity.creature.scene;

import net.minecraft.world.entity.LivingEntity;

/** The place of a scene while it is being read, a part of it each tick. */
interface Reading {
    /** True once all of it is read. */
    boolean tick();
    /** Somebody who is there and will not get out of the way. */
    void stands(LivingEntity one);
    Land land();
}
