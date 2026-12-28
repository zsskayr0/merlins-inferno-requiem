package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.core.particles.ItemParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageTypes;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** What an Ember Flask throws: an ember, or a charged one that leaves a burning pool where it lands. */
public class EmberFlask extends ThrowableItemProjectile {
    public EmberFlask(EntityType<? extends EmberFlask> type, Level level) { super(type, level); }
    EmberFlask(Level level, LivingEntity by) { super(ModEntityTypes.EMBER_FLASK.get(), by, level); }

    private boolean big;
    void big(boolean is) { big = is; }

    @Override protected Item getDefaultItem() { return ModItems.EMBER_FLASK.get(); }
    @Override protected void onHit(HitResult hit) {
        super.onHit(hit);
        if (!(level() instanceof ServerLevel server) || isRemoved()) return;
        Vec3 at = hit.getLocation();
        server.sendParticles(new ItemParticleOption(ParticleTypes.ITEM, getItem()), at.x, at.y + .1, at.z, 8, .1, .1, .1, .12);
        playSound(ModSounds.EMBER_BREAK.get(), 1, .9F + random.nextFloat() * .2F);
        if (big) EmberPool.spill(server, at, getOwner());
        else if (hit instanceof EntityHitResult on && on.getEntity() instanceof LivingEntity victim && Foes.fair(getOwner(), victim) && !victim.fireImmune()) {
            victim.igniteForSeconds(3);
            victim.hurt(damageSources().source(DamageTypes.IN_FIRE, this, getOwner()), 3);
        }
        discard();
    }
}
