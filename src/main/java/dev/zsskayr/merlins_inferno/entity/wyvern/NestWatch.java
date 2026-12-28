package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernOnFoot.Step;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.NestPlans;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestPlan;
import dev.zsskayr.merlins_inferno.nest.StrayEgg;
import com.mojang.logging.LogUtils;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;

/** The life of a wild one in the nest it was born to: it lies in its bed, flies its share of the watch, warns off whoever comes near, goes for those who will not hear, and brings home what its bed lives on and what was taken from it. */
final class NestWatch {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final double WALK = WyvernTuning.WALK;
    /** Blocks from its place in the bed at which it is there, and those it goes back over on its feet. */
    private static final double LIES = 5, WALKS = 24;
    /** Whoever is this near and no higher or lower than that is fought on foot; and from this far off it has them for a target. */
    private static final double FOOT = 30, LEVEL = 8, TARGETS = 60;
    /** Shares of its breath: with less it does not go up for its watch, and with less it comes home before the end of it. */
    private static final double FRESH = .4, TIRED = .15;
    /** Blocks beside another at which it flies while one takes over from the other. */
    private static final double ASIDE = 13;
    /** Blocks from a thief at which it may come down on them. */
    private static final double STRIKES = 70;
    /** Ticks between two warnings. */
    private static final int WARNS = 150, LOOKS = 50;
    /** Ticks without getting on after which it gives up a way through the nest, and those until it tries again. */
    private static final int STUCK = 70, AGAIN = 100;

    private final WyvernEntity mob;
    private NestFamily family;
    private int bed;
    private CompletableFuture<NestPlan> asked;
    /** Its home when it last asked for the plan of the nest there. */
    private BlockPos about;
    private LivingEntity foe;
    private WyvernWings.Thread thread;
    /** It goes through the nest on its way to a bed, and not out of there; and it is over that bed. */
    private boolean inward, settles;
    private int blocked, walked, idle, turned, warned, looked, eaten;
    private final NestSwoop swoop;
    private final NestErrand errand;
    /** Those it cannot get at, and until when it lets them be. */
    private final Map<UUID, Long> refused = new HashMap<>();
    /** An egg it had in its jaws when its land was put away. */
    private StrayEgg kept;

    /** It has grown up and is to leave as soon as it is out in the open; and it has left, and which way it goes. */
    private boolean departs, gone;
    private double away;
    private int since;
    /** When it was last at home, in the world's ticks. */
    private long athome = -1;
    /** Where one of the young is going, how long it stays where it is, and whether it runs there. */
    private Vec3 goal;
    private int pause, lost;
    private boolean romps, naps;

    NestWatch(WyvernEntity mob) {
        this.mob = mob;
        swoop = new NestSwoop(mob);
        errand = new NestErrand(mob, this);
    }
    NestSwoop swoop() { return swoop; }
    NestErrand errand() { return errand; }
    LivingEntity foe() { return foe; }
    boolean carries(Quarry one) { return errand.carries(one); }
    void refuses(UUID one) { refused.put(one, mob.level().getGameTime() + 2400); }
    boolean lets(UUID one) { return refused.getOrDefault(one, 0L) > mob.level().getGameTime(); }
    /** Its breath is not for one who has an egg of theirs in their arms. */
    boolean spares(LivingEntity one) { return family != null && one != null && family.carries(one); }
    /** What throws it down on something just now, or null. */
    WyvernStoop stoops() { return swoop.now() ? swoop : null; }
    /** It comes down on somebody, and not on what it means to carry home. */
    boolean swoops() { return foe != null && !errand.on() && mob.flying() && mob.behaviour().target() == null; }
    /** Its jaws close: true when that was for what it is to bring. */
    boolean takes(Vec3 jaws, double near) {
        if (swoops() && family.chase(foe) != null) family.chase(foe).done(family.time());
        return errand.takes(jaws, near);
    }
    void dies() {
        errand.lets();
        if (family != null) family.loses(mob);
        if (mob.level() instanceof ServerLevel level) dev.zsskayr.merlins_inferno.entity.creature.ties.Lineage.of(level.getServer()).died(mob.getUUID(), level.getServer().overworld().getDayTime() / WyvernAge.DAY);
        forget();
    }
    void save(CompoundTag tag) {
        errand.save(tag);
        if (kept != null) tag.put("WyvernEgg", kept.save());
        if (gone) tag.putDouble("WyvernGone", away);
        if (athome >= 0) tag.putLong("WyvernAtHome", athome);
    }
    void load(CompoundTag tag) {
        kept = tag.contains("WyvernEgg") ? StrayEgg.load(tag.getCompound("WyvernEgg")) : null;
        gone = tag.contains("WyvernGone");
        away = tag.getDouble("WyvernGone");
        athome = tag.contains("WyvernAtHome") ? tag.getLong("WyvernAtHome") : -1;
    }

