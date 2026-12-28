package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.ramp;

import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.entity.creature.ties.Breeding;
import dev.zsskayr.merlins_inferno.entity.creature.ties.Life;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEscape;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.network.MountScenePayload;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import java.util.List;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.Util;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.Shapes;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * What one does with another, of its own kind or not and whoever's, while the owners of both are about: play, sleep at its side, console it, ask for their owner too. The land about them is read and the
 * whole of it worked out before it begins; then both are walked along it, and whoever sees them is sent it to draw. Anything that
 * wants one of them for something else ends it at once, for both.
 */
public abstract class Together {
    /** Blocks at which one is asked to play, or to lie down beside another; and at which one minds whom its owner is with. */
    private static final double CALLS = 24, BESIDE = 16, MINDS = 14;
    /** Blocks from its owner at which it still plays while it goes along with them, and ticks they have to have stood still. */
    private static final double ALONG = 14;
    private static final int STILL = 100;
    /** Blocks from its owner within which it meets somebody new, and ticks it remembers that it has yet to; and that it waits before it tries that again. */
    private static final double MEETS = 16;
    private static final int NEWS = 24000, AGAIN = 600;
    /** Times without room for it after which the two only greet each other, and after which they leave it at that. */
    private static final int PLAIN = 3, ENOUGH = 6;
    /** Ticks they are given to stand still for it, that it is sent before it begins, and that they then stay as they are. */
    private static final int READY = 200, LEAD = 30, STAYS = 2400, STAYS_MORE = 3600;
    /** Least play for it to begin a game, and to join in one. */
    private static final double STARTS = 25, JOINS = 15;
    /** Ticks from one thing that a young one does with its parents to the next, and that a parent has to itself after one. */
    private static final int CARES = 9600, CARES_MORE = 7200, PATIENCE = 2400;
    /** Ticks from one time a couple, or two friends, go round the lava together to the next. */
    private static final int ROAMS = 16000;
    private static final double SEEN = 288;
    /** Where they are worked out, one at a time and out of the way of the game. */
    private static final ExecutorService WORK = Executors.newSingleThreadExecutor(does -> {
        Thread own = new Thread(does, "Mount scenes");
        own.setDaemon(true);
        own.setPriority(Thread.MIN_PRIORITY);
        return own;
    });
    private static int numbers;

    private record Written(Take take, byte[] packed) {}

    /** The one thing the two are at. */
    private static final class Act {
        final Scene scene;
        final CreatureMount[] who;
        final int number = ++numbers, stays;
        final boolean lies;
        final Vec3 owner;
        Reading survey;
        Future<Written> work;
        Written written;
        long begins;
        int waited;
        boolean told;
        final double[] strode = new double[2];

        Act(Scene scene, CreatureMount a, CreatureMount b, Vec3 owner) {
            this.scene = scene;
            this.owner = owner;
            who = new CreatureMount[]{a, b};
            lies = scene.lying() && a.together().lies();
            stays = STAYS + a.getRandom().nextInt(STAYS_MORE);
        }
        int frame() { return written == null ? -LEAD : (int) (who[0].level().getGameTime() - begins); }
        boolean on() { return frame() >= 0; }
    }

    private final CreatureMount mob;
    final Breed breed;
    /** One it has only just met. */
    private static final class New {
        final java.util.UUID who;
        final long until;
        int fails;
        New(java.util.UUID who, long until) {
            this.who = who;
            this.until = until;
        }
    }
    private final List<New> news = new java.util.ArrayList<>();
    private Act act;
    private int shoves = 1200, meets, plays = -1, sleeps, consoles, asks, courts, nests, cares = -1, roams = -1, stood;
    /** What it last did with its parents. */
    private Scene last;
    /** It is to court the one it has just become a couple with. */
    private boolean woos;
    private Vec3 spot = Vec3.ZERO;

    protected Together(CreatureMount mob, Breed breed) {
        this.mob = mob;
        this.breed = breed;
    }

    // ---- what its own kind of body has to say

