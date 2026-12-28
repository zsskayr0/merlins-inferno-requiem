package dev.zsskayr.merlins_inferno.entity.krandal;

import static dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.*;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Drive;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Medium;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * What a Krandal does with itself: the wild animal in its trench, and the tamed one under orders. It never moves the
 * body; it answers one {@link Drive} a tick, the same thing a rider's keys become, and the entity's physics does the
 * rest. Orders, the bond and its messages follow the Hyde's (HydeBehaviour), with the roll where the Hyde charges.
 */
public final class KrandalBehaviour {
    public enum State { ROAM, BASK, ALERT, THREAT, FIGHT, RETURN }

    private static final Order[] ORDERS = Order.values();
    private final KrandalEntity mob;
    private final CreatureBond bond;
    private final HydeVitals vitals;
    private State state = State.ROAM;
    private Order order = Order.STAY;
    /** The pack: an order given from the saddle reaches its owner's other Krandals, which then keep to the ridden one. */
    private boolean inPack;
    private java.util.UUID leader;
    private LivingEntity target;
    private Vec3 goal;
    private BlockPos home, post;
    private Drive drive;
    private int timer, lost, calls, pause, careDelay, idle;
    private boolean hunting;
    private double ridden;
    /** Ticks left in which it is coming because it was called, whatever its order; how near it has got, and for how long no nearer. */
    private int called, stalled;
    private double nearest;
    private final KrandalRoute route;
    /** The fastest it may swim this tick to keep its place with the one it follows, in blocks a tick; 0 for no limit. */
    private double paceCap;
    private boolean trailing;
    private Vec3 stuckFrom;
    /** What it keeps to when it is let wander. */
    private final dev.zsskayr.merlins_inferno.entity.wyvern.Roaming roaming;
    private final KrandalTogether together;
    /** Ticks left to go back to where it was told to stay, after something it did with another. */
    private int returns;

    public KrandalBehaviour(KrandalEntity mob, CreatureBond bond, HydeVitals vitals) {
        this.mob = mob;
        this.bond = bond;
        this.vitals = vitals;
        route = new KrandalRoute(mob);
        roaming = new dev.zsskayr.merlins_inferno.entity.wyvern.Roaming(mob);
        together = new KrandalTogether(mob);
    }
    /** The lava she is on her way to, to have her young in; ticks she has been, or, under 0, until she looks for some again. */
    private BlockPos pool;
    private int bearing;
    private static final int BEARS_WITHIN = 900, AGAIN = 1200;
    /** One that is due has them in the lava, whatever she was told of staying, and comes back. */
    private boolean bears() {
        if (bearing < 0) {
            bearing++;
            return false;
        }
        if (pool == null) {
            if ((mob.tickCount + mob.getId()) % 40 != 0 || !Breeding.settled(mob) || mob.company.due().isEmpty()) return false;
            up();
            pool = mob.pool();
            if (pool == null) {
                bearing = -AGAIN;
                return false;
            }
        }
        if (++bearing > BEARS_WITHIN || !Breeding.settled(mob)) {
            pool = null;
            bearing = -AGAIN;
            return false;
        }
        settle(KrandalMood.NEUTRAL);
        if (bearing > 60 && mob.isInLava() && mob.position().closerThan(Vec3.atCenterOf(pool), 3 + mob.bodyLength() / 4)) {
            mob.bears();
            bearing = 0;
            leftOff(false);
            pool = null;
        } else steer(Vec3.atCenterOf(pool), 0);
        return true;
    }
    public KrandalTogether together() { return together; }
    /** Nobody wants anything of it, and it is not on its way anywhere. */
    boolean spare() {
        return !mob.helpless() && state != State.FIGHT && target == null && pool == null && called == 0 && returns == 0 && !trailing && (bank == null || mob.mood().lying()) && !homing() && !mob.effort().tired() && !(order == Order.GUARD && mob.guardsHome());
    }
    /** It is back from something it did with another, and stays lying if it lay there. */
    void leftOff(boolean lies) {
        goal = null;
        idle = lies ? 401 : 0;
        pause = lies ? 500 + mob.getRandom().nextInt(700) : 100;
        state = lies && order == Order.WANDER ? State.BASK : State.ROAM;
        returns = order == Order.STAY && post != null && !mob.position().closerThan(Vec3.atBottomCenterOf(post), 3) ? 600 : 0;
    }
    /** Whether it is still on its way back there. */
    private boolean comesBack() {
        if (returns == 0 || --returns == 0 || mob.position().closerThan(Vec3.atBottomCenterOf(post), 2)) {
            returns = 0;
            return false;
        }
        settle(KrandalMood.NEUTRAL);
        steer(Vec3.atBottomCenterOf(post), 0);
        return true;
    }

    public Drive drive() { return drive; }
    double paceCap() { return paceCap; }
    public State state() { return state; }
    public Order order() { return order; }
    public boolean fighting() { return state == State.FIGHT && target != null; }
    public String status() { return state + (target == null ? "" : " -> " + target.getName().getString()) + " " + order; }

