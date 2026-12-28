package dev.zsskayr.merlins_inferno.entity.courser;

import dev.zsskayr.merlins_inferno.entity.courser.CourserLocomotion.Drive;
import dev.zsskayr.merlins_inferno.entity.courser.CourserLocomotion.Gait;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.Fright;
import dev.zsskayr.merlins_inferno.entity.creature.Party;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeGround;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeVitals;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeWay;
import dev.zsskayr.merlins_inferno.entity.wyvern.CallKind;
import dev.zsskayr.merlins_inferno.entity.wyvern.Roaming;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCalls;
import java.util.Comparator;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;

/**
 * What a Courser does with itself: one of a family that grazes its way through the land, or the tamed one under orders. It never moves
 * the body; it answers one {@link Drive} a tick, the same thing a rider's keys become, and the entity's physics does the rest.
 */
public final class CourserBehaviour {
    public enum State { EASY, WATCH, THREAT, FIGHT, FLEE }

    private final CourserEntity mob;
    private final CreatureBond bond;
    private final HydeVitals vitals;
    private final CourserHerd herd;
    private final CourserTogether together;
    private final Roaming roaming;
    private final Fright fright;
    private final HydeGround ground;
    private final HydeWay way;
    private State state = State.EASY;
    private Order order = Order.STAY;
    private boolean inPack;
    private UUID leader;
    private LivingEntity target;
    /** What it runs from, and the ticks it still does. */
    private LivingEntity feared;
    private int flees, calmed;
    private Drive drive;
    private boolean walking;
    private int warns, lost, careDelay, overrun, headbutts;
    private float overYaw;
    private double travelled;
    private int called, stalled, returns;
    private double nearest;
    private BlockPos post;
    private boolean trailing;
    private Vec3 stuckFrom;
    /** Where it is going of its own accord, the ticks it gives that, and those it stays once there. */
    private Vec3 goal;
    private int gives, pause;
    /** The young at play: ticks left of it, with whom, and how far round it has come. */
    private int romps, bored = 600;
    private LivingEntity playmate;
    private double turn;
    private boolean chased;
    private long apart = -1;
    private int petted;

    CourserBehaviour(CourserEntity mob, CreatureBond bond, HydeVitals vitals) {
        this.mob = mob;
        this.bond = bond;
        this.vitals = vitals;
        herd = new CourserHerd(mob);
        together = new CourserTogether(mob);
        roaming = new Roaming(mob);
        fright = new Fright(mob);
        ground = new HydeGround(mob, () -> false, () -> mob.legs(.8));
        way = new HydeWay(ground, true); // its legs are the same with nobody on it
        escape = new CourserEscape(mob, ground);
    }

    private final CourserEscape escape;
    /** Quick Escape. */
    CourserEscape escape() { return escape; }
    public CourserTogether together() { return together; }
    public CourserHerd herd() { return herd; }
    public Drive drive() { return drive; }
    public State state() { return state; }
    public Order order() { return order; }
    public boolean fighting() { return state == State.FIGHT && target != null; }
    public String status() { return state + (target == null ? "" : " -> " + target.getName().getString()) + " " + order; }
    /** Of the same family in the wild, or of the same blood. */
    boolean kin(CourserEntity other) { return herd.id() != null && herd.id().equals(other.behaviour().herd().id()); }
    static boolean day(Level level) {
        long time = Math.floorMod(level.getDayTime(), 24000L);
        return time < 12800 || time > 23000;
    }
    public static void tell(Player player, String key, Object... args) {
        player.displayClientMessage(Component.translatable("message.merlins_inferno.courser." + key, args), true);
    }
    private double mixed(java.util.function.ToDoubleFunction<Personality> number) { return mob.individuality().mix(number); }
    private Friendship trust() { return bond.friendship(); }

    // ---- one tick

    void tick() {
        drive = null;
        walking = false;
        if (careDelay > 0) careDelay--;
        if (calmed > 0) calmed--;
        if (petted > 0) petted--;
        if (bored > 0) bored--;
        if (called > 0 && (mob.isVehicle() || !mob.owned() || --called == 0)) answered();
        roaming.tick(order == Order.WANDER);
        fright.tick();
        ground.tick();
        if (target != null && (!target.isAlive() || target.level() != mob.level() || target.isRemoved())) target = null;
        if (feared != null && (!feared.isAlive() || feared.isRemoved() || feared.level() != mob.level())) feared = null;
        if (mob.owned()) escape.tick();
        if (mob.owned()) together.tick(spare() && escape.after() == null);
        else together.stop();
        if (mob.isVehicle() || mob.helpless()) {
            if (mob.isVehicle()) {
                state = State.EASY;
                target = null;
            }
            flees = romps = 0;
        } else if (mob.owned()) companion();
        else {
            herd.tick();
            wild();
        }
        // whatever way it was on is over once it is on none
        if (!walking) way.end();
        mob.setTarget(fighting() ? target : null);
    }

    // ---- going places

    private void go(Vec3 to, Gait gait, double near) {
        double left = Math.hypot(to.x - mob.getX(), to.z - mob.getZ());
        if (left < near) {
            drive = Drive.idle(mob.getYRot());
            return;
        }
        walking = true;
        mob.mood(CourserMood.STAND);
        var aim = way.to(mob.getX(), mob.getY(), mob.getZ(), mob.getYRot(), mob.groundSpeed(), to.x, to.z, Math.max(1, near), mob.onGround() || mob.isInWater(), mob.tickCount);
        boolean bounds = aim.leaps() && mob.onGround() && mob.bounds();
        // the last of the way is walked, or it runs past where it is going
        double slows = gait.ordinal() > Gait.TROT.ordinal() ? 7 : 3;
        if (left < near + slows && gait.ordinal() > Gait.WALK.ordinal()) gait = gait.ordinal() > Gait.TROT.ordinal() ? Gait.TROT : Gait.WALK;
        // before a hole it stands; and for what it did not see coming it holds back hard
        drive = !bounds && mob.onGround() && (aim.most() < .02 || mob.groundSpeed() > aim.most() + HOLDS) ? new Drive(CourserLocomotion.Gait.STAND, false, aim.yaw(), true, 0)
                : new Drive(gait, false, aim.yaw(), false, aim.most());
        lostWay = aim.lost();
    }
    private static final double HOLDS = .1;
    private boolean lostWay;
    private void face(Vec3 at) { drive = Drive.idle((float) (Mth.atan2(-(at.x - mob.getX()), at.z - mob.getZ()) * Mth.RAD_TO_DEG)); }

