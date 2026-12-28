package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.client.scene.Duets;
import dev.zsskayr.merlins_inferno.client.HydeControls;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sign;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernLibrary;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightAir;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightBody;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightState;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Gestures;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.nest.EggBirth;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;

/**
 * One wyvern as it is drawn: on the ground the clips the server named, in the air the springs of FlightBody fed with the
 * moments of the flight, and over both the face, the fading from one to the other and the wing skin. Brought up to date once
 * a frame by whoever needs it first: the camera, its rider or its own renderer.
 */
public final class WyvernAnimator implements WyvernEntity.FlightListener {
    /** Where along the model's length the point it turns about in the air is. */
    private static final double TURNS = -3;
    /** How fast its breath and its anger light its eyes. */
    private static final double GLOW = 6;
    private static final String[] SPINES = {"top_hand_L", "top_hand_R", "wing_hand_L", "wing_hand_R"}, THORNS = {"tail_8", "tail_10", "tail_12", "tail_14"};

    private final WyvernEntity mob;
    /** Its body, and the grown one's: every pose is made on that one, and made to fit at the very end. */
    private WyvernModel model, adult;
    /** How far it is on its feet, and how far its eyes are shut by the face it makes. */
    private double firm = 1, asleep;
    private Gestures.Layers acts;
    private FlightBody body = new FlightBody();
    private double last = Double.NaN;
    private boolean flying, begun;
    private int clipSerial = -1, gestureSerial = -1, ticked = -1;
    private WyvernLibrary.Clip clip;
    private double clipTime;
    private double[][] shown, from, face, mats;
    private double fade, fadeFor;
    /** The walk that goes on under a breath of fire: which, how far through its step, and how much of it shows. */
    private WyvernLibrary.Clip gait;
    private double stride, strolling;
    /** How long it has held its wing over somebody: that goes on under whatever strikes it. */
    private double held;
    private double blink = -1, blinkIn = 2, glow, storm, surge;
    private final WyvernGround ground = new WyvernGround();
    private double kick, aurora;
    private FlightState state;
    /** How far its neck is given over to aiming the flame, and where to. */
    private double aimed;
    private double[] way;

    /** The body's turn in the world (3x3, by rows), the point of the model it turns about, and that point over its feet in blocks. */
    private double[] turn = {1, 0, 0, 0, 1, 0, 0, 0, 1};
    private double pivotY, up;
    /** How far to the side of its feet, along the world's axes, that is: only in a scene, whose places are finer than a tick's. */
    private double overX, overZ;
    /** What it is at with another, and how it was drawn before that began or ended: its joints, its turn and where it stood. */
    private Duets.Part part;
    private double[][] drawn, wasDrawn;
    private double[] wasTurned, wasPlaced;
    private double passed, passes;
    private WyvernWind wind;
    /** Where the tips of its wings are drawn just now, the right one first, and when that was; the trails off them. */
    private final Vec3[] tips = new Vec3[2];
    private final WyvernGale.Trail[] trails = new WyvernGale.Trail[2];
    private final double[] strained = new double[2];
    private double struck;
    private int tipped;

    private WyvernAnimator(WyvernEntity mob) {
        this.mob = mob;
        gait = mob.kind().library.clip("walk");
    }

    public static WyvernAnimator of(WyvernEntity mob, float partial) {
        WyvernAnimator own = mob.drawing instanceof WyvernAnimator had ? had : new WyvernAnimator(mob);
        mob.drawing = own;
        own.update(partial);
        return own;
    }

    /** One that nobody sees moves on once a tick, not once a frame. */
    static void unseen(WyvernEntity mob) {
        if (!(mob.drawing instanceof WyvernAnimator had) || had.ticked != mob.tickCount) of(mob, 1);
    }