    public static void tell(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("message.merlins_inferno.krandal." + key, args), true);
    }

    // ---- one tick

    public void tick() {
        drive = null;
        paceCap = 0;
        if (careDelay > 0) careDelay--;
        if (calls > 0) calls--;
        if (called > 0 && (mob.isVehicle() || !mob.owned() || --called == 0)) answered();
        roaming.tick(order == Order.WANDER);
        if (target != null && (!target.isAlive() || target.level() != mob.level() || target.isRemoved())) target = null;
        if (mob.owned()) together.tick(spare());
        else together.stop();
        if (mob.taming().yielding() || mob.isVehicle() || mob.helpless()) {
            if (mob.isVehicle()) state = State.ROAM;
            return;
        }
        if (home == null) home = mob.blockPosition();
        if (mob.owned()) companion();
        else wild();
        mob.setTarget(fighting() ? target : null);
    }

    /** A number the personalities have, for this one: what it decides goes by its word, how much of it by its scales. */
    private double mixed(java.util.function.ToDoubleFunction<Personality> number) { return mob.individuality().mix(number); }

    // ---- the wild animal

    private void wild() {
        Personality temper = mob.personality();
        if (state != State.FIGHT && mob.tickCount % 10 == 0) notice();
        switch (state) {
            case ROAM, BASK -> roam(home, HOME_RANGE, true);
            case ALERT -> {
                if (target == null) { calm(); return; }
                face(target.position());
                double distance = mob.distanceTo(target);
                if (distance < mixed(p -> p.alertRadius)) {
                    state = State.THREAT;
                    timer = (int) Math.round(mixed(p -> p.warning) * 4);
                    mob.mood(KrandalMood.THREAT);
                    call(KrandalClip.GROWL, 50);
                } else if (distance > mixed(p -> p.alertRadius) * 2.6 || ++lost > mixed(p -> p.calmDown)) calm();
            }
            case THREAT -> {
                if (target == null) { calm(); return; }
                face(target.position());
                double distance = mob.distanceTo(target);
                if (distance > mixed(p -> p.alertRadius) * 1.3) {
                    state = State.ALERT;
                    lost = 0;
                    mob.mood(KrandalMood.ALERT);
                } else if (--timer <= 0 || distance < mixed(p -> p.alertRadius) * .55) {
                    attack(target);
                    mob.play(KrandalClip.ROAR);
                } else if (calls == 0 && !mob.acting()) {
                    // What it says before it comes: the jaws, the tail, a low growl.
                    int pick = mob.getRandom().nextInt(3);
                    call(pick == 0 ? KrandalClip.JAW_CLACK : pick == 1 ? KrandalClip.TAIL_RATTLE : KrandalClip.GROWL, 45);
                }
            }
            case FIGHT -> {
                if (target == null || mob.distanceToSqr(target) > 56 * 56 || ++lost > mixed(p -> p.calmDown) * 3) {
                    hunting = false;
                    state = State.RETURN;
                    mob.mood(KrandalMood.NEUTRAL);
                    return;
                }
                if (mob.hasLineOfSight(target)) lost = 0;
                // Out of the lava it only goes so far from home, further for a bolder one.
                if (mob.medium() == Medium.LAND && !mob.position().closerThan(Vec3.atCenterOf(home), LAND_PURSUIT * mixed(p -> p.pursuit) + 12)) {
                    state = State.RETURN;
                    mob.mood(KrandalMood.NEUTRAL);
                    return;
                }
                fight(temper);
            }
            case RETURN -> {
                steer(Vec3.atCenterOf(home), 1);
                if (mob.position().closerThan(Vec3.atCenterOf(home), 6)) state = State.ROAM;
            }
        }
    }

    /** Who is near: a player to warn off, or, hungry, something to eat. */
    private void notice() {
        if (state == State.ROAM || state == State.BASK) {
            Player near = mob.level().getNearestPlayer(mob.getX(), mob.getY(), mob.getZ(), mixed(p -> p.alertRadius) * 2.2,
                    e -> e instanceof Player p && mob.canAttack(p) && !p.isSpectator());
            if (near != null) {
                target = near;
                state = State.ALERT;
                lost = 0;
                mob.mood(KrandalMood.ALERT);
                return;
            }
            if (vitals.hungry() && mob.tickCount % 40 == 0) {
                LivingEntity prey = prey(20);
                if (prey != null) {
                    hunting = true;
                    attack(prey);
                }
            }
        }
    }

    private LivingEntity prey(double range) {
        return mob.level().getNearestEntity(LivingEntity.class, net.minecraft.world.entity.ai.targeting.TargetingConditions
                        .forCombat().range(range).ignoreLineOfSight().selector(e -> e.getType().is(ModTags.EntityTypes.KRANDAL_PREY)),
                mob, mob.getX(), mob.getY(), mob.getZ(), mob.getBoundingBox().inflate(range, 8, range));
    }

    private void calm() {
        boolean was = state == State.ALERT || state == State.THREAT;
        target = null;
        state = State.ROAM;
        lost = 0;
        if (was) mob.mood(KrandalMood.NEUTRAL);
    }

    /** Struck: whoever did it is what it fights now. */
    public void wounded(LivingEntity attacker) {
        if (attacker == null || attacker == mob || mob.helpless() || mob.taming().yielding() || !attacker.isAlive()) return;
        if (mob.owned()) {
            if (mob.isOwnedBy(attacker) || attacker instanceof Player || attacker instanceof dev.zsskayr.merlins_inferno.entity.creature.CreatureMount other && other.owned() && !mob.company.fights(other)) return;
            if (order != Order.STAY || bond.friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal()) attack(attacker);
        } else if (!(attacker instanceof Player p) || mob.canAttack(p)) {
            hunting = false;
            attack(attacker);
        }
    }

    /** The challenger after a round: it turns on them again. */
    public void provoke(LivingEntity challenger) {
        if (challenger != null && challenger.isAlive()) attack(challenger);
    }

    /** It goes for another of its owner's. */
    void setsOn(LivingEntity other) {
        up();
        attack(other);
    }
    /** A friend of its was hurt by that. */
    void backs(LivingEntity by) { if (state != State.FIGHT && !mob.tadpole() && hostile(by, mob.getOwner())) attack(by); }
    private void attack(LivingEntity victim) {
        together.stop();
        target = victim;
        state = State.FIGHT;
        lost = 0;
        mob.mood(KrandalMood.NEUTRAL);
        vitals.combat();
    }

    public void forgetTarget() {
        target = null;
        if (state == State.FIGHT || state == State.ALERT || state == State.THREAT) state = State.ROAM;
    }

    // ---- fighting, wild or beside its owner

    private void fight(Personality temper) {
        KrandalCombat combat = mob.combat();
        Vec3 to = target.position().subtract(mob.position());
        float yaw = mob.getYRot() * Mth.DEG_TO_RAD;
        double ahead = -Mth.sin(yaw) * to.x + Mth.cos(yaw) * to.z, aside = -Mth.cos(yaw) * to.x - Mth.sin(yaw) * to.z;
        Medium medium = mob.medium();
        boolean above = target.getY() > mob.getY() + 1.5;
        boolean small = target.getBbWidth() <= SEIZE_MAX_WIDTH && target.getMaxHealth() <= SEIZE_MAX_HEALTH;
        if (combat.prey() != null) {
            // Prey in its jaws: the roll, as soon as it can.
            if (combat.rollReady() && mob.effort().affords(mob.tuning().rollCost())) combat.roll(mob.getRandom().nextBoolean());
            drive = Drive.idle(mob.getYRot());
            return;
        }
        if (combat.ready()) {
            int around = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(8, 3, 8),
                    e -> e != mob && combat.fairGame(e) && (e == target || e instanceof Enemy || e instanceof Player)).size();
            var situation = new KrandalAttack.Situation(ahead, aside, target.getBbWidth() / 2, medium, above, small, around,
                    mob.effort().share(), mob.getHealth() / mob.getMaxHealth(), temper, combat.seizeReady(),
                    mob.getRandom().nextDouble());
            KrandalAttack blow = KrandalAttack.choose(situation);
            // Something against its flank, an aggressive one rolls over it.
            if (blow == null && Math.abs(aside) < 3.2 && Math.abs(ahead) < 4 && combat.rollReady()
                    && (temper == Personality.AGGRESSIVE || temper == Personality.BOLD) && mob.effort().share() > .4
                    && mob.getRandom().nextInt(20) == 0) {
                combat.roll(aside < 0);
            } else if (blow != null && mob.hasLineOfSight(target)) combat.begin(blow);
        }
        if (combat.busy()) {
            drive = Drive.idle(mob.getYRot());
            return;
        }
        // Close in. From under the surface it comes up beneath what stands on the bank.
        double distance = Math.hypot(ahead, aside);
        Vec3 aim = target.position();
        boolean ashore = medium.lava() && !inFluid(target);
        if (ashore && distance > 7 && medium == Medium.SURFACE && mob.effort().share() > .3) aim = aim.add(0, -4, 0);
        // Hurt badly on land, it takes the fight back to the lava.
        boolean retreat = medium == Medium.LAND && mob.getHealth() < mob.getMaxHealth() * mixed(p -> p.retreatBelow)
                && !mob.position().closerThan(Vec3.atCenterOf(home), 5) && !mob.owned() && inFluid(home);
        if (retreat) aim = Vec3.atCenterOf(home);
        int pace = distance > 9 && mob.effort().share() > .25 ? 2 : distance > 3.5 ? 1 : 0;
        steer(aim, pace);
        if (!retreat && distance < 5.2 && Math.abs(ahead) < 5.6) {
            // In reach but not lined up: turn on the spot instead of walking through it.
            drive = new Drive(ahead < 2 ? -.6F : 0, drive.heading(), false, false, false, drive.rise(), drive.dive());
        }
    }

    // ---- going places

    /** Points it at a place: 0 the slow pace, 1 the cruise, 2 the rush. In lava it also rises or dives to it. */
    private void steer(Vec3 to, int pace) {
        // Round, over or under what is in the way.
        Vec3 at = route.towards(to);
        double dx = at.x - mob.getX(), dz = at.z - mob.getZ(), dy = at.y - mob.getY();
        float heading = (float) (Mth.atan2(-dx, dz) * Mth.RAD_TO_DEG);
        boolean lava = mob.medium().lava();
        double flat = dx * dx + dz * dz;
        boolean near = at == to && flat < 2.5 * 2.5;
        // A sharp corner is taken slowly, or it swings wide into the wall; a way straight up or down, on the spot.
        boolean corner = at != to && Math.abs(Mth.wrapDegrees(heading - mob.getYRot())) > 50;
        boolean climbing = lava && Math.abs(dy) > 2 && flat < 4 * 4;
        drive = new Drive(near || climbing ? 0 : pace == 0 || corner ? .5F : 1, heading, pace == 2 && !near && !corner && !climbing,
                false, climbing || corner && lava || near && pace > 0, lava && dy > 1, lava && dy < -1);
    }

    private void face(Vec3 at) {
        float heading = (float) (Mth.atan2(-(at.x - mob.getX()), at.z - mob.getZ()) * Mth.RAD_TO_DEG);
        drive = Drive.idle(heading);
    }

    /** Drifts about a place: swims from spot to spot, lies up between, and now and then hauls out to bask. */
    private void roam(BlockPos centre, double range, boolean wildHabits) {
        if (pause > 0) {
            pause--;
            idle++;
            if (wildHabits && calls == 0 && !mob.acting() && mob.getRandom().nextInt(300) == 0) {
                boolean scent = prey(24) != null;
                call(scent ? KrandalClip.TRACK : mob.getRandom().nextBoolean() ? KrandalClip.SURVEY : KrandalClip.JAW_CLACK, 200);
            }
            if (pause == 0 && state == State.BASK) {
                state = State.ROAM;
                mob.mood(mob.owned() ? KrandalMood.TAMED : KrandalMood.NEUTRAL);
            }
            return;
        }
        if (goal == null || mob.tickCount % 200 == 0 && mob.getRandom().nextInt(3) == 0) {
            var random = mob.getRandom();
            double angle = random.nextDouble() * Math.PI * 2, radius = 4 + random.nextDouble() * range;
            BlockPos spot = BlockPos.containing(centre.getX() + Math.cos(angle) * radius, mob.getY(), centre.getZ() + Math.sin(angle) * radius);
            boolean lava = inFluid(spot) || inFluid(spot.below()) || inFluid(spot.above());
            if (!lava && mob.tadpole() && mob.medium().lava()) return;
            // Mostly it keeps to the lava; a spot of dry ground is somewhere to lie.
            if (!lava && (mob.medium().lava() ? random.nextInt(6) != 0 : false)) return;
            // Mostly down where it lives; now and then up to the surface to look about.
            double top = mob.surfaceY(spot) - FLOAT_DEPTH;
            goal = new Vec3(spot.getX() + .5, !lava ? spot.getY() : random.nextInt(3) == 0 ? top
                    : Math.min(top, centre.getY() + random.nextInt(13) - 6), spot.getZ() + .5);
            timer = 400;
        }
        steer(goal, 0);
        if (--timer <= 0 || mob.position().closerThan(goal, 3.5)) {
            goal = null;
            idle = 0;
            pause = 80 + mob.getRandom().nextInt(200);
            if (mob.medium() == Medium.LAND && mob.onGround() && !mob.isInLava()) {
                // Out on the bank: down on its belly for a good while.
                state = State.BASK;
                pause = 500 + mob.getRandom().nextInt(700);
                mob.mood(mob.getRandom().nextInt(3) == 0 ? KrandalMood.WATCH : KrandalMood.REST);
            }
        }
    }

    private boolean inFluid(BlockPos pos) {
        var fluid = mob.level().getFluidState(pos);
        return fluid.is(FluidTags.LAVA) || fluid.is(FluidTags.WATER);
    }
    private boolean inFluid(LivingEntity entity) { return entity.isInLava() || entity.isInWater(); }

    private void call(KrandalClip clip, int rest) {
        if (mob.acting() || mob.combat().busy()) return;
        mob.play(clip);
        calls = rest;
    }

    // ---- the tamed animal

    /** Its owner called: it comes to them, whatever its order. */
    void summon() {
        forgetTarget();
        up();
        called = 1200;
        stalled = 0;
        nearest = Double.MAX_VALUE;
    }
    boolean coming() { return called > 0; }
    private void answered() {
        called = 0;
        joined();
    }
    /** It is somewhere else now, and keeps to that. */
    void joined() {
        up();
        post = mob.blockPosition();
        pause = 100;
    }
    /** Its life has given out: whatever it was at is over. */
    void fell() {
        forgetTarget();
        answered();
        hunting = false;
        paceCap = 0;
        drive = null;
    }
    boolean roamsWithOwner() { return roaming.with(); }
    void homeward() { roaming.sendHome(); }
    boolean homing() { return roaming.homing(); }
    /** Whatever it was lying down for is over. */
    private void up() {
        together.stop();
        returns = 0;
        pool = null;
        bearing = Math.min(bearing, 0);
        bank = null;
        goal = null;
        idle = pause = 0;
        if (state == State.BASK) state = State.ROAM;
        settle(KrandalMood.NEUTRAL);
    }
    /** On its way to the one who called it: whether it is still coming. */
    private boolean comes(LivingEntity owner) {
        double away = owner == null || owner.level() != mob.level() ? 0 : mob.distanceTo(owner);
        if (away < 8 || stalled > 300 || !owner.onGround() && Math.hypot(owner.getX() - mob.getX(), owner.getZ() - mob.getZ()) < 8) { // or right under one who flies
            answered();
            return false;
        }
        if (away < nearest - 1) {
            nearest = away;
            stalled = 0;
        } else if (++stalled == 100 && owner instanceof Player player && dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.closer(mob, player)) {
            nearest = mob.distanceTo(owner);
        }
        steer(owner.position(), away > 16 ? 2 : 1);
        return true;
    }
    /** Another part of what it has for its own to go about in; one in lava only moves on to more of it. */
    private void drift(Vec3 about) {
        for (int i = 0; i < 12; i++) {
            Vec3 way = roaming.spot(about, 14).subtract(mob.position()).multiply(1, 0, 1);
            if (way.lengthSqr() > 24 * 24) way = way.normalize().scale(24);
            BlockPos to = BlockPos.containing(mob.position().add(way));
            if (mob.medium().lava() && !inFluid(to) && !inFluid(to.below()) && !inFluid(to.above())) continue;
            post = to;
            return;
        }
    }

    private void companion() {
        LivingEntity master = mob.getOwner();
        if (called > 0 && comes(master)) return;
        // In a pack it keeps to the ridden one, as it would to its owner on foot.
        KrandalEntity head = packLeader();
        LivingEntity owner = head != null ? head : master;
        if (state == State.FIGHT) {
            if (target == null || mob.distanceToSqr(target) > 40 * 40 || ++lost > 300
                    || owner != null && mob.goesAlong() && mob.distanceToSqr(owner) > 48 * 48) {
                hunting = false;
                state = State.ROAM;
            } else {
                fight(mob.personality());
                return;
            }
        }
        boolean trusted = bond.friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal();
        boolean loyal = bond.friendship().ordinal() >= CreatureBond.Friendship.LOYAL.ordinal();
        if (mob.tickCount % 10 == 0 && owner != null) {
            // It stands by its owner once it trusts them, and joins their fights once it is loyal.
            LivingEntity threat = owner.getLastHurtByMob();
            if (trusted && threat != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < 100 && hostile(threat, owner)
                    && order != Order.STAY) attack(threat);
            LivingEntity quarry = owner.getLastHurtMob();
            if (state != State.FIGHT && loyal && order == Order.FOLLOW && quarry != null
                    && owner.tickCount - owner.getLastHurtMobTimestamp() < 100 && hostile(quarry, owner)) attack(quarry);
        }
        // On guard it does not wait to be hit: whatever is after any of the party, or its owner, it goes for.
        if (state != State.FIGHT && order == Order.GUARD && mob.tickCount % 10 == 0) {
            var threat = dev.zsskayr.merlins_inferno.entity.creature.Party.threat(mob, master, one -> hostile(one, master));
            if (threat != null) attack(threat);
        }
        // What killed one of theirs is not forgiven by every one of them.
        if (state != State.FIGHT && mob.tickCount % 10 == 0) {
            var foe = mob.company.grudge(one -> hostile(one, master));
            if (foe != null) attack(foe);
        }
        // Watching its home it goes out after what is hostile about it.
        if (state != State.FIGHT && order == Order.GUARD && mob.tickCount % 10 == 0) {
            var foe = dev.zsskayr.merlins_inferno.entity.creature.Party.prowler(mob, one -> hostile(one, master));
            if (foe != null) attack(foe);
        }
        if (state == State.FIGHT) return;
        if (together.on()) {
            bank = null;
            if (together.leads() || together.waitsLying()) return;
            if (state == State.BASK) state = State.ROAM;
            settle(KrandalMood.NEUTRAL);
            return;
        }
        if (bears()) return;
        // on guard away from home it goes with its owner, as when told to follow
        switch (order == Order.GUARD && !mob.guardsHome() ? Order.FOLLOW : order) {
            case STAY -> { if (!comesBack()) rest(owner, true); }
            case FOLLOW -> {
                if (owner == null || owner.level() != mob.level()) { rest(owner, false); return; }
                follow(owner, head, master);
            }
            case GUARD -> {
                post = mob.home().pos();
                if (bank == null && !mob.position().closerThan(Vec3.atCenterOf(post), 8)) {
                    settle(KrandalMood.NEUTRAL);
                    steer(Vec3.atCenterOf(post), 1);
                } else rest(owner, false);
            }
            case WANDER -> {
                if (post == null) post = mob.blockPosition();
                Vec3 about = roaming.about();
                if (about != null && roaming.returns(about)) {
                    up();
                    post = mob.blockPosition();
                    steer(about, roaming.beyond(about) > 0 ? 2 : 1);
                    return;
                }
                Vec3 grave = goal == null && pause == 1 && mob.getRandom().nextInt(3) == 0 ? mob.company.grave() : null;
                if (grave != null && mob.position().closerThan(grave, 24)) post = BlockPos.containing(grave); // to where one of them died
                else if (about != null && goal == null && pause == 1 && mob.getRandom().nextInt(2) == 0) drift(about);
                if (vitals.hungry() && vitals.allowHunting() && mob.tickCount % 40 == 0) {
                    LivingEntity prey = prey(18);
                    if (prey != null) {
                        hunting = true;
                        attack(prey);
                        return;
                    }
                }
                // Roaming, it lies up of its own accord between swims (roam): a bank by the lava, when it comes to one.
                if (state != State.BASK) settle(KrandalMood.NEUTRAL);
                roam(post, 14, false);
            }
        }
    }

    /** Its own place among those that follow the same one, the first being 0. */
    private int place(LivingEntity anchor) {
        int place = 0;
        for (KrandalEntity other : mob.level().getEntitiesOfClass(KrandalEntity.class, anchor.getBoundingBox().inflate(64), one -> one != mob
                && one.isAlive() && one.owned() && !one.isVehicle() && one != anchor && mob.getOwnerUUID() != null
                && mob.getOwnerUUID().equals(one.getOwnerUUID())))
            if (other.goesAlong() && other.getUUID().compareTo(mob.getUUID()) < 0) place++;
        return place;
    }

    /**
     * Going with its owner, or with the one of the pack that is ridden: to one side of that one and behind it, at its
     * pace. Each has its own place, so they do not all make for the same spot.
     */
    private void follow(LivingEntity anchor, KrandalEntity head, LivingEntity master) {
        int place = place(anchor);
        Vec3 to = anchor.position();
        double room = 9 + 5 * place;
        if (head != null) {
            int side = place % 2 == 0 ? 1 : -1, row = place / 2 + 1;
            to = head.local(-6 * row, 5 * side);
            if (!route.free(to)) to = head.local(-9 * row, 0);
            room = 3;
        }
        double gap = mob.position().distanceTo(to);
        Vec3 going = anchor.getRootVehicle().getDeltaMovement();
        double speed = going.horizontalDistance();
        // Lying on a bank it lets its owner go a little further before it gets up to follow.
        if (gap > (bank != null ? 20 : head != null ? room + 4 : room)) trailing = true;
        else if (gap < Math.max(3, room - 3) && (head == null || speed < .1)) trailing = false;
        if (!trailing) {
            stuckFrom = null;
            rest(anchor, false);
            return;
        }
        bank = null;
        idle = 0;
        settle(KrandalMood.NEUTRAL);
        double wanted = speed + (gap - 3) * .06;
        boolean lava = mob.medium().lava();
        // Where the one it follows is going to be, not where it was.
        if (head != null) to = to.add(going.x * 8, 0, going.z * 8);
        steer(to, lava ? wanted > SWIM ? 2 : wanted > SWIM_SLOW ? 1 : 0 : gap > 12 ? 2 : 1);
        if (lava) {
            if (gap < 30) paceCap = Math.max(SWIM_SLOW, wanted);
            else if (gap > 40 && Math.abs(Mth.wrapDegrees(drive.heading() - mob.getYRot())) < 20) mob.dart();
        }
        // Caught on something for good, it is brought up behind its owner, as one that was called is.
        if (mob.tickCount % 60 == 0) {
            if (stuckFrom != null && gap > 16 && mob.position().closerThan(stuckFrom, 4) && master instanceof Player owner
                    && dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls.closer(mob, owner)) route.forget();
            stuckFrom = mob.position();
        }
    }

    /**
     * Staying put. Told to stay it lies down at once and waits with an eye open; otherwise it stands at ease while its
     * owner is by and lies down after a while. It never turns to keep them in view: a body this long does not pivot
     * to follow someone walking round it. In lava it sinks to the bed to wait, if there is one within reach.
     */
    private void rest(LivingEntity owner, boolean told) {
        idle++;
        if (told) bank = null;
        else if (laze()) return;
        // In the lava it would glide on a long way past where it meant to stop.
        if (!told && order != Order.WANDER && mob.medium().lava())
            drive = new Drive(0, mob.getYRot(), false, false, true, false, false);
        if (!mob.footed()) {
            settle(KrandalMood.NEUTRAL);
            if (told && mob.medium().lava()) drive = new Drive(0, mob.getYRot(), false, false, true, false, mob.bedBelow());
            return;
        }
        boolean near = owner != null && owner.level() == mob.level() && mob.distanceToSqr(owner) < 12 * 12;
        settle(told || idle > 400 ? KrandalMood.WATCH : near ? KrandalMood.TAMED : KrandalMood.NEUTRAL);
    }

    private Vec3 bank;
    private int lazeTimer;

    /**
     * Nobody asking anything of it, with lava near, it takes itself to a bank and lies there on its belly. True while
     * it is on its way or lying: the bank is forgotten whenever it is given something else to do.
     */
    private boolean laze() {
        if (bank == null) {
            if (idle < LAZE_AFTER || mob.tickCount % LAZE_LOOK != 0) return false;
            bank = findBank();
            lazeTimer = LAZE_WALK;
            if (bank == null) return false;
        }
        double reach = 3 * Math.max(1, mob.getScale());
        boolean there = mob.position().closerThan(bank, reach) && mob.medium() == Medium.LAND && mob.onGround() && !mob.isInLava();
        if (there) {
            // Flat out, not watching anything.
            settle(KrandalMood.REST);
            drive = Drive.idle(mob.getYRot());
            return true;
        }
        if (--lazeTimer <= 0) {
            // Could not get there: think again later, somewhere else.
            bank = null;
            idle = 0;
            return false;
        }
        settle(KrandalMood.NEUTRAL);
        steer(bank, 0);
        return true;
    }

    /** Dry, level ground it fits on, with lava a few steps away. Where it already lies on such ground, that is the place. */
    private Vec3 findBank() {
        var level = mob.level();
        var random = mob.getRandom();
        for (int attempt = 0; attempt < 14; attempt++) {
            double angle = random.nextDouble() * Math.PI * 2, radius = attempt == 0 ? 0 : 3 + random.nextDouble() * LAZE_RANGE;
            int x = Mth.floor(mob.getX() + Math.cos(angle) * radius), z = Mth.floor(mob.getZ() + Math.sin(angle) * radius);
            for (int y = Mth.floor(mob.getY()) + 4; y >= Mth.floor(mob.getY()) - 4; y--) {
                BlockPos floor = new BlockPos(x, y, z), spot = floor.above();
                if (!level.getBlockState(floor).isFaceSturdy(level, floor, net.minecraft.core.Direction.UP)) continue;
                if (!level.getFluidState(spot).isEmpty() || !level.getFluidState(floor).isEmpty()) break;
                boolean shore = false;
                for (BlockPos near : BlockPos.betweenClosed(floor.offset(-LAZE_SHORE, -1, -LAZE_SHORE), floor.offset(LAZE_SHORE, 0, LAZE_SHORE)))
                    if (level.getFluidState(near).is(FluidTags.LAVA)) { shore = true; break; }
                Vec3 at = new Vec3(x + .5, y + 1, z + .5);
                if (shore && level.noCollision(mob, mob.getBoundingBox().move(at.subtract(mob.position())).deflate(.1, 0, .1).move(0, .05, 0)))
                    return at;
                break;
            }
        }
        return null;
    }

    private void settle(KrandalMood mood) { if (mob.mood() != mood) mob.mood(mood); }

    private boolean hostile(LivingEntity victim, LivingEntity owner) {
        return victim != null && victim.isAlive() && !(victim instanceof Player) && !(victim instanceof OwnableEntity)
                && mob.combat().fairGame(victim) && (owner == null || !owner.isAlliedTo(victim));
    }

    // ---- orders, care and the bond

    public boolean inPack() { return inPack; }
    /** Orders are given from this one now, so it keeps to nobody: two of a pack must never follow each other. */
    public void takeLead() { leader = null; }
    /** An order it does not yet trust its owner enough for leaves it as it was. */
    public void packCommand(Order next, KrandalEntity head) {
        if (!next.available(bond.friendship())) return;
        obey(next);
        inPack = true;
        leader = head.getUUID();
    }
    /** The one it keeps to, while that one is alive, loaded here and its owner's too. */
    public KrandalEntity packLeader() {
        return inPack && leader != null && mob.level() instanceof net.minecraft.server.level.ServerLevel world
                && world.getEntity(leader) instanceof KrandalEntity head && head != mob && head.isAlive() && head.owned()
                && bond.owner() != null && bond.owner().equals(head.getOwnerUUID()) ? head : null;
    }

    public void command(Order next, Player by) {
        if (!next.available(bond.friendship())) {
            dev.zsskayr.merlins_inferno.entity.wyvern.CallKind.tellOrder(by, null, mob);
            return;
        }
        // Told something else to its face, it is out of the pack.
        if (next != order) {
            inPack = false;
            leader = null;
        }
        obey(next);
        dev.zsskayr.merlins_inferno.entity.wyvern.CallKind.tellOrder(by, next, mob);
    }

    void obey(Order next) {
        together.stop();
        order = next;
        called = returns = 0;
        roaming.stop();
        bank = null;
        post = mob.blockPosition();
        goal = null;
        idle = pause = 0;
        if (state != State.FIGHT) state = State.ROAM;
        if (next == Order.STAY || next == Order.FOLLOW) forgetTarget();
        settle(KrandalMood.NEUTRAL);
    }

    /** A piece of food from its owner: hunger first, then wounds. False when it wants neither. */
    public boolean care(int food) {
        return care(food, 0);
    }

    /** {@code mend}: the share of full health a Prime Cut pays out instead of the ordinary healing (see MealMend). */
    public boolean care(int food, float mend) {
        boolean dying = mob.getHealth() < mob.getMaxHealth() * .2F;
        if (!eats(food, mend)) return false;
        if (careDelay == 0) {
            careDelay = 200;
            together.cared();
            share(CreatureBond.Experience.CARE);
            // Fed when it was all but dead, it does not forget who did it.
            mob.felt(Scale.COMPANIONSHIP, dying ? 3 : .5);
            if (dying) mob.felt(Scale.COURAGE, 1.5);
        }
        return true;
    }

    /** The meal alone, whoever it is from. */
    boolean eats(int food, float mend) {
        boolean hurt = mob.getHealth() < mob.getMaxHealth();
        if (food <= 0 || vitals.full() && !hurt) return false;
        if (!vitals.full()) vitals.feed(food);
        if (hurt && mend > 0) mob.mend(mend);
        else if (hurt) mob.heal(food * .6F);
        return true;
    }

    public void share(CreatureBond.Experience experience) { mob.lives(experience, 1); }

    /** Blocks covered under a rider: enough of them is a journey made together. */
    public void travelled(double blocks) {
        ridden += blocks;
        if (ridden >= 400) {
            ridden = 0;
            share(CreatureBond.Experience.EXPLORE);
            mob.felt(Scale.CURIOSITY, .1);
            mob.felt(Scale.COMPANIONSHIP, .06);
        }
    }

    /** Something it struck died. Prey is a meal; anything else, beside its owner, is a fight shared. */
    public void killed(LivingEntity victim) {
        if (victim.getType().is(ModTags.EntityTypes.KRANDAL_PREY)) {
            if (hunting || !mob.owned()) {
                vitals.feed(40);
                // A Cinder is its delicacy: taken in the hunt, it mends like one.
                if (victim instanceof dev.zsskayr.merlins_inferno.entity.CinderEntity) mob.mend(dev.zsskayr.merlins_inferno.entity.MealMend.RAW);
                mob.play(KrandalClip.FEED);
            }
        } else if (mob.owned() && (victim instanceof Enemy)) {
            share(CreatureBond.Experience.DEFEND);
            mob.felt(Scale.COURAGE, mob.isVehicle() ? .5 : .25);
            if (mob.isVehicle()) mob.felt(Scale.AGGRESSION, .4);
        }
        if (victim == target) {
            target = null;
            hunting = false;
            if (state == State.FIGHT) state = mob.owned() ? State.ROAM : State.RETURN;
        }
    }

    void leavePack() {
        inPack = false;
        leader = null;
    }

    public void tamed() {
        target = null;
        state = State.ROAM;
        order = Order.STAY;
        post = mob.blockPosition();
        goal = null;
    }

    public void save(CompoundTag tag) {
        tag.putString("KrandalOrder", order.name());
        roaming.save(tag);
        tag.putBoolean("KrandalPack", inPack);
        if (leader != null) tag.putUUID("KrandalLeader", leader);
        if (home != null) tag.put("KrandalHome", NbtUtils.writeBlockPos(home));
        if (post != null) tag.put("KrandalPost", NbtUtils.writeBlockPos(post));
    }

    public void load(CompoundTag tag) {
        try { order = Order.valueOf(tag.getString("KrandalOrder")); } catch (IllegalArgumentException e) { order = Order.STAY; }
        roaming.load(tag);
        inPack = tag.getBoolean("KrandalPack");
        leader = tag.hasUUID("KrandalLeader") ? tag.getUUID("KrandalLeader") : null;
        home = NbtUtils.readBlockPos(tag, "KrandalHome").orElse(null);
        post = NbtUtils.readBlockPos(tag, "KrandalPost").orElse(null);
        target = null;
        state = State.ROAM;
    }

    public static Order order(int choice) { return choice < 0 || choice >= ORDERS.length ? null : ORDERS[choice]; }
}
