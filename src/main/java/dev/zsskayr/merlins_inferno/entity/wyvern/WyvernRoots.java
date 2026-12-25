package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.effect.RootedEffect;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** What a Verdant breathes, on the server. Tapped, thorns over a place; held, a gas and the spring it brings. Whoever either finds is rooted. */
final class WyvernRoots {
    private final WyvernEntity mob;
    private final WyvernSpring spring;

    WyvernRoots(WyvernEntity mob) {
        this.mob = mob;
        spring = new WyvernSpring(mob);
    }

    /** Thorns, all round the first thing in the way of its look. */
    void thorns() {
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 at = end();
        double wide = WyvernTuning.THORNS_WIDE;
        for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, AABB.ofSize(at, 2 * wide, 2 * wide, 2 * wide), mob::fairGame)) {
            if (victim.getBoundingBox().distanceToSqr(at) > wide * wide) continue;
            Vec3 way = victim.getBoundingBox().getCenter().subtract(at);
            double off = way.length();
            if (off > 1 && mob.clear(at, way.scale(1 / off), off) < off - .6) continue;
            if (mob.blown(victim, WyvernTuning.THORNS, 0) && victim.isAlive()) RootedEffect.root(victim, WyvernTuning.THORNS_HOLD, mob);
        }
        level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.MANGROVE_ROOTS.defaultBlockState()), at.x, at.y, at.z, 60, wide / 2, .6, wide / 2, .1);
    }

    /** Where they come down, on either side. */
    Vec3 end() {
        Vec3 along = mob.aim(1), from = mob.muzzle(along);
        double far = mob.clear(from, along, mob.shotReach());
        LivingEntity met = mob.inTheWay(from, along, far);
        return met != null ? met.getBoundingBox().getCenter() : from.add(along.scale(Math.max(0, far - .6)));
    }

    /** One tick of the gas. */
    void blow(int ticks) {
        spring.blow();
        if (ticks % 5 != 0) return;
        ServerLevel level = (ServerLevel) mob.level();
        Vec3 along = mob.aim(1), from = mob.muzzle(along);
        java.util.Set<LivingEntity> met = new java.util.HashSet<>(mob.streamed(from, along));
        for (LivingEntity victim : met) choke(victim, WyvernTuning.GAS);
        for (LivingEntity victim : mob.near()) if (!met.contains(victim)) choke(victim, WyvernTuning.GAS * WyvernTuning.AROUND_SHARE);
        if (ticks % 10 == 0 && spring.wide() > 0) for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, spring.reaches(), this::foe)) if (spring.holds(victim.blockPosition())) hold(victim);
    }
    /** In the gas itself it is hurt besides; where only the spring has come, it is held and no more. */
    private void choke(LivingEntity victim, float damage) {
        mob.blown(victim, damage, 0);
        if (victim.isAlive()) hold(victim);
    }
    private void hold(LivingEntity victim) {
        if (RootedEffect.root(victim, WyvernTuning.GAS_HOLD, mob)) mob.fought();
    }
    /** So wide a spring comes over many that have done nothing: it takes only those that are against it, or that it hunts. */
    private boolean foe(LivingEntity one) {
        if (!mob.fairGame(one)) return false;
        LivingEntity after = one instanceof Mob other ? other.getTarget() : null;
        return one == mob.getTarget() || mob.owned() && one instanceof Enemy || after != null && (after == mob || after == mob.rider() || mob.owned() && after == mob.getOwner());
    }
}
