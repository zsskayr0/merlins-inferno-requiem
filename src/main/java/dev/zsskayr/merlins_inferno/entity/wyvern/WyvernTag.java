package dev.zsskayr.merlins_inferno.entity.wyvern;

import static dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.ramp;
import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightFigure;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightInput;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSim;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;

/**
 * Tag, in the air, for the very playful: it goes by its owner, waggles its wings and darts off to one side. If they come after it,
 * the game is on: it slips away before them, never faster than they can catch, and once they have it, it is after them. If they
 * do not, it goes back to its place and thinks nothing of it.
 */
final class WyvernTag {
    /** The least play for it, and blocks at which one has the other. */
    static final double LEAST = 65, CAUGHT = 5;
    /** Blocks under it that it plays over at the least; and how far off its owner's way it darts, in radians. */
    private static final double ROOM = 25, ASIDE = .95;
    /** Ticks it takes to come by, waits to be followed, and has to be followed for. */
    private static final int COMES = 140, WAITS = 200, FOLLOWED = 16;

    private enum Phase { NONE, COMES, DARTS, FLEES, CHASES }

    private final WyvernEntity mob;
    private Phase phase = Phase.NONE;
    private int next = -1, left, followed, side = 1;
    private double line, lead, time;

    WyvernTag(WyvernEntity mob) { this.mob = mob; }

    /** Minutes from one time to the next, seconds of a round, and how far ahead it keeps at the most, in blocks. */
    static double every(double play) { return ramp(play, 65, 25, 78, 19, 100, 10); }
    static double lasts(double play) { return ramp(play, 65, 15, 78, 20, 100, 30); }
    static double lead(double play) { return ramp(play, 65, 15, 78, 22, 100, 35); }

    boolean on() { return phase != Phase.NONE; }
    private double play() { return mob.individuality().temperament().now(Scale.PLAY); }

    /** {@code owner}: whoever it flies beside, null when it does not. {@code free}: it is not at anything else. */
    void tick(Player owner, boolean free) {
        if (next < 0) next = (int) (every(play()) * 1200 * (.2 + .8 * mob.getRandom().nextDouble()));
        if (next > 0) next--;
        if (phase == Phase.NONE) {
            if (next == 0 && free && mob.tickCount % 20 == 0 && may(owner) && mob.escort() != null && mob.distanceToSqr(owner) < 40 * 40
                    && mob.flight().sim.stamina > mob.flight().sim.capacity * .45 && !others(owner)) {
                phase = Phase.COMES;
                left = COMES;
                side = mob.getRandom().nextBoolean() ? 1 : -1;
                lead = lead(play());
                time = 0;
            }
        } else if (!free || !may(owner) || mob.distanceToSqr(owner) > 140 * 140 || mob.flight().sim.stamina < mob.flight().sim.capacity * .12) stop();
        else {
            time += .05;
            turns(owner);
        }
    }
    private boolean may(Player owner) {
        return owner != null && mob.flying() && !mob.ridden() && mob.behaviour().order() == Order.FOLLOW && mob.friendship().ordinal() >= CreatureBond.Friendship.FRIENDS.ordinal()
                && play() >= LEAST && !mob.coming() && mob.behaviour().target() == null && mob.vitals().calmTicks() > 200 && WyvernEscape.hunters(owner).isEmpty()
                && (owner.isFallFlying() || owner.getAbilities().flying || owner.getVehicle() instanceof WyvernEntity other && other.flying() && !other.travels() && !other.escaping())
                && mob.flight().height() > ROOM * (phase == Phase.NONE ? 1 : .3) && owner.getY() - mob.floorUnder(owner.getX(), owner.getZ()) > ROOM * (phase == Phase.NONE ? 1 : .3);
    }
    private boolean others(Player owner) {
        return !mob.level().getEntitiesOfClass(WyvernEntity.class, owner.getBoundingBox().inflate(160), one -> one != mob && one.getOwner() == owner && one.behaviour().tag().on()).isEmpty();
    }