    public WyvernModel model() { return model; }
    private WyvernGear.Worn worn;
    /** Its saddle and its load as they lie on this body, or null. */
    public WyvernGear.Worn worn() {
        if (!mob.hasSaddle()) return worn = null;
        if (worn == null || !worn.still(model, mob.getScale(), mob.twoSeats(), mob.packed()))
            worn = WyvernModels.gear(mob.kind(), mob.female()).on(model, mob.ageDays(), mob.getScale(), mob.twoSeats(), mob.packed());
        return worn;
    }
    /** The seat somebody on it has in its saddle, or null: without one they sit on its back. */
    public WyvernGear.Seat seat(net.minecraft.world.entity.Entity rider) {
        WyvernGear.Worn on = worn();
        int which = mob.behind(rider) ? 1 : 0;
        return on == null || rider.getVehicle() != mob || which >= on.seats.length ? null : on.seats[which];
    }
    /** That saddle's axes in the world, by rows, and where the hips of whoever sits there are, in blocks from its feet. */
    public double[] saddleTurn(WyvernGear.Seat seat) {
        double[] m = mats[seat.bone()], s = seat.turn(), a = new double[9], o = new double[9];
        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) a[r * 3 + c] = m[r * 4] * s[c] + m[r * 4 + 1] * s[3 + c] + m[r * 4 + 2] * s[6 + c];
        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) o[r * 3 + c] = turn[r * 3] * a[c] + turn[r * 3 + 1] * a[3 + c] + turn[r * 3 + 2] * a[6 + c];
        return o;
    }
    public Vec3 hips(WyvernGear.Seat seat, double[] turned) {
        double[] h = seat.hip();
        return fromFeet(WyvernModel.at(mats[seat.bone()], seat.at()[0], seat.at()[1], seat.at()[2]))
                .add(turned[0] * h[0] + turned[1] * h[1] + turned[2] * h[2], turned[3] * h[0] + turned[4] * h[1] + turned[5] * h[2], turned[6] * h[0] + turned[7] * h[1] + turned[8] * h[2]);
    }
    /** Every bone's 3x4 matrix, in the model's own units. */
    public double[][] bones() { return mats; }
    public double glow() { return glow; }
    /** How brightly the rain's charge runs over it. */
    public double storm() { return storm; }
    /** How much of a strike of lightning, or of a charged bolt, is running through it. */
    public double surge() { return surge; }
    /** How brightly the northern lights run over its wings, a little over 1 at their most. */
    public double aurora() { return aurora; }
    /** The moment of flight being drawn; null on the ground. */
    public FlightState state() { return flying ? state : null; }
    public double[] turn() { return turn; }

    /** From the model's space to blocks from its feet, along the world's axes. */
    public Vec3 fromFeet(double[] p) {
        double k = mob.getScale() / 16.0, x = p[0] * k, y = (p[1] - pivotY) * k, z = (p[2] - TURNS) * k;
        return new Vec3(overX + turn[0] * x + turn[1] * y + turn[2] * z, up + turn[3] * x + turn[4] * y + turn[5] * z, overZ + turn[6] * x + turn[7] * y + turn[8] * z);
    }
    /** A place on the back, as an adult has it, carried by the chest. */
    public Vec3 onChest(double x, double y, double z) {
        double[] p = model.grown(model.bone("chest"), x, y, z);
        return fromFeet(WyvernModel.at(mats[model.bone("chest")], p[0], p[1], p[2]));
    }
    /** How that place is turned in the world. */
    public double[] chestTurn() { return turned("chest"); }
    /** The same for its head, without its size. */
    double[] headTurn() {
        double[] o = turned("head");
        for (int c = 0; c < 3; c++) {
            double l = Math.sqrt(o[c] * o[c] + o[3 + c] * o[3 + c] + o[6 + c] * o[6 + c]);
            for (int r = 0; r < 3 && l > 0; r++) o[r * 3 + c] /= l;
        }
        return o;
    }
    private double[] turned(String bone) {
        double[] m = mats[model.bone(bone)], o = new double[9];
        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) o[r * 3 + c] = turn[r * 3] * m[c] + turn[r * 3 + 1] * m[4 + c] + turn[r * 3 + 2] * m[8 + c];
        return o;
    }
    /** Where its mouth was last drawn, from its feet. */
    private Vec3 jaws = Vec3.ZERO;
    Vec3 jaws() { return jaws; }
    public Vec3 feet(float partial) {
        return new Vec3(Mth.lerp(partial, mob.xOld, mob.getX()), Mth.lerp(partial, mob.yOld, mob.getY()), Mth.lerp(partial, mob.zOld, mob.getZ()));
    }

    @Override public void passed(FlightState s) { kick += s.jolt; }

    private void crossfade(double seconds) {
        if (shown == null) return;
        from = shown;
        fade = 0;
        fadeFor = seconds;
    }

    private void update(float partial) {
        WyvernModel now = WyvernModels.body(mob.kind(), mob.female());
        double days = mob.ageDays();
        model = WyvernModels.body(mob.kind(), mob.female(), days);
        if (now != adult) {
            adult = now;
            acts = WyvernModels.gestures(mob.kind()).new Layers();
            shown = from = face = mats = still = drawn = wasDrawn = null;
        }
        double time = (mob.tickCount + (double) partial) / 20, dt = time - last;
        if (dt == 0 && mats != null) {
            // a page may have turned it since
            if (!flying && (part == null && wasDrawn == null || Math.abs(Mth.degreesDifference(mob.getYRot(), Vec.toGameYaw(Math.atan2(turn[2], turn[0])))) > 20)) stand(partial);
            return;
        }
        // A second look at the same moment (a shadow pass, a mirror), a pause, or a gap that nothing should race through.
        if (Double.isNaN(dt) || dt < -1 || dt > 1) dt = 1 / 60.0;
        if (dt < 0) dt = 0;
        else last = time;
        dt = Math.min(dt, .1);

        double[][] L;
        String want;
        boolean aloft = mob.flying() && mob.moment() != null;
        Duets.Part with = aloft || !mob.isAlive() || mob.down() ? null : Duets.part(mob, partial);
        if (with != null != (part != null)) {
            wasDrawn = aloft ? null : drawn;
            wasTurned = turn;
            wasPlaced = new double[]{overX, up, overZ};
            passed = 0;
            passes = with != null ? .45 : .5;
            shown = from = null;
        }
        part = with;
        if (with != null) {
            act(with, partial, dt);
            follow(partial);
            return;
        }
        if (aloft != flying) {
            crossfade(aloft ? .4 : .3);
            flying = aloft;
            if (aloft) {
                body = new FlightBody();
                begun = false;
                gestureSerial = mob.gestureSerial();
            } else acts.quiet();
        }
        if (aloft) {
            L = air(partial, dt);
            String act = acts.current();
            want = act != null ? mob.kind().library.gesture(act).face() : state.has(FlightState.FIGURE) ? "joy" : state.fatigue > .5 ? "sad"
                    : state.tuck > .5 || state.buffet > .5 ? "calm" : "tame";
        } else {
            L = land(partial, dt);
            want = bornFace != null ? bornFace : clip.face();
        }
        if (want.equals("tame") || want.equals("wild")) want = mob.owned() ? "tame" : "wild";
        if (from != null) {
            fade += dt;
            if (fade < fadeFor) L = WyvernModel.blend(from, L, Vec.smooth(fade / fadeFor));
            else from = null;
        }
        shown = L.clone();
        wear(L, want, dt);
        boolean stands = !aloft && !clip.name().equals("death_fall") && (mob.onGround() || !clip.name().matches("(takeoff|land|juv_leap|juv_glide|juv_flutter|juv_land).*"));
        firm = mats == null ? stands ? 1 : 0 : Vec.clamp(firm + (stands ? dt : -dt) / .3, 0, 1);
        aboard = Vec.clamp(aboard + (mob.isVehicle() ? dt : -dt) / .3, 0, 1);
        if (model.hooded()) {
            double open = model.hood(L);
            flared = open > (flared ? .35 : .5);
            flare = Vec.clamp(flare + (flared ? dt : -dt) / .18, 0, 1);
            if (aboard > 0) model.hood(L, open + (roomy(open, Vec.smooth(flare)) - open) * aboard * Vec.smooth(firm));
        }
        L = model.fit(L, Vec.smooth(firm));
        if (!aloft) ground.raise(model, L, partial);
        aimed += ((mob.breathing() ? 1 : 0) - aimed) * (1 - Math.exp(-dt * (mob.breathing() ? 9 : 6)));
        if (aimed > .01) {
            Vec3 to = mob.aim(partial);
            double[] goal = {to.x, to.y, to.z};
            way = way == null || aimed < .1 ? goal : Vec.unit(Vec.mix(way, goal, 1 - Math.exp(-dt * 18)));
            double[] w = way;
            model.aim(L, Vec.unit(new double[]{turn[0] * w[0] + turn[3] * w[1] + turn[6] * w[2], turn[1] * w[0] + turn[4] * w[1] + turn[7] * w[2],
                    turn[2] * w[0] + turn[5] * w[1] + turn[8] * w[2]}), Vec.smooth(aimed));
        }
        sign(L, partial, dt);
        if (!aloft) ground.settle(model, L, turn, mob.getScale(), partial);
        mats = model.place(drawn = passing(L, dt));
        follow(partial);
    }

    // ---- at something with another

    private void act(Duets.Part with, float partial, double dt) {
        if (clip == null) clip = mob.clip();
        model = ((WyvernBody) with.body()).body;
        firm = 1;
        aboard = aimed = toward = 0;
        signSerial = mob.signSerial();
        signTime = 99;
        double[][] L = with.pose(it -> wear(it, with.face(), dt));
        double c = Math.cos(with.at().heading()), s = Math.sin(with.at().heading());
        turn = new double[]{c, 0, s, 0, 1, 0, -s, 0, c};
        pivotY = 0;
        Vec3 off = with.feet().subtract(feet(partial));
        overX = off.x;
        up = off.y;
        overZ = off.z;
        mats = model.place(drawn = passing(L, dt));
    }
    /** From how it was drawn into this, body, turn and place: into what it does with another, and out of it again. */
    private double[][] passing(double[][] L, double dt) {
        if (flying) wasDrawn = null;
        if (wasDrawn == null) return L;
        passed += dt;
        if (passed >= passes) {
            wasDrawn = null;
            return L;
        }
        double w = Vec.smooth(passed / passes);
        turn = WyvernModel.slerp(wasTurned, turn, w);
        overX = Vec.lerp(wasPlaced[0], overX, w);
        up = Vec.lerp(wasPlaced[1], up, w);
        overZ = Vec.lerp(wasPlaced[2], overZ, w);
        return WyvernModel.blend(wasDrawn, L, w);
    }

    /** What goes by where it is drawn: its mouth, the ends of its wings, and once a tick the ground. */
    private void follow(float partial) {
        boolean aloft = flying;
        double[] jaw = mats[model.bone("jaw")], head = mats[model.bone("head")], hinge = adult.pivot[adult.bone("jaw")];
        double[] tip = model.grown(model.bone("jaw"), hinge[0], hinge[1] + 1, hinge[2] - mob.kind().body.snout());
        Vec3 mouth = fromFeet(WyvernModel.at(jaw, tip[0], tip[1], tip[2]));
        double x = -(head[2] + jaw[2]), y = -(head[6] + jaw[6]), z = -(head[10] + jaw[10]);
        jaws = mouth;
        mob.mouth(feet(partial).add(mouth), new Vec3(turn[0] * x + turn[1] * y + turn[2] * z, turn[3] * x + turn[4] * y + turn[5] * z,
                turn[6] * x + turn[7] * y + turn[8] * z).normalize());
        if (mob.kind().breath.ice() || mob.kind().breath.spring()) { // where its spines or its thorns leave it
            String[] at = mob.kind().breath.ice() ? SPINES : THORNS;
            Vec3 feet = feet(partial);
            Vec3[] ends = new Vec3[4];
            for (int i = 0; i < 4; i++) {
                int b = model.bone(at[i]);
                ends[i] = feet.add(fromFeet(WyvernModel.at(mats[b], model.pivot[b][0], model.pivot[b][1], model.pivot[b][2])));
            }
            mob.ends(ends);
        }
        if (mob.storm() > 0) { // where the trail of a bolt comes off it
            var anchors = WyvernStorm.anchors(adult);
            Vec3 feet = feet(partial);
            Vec3[] ends = new Vec3[4];
            for (int i = 0; i < 4; i++) {
                int p = anchors.tips()[i * 4];
                ends[i] = feet.add(fromFeet(WyvernModel.at(mats[anchors.owners()[i * 4]], model.points[p], model.points[p + 1], model.points[p + 2])));
            }
            mob.ends(ends);
        }
        if (aloft) {
            Vec3 feet = feet(partial);
            for (int side = 0; side < 2; side++) {
                int bone = model.bone((mob.species().steady() ? "top_finger_1b_" : "finger_1b_") + (side == 0 ? "R" : "L")), p = model.farthest(bone);
                tips[side] = feet.add(fromFeet(WyvernModel.at(mats[bone], model.points[p], model.points[p + 1], model.points[p + 2])));
            }
            tipped = mob.tickCount;
        }
        if (ticked != mob.tickCount) {
            ticked = mob.tickCount;
            tick();
        }
    }

    // ---- what it says with its head

    private static final double ROUND = 1.5, BACK = 2.45;
    private int signSerial = -1;
    private double signTime = 99;
    /** How far its head is given over to that, which way, and what it does there; each follows a little behind. */
    private double toward, signYaw, signPitch, raised, swept, leant, hangs;

    private void sign(double[][] L, float partial, double dt) {
        if (signSerial != mob.signSerial()) {
            signTime = signSerial < 0 ? 99 : 0; // what it said before anybody was looking is over
            signSerial = mob.signSerial();
        }
        signTime += dt;
        Sign sign = mob.sign();
        Sign.Pose pose = signTime < sign.seconds && mob.isAlive() && !mob.down() && !(flying && state.has(FlightState.FIGURE)) ? sign.at(signTime) : Sign.NONE;
        if (pose.toward() <= 0 && toward < .004) {
            toward = 0;
            return;
        }
        double yaw = signYaw, pitch = signPitch;
        if (pose.toward() > 0) {
            Vec3 at = mob.signed(partial);
            if (sign == Sign.RIDER) {
                yaw = (signSerial & 1) == 0 ? BACK : -BACK;
                pitch = .12;
            } else if (at == null) yaw = pitch = 0;
            else {
                Vec3 to = at.subtract(feet(partial)).subtract(turn[1] * up, turn[4] * up + mob.kind().neckUp(flying) * mob.getScale() * .5, turn[7] * up);
                double x = turn[0] * to.x + turn[3] * to.y + turn[6] * to.z, y = turn[1] * to.x + turn[4] * to.y + turn[7] * to.z, z = turn[2] * to.x + turn[5] * to.y + turn[8] * to.z;
                yaw = Vec.clamp(Math.atan2(-x, -z), -ROUND, ROUND);
                pitch = Vec.clamp(Math.atan2(y, Math.hypot(x, z)), -.95, .8);
            }
        }
        double soon = 1 - Math.exp(-dt * 11), quick = 1 - Math.exp(-dt * 24);
        if (toward < .03) {
            signYaw = yaw;
            signPitch = pitch;
        }
        signYaw += (yaw - signYaw) * soon;
        signPitch += (pitch - signPitch) * soon;
        toward += (pose.toward() - toward) * quick;
        raised += (pose.pitch() - raised) * quick;
        swept += (pose.yaw() - swept) * quick;
        leant += (pose.roll() - leant) * quick;
        hangs += (pose.jaw() - hangs) * quick;
        double share = toward * (1 - Vec.smooth(aimed)); // its fire comes first
        point(model, L, signYaw + swept, signPitch + raised, share, leant * share, hangs * share);
    }
    /** Turns the head so far to its left and up, in radians, as measured from straight ahead. */
    static void point(WyvernModel model, double[][] L, double yaw, double pitch, double share, double lean, double open) {
        double high = Vec.clamp(pitch, -1.25, 1.2), c = Math.cos(high);
        model.aim(L, new double[]{-Math.sin(yaw) * c, Math.sin(high), -Math.cos(yaw) * c}, share);
        model.express(L, lean, open);
    }

    // ---- on the wing

    private double[][] air(float partial, double dt) {
        FlightState s = mob.moment(partial);
        var mc = Minecraft.getInstance();
        // Its own rider turns its head with no delay: the neck follows the eyes, not the last packet about them.
        if (mc.player != null && mc.player.getVehicle() == mob && !mob.behind(mc.player) && !s.has(FlightState.FIGURE) && !s.has(FlightState.BLACKOUT)
                && !HydeControls.FREE_LOOK.isDown() && !WyvernControls.regaining()) s = s.looking(Vec.fromGameYaw(mc.player.getViewYRot(partial)));
        state = s;
        if (gestureSerial != mob.gestureSerial()) {
            gestureSerial = mob.gestureSerial();
            if (mob.gesture() != null && mob.gestureGoesOn()) acts.goOn(mob.gesture().name());
            else if (mob.gesture() != null) acts.play(mob.gesture().name());
        }
        String act = acts.current();
        if (act != null && mob.kind().library.gesture(act).held() && !mob.blowing() && acts.age() > mob.kind().draws() + .1) acts.quiet();
        acts.advance(dt);
        if (kick > 0) body.kick(kick);
        kick = 0;
        if (!begun) dt = Math.max(dt, 1 / 60.0);
        if (dt > 0) {
            begun = true;
            var level = mob.level();
            FlightAir air = FlightAir.under(level.getRainLevel(1), level.getThunderLevel(1));
            var moment = FlightBody.Moment.of(s, air, mob.species());
            body.cutting = act != null && act.startsWith("strike_") && mob.species().swings();
            int n = Math.max(1, (int) Math.ceil(dt * 90));
            for (int i = 0; i < n; i++) body.step(dt / n, moment, mob.species(), air);
        }
        overX = overZ = 0;
        turn = WyvernModel.fromQ(s.q);
        pivotY = WyvernTuning.CORE_UP * 16;
        up = mob.coreUp();
        return adult.pose(acts.over(body.pose(), s.tuck));
    }

    // ---- on its feet

    /** How far somebody has got onto its back, and its hood into being open. */
    private double aboard, flare;
    private boolean flared;
    /** Half shut, the petals of a hood sweep over the back: with somebody there it is laid along the neck or well open, and quickly from one to the other. */
    static double roomy(double open, double flare) { return Math.min(open, .1) + (Math.max(open, .5) - Math.min(open, .1)) * flare; }
    /** The upper of four arms beat right over the seats: with somebody there, this much less. */
    static final double SPARED = .3;
    static final String[] OVER = {"top_arm_L", "top_arm_R"};
    private double[][] still;

    private double[][] land(float partial, double dt) {
        if (clipSerial != mob.clipSerial() || clip == null) {
            clipSerial = mob.clipSerial();
            String was = clip == null ? "" : clip.name();
            if (was.startsWith("walk")) {
                gait = clip;
                stride = clipTime / clip.seconds();
                strolling = 1;
            } else if (!was.startsWith("breath")) strolling = 0;
            clip = mob.clip();
            // a walk that went on under the fire goes on from the same foot
            clipTime = was.startsWith("breath") && clip.name().startsWith("walk") ? stride * clip.seconds() : 0;
            boolean shields = clip.name().startsWith("shield_");
            if (shields) {
                if (clip.name().endsWith("_start")) held = -clip.seconds();
                else if (clip.name().endsWith("_hold")) clipTime = Math.max(0, held);
            }
            var library = mob.kind().library;
            boolean lies = was.startsWith("sleep") != clip.name().startsWith("sleep") && WyvernAge.poise(mob.ageDays()) < 1;
            if (from == null || fade > .1) crossfade(lies ? 1 : shields ? bends(clip.name()) : library.joined(was, clip.name()) ? .08 : library.pool("land").contains(clip.name()) ? .3
                    : library.pool("bite").contains(clip.name()) || clip.name().startsWith("hurt") ? .1 : .22);
        }
        held += dt;
        double born = mob.born(partial);
        if (born >= 0) {
            stand(partial);
            return born(born);
        }
        if (bornFace != null) { // out of its egg: from here on it is as any other
            bornFace = null;
            crossfade(.3);
        }
        boolean going = clip.name().startsWith("walk") || clip.name().equals("run") || clip.name().equals("charge");
        clipTime += going && clip.speed() > 0 ? dt * clip.seconds() * steps(clip, .45) : dt * (resting(clip) ? WyvernAge.quick(mob.ageDays()) : 1);
        double t = clip.loop() ? round(clipTime, clip.seconds()) : Math.min(clipTime, clip.seconds());
        stand(partial);
        double[][] act = going ? going(clip, clipTime / clip.seconds()) : adult.clip(clip.name(), t);
        double poise = WyvernAge.poise(mob.ageDays());
        if (poise < 1 && resting(clip)) { // the smallest stand and sleep in their own way
            var own = mob.kind().library.clip(clip.name().startsWith("sleep") ? "hatch_sleep" : "hatch_idle");
            act = WyvernModel.blend(adult.clip(own.name(), round(clipTime / WyvernAge.quick(mob.ageDays()), own.seconds())), act, poise);
        }
        if (aboard > 0 && mob.kind().steady()) {
            if (still == null) still = adult.clip("idle", 0);
            WyvernModel.near(act, still, SPARED * Vec.smooth(aboard), adult.bone(OVER[0]), adult.bone(OVER[1]));
        }
        if (!clip.name().startsWith("breath")) return act;
        strolling += ((mob.pace() > .3 ? 1 : 0) - strolling) * (1 - Math.exp(-dt * 8));
        if (strolling < .01) return act;
        stride += dt * steps(gait, 0);
        return adult.stepping(act, going(gait, stride), Vec.smooth(strolling));
    }
    /** Seconds from what it did before into a part of holding its wing over somebody: a shot is there at once, and dies away slowly. */
    private static double bends(String part) { return part.endsWith("_arrow") || part.endsWith("_blow") ? .06 : part.endsWith("_start") ? .2 : part.endsWith("_hold") ? .2 : .14; }
    private boolean resting(WyvernLibrary.Clip clip) {
        var library = mob.kind().library;
        return clip.loop() && (library.pool("stand").contains(clip.name()) || library.pool("sleep").contains(clip.name()));
    }

    // ---- coming out of its egg

    private static final String[] BIRTH = {"hatch_sleep", "hatch_look", "hatch_squeak", "hatch_walk", "hatch_idle"}, FACES = {"closed", "tame", "anger", "joy", "tame"};
    /** The face it makes while it does; null at any other time. */
    private String bornFace;
    private double[][] born(double b) {
        double[] starts = starts(mob.kind(), mob.onward());
        int i = part(starts, b);
        bornFace = i == 1 && b - starts[1] < .5 ? "closed" : FACES[i];
        return born(adult, mob.kind(), b, mob.onward());
    }
    private static double[] starts(WyvernSpecies kind, double onward) { return new double[]{0, EggBirth.looks(kind), EggBirth.calls(kind), EggBirth.walks(kind), EggBirth.rests(kind, onward)}; }
    private static int part(double[] starts, double b) {
        int i = 0;
        while (i < 4 && b >= starts[i + 1]) i++;
        return i;
    }
    /** An adult's pose for the one that began to hatch so long ago. */
    static double[][] born(WyvernModel adult, WyvernSpecies kind, double b, double onward) {
        double[] starts = starts(kind, onward);
        int i = part(starts, b);
        double[][] act = birth(adult, kind, i, b - starts[i]);
        double w = i == 0 ? 1 : Vec.smooth((b - starts[i]) / (i == 1 ? 1.6 : .4));
        if (w < 1) act = WyvernModel.blend(birth(adult, kind, i - 1, b - starts[i - 1]), act, w);
        double leap = EggBirth.leaping(kind, b, onward);
        return leap > 0 ? WyvernModel.blend(act, adult.clip("hatch_run", .3), leap) : act;
    }
    private static double[][] birth(WyvernModel adult, WyvernSpecies kind, int what, double t) {
        var own = kind.library.clip(BIRTH[what]);
        double[][] L = adult.clip(own.name(), own.loop() ? round(t, own.seconds()) : Math.min(t, own.seconds()));
        return what == 0 ? curled(adult, kind, L) : L;
    }
    /** Wound tighter than it sleeps in a nest, so that all of it lies within the egg. */
    static double[][] curled(WyvernModel adult, WyvernSpecies kind, double[][] L) {
        double[] by = switch (kind) { // the tail, the neck and the head, in degrees each
            case SOLSTICE -> new double[]{0, 18, 25};
            case TEMPEST -> new double[]{0, 12, 25};
            case VERDANT -> new double[]{12, 18, 25};
            case BOREAL -> new double[]{20, 18, 25};
        };
        int tails = 0;
        while (adult.jointed("tail_" + (tails + 1))) tails++;
        for (int i = 1; i <= tails; i++) adult.wind(L, "tail_" + i, -by[0] * 9.8 / tails);
        for (int i = 1; adult.jointed("neck_" + i); i++) adult.wind(L, "neck_" + i, by[1]);
        adult.wind(L, "head", by[2]);
        return L;
    }

    /** What a hatchling and a juvenile do where a grown one walks or runs, and how many strides there are in each. */
    private static final String[][] GAITS = {{"hatch_walk", "juv_walk"}, {"hatch_run", "juv_run"}};
    private static final int[] STRIDES = {4, 2, 1};
    private WyvernLibrary.Clip gait(WyvernLibrary.Clip own, int age) {
        return age == 2 || own.name().equals("charge") ? own : mob.kind().library.clip(GAITS[own.name().equals("run") ? 1 : 0][age]);
    }
    private static int strides(WyvernLibrary.Clip clip) { return clip.name().startsWith("hatch") ? STRIDES[0] : clip.name().startsWith("juv") ? STRIDES[1] : 1; }
    /** The two gaits it is between at its age, with their feet together, after so many strides. */
    private double[][] going(WyvernLibrary.Clip clip, double strides) {
        double age = WyvernAge.gait(mob.ageDays());
        if (age >= 2) return adult.clip(clip.name(), round(strides, 1) * clip.seconds());
        int i = (int) age;
        var a = gait(clip, i);
        var b = gait(clip, i + 1);
        return WyvernModel.blend(adult.clip(a.name(), round(strides / strides(a), 1) * a.seconds()), adult.clip(b.name(), round(strides / strides(b), 1) * b.seconds()), age - i);
    }
    /** Strides a second for the pace it has: a longer leg takes fewer. */
    private double steps(WyvernLibrary.Clip clip, double least) {
        double age = Math.min(WyvernAge.gait(mob.ageDays()), 2);
        int i = Math.min(1, (int) age);
        var a = gait(clip, i);
        var b = gait(clip, i + 1);
        double w = age - i, often = Vec.lerp(strides(a) / a.seconds(), strides(b) / b.seconds(), w),
                far = Vec.lerp(a.speed() * a.seconds() / strides(a), b.speed() * b.seconds() / strides(b), w) * model.leg() * mob.getScale();
        double pace = mob.pace() / (far * often);
        return often * (least > 0 ? rate(pace) : Vec.clamp(pace, 0, 2.2));
    }
    /** How fast its legs go for the pace it has, never too slowly to be seen; steps back are its walk, played the other way. */
    static double rate(double pace) { return Math.copySign(Vec.clamp(Math.abs(pace), .45, 2.2), pace); }
    static double round(double t, double length) { return ((t % length) + length) % length; }
    /** How it is turned: by its heading, by the slope, and head over heels when it was shot down. */
    private void stand(float partial) {
        double yaw = Vec.fromGameYaw(Mth.rotLerp(partial, mob.yRotO, mob.getYRot()));
        double c = Math.cos(yaw), s = Math.sin(yaw);
        double[] flat = {c, 0, s, 0, 1, 0, -s, 0, c};
        overX = overZ = 0;
        if (clip.name().equals("death_fall")) {
            turn = times(flat, WyvernModel.euler(-18, 0, 20));
            pivotY = WyvernTuning.CORE_UP * 16;
            up = mob.coreUp();
        } else {
            double[] n = ground.normal(partial);
            turn = times(lean(new double[]{c * n[0] + s * n[2], n[1], c * n[2] - s * n[0]}), flat);
            pivotY = 0;
            up = ground.up(partial);
        }
    }
    /** The smallest turn that takes straight up to this. */
    private static double[] lean(double[] n) {
        double x = n[2], z = -n[0], c = n[1], k = 1 / (1 + c);
        return new double[]{c + x * x * k, -z, x * z * k, z, c, -x, x * z * k, x, c + z * z * k};
    }
    private static double[] times(double[] a, double[] b) {
        double[] o = new double[9];
        for (int r = 0; r < 3; r++) for (int c = 0; c < 3; c++) o[r * 3 + c] = a[r * 3] * b[c] + a[r * 3 + 1] * b[3 + c] + a[r * 3 + 2] * b[6 + c];
        return o;
    }

    /** The ground under it, read once a tick. */
    private void meetGround() {
        if (mob.emerging()) { // its nest is not ground to it
            ground.clear();
            return;
        }
        double yaw = Vec.fromGameYaw(mob.getYRot()), c = Math.cos(yaw), s = Math.sin(yaw);
        String name = clip.name();
        boolean firmly = mob.onGround() && !mob.isInWater() && !mob.kind().library.pool("takeoff").contains(name) && !name.equals("death_fall");
        boolean upright = !name.startsWith("sleep") && !name.startsWith("lie") && !name.startsWith("death");
        ground.tick(firmly, upright, mob.getScale(), mob.getY() - mob.yo,
                (x, z) -> mob.standingUnder(mob.getX() + c * x + s * z, mob.getZ() - s * x + c * z, z > 2 * mob.getScale() ? 2.5 : 1.2) - mob.getY(), model, mats);
    }

    // ---- the face

    private void wear(double[][] L, String want, double dt) {
        double[][] goal = adult.expression(want);
        if (face == null) face = goal;
        else WyvernModel.towards(face, goal, Math.min(1, dt * 9));
        blinkIn -= dt;
        if (blinkIn < 0 && !want.equals("closed")) {
            blink = 0;
            blinkIn = 2.2 + mob.getRandom().nextDouble() * 3.5;
        }
        double shut = 0;
        if (blink >= 0) {
            blink += dt;
            shut = blink < .08 ? blink / .08 : blink < .13 ? 1 : Math.max(0, 1 - (blink - .13) / .13);
            if (blink > .26) blink = -1;
        }
        adult.wear(L, face, adult.expression("closed"), shut);
        asleep += ((want.equals("closed") ? 1 : 0) - asleep) * Math.min(1, dt * 9);
        if (model.wideEyed()) model.narrow(L, Math.max(shut, asleep));
        boolean fire = flying ? acts.current() != null && acts.current().startsWith("fire") : clip.name().startsWith("breath");
        // the fire gathers in it once it goes fast enough to be thrown by it
        boolean ready = flying && state != null && (!state.has(FlightState.SUPERSONIC) || mob.species().swings()) && Vec.len(state.v) > mob.species().ready();
        // lit all the while, with a tremble in it, and it flares as it is let go
        double charge = mob.storm() == 0 ? 0 : (mob.storm() == 2 ? .95 : .8) * (.86 + .14 * Math.sin(last * 23) * Math.sin(last * 7.3)) + (fire ? .3 : 0);
        storm += (charge - storm) * Math.min(1, dt * 14);
        boolean thrown = flying && state != null && state.has(FlightState.BOLT);
        double through = mob.storm() == 0 ? 0 : Math.max(WyvernStorm.surge(last * 20 - mob.struck()), !thrown ? 0 : (mob.storm() == 2 ? .85 : .4) + .15 * Math.sin(last * 41) * Math.sin(last * 17));
        surge += (through - surge) * Math.min(1, dt * (through > surge ? 40 : 7));
        if (mob.kind().breath.ice() && mob.level() instanceof net.minecraft.client.multiplayer.ClientLevel sky) {
            double night = Vec.smooth(sky.getStarBrightness(1) * 2.4);
            aurora += ((fire && mob.blowing() ? 1.08 + .27 * night : .8 * night) - aurora) * Math.min(1, dt * 4);
        }
        glow += ((fire ? 1 : ready ? .7 : want.equals("anger") ? .6 : 0) - glow) * Math.min(1, dt * GLOW);
    }

    // ---- once a tick: the slope it stands on, and what the air shows of its passing

    private void tick() {
        var level = mob.level();
        if (!flying) {
            meetGround();
            return;
        }
        ground.clear();
        FlightState s = state;
        double V = Vec.len(s.v);
        if (wind == null || wind.isStopped()) Minecraft.getInstance().getSoundManager().play(wind = new WyvernWind(mob));
        double[] r = s.right(), f = s.forward();
        // the tips of its wings draw the air after them where they are hard pressed, never for speed alone
        boolean thrown = s.has(FlightState.BOLT) && Vec.len(s.v) > mob.species().sprint() + 4 || s.has(FlightState.DODGE) || WyvernView.rushes(mob);
        for (int side = 0; side < 2; side++) {
            double goal = strain(s.tuck < .6 ? body.load(side) : 1, V, thrown);
            strained[side] = goal > strained[side] ? Math.min(goal, strained[side] + .35) : Math.max(goal, strained[side] - .12);
            int own = side;
            if (strained[side] > 0 && (trails[side] == null || !trails[side].isAlive())) trails[side] = WyvernGale.trail((net.minecraft.client.multiplayer.ClientLevel) level,
                    () -> flying && !mob.isRemoved() && mob.tickCount - tipped < 3 ? tips[own] : null, () -> flying && !mob.isRemoved() ? strained[own] : 0, mob.getScale());
        }
        // and what its wings raise off the ground
        if (!mob.kind().breath.fire() && V > 90 && s.p[1] - mob.floorUnder(s.p[0], s.p[2]) < 14) WyvernGale.wake((net.minecraft.client.multiplayer.ClientLevel) level, new Vec3(s.p[0], s.p[1], s.p[2]), new Vec3(f[0], f[1], f[2]), new Vec3(r[0], 0, r[2]));
        if (s.amp > .3 && crossed(struck, s.phase, PRESS)) WyvernGale.stroke((net.minecraft.client.multiplayer.ClientLevel) level, new Vec3(s.p[0], s.p[1], s.p[2]),
                new Vec3(s.v[0], s.v[1], s.v[2]), mob.getScale());
        struck = s.phase;
    }
    /** Where in a stroke its wings press the hardest. */
    private static final double PRESS = .275;
    /** Whether something that goes round from 0 to 1 has passed {@code at} since it was at {@code was}. */
    static boolean crossed(double was, double now, double at) { return now >= was ? was < at && now >= at : was < at || now >= at; }
    /** How much of a trail a wing draws, 0 to 1: {@code load} is what it carries, 1 its own share of the body; {@code speed} in blocks a second. */
    static double strain(double load, double speed, boolean thrown) {
        return Math.max(thrown ? 1 : 0, Vec.smooth((load - 2.8) / 1.6)) * Vec.smooth((speed - 14) / 12);
    }
}
