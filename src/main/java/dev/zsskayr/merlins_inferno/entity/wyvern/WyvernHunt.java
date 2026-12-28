package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.*;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.clamp;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeForaging;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDiet;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernOnFoot.Step;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightCatch;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.Comparator;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * A grown one that was let wander, and may hunt, feeds itself: from when it is hungry until it has had enough it comes down on
 * what the Hyde hunts too, bites it dead and eats what that leaves on the ground. Never with its breath, never what is
 * somebody's, and nothing it is told, and no enemy, has to wait for it.
 */
final class WyvernHunt implements WyvernStoop {
    /** Blocks at which it sees game, at which it finds meat, and up to which it runs to either. */
    private static final double SEES = 48, SMELLS = 16, RUNS = 14, FAR = 40;
    /** Ticks it is after one thing at most, waits where it killed, and until it looks about again after nothing came of it. */
    private static final int KEEPS_ON = 900, WAITS = 100, IDLES = HydeForaging.FAILED_WAIT;
    /** The share of its life under which it does not go out. */
    private static final float WEAK = .35F;
    /** Between two bites on the wing, in ticks: the first of them the jaws take, and in the next it pulls up. */
    static final int BITES = 46;
    private static final int CLOSING = 9, PULLS = 26;

    private final WyvernEntity mob;
    private final Map<UUID, Long> refused = new HashMap<>();
    private boolean active;
    private ItemEntity food;
    private LivingEntity game;
    private Vec3 kill;
    private int eats, at, search, wait, waits, bitten;

    WyvernHunt(WyvernEntity mob) { this.mob = mob; }

    /** What its jaws are for just now, and nothing else near it; null when it is not after anything. */
    LivingEntity game() { return game; }
    boolean active() { return active; }
    /** Where it is to come down for what lies there. */
    Vec3 place() { return food != null ? food.position() : game == null ? kill : null; }

    /** {@code may}: nothing else is asked of it. */
    void tick(boolean may) {
        if (bitten > 0) bitten--;
        if (!may || !mob.owned() || !mob.huntingAllowed() || !WyvernAge.grown(mob.ageDays()) || mob.getHealth() < mob.getMaxHealth() * WEAK) {
            stop();
            return;
        }
        if (wait > 0) wait--;
        if (!active) {
            if (!mob.vitals().hungry() || wait > 0) return;
            active = true;
            search = 0;
        }
        if (mob.vitals().sated()) {
            stop();
            return;
        }
        if (wait > 0) return;
        if (food != null && !edible(food)) food = null;
        if (game != null && !game.isAlive()) {
            kill = game.getLastHurtByMob() == mob || game.getKillCredit() == mob ? game.position() : null;
            waits = WAITS;
            game = null;
            at = search = 0;
        } else if (game != null && (!mob.fairGame(game) || WyvernEntity.unseen(game) || !inside(game.position()))) at = KEEPS_ON;
        if ((game != null || food != null || kill != null) && ++at > KEEPS_ON) {
            if (game != null) refuse(game.getUUID());
            if (food != null) refuse(food.getUUID());
            nothing();
            return;
        }
        if (food != null || game != null || search-- > 0) return;
        search = 20;
        refused.values().removeIf(until -> until <= mob.level().getGameTime());
        food = food();
        if (food != null) kill = null;
        else if (kill == null) game = seek();
        at = food != null || game != null ? 0 : at;
        if (food == null && game == null && kill == null) nothing();
    }
    private void refuse(UUID one) { refused.put(one, mob.level().getGameTime() + HydeForaging.REFUSE_TICKS); }
    private void nothing() {
        food = null;
        game = null;
        kill = null;
        at = eats = 0;
        wait = IDLES;
    }
    void stop() {
        active = false;
        food = null;
        game = null;
        kill = null;
        at = eats = 0;
    }

