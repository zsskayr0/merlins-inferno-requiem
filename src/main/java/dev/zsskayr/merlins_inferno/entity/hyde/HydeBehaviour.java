package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.portal.OblivionDimension;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.*;
import net.minecraft.world.entity.ai.util.DefaultRandomPos;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** Server-side encounter, companion orders and strike resolution. Motion remains in travel. */
public final class HydeBehaviour {
    private enum Order { STAY, FOLLOW, GUARD, WANDER }
    private BlockPos wanderCenter;
    private int wanderDelay, idleTicks, poseTicks;
    private boolean ownerNear, orderChanged;
    private HydeMovementState posture = HydeMovementState.IDLE;
    private static final int MATURITY = 3600;
    private final HydeEntity mob;
    private final CreatureBond bond;
    private final HydeAttack attack;
    private final HydeEffort effort;
    private final HydeResolve resolve = new HydeResolve();
    private HydeResolve.Temper temper;
    private Order order = Order.STAY;
    private UUID opponent;
    private BlockPos home, landmark;
    private int warning, youth, retreat, careDelay;
    private LivingEntity prey;
    private Player following;
    private double followPace;
    private Vec3 biteDirection;
    private String activity = "idle";

    public HydeBehaviour(HydeEntity mob, CreatureBond bond, HydeAttack attack, HydeEffort effort) {
        this.mob = mob;
        this.bond = bond;
        this.attack = attack;
        this.effort = effort;
    }

    public static boolean spawnAllowed(EntityType<HydeEntity> type, ServerLevelAccessor access,
                                       MobSpawnType reason, BlockPos pos, RandomSource random) {
        if (!(access instanceof ServerLevel world) || world.dimension() != OblivionDimension.LEVEL
                || !ProgressionHelper.hasReached(world, ProgressionHelper.SECOND_CIRCLE)
                || !Mob.checkMobSpawnRules(type, access, reason, pos, random)
                || !world.getFluidState(pos).isEmpty()) return false;
        return world.getEntitiesOfClass(HydeEntity.class, new AABB(pos).inflate(48, 24, 48),
                other -> other.isAlive() && !other.owned()).isEmpty();
    }

    public void setYoung(boolean young) { youth = young ? MATURITY : 0; }
    public boolean young() { return youth > 0; }
    public boolean submitted() { return resolve.submitted(); }
    public boolean warning() { return warning > 0 && !attack.biting(); }
    public String status() { return activity + "/" + temper() + " resolve=" + resolve.remaining() + " growth=" + youth; }
    public HydeResolve.Temper temper() {
        if (temper == null) temper = HydeResolve.Temper.read("", mob.getUUID());
        return temper;
    }

    public static void tell(Player player, String key, Object... args) {
        for (int i = 0; i < args.length; i++) {
            if (args[i] instanceof Enum<?> value) args[i] = Component.translatable(
                    "message.merlins_inferno.hyde." + value.name().toLowerCase(java.util.Locale.ROOT));
        }
        player.displayClientMessage(Component.translatable("message.merlins_inferno.hyde." + key, args), true);
    }

    public void interactWild(Player player) {
        if (!young()) { tell(player, "adult"); return; }
        if (!ProgressionHelper.hasReached(player, ProgressionHelper.SECOND_CIRCLE)) { tell(player, "circle"); return; }
        if (player.isSpectator() || player.isCreative() || mob.level().getDifficulty() == Difficulty.PEACEFUL
                || !mob.hasLineOfSight(player) || retreat > 0 || mob.getHealth() < mob.getMaxHealth() * .25) {
            tell(player, "unavailable");
            return;
        }
        if (resolve.canAccept(player.getUUID())) {
            if (mob.bind(player)) tell(player, "bond", bond.friendship());
        } else if (resolve.begin(player.getUUID(), true, temper())) {
            opponent = player.getUUID();
            warning = temper().warning;
            attack.cancel();
            tell(player, "challenge", temper(), resolve.remaining());
        } else tell(player, resolve.matches(player.getUUID()) ? "dodge" : "busy", resolve.remaining());
    }

