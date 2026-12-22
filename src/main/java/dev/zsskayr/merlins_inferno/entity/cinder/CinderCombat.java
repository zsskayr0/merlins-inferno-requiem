package dev.zsskayr.merlins_inferno.entity.cinder;

import static dev.zsskayr.merlins_inferno.entity.cinder.CinderTuning.*;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.CinderEntity;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Attack selection, execution and the damage windows. Everything here runs on the server's own
 * action age, so a hit never depends on what a client happens to be drawing.
 *
 * <p>In the lava the Cinder strikes in bursts: it sinks and stalks, breaches in an arch through its
 * prey and plunges back in beyond it, then turns under the surface and comes again from the other
 * side. With no lava beyond the prey (it stands on a shore) the head shoots out and pulls straight
 * back down its own hole. On land the cobra lunges and recoils the same way.
 */
public final class CinderCombat {
    public enum Result { CONTINUE, DONE, FAILED }
    private static final ResourceKey<DamageType> BITE = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "cinder_bite"));
    private final CinderEntity cinder;
    private final Set<UUID> struck = new HashSet<>();
    private Vec3 aim;
    private CinderLunge lunge;
    private Vec3 expected;
    private int cooldown = FIRST_ATTACK_DELAY;
    private int diveTicks;
    private int side = 1;
    private int burst;

    public CinderCombat(CinderEntity cinder) { this.cinder = cinder; }

    public void tick() {
        if (cooldown > 0) cooldown--;
        if (diveTicks > 0) diveTicks--;
    }
    public int cooldown() { return cooldown; }
    public void restoreCooldown(int ticks) { cooldown = Math.max(MIN_LOADED_COOLDOWN, ticks); }
    public void restoreDive(int ticks) { diveTicks = Math.max(0, ticks); }
    public int diveTicks() { return diveTicks; }
    public void dive(int ticks) { diveTicks = Math.max(diveTicks, ticks); }
    public boolean retreating() {
        return diveTicks > 0 || cinder.getHealth() < cinder.getMaxHealth() * RETREAT_HEALTH_FRACTION;
    }
    /** A strike is in flight: the root follows its path, not physics. */
    public boolean flying() { return lunge != null && !lunge.done(); }

    // Selection.

    /** The lava strike this target invites, ignoring facing, or null. */
    public CinderAction lavaStrike(LivingEntity target) {
        if (target == null || diveTicks > 0 || cooldown > 0 || cinder.getHealth() <= MIN_ATTACK_HEALTH) return null;
        double flat = Math.hypot(target.getX() - cinder.getX(), target.getZ() - cinder.getZ());
        if (flat >= LAVA_STRIKE_RANGE || flat < STRIKE_MIN_RANGE
                || target.getY() - cinder.getY() > LAVA_STRIKE_MAX_RISE || !cinder.hasLineOfSight(target)) return null;
        return target.isInLava() ? CinderAction.DASH : CinderAction.LEAP;
    }
    public boolean landStrikeInRange(LivingEntity target) {
        return target != null && cooldown == 0
                && cinder.headPosition().distanceToSqr(target.getBoundingBox().getCenter()) < LAND_STRIKE_RANGE * LAND_STRIKE_RANGE;
    }

    // Execution.

    public void begin(LivingEntity target) {
        aim = centre(target);
        lunge = null;
        expected = null;
        struck.clear();
        cinder.playSound(SoundEvents.SKELETON_AMBIENT, .7F, .55F);
    }
    public void interrupt() { aim = null; lunge = null; expected = null; struck.clear(); }

    /** Runs one tick of {@code type} at server age {@code t}. */
    public Result run(CinderAction type, int t) {
        if (aim == null) return Result.FAILED;
        if (t < type.commit) {
            windUp(type);
            return Result.CONTINUE;
        }
        if (lunge == null) {
            lunge = plan(type);
            if (lunge == null) return Result.FAILED;
            cinder.playSound(type == CinderAction.LAND_ATTACK ? SoundEvents.SKELETON_STEP : SoundEvents.GENERIC_SPLASH, 1.4F, .55F);
        } else if (expected != null && cinder.position().distanceTo(expected) > STRIKE_DEVIATION) {
            return Result.FAILED;
        }
        double[] p = lunge.step();
        expected = new Vec3(p[0], p[1], p[2]);
        cinder.setDeltaMovement(expected.subtract(cinder.position()));
        cinder.hasImpulse = true;
        cinder.motor().align(lunge.heading());
        if (lunge.biting()) bite(type == CinderAction.LEAP ? LEAP_BITE : type == CinderAction.DASH ? DASH_BITE : LAND_BITE);
        return lunge.done() ? Result.DONE : Result.CONTINUE;
    }

    /** Before launch the aim still tracks the prey; it locks at launch, so a dodge after that works. */
    private void windUp(CinderAction type) {
        LivingEntity target = cinder.getTarget();
        if (target != null && target.isAlive()) aim = centre(target);
        cinder.motor().face(aim, WINDUP_TURN);
        cinder.motor().look(aim, STRIKE_PITCH_MAX);
        Vec3 flat = new Vec3(aim.x - cinder.getX(), 0, aim.z - cinder.getZ());
        Vec3 toward = flat.lengthSqr() < 1e-6 ? Vec3.ZERO : flat.normalize();
        Vec3 v = cinder.getDeltaMovement();
        switch (type) {
            case LEAP -> cinder.setDeltaMovement(v.scale(.7).add(toward.x * STRIKE_STALK * .3, STRIKE_SINK * .3, toward.z * STRIKE_STALK * .3));
            case DASH -> cinder.setDeltaMovement(v.scale(.7).add(toward.scale(STRIKE_STALK * .4)));
            case LAND_ATTACK -> cinder.setDeltaMovement(-toward.x * LAND_COIL, v.y, -toward.z * LAND_COIL);
            default -> {}
        }
    }

    /** The path for this strike from here, or null if the head cannot get through. */
    private CinderLunge plan(CinderAction type) {
        Vec3 start = cinder.position();
        Vec3 flat = new Vec3(aim.x - start.x, 0, aim.z - start.z);
        double distance = flat.length();
        if (distance < .5) return null;
        Vec3 dir = flat.scale(1 / distance);
        // Aim the root so the snout, ahead of it and higher, meets the prey.
        Vec3 bite = aim.subtract(dir.scale(SNOUT_REACH)).subtract(0, SNOUT_RISE, 0);
        double entry = cinder.getDeltaMovement().length();
        double[] s = array(start), b = array(bite), d = array(dir);
        if (type == CinderAction.LAND_ATTACK)
            return clear(CinderLunge.retract(s, b, d, LAND_LUNGE_RISE, LAND_LUNGE_SPEED, entry));
        double speed = type == CinderAction.DASH ? DASH_SPEED : LEAP_SPEED;
        double out = Mth.clamp(distance * EXIT_FACTOR, EXIT_MIN, EXIT_MAX);
        Vec3 exit = new Vec3(bite.x + dir.x * out, start.y, bite.z + dir.z * out);
        if (lavaAt(exit) && lavaAt(exit.add(dir.scale(1.5)))) {
            CinderLunge arch = clear(CinderLunge.arch(s, b, array(exit), d, speed, entry));
            if (arch != null) return arch;
        }
        CinderLunge retract = clear(CinderLunge.retract(s, b, d, BREACH_RISE, speed, entry));
        return retract != null ? retract : clear(CinderLunge.retract(s, b, d, STEEP_BREACH_RISE, speed, entry));
    }

    private CinderLunge clear(CinderLunge path) {
        Vec3 here = cinder.position();
        for (double[] p : path.samples(.5)) {
            AABB box = cinder.getBoundingBox().move(p[0] - here.x, p[1] - here.y, p[2] - here.z);
            if (!cinder.level().noCollision(cinder, box)) return null;
        }
        return path;
    }

    private boolean lavaAt(Vec3 at) {
        BlockPos pos = BlockPos.containing(at);
        return cinder.level().hasChunkAt(pos) && cinder.level().getFluidState(pos).is(FluidTags.LAVA);
    }

    /** A strike played out: the next comes from the other side, soon within a burst and later after it. */
    public void finish(boolean inLava) {
        interrupt();
        side = -side;
        cinder.motor().shiftOrbit(side * ALTERNATE_SHIFT);
        if (burst <= 0) burst = BURST_MIN + cinder.getRandom().nextInt(BURST_EXTRA);
        if (--burst > 0) {
            cooldown = BURST_COOLDOWN + cinder.getRandom().nextInt(BURST_COOLDOWN_JITTER);
            if (inLava) dive(DIVE_BETWEEN_STRIKES);
        } else {
            cooldown = ATTACK_COOLDOWN + cinder.getRandom().nextInt(ATTACK_COOLDOWN_JITTER);
            if (inLava) dive(DIVE_AFTER_LAVA_ATTACK);
        }
    }
    /** The strike could not fly (blocked path, lost aim): try again shortly. */
    public void fail() {
        interrupt();
        cooldown = Math.max(cooldown, FAILED_STRIKE_COOLDOWN);
    }

    private static Vec3 centre(LivingEntity target) { return target.position().add(0, target.getBbHeight() * .45, 0); }
    private static double[] array(Vec3 v) { return new double[]{v.x, v.y, v.z}; }

    /** Swept head hitbox from last tick to this one, each victim once per window, never through walls. */
    private void bite(float multiplier) {
        Vec3 head = cinder.headPosition();
        AABB swept = cinder.getParts()[0].getBoundingBox().inflate(BITE_PART_INFLATE)
                .minmax(new AABB(cinder.previousHeadPosition(), head).inflate(BITE_SWEEP_INFLATE));
        float strength = cinder.damageMultiplier();
        for (LivingEntity victim : cinder.level().getEntitiesOfClass(LivingEntity.class, swept,
                e -> e != cinder && !(e instanceof CinderEntity) && e.isAlive() && !(e instanceof Player p && (p.isCreative() || p.isSpectator())))) {
            if (struck.contains(victim.getUUID()) || !clearRay(head, victim.getBoundingBox().getCenter())) continue;
            struck.add(victim.getUUID());
            DamageSource source = new DamageSource(cinder.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(BITE), cinder);
            if (!victim.hurt(source, (float)cinder.getAttributeValue(Attributes.ATTACK_DAMAGE) * multiplier * strength)) continue;
            // Drag the victim toward the nearest lava rather than simply away.
            Vec3 toward = victim.position().subtract(cinder.position());
            if (!victim.isInLava()) {
                BlockPos lava = cinder.motor().findLava(victim.blockPosition(), LAVA_PULL_RADIUS, LAVA_PULL_DEPTH);
                if (lava != null) toward = Vec3.atCenterOf(lava).subtract(victim.position());
            }
            if (toward.horizontalDistanceSqr() > 1e-5) victim.knockback(BITE_KNOCKBACK * strength, -toward.x, -toward.z);
            cinder.playSound(SoundEvents.SKELETON_STEP, 1.2F, .6F);
        }
    }

    /** Coiled body contact scorches players every second, outside attacks. */
    public void bodyContact(ServerLevel level, boolean attacking) {
        if (cinder.tickCount % CONTACT_INTERVAL != 0 || attacking) return;
        Set<UUID> touched = new HashSet<>();
        for (CinderPart part : cinder.getParts()) {
            for (Player player : level.getEntitiesOfClass(Player.class, part.getBoundingBox(), p -> !p.isCreative() && !p.isSpectator())) {
                if (touched.add(player.getUUID()) && clearRay(part.getBoundingBox().getCenter(), player.getBoundingBox().getCenter()))
                    player.hurt(cinder.damageSources().mobAttack(cinder), CONTACT_DAMAGE * cinder.damageMultiplier());
            }
        }
    }

    private boolean clearRay(Vec3 from, Vec3 to) {
        return cinder.level().clip(new ClipContext(from, to, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, cinder)).getType() == HitResult.Type.MISS;
    }
}
