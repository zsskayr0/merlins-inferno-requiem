package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Manners;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sight;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sights;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sign;
import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDamageEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

/**
 * What passes between a Hyde and its owner without an order: it checks on them, points out lava, dens, game and burning land,
 * goes ahead to show the way, runs round them for the joy of it, and roars at an enemy, standing or fallen. How often, and
 * which, is up to its personality and to how close they are (Manners). Orders, reins and fights come first: any of them ends
 * whatever it was about. Under a rider it speaks with its head alone.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class HydeManners {
    /** One thing it is about to do: after so many ticks, and then as soon as it can, for a while. */
    private record Beat(int after, BooleanSupplier act) {}
    private static final int PATIENCE = 50;
    /** Ticks between two looks of worry, two roars, two warnings; and since the last blow until it is at ease again. */
    private static final int LOOKS = 160, ROARS = 300, WARNS = 900, AT_EASE = 300;
    /** Blocks at which it sees an enemy, and at which its owner on foot is with it. */
    private static final double SPOTS = 32, WITH = 16;
    /** Health of one that is worth a roar whoever it is after. */
    private static final float GREAT = 40;
    /** Asks for food about this often while it is hungry, in ticks. */
    private static final int PLEADS = 2400;
    /** Ticks it keeps its feet for something done standing, getting up for it included. */
    private static final int ACTS = 90;

    private final HydeEntity mob;
    private final Sights sights;
    private final ArrayDeque<Beat> beats = new ArrayDeque<>();
    private final Set<Integer> known = new LinkedHashSet<>();
    private int waited, looked, roared, warned, acting, show = -1, play = -1, plead = PLEADS / 2;

    public HydeManners(HydeEntity mob) {
        this.mob = mob;
        sights = new Sights(mob, Sights.delights(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde")),
                one -> mob.vitals().hungry() && mob.huntingAllowed() && HydeForaging.prey(one), new HydeTaste(mob));
    }

    private boolean rejoiced;
    private Individuality its;
    private Manners own;
    private Manners own() {
        if (its != mob.individuality()) own = Manners.of(its = mob.individuality());
        return own;
    }
    private double roll() { return mob.getRandom().nextDouble(); }
    private boolean likely(double chance) { return roll() < Manners.by(mob.friendship(), chance); }
    /** Whoever it can say something to: on its back, or standing near it. */
    private Player listener() {
        if (mob.rider() != null) return mob.rider();
        return mob.getOwner() instanceof Player owner && owner.isAlive() && !owner.isSpectator() && mob.distanceToSqr(owner) < WITH * WITH ? owner : null;
    }

    // ---- once a tick

    public void tick() {
        if (looked > 0) looked--;
        if (roared > 0) roared--;
        if (warned > 0) warned--;
        if (acting > 0) acting--;
        if (!mob.owned() || mob.down() || mob.isNoAi() || mob.behaviour().hurried()) {
            quiet();
            return;
        }
        if (mob.behaviour().occupied()) {
            errand = null;
            round = null;
        }
        if (!beats.isEmpty()) {
            Beat next = beats.peek();
            if (++waited < next.after) return;
            boolean done = next.act.getAsBoolean();
            // the moment has gone by, and what was to follow with it
            if (!done && waited > next.after + PATIENCE) {
                beats.clear();
                rejoiced = false;
            }
            else if (done) beats.poll();
            if (done || beats.isEmpty()) waited = 0;
            return;
        }
        if ((mob.tickCount + mob.getId()) % 20 == 0) watch();
        if (mob.vitals().calmTicks() <= AT_EASE || mob.behaviour().occupied() || errand != null || round != null) return;
        Player with = listener();
        if (with == null || !speaks()) return;
        if (!mob.company.mourns()) {
            if (show < 0) show = own().nextShow(roll());
            if (--show < 0 && likely(own().shows)) show();
        }
        if (mob.vitals().hungry() && --plead < 0) {
            plead = (int) (PLEADS * (.6 + roll()));
            say(0, () -> look(true));
        }
        if (mob.rider() == null && beats.isEmpty()) {
            if (play < 0) play = own().nextSpin(roll());
            if (--play < 0 && roll() < own().spins && !play(with)) play = 60;
        }
    }
    /** An order, a call, somebody in the saddle: whatever it was about to say or do can wait for another day. */
    public void quiet() {
        beats.clear();
        rejoiced = false;
        waited = acting = 0;
        errand = null;
        round = null;
    }
    /** It is in the middle of something it does on its feet. */
    public boolean acting() { return acting > 0; }
    /** Its head is its own: awake, on the ground, and not at work with its jaws or its breath. */
    private boolean speaks() {
        if (!mob.onGround() || mob.isInWater()) return false;
        return switch (mob.movementState()) {
            case IDLE, SIT, WALK, TROT -> true;
            case RUN, SPRINT -> mob.rider() != null;
            default -> false;
        };
    }
    private void say(int after, BooleanSupplier act) { beats.add(new Beat(after, act)); }
    /** Something it does with all of its body, standing, once it is on its feet. */
    private boolean act(HydeLife.Event event) {
        if (mob.rider() != null) return true;
        HydeMovementState state = mob.movementState();
        if (state != HydeMovementState.IDLE && state != HydeMovementState.SIT || !mob.onGround()) return false;
        acting = ACTS;
        // Up first (see HydeBehaviour#restPose), and the next try finds it on its feet.
        if (state == HydeMovementState.SIT) return false;
        mob.show(event);
        return true;
    }

    // ---- is all well?

    public void mounted() {
        quiet();
        if (looked > 0 || !likely(own().tends)) return;
        looked = LOOKS;
        say(14, () -> look(false));
    }
    /** They took a blow together, or one of them did: {@code share} of a life. */
    public void shaken(double share) {
        if (!mob.owned() || mob.down()) return;
        Player with = listener();
        if (with == null || looked > 0 || share < .02) return;
        double worse = with.getHealth() < with.getMaxHealth() * .5F ? 1.6 : 1;
        if (!likely(own().tends * worse)) return;
        looked = LOOKS;
        quiet();
        say(26, () -> look(true));
    }
    private boolean look(boolean worried) {
        Player with = listener();
        if (with == null) return true;
        if (!speaks()) return false;
        if (mob.rider() != null) mob.sign(Sign.RIDER, null, Vec3.ZERO);
        else mob.sign(worried ? Sign.ASK : Sign.LOOK, with, Vec3.ZERO);
        return true;
    }

    // ---- look there

    private Vec3 going() {
        Vec3 going = mob.getDeltaMovement().multiply(1, 0, 1);
        return mob.rider() != null && going.lengthSqr() > .01 ? going : Vec3.directionFromRotation(0, mob.getYRot());
    }
    private void show() {
        boolean weary = mob.vitals().hungry() || mob.mountStamina() < mob.mountMaxStamina() * .35;
        BlockPos home = weary && mob.home() != null && mob.home().dimension() == mob.level().dimension() ? mob.home().pos() : null;
        Sight sight = sights.find(own(), going(), home);
        if (sight == null) {
            show = 200; // it goes on looking about
            return;
        }
        double far = mob.position().distanceTo(sight.place()), off = off(sight);
        say(0, () -> point(Sign.SHOW, sight));
        say((int) (Sign.SHOW.seconds * 20) + 4, () -> look(false));
        if (sight.endless()) return;
        boolean asks = likely(own().leads);
        if (mob.rider() == null) {
            // It gets up and goes there itself, if they will come.
            if (asks && leadsTo(sight.kind()) && mob.behaviour().strays()) say(50, () -> {
                errand = new Errand(sight, mob.getOwner() instanceof Player owner ? owner.position().distanceTo(sight.place()) : far);
                return true;
            });
            return;
        }
        // whether they took it up is seen some way on
        say(70, () -> {
            if (heeded(far, off, mob.position().distanceTo(sight.place()), off(sight))) return rejoice();
            return !asks || point(Sign.LEAD, sight);
        });
        if (asks) say(120, () -> !heeded(far, off, mob.position().distanceTo(sight.place()), off(sight)) || rejoice());
    }
    private boolean point(Sign sign, Sight sight) {
        if (sight.who() != null && !sight.who().isAlive()) return true;
        if (!speaks()) return false;
        mob.sign(sign, sight.who(), sight.at());
        return true;
    }
    /** Radians between the way they go and the thing it showed. */
    private double off(Sight sight) {
        Vec3 to = sight.place().subtract(mob.position()), going = going();
        return Math.abs(Math.IEEEremainder(Math.atan2(to.z, to.x) - Math.atan2(going.z, going.x), 2 * Math.PI));
    }
    /** They turned to it, or have come a good part of the way. */
    static boolean heeded(double far, double off, double farNow, double offNow) { return farNow < far && (off > .7 && offNow < .45 || farNow < far * .6); }
    /** They came to see. */
    private boolean rejoice() {
        if (!rejoiced) {
            mob.felt(Scale.CURIOSITY, .8);
            mob.felt(Scale.PLAY, .6);
            mob.felt(Scale.COMPANIONSHIP, .4);
        }
        rejoiced = true; // told again until it is on its feet: felt once
        if (mob.rider() == null) {
            boolean done = act(HydeLife.Event.JOY);
            if (done) rejoiced = false;
            return done;
        }
        rejoiced = false;
        mob.sign(Sign.ASK, mob.rider(), Vec3.ZERO);
        return true;
    }

    // ---- come

    /** Somewhere it is showing its owner the way to. {@code from}: how far from there they were. */
    private static final class Errand {
        final Sight to;
        final double from;
        int ticks, waits;
        Errand(Sight to, double from) {
            this.to = to;
            this.from = from;
        }
    }
    enum Lead { GO, WAIT, THERE, OVER }
    private Errand errand;
    /** Blocks it goes ahead of its owner; ticks it waits for them, and gives the whole of it. */
    static final double AHEAD = 9;
    static final int WAITS = 160, ERRAND = 1200;
    /** Places it can go to, and that will not bite whoever comes along. */
    static boolean leadsTo(Sight.Kind kind) {
        return switch (kind) {
            case LAVA, DEN, LAND, PLACE, PEAK, PEOPLE, HOME -> true;
            case KIN, BEAST, PREY, SKY -> false;
        };
    }
    /** How near it goes: a den may have somebody in, and they do not care for visitors. */
    static double arrives(Sight.Kind kind) { return kind == Sight.Kind.DEN ? 24 : kind == Sight.Kind.LAVA ? 6 : 12; }
    /** {@code far}: from the place. {@code behind}: its owner from it. {@code theirs}: its owner from the place, and as it set out. */
    static Lead lead(Sight.Kind kind, double far, double behind, double theirs, double from, int waits, int ticks) {
        if (far < arrives(kind)) return Lead.THERE;
        if (ticks > ERRAND || waits > WAITS || theirs > from + 12) return Lead.OVER;
        return behind > AHEAD ? Lead.WAIT : Lead.GO;
    }
    /** Server, once a tick, with nothing pressing: whether its feet are taken up with this. */
    public boolean moves(Player owner) {
        if (errand == null && round == null) return false;
        if (owner == null || !mob.behaviour().strays() || mob.isLeashed() || mob.isPassenger() || mob.mountExhausted()) {
            errand = null;
            round = null;
            return false;
        }
        if (errand != null) leads(owner);
        else goesRound(owner);
        return true;
    }
    private void leads(Player owner) {
        Vec3 place = errand.to.place();
        Lead now = lead(errand.to.kind(), mob.position().subtract(place).horizontalDistance(), mob.distanceTo(owner), owner.position().distanceTo(place), errand.from,
                errand.waits, errand.ticks++);
        if (now != Lead.WAIT) errand.waits = 0;
        switch (now) {
            case GO -> mob.behaviour().walk(place, 1);
            case WAIT -> {
                mob.getNavigation().stop();
                mob.getLookControl().setLookAt(owner, 30, 30);
                // "come": to them, and over there
                if (errand.waits % 80 == 12) point(Sign.LEAD, errand.to);
                errand.waits++;
            }
            case THERE -> {
                Sight there = errand.to;
                over();
                say(8, () -> point(Sign.SHOW, there));
                say(64, this::rejoice);
            }
            case OVER -> {
                over();
                say(10, () -> look(false));
            }
        }
    }
    private void over() {
        errand = null;
        round = null;
        mob.getNavigation().stop();
        mob.behaviour().joined();
    }

    // ---- for the joy of it

    /** A run round its owner: which way, how wide, and how much of it is still to go, in radians. */
    private static final class Round {
        final int dir;
        final double wide;
        double left, was;
        int ticks;
        Round(int dir, double wide, double left, double was) {
            this.dir = dir;
            this.wide = wide;
            this.left = left;
            this.was = was;
        }
    }
    private Round round;
    private static final double PACE = HydeLocomotion.RUN_SPEED * .7;
    private static final int LONGEST = 200;

    private boolean play(Player with) {
        if (with.isUsingItem() || with.getHealth() < with.getMaxHealth() * .5F || mob.mountExhausted() || mob.mountStamina() < mob.mountMaxStamina() / 2
                || mob.vitals().hungry()) return false;
        boolean runs = mob.behaviour().strays() && HydeAge.fights(mob.ageTicks()) && with.onGround() && !with.isSprinting() && mob.distanceTo(with) < 10
                && roll() < mob.mixed(p -> switch (p) {
                    case BOLD, CURIOUS -> .7;
                    case AGGRESSIVE -> .4;
                    default -> .2;
                });
        double wide = 3 + mob.getBbWidth();
        if (!runs || !clear(with, wide)) return act(HydeLife.Event.PLAY);
        round = new Round(mob.getRandom().nextBoolean() ? 1 : -1, wide, (1.2 + roll()) * 2 * Math.PI, bearing(with));
        return true;
    }
    private double bearing(LivingEntity about) { return Math.atan2(mob.getZ() - about.getZ(), mob.getX() - about.getX()); }
    /** Level ground all the way round them. */
    private boolean clear(LivingEntity about, double wide) {
        for (int i = 0; i < 12; i++) {
            double turn = i * Math.PI / 6;
            if (!firm(about.getX() + Math.cos(turn) * wide, about.getZ() + Math.sin(turn) * wide)) return false;
        }
        return true;
    }
    private boolean firm(double x, double z) {
        double up = mob.groundAt(x, z, 0, 2);
        return up > -1.3 && up < 1.3 && !mob.level().getFluidState(BlockPos.containing(x, mob.getY() + up + .1, z)).is(FluidTags.WATER);
    }
    /** Where it heads on a ring round a point, from a bearing on it. */
    static Vec3 onward(Vec3 about, double bearing, int dir, double wide) {
        double to = bearing + dir * Math.min(1.1, 2.2 / wide);
        return about.add(Math.cos(to) * wide, 0, Math.sin(to) * wide);
    }
    private void goesRound(Player owner) {
        double at = bearing(owner);
        round.left -= round.dir * Math.IEEEremainder(at - round.was, 2 * Math.PI);
        round.was = at;
        Vec3 to = onward(owner.position(), at, round.dir, round.wide);
        if (round.left <= 0) {
            over();
            mob.felt(Scale.PLAY, .5);
            mob.lives(dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Experience.PLAY, 1);
            mob.felt(Scale.COMPANIONSHIP, .2);
            // off its feet once, and then down on its elbows before them
            if (mob.onGround() && firm(to.x, to.z) && HydeAge.glides(mob.ageTicks()) && roll() < .6) {
                Vec3 way = to.subtract(mob.position()).multiply(1, 0, 1).normalize();
                mob.setDeltaMovement(way.x * .42, .5, way.z * .42);
                mob.hasImpulse = true;
            }
            say(16, () -> act(HydeLife.Event.PLAY));
            return;
        }
        if (++round.ticks > LONGEST || round.ticks > 10 && mob.horizontalCollision || !firm(to.x, to.z) || mob.distanceTo(owner) > round.wide * 2.5) {
            over();
            return;
        }
        mob.getNavigation().stop();
        mob.getMoveControl().setWantedPosition(to.x, mob.getY(), to.z, HydeBehaviour.modifier(PACE));
    }

    // ---- enemies

    private boolean after(Mob one) {
        LivingEntity target = one.getTarget();
        return target != null && (target == mob || target == mob.getOwner());
    }
    /** It looks about for enemies it has not seen yet. */
    private void watch() {
        if (warned > 0 || HydeAge.hides(mob.ageTicks()) || !speaks()) return;
        Mob worst = null;
        for (Mob one : mob.level().getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(SPOTS), one -> one instanceof Enemy && one.isAlive() && !known.contains(one.getId())
                && (after(one) || one.getMaxHealth() >= GREAT)))
            if ((worst == null || one.getMaxHealth() > worst.getMaxHealth()) && !mob.isAlliedTo(one) && mob.hasLineOfSight(one)) worst = one;
        if (worst == null) return;
        known.add(worst.getId());
        if (known.size() > 48) known.remove(known.iterator().next());
        if (!likely(own().alarm)) return;
        warned = WARNS;
        Mob it = worst;
        Sight there = new Sight(Sight.Kind.BEAST, "", it.position(), it);
        quiet();
        if (own().warnsQuietly()) {
            say(0, () -> point(Sign.SHOW, there));
            say(56, () -> look(true));
        } else {
            say(0, () -> point(Sign.LOOK, there));
            say(18, () -> roar(it));
        }
    }
    /** At another of its owner's that it cannot stand. */
    public void growls() { act(HydeLife.Event.ROAR); }
    /** A tuft was pulled out of its coat: it turns its head from that, or roars at it. */
    public void plucked(boolean minds) { act(minds ? HydeLife.Event.ROAR : HydeLife.Event.REFUSED); }
    private boolean roar(LivingEntity at) {
        if (roared > 0) return true;
        // Going somewhere, or with somebody on its back, it goes on doing that and roars as it goes.
        if (mob.rider() != null || mob.movementState() != HydeMovementState.IDLE && mob.movementState() != HydeMovementState.SIT) {
            if (!speaks()) return false;
            mob.sign(Sign.ROAR, at, Vec3.ZERO);
        } else if (!act(HydeLife.Event.ROAR)) return false;
        roared = ROARS;
        return true;
    }
    /** An enemy of theirs is dead, by its jaws or its horns, or by the hand of whoever rides it. */
    private void felled(LivingEntity victim, boolean helped) {
        if (!mob.owned() || mob.down()) return;
        mob.felt(Scale.COURAGE, helped ? .5 : .25);
        if (helped) mob.felt(Scale.AGGRESSION, .4);
        if (roared > 0 || HydeAge.hides(mob.ageTicks())) return;
        double size = victim.getMaxHealth() >= GREAT ? 1.4 : victim.getMaxHealth() < 15 ? .5 : 1;
        if (roll() < Math.min(.95, own().triumph * size * (helped ? 1 : .5))) {
            say(12 + mob.getRandom().nextInt(helped ? 6 : 26), () -> roar(null));
            if (helped && likely(own().tends * .5)) say(80, () -> look(false));
        } else if (helped && looked == 0 && likely(own().tends * .5)) {
            looked = LOOKS;
            say(24, () -> look(false));
        }
    }
    private static boolean foe(LivingEntity one, HydeEntity mob) {
        return !(one instanceof Animal) && (one instanceof Enemy || mob.behaviour().foe() == one || one instanceof Mob other && mob.manners().after(other));
    }

    @SubscribeEvent static void died(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getSource().getEntity() == null) return;
        HydeEntity by = event.getSource().getEntity() instanceof HydeEntity own ? own
                : event.getSource().getEntity() instanceof Player player && player.getVehicle() instanceof HydeEntity under ? under : null;
        if (by != null && foe(victim, by)) by.manners().felled(victim, true);
        // the others that were at it with them
        if (victim instanceof Enemy && victim.getMaxHealth() >= GREAT)
            for (HydeEntity other : victim.level().getEntitiesOfClass(HydeEntity.class, victim.getBoundingBox().inflate(SPOTS), one -> one != by && one.behaviour().foe() == victim))
                other.manners().felled(victim, false);
    }
    @SubscribeEvent static void hurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide && player.getVehicle() instanceof HydeEntity under)
            under.manners().shaken(event.getNewDamage() / player.getMaxHealth());
    }
}
