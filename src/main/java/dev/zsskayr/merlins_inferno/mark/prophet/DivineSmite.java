package dev.zsskayr.merlins_inferno.mark.prophet;

import java.util.Comparator;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import dev.zsskayr.merlins_inferno.registry.ModEffects;
import dev.zsskayr.merlins_inferno.registry.ModTags;

/**
 * The Divine Smite: the bearer calls the light down on the consecrated foe in their sight and it consumes that foe's Sanctified.
 * <p>
 * The client only says the key was pressed ({@code network.ProphetSmitePayload}); everything is decided here, and in this order -
 * nothing is paid until everything that can fail has been checked: the Mark, the Silence, the cooldown, the target (found by the
 * server's own ray, in range and in clear sight, consecrated, and one the bearer may harm), and the Fervor (or the Offering that
 * would make up for it). Only then does it pay, strike, and leap.
 * <ul>
 *     <li><b>Damage:</b> the Echo of Punishment every Prophet shares on that foe (spent by the strike), capped by the world's
 *     Circle, times the counted level ({@link SmiteMath}); x1.5 on demons.</li>
 *     <li><b>Fervor IV</b> (held right before paying): through armor. <b>Fervor V</b>, or a demon struck: it leaps to up to
 *     {@link ProphetSettings#chainMaxTargets} consecrated foes nearby, once - a leap never leaps again, and the light is an indirect
 *     source, so it neither consecrates, nor spreads Sanctified, nor feeds the Echo.</li>
 *     <li><b>A kill</b> (the struck foe or a leap) gives {@link ProphetSettings#killRefund} back, once per Smite.</li>
 *     <li><b>Multiplayer:</b> the Prophets' Echoes on a foe add up, and one Smite spends them all: one prepares, another
 *     detonates with everything. A Prophet with no stake of their own in a foe other Prophets hold cannot detonate it (nothing
 *     is paid). The Sanctified of a Seraphium blade, a geode or Lyrium is anyone's: the Smite consumes it and counts it.</li>
 * </ul>
 */
public final class DivineSmite {
    /** Extra reach for the server's pick, so a foe at the crosshair's edge on the client is not missed. */
    private static final double PICK_MARGIN = 0.4;

    private DivineSmite() {
    }

    public enum Outcome {
        NOT_BEARER, SILENCED, COOLING_DOWN, NO_TARGET, NOT_YOURS, NO_FERVOR, STRUCK, REBUKED
    }

    public static Outcome tryCast(ServerPlayer player) {
        return tryCast(player, false);
    }

    /**
     * The key was tapped (the Smite) or held (the {@link Rebuke}). Both are checked and paid alike; only what follows differs.
     */
    public static Outcome tryCast(ServerPlayer player, boolean rebuke) {
        if (!ProphetMark.bears(player) || !player.isAlive() || player.isSpectator()) {
            return Outcome.NOT_BEARER;
        }
        ServerLevel level = player.serverLevel();
        ProphetSettings s = ProphetMark.settings();
        long now = level.getServer().overworld().getGameTime();
        if (ProphetMark.silenced(player)) {
            level.playSound(null, player.blockPosition(), SoundEvents.BELL_BLOCK, SoundSource.PLAYERS, 0.35F, 0.5F);
            return Outcome.SILENCED;
        }
        if (now < player.getData(ProphetAttachments.SMITE_READY_AT)) {
            return Outcome.COOLING_DOWN;
        }
        LivingEntity target = findTarget(player, s.smiteRange());
        if (target == null) {
            return Outcome.NO_TARGET;
        }
        MobEffectInstance sanctified = target.getEffect(ModEffects.SANCTIFIED);
        if (sanctified == null) {
            return Outcome.NO_TARGET;
        }
        if (!ProphetMark.ECHO.mayDetonate(target.getUUID(), player.getUUID(), now, s)) {
            level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.3F, 1.6F);
            return Outcome.NOT_YOURS;
        }