    /** Whether it lives in a wild nest whose plan is known. */
    boolean on() { return (family != null || gone) && !mob.owned() && !mob.ridden(); }
    /** The same, or that is still to be found out. */
    boolean waits() { return asked != null; }
    /** It takes off from between walls. */
    boolean leavesNest() { return on() && !gone && covered(); }

    void tick() {
        swoop.tick();
        if (kept != null && mob.level() instanceof ServerLevel level && FlightRoom.there(level, kept.from)) {
            kept.setsDown(level);
            kept = null;
        }
        if (gone) {
            goesOn();
            return;
        }
        if (family != null && (mob.owned() || mob.home() == null)) family.loses(mob);
        if (mob.owned() || mob.home() == null || !(mob.level() instanceof ServerLevel level) || mob.home().dimension() != level.dimension()) {
            forget();
            about = null;
            return;
        }
        BlockPos home = mob.home().pos();
        if (!home.equals(about)) {
            forget();
            about = home;
            asked = NestPlans.about(level, home).exceptionally(error -> {
                LOGGER.error("No plan of the wild nest at {}", home, error);
                return null;
            });
        }
        if (asked != null && asked.isDone()) {
            NestPlan plan = asked.join();
            asked = null;
            if (plan != null && !plan.homes.isEmpty()) {
                var there = NestFamily.of(level, plan);
                Vec3 at = Vec3.atBottomCenterOf(home);
                bed = there.bed(at);
                if (there.off(at, bed) < 8) {
                    family = there;
                    if (athome >= 0) mob.growsOn(level.getGameTime() - athome);
                    family.joins(mob, bed);
                }
            }
        }
        if (family == null) return;
        athome = level.getGameTime();
        family.tick();
        LivingEntity now = family.foe(mob);
        var behaviour = mob.behaviour();
        if (now == null && foe != null && behaviour.target() == foe) behaviour.leavesFight();
        foe = now;
        if (foe != null && errand.on()) errand.lets(); // that comes first
        errand.tick();
        if (foe != null && family.chase(foe) != null && mob.flying() && !under(foe.position())) { // a thief is not fought where they stand, but hunted
            if (behaviour.target() == foe) behaviour.forgetTarget();
        } else if (foe != null && behaviour.target() != foe && mob.distanceTo(foe) < TARGETS) behaviour.defends(foe);
        if (mob.flying() && mob.tickCount % 10 == 0 && level.players().stream().anyMatch(player -> player.distanceToSqr(mob) < Roaming.SEEN * Roaming.SEEN)) WyvernCalls.light(mob);
        LivingEntity one = family.eyes(mob);
        if (one != null) says(one);
    }
    private void forget() {
        if (errand.on()) errand.lets();
        if (family != null) family.leaves(mob);
        family = null;
        asked = null;
        foe = null;
        thread = null;
        settles = departs = false;
        goal = null;
    }
    void hurt(LivingEntity by) { if (family != null) family.hurt(by); }
    void landed() {
        thread = null;
        settles = false;
        walked = idle = turned = 0;
    }