    /** It has nothing else to do. */
    protected abstract boolean spare();
    /** It is up to it: hurt by nothing, and with nobody on its back. */
    protected abstract boolean fit();
    /** It has ground under its feet; or is in the lava and at home there. */
    protected boolean dry() { return true; }
    protected boolean afloat() { return false; }
    /** It is so young that it has not been out of the lava yet. */
    protected boolean tadpole() { return false; }
    /** It lies there awake; or stands there with nothing on its mind. */
    protected abstract boolean lies();
    protected abstract boolean stands();
    protected abstract boolean asleep();
    /** It does not move, and is on its feet with nothing that it has to finish first. */
    protected abstract boolean ready();
    protected boolean still() { return true; }
    /** It goes along with its owner. */
    protected abstract boolean along();
    /** How it faces, in radians. */
    protected abstract double heading();
    /** It is led on by one frame, into this move and at so many blocks a second. */
    protected abstract void led(String move, double heading, double pace);
    /** In the lava also how high over the surface its feet are, and how far its nose is up. */
    protected void floated(double over, double tilt) {}
    /** It is let go again. */
    protected abstract void released();
    /** Blocks from one footfall to the next, and that it has taken one. */
    protected abstract double footfall();
    protected abstract void steps();
    /** It calls out to its owner. */
    protected abstract void calls();
    /** What is heard or felt of it meanwhile, {@code tick} ticks into that. */
    protected void cued(Cue what, int tick) {}