    private static double[] at(Player owner) {
        Vec3 at = owner.getVehicle() instanceof WyvernEntity other ? other.core() : owner.position().add(0, .4, 0);
        return of(at.x, at.y, at.z);
    }
    private static double[] going(Player owner) {
        if (owner.getVehicle() instanceof WyvernEntity other) return other.flight().sim.v;
        Vec3 going = owner.getKnownMovement().scale(20);
        return of(going.x, going.y, going.z);
    }
    /** From the one to the other: their bodies, not their middles. */
    private double between(Player owner) {
        var body = owner.getVehicle() instanceof WyvernEntity other ? other.getBoundingBox() : owner.getBoundingBox();
        return Math.sqrt(mob.getBoundingBox().distanceToSqr(body.getCenter())) - body.getXsize() / 2;
    }

    /** Whose turn it is. */
    private void turns(Player owner) {
        double[] at = at(owner), going = going(owner);
        double gap = between(owner);
        left--;
        switch (phase) {
            case COMES -> {
                if (gap < 9) {
                    mob.flight().gestures("joy_waggle");
                    phase = Phase.DARTS;
                    left = WAITS;
                    followed = 0;
                    line = wrap((len(going) > 3 ? yawOf(going) : fromGameYaw(owner.getYRot())) - side * ASIDE);
                } else if (left <= 0) stop();
            }
            case DARTS -> {
                followed = follows(at, going, mob.flight().sim.p) ? followed + 1 : Math.max(0, followed - 1);
                if (followed >= FOLLOWED) round(Phase.FLEES);
                else if (left <= 0) stop();
            }
            case FLEES -> {
                if (gap < CAUGHT) {
                    mob.voice().say(WyvernVoice.TRILL);
                    if (mob.flight().height() > ROOM && mob.flight().sim.figure() == null) mob.flight().sim.perform(FlightFigure.ROLL_SNAP, side);
                    round(Phase.CHASES);
                } else if (left <= 0) ends();
            }
            case CHASES -> { if (gap < CAUGHT && time > START || left <= 0) ends(); }
            default -> { }
        }
    }
    private void round(Phase next) {
        phase = next;
        time = 0;
        left = (int) ((lasts(play()) + (next == Phase.CHASES ? START : 0)) * 20);
    }
    /** They come after it: they go right at it, and it is not just that it lies on their way. */
    static boolean follows(double[] at, double[] going, double[] it) {
        double[] to = mad(it, at, -1);
        return len(going) > 3 && dot(unit(going), unit(to)) > .9;
    }
    private void ends() {
        mob.voice().say(WyvernVoice.TRILL);
        if (phase == Phase.CHASES) mob.flight().gestures("joy_waggle");
        mob.felt(Scale.PLAY, .8);
        mob.lives(CreatureBond.Experience.PLAY, 1);
        mob.felt(Scale.COMPANIONSHIP, .5);
        stop();
    }
    void stop() {
        if (phase == Phase.NONE) return;
        phase = Phase.NONE;
        next = (int) (every(play()) * 1200 * (.85 + .3 * mob.getRandom().nextDouble()));
    }

    // ---- how it flies

