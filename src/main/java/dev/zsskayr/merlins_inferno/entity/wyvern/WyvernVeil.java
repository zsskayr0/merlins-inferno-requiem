package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.effect.RootedEffect;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.player.Player;

/**
 * A Verdant going out of sight, and its rider with it, on the server. Whatever hunted either of them loses them, but for the
 * great ones. It ends in its own time, when it is asked to, when its rider gets off, and with the first blow of either.
 */
final class WyvernVeil {
    /** How far off they are still hunted from. */
    private static final double HUNTED = 64;

    private final WyvernEntity mob;
    /** When it will be gone, or -1; when it is seen again, and from when on it can do it once more. */
    private int goes = -1, ends, again;
    private boolean ridden;

    WyvernVeil(WyvernEntity mob) { this.mob = mob; }

    boolean ready() { return goes < 0 && !mob.veiled() && mob.tickCount >= again && !mob.breathing(); }

    /** Asked for by its rider, or by itself with none: out of sight, or back when it already is. */
    void ask(Player rider) {
        if (mob.veiled()) {
            end(true);
            return;
        }
        if (!ready()) {
            if (rider != null && mob.tickCount < again) WyvernBehaviour.tell(rider, "veil_rests", (again - mob.tickCount + 19) / 20);
            return;
        }
        goes = mob.tickCount + WyvernTuning.VEIL_DRAWS;
        if (mob.flying()) mob.flight().shows("air_vanish");
        else if (mob.ground().pace() < 2) mob.ground().act("vanish");
        mob.playSound(ModSounds.VERDANT_VANISH.get(), 1.6F, mob.voice().pitch());
    }
    void tick() {
        if (goes >= 0 && mob.tickCount >= goes) {
            goes = -1;
            ends = mob.tickCount + WyvernTuning.VEIL_LASTS;
            ridden = mob.ridden();
            mob.veil(true);
            lost();
        }
        if (!mob.veiled()) return;
        if (mob.tickCount >= ends) end(true);
        else if (ridden && !mob.ridden() || !mob.isAlive()) end(false);
    }
    /** One of the two has struck. */
    void broken() {
        goes = -1;
        if (mob.veiled()) end(false);
    }
    /** {@code shows}: it comes back of itself, and lets it be seen. */
    private void end(boolean shows) {
        mob.veil(false);
        again = mob.tickCount + WyvernTuning.VEIL_RESTS;
        if (shows && mob.flying() && !mob.breathing()) mob.flight().shows("air_appear");
        mob.playSound(ModSounds.VERDANT_APPEAR.get(), 1.4F, mob.voice().pitch());
    }

    /** Its ribbon has this long to come out before it is lit, and is told for this long after, in ticks. */
    static final int COMES = 8, TOLD = 40;
    /** That it can vanish again, told this many ticks after it was last seen to come back: a moment to come out, then lit. */
    static float rested(int since) {
        int t = since - WyvernTuning.VEIL_RESTS;
        return t < 0 || t >= COMES + TOLD ? -1 : t < COMES ? .99F : 1;
    }

    private void lost() { lost(mob.level(), mob.getBoundingBox()); }
    /** Whatever hunts somebody there who is out of sight now is after them no more. */
    static void lost(net.minecraft.world.level.Level level, net.minecraft.world.phys.AABB there) {
        for (Mob hunter : level.getEntitiesOfClass(Mob.class, there.inflate(HUNTED), one -> !RootedEffect.great(one))) {
            if (hunter instanceof WyvernEntity other && other.hunted() != null && WyvernEntity.unseen(other.hunted())) other.forget();
            LivingEntity after = hunter.getTarget();
            if (after != null && WyvernEntity.unseen(after)) {
                hunter.setTarget(null);
                hunter.getNavigation().stop();
            }
            var minds = hunter.getBrain();
            if (minds.hasMemoryValue(MemoryModuleType.ATTACK_TARGET) && minds.getMemory(MemoryModuleType.ATTACK_TARGET).filter(WyvernEntity::unseen).isPresent()) minds.eraseMemory(MemoryModuleType.ATTACK_TARGET);
        }
    }
}
