package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning.*;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightAir;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightCatch;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightEscort;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightMind;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightState;
import dev.zsskayr.merlins_inferno.network.WyvernFlightPayload;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.HashSet;
import java.util.Set;
import net.minecraft.Util;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * A wyvern on the wing, on the server. With a rider the flight itself is worked out on the rider's own machine, every frame,
 * and followed here (WyvernPilot sends a moment of it a tick); without one it is flown here. Its breath, its blows, what it
 * does with its attention and what all that costs are the server's either way.
 */
final class WyvernFlight {
    private static final double DT = .05, FASTEST = 165;
    /** Ticks without a word from the rider's machine before the animal looks after itself. */
    private static final int SILENCE = 12;
    private static final long NEVER = Long.MIN_VALUE / 2;

    private final WyvernEntity mob;
    FlightSim sim;
    FlightMind mind;
    private boolean flying, warned;
    private double aimYaw, aimPitch, floor;
    private int striking, bitten = -1, paying;
    private final Plunge plunge = new Plunge();
    private final Set<Entity> struck = new HashSet<>();
    /** Which flight this is. The rider's machine names the one it starts; a new name here overrules it. */
    private int id;
    private FlightState told;
    private int silent;
    /** When the rider's machine was last heard, and when the body was last put where it said; milliseconds. A server that falls behind makes up for its ticks in one go. */
    private long heard, placed;
    private boolean landed;
    /** Ticks left of coming up out of the dive it caught its rider in, until their machine takes it up. */
    private int rising;

    WyvernFlight(WyvernEntity mob) {
        this.mob = mob;
        tune(mob.kind().flight, 1, 1);
    }

    /** Its own body in the air. Breath kept by share, so a change of traits neither fills nor drains it. */
    void tune(FlightSpecies species, double thrift, double climbing) {
        double share = sim == null ? 1 : sim.stamina / sim.capacity;
        FlightSim old = sim;
        sim = new FlightSim(species, () -> mob.getRandom().nextDouble());
        if (old != null) {
            sim.t = old.t;
            sim.p = old.p;
            sim.v = old.v;
            sim.q = old.q;
            sim.hover = old.hover;
        }
        sim.guided = true;
        sim.stamina = sim.capacity * share;
        sim.thrift = thrift;
        sim.climbing = climbing;
        sim.recovery = old == null ? 0 : old.recovery;
        sim.ground = (x, z) -> floor;
        mind = new FlightMind(sim, mob.kind().library, () -> mob.getRandom().nextDouble(), mob::showGesture);
        minded();
    }
    /** What its own attention leans to, by the nature it has now. */
    void minded() { mind.nature = dev.zsskayr.merlins_inferno.entity.creature.manners.Manners.of(mob.individuality()).nature; }

    boolean flying() { return flying; }
    int id() { return flying ? id : 0; }
    double height() { return sim.p[1] - floor; }
    boolean diving() { return sim.tuck.x > .55 || sim.supersonic; }

    void begin(double yaw, double[] core, double ahead, double up) {
        start(1 + mob.getRandom().nextInt(1 << 20));
        silent = SILENCE; // until a rider's machine takes it up
        heard = NEVER;
        sim.t = mob.level().getGameTime() / 20.0;
        aimYaw = yaw;
        floor = mob.floorUnder(core[0], core[2]);
        sim.leap(core, yaw, ahead, up);
    }
    private void start(int name) {
        flying = true;
        id = name;
        warned = landed = false;
        striking = silent = 0;
        heard = placed = Util.getMillis();
        bitten = -1;
        told = null;
        aimPitch = 0;
        sim.awake = 1;
        sim.events.clear();
        mind.clear();
    }
    void stop() {
        flying = false;
        told = null;
        sim.drop();
    }

    // ---- flown by the rider's machine

