package dev.zsskayr.merlins_inferno.entity.celestial.mikhael;

import java.util.ArrayList;
import java.util.List;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.decoration.ArmorStand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

import dev.zsskayr.merlins_inferno.Config;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.celestial.CelestialBossEntity;
import dev.zsskayr.merlins_inferno.entity.celestial.LightBoltEntity;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Hit;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveDef;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.MoveSet;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Situation;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Volume;
import dev.zsskayr.merlins_inferno.entity.combat.kernel.Window;
import dev.zsskayr.merlins_inferno.entity.combat.runtime.CombatBrain;
import dev.zsskayr.merlins_inferno.entity.combat.runtime.CombatRules;
import dev.zsskayr.merlins_inferno.entity.combat.runtime.Probes;
import dev.zsskayr.merlins_inferno.mark.prophet.ProphetMark;
import dev.zsskayr.merlins_inferno.registry.ModTags;

/**
 * Mikha'el's character on the combat engine. He is an archangel before he is a brawler: he moves between closing with
 * his fists, standing off behind conjured light and fighting from the air ({@link MikhaelPlan}), answers whoever trades
 * blows with him outside his recoveries, and never leaves the breather a chain owes by flying away from it.
 */
public final class MikhaelRules extends CombatRules {
    public static final ResourceKey<DamageType> BLOW = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "mikhael_blow"));
    public static final ResourceKey<DamageType> JUDGMENT = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "celestial_judgment"));
    private static final TagKey<EntityType<?>> ANGELIC_ROUTE = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "route_angelical"));

    private final MikhaelPlan plan = new MikhaelPlan();
    private long airSince = Long.MIN_VALUE;
    private boolean struck;

    @Override
    public MoveSet moves() {
        return MikhaelMoves.SET;
    }

    // --- phases ---

    @Override
    public int phase(float health, float maxHealth) {
        return MikhaelTuning.phase(health, maxHealth);
    }

    @Override
    public float phaseFloor(float health, float maxHealth) {
        return MikhaelTuning.phaseFloor(health, maxHealth);
    }

    @Override
    @Nullable
    public String phaseMove(int phase) {
        return phase == 2 ? MikhaelMoves.PHASE_2 : phase == 3 ? MikhaelMoves.PHASE_3 : null;
    }

    @Override
    public String staggerMove() {
        return MikhaelMoves.STAGGER;
    }

    // --- blows ---

    @Override
    public DamageSource source(Mob boss, Hit.Kind kind) {
        return source(boss, kind, boss);
    }

    @Override
    public DamageSource source(Mob boss, Hit.Kind kind, Entity carrier) {
        ResourceKey<DamageType> type = kind == Hit.Kind.CELESTIAL ? JUDGMENT : BLOW;
        return new DamageSource(boss.level().registryAccess().registryOrThrow(Registries.DAMAGE_TYPE).getHolderOrThrow(type), carrier, boss);
    }

    @Override
    public float armourKept(DamageSource source) {
        return source.is(JUDGMENT) ? MikhaelTuning.ARMOUR_KEPT_CELESTIAL : source.is(BLOW) ? MikhaelTuning.ARMOUR_KEPT_PHYSICAL : 1;
    }

    @Override
    public boolean canStrike(Mob boss, LivingEntity living) {
        if (!living.isAlive() || living == boss || living instanceof ArmorStand || living.isSpectator()) return false;
        if (living instanceof Player player && (player.isCreative() || player.isSpectator())) return false;
        return !living.getType().is(ANGELIC_ROUTE) && !boss.isAlliedTo(living);
    }

    @Override
    public float damageAgainst(Entity victim, float damage) {
        if (victim instanceof Player) return damage;
        boolean boss = victim.getType().is(net.neoforged.neoforge.common.Tags.EntityTypes.BOSSES)
                || victim.getType().is(ModTags.EntityTypes.BOSS_COMPASS_TARGETS);
        return damage * (boss ? MikhaelTuning.BOSS_DAMAGE : MikhaelTuning.MOB_DAMAGE);
    }

    @Override
    public boolean withinLeash(Mob boss, Vec3 point) {
        BlockPos altar = boss instanceof CelestialBossEntity angel ? angel.altarPos() : null;
        if (altar == null) return true;
        double radius = Config.divineAltar.leashRadius() - 2;
        return point.distanceToSqr(Vec3.atBottomCenterOf(altar)) <= radius * radius;
    }

    @Override
    public float vulnerability(MoveDef move) {
        return move.name.equals(MikhaelMoves.STAGGER) ? MikhaelTuning.STAGGER_VULNERABILITY : 1;
    }

    @Override
    public double poiseDamage(DamageSource source, float dealt) {
        if (source.is(ProphetMark.SMITE) || source.is(ProphetMark.SMITE_PIERCING)) return MikhaelTuning.SMITE_POISE;
        return super.poiseDamage(source, dealt) * (fromCreature(source) ? MikhaelTuning.POISE_FROM_CREATURES : 1);
    }

    @Override
    public float damageFrom(DamageSource source) {
        return fromCreature(source) ? MikhaelTuning.FROM_CREATURES : 1;
    }

    /** A blow struck by something that is neither a player nor a player's own beast. */
    private static boolean fromCreature(DamageSource source) {
        Entity attacker = source.getEntity();
        if (!(attacker instanceof LivingEntity) || attacker instanceof Player) return false;
        return !(attacker instanceof net.minecraft.world.entity.OwnableEntity owned && owned.getOwner() instanceof Player);
    }

    @Override
    public double riseHeight() {
        return MikhaelMoves.WRATH_RISE;
    }

    // --- choices no single move can make ---

    @Override
    @Nullable
    public String reaction(CombatBrain brain, Situation s, long now) {
        MoveSet moves = moves();
        if (brain.retribution().owed(now)) {
            // Three blows traded outside a recovery: he stops taking them.
            if (!s.airborne() && s.gap() <= 4.6 && brain.director().ready(moves.get(MikhaelMoves.REPRISAL_FAST), now)) {
                brain.retribution().answered();
                return MikhaelMoves.REPRISAL_FAST;
            }
            if (!s.airborne() && (s.leftFree() || s.rightFree()) && brain.director().ready(moves.get(MikhaelMoves.EVADE), now)) {
                brain.retribution().answered();
                return MikhaelMoves.EVADE;
            }
        }
        Mob boss = brain.boss();
        boolean canFly = !s.airborne() && Probes.headroom(boss, MikhaelTuning.SKY_HEADROOM);
        MikhaelPlan.Wish wish = plan.update(s, now, canFly, brain.random());
        // What a chain owes is owed: he neither flies nor hops out of the breather after it.
        boolean free = brain.pressure().canDecide(now);
        if (!s.airborne()) {
            airSince = Long.MIN_VALUE;
            boolean noRoad = s.read().unreachableTicks() >= MikhaelTuning.TAKEOFF_AFTER_UNREACHABLE;
            boolean overhead = s.heightDiff() >= MikhaelTuning.TAKEOFF_HEIGHT && s.read().airborne();
            if ((noRoad || overhead) && Probes.headroom(boss, 4)) return MikhaelMoves.TAKEOFF;
            if (!free) return null;
            return switch (wish) {
                case TAKE_OFF -> MikhaelMoves.TAKEOFF;
                case HOP_BACK -> brain.director().ready(moves.get(MikhaelMoves.WING_HOP), now) ? MikhaelMoves.WING_HOP : null;
                default -> null;
            };
        }
        if (airSince == Long.MIN_VALUE) airSince = now;
        boolean overdue = now - airSince >= MikhaelTuning.MAX_AIR_TICKS;
        if (overdue && Probes.groundBelow(boss, boss.position(), 16) != null) return MikhaelMoves.LANDING;
        if (wish != MikhaelPlan.Wish.COME_DOWN || !free) return null;
        // The way down he likes best is onto someone.
        if (plan.dives() && brain.director().ready(moves.get(MikhaelMoves.WRATH), now) && s.sky() && s.sight() && s.distance() >= 6 && s.distance() <= 24) {
            return MikhaelMoves.WRATH;
        }
        LivingEntity target = brain.target();
        if (target != null && Probes.groundBelow(boss, slot(brain, target, MikhaelTuning.LOW_DISTANCE, MikhaelTuning.LOW_HEIGHT), 4) == null) {
            // Nowhere to stand beside them: the fight stays where they took it.
            plan.stayUp(s.phase(), now);
            return null;
        }
        return Probes.groundBelow(boss, boss.position(), MikhaelTuning.LAND_FROM) != null ? MikhaelMoves.LANDING : null;
    }

    @Override
    public double weight(CombatBrain brain, MoveDef move, Situation s, long now) {
        return plan.weight(move, s, now);
    }

    @Override
    public String mind() {
        return plan.toString();
    }

    /** A place in the air beside {@code target}, on the side he is already on. */
    private static Vec3 slot(CombatBrain brain, LivingEntity target, double distance, double height) {
        Vec3 away = brain.boss().position().subtract(target.position()).multiply(1, 0, 1);
        Vec3 out = away.lengthSqr() < .01 ? brain.frame().forward().scale(-1) : away.normalize();
        return target.position().add(out.scale(distance)).add(0, height, 0);
    }

    @Override
    public void position(CombatBrain brain, LivingEntity target, Situation s, long now) {
        Mob boss = brain.boss();
        if (boss instanceof CelestialBossEntity angel && angel.hunted() == null && boss.tickCount % MikhaelTuning.RETARGET_EVERY == 0) {
            // A summoned fight has no single prey: he turns to whoever is hurting him most.
            brain.retarget(living -> true);
        }
        if (s.airborne()) {
            boolean down = plan.descending(now);
            Vec3 hover = slot(brain, target, down ? MikhaelTuning.LOW_DISTANCE : MikhaelTuning.SKY_DISTANCE,
                    down ? MikhaelTuning.LOW_HEIGHT : MikhaelTuning.SKY_HEIGHT);
            boss.getLookControl().setLookAt(target, 30, 30);
            if (!brain.goTo(hover, MikhaelTuning.FLY)) brain.approach(target, MikhaelTuning.FLY);
            brain.turn(target.position(), MikhaelTuning.NEUTRAL_TURN);
            return;
        }
        boolean standsOff = plan.stance() == MikhaelPlan.Stance.RANGE && s.gap() <= MikhaelTuning.RANGE_FAR;
        if ((standsOff || s.gap() <= MikhaelTuning.HOLD_GAP) && s.sight()) {
            brain.halt();
            brain.turn(target.position(), MikhaelTuning.NEUTRAL_TURN);
            return;
        }
        boolean chase = s.gap() > 8 || s.read().retreating() || s.read().healing() || s.read().ranged();
        brain.approach(target, chase ? MikhaelTuning.PURSUE : MikhaelTuning.STALK);
    }

    @Override
    public void idle(CombatBrain brain, long now) {
        if (brain.air() && Probes.groundBelow(brain.boss(), brain.boss().position(), 8) != null) {
            airSince = Long.MIN_VALUE;
            brain.force(MikhaelMoves.LANDING);
        }
        brain.halt();
    }

    // --- each move's small matters ---

    @Override
    public void onEnd(CombatBrain brain, MoveDef move, boolean chainEnded, long now) {
        if (!chainEnded) return;
        if (struck) plan.chainEnded(now);
        struck = false;
        // Celestial Wrath opens overhead.
        if (move.name.equals(MikhaelMoves.PHASE_2)) plan.demandSky();
    }

    @Override
    public void onBegin(CombatBrain brain, MoveDef move) {
        Mob boss = brain.boss();
        struck |= move.is(MoveDef.Flag.OFFENSIVE);
        switch (move.name) {
            case MikhaelMoves.EVADE -> {
                LivingEntity target = brain.target();
                Situation s = target == null ? null : brain.observe(target, boss.level().getGameTime());
                if (s != null && s.leftFree() != s.rightFree()) brain.setSide(s.rightFree() ? 1 : -1);
                else brain.setSide(boss.getRandom().nextBoolean() ? 1 : -1);
            }
            case MikhaelMoves.BACKHAND -> {
                // The back of the hand goes to the side the target slipped to.
            }
            case MikhaelMoves.BREAKER, MikhaelMoves.BREAKER_2 -> brain.setSide(move.name.equals(MikhaelMoves.BREAKER) ? 1 : -1);
            case MikhaelMoves.LANDING -> brain.setAir(false);
            case MikhaelMoves.TAKEOFF, MikhaelMoves.VERDICT -> airSince = boss.level().getGameTime();
            case MikhaelMoves.STAGGER, MikhaelMoves.CRASH -> sound(boss, boss.position(), SoundEvents.ANVIL_LAND, 1.2f, .5f);
            case MikhaelMoves.PHASE_2, MikhaelMoves.PHASE_3 -> sound(boss, boss.position(), SoundEvents.WITHER_SPAWN, 1.4f, 1.4f);
            case MikhaelMoves.MANIFESTATION -> sound(boss, boss.position(), SoundEvents.BEACON_ACTIVATE, 2f, .6f);
            case MikhaelMoves.BEAM -> sound(boss, boss.position(), SoundEvents.BEACON_ACTIVATE, 1.6f, 1.5f);
            case MikhaelMoves.ORBS -> sound(boss, boss.position(), SoundEvents.BEACON_POWER_SELECT, 1.4f, 1.2f);
            default -> {
            }
        }
        if (move.is(MoveDef.Flag.OFFENSIVE) && move.firstActive() >= 0) {
            sound(boss, boss.position(), SoundEvents.ELYTRA_FLYING, .5f, move.heavy() ? .6f : 1.1f);
        }
    }

    // --- the light he conjures ---

    @Override
    public void onTick(CombatBrain brain, MoveDef move, int tick) {
        switch (move.name) {
            case MikhaelMoves.VOLLEY, MikhaelMoves.VOLLEY_AIR -> {
                int count = MikhaelMoves.BLADES[Math.clamp(brain.phase(), 1, 3) - 1];
                for (int i = 0; i < count; i++) {
                    if (tick != 2 + i * (MikhaelMoves.VOLLEY_READY - 2) / count) continue;
                    // A fan of blades behind him, in two rows, clear of the wings; each wave takes every third of them.
                    double angle = Math.toRadians(-75 + 150.0 * i / (count - 1)), far = 4.4 + (i % 2) * .8;
                    Vec3 perch = new Vec3(Math.sin(angle) * far, 4.2 + Math.cos(angle) * far * .75, -1);
                    int loosed = MikhaelMoves.VOLLEY_WAVES[i % 3] + i / 3;
                    conjure(brain, LightBoltEntity.Kind.BLADE, perch, loosed - tick, i, MikhaelMoves.BLADE_DAMAGE);
                }
            }
            case MikhaelMoves.ORBS -> {
                int count = MikhaelMoves.ORB_COUNT[Math.clamp(brain.phase(), 1, 3) - 1];
                for (int i = 0; i < count; i++) {
                    if (tick != 4 + i * (MikhaelMoves.ORBS_READY - 4) / count) continue;
                    // An arc of them over the halo, from shoulder to shoulder.
                    double angle = Math.toRadians(-110 + 220.0 * i / (count - 1));
                    Vec3 perch = new Vec3(Math.sin(angle) * 1.7, 4.5 + Math.cos(angle) * 1.7, -.95);
                    conjure(brain, LightBoltEntity.Kind.ORB, perch, MikhaelMoves.ORBS_LOOSED + i * 2 - tick, i, MikhaelMoves.ORB_DAMAGE);
                }
            }
            default -> {
            }
        }
    }

    /** The {@code index}-th light of a cast goes for the {@code index}-th of those he is fighting, round and round. */
    private void conjure(CombatBrain brain, LightBoltEntity.Kind kind, Vec3 perch, int hover, int index, float damage) {
        Mob boss = brain.boss();
        List<LivingEntity> prey = prey(brain);
        LightBoltEntity.conjure(boss, kind, perch, hover, prey.isEmpty() ? null : prey.get(index % prey.size()), damage);
        sound(boss, boss.position().add(0, 4, 0), SoundEvents.AMETHYST_BLOCK_CHIME, 1.2f, .7f + index * .06f);
    }

    /** His target first, then every other player in the fight and every creature that has turned on him. */
    private static List<LivingEntity> prey(CombatBrain brain) {
        Mob boss = brain.boss();
        LivingEntity main = brain.target();
        List<LivingEntity> out = new ArrayList<>();
        if (main != null && main.isAlive()) out.add(main);
        for (LivingEntity other : boss.level().getEntitiesOfClass(LivingEntity.class, boss.getBoundingBox().inflate(32, 16, 32),
                e -> e != main && e != boss && e.isAlive() && (e instanceof Player || e instanceof Mob mob && mob.getTarget() == boss)
                        && brain.rules().canStrike(boss, e) && boss.hasLineOfSight(e))) {
            out.add(other);
        }
        return out;
    }

    @Override
    public void onLock(CombatBrain brain, MoveDef move) {
        Vec3 mark = brain.aim(1);
        // A mark is heard where it will land, so whoever stands on it hears it in their own space.
        if (mark != null && move.aim == MoveDef.Aim.TARGET_GROUND) sound(brain.boss(), mark, SoundEvents.BELL_RESONATE, 1.6f, 1.3f);
    }

    @Override
    public void onWindow(CombatBrain brain, MoveDef move, Window window) {
        Mob boss = brain.boss();
        switch (window.volume()) {
            case Volume.Disc disc -> {
                Vec3 at = brain.aim(disc.aim());
                if (at != null) sound(boss, at, SoundEvents.GENERIC_EXPLODE.value(), 1.4f, .7f);
            }
            case Volume.Ring ring -> {
                Vec3 at = brain.aim(ring.aim());
                if (at != null) sound(boss, at, SoundEvents.MACE_SMASH_GROUND_HEAVY, 1.4f, .8f);
            }
            case Volume.Cone cone -> sound(boss, boss.position(), SoundEvents.WARDEN_SONIC_BOOM, 1.2f, 1.3f);
            case Volume.Beam beam -> sound(boss, boss.position(), SoundEvents.WARDEN_SONIC_BOOM, 1.6f, .7f);
            case Volume.Arc arc -> sound(boss, boss.position(), SoundEvents.ENDER_DRAGON_FLAP, 1.4f, .8f);
            case Volume.Body body -> sound(boss, boss.position(), SoundEvents.BREEZE_CHARGE, 1.4f, .6f);
            case Volume.Sweep sweep -> sound(boss, boss.position(), SoundEvents.PLAYER_ATTACK_SWEEP, 1.2f, .5f);
        }
    }

    @Override
    public void onHit(CombatBrain brain, MoveDef move, Window window, LivingEntity victim, boolean landed) {
        sound(brain.boss(), victim.position(), landed ? SoundEvents.MACE_SMASH_GROUND : SoundEvents.SHIELD_BLOCK, 1f, landed ? .8f : .6f);
    }

    private static void sound(Mob boss, Vec3 at, SoundEvent sound, float volume, float pitch) {
        boss.level().playSound(null, at.x, at.y, at.z, sound, SoundSource.HOSTILE, volume, pitch);
    }
}