        // Can it be paid? Fervor first, the Offering only when there is none to pay with.
        Fervor fervor = ProphetMark.fervor(player);
        ItemStack offhand = player.getOffhandItem();
        int offering = 0;
        if (fervor.level() < s.smiteCost()) {
            int gain = ProphetMark.offeringGain(offhand, s);
            boolean ready = now >= player.getData(ProphetAttachments.OFFERING_READY_AT);
            if (fervor.level() > 0 || gain <= 0 || !ready || fervor.level() + gain < s.smiteCost()) {
                level.playSound(null, player.blockPosition(), SoundEvents.FIRE_EXTINGUISH, SoundSource.PLAYERS, 0.3F, 1.6F);
                return Outcome.NO_FERVOR;
            }
            offering = gain;
        }

        // Everything checked: pay.
        if (offering > 0) {
            if (!player.getAbilities().instabuild) {
                offhand.shrink(1);
            }
            player.setData(ProphetAttachments.OFFERING_READY_AT, now + s.offeringCooldownTicks());
            fervor.add(offering, s);
            level.sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(), 16, 0.3, 0.5, 0.3, 0.03);
        }
        int before = fervor.level();
        fervor.spend(s.smiteCost());
        player.setData(ProphetAttachments.SMITE_READY_AT, now + s.smiteCooldownTicks());
        ProphetMark.markCombat(player, now);

        if (rebuke) {
            rebuke(level, player, target, sanctified, fervor, before, offering, s);
            return Outcome.REBUKED;
        }

        // Strike.
        int counted = SmiteMath.countedLevel(sanctified.getAmplifier(), s);
        double echo = ProphetMark.ECHO.sharedEcho(target.getUUID(), now, s);
        int circle = dev.zsskayr.merlins_inferno.attachment.ProgressionHelper.circle(level);
        double base = SmiteMath.baseDamage(echo, counted, circle, s);
        boolean demon = isDemon(target);
        DamageSource source = source(level, player, SmiteMath.pierces(before, s));
        Hit first = strike(level, player, target, source, SmiteMath.forTarget(base, demon, s));
        boolean killed = first.killed();
        showStrike(level, target, true);
        StringBuilder report = s.debugReport() ? new StringBuilder() : null;
        if (report != null) {
            report.append(String.format(java.util.Locale.ROOT, "[Smite] Fervor %d%s, Echo %.1f (cap %.0f), N=%d (Sanctified %d), base %.1f%s%s -> %s %.1f%s",
                    before, offering > 0 ? " (offering +" + offering + ")" : "", echo, s.echoCap(circle), counted, sanctified.getAmplifier() + 1, base,
                    demon ? " x" + s.demonMultiplier() + " demon" : "", SmiteMath.pierces(before, s) ? ", piercing" : "",
                    target.getName().getString(), first.taken(), first.killed() ? " KILL" : ""));
        }

        // Leap, once.
        if (SmiteMath.leaps(before, demon, s)) {
            List<LivingEntity> near = level.getEntitiesOfClass(LivingEntity.class, target.getBoundingBox().inflate(s.chainRadius()),
                    e -> e != target && e.hasEffect(ModEffects.SANCTIFIED) && e.distanceTo(target) <= s.chainRadius() && canSmite(player, e)
                            && ProphetMark.ECHO.mayDetonate(e.getUUID(), player.getUUID(), now, s));
            near.sort(Comparator.comparingDouble(e -> e.distanceToSqr(target)));
            for (LivingEntity next : near.subList(0, Math.min(near.size(), s.chainMaxTargets()))) {
                Hit leap = strike(level, player, next, source, SmiteMath.leap(base, isDemon(next), s));
                killed |= leap.killed();
                showStrike(level, next, false);
                if (report != null) {
                    report.append(String.format(java.util.Locale.ROOT, " | leap %s %.1f%s", next.getName().getString(), leap.taken(),
                            leap.killed() ? " KILL" : ""));
                }
            }
        }

        if (killed) {
            fervor.add(s.killRefund(), s);
        }
        ProphetMark.save(player, fervor);
        ProphetHandler.display(player, fervor.level());
        if (report != null) {
            report.append(" | Fervor now ").append(fervor.level()).append(", embers ").append(fervor.embers());
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(report.toString()));
        }
        return Outcome.STRUCK;
    }

    /**
     * The Rebuke: the foe's Sanctified is consumed and no light falls - no damage, no Echo spent, no refund. The foe is held, a
     * demon or an undead flees, a boss is only interrupted ({@link Rebuke}). Against a follower of El it weighs as a blow.
     */
    private static void rebuke(ServerLevel level, ServerPlayer player, LivingEntity target, MobEffectInstance sanctified, Fervor fervor,
            int before, int offering, ProphetSettings s) {
        int counted = SmiteMath.countedLevel(sanctified.getAmplifier(), s);
        target.removeEffect(ModEffects.SANCTIFIED);
        ProphetMark.ECHO.rebuked(target.getUUID());
        ProphetHandler.rebuked(player, target, level);
        Rebuke.Response response = Rebuke.response(target.getType().is(ProphetMark.REBUKE_BOSS),
                target.getType().is(ProphetMark.REBUKE_FLEES), ProphetHandler.canFlee(target));
        int ticks = Rebuke.ticks(response, counted, s);
        if (ticks > 0) {
            if (response == Rebuke.Response.FLEE && target instanceof net.minecraft.world.entity.PathfinderMob mob) {
                RebukedFleeGoal.flee(mob, player, ticks);
            } else {
                target.addEffect(new MobEffectInstance(ModEffects.PARALYSIS, ticks, 0, false, true), player);
                if (target instanceof net.minecraft.world.entity.Mob mob) {
                    mob.getNavigation().stop();
                }
            }
        }
        ProphetMark.save(player, fervor);
        ProphetHandler.display(player, fervor.level());
        // Provisional, until the Mark's own effects: a word, not a light.
        level.sendParticles(ParticleTypes.ENCHANT, target.getX(), target.getY() + target.getBbHeight() * 0.6, target.getZ(), 24,
                target.getBbWidth() * 0.4, target.getBbHeight() * 0.3, target.getBbWidth() * 0.4, 0.6);
        level.playSound(null, target.blockPosition(), SoundEvents.BELL_RESONATE, SoundSource.PLAYERS, 0.7F, 0.8F);
        level.playSound(null, player.blockPosition(), SoundEvents.EVOKER_PREPARE_WOLOLO, SoundSource.PLAYERS, 0.25F, 1.6F);
        if (s.debugReport()) {
            player.sendSystemMessage(net.minecraft.network.chat.Component.literal(String.format(java.util.Locale.ROOT,
                    "[Rebuke] Fervor %d%s, N=%d (Sanctified %d) -> %s %s %d ticks | Fervor now %d", before,
                    offering > 0 ? " (offering +" + offering + ")" : "", counted, sanctified.getAmplifier() + 1,
                    target.getName().getString(), response.name().toLowerCase(java.util.Locale.ROOT), ticks, fervor.level())));
        }
    }

    /** What one strike took from its foe (health and absorption), and whether it fell. */
    private record Hit(float taken, boolean killed) {
    }

    /** One strike of the light: the foe's Sanctified is consumed with it, and the Echo every Prophet had on it is spent. */
    private static Hit strike(ServerLevel level, Player player, LivingEntity foe, DamageSource source, double damage) {
        foe.removeEffect(ModEffects.SANCTIFIED);
        ProphetMark.ECHO.detonated(foe.getUUID());
        float before = foe.getHealth() + foe.getAbsorptionAmount();
        foe.hurt(source, (float) Math.min(damage, Float.MAX_VALUE));
        return new Hit(Math.max(0.0F, before - foe.getHealth() - foe.getAbsorptionAmount()), !foe.isAlive());
    }

    private static boolean isDemon(LivingEntity entity) {
        return entity.getType().is(ModTags.EntityTypes.DEMON);
    }

    /** The light comes from no thing in the world: caused by the bearer, with no direct entity (see the class notes). */
    private static DamageSource source(ServerLevel level, Player player, boolean piercing) {
        ResourceKey<DamageType> type = piercing ? ProphetMark.SMITE_PIERCING : ProphetMark.SMITE;
        return new DamageSource(level.registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type), null, player);
    }

    /** The server's own pick: the first entity along the bearer's sight, stopped by blocks, within range. */
    @Nullable
    static LivingEntity findTarget(Player player, double range) {
        Vec3 eye = player.getEyePosition();
        Vec3 look = player.getViewVector(1.0F);
        Vec3 end = eye.add(look.scale(range));
        HitResult block = player.level().clip(new ClipContext(eye, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (block.getType() != HitResult.Type.MISS) {
            end = block.getLocation();
        }
        // The nearest foe whose box (with a little leeway around the crosshair) the sight line crosses before any block.
        AABB box = player.getBoundingBox().expandTowards(look.scale(range)).inflate(1.0 + PICK_MARGIN);
        LivingEntity best = null;
        double bestDistance = Double.MAX_VALUE;
        for (LivingEntity candidate : player.level().getEntitiesOfClass(LivingEntity.class, box, e -> canSmite(player, e))) {
            AABB bounds = candidate.getBoundingBox().inflate(candidate.getPickRadius() + PICK_MARGIN);
            java.util.Optional<Vec3> crossing = bounds.contains(eye) ? java.util.Optional.of(eye) : bounds.clip(eye, end);
            if (crossing.isPresent()) {
                double distance = eye.distanceToSqr(crossing.get());
                if (distance < bestDistance) {
                    bestDistance = distance;
                    best = candidate;
                }
            }
        }
        return best;
    }

    /** Whom the light may fall on: the living, not the bearer, their allies or their own animals, and other players only where PvP is on. */
    static boolean canSmite(Player player, LivingEntity target) {
        if (target == player || !target.isAlive() || !target.isPickable() || target.isSpectator() || target.isInvulnerable()) {
            return false;
        }
        if (target instanceof Player other && (!player.canHarmPlayer(other) || other.isCreative())) {
            return false;
        }
        if (target instanceof OwnableEntity owned && player.getUUID().equals(owned.getOwnerUUID())) {
            return false;
        }
        Entity vehicle = player.getVehicle();
        return target != vehicle && !player.isAlliedTo(target);
    }

    private static void showStrike(ServerLevel level, LivingEntity foe, boolean primary) {
        double x = foe.getX();
        double z = foe.getZ();
        double top = foe.getY() + foe.getBbHeight();
        // A column of light falling on the foe, through whatever stands above: the heavens see underground too.
        for (int i = 0; i < (primary ? 10 : 5); i++) {
            level.sendParticles(ParticleTypes.END_ROD, x, top + i * 0.6, z, 2, 0.05, 0.1, 0.05, 0.0);
        }
        level.sendParticles(ParticleTypes.ELECTRIC_SPARK, x, foe.getY() + foe.getBbHeight() * 0.5, z, primary ? 24 : 10,
                foe.getBbWidth() * 0.5, foe.getBbHeight() * 0.4, foe.getBbWidth() * 0.5, 0.05);
        if (primary) {
            level.playSound(null, foe.blockPosition(), SoundEvents.TRIDENT_THUNDER.value(), SoundSource.PLAYERS, 0.5F, 1.7F);
            level.playSound(null, foe.blockPosition(), SoundEvents.BEACON_POWER_SELECT, SoundSource.PLAYERS, 0.8F, 1.4F);
        } else {
            level.playSound(null, foe.blockPosition(), SoundEvents.AMETHYST_BLOCK_CHIME, SoundSource.PLAYERS, 0.8F, 1.8F);
        }
    }
}