    /** What it lets a stranger know. */
    private void says(LivingEntity one) {
        if (mob.tickCount - looked > LOOKS || mob.tickCount < looked) {
            looked = mob.tickCount;
            family.look(mob, one);
        }
        if (foe != null || mob.tickCount - warned < WARNS && mob.tickCount >= warned || !family.warned(one)) return;
        boolean told = mob.flying() ? thread == null && mob.distanceTo(one) < 60 && mob.flight().gestures(mob.flight().mind.pick("air_roar"))
                : family.speaks(mob, one) && Math.abs(Vec.wrap(mob.ground().bearing(one.position()) - mob.ground().yaw)) < .6 && mob.ground().act("roar");
        if (told) warned = mob.tickCount;
    }

    // ---- what it brings home

    /** The floor of its bed is under its feet, or as good as; near what lies in it. */
    boolean beside(Vec3 to) { return Roaming.apart(mob.position(), to) < Math.max(WALKS, family.plan.homes.get(family.bed(to)).wide() * 2) && Math.abs(to.y - mob.getY()) < 5; }
    /** Where in its bed the food goes: before her, and off the eggs. */
    Vec3 table() { return family.table(bed, mob); }
    void serves(Quarry one) { family.serves(bed, one); }
    private Step eats(Quarry food) {
        WyvernOnFoot ground = mob.ground();
        double yaw = ground.bearing(food.position()), far = Roaming.apart(mob.position(), food.position());
        idle = 0;
        if (ground.in("eat")) {
            if (++eaten % 28 == 0 && mob.rideable()) food.bitten(); // what the young take of it is little
            return Step.stand(ground.yaw);
        }
        if (far > 4.6 * mob.getScale() + (mob.rideable() ? 0 : food.getBbWidth() / 2) && ++walked < 200) return mob.goes(food.position(), WALK);
        if (Math.abs(Vec.wrap(yaw - ground.yaw)) > .35) return Step.face(yaw);
        if (ground.act("eat")) eaten = 0;
        return Step.stand(ground.yaw);
    }

    private NestPlan.Home home() { return family.plan.homes.get(bed); }
    private double[] lies() { return family.clan.young(mob) ? family.spot(mob, bed) : mob.female() ? home().hers() : home().his(); }
    /** Whether it is its turn in the air. */
    private boolean up() {
        if (departs) return true;
        int turn = family.turn(mob), all = family.watchers();
        double share = mob.flight().sim.stamina / mob.flight().sim.capacity;
        if (turn < 0 || share < (mob.flying() ? TIRED : FRESH)) return false;
        return family.plan.up(all, turn, family.time()) && (mob.flying() || family.plan.up(all, turn, family.time() + 10));
    }

    // ---- on its feet

    /** Null for what it does as any other. */
    Step step() {
        double yaw = mob.ground().yaw;
        if (gone) return mob.behaviour().target() == null && mob.canTakeWing() ? new Step(yaw, 0, false, true, false, false, false) : null;
        if (!mob.rideable()) return mob.behaviour().target() != null ? null : grows();
        if (foe != null) {
            boolean near = mob.distanceTo(foe) < FOOT && Math.abs(foe.getY() - mob.getY()) < LEVEL, heels = family.chase(foe) == null || family.part(mob, foe) == NestChase.Part.HEELS;
            near &= heels || !mob.canTakeWing();
            // through the halls it comes on its feet
            if (near) walked = 0;
            else if (mob.canTakeWing() && !(heels && covered() && under(foe.position()) && mob.distanceTo(foe) < TARGETS && ++walked < 300)) return leave();
            return mob.behaviour().target() != null ? null : Step.face(mob.ground().bearing(foe.position()));
        }
        if (mob.behaviour().target() != null) return null;
        if (errand.on()) {
            Step goes = errand.step();
            return goes != null ? goes : leave();
        }
        if (up() && mob.canTakeWing()) return leave();
        Quarry food = family.eyes(mob) == null ? family.food(bed, mob) : null;
        if (food != null && family.off(mob.position(), bed) < WALKS) return eats(food);
        double[] lies = lies();
        double off = Math.hypot(lies[0] - mob.getX(), lies[2] - mob.getZ()), up = Math.abs(lies[1] - mob.getY());
        if (off > LIES || up > 4) {
            idle = 0;
            if (off < WALKS && up < 5 && ++walked < 300) return mob.goes(new Vec3(lies[0], lies[1], lies[2]), WALK);
            if (mob.canTakeWing()) return leave();
            return Step.stand(yaw);
        }
        walked = 0;
        LivingEntity one = family.eyes(mob);
        if (one != null) {
            idle = 0;
            return Step.face(mob.ground().bearing(one.position()));
        }
        if (mob.getRandom().nextInt(2400) == 0) idle = 0; // up, about, and down again
        idle++;
        if (idle < 60 && Math.abs(Vec.wrap(home().yaw() - yaw)) > .4) return Step.face(home().yaw());
        return idle < 200 ? Step.stand(yaw) : Step.rest(yaw, idle > 600 && mob.level().isNight());
    }
    /** Off its feet, and out of its bed the way it looks. */
    private Step leave() {
        double yaw = mob.ground().yaw;
        if (family.off(mob.position(), bed) < home().wide() && Math.abs(Vec.wrap(home().yaw() - yaw)) > .35 && ++turned < 60) return Step.face(home().yaw());
        return new Step(yaw, 0, false, true, false, false, false);
    }