    /** A moment of the flight as the rider has it. {@code down}: it has just come to the ground. */
    void told(int name, FlightState s, boolean down) {
        if (!s.sane()) return;
        double away = Math.hypot(Math.hypot(s.p[0] - mob.getX(), s.p[1] - mob.coreUp() - mob.getY()), s.p[2] - mob.getZ());
        if (!flying) {
            if (down || away > 12 || !mob.mayLeap()) return;
            start(name);
            sim.t = s.time;
            mob.flightBegan();
        } else if (name != id) return;
        long now = Util.getMillis();
        heard = now;
        if (away > within(silent, now - placed)) {
            overrule();
            return;
        }
        if (told != null) { // two in one tick: nothing that happened is lost
            s.happened |= told.happened;
            s.jolt = Math.max(s.jolt, told.jolt);
        }
        told = s;
        landed |= down;
    }
    /** Blocks it can have gone since it was last put anywhere, by the ticks or by the clock: with the server held up, the clock is what counts. */
    static double within(int ticks, long millis) { return FASTEST * Math.max(DT * ticks, millis / 1000.0) + FASTEST * DT * 2 + 6; }
    /** The rider's machine is somewhere it cannot be, or this one was moved: it starts again from here. */
    void overrule() {
        id = 1 + mob.getRandom().nextInt(1 << 20);
        told = null;
        landed = false;
        silent = 0;
        heard = placed = Util.getMillis();
        sim.p = of(mob.getX(), mob.getY() + mob.coreUp(), mob.getZ());
        mob.flightBegan();
        mob.tellRider(WyvernFlightPayload.RESET, id, sim.state());
    }

    /** Its own will. */
    FlightInput own(FlightInput input) {
        aimYaw = input.yaw();
        aimPitch = input.pitch();
        return input;
    }
    FlightInput own(double yaw, double pitch, boolean go, boolean brake, boolean sprint, double lift) {
        aimYaw = yaw;
        aimPitch = pitch;
        return new FlightInput(yaw, pitch, go, brake, sprint, false, 0, lift);
    }

    /** The keys that are the server's to answer: the strike out of a dive, the bite and the fire. */
    void deeds(Player rider, HydeInputBuffer inputs, long now) {
        var sample = inputs.poll(now, mob.getYRot(), true, false);
        if (!inputs.fresh(now)) return;
        // the fire lasts as long as its key is held, and comes back after whatever broke into it
        boolean breath = sample.intent().toggleGlide() || mob.kind().walls() && sample.charge();
        if (breath || mob.blowing() && !breathing() && (mind.now() == null || mind.age() > .6)) mob.breathe(breath);
        // with a side held, the one that can throws itself that way instead
        if (mob.kind().charges() && WyvernAge.fights(mob.ageDays()) && sample.charge() && diving() && striking <= 0 && !(sim.k.swings() && sample.intent().strafe() != 0)) {
            striking = 22;
            struck.clear();
            mind.react("air_strike");
            if (sim.k.swings()) mob.playSound(ModSounds.WYVERN_AIR_BLADE.get(), 2.5F, mob.voice().pitch());
        }
        if (mob.kind().vanishes() && sample.charge()) mob.vanish(rider);
        if (sample.bite()) bite();
    }
    void bite() {
        if (bitten >= 0) return;
        double off = wrap(aimYaw - yawOf(sim.axes()[2]));
        mind.play(off > .35 ? "bite_air_left" : off < -.35 ? "bite_air_right" : aimPitch < -.4 ? "bite_air_down" : mind.pick("air_bite"));
        bitten = 7;
    }
    /** An act of the air, unless its breath is in the way. */
    void shows(String pool) { if (flying && !breathing()) mind.play(mind.pick(pool)); }
    /** One it means for somebody. Only when it is not at anything that matters more: false, and it may try again. */
    boolean gestures(String name) {
        if (!minds(0)) return false;
        mind.play(name);
        mind.hush(2.5);
        return true;
    }
    /** Nothing has its attention but what it does to pass the time, and for so many ticks it finds nothing else to do. */
    boolean minds(int ticks) {
        if (!flying || breathing() || striking > 0 || sim.figure() != null || !mind.idle()) return false;
        mind.hush(ticks / 20.0);
        return true;
    }
    boolean breathe() {
        // fire can be blown while it is still being thrown; the rest have to wait for the end of that
        boolean fire = mob.kind().breath.fire() && mob.blowing();
        if (breathing() || (sim.bolting() ? !fire : told != null && told.has(FlightState.BOLT))) return false;
        mind.react("air_breath");
        mob.voice().say(WyvernVoice.CHARGE);
        return true;
    }
    /** From the breath it draws to the last of the flame. */
    boolean breathing() { return flying && mind.now() != null && mind.now().startsWith("fire"); }
    boolean flaming() {
        String act = mind.now();
        if (act == null || !act.startsWith("fire") || mind.age() <= mob.kind().draws()) return false;
        var g = mob.kind().library.gesture(act);
        return g.held() || mind.age() < g.seconds() - SPENT;
    }