    // ---- a wild one

    private void wild() {
        if (flees > 0) {
            runs();
            return;
        }
        if (mob.tickCount % 5 == mob.getId() % 5 && state != State.FIGHT) notices();
        switch (state) {
            case WATCH, THREAT -> stands();
            case FIGHT -> {
                double far = CourserTuning.BOLTS * mixed(p -> p.pursuit);
                if (target == null || !mob.fairGame(target) || target.position().distanceToSqr(herd.camp()) > far * far && target.distanceToSqr(mob) > 100 || ++lost > mixed(p -> p.calmDown) * 5) calms();
                else if (mob.getHealth() < mob.getMaxHealth() * mixed(p -> p.retreatBelow)) herd.alarm(target);
                else fight();
            }
            default -> easy();
        }
    }
    /** Nobody it minds is about. */
    private void easy() {
        if (mob.small()) {
            CourserEntity by = herd.guardian();
            if (by != mob) {
                young(by);
                return;
            }
        }
        CourserEntity head = herd.leader();
        Vec3 camp = herd.camp();
        double away = Math.hypot(camp.x - mob.getX(), camp.z - mob.getZ());
        if (herd.leads() ? away > CourserTuning.HERD * 1.6 : head.distanceToSqr(mob) > Mth.square(CourserTuning.HERD * 1.7)) {
            // on their way: at a walk, and at a trot when one of them has been left behind
            double gap = herd.leads() ? 0 : mob.distanceTo(head);
            boolean waits = herd.leads() && herd.all().stream().anyMatch(one -> one.distanceToSqr(mob) > 22 * 22);
            Vec3 to = herd.leads() ? camp : head.position();
            rouse();
            if (waits && mob.tickCount % 400 < 260) {
                mob.mood(CourserMood.STAND);
                drive = Drive.idle(mob.getYRot());
            } else go(to, gap > 26 ? Gait.RUN : gap > 14 || head.pace() > head.tuning().walk() * 1.3 ? Gait.TROT : Gait.WALK, herd.leads() ? 5 : 6);
            if (lostWay && herd.leads() && mob.tickCount % 100 == 0) herd.leave();
            return;
        }
        // by night they lie down, and whoever leads them stays up longest and sleeps lightest
        ambles(camp, CourserTuning.HERD, !day(mob.level()));
    }