    // ---- the young

    /** Blocks past the rim at which one of them is out of its bed, and from which nobody sees it put back. */
    private static final double OUT = 5, UNSEEN = 32;
    /** Its days in the nest: it plays between its parents, eats with them, sleeps when it is dark, and keeps behind them from whoever they warn off. */
    private Step grows() {
        double yaw = mob.ground().yaw;
        NestPlan.Home home = home();
        Vec3 middle = new Vec3(home.middle()[0], home.middle()[1], home.middle()[2]);
        if (Roaming.apart(mob.position(), middle) > home.wide() + OUT || Math.abs(middle.y - mob.getY()) > 4.5) return fellOut(middle);
        lost = 0;
        LivingEntity one = family.eyes(mob);
        if (one != null) {
            goal = null;
            WyvernEntity by = family.warned(one) ? family.parent(bed) : null;
            if (by == null) return Step.face(mob.ground().bearing(one.position()));
            Vec3 off = by.position().subtract(one.position()).multiply(1, 0, 1).normalize().scale(by.getBbWidth() * .5 + 1.5), to = by.position().add(off);
            if (Roaming.apart(to, middle) > home.wide() || !mob.stands(to.x, to.z, mob.getY())) to = by.position();
            return Roaming.apart(mob.position(), to) > 1.5 ? mob.goes(to, WyvernTuning.RUN) : Step.face(mob.ground().bearing(one.position()));
        }
        Quarry food = family.shares(bed);
        if (food != null && beside(food.position())) return eats(food);
        boolean night = mob.level().isNight();
        if (night || goal == null && naps && pause > 0) {
            double[] spot = family.spot(mob, bed);
            goal = null;
            if (pause > 0) pause--;
            if (Math.hypot(spot[0] - mob.getX(), spot[2] - mob.getZ()) > 1.5 && ++walked < 200) return mob.goes(new Vec3(spot[0], spot[1], spot[2]), WALK);
            return Step.rest(yaw, night);
        }
        walked = 0;
        if (goal == null) {
            if (--pause > 0) return Step.stand(yaw);
            var random = mob.getRandom();
            for (int i = 0; i < 6 && goal == null; i++) {
                double a = random.nextDouble() * Vec.TAU, r = Math.sqrt(random.nextDouble()) * home.wide() * .8;
                Vec3 to = middle.add(Math.cos(a) * r, 0, Math.sin(a) * r);
                if (mob.stands(to.x, to.z, mob.getY()) && Math.abs(mob.floorUnder(to.x, to.z) - middle.y) < 2) goal = to;
            }
            romps = random.nextInt(5) < 3;
            idle = 0;
            if (goal == null) pause = 100;
            return Step.stand(yaw);
        }
        if (Roaming.apart(mob.position(), goal) < 1 || ++idle > 160) {
            goal = null;
            pause = 80 + mob.getRandom().nextInt(400);
            naps = pause > 320;
            return Step.stand(yaw);
        }
        return mob.goes(goal, romps ? WyvernTuning.RUN : WALK);
    }
    /** It is out of its bed: back if its legs take it there, and else it cries until nobody looks, and one of them has it back. */
    private Step fellOut(Vec3 middle) {
        goal = null;
        lost++;
        if (lost % 160 == 80) mob.voice().say(WyvernVoice.CALL);
        if (lost > 400 && lost % 40 == 0 && mob.level().getNearestPlayer(mob.getX(), mob.getY(), mob.getZ(), UNSEEN, false) == null) {
            double[] spot = family.spot(mob, bed);
            mob.moveTo(spot[0], spot[1] + .1, spot[2], mob.getYRot(), 0);
            lost = 0;
        }
        return Math.abs(middle.y - mob.getY()) < 7 && lost < 1200 ? mob.goes(middle, WyvernTuning.RUN) : Step.stand(mob.ground().yaw);
    }

