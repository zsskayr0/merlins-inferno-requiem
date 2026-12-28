package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.TemperWord;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Manners;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sight;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sights;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sign;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightFigure;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.ArrayDeque;
import java.util.LinkedHashSet;
import java.util.Set;
import java.util.function.BooleanSupplier;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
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
 * What passes between a wyvern and its owner without an order: it looks back to see whether they are well, points out what it
 * likes and asks to be followed there, rolls for the joy of it, and roars at an enemy, standing or fallen. How often, and
 * which, is up to its personality and to how close they are (Manners). It never takes the reins: all of it is said with the
 * head, the voice and a roll that keeps to its way, and anything it is told to do comes first.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
final class WyvernManners {
    /** One thing it is about to do: after so many ticks, and then as soon as it can, for a while. */
    private record Beat(int after, BooleanSupplier act) {}
    private static final int PATIENCE = 50;
    /** Ticks between two looks of worry, two roars, two warnings; and since the last blow until it is at ease again. */
    private static final int LOOKS = 160, ROARS = 300, WARNS = 900, AT_EASE = 300;
    /** Blocks at which it sees an enemy, and at which its owner on foot is with it. */
    private static final double SPOTS = 48, WITH = 20;
    /** Health of one that is worth a roar whoever it is after. */
    private static final float GREAT = 40;
    /** Blocks under it that it rolls with at the least: the longest of its rolls sinks ten. */
    private static final double ROOM = 35;
    /** Asks for food about this often while it is hungry, in ticks. */
    private static final int PLEADS = 2400;
    private static final FlightFigure[] BARRELS = {FlightFigure.ROLL_BARREL, FlightFigure.ROLL_SNAP, FlightFigure.ROLL_CORKSCREW},
            TWISTS = {FlightFigure.ROLL_CORKSCREW, FlightFigure.ROLL_LAZY, FlightFigure.ROLL_BARREL, FlightFigure.ROLL_SNAP}, SNAPS = {FlightFigure.ROLL_SNAP}, LAZY = {FlightFigure.ROLL_LAZY};

    private final WyvernEntity mob;
    private final Sights sights;
    private final ArrayDeque<Beat> beats = new ArrayDeque<>();
    private final Set<Integer> known = new LinkedHashSet<>();
    private int waited, looked, roared, warned, show = -1, spin = -1, plead = PLEADS / 2;