    /** Creative testing skips the challenge, but cannot take another player's encounter. */
    public boolean canBond(Player player) {
        if (resolve.active() && !resolve.matches(player.getUUID())) return false;
        return player.isCreative() || mob.isDevelopmentMount() || resolve.canAccept(player.getUUID());
    }

    public void prepareBond() {
        resetEncounter();
        retreat = 0;
    }

    public void wounded() {
        if (resolve.active()) {
            resetEncounter();
            retreat = 100;
        }
    }

    private void resetEncounter() {
        resolve.cancel();
        opponent = null;
        prey = null;
        warning = 0;
        attack.cancel();
        mob.getNavigation().stop();
    }

    public void command(Player owner) {
        following = null;
        order = switch (order) {
            case STAY -> Order.FOLLOW;
            case FOLLOW -> bond.friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal()
                    ? Order.GUARD : Order.WANDER;
            case GUARD -> Order.WANDER;
            case WANDER -> Order.STAY;
        };
        wanderCenter = order == Order.WANDER ? mob.blockPosition() : null;
        orderChanged = true;
        wanderDelay = 40;
        mob.getNavigation().stop();
        tell(owner, "order." + order.name().toLowerCase(java.util.Locale.ROOT), temper(), bond.friendship(), effort.build());
    }

    public boolean care() {
        if (careDelay > 0 || mob.getHealth() >= mob.getMaxHealth()) return false;
        mob.heal(5);
        careDelay = 200;
        share(CreatureBond.Experience.CARE);
        return true;
    }

    private void share(CreatureBond.Experience experience) {
        if (!bond.share(experience)) return;
        Player owner = mob.level().getPlayerByUUID(bond.owner());
        if (owner != null) tell(owner, "bond", bond.friendship());
    }

    public void landed(int glideTicks) {
        if (glideTicks >= 6 && !effort.tired() && mob.isAlive()) share(CreatureBond.Experience.TRAIN);
    }

    private boolean hostile(LivingEntity target, Player owner) {
        return target instanceof Enemy && !(target instanceof OwnableEntity) && target.isAlive()
                && !target.isInvulnerable() && mob.canAttack(target) && !mob.isAlliedTo(target)
                && (owner == null || !owner.isAlliedTo(target) && owner.canAttack(target));
    }

    private boolean inArc(LivingEntity target, Vec3 direction, double reach) {
        Vec3 delta = target.position().subtract(mob.position());
        return delta.lengthSqr() <= reach * reach && delta.horizontalDistance() * .55 <= direction.dot(delta)
                && mob.hasLineOfSight(target);
    }

