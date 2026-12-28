package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.effect.RootedEffect;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.network.WyvernCharmPayload;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A Tempest's wind in a fan. In the left hand a stroke throws back what stands before its bearer and throws the bearer the
 * other way; in the right the wind turns round, drawing things in and throwing the bearer forward. In either hand it gives a
 * second jump; with a bonded Tempest, held, it blows, the same way round.
 */
public class GaleFanItem extends CharmItem {
    private static final float STROKE = 15, JUMP = 12, BLOW = 1.1F;
    private static final int WAIT = 10, BLOWS_AT = 8;
    /** Blocks a tick a stroke throws its own bearer. */
    private static final double RECOIL = .85;

    public GaleFanItem(Properties properties) { super(properties); }

    @Override public WyvernSpecies species() { return WyvernSpecies.TEMPEST; }

    /** Whether, in that hand, its wind draws in: it does in the right one. */
    public static boolean pulls(LivingEntity bearer, InteractionHand hand) {
        return (hand == InteractionHand.MAIN_HAND ? bearer.getMainArm() : bearer.getMainArm().getOpposite()) == HumanoidArm.RIGHT;
    }

    @Override protected void passes(ItemStack stack, Level level, Entity bearer, long ticks) {
        float rate = .3F;
        var at = bearer.blockPosition();
        if (level.isRainingAt(at.above()) || bearer.getY() > 120) rate *= 2;
        else if (!level.canSeeSky(at.above()) && bearer.getY() < 50) rate *= .35F;
        set(stack, state(stack).fill() + rate * ticks, 0);
    }

    private static void sound(Level level, Player player, SoundEvent sound, float volume, float pitch) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, pitch);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!tempered(stack)) return InteractionResultHolder.pass(stack);
        boolean stroke = spend(player, stack, STROKE);
        if (!stroke && !upgraded(stack)) return InteractionResultHolder.fail(stack);
        boolean pull = pulls(player, hand);
        if (stroke) {
            player.getCooldowns().addCooldown(this, WAIT);
            player.awardStat(Stats.ITEM_USED.get(this));
            // the bearer's motion is their own machine's to move
            if (level.isClientSide && !player.isPassenger()) {
                Vec3 back = player.getLookAngle().scale(pull ? RECOIL : -RECOIL), was = player.getDeltaMovement();
                // it only ever lifts: however they aim, a stroke never drives its bearer into the ground
                player.setDeltaMovement(GaleStroke.held(was, new Vec3(was.x * .4 + back.x, Math.max(back.y, .2), was.z * .4 + back.z)));
            }
            if (level instanceof ServerLevel server) {
                player.resetFallDistance();
                for (LivingEntity victim : CharmAim.cone(player, GaleStroke.REACH, 40)) push(player, victim, GaleStroke.AWAY, GaleStroke.UP, pull);
                GaleWorld.stroke(server, player, pull);
                sound(level, player, ModSounds.FAN_STROKE.get(), .9F, .92F + level.random.nextFloat() * .16F);
                PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, WyvernCharmPayload.fan(player));
            }
        }
        if (upgraded(stack)) player.startUsingItem(hand);
        return InteractionResultHolder.consume(stack);
    }
    private static void push(Player player, LivingEntity victim, double away, double up, boolean pull) {
        if (victim.isPassenger() || RootedEffect.great(victim)) return;
        double held = 1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
        if (held <= 0) return;
        Vec3 out = victim.position().subtract(player.position()).multiply(1, 0, 1);
        // drawn in, one stops short of the bearer instead of flying past them
        if (pull) away = -Math.min(away, Math.max(0, out.length() - 1.5) / 5.3);
        out = out.lengthSqr() < .01 ? player.getLookAngle().multiply(1, 0, 1).normalize() : out.normalize();
        victim.setDeltaMovement(out.x * away * held, up * held, out.z * away * held);
        victim.hurtMarked = true;
    }

    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }
    @Override public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        int used = getUseDuration(stack, user) - left;
        if (!(user instanceof Player player) || used < BLOWS_AT) return;
        if (!spend(player, stack, BLOW)) {
            player.stopUsingItem();
            return;
        }
        Vec3 look = player.getLookAngle();
        boolean pull = pulls(player, player.getUsedItemHand());
        if (level.isClientSide) {
            var r = level.random;
            Vec3 mouth = player.getEyePosition().add(look.scale(.8)).add(0, -.3, 0);
            Vec3 way = look.scale(pull ? -.7 : .7);
            if (pull) mouth = mouth.add(look.scale(4));
            for (int i = 0; i < 4; i++) level.addParticle(ParticleTypes.CLOUD, mouth.x, mouth.y, mouth.z,
                    way.x + (r.nextDouble() - .5) * .2, way.y + (r.nextDouble() - .5) * .2, way.z + (r.nextDouble() - .5) * .2);
            // blowing, looking down bears them up; drawing in, looking up does
            if (!player.isPassenger()) {
                Vec3 by = look.scale(pull ? .11 : -.11), was = player.getDeltaMovement();
                player.setDeltaMovement(GaleStroke.held(was, was.add(by.x, Math.max(by.y, 0), by.z)));
            }
            return;
        }
        if (pull ? look.y > .5 : look.y < -.5) player.resetFallDistance();
        if (used % 16 == 0) sound(level, player, ModSounds.FAN_BREATH.get(), .9F, 1);
        if (used % 4 != 0) return;
        for (LivingEntity victim : CharmAim.cone(player, 8, 28)) {
            push(player, victim, .55, .12, pull);
            if (used % 20 == 0) victim.hurt(player.damageSources().indirectMagic(player, player), 1);
        }
    }

    /** Server: a second jump was taken off it. */
    public static void jumped(Player player, ItemStack stack) {
        if (!tempered(stack) || !spend(player, stack, JUMP)) return;
        player.resetFallDistance();
        sound(player.level(), player, ModSounds.FAN_JUMP.get(), .8F, .92F + player.getRandom().nextFloat() * .16F);
        ((ServerLevel) player.level()).sendParticles(ParticleTypes.CLOUD, player.getX(), player.getY(), player.getZ(), 8, .3, .05, .3, .02);
    }
    /** Either side: whether there is breath in it for a second jump. */
    public static boolean canJump(Player player, ItemStack stack) { return stack.getItem() instanceof GaleFanItem && tempered(stack) && (player.hasInfiniteMaterials() || state(stack).fill() >= JUMP); }
}