    private boolean inside(Vec3 spot) { return mob.behaviour().ranges(spot); }
    private ItemEntity food() {
        AABB about = kill != null ? AABB.ofSize(kill, 2 * SMELLS, 16, 2 * SMELLS) : mob.flying() ? null : mob.getBoundingBox().inflate(SMELLS, 6, SMELLS);
        if (about == null) return null;
        return mob.level().getEntitiesOfClass(ItemEntity.class, about, this::edible).stream()
                .max(Comparator.comparingDouble(one -> KrandalDiet.hunger(one.getItem()) / (mob.distanceTo(one) + 3))).orElse(null);
    }
    /** Meat that nobody else has a claim on: not another player's throw, not someone's reserved drop. */
    private boolean edible(ItemEntity one) {
        if (!one.isAlive() || KrandalDiet.hunger(one.getItem()) <= 0 || refused.containsKey(one.getUUID()) || one.isInLava()) return false;
        UUID owner = mob.getOwnerUUID();
        return (one.getTarget() == null || one.getTarget().equals(owner)) && !(one.getOwner() instanceof Player by && !by.getUUID().equals(owner)) && inside(one.position());
    }
    private LivingEntity seek() {
        double health = mob.getHealth() / mob.getMaxHealth();
        return mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(SEES), one -> HydeForaging.prey(one) && mob.fairGame(one) && !refused.containsKey(one.getUUID())
                        && mob.distanceToSqr(one) < SEES * SEES && inside(one.position()) && mob.hasLineOfSight(one)).stream()
                .max(Comparator.comparingDouble(one -> HydeForaging.score(HydeForaging.worth(one), mob.distanceTo(one), one instanceof Enemy, mob.personality(), health, false))).orElse(null);
    }

    // ---- on its feet

    /** Null when there is nothing for it to do here. */
    Step step() {
        if (!active || wait > 0) return null;
        WyvernOnFoot ground = mob.ground();
        double size = mob.getScale();
        if (game != null) {
            double away = mob.distanceTo(game) - game.getBbWidth() / 2, yaw = ground.bearing(game.position());
            if (away > RUNS && mob.canTakeWing()) return new Step(ground.yaw, 0, false, true, false, false, false);
            if (bitten == 0 && away < 6 * Math.min(size, 1.8) && Math.abs(Vec.wrap(yaw - ground.yaw)) < .9 && ground.act("bite")) {
                bitten = 30;
                return Step.face(yaw);
            }
            return away < 3.5 * size ? Step.face(yaw) : mob.goes(game.position(), RUN);
        }
        Vec3 to = place();
        if (to == null) return null;
        double away = Roaming.apart(mob.position(), to), yaw = ground.bearing(to);
        if (away > FAR && mob.canTakeWing()) return new Step(ground.yaw, 0, false, true, false, false, false);
        if (away > 4.2 * size) {
            eats = 0;
            return mob.goes(to, away > 10 ? RUN * .6 : WALK);
        }
        if (food == null) { // where it killed: what falls there is still on its way down
            if (--waits <= 0) kill = null;
            return Step.stand(ground.yaw);
        }
        if (eats == 0) {
            if (food.hasPickUpDelay() || Math.abs(Vec.wrap(yaw - ground.yaw)) > .5 || !ground.act("eat")) return Step.face(yaw);
        }
        if (++eats >= HydeForaging.EAT_TICKS && eats % 15 == 0) {
            mob.eats(food);
            at = 0;
        }
        if (!ground.in("eat")) eats = 0;
        return Step.stand(ground.yaw);
    }

    // ---- out of the air

    /** Null when it is not after anything that runs. */
    FlightInput fly(FlightSim sim) {
        if (!active || wait > 0 || game == null || sim.stamina < BREATH) return null;
        sim.most = FASTEST;
        return over(sim, prey(0), climbs(bitten), mob.wallAhead(.9));
    }
    private double[] prey(double late) {
        Vec3 at = game.position().add(game.getDeltaMovement().scale(late * 20));
        return new double[]{at.x, at.y, at.z};
    }
    /** From here on it stoops: WyvernFlight has it from there, by the moment. */
    boolean stoops() {
        FlightSim sim = mob.flight().sim;
        if (!active || wait > 0 || game == null || sim.stamina < BREATH || climbs(bitten) || !stoops(sim, prey(0))) return false;
        return bitten > 0 || !mob.wallAhead(.4) && mob.hasLineOfSight(game);
    }
    @Override public void stoop(FlightSim sim, double late, double low, double dt) {
        Vec3 going = game.getDeltaMovement().scale(20);
        if (stoop(sim, prey(late), new double[]{going.x, 0, going.z}, low, mob.coreUp(), mob.kind(), mob.getScale(), dt) && bitten == 0) {
            mob.flight().bite();
            bitten = BITES;
        }
    }
    /** With less than this it comes down, and gets its breath back first. */
    private static final double BREATH = 14;
    static final double FASTEST = 28;
    /** Blocks from its prey, over the ground, at which it stops flying up to it and throws itself down; and how fast at most, blocks a second. */
    private static final double STOOPS = 26, HURLS = 36;
    /** How high over its prey it comes. */
    private static final double HIGH = 14;
    /** It has bitten, and is on its way up again for another go. */
    static boolean climbs(int bitten) { return bitten > 0 && bitten <= BITES - CLOSING && bitten > BITES - CLOSING - PULLS; }
    static boolean stoops(FlightSim sim, double[] prey) { return Math.hypot(prey[0] - sim.p[0], prey[2] - sim.p[2]) < STOOPS; }
    /** Down on it, jaws first, its feet over the ground. True when they are to close, to be there in time. */
    static boolean stoop(FlightSim sim, double[] prey, double[] going, double low, double coreUp, WyvernSpecies kind, double size, double dt) {
        double[] core = core(sim, prey, low, coreUp, (kind.neckAhead() + kind.reach()) * size);
        boolean there = FlightCatch.chase(sim, core, going, low + .3 - FlightCatch.LOW, FlightCatch.PATIENCE, HURLS, dt);
        return there || Vec.len(Vec.mad(core, sim.p, -1)) < Vec.len(sim.v) * CLOSING * .05;
    }
    /** Where its core is to be for its jaws, {@code reach} before that, to be at its prey. */
    static double[] core(FlightSim sim, double[] prey, double low, double coreUp, double reach) {
        double[] to = Vec.of(prey[0] - sim.p[0], 0, prey[2] - sim.p[2]), way = Math.hypot(to[0], to[2]) > 1 ? Vec.unit(to) : Vec.heading(Vec.yawOf(sim.axes()[2]), 0);
        double[] core = Vec.mad(prey, way, -reach);
        core[1] = Math.max(prey[1] + coreUp, low) + .5;
        return core;
    }
    /** Up to it, some way over the ground; and up again out of a bite. */
    static FlightInput over(FlightSim sim, double[] prey, boolean up, boolean wall) {
        double dx = prey[0] - sim.p[0], dz = prey[2] - sim.p[2], far = Math.hypot(dx, dz), high = prey[1] + HIGH - sim.p[1], nose = Vec.yawOf(sim.axes()[2]);
        if (up || wall) return new FlightInput(nose, wall ? .9 : .45, true, false, true, false, 0, 1);
        return new FlightInput(far < 1 ? nose : Math.atan2(-dx, -dz), clamp(high / 30, -.35, .5), true, false, false, false, 0, clamp(high / 4, -1, 1.5));
    }
}