    /** Charge stops on its first contact. No client target, damage, or player hit list. */
    public boolean mountedHit(Player rider, boolean charge, double speed) {
        Vec3 direction = mob.getForward().multiply(1, 0, 1).normalize();
        double reach = charge ? 2.35 : 2.65;
        var victim = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(reach),
                target -> hostile(target, rider) && inArc(target, direction, reach)).stream()
                .min(Comparator.comparingDouble(mob::distanceToSqr)).orElse(null);
        if (victim == null) return false;
        boolean hit = charge ? victim.hurt(mob.damageSources().mobAttack(mob), (float)HydeAttack.damage(speed))
                : mob.doHurtTarget(victim);
        if (hit && charge) victim.knockback(.65, -direction.x, -direction.z);
        if (hit && !victim.isAlive()) share(CreatureBond.Experience.DEFEND);
        return true;
    }

    public void tick(boolean strike) {
        following = null;
        if (careDelay > 0) careDelay--;
        if (retreat > 0) retreat--;
        if (young() && mob.owned() && --youth == 0) mob.refreshYouth();
        if (mob.isVehicle()) {
            wanderCenter = null;
            activity = "ridden";
            prey = null;
            warning = 0;
            if (strike && mob.rider() != null && mob.mayRide(mob.rider())) mountedHit(mob.rider(), false, 0);
            if (mob.tickCount % 20 == 0 && mob.groundSpeed() > .1 && !effort.tired()) {
                if (landmark == null) landmark = mob.blockPosition();
                else if (!landmark.closerThan(mob.blockPosition(), 128)) {
                    landmark = mob.blockPosition();
                    share(CreatureBond.Experience.EXPLORE);
                }
            }
            return;
        }
        if (mob.owned()) companion(strike);
        else wild(strike);
    }

    public boolean followsOwner() { return order == Order.FOLLOW || order == Order.GUARD; }
    public Player followTarget() { return following; }
    public boolean sprintingAfterOwner() { return following != null && followPace > 1.6; }

    public void recalled() {
        resetEncounter();
        following = null;
        landmark = null;
        followPace = 0;
    }

    private void companion(boolean strike) {
        Player owner = mob.level().getPlayerByUUID(bond.owner());
        if (owner != null && (!owner.isAlive() || owner.isSpectator())) owner = null;
        if (mob.tickCount % 10 == 0 && !attack.active()) {
            prey = mob.tickCount - mob.getLastHurtByMobTimestamp() < 100 ? mob.getLastHurtByMob() : null;
            if (order == Order.GUARD && owner != null && mob.distanceToSqr(owner) < 144) {
                if (owner.tickCount - owner.getLastHurtByMobTimestamp() < 100 && owner.getLastHurtByMob() != null)
                    prey = owner.getLastHurtByMob();
                else if (bond.friendship().ordinal() >= CreatureBond.Friendship.LOYAL.ordinal()
                        && owner.tickCount - owner.getLastHurtMobTimestamp() < 80) prey = owner.getLastHurtMob();
            }
        }
        if (prey != null && owner != null && hostile(prey, owner) && mob.distanceToSqr(prey) < (order == Order.STAY ? 6 : 144)
                && !effort.tired() && !(bond.friendship() == CreatureBond.Friendship.BONDED && mob.getHealth() < 15)) {
            followPace = 0;
            fight(prey, strike);
            return;
        }
        prey = null;
        if (order == Order.WANDER && !mob.isLeashed() && !mob.isPassenger() && !effort.tired() && !attack.active()) {
            wander();
            return;
        }
        if (owner != null && followsOwner() && mob.distanceToSqr(owner) > 9 && !mob.isLeashed() && !mob.isPassenger()) {
            following = owner;
            // Uneasy companions wait a little longer to break into a faster gait.
            double distance = mob.distanceTo(owner) * (bond.friendship() == CreatureBond.Friendship.UNEASY ? .85 : 1);
            // Navigation uses a multiplier of the walking attribute, not blocks per tick.
            double pace = effort.tired() ? .42 : distance >= 24 ? effort.build().sprintSpeed * 1.78
                    : distance >= 10 ? 1.28 : distance >= 5 ? .55 : .16;
            activity = pace > 1.6 ? "follow_sprint" : pace > 1 ? "follow_run" : pace > .5 ? "follow_trot" : "follow_walk";
            if (followPace != pace || mob.tickCount % 10 == 0) {
                followPace = pace;
                mob.getNavigation().moveTo(owner, pace);
            }
        } else {
            followPace = 0;
            activity = "rest";
            mob.getNavigation().stop();
        }
    }

    private void wander() {
        activity = "wander";
        if (wanderCenter == null) wanderCenter = mob.blockPosition();
        if (!mob.getNavigation().isDone() || wanderDelay-- > 0) return;
        Vec3 center = Vec3.atBottomCenterOf(wanderCenter);
        if (mob.distanceToSqr(center) >= 256) {
            mob.getNavigation().moveTo(center.x, center.y, center.z, .55);
            wanderDelay = 20;
            return;
        }
        wanderDelay = 60 + mob.getRandom().nextInt(101);
        for (int i = 0; i < 4; i++) {
            Vec3 point = net.minecraft.world.entity.ai.util.LandRandomPos.getPos(mob, 10, 4);
            if (point != null && point.distanceToSqr(center) <= 256
                    && mob.getNavigation().moveTo(point.x, point.y, point.z, .35)) {
                // The delay only counts down after arrival. Occasionally allow a longer rest.
                if (mob.getRandom().nextInt(5) == 0) wanderDelay += 500;
                break;
            }
        }
    }

    public HydeMovementState restPose(HydeMovementState state) {
        boolean commanded = orderChanged;
        orderChanged = false;
        // Posture never cancels a navigation request or changes the companion's order.
        if (!mob.owned() || mob.isVehicle() || mob.isPassenger() || mob.isLeashed()
                || !mob.onGround() || mob.isInWater() || mob.hurtTime > 0 || attack.active() || prey != null
                || state != HydeMovementState.IDLE || !mob.getNavigation().isDone() || following != null) {
            idleTicks = poseTicks = 0;
            ownerNear = false;
            posture = HydeMovementState.IDLE;
            return state;
        }
        Player owner = mob.level().getPlayerByUUID(bond.owner());
        double distance = owner == null ? Double.MAX_VALUE : mob.distanceToSqr(owner);
        boolean near = distance <= (ownerNear ? 100 : 64);
        boolean returning = near && !ownerNear && idleTicks > 0;
        ownerNear = near;
        var trust = bond.friendship();
        boolean stay = order == Order.STAY;
        int sitDelay = stay ? 40 : switch (trust) {
            case UNEASY -> 400;
            case TOLERANT -> 200;
            case FRIENDS -> 100;
            case LOYAL -> 60;
            case BONDED -> 40;
        };
        int lieDelay = stay ? 1200 : switch (trust) {
            case UNEASY -> 2400;
            case TOLERANT -> 1800;
            case FRIENDS -> 900;
            case LOYAL -> 480;
            case BONDED -> 240;
        };
        idleTicks++;
        if (commanded && trust == CreatureBond.Friendship.BONDED) {
            idleTicks = 1;
            poseTicks = sitDelay;
            posture = HydeMovementState.IDLE;
        } else if ((commanded && trust != CreatureBond.Friendship.UNEASY)
                || (returning && trust.ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal())) {
            idleTicks = 1;
            sit();
        } else if (idleTicks == 1) {
            poseTicks = sitDelay;
        } else if (posture == HydeMovementState.SIT && (idleTicks >= lieDelay
                || stay && idleTicks >= 80 && distance > 576)) {
            posture = HydeMovementState.LIE;
            poseTicks = 400;
        } else if (poseTicks > 0) {
            poseTicks--;
        } else if (posture == HydeMovementState.IDLE) {
            sit();
        } else if (near && trust.ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal()) {
            if (posture == HydeMovementState.LIE) idleTicks = 1;
            posture = HydeMovementState.IDLE;
            poseTicks = 80 + mob.getRandom().nextInt(101);
        }
        return posture;
    }

    private void sit() {
        posture = HydeMovementState.SIT;
        poseTicks = 240 + mob.getRandom().nextInt(321);
    }

    private void wild(boolean strike) {
        if (home == null || !home.closerThan(mob.blockPosition(), 64)) home = mob.blockPosition();
        Player player = opponent == null ? null : mob.level().getPlayerByUUID(opponent);
        boolean safe = mob.level().getDifficulty() == Difficulty.PEACEFUL;
        if (player != null && (!player.isAlive() || player.isCreative() || player.isSpectator()
                || mob.distanceToSqr(player) > 225 || !home.closerThan(player.blockPosition(), 22) || safe)) player = null;
        if (resolve.active()) {
            resolve.tick(player != null);
            if (!resolve.active()) { resetEncounter(); return; }
        }
        if (resolve.submitted()) {
            activity = "submitted";
            mob.getNavigation().stop();
            mob.getLookControl().setLookAt(player, 25, 25);
            return;
        }
        if (player == null) {
            if (opponent != null) resetEncounter();
            if (safe || mob.tickCount % 10 != 0) return;
            player = mob.level().getNearestPlayer(mob.getX(), mob.getY(), mob.getZ(), temper().radius, EntitySelector.NO_CREATIVE_OR_SPECTATOR);
            if (player == null || player.isCreative() || player.isSpectator() || !mob.hasLineOfSight(player)
                    || !home.closerThan(player.blockPosition(), 19)) {
                activity = "patrol";
                if (!home.closerThan(mob.blockPosition(), 12)) mob.getNavigation().moveTo(home.getX(), home.getY(), home.getZ(), 1);
                return;
            }
            opponent = player.getUUID();
            warning = temper().warning * 2;
            if (young()) tell(player, "young", temper());
        }
        if (retreat > 0 || effort.tired() || mob.getHealth() < mob.getMaxHealth() * .25) {
            activity = "retreat";
            if (mob.tickCount % 15 == 0) {
                Vec3 away = DefaultRandomPos.getPosAway(mob, 8, 4, player.position());
                if (away != null) mob.getNavigation().moveTo(away.x, away.y, away.z, 1.25);
            }
        } else if (warning > 0 || young() && !resolve.active()) {
            activity = "watch";
            if (warning > 0) warning--;
            mob.getLookControl().setLookAt(player, 30, 30);
            mob.getNavigation().stop();
        } else fight(player, strike);
    }

    private void fight(LivingEntity target, boolean strike) {
        activity = "fight";
        if (strike && biteDirection != null) {
            if (inArc(target, biteDirection, 2.7)) {
                if (mob.doHurtTarget(target) && !target.isAlive() && mob.owned()) share(CreatureBond.Experience.DEFEND);
            } else if (target instanceof Player player && mob.hasLineOfSight(player)
                    && mob.distanceToSqr(player) < 36 && resolve.evade(player.getUUID())) {
                tell(player, submitted() ? "submit" : "dodge", resolve.remaining());
                if (submitted()) {
                    attack.cancel();
                    mob.getNavigation().stop();
                    return;
                }
            }
        }
        if (attack.biting()) return;
        mob.getLookControl().setLookAt(target, 40, 40);
        if (mob.distanceToSqr(target) > 5.29) {
            if (mob.tickCount % 6 == 0) mob.getNavigation().moveTo(target, 1.15);
        } else {
            mob.getNavigation().stop();
            if (mob.hasLineOfSight(target) && attack.startBite(effort)) {
                biteDirection = target.position().subtract(mob.position()).multiply(1, 0, 1).normalize();
                mob.lookAt(target, 180, 30);
            }
        }
    }

    public boolean engaged() { return mob.isVehicle() || mob.owned() || opponent != null; }

    public void save(CompoundTag tag) {
        tag.putInt("HydeYouth", youth);
        tag.putString("HydeTemper", temper().name());
        tag.putString("HydeOrder", order.name());
        if (wanderCenter != null) tag.putLong("HydeWanderCenter", wanderCenter.asLong());
        tag.putInt("HydeCare", careDelay);
        if (home != null && !mob.owned()) tag.putLong("HydeHome", home.asLong());
        if (landmark != null) tag.putLong("HydeLandmark", landmark.asLong());
    }
    public void load(CompoundTag tag) {
        youth = Math.clamp(tag.getInt("HydeYouth"), 0, MATURITY);
        temper = HydeResolve.Temper.read(tag.getString("HydeTemper"), mob.getUUID());
        careDelay = Math.clamp(tag.getInt("HydeCare"), 0, 200);
        home = tag.contains("HydeHome") ? BlockPos.of(tag.getLong("HydeHome")) : null;
        landmark = tag.contains("HydeLandmark") ? BlockPos.of(tag.getLong("HydeLandmark")) : null;
        try { order = Order.valueOf(tag.getString("HydeOrder")); }
        catch (IllegalArgumentException ignored) { order = Order.STAY; }
        wanderCenter = tag.contains("HydeWanderCenter") ? BlockPos.of(tag.getLong("HydeWanderCenter")) : null;
        resetEncounter();
    }
}