    /** Null when it is not at it. */
    FlightInput fly(Player owner) {
        if (phase == Phase.NONE || owner == null) return null;
        FlightSim sim = mob.flight().sim;
        double[] at = at(owner), going = going(owner);
        double floor = mob.floorUnder(sim.p[0] + sim.v[0] * .8, sim.p[2] + sim.v[2] * .8);
        return switch (phase) {
            case COMES -> to(sim, passes(at, going, side), going, floor, mob.wallAhead(1.1));
            case DARTS -> to(sim, aside(at, line, lead), going, floor, mob.wallAhead(1.1));
            case FLEES -> flees(sim, at, going, lead, time, time / lasts(play()), side, floor, mob.wallAhead(1.1));
            default -> chases(sim, at, going, time, floor, mob.wallAhead(1.1));
        };
    }
    /** Beside them and a little ahead. */
    static double[] passes(double[] at, double[] going, int side) {
        double yaw = yawOf(going);
        return mad(mad(at, heading(yaw - side * Math.PI / 2, 0), 6), heading(yaw, 0), 4);
    }
    /** Off to one side of their way, where it waits to be followed. */
    static double[] aside(double[] at, double line, double lead) { return mad(mad(at, heading(line, 0), Math.max(lead * .9, 17)), of(0, 1, 0), 3); }
    /** After them: it lets them get away first, and then it comes, faster and faster. */
    static FlightInput chases(FlightSim sim, double[] at, double[] going, double time, double floor, boolean wall) {
        if (time < START) return to(sim, mad(at, len(going) > 3 ? unit(going) : scale(sim.axes()[2], -1), -AWAY), going, 6, floor, wall);
        return to(sim, mad(at, going, .1), going, 5 + (time - START) * 1.2, floor, wall);
    }
    /** Seconds they have to get away, and how far behind them it falls back meanwhile, in blocks. */
    static final double START = 2.5;
    private static final double AWAY = 24;
    /** After a place that moves on at {@code going}: the further off the faster. */
    static FlightInput to(FlightSim sim, double[] at, double[] going, double floor, boolean wall) { return to(sim, at, going, 26, floor, wall); }
    /** The same, and by no more than {@code faster} blocks a second faster than that. */
    private static FlightInput to(FlightSim sim, double[] at, double[] going, double faster, double floor, boolean wall) {
        double[] off = mad(at, sim.p, -1), want = mad(going, off, 1.1);
        // with a slow one it cannot be as slow: it swings from side to side, and gets no further on than they do
        double level = Math.hypot(want[0], want[2]), most = Math.max(12, Math.min(len(want), len(going) + faster));
        sim.most = most;
        double yaw = (level > 2 ? yawOf(want) : len(going) > 2 ? yawOf(going) : yawOf(sim.axes()[2])) + swings(sim, level) * Math.sin(sim.t * SWINGS);
        return on(sim, yaw, Math.atan2(want[1], Math.max(level, 4)), sim.speed > most + 4, most > 24, floor, wall);
    }
    /** Away from whoever is after it, from side to side, and no faster than they can catch. */
    static FlightInput flees(FlightSim sim, double[] at, double[] going, double lead, double time, double done, int side, double floor, boolean wall) {
        double[] off = mad(sim.p, at, -1);
        double gap = len(off), away = Math.hypot(off[0], off[2]) > 1 ? yawOf(off) : yawOf(sim.axes()[2]), most = slips(len(going), gap, lead, done);
        sim.most = most / .92; // what it loses from side to side
        double yaw = away + side * Math.max(.6, swings(sim, most)) * Math.sin(time * SWINGS), pitch = .3 * Math.sin(time * .8) - clamp(off[1] / 40, -.4, .4);
        return on(sim, yaw, pitch, sim.speed > sim.most + 3, most > 20, floor, wall);
    }
    /** How far to each side it swings to get on at no more than so many blocks a second, in radians. */
    private static double swings(FlightSim sim, double slow) { return sim.speed < SLOW || slow >= sim.speed ? 0 : 2 * Math.sqrt(1 - Math.max(slow, 3) / sim.speed) * (1 - smooth((slow - SLOW) / 6)); }
    /** Blocks a second it does not go below on its wings, and how fast it swings, radians a second. */
    private static final double SLOW = 11, SWINGS = 2;
    /** How fast it gets away, blocks a second, from one who comes at such a speed: always slower than they do, by what has them at it some way into the round, and slower still when it is too far ahead. */
    static double slips(double theirs, double gap, double lead, double done) { return Math.max(4, Math.min(theirs * .97, theirs - .8 - 11 * clamp(done, 0, 1) - Math.max(0, gap - lead) * .6)); }
    private static FlightInput on(FlightSim sim, double yaw, double pitch, boolean brake, boolean sprint, double floor, boolean wall) {
        double high = sim.p[1] - floor;
        if (high < 16) pitch = Math.max(pitch, (16 - high) * .05);
        if (wall) pitch = .9;
        return new FlightInput(yaw, clamp(pitch, -.8, 1), !brake, brake, sprint && !brake, false, 0, clamp(pitch * 2, -1, 1));
    }

    void save(CompoundTag tag) { if (next >= 0) tag.putInt("WyvernTags", next); }
    void load(CompoundTag tag) { next = tag.contains("WyvernTags", 99) ? Math.clamp(tag.getInt("WyvernTags"), 0, 35 * 1200) : -1; }
}