    // ---- those that have no nest

    /** Blocks it looks ahead, those from the nearest player at which it is out of everybody's sight, and ticks it is seen to go for at least. */
    private static final double AHEAD = 260, GONE = 150;
    private static final int GOES = 400;
    boolean departs() { return departs || gone; }
    /** There is no place for it here: it leaves when it can. */
    void sends() { departs = true; }
    /** Off that way, and on. */
    void wanders(double yaw) {
        gone = true;
        departs = false;
        away = yaw;
        since = 0;
    }
    private void setsOff() {
        double yaw = Math.atan2(plan().site.x() - mob.getX(), plan().site.z() - mob.getZ());
        WyvernEntity by = family.parent(bed);
        mob.voice().roars();
        if (by != null) by.voice().say(WyvernVoice.CALL);
        family.loses(mob);
        forget();
        mob.leavesHome();
        about = null;
        athome = -1;
        wanders(yaw);
        goesOn();
    }
    private NestPlan plan() { return family.plan; }
    /** Over the land, and out of the world once nobody can see it any more. */
    private void goesOn() {
        if (mob.owned() || mob.home() != null) {
            gone = false;
            return;
        }
        since++;
        double[] ahead = Vec.heading(away, 0);
        if (since % 10 == 0 && mob.flying() && mob.level().players().stream().anyMatch(player -> player.distanceToSqr(mob) < Roaming.SEEN * Roaming.SEEN)) WyvernCalls.light(mob);
        if (since % 100 == 1) mob.behaviour().bound(mob.position().add(ahead[0] * AHEAD, 0, ahead[2] * AHEAD), 400);
        if (since < GOES || since % 20 != 0 || !(mob.level() instanceof ServerLevel level) || mob.hasCustomName()
                || level.players().stream().anyMatch(player -> player.distanceToSqr(mob) < GONE * GONE)) return;
        Wanderers.of(level.getServer()).keeps(mob);
        mob.discard();
    }
    /** Those whose land this is have shown it that. One of the wild turns away; somebody's own lets them know that it has seen them, each in its way. */
    void warnedOff(WyvernEntity by, Vec3 middle) {
        if (by != null) mob.sign(dev.zsskayr.merlins_inferno.entity.creature.manners.Sign.LOOK, by, by.getEyePosition());
        double yaw = Vec.yawOf(Vec.of(mob.getX() - middle.x, 0, mob.getZ() - middle.z));
        if (gone) away = yaw;
        else if (!mob.owned() && mob.home() == null && mob.flying()) mob.behaviour().bound(mob.position().add(Vec.heading(yaw, 0)[0] * AHEAD, 0, Vec.heading(yaw, 0)[2] * AHEAD), 400);
        if (gone) since = 0;
        if (mob.personality().volunteers(mob.getHealth() / mob.getMaxHealth()) && mob.owned()) mob.voice().roars();
        else mob.voice().say(WyvernVoice.CALL);
    }

    // ---- on the wing