    /** Grains of the ground jump, so many of them, up to so far from it on a body of scale 1. */
    protected final void dust(int grains, double far, double up) {
        if (!(mob.level() instanceof ServerLevel level)) return;
        var random = mob.getRandom();
        for (int i = 0; i < grains; i++) {
            double turn = random.nextDouble() * Math.PI * 2, out = (.35 + .65 * Math.sqrt(random.nextDouble())) * far * mob.getScale();
            BlockPos under = BlockPos.containing(mob.getX() + Math.cos(turn) * out, mob.getY() + .5, mob.getZ() + Math.sin(turn) * out);
            for (int k = 0; k < 3; k++, under = under.below()) {
                BlockState ground = level.getBlockState(under);
                var shape = ground.getCollisionShape(level, under);
                if (shape.isEmpty()) continue;
                level.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, ground), mob.getX() + Math.cos(turn) * out, under.getY() + shape.max(Direction.Axis.Y) + .05,
                        mob.getZ() + Math.sin(turn) * out, 1, .1, 0, .1, up);
                break;
            }
        }
    }

    /** It is at one of those in which two meet that have never seen each other. */
    protected final boolean meeting() { return act != null && act.scene.meets(); }

    /** Minutes from one game to the next. */
    static double every(double play) { return ramp(play, STARTS, 60, 50, 25, 85, 12); }
    private double play() { return mob.individuality().temperament().now(Scale.PLAY); }

    public boolean on() { return act != null; }
    /** It is being led through it: its feet are not its own. */
    public boolean leads() { return act != null && act.on(); }

    // ---- what begins it

    /** {@code free}: it is not at anything else. */
    public void tick(boolean free) {
        if (plays < 0) plays = (int) (every(play()) * 1200 * (.2 + .8 * mob.getRandom().nextDouble()));
        if (plays > 0) plays--;
        if (sleeps > 0) sleeps--;
        if (consoles > 0) consoles--;
        if (asks > 0) asks--;
        if (courts > 0) courts--;
        if (nests > 0) nests--;
        if (cares < 0) cares = 1200 + mob.getRandom().nextInt(CARES);
        else if (cares > 0) cares--;
        if (roams < 0) roams = mob.getRandom().nextInt(ROAMS);
        else if (roams > 0) roams--;
        if (meets > 0) meets--;
        if (shoves > 0) shoves--;
        if (act != null) {
            if (!free || !holds()) stop();
            else if (act.who[0] == mob) goesOn();
            return;
        }
        boolean wet = afloat();
        if ((mob.tickCount + mob.getId()) % 20 != 0 || !free || !able(wet) || !grown() && !small(wet)) return;
        ServerPlayer owner = mob.keeper();
        if (owner == null || owner.level() != mob.level()) return;
        stood = owner.position().distanceToSqr(spot) < 1 ? stood + 20 : 0;
        if (stood == 0) spot = owner.position();
        if (small(wet)) {
            grows(owner, wet);
            return;
        }
        if (wet) {
            swims(owner);
            return;
        }
        Order order = mob.activeOrder();
        if (woos && courts == 0 && !mob.company.mourns() && atEase(owner)) {
            CreatureMount mate = mob.company.partner(CALLS);
            if (mate != null && joins(mate, false) && !mate.company.mourns() && mate.together().atEase(mate.keeper())) {
                begin(Scene.COURT, mate, null);
                return;
            }
        }
        if (!news.isEmpty() && meets == 0 && meetsNew()) return;
        if (mob.company.mourns()) {
            if (consoles == 0 && settled(order) && rests()) begin(Scene.CONSOLE, one -> settled(one.activeOrder()) && !one.company.mourns(), BESIDE);
        } else if (sleeps == 0 && settled(order) && lies()) begin(Scene.SLEEP, one -> settled(one.activeOrder()) && !one.company.mourns(), BESIDE);
        else if (plays == 0 && play() >= STARTS && roams(owner)) begin(Scene.PLAY, one -> !one.company.mourns() && one.together().play() >= JOINS && one.together().roams(one.keeper()), CALLS);
    }
    /** It is with its parents: under a wing as it gets dark, and by day whatever comes into its head. */
    private void grows(ServerPlayer owner, boolean wet) {
        if (mob.company.mourns() || !atEase(owner)) return;
        CreatureMount parent = mob.company.parents(CALLS).stream().filter(one -> joins(one, wet) && !one.company.mourns() && one.together().atEase(one.keeper())).findFirst().orElse(null);
        if (dusk()) {
            if (nests == 0 && parent != null) parent.together().begin(wet ? Scene.BED : Scene.NEST, mob, null);
            return;
        }
        if (cares > 0) return;
        double play = play();
        Scene does = null;
        CreatureMount with = null;
        double all = 0;
        for (Scene scene : wet ? List.of(Scene.SWIM, Scene.RIDE, Scene.LEAP, Scene.TAG) : List.of(Scene.TAIL, Scene.GROOM, Scene.LESSON, Scene.PLAY)) {
            boolean game = scene == Scene.PLAY || scene == Scene.TAG;
            CreatureMount one = !game ? parent != null && parent.together().cares <= 0 ? parent : null : plays > 0 ? null
                    : mob.company.about(CALLS).stream().filter(it -> plays(it, wet) && !it.company.mourns() && it.together().atEase(it.keeper())).findFirst().orElse(null);
            if (one == null || scene == last) continue; // never the same twice in a row
            double much = scene == Scene.TAIL ? play / 50 * (one.together().lies() ? 2 : 1) : scene == Scene.LEAP ? play / 40 : game ? play / 25 : 1;
            if (mob.getRandom().nextDouble() * (all += much) >= much) continue;
            does = scene;
            with = one;
        }
        if (does == null) return;
        last = does;
        if (does == Scene.PLAY || does == Scene.TAG) begin(does, with, null);
        else with.together().begin(does, mob, null);
    }
    /** What two grown ones do in the lava: they sleep there side by side, chase each other, or go round it together. */
    private void swims(ServerPlayer owner) {
        if (mob.company.mourns()) return;
        if (sleeps == 0 && settled(mob.activeOrder()) && lies()) begin(Scene.DRIFT, one -> settled(one.activeOrder()) && !one.company.mourns(), BESIDE);
        else if (!roams(owner)) return;
        else if (plays == 0 && play() >= STARTS) begin(Scene.TAG, one -> !one.company.mourns() && alike(one) && one.together().play() >= JOINS && one.together().roams(one.keeper()), CALLS);
        else if (roams == 0) begin(Scene.ROAM, one -> !one.company.mourns() && one.together().roams(one.keeper()), CALLS);
    }
    /** About as large as it is: in the lava neither catches one of another size. */
    private boolean alike(CreatureMount other) { return Math.max(other.getScale(), mob.getScale()) < Math.min(other.getScale(), mob.getScale()) * 1.3; }
    /** From when the sun goes down until just before it is up again. */
    private boolean dusk() {
        long time = Math.floorMod(mob.level().getDayTime(), 24000L);
        return time >= 12000 && time < 22800;
    }
    /** Another young one of its kind that has nothing else to do. */
    private boolean plays(CreatureMount other, boolean wet) { return small(wet) && other.together() != null && other.together().breed == breed && other.together().small(wet) && other.together().free(wet); }
    /** It takes part in what the grown ones do; or is of an age to be with its parents. In between it has none of either. */
    private boolean grown() { return mob.ageDays() >= breed.grows(); }
    private boolean young() { return mob.ageDays() >= breed.starts() && mob.ageDays() < breed.leaves(); }
    /** It is of an age to be with its parents there: a tadpole in the lava, and any other one on the ground. */
    private boolean small(boolean wet) { return wet ? tadpole() : young(); }
    /** The two have never met before: as soon as there is time and room for it, each shows what it thinks of the other. */
    public static void met(CreatureMount a, CreatureMount b) {
        if (a.together() == null || b.together() == null || !a.together().grown() || !b.together().grown()) return;
        // the one that has been its owner's for longer is at home there
        CreatureMount one = a.bond().points() >= b.bond().points() ? a : b;
        one.together().news.add(new New((one == a ? b : a).getUUID(), one.level().getGameTime() + NEWS));
    }
    private boolean meetsNew() {
        long now = mob.level().getGameTime();
        news.removeIf(one -> one.until < now || one.fails >= ENOUGH);
        if (mob.company.mourns()) return false;
        for (New one : news) {
            if (!(((ServerLevel) mob.level()).getEntity(one.who) instanceof CreatureMount other) || other.distanceToSqr(mob) > CALLS * CALLS || !joins(other, false) || other.company.mourns()) continue;
            Attitude how = one.fails >= PLAIN ? new Attitude(Scene.GREET, 0) : Attitude.of(mob.individuality().temperament(), other.individuality().temperament(), mob.grown() && other.grown());
            CreatureMount first = how.first() == 0 ? mob : other, second = first == mob ? other : mob;
            ServerPlayer owner = first.keeper();
            if (owner == null || owner.isPassenger() || first.distanceToSqr(owner) > MEETS * MEETS || !atEase(mob.keeper()) || !other.together().atEase(other.keeper())) continue;
            first.together().begin(how.scene(), second, owner.position());
            return true;
        }
        return false;
    }
    /** Ticks from one time two rivals have it out to the next, at the least. */
    private static final int SHOVES = 18000;
    /** Two that cannot stand each other, before the eyes of their owner: brow against brow, until one of them gives way. Whether it comes to that. */
    public boolean disputes(CreatureMount other) {
        ServerPlayer owner = mob.keeper();
        if (shoves > 0 || owner == null || owner.isPassenger() || mob.distanceToSqr(owner) > MEETS * MEETS || !grown() || !free(false) || !joins(other, false) || other.together().shoves > 0
                || mob.company.mourns() || other.company.mourns() || !atEase(owner) || !other.together().atEase(owner)) return false;
        begin(Scene.DISPUTE, other, owner.position());
        shoves = other.together().shoves = SHOVES + mob.getRandom().nextInt(SHOVES);
        return true;
    }
    private static boolean settled(Order order) { return order == Order.WANDER || order == Order.STAY; }
    private boolean rests() { return lies() || stands(); }
    /** Let wander, or with an owner who has not gone anywhere for a while. */
    private boolean roams(ServerPlayer owner) {
        Order order = mob.activeOrder();
        return owner != null && owner.level() == mob.level() && (order == Order.WANDER || order == Order.FOLLOW && stood >= STILL && !owner.isPassenger() && mob.distanceToSqr(owner) < ALONG * ALONG);
    }
    /** Told to stay or let wander, or with an owner who stands about. */
    private boolean atEase(ServerPlayer owner) { return settled(mob.activeOrder()) || roams(owner); }
    /** They have just become a couple: as soon as both have time for it and room, the male courts the other. Kinds without a courtship of their own do not. */
    public static void couple(CreatureMount a, CreatureMount b) {
        Together he = (a.female() ? b : a).together();
        if (he == null || !he.breed.courts()) return;
        he.woos = true;
        he.courts = 0;
    }
    private void begin(Scene scene, Predicate<CreatureMount> with, double within) {
        // any of them, so that one with which there is no room for it is not asked time and again
        for (CreatureMount one : Util.toShuffledList(mob.company.friends(within).stream(), mob.getRandom())) if (joins(one, scene.lava()) && with.test(one)) {
            begin(scene, one, null);
            return;
        }
        rest(scene, 1200); // nobody is there for it: again in a minute
    }
    private void begin(Scene scene, CreatureMount other, Vec3 owner) { act = other.together().act = new Act(scene, mob, other, owner); }
    /** Its owner has had time for it: one of the others that is short of that minds, and comes. */
    public void cared() {
        ServerPlayer owner = mob.keeper();
        if (owner == null || act != null || !grown() || !free(false) || lies() || owner.isPassenger()) return;
        for (CreatureMount one : mob.company.about(MINDS)) {
            if (!joins(one, false) || one.company.mourns()) continue;
            Together its = one.together();
            if (its.asks > 0 || !one.company.left() && (one.individuality().temperament().now(Scale.COMPANIONSHIP) < 65 || mob.getRandom().nextInt(3) > 0)) continue;
            begin(Scene.ASK, one, owner.position());
            return;
        }
    }
    /** For testing: that scene with the nearest other one, friends or not. Whether there is one. */
    public boolean tries(Scene scene) {
        boolean wet = scene.lava(), small = small(wet);
        if (!free(wet)) return false;
        if (scene.nursery()) {
            for (CreatureMount one : mob.company.near(CALLS)) if (one.together() != null && one.together().breed == breed && one.together().free(wet) && (small ? one.together().grown() : grown() && one.together().small(wet))) {
                (small ? one : mob).together().begin(scene, small ? mob : one, null);
                return true;
            }
            return false;
        }
        if (!grown()) {
            CreatureMount with = scene == Scene.PLAY || scene == Scene.TAG ? mob.company.near(CALLS).stream().filter(one -> plays(one, wet)).findFirst().orElse(null) : null;
            if (with != null) begin(scene, with, null);
            return with != null;
        }
        if (scene == Scene.COURT) {
            for (CreatureMount one : mob.company.near(CALLS)) if (joins(one, false) && one.getType() == mob.getType() && one.female() != mob.female() && one.grown() && mob.grown() && breed.courts()) {
                CreatureMount he = mob.female() ? one : mob;
                he.together().begin(scene, he == mob ? one : mob, null);
                return true;
            }
            return false;
        }
        for (CreatureMount one : scene == Scene.ASK ? mob.company.about(CALLS) : mob.company.near(CALLS)) if (joins(one, wet)) {
            ServerPlayer owner = mob.keeper();
            if (scene.meets() && owner == null) return false;
            begin(scene, one, (scene == Scene.ASK || scene.meets()) && owner != null ? owner.position() : null);
            return true;
        }
        return false;
    }
    /** Whether that one, of whatever kind, is grown and has nothing else to do. */
    private static boolean joins(CreatureMount other, boolean wet) { return other.together() != null && other.together().grown() && other.together().free(wet); }
    private boolean free(boolean wet) { return act == null && able(wet) && spare() && !asleep(); }
    private boolean able(boolean wet) {
        return mob.isAlive() && !mob.isRemoved() && !mob.isNoAi() && fit() && !mob.down() && !mob.isVehicle() && !mob.isPassenger() && (wet ? afloat() : dry() && mob.onGround() && !mob.isInWater())
                && !mob.hasEffect(ModEffects.ROOTED) && mob.company.rival() == null && mob.vitals().calmTicks() > 100;
    }

    // ---- what goes on of it, and what ends it

    private boolean holds() {
        CreatureMount other = act.who[act.who[0] == mob ? 1 : 0];
        ServerPlayer owner = mob.keeper();
        if (!(able(act.scene.lava()) || act.on() && mob.isAlive() && fit() && (act.scene.lava() || dry()) && !mob.down() && !mob.isVehicle() && mob.company.rival() == null) || other.isRemoved() || other.level() != mob.level()
                || other.together().act != act || owner == null || owner.level() != mob.level() || !WyvernEscape.hunters(owner).isEmpty()) return false;
        return switch (act.scene) {
            case ASK -> !owner.isPassenger() && owner.position().distanceToSqr(act.owner) < 2.5 * 2.5;
            case PLAY, NEST, TAIL, GROOM, LESSON, SWIM, RIDE, LEAP, BED, TAG, ROAM -> !along() || !owner.isPassenger() && owner.distanceToSqr(mob) < 40 * 40 && owner.position().distanceToSqr(spot(owner)) < 12 * 12;
            // they are about who it is that stands there
            case GUARD, DISPUTE, HIDE -> stays(4);
            case CIRCLE, GREET -> stays(12);
            default -> true;
        };
    }
    private boolean stays(double within) {
        ServerPlayer owner = act.who[0].keeper();
        return owner != null && !owner.isPassenger() && owner.position().distanceToSqr(act.owner) < within * within;
    }
    private Vec3 from;
    /** Where its owner was when it began. */
    private Vec3 spot(Player owner) { return from == null ? from = owner.position() : from; }

    private void goesOn() {
        if (act.written != null) {
            plays();
            return;
        }
        CreatureMount a = act.who[0], b = act.who[1];
        if (act.work != null) {
            if (!act.work.isDone()) return;
            try {
                act.written = act.work.get();
            } catch (Exception e) {
                LogUtils.getLogger().error("A scene of two mounts did not work out", e);
            }
            if (act.written == null) {
                boolean asks = act.scene == Scene.ASK;
                stop();
                if (asks) b.together().calls(); // from where it is, then
                return;
            }
            act.begins = a.level().getGameTime() + LEAD;
            tell(null);
        } else if (act.survey != null) {
            if (act.survey.tick()) act.work = worked();
        } else if (ready(a, act.lies) && ready(b, false)) {
            act.survey = act.scene.lava() ? Pool.at(a.level(), a.getX(), a.getY(), a.getZ(), reach()) : new Survey(a.level(), a.getX(), a.getY(), a.getZ(), clear());
            if (act.survey == null) stop();
        }
        else if (++act.waited > READY) stop();
    }
    private static boolean ready(CreatureMount one, boolean lies) { return one.together().still() && (lies ? one.together().lies() : one.together().ready()); }
    private static Figure figure(CreatureMount one) { return new Figure(one.together().breed, one.female(), one.ageDays()); }
    /** Blocks over the ground that both have to have free. */
    private double clear() { return 2 + .6 * Math.max(act.who[0].getScale(), act.who[1].getScale()); }

    /** How far about them the lava is of any use to them. */
    private double reach() { return CALLS + 2.6 * Math.max(act.who[0].getScale(), act.who[1].getScale()) * breed.length(); }

    private Future<Written> worked() {
        CreatureMount a = act.who[0], b = act.who[1];
        ServerPlayer owner = mob.keeper();
        for (LivingEntity one : mob.level().getEntitiesOfClass(LivingEntity.class, (act.scene.lava() ? mob.getBoundingBox().inflate(reach(), 14, reach()) : mob.getBoundingBox().inflate(40, 6, 40)), one -> one != a && one != b
                && one.isAlive() && !one.isSpectator() && (one instanceof Player ? act.owner == null || one != owner : one.getBbWidth() >= .9))) act.survey.stands(one);
        var land = act.survey.land();
        Figure fa = figure(a), fb = figure(b);
        double[] at = act.owner != null && owner != null ? new double[]{owner.getX() - land.x, owner.getZ() - land.z} : null;
        var cast = new Scene.Cast(land, fa, fb, place(a, land), place(b, land), act.lies, at, mob.getRandom().nextInt(1000));
        Scene scene = act.scene;
        return WORK.submit(() -> {
            Take take = scene.take(cast);
            return take == null ? null : new Written(take, take.packed());
        });
    }
    /** Where the middle of its body is, and how it faces. */
    private static double[] place(CreatureMount one, Land land) {
        double h = one.together().heading(), ahead = one.together().breed.ahead() * one.getScale();
        return new double[]{one.getX() - land.x + Math.sin(h) * ahead, one.getZ() - land.z + Math.cos(h) * ahead, h, one.getY() - land.y};
    }

    private void plays() {
        int frame = act.frame(), last = act.written.take.frames - 1;
        if (frame < 0) return;
        for (Take.Cued cue : act.written.take.cues) if (frame >= cue.from() && frame < cue.from() + cue.ticks()) act.who[cue.which()].together().cued(cue.what(), frame - cue.from());
        if (frame >= last && !act.told) {
            act.told = true;
            lived();
        }
        // under a wing until morning, but not for ever where there is none
        if (frame >= last + (act.scene.stays() ? act.stays : 0) && !((act.scene == Scene.NEST || act.scene == Scene.BED) && dusk() && frame < last + 12000)) stop();
        else if (frame % 10 == 0) for (int i = 0; i < 2; i++) {
            Take take = act.written.take;
            for (int soon = 0; soon <= 12; soon += 6) {
                double x = take.number(i, Take.X, frame + soon), z = take.number(i, Take.Z, frame + soon);
                if (take.land.lava ? !Pool.still(mob.level(), take.land, x, z) : !Survey.still(mob.level(), take.land, x, z, 2)) {
                    stop();
                    return;
                }
            }
        }
    }
    /** It came to its end: that is something to remember, for both. */
    private void lived() {
        CreatureMount a = act.who[0], b = act.who[1];
        switch (act.scene) {
            case PLAY, TAG -> {
                a.company.shared(b, Life.Event.PLAYED);
                for (CreatureMount one : act.who) {
                    one.felt(Scale.PLAY, .4);
                    one.felt(Scale.COMPANIONSHIP, .2);
                }
            }
            case SLEEP, DRIFT -> {
                a.company.shared(b, Life.Event.SLEPT);
                for (CreatureMount one : act.who) one.felt(Scale.COMPANIONSHIP, .2);
            }
            case CONSOLE -> {
                a.company.shared(b, Life.Event.CONSOLED);
                a.company.consoled(.25);
                b.felt(Scale.COMPANIONSHIP, .4);
            }
            case ASK -> b.company.asked(a);
            case ROAM -> {
                a.company.shared(b, Life.Event.SWAM);
                for (CreatureMount one : act.who) one.felt(Scale.COMPANIONSHIP, .3);
            }
            case SWIM -> {
                a.company.raised(b, Life.Event.ESCORTED, Life.Event.SWAM_ALONG);
                b.felt(Scale.COMPANIONSHIP, .3);
            }
            case RIDE -> {
                a.company.raised(b, Life.Event.CARRIED, Life.Event.RODE);
                b.felt(Scale.CURIOSITY, .4);
            }
            case LEAP -> {
                a.company.raised(b, Life.Event.TAUGHT_LEAP, Life.Event.LEARNED_LEAP);
                b.felt(Scale.COURAGE, .4);
            }
            case NEST, BED -> {
                a.company.raised(b, Life.Event.SHELTERED, Life.Event.NESTED);
                b.felt(Scale.COMPANIONSHIP, .4);
            }
            case TAIL -> {
                a.company.raised(b, Life.Event.LENT_TAIL, Life.Event.CAUGHT_TAIL);
                b.felt(Scale.PLAY, .4);
            }
            case GROOM -> {
                a.company.raised(b, Life.Event.WASHED, Life.Event.BATHED);
                b.felt(Scale.COMPANIONSHIP, .3);
            }
            case LESSON -> {
                a.company.raised(b, breed.taught(), breed.learned());
                b.felt(Scale.COURAGE, .4);
            }
            case GUARD, DISPUTE, CIRCLE, HIDE, GREET -> {
                a.together().knows(b);
                b.together().knows(a);
            }
            case COURT -> {
                a.together().woos = false;
                for (CreatureMount one : act.who) {
                    Breeding.hearts(one);
                    one.felt(Scale.COMPANIONSHIP, .4);
                }
            }
        }
    }
    /** They have met: that is not done twice. */
    private void knows(CreatureMount other) { news.removeIf(one -> one.who.equals(other.getUUID())); }
    private void rest(Scene scene, int ticks) {
        switch (scene) {
            case PLAY, TAG -> {
                plays = Math.max(plays, ticks);
                cares = Math.max(cares, Math.min(ticks / 2, CARES));
            }
            case SLEEP, DRIFT -> sleeps = Math.max(sleeps, ticks);
            case CONSOLE -> consoles = Math.max(consoles, ticks);
            case ASK -> asks = Math.max(asks, ticks);
            case COURT -> courts = Math.max(courts, ticks);
            case ROAM -> roams = Math.max(roams, ticks);
            case NEST, BED -> nests = Math.max(nests, ticks);
            case TAIL, GROOM, LESSON, SWIM, RIDE, LEAP -> cares = Math.max(cares, ticks);
            case GUARD, DISPUTE, CIRCLE, HIDE, GREET -> meets = Math.max(meets, ticks);
        }
    }
    public void stop() {
        Act was = act;
        if (was == null) return;
        if (was.written != null) for (ServerPlayer one : seeing(was)) PacketDistributor.sendToPlayer(one, MountScenePayload.over(was.number));
        for (CreatureMount one : was.who) {
            Together its = one.together();
            if (its.act != was) continue;
            its.act = null;
            its.from = null;
            // not told: it came to nothing, and is tried again before long
            its.rest(was.scene, was.told ? (int) (switch (was.scene) {
                case PLAY, TAG -> every(its.play()) * 1200;
                case SLEEP, DRIFT -> 12000;
                case ROAM -> ROAMS;
                case CONSOLE -> 9600;
                case ASK -> 4800;
                case NEST, BED -> 10000; // until it gets dark again
                case TAIL, GROOM, LESSON, SWIM, RIDE, LEAP -> its.grown() ? PATIENCE : CARES + one.getRandom().nextInt(CARES_MORE);
                case COURT, GUARD, DISPUTE, CIRCLE, HIDE, GREET -> 0;
            } * (.85 + .3 * one.getRandom().nextDouble())) : was.scene.meets() ? AGAIN : was.scene.nursery() ? 1200 : 3600);
            if (was.scene.meets() && was.written == null) for (New about : its.news) if (about.who.equals(was.who[one == was.who[0] ? 1 : 0].getUUID())) about.fails++;
            if (was.written == null || was.frame() < 0) continue;
            its.released();
        }
    }

    // ---- telling who sees them

    private static List<ServerPlayer> seeing(Act act) {
        return ((ServerLevel) act.who[0].level()).getPlayers(one -> one.distanceToSqr(act.who[0]) < SEEN * SEEN || one.distanceToSqr(act.who[1]) < SEEN * SEEN);
    }
    /** To one who has just come to see it, or with null to all. */
    public void tell(ServerPlayer to) {
        if (act == null || act.written == null) return;
        var told = new MountScenePayload(act.number, act.frame(), java.util.Arrays.stream(act.who).map(one -> new MountScenePayload.Who(one.getId(), one.together().breed, one.female(), one.ageDays(), one.getScale())).toList(), act.written.packed);
        for (ServerPlayer one : to == null ? seeing(act) : List.of(to)) PacketDistributor.sendToPlayer(one, told);
    }

    // ---- its feet meanwhile

    /** Where it was left it may stand in something: out of that. */
    protected final void loosened() {
        mob.level().findFreePosition(mob, Shapes.create(mob.getBoundingBox().inflate(1, .5, 1)), mob.getBoundingBox().getCenter(), mob.getBbWidth(), mob.getBbHeight(), mob.getBbWidth())
                .filter(at -> !mob.level().noCollision(mob)).ifPresent(at -> mob.setPos(at.x, at.y - mob.getBbHeight() / 2, at.z));
    }
    /** It waits lying there for what is about to begin. */
    public boolean waitsLying() { return act != null && act.lies && act.who[0] == mob; }
    /** To where the next frame has it. */
    public void walk() {
        Take take = act.written.take;
        int i = act.who[0] == mob ? 0 : 1, frame = act.frame();
        Vec3 was = mob.position(), to = take.feet(i, frame, breed.ahead() * mob.getScale(), mob.getBbWidth() / 2);
        double gone = Math.hypot(to.x - was.x, to.z - was.z);
        mob.setPos(to);
        mob.setDeltaMovement(Vec3.ZERO);
        mob.setOnGround(!take.land.lava);
        mob.resetFallDistance();
        double heading = Vec.wrap(take.number(i, Take.H, frame));
        led(take.move(i, frame), heading, gone * 20);
        mob.setYRot(Vec.toGameYaw(heading));
        mob.setXRot(0);
        if (take.land.lava) floated(take.number(i, Take.Y, frame), take.number(i, Take.PIT, frame));
        else if ((act.strode[i] += gone * .6) > footfall()) {
            act.strode[i] = 0;
            steps();
        }
    }
}