    WyvernManners(WyvernEntity mob) {
        this.mob = mob;
        sights = new Sights(mob, Sights.delights(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, mob.kind().id())),
                one -> one instanceof Animal && !one.isBaby() && mob.vitals().hungry() && mob.huntingAllowed());
    }

    private Individuality its;
    private Manners own;
    private Manners own() {
        if (its != mob.individuality()) own = Manners.of(its = mob.individuality());
        return own;
    }
    private double roll() { return mob.getRandom().nextDouble(); }
    private boolean likely(double chance) { return roll() < Manners.by(mob.friendship(), chance); }
    /** Whoever it can say something to: on its back, or standing near it while it stands too. */
    private Player listener() {
        if (mob.rider() != null) return mob.rider();
        return !mob.flying() && mob.getOwner() instanceof Player owner && owner.isAlive() && !owner.isSpectator() && mob.distanceToSqr(owner) < WITH * WITH ? owner : null;
    }
    private boolean silenced() { return mob.breathing() || mob.blowing() || mob.veiled(); }

    // ---- once a tick

    void tick() {
        if (looked > 0) looked--;
        if (roared > 0) roared--;
        if (warned > 0) warned--;
        if (!mob.owned() || mob.down() || mob.isNoAi()) {
            beats.clear();
            return;
        }
        if (silenced()) beats.clear();
        tell();
        if (!beats.isEmpty()) {
            Beat next = beats.peek();
            if (++waited < next.after) return;
            boolean done = next.act.getAsBoolean();
            // the moment has gone by, and what was to follow with it
            if (!done && waited > next.after + PATIENCE) beats.clear();
            else if (done) beats.poll();
            if (done || beats.isEmpty()) waited = 0;
            return;
        }
        if ((mob.tickCount + mob.getId()) % 20 == 0) watch();
        boolean ease = mob.vitals().calmTicks() > AT_EASE && mob.behaviour().target() == null && !silenced();
        if (!ease) return;
        Player with = listener();
        if (with != null && attentive() && !mob.company.mourns()) {
            if (show < 0) show = own().nextShow(roll());
            if (--show < 0 && likely(own().shows)) show();
            if (mob.vitals().hungry() && --plead < 0) {
                plead = (int) (PLEADS * (.6 + roll()));
                plead();
            }
        }
        if (mob.flying() && beats.isEmpty() && !mob.company.mourns()) {
            if (spin < 0) spin = own().nextSpin(roll());
            if (--spin < 0 && roll() < own().spins && !spin()) spin = 60;
        }
    }
    /** Standing or going about with them, and not asleep or in the middle of something. */
    private boolean attentive() { return mob.flying() || mob.ground().free(); }
    private void say(int after, BooleanSupplier act) { beats.add(new Beat(after, act)); }
    /** Something more pressing than whatever it was about to do. */
    private void instead() {
        beats.clear();
        waited = 0;
    }

    // ---- it is not quite the one it was

    /** Blocks from which its owner notices, ticks after a fight until it is over, and those between two times they are told at the least. */
    private static final double NOTICED = 48;
    private static final int OVER = 100, SELDOM = 12000;
    /** The word its owner still knows it by, while that is another than it goes by; null when there is nothing to tell. */
    private TemperWord knownBy;
    private int seldom;
    enum Tells { NOTHING, WAITS, NOW }
    /** {@code same}: it is back to what they know. {@code fights}: it is in a fight. {@code wait}: ticks since they were last told are not enough yet. */
    static Tells tells(boolean same, boolean fights, int wait, boolean near) {
        return same ? Tells.NOTHING : fights || wait > 0 ? Tells.WAITS : near ? Tells.NOW : Tells.NOTHING;
    }
    /** What its life has made of it goes by another word now. */
    void differs(TemperWord was) { if (knownBy == null) knownBy = was; }
    /** Whoever it is now, nobody is to be told of it. */
    void known() { knownBy = null; }
    private void tell() {
        if (seldom > 0) seldom--;
        if (knownBy == null || mob.tickCount % 20 != 0) return;
        Player owner = mob.getOwner() instanceof Player one && one.level() == mob.level() && mob.distanceToSqr(one) < NOTICED * NOTICED ? one : null;
        switch (tells(knownBy == mob.individuality().shown(), mob.behaviour().target() != null || mob.vitals().calmTicks() < OVER, seldom, owner != null && !mob.down())) {
            case NOTHING -> knownBy = null;
            case WAITS -> { }
            case NOW -> {
                knownBy = null;
                seldom = SELDOM;
                if (mob.hasCustomName()) WyvernBehaviour.tell(owner, "differs", mob.getCustomName());
                else WyvernBehaviour.tell(owner, "differs_" + mob.kind().id());
                say(0, this::glances);
            }
        }
    }
    /** It looks at its owner and trills, if they are near enough for that. */
    private boolean glances() {
        Player with = listener();
        if (with == null) return true;
        if (mob.flying()) return mob.flight().gestures("rider_nudge");
        if (!mob.ground().free()) return false;
        mob.sign(mob.rider() != null ? Sign.RIDER : Sign.LOOK, mob.rider() != null ? null : with, Vec3.ZERO);
        mob.voice().say(WyvernVoice.TRILL);
        return true;
    }

    // ---- is all well?

    void mounted() {
        if (looked > 0 || !likely(own().tends)) return;
        looked = LOOKS;
        instead();
        say(14, () -> look(false));
    }
    /** They took a blow together, or one of them did: {@code share} of a life. */
    void shaken(double share) {
        Player with = listener();
        if (with == null || looked > 0 || share < .02) return;
        double worse = with.getHealth() < with.getMaxHealth() * .5F ? 1.6 : 1;
        if (!likely(own().tends * worse)) return;
        looked = LOOKS;
        instead();
        say(26, () -> look(true));
    }
    private boolean look(boolean worried) {
        Player with = listener();
        if (with == null) return true;
        if (mob.flying()) return mob.flight().gestures(worried ? "rider_worry" : roll() < .5 ? "rider_left" : roll() < .5 ? "rider_right" : "rider_glance");
        if (!mob.ground().free()) return false;
        if (mob.rider() != null) mob.sign(Sign.RIDER, null, Vec3.ZERO);
        else mob.sign(worried ? Sign.ASK : Sign.LOOK, with, Vec3.ZERO);
        if (worried || roll() < .4) mob.voice().say(WyvernVoice.QUESTION);
        return true;
    }
    private void plead() {
        say(0, () -> {
            if (mob.flying()) return mob.flight().gestures("rider_nudge");
            return look(true);
        });
    }

    // ---- look there

    private Vec3 going() {
        Vec3 going = mob.flying() ? mob.going() : Vec3.ZERO;
        double yaw = Vec.fromGameYaw(mob.getYRot());
        double[] f = Vec.heading(yaw, 0);
        return going.horizontalDistanceSqr() > .01 ? going : new Vec3(f[0], 0, f[2]);
    }
    private void show() {
        var flight = mob.flight().sim;
        boolean weary = mob.vitals().hungry() || flight.stamina < flight.capacity * .35;
        BlockPos home = weary && mob.home() != null && mob.home().dimension() == mob.level().dimension() ? mob.home().pos() : null;
        Sight sight = sights.find(own(), going(), home);
        if (sight == null) {
            show = 200; // it goes on looking about
            return;
        }
        double far = mob.position().distanceTo(sight.place()), off = off(sight);
        say(0, () -> point(Sign.SHOW, sight, sight.kind() == Sight.Kind.PREY ? null : roll() < .6 ? WyvernVoice.TRILL : WyvernVoice.QUESTION));
        say((int) (Sign.SHOW.seconds * 20) + 4, () -> look(false));
        if (sight.endless()) return;
        // whether they took it up is seen some way on
        boolean asks = mob.rider() != null && likely(own().leads);
        say(70, () -> {
            if (heeded(sight, far, off)) return rejoice(true);
            return !asks || point(Sign.LEAD, sight, roll() < .5 ? WyvernVoice.CALL : WyvernVoice.QUESTION);
        });
        if (asks) say(120, () -> !heeded(sight, far, off) || rejoice(true));
    }
    private boolean point(Sign sign, Sight sight, WyvernVoice.Line line) {
        if (sight.who() != null && !sight.who().isAlive()) return true;
        if (mob.flying() ? !mob.flight().minds((int) (sign.seconds * 20) + 6) : !mob.ground().free()) return false;
        mob.sign(sign, sight.who(), sight.at());
        if (line != null) mob.voice().say(line);
        return true;
    }
    /** Radians between the way they go and the thing it showed. */
    private double off(Sight sight) {
        Vec3 to = sight.place().subtract(mob.position()), going = going();
        return Math.abs(Vec.wrap(Math.atan2(to.z, to.x) - Math.atan2(going.z, going.x)));
    }
    /** They turned to it, or have come a good part of the way. */
    private boolean heeded(Sight sight, double far, double off) {
        return mob.rider() != null && heeded(far, off, mob.position().distanceTo(sight.place()), off(sight));
    }
    static boolean heeded(double far, double off, double farNow, double offNow) { return farNow < far && (off > .7 && offNow < .45 || farNow < far * .6); }
    private boolean rejoice(boolean heeded) {
        if (heeded) {
            mob.felt(Scale.CURIOSITY, .8);
            mob.felt(Scale.PLAY, .6);
            mob.felt(Scale.COMPANIONSHIP, .4);
        }
        if (mob.flying()) return mob.flight().gestures(mob.flight().mind.pick("air_joy"));
        mob.sign(Sign.ASK, mob.rider(), Vec3.ZERO);
        mob.voice().say(WyvernVoice.TRILL);
        return true;
    }

    // ---- for the joy of it

    private boolean spin() {
        var sim = mob.flight().sim;
        Player rider = mob.rider();
        if (sim.speed < 20 || sim.hover > .1 || sim.tuck.x > .25 || sim.supersonic || sim.stamina < sim.capacity * .5 || sim.figure() != null || mob.flight().height() < ROOM || mob.wallAhead(4)
                || !mob.flight().minds(80)) return false;
        var escort = mob.escort();
        FlightFigure[] all = switch (mob.personality()) {
            case BOLD -> BARRELS;
            case CURIOUS -> TWISTS;
            case AGGRESSIVE -> SNAPS;
            default -> LAZY;
        };
        // a heavy one takes its time over it, and among others it keeps to its own line
        FlightFigure figure = mob.kind() == WyvernSpecies.BOREAL ? FlightFigure.ROLL_LAZY : all[mob.getRandom().nextInt(all.length)];
        if (rider == null && escort != null) {
            if (!escort.idles() || mob.kind() == WyvernSpecies.BOREAL) return false;
            figure = FlightFigure.ROLL_SNAP;
        }
        int dir = mob.getRandom().nextBoolean() ? 1 : -1;
        if (rider != null) {
            if (rider.isUsingItem() || rider.getHealth() < rider.getMaxHealth() * .5F) return false;
            mob.rolls(figure, dir);
        } else if (!sim.perform(figure, dir)) return false;
        if (roll() < .5) say(70, () -> rejoice(false));
        return true;
    }

    // ---- enemies

    private boolean after(Mob one) {
        LivingEntity target = one.getTarget();
        return target != null && (target == mob || target == mob.rider() || target == mob.getOwner());
    }
    /** It looks about for enemies it has not seen yet. */
    private void watch() {
        if (warned > 0 || !WyvernAge.flies(mob.ageDays()) || silenced() || !attentive()) return;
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
        instead();
        if (own().warnsQuietly()) {
            say(0, () -> point(Sign.SHOW, there, WyvernVoice.QUESTION));
            say(56, () -> look(true));
        } else {
            say(0, () -> point(Sign.LOOK, there, null));
            say(18, () -> roar(it));
        }
    }
    private boolean roar(LivingEntity at) {
        if (roared > 0) return true;
        if (mob.flying()) {
            if (!mob.flight().gestures(mob.flight().mind.pick("air_roar"))) return false;
        } else if (mob.rider() == null) {
            if (!mob.ground().act("roar")) return false;
        } else {
            // on foot under a rider it goes on doing as it is told, and roars as it goes
            if (!mob.ground().free()) return false;
            mob.sign(Sign.ROAR, at, Vec3.ZERO);
            mob.voice().say(WyvernVoice.ROAR);
        }
        roared = ROARS;
        return true;
    }
    /** An enemy of theirs is dead, by its fire or its jaws, or by the hand of whoever rides it. */
    private void felled(LivingEntity victim, boolean helped) {
        if (!mob.owned() || mob.down()) return;
        mob.lives(dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Experience.DEFEND, 1);
        mob.felt(Scale.COURAGE, helped ? .5 : .25);
        if (helped) mob.felt(Scale.AGGRESSION, .4);
        if (roared > 0 || !WyvernAge.flies(mob.ageDays())) return;
        double size = victim.getMaxHealth() >= GREAT ? 1.4 : victim.getMaxHealth() < 15 ? .5 : 1;
        if (roll() < Math.min(.95, own().triumph * size * (helped ? 1 : .5))) {
            say(12 + mob.getRandom().nextInt(helped ? 6 : 26), () -> roar(null));
            if (helped && likely(own().tends * .5)) say(80, () -> look(false));
        } else if (helped && looked == 0 && likely(own().tends * .5)) {
            looked = LOOKS;
            say(24, () -> look(false));
        }
    }
    private static boolean foe(LivingEntity one, WyvernEntity mob) {
        return one instanceof Enemy || one == mob.behaviour().target() && !(one instanceof Animal) || one instanceof Mob other && mob.manners().after(other);
    }

    @SubscribeEvent static void died(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (victim.level().isClientSide || event.getSource().getEntity() == null) return;
        WyvernEntity by = event.getSource().getEntity() instanceof WyvernEntity own ? own
                : event.getSource().getEntity() instanceof Player player && player.getVehicle() instanceof WyvernEntity under ? under : null;
        if (by != null && foe(victim, by)) by.manners().felled(victim, true);
        // the others that were at it with them
        if (victim instanceof Enemy && victim.getMaxHealth() >= GREAT)
            for (WyvernEntity other : victim.level().getEntitiesOfClass(WyvernEntity.class, victim.getBoundingBox().inflate(SPOTS), one -> one != by && one.behaviour().target() == victim))
                other.manners().felled(victim, false);
    }
    @SubscribeEvent static void left(net.neoforged.neoforge.event.entity.player.PlayerEvent.PlayerLoggedOutEvent event) { WyvernTack.left(event.getEntity()); }
    @SubscribeEvent static void hurt(LivingDamageEvent.Post event) {
        if (event.getEntity() instanceof Player player && !player.level().isClientSide && player.getVehicle() instanceof WyvernEntity under)
            under.manners().shaken(event.getNewDamage() / player.getMaxHealth());
    }
}