    private double top(double x, double z) {
        BlockPos at = BlockPos.containing(x, 0, z);
        return FlightRoom.there(mob.level(), at) ? mob.level().getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()) : mob.level().getMinBuildHeight();
    }
    private boolean covered() { return top(mob.getX(), mob.getZ()) > mob.getY() + mob.coreUp() + 2; }

    /** Somebody is in the halls of the nest. */
    boolean under(Vec3 one) { return top(one.x, one.z) > one.y + 6.5; }

    /** Null for what it does as any other. */
    FlightInput fly() {
        FlightSim sim = mob.flight().sim;
        swoop.off();
        if (gone || sim.stamina < 6) return null;
        NestChase chase = foe == null ? null : family.chase(foe);
        boolean brings = foe == null && errand.brings(), after = foe == null && errand.on() && !brings;
        Vec3 to = after ? errand.place() : foe != null ? foe.position() : null;
        if (chase != null && family.part(mob, foe) != NestChase.Part.HEELS) to = null; // the others wait for them without
        boolean in = brings || (to != null ? under(to) : foe == null && !up() && (family.eyes(mob) == null || sim.stamina < sim.capacity * TIRED));
        if (thread != null) {
            if (thread.over(sim)) {
                settles = thread.in;
                thread = null;
            } else if (thread.stuck > STUCK) {
                thread = null;
                blocked = mob.tickCount + AGAIN;
            } else if (inward == in) return thread.fly(sim);
            else thread = null;
        }
        boolean waits = mob.tickCount < blocked, covered = covered();
        int near = family.bed(mob.position());
        if (in) return home(sim, to != null ? family.bed(to) : brings ? family.bed(errand.place()) : bed, to == null && (!brings || family.bed(errand.place()) == bed) ? lies() : null, near, covered, waits);
        settles = false;
        var way = family.plan.homes.get(near).way();
        if (!waits && way.size() > 1 && (covered || within(sim, near))) return threads(sim, way, null);
        if (covered) return WyvernWings.climbs(sim, Vec.yawOf(sim.axes()[2]));
        if (departs && foe == null) {
            setsOff();
            return null;
        }
        if (after) {
            Vec3 there = errand.place();
            if (sim.stamina < sim.capacity * TIRED) { // another time
                errand.lets();
                return fly();
            }
            if (errand.lands() && !swoop.climbs()) return WyvernWings.settles(sim, Vec.of(there.x, there.y, there.z), mob.coreUp(), this::top);
            swoop.mark(there, errand.going(), false);
            if (swoop.now()) errand.comesDown();
            sim.most = WyvernHunt.FASTEST;
            return swoop.fly(sim, this::top);
        }
        if (chase != null) return hunts(sim, chase);
        if (foe != null) {
            if (mob.behaviour().target() != null) {
                mob.behaviour().comesDownBy(foe);
                return null;
            }
            return WyvernWings.crosses(sim, Vec.of(foe.getX(), Math.max(foe.getY(), top(foe.getX(), foe.getZ())) + 16, foe.getZ()), 20, this::top);
        }
        LivingEntity one = family.eyes(mob);
        if (one != null) {
            boolean warns = family.warned(one);
            double[] who = Vec.of(one.getX(), Math.max(one.getY(), top(one.getX(), one.getZ())), one.getZ());
            return WyvernWings.crosses(sim, WyvernWings.about(sim, who, warns ? 24 : 36, warns ? 14 : 28, family.plan.pace), family.plan.pace, this::top);
        }
        return round(sim);
    }
    /** Its part in the hunt for a thief; and when it is its turn, down on them. */
    private FlightInput hunts(FlightSim sim, NestChase chase) {
        NestChase.Part part = family.part(mob, foe);
        double now = family.time(), ground = Math.max(foe.getY(), top(foe.getX(), foe.getZ()));
        double[] who = Vec.of(foe.getX(), ground, foe.getZ());
        if (swoop.climbs()) {
            swoop.mark(foe.position(), Vec3.ZERO, true);
            return swoop.fly(sim, this::top);
        }
        boolean hides = under(foe.position());
        if (!hides && sim.stamina > sim.capacity * TIRED && mob.distanceTo(foe) < STRIKES && chase.turn(mob.getId(), family.after(foe), now)) {
            if (chase.cry()) mob.voice().roars();
            if (!chase.cries(now)) {
                swoop.mark(foe.position(), going(foe), true);
                return swoop.fly(sim, this::top);
            }
        } else if (hides) chase.leaves(mob.getId(), now);
        if (part == NestChase.Part.ROUND) return WyvernWings.crosses(sim, WyvernWings.about(sim, who, NestChase.WIDE, NestChase.HIGH, family.plan.pace), family.plan.pace, this::top);
        if (part == NestChase.Part.HEELS && !hides) return WyvernWings.crosses(sim, chase.place(part, who), 12, this::top);
        // before them; and before the way out nearest to them while they are in the halls
        double[] at = hides ? family.gate(who, chase.way()) : chase.place(part, who);
        if (mob.tickCount - warned > WARNS / 2 && Math.hypot(at[0] - sim.p[0], at[2] - sim.p[2]) < 8 && mob.flight().gestures(mob.flight().mind.pick("air_roar"))) warned = mob.tickCount;
        return WyvernWings.bars(sim, at, who, this::top);
    }
    private static Vec3 going(LivingEntity one) {
        Vec3 going = one.getRootVehicle().getKnownMovement().scale(20);
        return going.multiply(1, 0, 1);
    }
    private FlightInput round(FlightSim sim) {
        NestPlan plan = family.plan;
        int all = family.watchers(), turn = family.turn(mob);
        double time = family.time();
        double[] at = plan.at(plan.share(all, turn, time)), next = plan.at(plan.share(all, turn, time + 1));
        if (all > 1 && plan.besides(all, turn, time)) {
            double[] middle = {plan.site.x() + .5, 0, plan.site.z() + .5};
            at = aside(at, middle);
            next = aside(next, middle);
        }
        return WyvernWings.keeps(sim, at, next, plan.pace, this::top);
    }
    private static double[] aside(double[] at, double[] middle) {
        double x = at[0] - middle[0], z = at[2] - middle[2], l = Math.max(1, Math.hypot(x, z));
        return Vec.of(at[0] + x / l * ASIDE, at[1], at[2] + z / l * ASIDE);
    }
    private FlightInput threads(FlightSim sim, java.util.List<double[]> way, double[] to) {
        thread = new WyvernWings.Thread(way, to);
        inward = to != null;
        return thread.fly(sim);
    }
    /** It is over that bed still, and not up in the open yet. */
    private boolean within(FlightSim sim, int bed) {
        var home = family.plan.homes.get(bed);
        return family.off(mob.position(), bed) < home.wide() && sim.p[1] < home.way().getLast()[1] - 3;
    }
    /** To a bed, its own or that nearest to whom it goes for, and down in it. */
    private FlightInput home(FlightSim sim, int bed, double[] place, int near, boolean covered, boolean waits) {
        NestPlan.Home home = family.plan.homes.get(bed);
        double[] to = place == null ? home.middle() : place;
        if (settles) return WyvernLanding.over(sim, new WyvernLanding.Spot(to[0], to[1], to[2]), mob.coreUp(), home.yaw());
        var way = home.way();
        if (way.size() < 2) { // nothing over it
            double[] over = Vec.of(to[0], to[1] + 8, to[2]);
            settles = Vec.len(Vec.mad(over, sim.p, -1)) < 5;
            return WyvernWings.comes(sim, over, this::top);
        }
        double[] gate = way.getLast();
        if (!waits && (Vec.len(Vec.mad(gate, sim.p, -1)) < 4 || near == bed && (covered || within(sim, bed)))) return threads(sim, way, to);
        if (covered) { // out of another's first
            var out = family.plan.homes.get(near).way();
            if (waits || out.size() < 2) return WyvernWings.climbs(sim, Vec.yawOf(sim.axes()[2]));
            thread = new WyvernWings.Thread(out, null);
            inward = true; // on its way home by it
            return thread.fly(sim);
        }
        return WyvernWings.comes(sim, gate, this::top);
    }
}