    /** Anybody that is a stranger to it, and near enough to matter. */
    private void notices() {
        if (state == State.EASY && calmed > 0 && mob.getRandom().nextInt(3) != 0) return;
        double sees = mixed(p -> p.alertRadius) * 1.5;
        LivingEntity near = mob.level().getNearestPlayer(mob.getX(), mob.getY(), mob.getZ(), sees * 1.6, one -> one instanceof Player player && strange(player)
                && player.distanceToSqr(mob) < Mth.square(sees * (player.isCrouching() ? .5 : player.isSprinting() ? 1.5 : 1)));
        if (near == null && mob.tickCount % 20 < 5) near = mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(9, 4, 9), one -> one instanceof Enemy && one.isAlive() && mob.hasLineOfSight(one))
                .stream().min(Comparator.comparingDouble(one -> one.distanceToSqr(mob))).orElse(null);
        if (near == null) {
            if (state != State.EASY && ++lost > 8) calms();
            return;
        }
        lost = 0;
        LivingEntity who = near;
        double away = mob.distanceTo(near);
        if (guards()) {
            if (state == State.EASY || target == null) {
                rouse();
                target = near;
                state = State.WATCH;
            }
            // his family does not wait to see how it ends
            if (away < CourserTuning.BOLTS_AT) for (CourserEntity one : herd.all()) if (one != mob && !one.behaviour().guards()) one.behaviour().alarmed(near);
        } else if (away < CourserTuning.BOLTS_AT * nerve()) herd.all().stream().filter(one -> !one.behaviour().guards()).forEach(one -> one.behaviour().alarmed(who));
        else {
            rouse();
            target = near;
            state = State.WATCH;
        }
    }
    /** Whether it minds that one: not when it has had food from them before, nor when they come with some and take their time. */
    private boolean strange(Player player) {
        if (!mob.canAttack(player) || mob.trust().of(player.getUUID()) >= CourserTrust.NEAR) return false;
        return player.isSprinting() || player.isPassenger() || CourserDiet.hunger(player.getMainHandItem()) <= 0 && CourserDiet.hunger(player.getOffhandItem()) <= 0;
    }
    /** The grown male of a family stands up to whoever comes near it, unless that is not in him. */
    private boolean guards() { return !mob.female() && mob.rideable() && (mob.personality() != Personality.CAUTIOUS || mob.individuality().temperament().now(Scale.COURAGE) > 55); }
    /** How near they may come before it runs, 1 being as any other. */
    private double nerve() {
        return switch (mob.personality()) { case BOLD -> .7; case AGGRESSIVE -> .85; case CURIOUS -> .75; case CALM -> .85; case CAUTIOUS -> 1.4; };
    }
    /** From how near he comes for them, by what he is like; and how long he warns them first. */
    private double charges() {
        return switch (mob.personality()) { case AGGRESSIVE -> 14; case BOLD -> 10; case CALM -> 5; case CURIOUS -> 4.5; case CAUTIOUS -> 4; };
    }
    /** Somebody is near, and he lets them know what will come of it. She only looks, and is gone if they come on. */
    private void stands() {
        if (target == null) {
            calms();
            return;
        }
        double away = mob.distanceTo(target);
        mob.mood(CourserMood.ALERT);
        face(target.position());
        if (!guards()) {
            if (mob.small()) alarmed(target);
            return;
        }
        double comes = charges(), warned = Math.max(comes + 4, 11);
        if (state == State.WATCH) {
            if (away > warned) return;
            state = State.THREAT;
            warns = (int) (30 + mixed(p -> p.warning) * 3);
            mob.play(CourserClip.THREAT);
            mob.playSound(CourserVoice.angry(mob), 1.4F, mob.getVoicePitch());
            return;
        }
        if (away > warned * 1.4) {
            state = State.WATCH;
            return;
        }
        // between them and his own
        Vec3 middle = herd.camp();
        if (away > comes + 2 && middle.distanceToSqr(target.position()) < mob.distanceToSqr(middle.x, middle.y, middle.z)) go(middle.add(target.position()).scale(.5), Gait.TROT, 2);
        warns--;
        if (away < comes && warns <= 0 || away < comes * .5) {
            attack(target);
            mob.playSound(CourserVoice.angry(mob), 1.6F, mob.getVoicePitch() * .95F);
        } else if (warns % 45 == 0 && !mob.acting()) {
            mob.play(mob.getRandom().nextBoolean() ? CourserClip.PAW_GROUND : CourserClip.HEAD_TOSS);
            mob.playSound(CourserVoice.snort(), 1.3F, mob.getVoicePitch());
        }
    }
    private void calms() {
        target = null;
        state = State.EASY;
        lost = 0;
        calmed = 100;
    }
    /** Up from whatever it lay or grazed for. */
    private void rouse() {
        goal = null;
        romps = 0;
        pause = 0;
        if (mob.mood() != CourserMood.STAND) mob.mood(CourserMood.STAND);
    }

    /** It runs, from that. */
    void alarmed(LivingEntity from) {
        if (from == null || mob.owned() || mob.isVehicle()) return;
        if (flees == 0) {
            if (mob.mood().lying() || mob.mood().feeding()) mob.mood(CourserMood.STAND);
            else if (mob.getRandom().nextInt(3) == 0) mob.playSound(mob.small() ? CourserVoice.call(mob) : CourserVoice.snort(), 1, mob.getVoicePitch());
        }
        together.stop();
        target = null;
        romps = 0;
        goal = null;
        state = State.FLEE;
        feared = from;
        flees = 110 + mob.getRandom().nextInt(60);
    }
    private void runs() {
        flees--;
        boolean near = feared != null && feared.distanceToSqr(mob) < Mth.square(CourserTuning.BOLTS);
        if (flees == 0 && near) flees = 20;
        if (flees == 0 || feared == null || feared.distanceToSqr(mob) > Mth.square(CourserTuning.BOLTS * 1.6)) {
            flees = 0;
            feared = null;
            state = State.EASY;
            calmed = 60;
            return;
        }
        if (goal == null || mob.tickCount % 20 == 0 || lostWay) {
            Vec3 off = mob.position().subtract(feared.position()).multiply(1, 0, 1);
            if (off.lengthSqr() < .01) off = new Vec3(1, 0, 0);
            // together: the young with their mother, she with them
            CourserEntity by = mob.small() ? herd.guardian() : null;
            double bend = lostWay ? (mob.getRandom().nextDouble() - .5) * 2.4 : (mob.getId() % 5 - 2) * .12;
            goal = by != null && by != mob && by.behaviour().flees > 0 && by.distanceToSqr(mob) > 9 ? by.position().add(off.normalize().scale(6)) : mob.position().add(off.normalize().yRot((float) bend).scale(18));
        }
        go(goal, feared.distanceToSqr(mob) < 12 * 12 && mob.effort().share() > .3 ? Gait.SPRINT : Gait.RUN, 1);
    }

    // ---- a fight

    private void attack(LivingEntity victim) {
        together.stop();
        rouse();
        target = victim;
        state = State.FIGHT;
        lost = headbutts = overrun = 0;
        vitals.combat();
    }
    /** He comes at them at a run with his head down, goes on past, and turns; close by it is his antlers, or her brow and her heels. */
    private void fight() {
        double away = mob.distanceTo(target) - target.getBbWidth() / 2, reach = 2.9 * mob.getScale();
        if (mob.hasLineOfSight(target)) lost = Math.max(0, lost - 1);
        if (overrun > 0) {
            overrun--;
            drive = new Drive(Gait.RUN, false, overYaw, false, 0);
            return;
        }
        float to = (float) (Mth.atan2(-(target.getX() - mob.getX()), target.getZ() - mob.getZ()) * Mth.RAD_TO_DEG), off = Mth.wrapDegrees(to - mob.getYRot());
        boolean ram = !mob.female() && mob.effort().share() > .25;
        if (ram && away < 2 && mob.pace() > CourserTuning.RAM_FROM) {
            overrun = 16;
            overYaw = mob.getYRot();
            return;
        }
        if (away < reach && mob.ready()) {
            if (Math.abs(off) < 40) {
                mob.strikes(false);
                headbutts++;
            } else if (Math.abs(off) > 135) mob.strikes(true);
        }
        if (mob.striking()) {
            drive = Drive.idle(to);
            return;
        }
        // after a blow or two he makes room, to come at them again
        if (ram && headbutts >= 2 && away < 9) {
            if (goal == null) goal = mob.position().add(mob.position().subtract(target.position()).multiply(1, 0, 1).normalize().scale(12));
            go(goal, Gait.RUN, 1.5);
            if (mob.position().distanceToSqr(goal) < 9 || lostWay) {
                headbutts = 0;
                goal = null;
            }
            return;
        }
        if (away >= 9) headbutts = 0;
        goal = null;
        if (away < reach * .8) face(target.position());
        else if (away < 6 || !mob.hasLineOfSight(target)) go(target.position(), Gait.TROT, 1);
        else {
            // straight at them, once there is nothing between
            walking = true;
            drive = new Drive(ram ? Gait.SPRINT : Gait.RUN, false, to, false, Math.abs(off) > 50 ? mob.tuning().trot() : 0);
        }
    }
    /** Struck, by that. */
    void wounded(LivingEntity by) {
        if (by == null || by == mob || mob.helpless() || !by.isAlive()) return;
        if (!mob.owned()) {
            if (mob.getHealth() > mob.getMaxHealth() * mixed(p -> p.retreatBelow) && mob.rideable() && (guards() || mob.personality() == Personality.AGGRESSIVE)) {
                for (CourserEntity one : herd.all()) if (one != mob) one.behaviour().alarmed(by);
                if (mob.fairGame(by)) attack(by);
            } else herd.alarm(by);
            // one of his was struck: he comes for whoever did it
            for (CourserEntity one : herd.all()) if (one != mob && one.behaviour().guards() && one.fairGame(by) && one.getHealth() > one.getMaxHealth() * .4F) {
                one.behaviour().flees = 0;
                one.behaviour().attack(by);
            }
            return;
        }
        if (mob.isOwnedBy(by) || by instanceof Player || by instanceof CreatureMount other && other.owned() && !mob.company.fights(other)) return;
        if (!mob.rideable()) {
            fright.struck(by);
            together.stop();
        } else if (hostile(by) && (order != Order.STAY || trust().ordinal() >= Friendship.FRIENDS.ordinal())) attack(by);
    }
    void setsOn(LivingEntity other) { attack(other); }
    void backs(LivingEntity by) { if (state != State.FIGHT && mob.rideable() && hostile(by)) attack(by); }
    void forgetTarget() {
        target = null;
        if (state != State.FLEE) state = State.EASY;
        overrun = 0;
    }
    void killed(LivingEntity victim) {
        if (mob.owned() && victim instanceof Enemy) {
            share(CreatureBond.Experience.DEFEND);
            mob.felt(Scale.COURAGE, mob.isVehicle() ? .5 : .25);
        }
        if (victim == target) calms();
    }
    private boolean hostile(LivingEntity victim) {
        return victim != null && victim.isAlive() && !(victim instanceof Player) && !(victim instanceof OwnableEntity) && mob.fairGame(victim);
    }

    // ---- at its ease: a few steps, a mouthful, and in between it looks about

    private boolean grass(BlockPos at) { return mob.level().getBlockState(at).is(BlockTags.DIRT) || mob.level().getBlockState(at.above()).is(BlockTags.REPLACEABLE) && !mob.level().getBlockState(at.above()).isAir(); }
    private boolean water(Vec3 at) {
        BlockPos p = BlockPos.containing(at);
        for (int y = 1; y >= -1; y--) if (mob.level().getFluidState(p.above(y)).is(FluidTags.WATER)) return true;
        return false;
    }
    /** Goes about so many blocks round there. {@code sleeps}: it is time to. */
    private void ambles(Vec3 centre, double range, boolean sleeps) {
        if (pause > 0) {
            pause--;
            drive = Drive.idle(mob.getYRot());
            if (mob.mood() == CourserMood.GRAZE && pause % 80 == 0) {
                if (vitals.hunger() < 95) vitals.feed(2);
                if (mob.getRandom().nextInt(2) == 0) mob.playSound(CourserVoice.chew(), .8F, mob.getVoicePitch());
            }
            if (mob.mood().lying()) {
                if (sleeps) pause = Math.max(pause, 40);
                else if (mob.mood() == CourserMood.SLEEP) mob.mood(CourserMood.SIT);
                if (sleeps && mob.mood() == CourserMood.SIT && pause % 40 == 0 && mob.getRandom().nextInt(herd.leads() && !mob.owned() ? 12 : 4) == 0) mob.mood(CourserMood.SLEEP);
            }
            if (pause == 0) mob.mood(CourserMood.STAND);
            return;
        }
        var random = mob.getRandom();
        if (goal == null) {
            double a = random.nextDouble() * Math.PI * 2, r = Math.sqrt(random.nextDouble()) * range;
            Vec3 to = centre.add(Math.cos(a) * r, 0, Math.sin(a) * r);
            // a few steps on from where it grazed, more often than right across
            if (random.nextInt(3) != 0) to = mob.position().add(to.subtract(mob.position()).multiply(1, 0, 1).normalize().scale(2.5 + random.nextDouble() * 3));
            goal = to;
            gives = 300;
        }
        go(goal, Gait.WALK, 1.2);
        boolean there = Math.hypot(goal.x - mob.getX(), goal.z - mob.getZ()) < 1.4;
        if (!there && --gives > 0 && !lostWay) return;
        goal = null;
        int roll = random.nextInt(10);
        boolean calm = mob.onGround() && !mob.isInWater();
        if (!calm) return;
        if (sleeps && roll < 7) {
            mob.mood(CourserMood.SIT);
            pause = 400 + random.nextInt(600);
        } else if (water(mob.local(2.2, 0)) && roll < 6) {
            mob.mood(CourserMood.DRINK);
            pause = 100 + random.nextInt(100);
        } else if (roll < 7 && grass(mob.getOnPos())) {
            mob.mood(CourserMood.GRAZE);
            pause = 160 + random.nextInt(360);
        } else if (roll == 9 && random.nextInt(3) == 0) {
            mob.mood(CourserMood.SIT);
            pause = 500 + random.nextInt(900);
        } else {
            mob.mood(random.nextInt(4) == 0 ? CourserMood.ALERT : CourserMood.STAND);
            pause = 60 + random.nextInt(160);
        }
        if (mob.mood() == CourserMood.STAND && random.nextInt(9) == 0) mob.play(CourserClip.CALL);
    }

    // ---- the young

    /** At the side of a grown one, except when it has better things to do. */
    private void young(LivingEntity by) {
        double away = mob.distanceTo(by), room = 2.5 + by.getBbWidth() + mob.getScale() * 3;
        if (romps > 0) {
            romp(by);
            return;
        }
        if (away > room * 2) {
            rouse();
            double fast = by.getDeltaMovement().horizontalDistance();
            go(by.position(), away > room * 3 || fast > .2 ? Gait.RUN : Gait.TROT, room);
            return;
        }
        if (bored == 0 && !mob.mood().lying() && mob.onGround() && begins(by)) return;
        ambles(by.position(), room, !day(mob.level()) || by instanceof CourserEntity other && other.mood().lying() && (mob.tickCount / 600 + mob.getId()) % 3 != 0);
    }
    /** Something to play with: another young one, a small animal, or the one it goes with. */
    private boolean begins(LivingEntity by) {
        var random = mob.getRandom();
        bored = (int) ((500 + random.nextInt(1400)) * (1.5 - mob.individuality().temperament().now(Scale.PLAY) / 100));
        if (!day(mob.level()) || mob.ageDays() < .3) return false;
        var about = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(11, 3, 11), one -> one != mob && one != by && one.isAlive() && (one instanceof CourserEntity young ? young.small()
                && young.behaviour().romps == 0 && young.behaviour().free() && young.owned() == mob.owned() : one instanceof Animal animal && animal.getBbWidth() < 1.2F && !(animal instanceof CreatureMount)));
        LivingEntity with = about.stream().filter(one -> one instanceof CourserEntity).findFirst().orElse(about.isEmpty() || random.nextInt(3) == 0 ? by : about.get(random.nextInt(about.size())));
        starts(with, false);
        if (with instanceof CourserEntity other && other.small()) other.behaviour().starts(mob, true);
        return true;
    }
    private boolean free() { return state == State.EASY && !mob.mood().lying() && called == 0 && !fright.scared() && !together.on() && !mob.isVehicle() && !mob.helpless(); }
    private void starts(LivingEntity with, boolean runs) {
        rouse();
        playmate = with;
        chased = runs;
        romps = 160 + mob.getRandom().nextInt(140);
        turn = Math.atan2(mob.getZ() - with.getZ(), mob.getX() - with.getX());
        mob.play(mob.getRandom().nextBoolean() ? CourserClip.HEAD_TOSS : CourserClip.STARTLE);
        mob.playSound(CourserVoice.murmur(mob), .8F, mob.getVoicePitch() * 1.05F);
    }
    /** After one another, round and round: with another of the young they take turns at it; what is no Courser is crept up to and run from. */
    private void romp(LivingEntity by) {
        romps--;
        if (playmate == null || !playmate.isAlive() || playmate.isRemoved() || mob.distanceToSqr(playmate) > 18 * 18 || romps == 0) {
            romps = 0;
            playmate = null;
            goal = null;
            pause = 60;
            return;
        }
        if (mob.acting() && Math.abs(mob.pace()) < .02 && romps > 20) {
            drive = Drive.idle(mob.getYRot());
            return;
        }
        double size = mob.getScale();
        if (playmate instanceof CourserEntity other && other.small()) {
            // round the one they belong to, one before and one after
            Vec3 round = by.position();
            if (chased) {
                turn += .06 / Math.max(.3, size) * .6;
                double r = by.getBbWidth() + 2.2 + size * 2.5;
                go(round.add(Math.cos(turn) * r, 0, Math.sin(turn) * r), Gait.RUN, .4);
            } else go(other.position(), Gait.RUN, .4);
            if (!chased && mob.distanceToSqr(other) < Mth.square(1.2 + size) && romps % 10 == 0) {
                // caught: now it is the other's turn
                chased = true;
                other.behaviour().chased = false;
                turn = Math.atan2(mob.getZ() - round.z, mob.getX() - round.x);
                other.play(CourserClip.HEAD_TOSS);
            }
            return;
        }
        boolean owner = playmate == by;
        if (owner) {
            // circles about the one it goes with, and a leap now and then
            turn += .05 / Math.max(.3, size) * .6;
            double r = playmate.getBbWidth() + 1.6 + size * 3;
            go(playmate.position().add(Math.cos(turn) * r, 0, Math.sin(turn) * r), Gait.RUN, .4);
            if (romps % 50 == 0) mob.leaps(HydeLocomotion.Jump.of(0, .3 * Math.sqrt(size)));
            return;
        }
        double away = mob.distanceTo(playmate);
        if (chased) {
            go(mob.position().add(mob.position().subtract(playmate.position()).multiply(1, 0, 1).normalize().scale(5)), Gait.RUN, .5);
            if (away > 6) chased = false;
        } else if (away > 1.2 + size * 2) go(playmate.position(), Gait.WALK, .5 + size * 2);
        else {
            face(playmate.position());
            if (!mob.acting()) {
                if (goal == null) {
                    goal = playmate.position();
                    mob.play(CourserClip.NUZZLE);
                } else {
                    goal = null;
                    chased = true;
                    mob.play(CourserClip.STARTLE);
                    mob.playSound(CourserVoice.murmur(mob), .8F, mob.getVoicePitch() * 1.05F);
                }
            }
        }
    }

    // ---- a tamed one

    /** Nobody wants anything of it, and it is not on its way anywhere. */
    boolean spare() {
        return !mob.isVehicle() && !mob.helpless() && state == State.EASY && target == null && called == 0 && returns == 0 && romps == 0 && !trailing && !homing() && !fright.scared()
                && !mob.effort().tired() && mob.mood() != CourserMood.WAIT && !(order == Order.GUARD && mob.guardsHome());
    }
    /** It is back from something it did with another, and stays lying if it lay there. */
    void leftOff(boolean lies) {
        goal = null;
        pause = lies ? 400 + mob.getRandom().nextInt(600) : 80;
        mob.mood(lies ? CourserMood.SIT : CourserMood.STAND);
        returns = order == Order.STAY && post != null && !mob.position().closerThan(Vec3.atBottomCenterOf(post), 3) ? 600 : 0;
    }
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
        pause = 60;
    }
    void fell() {
        forgetTarget();
        state = State.EASY;
        answered();
        fright.over();
        escape.stop();
        drive = null;
    }
    boolean roamsWithOwner() { return roaming.with(); }
    void homeward() { roaming.sendHome(); }
    boolean homing() { return roaming.homing(); }
    private void up() {
        together.stop();
        returns = 0;
        trailing = false;
        rouse();
    }
    private boolean comes(LivingEntity owner) {
        double away = owner == null || owner.level() != mob.level() ? 0 : mob.distanceTo(owner);
        if (away < 4.5 || stalled > 300 || !owner.onGround() && Math.hypot(owner.getX() - mob.getX(), owner.getZ() - mob.getZ()) < 5) {
            answered();
            greets(owner);
            return false;
        }
        if (away < nearest - 1) {
            nearest = away;
            stalled = 0;
        } else if (++stalled == 100 && owner instanceof Player player && WyvernCalls.closer(mob, player)) nearest = mob.distanceTo(owner);
        go(owner.position(), away > 40 ? Gait.SPRINT : away > 14 ? Gait.RUN : Gait.TROT, 3.5);
        return true;
    }
    private void greets(LivingEntity owner) {
        if (owner == null || mob.acting() || mob.distanceToSqr(owner) > 10 * 10) return;
        face(owner.position());
        mob.play(CourserClip.GREET);
        mob.playSound(CourserVoice.murmur(mob), 1.1F, mob.getVoicePitch());
    }
    /** It knows its owner again when they have been away. */
    private void meets(LivingEntity owner) {
        long now = mob.level().getGameTime();
        boolean by = owner != null && owner.level() == mob.level() && owner.distanceToSqr(mob) < 9 * 9;
        if (!by) {
            if (owner == null || owner.level() != mob.level() || owner.distanceToSqr(mob) > 24 * 24) apart = apart < 0 ? now : apart;
        } else {
            if (apart >= 0 && now - apart > 1200 && !mob.mood().lying() && state == State.EASY) greets(owner);
            apart = -1;
        }
    }

    private void companion() {
        LivingEntity master = mob.getOwner();
        if (escape.after() != null) {
            rouse();
            calms();
            go(escape.after().position(), Gait.SPRINT, 1);
            return;
        }
        if (called > 0 && comes(master)) return;
        if (fright.scared()) {
            cowers(master);
            return;
        }
        if (mob.tickCount % 20 == 0) meets(master);
        CourserEntity head = packLeader();
        LivingEntity owner = head != null ? head : master;
        if (state == State.FIGHT) {
            if (target == null || mob.distanceToSqr(target) > 40 * 40 || ++lost > 300 || owner != null && mob.goesAlong() && mob.distanceToSqr(owner) > 48 * 48) calms();
            else {
                fight();
                return;
            }
        }
        if (mob.rideable() && mob.tickCount % 10 == 0) minds(owner, master);
        if (state == State.FIGHT) return;
        if (together.on()) {
            if (!together.leads() && !together.waitsLying()) mob.mood(CourserMood.STAND);
            goal = null;
            return;
        }
        if (Breeding.settled(mob) && (mob.tickCount + mob.getId()) % 40 == 0 && !mob.company.due().isEmpty()) {
            up();
            mob.bears();
            return;
        }
        switch (order == Order.GUARD && !mob.guardsHome() ? Order.FOLLOW : order) {
            case STAY -> { if (!comesBack()) rests(master, true); }
            case FOLLOW -> {
                if (owner == null || owner.level() != mob.level()) rests(owner, false);
                else follows(owner, head, master);
            }
            case GUARD -> {
                post = mob.home().pos();
                Vec3 at = Vec3.atBottomCenterOf(post);
                if (Math.hypot(at.x - mob.getX(), at.z - mob.getZ()) > 12) {
                    up();
                    go(at, Gait.TROT, 5);
                } else ambles(at, 9, false);
            }
            case WANDER -> wanders();
        }
    }
    /** It stands by its owner once it trusts them, and joins their fights once it is loyal. */
    private void minds(LivingEntity owner, LivingEntity master) {
        if (owner == null) return;
        LivingEntity threat = owner.getLastHurtByMob();
        if (order != Order.STAY && trust().ordinal() >= Friendship.FRIENDS.ordinal() && threat != null && owner.tickCount - owner.getLastHurtByMobTimestamp() < 100 && hostile(threat)) attack(threat);
        LivingEntity quarry = owner.getLastHurtMob();
        if (state != State.FIGHT && order == Order.FOLLOW && trust().ordinal() >= Friendship.LOYAL.ordinal() && quarry != null && owner.tickCount - owner.getLastHurtMobTimestamp() < 100 && hostile(quarry)) attack(quarry);
        Mob foe = state == State.FIGHT || order != Order.GUARD ? null : Party.threat(mob, master, this::hostile);
        if (foe == null && state != State.FIGHT) foe = mob.company.grudge(this::hostile);
        if (foe == null && state != State.FIGHT && order == Order.GUARD) foe = Party.prowler(mob, this::hostile);
        if (foe != null) attack(foe);
    }
    /** A young one that was struck runs to its owner, and stands behind them. */
    private void cowers(LivingEntity owner) {
        if (mob.mood() != CourserMood.STAND) mob.mood(CourserMood.STAND);
        romps = 0;
        if (fright.sees(owner)) go(fright.refuge(owner), Gait.RUN, 1);
        else {
            Vec3 off = mob.position().subtract(fright.from().position()).multiply(1, 0, 1);
            if (goal == null || mob.tickCount % 20 == 0) goal = mob.position().add(off.lengthSqr() < .01 ? new Vec3(14, 0, 0) : off.normalize().scale(14));
            go(goal, Gait.RUN, 1);
        }
    }
    private boolean comesBack() {
        if (returns == 0 || --returns == 0 || mob.position().closerThan(Vec3.atBottomCenterOf(post), 2)) {
            returns = 0;
            return false;
        }
        go(Vec3.atBottomCenterOf(post), Gait.WALK, 1.2);
        return true;
    }
    private void wanders() {
        if (post == null) post = mob.blockPosition();
        Vec3 about = roaming.about();
        if (about != null && roaming.returns(about)) {
            up();
            post = mob.blockPosition();
            go(about, roaming.beyond(about) > 16 ? Gait.RUN : Gait.TROT, 4);
            return;
        }
        if (mob.small()) {
            LivingEntity by = mob.company.parent(24);
            if (by == null && roaming.with()) by = mob.getOwner();
            if (by != null && by.level() == mob.level() && by.distanceToSqr(mob) < 32 * 32) {
                young(by);
                return;
            }
        }
        if (goal == null && pause == 1 && mob.getRandom().nextInt(3) == 0) {
            Vec3 grave = mob.getRandom().nextInt(3) == 0 ? mob.company.grave() : null;
            if (grave != null && mob.position().closerThan(grave, 24)) post = BlockPos.containing(grave); // to where one of them died
            else if (about != null) post = BlockPos.containing(roaming.spot(about, 10));
        }
        Vec3 at = Vec3.atBottomCenterOf(post);
        if (Math.hypot(at.x - mob.getX(), at.z - mob.getZ()) > 16) {
            mob.mood(CourserMood.STAND);
            go(at, Gait.WALK, 4);
            if (lostWay) post = mob.blockPosition();
        } else ambles(at, 9, !day(mob.level()));
    }

    /** Its own place among those that follow the same one, the first being 0. */
    private int place(LivingEntity anchor) {
        if (placed != anchor || (mob.tickCount + mob.getId()) % 10 == 0) {
            placed = anchor;
            place = counts(anchor);
        }
        return place;
    }
    private LivingEntity placed;
    private int place;
    private int counts(LivingEntity anchor) {
        int place = 0;
        for (CourserEntity other : mob.level().getEntitiesOfClass(CourserEntity.class, anchor.getBoundingBox().inflate(48), one -> one != mob && one.isAlive() && one.owned() && !one.isVehicle() && one != anchor
                && java.util.Objects.equals(mob.getOwnerUUID(), one.getOwnerUUID()))) if (other.goesAlong() && other.getUUID().compareTo(mob.getUUID()) < 0) place++;
        return place;
    }
    private void follows(LivingEntity anchor, CourserEntity head, LivingEntity master) {
        int place = place(anchor);
        Vec3 to = anchor.position();
        double room = 4.5 + 2.6 * place;
        if (head != null) {
            // two by two behind the one that is ridden
            to = head.local(-4.5 * (place / 2 + 1), place % 2 == 0 ? 2.4 : -2.4);
            room = 2.5;
        }
        double gap = Math.hypot(to.x - mob.getX(), to.z - mob.getZ()), speed = anchor.getRootVehicle() instanceof CreatureMount mount ? mount.groundSpeed() : anchor.getRootVehicle().getDeltaMovement().horizontalDistance();
        if (gap > room + (mob.mood().lying() ? 10 : 3)) trailing = true;
        else if (gap < room && speed < .12) trailing = false;
        if (!trailing) {
            stuckFrom = null;
            if (mob.small() && master != null && master.level() == mob.level() && speed < .05) young(master);
            else rests(master, false);
            return;
        }
        if (mob.mood() != CourserMood.STAND) rouse();
        double wanted = speed + (gap - room) * .035;
        var own = mob.tuning();
        go(to, wanted > own.run() * 1.02 ? Gait.SPRINT : wanted > own.trot() * 1.05 ? Gait.RUN : wanted > own.walk() * 1.6 ? Gait.TROT : Gait.WALK, room * .7);
        // caught on something for good, it is brought up behind its owner, as one that was called is
        if (mob.tickCount % 60 == 0) {
            if (stuckFrom != null && gap > 14 && mob.position().closerThan(stuckFrom, 3) && master instanceof Player owner) WyvernCalls.closer(mob, owner);
            stuckFrom = mob.position();
        }
    }
    /** Staying where it is: told to, it does not stir from there, and after a while it lies down. */
    private void rests(LivingEntity owner, boolean told) {
        if (kneels(owner)) return;
        if (pause > 0 || told) {
            drive = Drive.idle(mob.getYRot());
            if (pause > 0) pause--;
            if (mob.mood() == CourserMood.GRAZE && pause % 80 == 0 && vitals.hunger() < 95) vitals.feed(2);
            if (pause > 0) return;
            if (!mob.onGround() || mob.isInWater()) return;
        }
        var random = mob.getRandom();
        boolean night = !day(mob.level());
        if (mob.mood().lying()) {
            if (night && random.nextInt(2) == 0) mob.mood(CourserMood.SLEEP);
            else if (!night && mob.mood() == CourserMood.SLEEP) mob.mood(CourserMood.SIT);
            else if (random.nextInt(night ? 6 : 3) == 0) mob.mood(CourserMood.STAND);
        } else {
            int roll = random.nextInt(10);
            mob.mood(roll < (night ? 8 : 3) ? CourserMood.SIT : roll < 7 && grass(mob.getOnPos()) ? CourserMood.GRAZE : CourserMood.STAND);
            // close to them, once they are friends, it pushes its nose at them
            if (mob.mood() == CourserMood.STAND && owner != null && owner.level() == mob.level() && owner.distanceToSqr(mob) < 16 && trust().ordinal() >= Friendship.FRIENDS.ordinal() && random.nextInt(3) == 0) {
                face(owner.position());
                mob.play(CourserClip.NUZZLE);
            }
        }
        pause = 160 + random.nextInt(360);
    }
    /** It goes down for whoever is about to get on: she does so for anybody who is hers, he once they are friends. */
    private boolean kneels(LivingEntity owner) {
        boolean waits = mob.mood() == CourserMood.WAIT;
        if (!waits && mob.tickCount % 5 != 0) return false;
        boolean wants = owner instanceof Player player && mob.rideable() && mob.hasSaddle() && !mob.acting() && player.level() == mob.level() && !player.isPassenger() && player.onGround() && !player.isCrouching()
                && player.getMainHandItem().isEmpty() && player.distanceToSqr(mob) < Mth.square(waits ? 4.5 : 3.2) && player.getDeltaMovement().horizontalDistance() < .12
                && (mob.female() || trust().ordinal() >= Friendship.FRIENDS.ordinal())
                && player.getLookAngle().dot(mob.position().add(0, 1.3, 0).subtract(player.getEyePosition()).normalize()) > .75;
        if (wants) {
            if (!waits && Math.abs(mob.pace()) > .01) return false;
            mob.mood(CourserMood.WAIT);
            drive = Drive.idle(mob.getYRot());
            return true;
        }
        if (waits) mob.mood(CourserMood.STAND);
        return false;
    }

    // ---- its owner's hand: orders, care and the bond

    /** Whether it holds still for that one to give it something. */
    boolean lets(Player player) { return !mob.isVehicle() && !mob.helpless() && state != State.FIGHT && flees == 0 && !(player.isSprinting() && mob.trust().of(player.getUUID()) < CourserTrust.NEAR); }
    void fed(Player by) {
        calms();
        rouse();
        pause = 80;
        face(by.position());
    }
    /** A hand on its neck. */
    void petted(Player by) {
        if (petted > 0 || mob.acting() || Math.abs(mob.pace()) > .05) return;
        petted = 200;
        if (mob.mood() == CourserMood.SLEEP) mob.mood(CourserMood.SIT);
        if (!mob.mood().lying()) {
            mob.mood(CourserMood.STAND);
            mob.play(CourserClip.PET);
        }
        mob.playSound(CourserVoice.murmur(mob), 1, mob.getVoicePitch());
        if (mob.level() instanceof ServerLevel level) level.sendParticles(net.minecraft.core.particles.ParticleTypes.HEART, mob.getX(), mob.getY() + mob.getBbHeight() + .4, mob.getZ(), 1, .3, .1, .3, 0);
        mob.felt(Scale.COMPANIONSHIP, .15);
    }

    public boolean inPack() { return inPack; }
    void takeLead() { leader = null; }
    void packCommand(Order next, CourserEntity head) {
        if (!next.available(trust())) return;
        obey(next);
        inPack = true;
        leader = head.getUUID();
    }
    /** The one it keeps to, while that one is alive, loaded here and its owner's too. */
    public CourserEntity packLeader() {
        return inPack && leader != null && mob.level() instanceof ServerLevel world && world.getEntity(leader) instanceof CourserEntity head && head != mob && head.isAlive() && head.owned()
                && bond.owner() != null && bond.owner().equals(head.getOwnerUUID()) ? head : null;
    }
    void command(Order next, Player by) {
        if (!next.available(trust())) {
            CallKind.tellOrder(by, null, mob);
            return;
        }
        if (next != order) leavePack();
        obey(next);
        CallKind.tellOrder(by, next, mob);
    }
    void obey(Order next) {
        order = next;
        called = 0;
        roaming.stop();
        post = mob.blockPosition();
        up();
        if (state != State.FIGHT || next == Order.STAY || next == Order.FOLLOW) forgetTarget();
    }
    void leavePack() {
        inPack = false;
        leader = null;
    }
    /** {@code mend}: the share of full health a Prime Cut pays out instead of the ordinary healing (see MealMend). */
    boolean care(int food, float mend) {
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
    boolean eats(int food, float mend) {
        boolean hurt = mob.getHealth() < mob.getMaxHealth();
        if (food <= 0 || vitals.full() && !hurt) return false;
        if (!vitals.full()) vitals.feed(food);
        if (hurt && mend > 0) mob.mend(mend);
        else if (hurt) mob.heal(food * .6F);
        return true;
    }
    private void share(CreatureBond.Experience experience) { mob.lives(experience, 1); }
    /** Blocks covered under a rider: enough of them is a journey made together. */
    void travelled(double blocks) {
        travelled += blocks;
        if (travelled < 400) return;
        travelled = 0;
        share(CreatureBond.Experience.EXPLORE);
        mob.felt(Scale.CURIOSITY, .1);
        mob.felt(Scale.COMPANIONSHIP, .06);
    }
    void tamed() {
        herd.leave();
        calms();
        flees = 0;
        feared = null;
        order = Order.STAY;
        post = mob.blockPosition();
        rouse();
    }

    void save(CompoundTag tag) {
        tag.putString("CourserOrder", order.name());
        roaming.save(tag);
        herd.save(tag);
        tag.putBoolean("CourserInPack", inPack);
        if (leader != null) tag.putUUID("CourserLeader", leader);
        if (post != null) tag.put("CourserPost", NbtUtils.writeBlockPos(post));
    }
    void load(CompoundTag tag) {
        try { order = Order.valueOf(tag.getString("CourserOrder")); } catch (IllegalArgumentException e) { order = Order.STAY; }
        roaming.load(tag);
        herd.load(tag);
        inPack = tag.getBoolean("CourserInPack");
        leader = tag.hasUUID("CourserLeader") ? tag.getUUID("CourserLeader") : null;
        post = NbtUtils.readBlockPos(tag, "CourserPost").orElse(null);
        target = null;
        state = State.EASY;
    }
    public static Order order(int choice) { return choice < 0 || choice >= Order.values().length ? null : Order.values()[choice]; }
}
