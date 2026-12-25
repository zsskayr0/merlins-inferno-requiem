package dev.zsskayr.merlins_inferno.event;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.effect.RootedEffect;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityTeleportEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.entity.living.MobEffectEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/** What Rooted holds stays there: it neither walks, flies nor blinks away, and it hurts nothing. Off the ground, it is pulled down. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class RootedHandler {
    /** Blocks a tick that the roots draw it down by. */
    static final double PULL = .6;

    private RootedHandler() {}

    @SubscribeEvent static void before(EntityTickEvent.Pre event) {
        if (!(event.getEntity() instanceof LivingEntity one) || !RootedEffect.holds(one)) return;
        Vec3 moves = one.getDeltaMovement();
        one.setDeltaMovement(0, Math.min(0, moves.y), 0);
        if (one instanceof Player player && player.isFallFlying() && !player.level().isClientSide) player.stopFallFlying();
    }
    /** Whatever it did to get away, it is back over the place it was held in. A player's own machine moves the player. */
    @SubscribeEvent static void after(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof LivingEntity one) || one.level().isClientSide || one instanceof Player || one.isPassenger() || !RootedEffect.holds(one)) return;
        Vec3 was = new Vec3(one.xo, one.yo, one.zo), at = held(was, one.position());
        if (!at.equals(one.position())) one.setPos(at);
        double down = one.isInWater() || one.isInLava() ? 0 : drawn(one.onGround(), was.y - at.y);
        if (down > 0 && one.level().noBlockCollision(one, one.getBoundingBox().move(0, -down, 0))) one.setPos(at.x, at.y - down, at.z);
        else if (down > 0 && !one.noPhysics) one.move(MoverType.SELF, new Vec3(0, -down, 0));
        one.resetFallDistance();
        one.setDeltaMovement(0, Math.min(0, one.getDeltaMovement().y), 0);
    }
    /** Where it may be after a tick: no way aside, and none up. */
    static Vec3 held(Vec3 was, Vec3 is) { return new Vec3(was.x, Math.min(was.y, is.y), was.z); }
    /** How much further down it goes, having fallen so far by itself. */
    static double drawn(boolean stands, double fell) { return stands ? 0 : Math.max(0, PULL - fell); }

    // for those who see it: told once as it is caught, and once as it is let go
    @SubscribeEvent static void caught(MobEffectEvent.Added event) {
        MobEffectInstance roots = event.getEffectInstance(), had = event.getOldEffectInstance();
        if (roots != null && roots.is(ModEffects.ROOTED)) tell(event.getEntity(), Math.max(roots.getAmplifier(), had == null ? 0 : had.getAmplifier()) == RootedEffect.HELD);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) static void cured(MobEffectEvent.Remove event) {
        if (event.getEffect().is(ModEffects.ROOTED)) tell(event.getEntity(), false);
    }
    @SubscribeEvent(priority = EventPriority.LOWEST) static void over(MobEffectEvent.Expired event) {
        if (event.getEffectInstance() != null && event.getEffectInstance().is(ModEffects.ROOTED)) tell(event.getEntity(), false);
    }
    private static void tell(LivingEntity one, boolean held) {
        if (!one.level().isClientSide && one.getData(ModAttachments.ROOTED) != held) one.setData(ModAttachments.ROOTED, held);
    }

    @SubscribeEvent static void blink(EntityTeleportEvent.EnderEntity event) {
        if (RootedEffect.holds(event.getEntityLiving())) event.setCanceled(true);
    }
    @SubscribeEvent static void strike(LivingIncomingDamageEvent event) {
        if (event.getSource().getEntity() instanceof LivingEntity by && by != event.getEntity() && RootedEffect.holds(by)) event.setCanceled(true);
    }
}