    // ---- one tick of it

    void tick(Player rider) {
        mind.alone = rider == null;
        mind.holding = mob.blowing();
        pay(rider);
        if (!flying) return; // it gave its last
        plunge();
        boolean flees = rider != null && mob.escaping(), led = rider != null && !flees && (told != null || ++silent < SILENCE || Util.getMillis() - heard < SILENCE * 50);
        if (rider == null) sim.awake = 1;
        if (led) {
            if (told == null) { // late: whatever is under way goes on meanwhile
                strikes();
                return;
            }
            silent = 0;
            placed = Util.getMillis();
            FlightState s = told;
            told = null;
            boolean before = sim.bolting(); // the rider's machine throws it; the fire and the cost are here
            boolean aside = sim.dodging();
            sim.follow(s);
            if (!aside && sim.dodging()) mob.dodged();
            if (!before && sim.bolting()) {
                sim.stamina = Math.max(0, sim.stamina - BOLT_COST * mob.effortCost());
                mind.play(BOLT);
                mob.reveal();
                mob.voice().say(WyvernVoice.CHARGE);
            }
            aimYaw = s.gazeYaw;
            aimPitch = s.gazePitch;
            place(new Vec3(s.p[0], s.p[1] - mob.coreUp(), s.p[2]));
            floor = mob.floorUnder(sim.p[0], sim.p[2]);
            mind.tick(DT);
            for (FlightSim.Event event : FlightSim.Event.values()) if ((s.happened & 1 << event.ordinal()) != 0) happened(event, s.jolt * 20);
            if (!flying) return;
            mob.sendFlight(s);
            strikes();
            if (landed && flying) mob.touchDown();
            return;
        }
        // something may have moved it since: a command, a portal
        sim.p = of(mob.getX(), mob.getY() + mob.coreUp(), mob.getZ());
        floor = mob.floorUnder(sim.p[0], sim.p[2]);
        sim.wind = FlightAir.under(mob.level().getRainLevel(1), mob.level().getThunderLevel(1));
        sim.storm = mob.storm();
        sim.spirit = mob.spirit();
        Player falling = rider == null ? mob.falling() : null;
        boolean fetches = falling != null && mob.behaviour().escape().after() == falling; // from where they stand, and not out of the air
        if (falling == null) {
            steady = null;
            waited = 0;
        } else {
            // told by fits and starts: now nothing, now two ticks at once
            Vec3 going = falling.getKnownMovement().scale(20);
            theirs = of(going.x, going.y, going.z);
            steady = steady == null ? theirs : mad(steady, mad(theirs, steady, -1), .35);
            if (FlightCatch.flies(steady)) theirs = steady;
        }
        boolean got = false;
        if (rising > 0) rising--;
        sim.most = sim.throwsTo = Double.MAX_VALUE;
        sim.flare = 0;
        FlightInput input = rider == null ? falling == null ? mob.wish() : null : flees ? mob.behaviour().escape().steer(sim) : rising > 0 ? carried == null ? FlightCatch.rise(sim) : FlightCatch.onward(carried) : own(yawOf(sim.axes()[2]), 0, false, height() < 30, false, 0);
        WyvernFetch thrown = rider == null && falling == null && mob.behaviour().fetch().chases() ? mob.behaviour().fetch() : null;
        if (thrown != null) input = new FlightInput(yawOf(sim.axes()[2]), .1, true, false, false, false, 0, 1);
        WyvernStoop stoops = rider == null && falling == null && thrown == null ? mob.behaviour().stoops() : null;
        if (stoops != null) input = new FlightInput(yawOf(sim.axes()[2]), 0, true, false, false, false, 0, 1);
        FlightEscort escort = rider == null && falling == null ? mob.escort() : null;
        if (escort != null && escort.throwsItself() && !breathing() && sim.stamina > BOLT_COST * mob.effortCost() && sim.bolt(escort.spurred())) {
            escort.thrown();
            sim.stamina -= BOLT_COST * mob.effortCost();
            mind.play(BOLT);
            mob.voice().say(WyvernVoice.CHARGE);
        }
        for (int i = 0; i < 3 && !got; i++) {
            double[] before = sim.p;
            double breath = sim.stamina;
            if (falling != null) got = after(falling, i / 60.0, fetches);
            else if (thrown != null && thrown.chases()) thrown.takes(sim, i / 60.0, floor + mob.coreUp(), DT / 3);
            else if (stoops != null) stoops.stoop(sim, i / 60.0, floor + mob.coreUp(), DT / 3);
            else sim.step(input, DT / 3);
            if (rider != null && rising > 0 && carried != null) FlightCatch.keep(sim, len(carried), DT / 3);
            if (escort != null) escort.hold(sim, breath, DT / 3);
            FlightRoom.carry(mob.level(), mob, sim, before, DT / 3);
        }
        if (got && fetches) {
            carried = null;
            FlightCatch.lift(sim, WyvernEscape.PACE);
        } else if (got) {
            carried = FlightCatch.goOn(sim, theirs, floor + mob.coreUp()) ? sim.v.clone() : null;
            if (carried == null) FlightCatch.pullOut(sim, floor + mob.coreUp());
        }
        mind.tick(DT);
        place(new Vec3(sim.p[0], sim.p[1] - mob.coreUp(), sim.p[2]));
        FlightState state = sim.state();
        for (FlightSim.Happening h : sim.events) {
            happened(h.event(), h.strength());
            state.happened |= 1 << h.event().ordinal();
        }
        sim.events.clear();
        if (!flying) return; // the crash was the end of it
        state.jolt = sim.jolt();
        mob.sendFlight(state);
        strikes();
        if (falling != null) {
            if (got) mob.seize(falling);
            return;
        }
        // open water is no perch, unless there is nothing left to stay up with
        if (sim.hover > .6 && height() < mob.coreUp() + 1.8 && input.lift() <= 0 && (sim.spent() || mob.dryUnder())) mob.touchDown();
    }
    /** A moment of going after somebody in the air, this many seconds into the tick. True once it has them. */
    private boolean after(Player falling, double late, boolean fetches) {
        Vec3 at = falling.position().add(new Vec3(theirs[0], theirs[1], theirs[2]).scale(late));
        aimYaw = yawOf(sim.axes()[2]);
        // whoever stands on the ground it takes going by over their head, as low as it comes
        double low = floor + mob.coreUp() + FlightCatch.LOW + .6;
        double[] back = of(at.x, fetches ? Math.max(at.y - .4, low) : at.y - .4, at.z);
        if (FlightCatch.under(sim, back)) waited += DT / 3;
        return FlightCatch.chase(sim, back, theirs, floor + mob.coreUp(), waited, DT / 3);
    }
    /** How the one it is after flies, blocks a second; and the same once it has taken them on that way, null when it had to come out of a fall. */
    private double[] theirs, steady, carried;
    private double waited;
    /** Somebody got on its back as it flew by or hung there: it goes on as it was going, or up a little if it was going nowhere. */
    void boarded() {
        carried = sim.hover < .3 && len(sim.v) > 12 ? sim.v.clone() : null;
        sim.flare = 0;
        caught();
    }
    /** They are on its back: it comes up out of the dive, and their machine has it from here. */
    void caught() {
        rising = 40;
        told = null;
        silent = SILENCE;
        heard = NEVER;
        if (carried == null) return;
        FlightState on = sim.state();
        on.v = carried;
        mob.tellRider(WyvernFlightPayload.CARRY, id, on);
    }
    /** It has taken them far enough by itself: it goes on as it is until their machine has it. */
    void handOver() {
        rising = 0;
        told = null;
        silent = SILENCE;
        heard = NEVER;
    }
    /** Wings in and going down: the air screams, once a dive. */
    private void plunge() {
        if (plunge.tick(sim.tuck.x, -sim.v[1], sim.speed)) mob.playSound(ModSounds.WYVERN_DIVE.get(), 4, mob.voice().pitch());
    }
    private void strikes() {
        if (striking > 0) {
            striking--;
            double damage = mob.kind().might.strike() + mob.kind().might.perSpeed() * sim.speed;
            if (sim.k.swings()) mob.cutThrough(struck, damage);
            else mob.strikeThrough(struck, damage);
        }
        if (bitten >= 0 && bitten-- == 0) mob.bite();
        // let go of before it had breathed: it was a tap, and the tail answers it
        if (mob.kind().breath.spring() && breathing() && !mob.blowing() && !mind.now().equals(BOLT) && mind.age() <= mob.kind().draws() + DT) {
            mind.play(mind.pick("air_thorns"));
            mob.loose();
        }
        // with the key still held, the fire that threw it goes on as any other
        if (mob.kind().breath.fire() && mob.blowing() && BOLT.equals(mind.now()) && mind.age() >= mob.kind().library.gesture(BOLT).seconds() - SPENT - DT) mind.goOn("air_breath");
        if (flaming()) mob.burn(!mind.now().equals(BOLT));
    }
    private void place(Vec3 to) {
        Vec3 from = mob.position();
        mob.setPos(to);
        mob.setOnGround(false);
        mob.setDeltaMovement(to.subtract(from));
        double[] f = sim.axes()[2];
        if (Math.hypot(f[0], f[2]) > .15) mob.setYRot(toGameYaw(yawOf(f)));
        mob.setXRot((float) -Math.toDegrees(Math.asin(clamp(f[1], -1, 1))));
    }

