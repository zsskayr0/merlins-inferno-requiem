package dev.zsskayr.merlins_inferno.client.wyvern;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.HydeControls;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.wyvern.FlightRoom;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernLibrary;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightAir;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightBreath;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightCatch;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightFigure;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightHands;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightState;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightTurn;
import dev.zsskayr.merlins_inferno.network.WyvernFlightPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The flight of the wyvern under this player, worked out here and now: every frame, from the keys and the view as they are,
 * against the blocks as they are. The server is told a moment of it a tick and answers for everything else.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class WyvernPilot {
    /** Ticks the server has to take up a flight begun here, or to agree on which one it is. */
    private static final int PATIENCE = 40;
    /** The leap: blocks a second up, and ahead from a stand. */
    private static final double SPRING = 8, AHEAD = 6;
    /** Seconds after it in which it climbs, whatever the view says. */
    private static final double RISE = .9;

    private static WyvernPilot now;
    private static final RandomSource RANDOM = RandomSource.create();

    private final WyvernEntity mob;
    private final FlightSim sim;
    private final FlightHands hands = new FlightHands();
    private final FlightBreath breath = new FlightBreath();
    private int id, unheard, landedFor = -1;
    private boolean known, active, cruising, kept, free, driven, running;
    private double aimYaw, aimPitch, floor, leapt;
    private double[] slack = {0, 0, 0};
    private FlightRoom.Ahead ahead;

    private WyvernPilot(WyvernEntity mob, int id) {
        this.mob = mob;
        this.id = id;
        var sheet = mob.traitSheet();
        sim = new FlightSim(mob.tuned(), RANDOM::nextDouble);
        sim.guided = true;
        sim.thrift = sheet.multiplier(CreatureStat.LOCOMOTION_COST);
        sim.climbing = sheet.multiplier(CreatureStat.CLIMB_COST);
        sim.stamina = Math.min(sim.capacity, mob.mountStamina());
        sim.ground = (x, z) -> floor;
    }

    // ---- once a tick

    static void tick(Minecraft mc, WyvernEntity mob, boolean active, boolean cruising, boolean kept, boolean free, boolean jump, boolean struck, boolean blown) {
        if (now != null && now.mob != mob) leave();
        if (mob.escaping()) { // it has the reins itself
            leave();
            return;
        }
        if (now == null) {
            if (mob.flightId() != 0 && mob.track().ready() && mob.moment() != null) now = takenUp(mob);
            else if (jump && mob.flightId() == 0 && !mob.flying()) now = leap(mc, mob);
            if (now == null) return;
        }
        now.active = active;
        now.cruising = cruising;
        now.kept = kept;
        now.free = free;
        if (!now.answered()) {
            leave();
            return;
        }
        if (struck) now.figure();
        // the same key at speed: the breath throws it. What that costs, and the fire, are the server's
        if (blown && now.sim.stamina >= WyvernTuning.BOLT_COST * mob.effortCost()) now.sim.bolt();
        now.tell();
    }
    /** Nobody of ours is on its back any more, or the flight is over: it goes on as the server says. */
    static void leave() {
        if (now == null) return;
        now.mob.handBack();
        now = null;
    }

    private static WyvernPilot leap(Minecraft mc, WyvernEntity mob) {
        Vec3 core = mob.core();
        double[] at = {core.x, core.y, core.z};
        String clip = mob.clip().name(), no = mob.mountStamina() <= 4 || clip.equals("land_tired") ? "winded"
                : !FlightRoom.clear(mob.level(), mob, at, 2) ? "no_room" : null;
        if (!mob.isAlive() || mob.down() || mob.kind().library.pool("stunned").contains(clip)) return null;
        if (no != null) {
            mc.player.displayClientMessage(Component.translatable("message.merlins_inferno.wyvern." + no), true);
            return null;
        }
        WyvernPilot own = new WyvernPilot(mob, 1 + RANDOM.nextInt(1 << 20));
        own.sim.t = own.leapt = mob.level().getGameTime() / 20.0;
        // from a stand it only goes up and stays there; run or asked ahead, it is off
        own.running = mob.pace() > 5;
        own.sim.leap(at, fromGameYaw(mob.getYRot()), own.running || mc.options.keyUp.isDown() ? Math.max(AHEAD, mob.pace()) : 2, SPRING);
        own.begin();
        return own;
    }
    /** It took its rider out of the air just now: it comes up first, whatever the view says. */
    static boolean caught;
    /** The way its rider flew when it took them, blocks a second: it keeps to that speed at first, whatever is pressed but the brake. */
    static double[] carried;
    private double pace, keeps;
    static void goesOn(double[] way) {
        caught = true;
        carried = way;
    }
    /** The server put it in the air by itself: it walked off a cliff, or caught its rider in the air. */
    private static WyvernPilot takenUp(WyvernEntity mob) {
        WyvernPilot own = new WyvernPilot(mob, mob.flightId());
        own.known = true;
        // out of a dive the last that was told is what counts, not the moment that is being played back
        own.sim.follow(caught && mob.track().last() != null ? mob.track().last() : mob.moment());
        own.leapt = caught && carried == null ? own.sim.t : -9;
        own.running = caught;
        if (caught && carried != null) {
            own.pace = len(carried);
            own.keeps = own.sim.t + FlightCatch.KEEPS;
        }
        carried = null;
        if (caught) own.slack = own.behind(mob);
        caught = false;
        own.begin();
        return own;
    }
    /** How far where it is drawn is from where it is, eased away over the next moments. */
    private double[] behind(WyvernEntity mob) {
        double[] off = mad(mob.moment().p, sim.p, -1);
        return len(off) > 14 ? of(0, 0, 0) : off;
    }
    private void begin() {
        aimYaw = yawOf(sim.axes()[2]);
        floor = mob.floorUnder(sim.p[0], sim.p[2]);
        mob.takeOver(sim, this::corrected);
    }

    /** Whether the server still has it in this flight. */
    private boolean answered() {
        if (!mob.isAlive() || mob.isRemoved()) return false;
        int there = mob.flightId();
        if (there == id) {
            known = true;
            unheard = 0;
            return true;
        }
        return !(known && there == 0) && ++unheard < PATIENCE;
    }
    private void corrected(WyvernFlightPayload told) {
        double[] was = sim.p;
        if (told.kind() == WyvernFlightPayload.SHOVE) {
            if (told.flight() != id) return;
            sim.v = mad(sim.v, told.state().v, 1);
            sim.w = mad(sim.w, told.state().w, 1);
        } else if (told.kind() == WyvernFlightPayload.RESET) {
            id = told.flight();
            known = false;
            unheard = 0;
            landedFor = -1;
            sim.follow(told.state());
            slack = mad(slack, mad(was, sim.p, -1), 1);
            if (len(slack) > 6) slack = of(0, 0, 0);
        } else if (told.kind() == WyvernFlightPayload.PLAY) {
            // not while its rider is busy with it, and never near the ground
            FlightFigure[] all = FlightFigure.values();
            int which = told.flight() >> 1;
            if (which >= 0 && which < all.length && sim.calm > 1 && sim.tuck.x < .3 && !sim.bolting() && !driven && sim.p[1] - floor > 20)
                sim.perform(all[which], (told.flight() & 1) != 0 ? 1 : -1);
        }
    }

    private void tell() {
        var level = mob.level();
        sim.wind = FlightAir.under(level.getRainLevel(1), level.getThunderLevel(1));
        sim.storm = mob.storm();
        sim.spirit = mob.spirit();
        // its breath is the server's to count; here it is only carried on between two words about it
        double breath = mob.mountStamina();
        if (breath <= 0 || Math.abs(breath - sim.stamina) > 1.5) sim.stamina = Math.min(sim.capacity, breath);
        sim.driven = mob.driven();
        sim.owed = 0;
        sim.recovery = mob.glideRest();
        ahead = hands.landing() ? null : FlightRoom.ahead(level, mob, sim);

        FlightState s = sim.state();
        for (FlightSim.Happening h : sim.events) s.happened |= 1 << h.event().ordinal();
        sim.events.clear();
        s.jolt = sim.jolt();
        mob.happened(s);
        if (landedFor >= 0 && ++landedFor < 20) return; // it is down, and the server is about to say so
        boolean down = landedFor < 0 && touching;
        landedFor = down ? 0 : -1;
        touching = false;
        PacketDistributor.sendToServer(new WyvernFlightPayload(mob.getId(), down ? WyvernFlightPayload.LANDED : WyvernFlightPayload.MOMENT, id, s));
    }

    /** The held keys choose the figure; none held, anything goes. In a dive the same key is the strike, which is the server's. */
    private void figure() {
        if (mob.kind().vanishes() || mob.kind().walls()) return; // its key is for something else, and the server's
        var o = Minecraft.getInstance().options;
        boolean left = o.keyLeft.isDown(), right = o.keyRight.isDown();
        if (sim.k.swings() && left != right && sim.hover < .4) { // one that can throws itself aside, at any speed; what that costs is the server's
            if (sim.stamina >= WyvernTuning.DODGE_COST * mob.effortCost()) sim.dodge(right ? 1 : -1);
            return;
        }
        if (sim.tuck.x > .55 || sim.supersonic) return;
        int dir = left ? -1 : right ? 1 : RANDOM.nextBoolean() ? 1 : -1;
        FlightFigure[] some = left || right ? new FlightFigure[]{FlightFigure.ROLL_SNAP, FlightFigure.ROLL_BARREL, FlightFigure.ROLL_LAZY, FlightFigure.KNIFE_EDGE}
                : HydeControls.SPRINT.isDown() ? new FlightFigure[]{FlightFigure.LOOP, FlightFigure.IMMELMANN}
                : HydeControls.WALK.isDown() ? new FlightFigure[]{FlightFigure.SPLIT_S, FlightFigure.ROLL_CORKSCREW}
                : o.keyDown.isDown() ? new FlightFigure[]{FlightFigure.STALL_TURN} : FlightFigure.values();
        int first = RANDOM.nextInt(some.length);
        for (int i = 0; i < some.length; i++) if (sim.perform(some[(first + i) % some.length], dir)) return;
    }

    /** The heading it was asked for, which it may swing past before it settles. */
    static double heading() { return now.aimYaw - now.sim.aside(); }
    /** The view steers it just now. */
    static boolean steering() { return now != null && !now.free; }
    /** Off the ground, or just told to be. */
    static boolean flying(WyvernEntity mob) { return now != null && now.mob == mob || mob.flying(); }
    /** Driven on, by the key or by its own fire. */
    static boolean driving() { return now != null && (now.driven || now.sim.bolting()); }

    // ---- once a frame

    private boolean touching;

    @SubscribeEvent(priority = EventPriority.HIGHEST) static void frame(RenderFrameEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (now == null || mc.level == null || mc.player == null || mc.isPaused()) return;
        if (mc.player.getVehicle() != now.mob || now.mob.isRemoved()) leave();
        else now.fly(mc, clamp(event.getPartialTick().getGameTimeDeltaTicks() / 20.0, 0, .25));
    }
    /** How far to a side it can be asked to turn at once. Past half a turn it would come round by the other side. */
    private static final double FURTHEST = 2.1;
    private double asked = Double.NaN;
    private void rein(net.minecraft.world.entity.player.Player rider) {
        double[] f = sim.axes()[2];
        if (sim.figure() != null || Math.hypot(f[0], f[2]) < .15) {
            asked = Double.NaN;
            return;
        }
        double off = wrap(fromGameYaw(rider.getYRot()) - yawOf(f));
        if (Double.isNaN(asked)) asked = off; // it may well start out looking back
        double most = Math.max(FURTHEST, Math.abs(asked));
        boolean round = Math.abs(asked) > 1.5 && Math.abs(off) > 1.5 && off * asked < 0;
        if (Math.abs(off) > most || round) {
            double held = Math.copySign(most, Math.abs(asked) > 1.5 ? asked : off);
            float back = (float) -Math.toDegrees(wrap(held - off));
            rider.setYRot(rider.getYRot() + back);
            rider.yRotO += back;
            off = held;
        }
        asked = off;
    }
    private double ridden = Double.NaN;
    /** On a trip the view is the rider's own, and goes round with the animal as on any seat. */
    private void carry(net.minecraft.world.entity.player.Player rider) {
        double[] f = sim.axes()[2];
        if (sim.figure() != null || Math.hypot(f[0], f[2]) < .15) {
            ridden = Double.NaN;
            return;
        }
        double yaw = yawOf(f);
        if (!Double.isNaN(ridden)) {
            float by = (float) -Math.toDegrees(wrap(yaw - ridden));
            rider.setYRot(rider.getYRot() + by);
            rider.yRotO += by;
        }
        ridden = yaw;
    }
    /** Whether the rider's hands are on the keys, and not in a menu. */
    private boolean hands(Minecraft mc) { return active && mc.screen == null; }
    private double side(Minecraft mc) { return hands(mc) ? (mc.options.keyRight.isDown() ? 1 : 0) - (mc.options.keyLeft.isDown() ? 1 : 0) : 0; }
    private final FlightTurn turn = new FlightTurn();
    /** The side keys turn it, and the view with it unless that is free; hanging in the air they only shift it. False when there is no turning it. */
    private boolean turn(Minecraft mc, double dt) {
        double[] f = sim.axes()[2];
        if (sim.figure() != null || sim.hover > .5 || Math.hypot(f[0], f[2]) < .15) return false;
        var rider = mc.player;
        double aim = free ? aimYaw : fromGameYaw(rider.getYRot()), by = wrap(turn.step(aim, yawOf(f), side(mc), dt) - aim);
        if (free) aimYaw += by;
        else {
            float turned = (float) -Math.toDegrees(by);
            rider.setYRot(rider.getYRot() + turned);
            rider.yRotO += turned;
        }
        return true;
    }
    private void fly(Minecraft mc, double dt) {
        boolean trip = WyvernTrip.under(mob);
        if (trip) carry(mc.player);
        else ridden = Double.NaN;
        sim.gentle = !trip;
        if (trip) asked = Double.NaN;
        if (trip || !turn(mc, dt)) turn.end();
        if (!trip && !free) {
            rein(mc.player);
            aimYaw = fromGameYaw(mc.player.getYRot());
            // nobody watching the way, it comes level: left climbing it would tire, left diving it would strike the ground
            aimPitch = hands(mc) ? -Math.toRadians(mc.player.getXRot()) : aimPitch * Math.exp(-dt * 1.5);
        } else asked = Double.NaN;
        var o = mc.options;
        boolean on = hands(mc), back = on && !WyvernControls.cruises(mob), walk = on && !trip && HydeControls.WALK.isDown(), up = on && !trip && HydeControls.SPRINT.isDown(), drive = (on ? o.keyJump.isDown() : kept && !trip) && (!trip || WyvernTrip.hurries(sim));
        driven = drive && sim.hover < .5;
        // it cruises with those at its side; driven on it goes as fast as it can, and a trip has its own pace
        sim.most = trip || drive || sim.bolting() ? Double.MAX_VALUE : WyvernTrip.common();
        double side = side(mc);
        // in a cruise it minds its own breath, unless it is driven on by hand
        boolean easy = breath.eases(sim.stamina / sim.capacity) && !trip && !drive;
        var keys = new FlightHands.Keys(cruising && !easy || on && o.keyUp.isDown(), back && (o.keyDown.isDown() || HydeControls.BRAKE.isDown()), drive, walk, up, side * sim.hover, back && o.keyDown.isDown());
        floor = mob.floorUnder(sim.p[0], sim.p[2]);
        int n = Math.max(1, (int) Math.ceil(dt * 60));
        for (int i = 0; i < n && dt > 0; i++) {
            double h = dt / n;
            sim.awake = 1; // no turn is too hard for its rider: nobody faints
            double[] before = sim.p;
            if (trip) {
                var reins = WyvernTrip.steer(sim, drive, h);
                keys = reins.keys();
                aimYaw = reins.yaw();
                aimPitch = reins.pitch();
            }
            FlightInput in = hands.ask(keys, aimYaw, aimPitch, sim, sim.p[1] - floor - mob.coreUp() + 1.6, h);
            double since = sim.t - leapt;
            if (since < RISE && !walk) in = new FlightInput(in.yaw(), Math.max(in.pitch(), .45), running || in.go(), false, in.sprint(), false, in.side(), Math.max(in.lift(), .8));
            if (ahead != null && !hands.landing() && sim.hover < .5) in = ahead.bend(in);
            sim.step(in, h);
            if (in.brake() || trip) keeps = 0;
            if (sim.t < keeps) FlightCatch.keep(sim, pace, h);
            boolean down = FlightRoom.carry(mob.level(), mob, sim, before, h);
            touching |= since > .5 && lands(down, drive || up);
        }
        slack = scale(mad(slack, of(0, 1, 0), -sim.hop), Math.exp(-dt * 7));
        sim.hop = 0;
        mob.frame(sim.state(), slack);
    }
    /** Whether this is it coming to stand on something, and not just brushing over it. */
    private boolean lands(boolean down, boolean rising) {
        boolean spent = sim.spent();
        if (sim.figure() != null || sim.blackout > 0 || !spent && !mob.dryUnder()) return false;
        double low = sim.p[1] - floor - mob.coreUp();
        if (hands.landing() || spent) return sim.speed < 20 && (down || low < (sim.hover > .5 ? 1.6 : .6));
        return down && !rising && sim.speed < 9;
    }
}
