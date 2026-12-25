package dev.zsskayr.merlins_inferno.entity;

import dev.zsskayr.merlins_inferno.registry.ModItems;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;

/**
 * The healing a Prime Cut, or a delicacy, gives a mount: a share of its full health, paid out over ten seconds. Another cut starts the
 * ten seconds again rather than stacking. Not saved: what is left is lost on unload.
 */
public final class MealMend {
    public static final float RAW = 0.25F;
    public static final float COOKED = 0.15F;
    private static final int TICKS = 200;

    private float perTick;
    private int left;

    /** Share of maximum health a piece of this mends; 0 for food that heals the ordinary way. */
    public static float share(ItemStack stack) {
        // Infernal Sinew is the Krandal's delicacy; nothing else that reads this counts it as food.
        if (stack.is(ModItems.PRIME_CUT.get()) || stack.is(ModItems.INFERNAL_SINEW.get())) return RAW;
        return stack.is(ModItems.COOKED_PRIME_CUT.get()) || stack.is(ModItems.FROZEN_PRIME_CUT.get())
                || stack.is(ModItems.SEASONED_PRIME_CUT.get()) ? COOKED : 0;
    }

    public void start(LivingEntity eater, float share) {
        perTick = Math.max(left > 0 ? perTick : 0, eater.getMaxHealth() * share / TICKS);
        left = TICKS;
    }

    /** Server, every tick. */
    public void tick(LivingEntity eater) {
        if (left <= 0 || !eater.isAlive()) return;
        left--;
        eater.heal(perTick);
    }
}