    /** From Friends on it goes past its breath and pays with its life; only the Bonded all the way. */
    private void pay(Player rider) {
        boolean bonded = mob.lastsToTheEnd();
        sim.driven = rider != null && mob.driven();
        if (sim.owed > 0 && sim.driven) {
            paying++;
            float due = (float) (sim.owed * LIFE_PER_BREATH * (1 + paying / (double) LIFE_GROWS_OVER));
            if (!bonded || mob.getHealth() > due) mob.setHealth(Math.max(1, mob.getHealth() - due));
            else mob.lastFlight();
        } else if (sim.stamina > 5) paying = 0;
        sim.owed = 0;
        if (sim.stamina <= 0 && !warned && rider != null) {
            warned = true;
            WyvernBehaviour.tell(rider, "winded");
            mob.voice().say(WyvernVoice.TIRED);
        } else if (sim.stamina > 8) warned = false;
    }

    private void happened(FlightSim.Event event, double strength) {
        switch (event) {
            case BOOM -> { if (!breathing()) mind.react("air_boom"); }
            case BLACKOUT -> mind.play("rider_worry");
            case WAKE -> mind.play("joy_call");
            case SCRAPE -> {
                mind.react("air_hurt");
                mob.crash(Math.min(strength, 90));
            }
            default -> { }
        }
    }

    /** A blow in the air throws it aside. {@code side} 1 when it came from its left. */
    void knocked(double side, double share) {
        if (mob.slips()) return;
        if (sim.k.swings() && !mob.ridden() && sim.stamina > 2 * DODGE_COST && mob.getRandom().nextBoolean()
                && sim.dodge(side > 0 || side == 0 && mob.getRandom().nextBoolean() ? 1 : -1)) {
            mob.dodged();
            return;
        }
        if (!breathing()) mind.react(side > 0 ? "air_hurt_left" : side < 0 ? "air_hurt_right" : "air_hurt");
        mind.hurt = 1;
        if (sim.k.steady()) return; // felt, and no more
        double k = Mth.clamp(share * 10, .2, 1);
        double[] shove = scale(sim.axes()[0], side * 6 * k);
        sim.v = mad(sim.v, shove, 1);
        sim.w = of(sim.w[0], sim.w[1], sim.w[2] - side * 1.6 * k);
        FlightState told = new FlightState();
        told.v = shove;
        told.w = of(0, 0, -side * 1.6 * k);
        mob.tellRider(WyvernFlightPayload.SHOVE, id, told);
    }
}
