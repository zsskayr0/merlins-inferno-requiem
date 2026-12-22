package dev.zsskayr.merlins_inferno.entity.combat.kernel;

import java.util.ArrayList;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Predicate;
import java.util.function.ToDoubleFunction;

/**
 * One authored move: a single timeline in server ticks from tick zero, read by both sides. The server walks it and
 * decides every contact; the client plays its clips and draws its warnings from the same numbers.
 * <p>
 * Order of a blow: anticipation (the body may still turn), the {@link #lock} (aim and facing frozen for good), its
 * {@link #windows}, its {@link #links}, and a recovery that lasts to {@link #end} and is never cut short.
 */
public final class MoveDef {
    public enum Flag {
        /** May be chosen from neutral by the {@link Director}. */
        OPENER,
        /** Counts as an attack for the no-repeat rule and the first phase's introductions. */
        OFFENSIVE,
        GROUND_ONLY,
        AIR_ONLY,
        /** Kept back in the first phase until every other opener has been shown once. */
        LATE,
        /** While it lasts the body takes more damage and its poise breaks twice as fast. */
        EXPOSED,
        /** Poise cannot break at any point of it (it is itself a stagger or a transition). */
        UNBREAKABLE,
        /** Authored for the body's right: its sweeps, arcs and steps mirror when it is used to the left. */
        SIDED
    }

    /** What is frozen at the lock. */
    public enum Aim {
        /** Only the facing. */
        FACING,
        /** Facing, and aim point 1 a set distance ahead on the ground (where a fist lands). */
        FORWARD,
        /** Aim point 1 is the target's ground position (a mark). */
        TARGET_GROUND,
        /** Aim point 1 is the target's chest: a line through the air. */
        TARGET_BODY
    }

    /** Where the body is left when the move ends. */
    public enum EndMode { KEEP, GROUND, AIR }

    /**
     * A clip that starts at {@code from} ticks into the move; a looping one runs until the next starts or the move ends.
     * In the name of a {@link Flag#SIDED} move, {@code {s}} stands for {@code l} or {@code r} and {@code {side}} for
     * {@code left} or {@code right}.
     */
    public record Clip(int from, String name, boolean loop, int holdAt, int holdTicks) {
        public Clip(int from, String name, boolean loop) {
            this(from, name, loop, 0, 0);
        }

        /**
         * The clip's own tick at {@code tick} of the move. A clip may be held: it stands still at {@code holdAt} for
         * {@code holdTicks} and then goes on, so a pose can last as long as the move needs it to.
         */
        public float local(float tick) {
            float t = tick - from;
            if (holdTicks <= 0 || t <= holdAt) return t;
            return t <= holdAt + holdTicks ? holdAt : t - holdTicks;
        }

        public String resolved(int side) {
            return name.replace("{side}", side < 0 ? "left" : "right").replace("{s}", side < 0 ? "l" : "r");
        }
    }

    public final int id;
    public final String name;
    public final int lock, end, cooldown, minPhase;
    public final Set<Flag> flags;
    public final Aim aim;
    public final double aimForward;
    /** Degrees a tick the body may turn towards its target: {@code trackFast} until {@code trackSlowFrom}, then {@code trackSlow} until the lock. */
    public final float trackFast, trackSlow;
    public final int trackSlowFrom;
    /** A mark that follows the target from this tick until the lock, {@code trailSpeed} blocks a tick; -1 for none. */
    public final int trailFrom;
    public final double trailSpeed;
    /** Ticks at which aim points 0, 1, 2 are dropped on the target's ground position (the signature's columns). */
    public final int[] markTicks;
    /** Ticks in which poise cannot break; a break earned there waits for the recovery. */
    public final int armourFrom, armourTo;
    public final EndMode endMode;
    public final List<Window> windows;
    public final List<Link> links;
    public final List<RootMotion> motions;
    public final List<Clip> clips;
    /** How well this opener suits a situation; 0 or less means it cannot be used. Null for moves only reached by a link. */
    public final ToDoubleFunction<Situation> fit;

    private MoveDef(Builder b) {
        id = b.id;
        name = b.name;
        lock = b.lock;
        end = b.end;
        cooldown = b.cooldown;
        minPhase = b.minPhase;
        flags = b.flags.isEmpty() ? Set.of() : EnumSet.copyOf(b.flags);
        aim = b.aim;
        aimForward = b.aimForward;
        trackFast = b.trackFast;
        trackSlow = b.trackSlow;
        trackSlowFrom = b.trackSlowFrom;
        trailFrom = b.trailFrom;
        trailSpeed = b.trailSpeed;
        markTicks = b.markTicks;
        armourFrom = b.armourFrom;
        armourTo = b.armourTo;
        endMode = b.endMode;
        windows = List.copyOf(b.windows);
        links = List.copyOf(b.links);
        motions = List.copyOf(b.motions);
        clips = List.copyOf(b.clips);
        fit = b.fit;
    }

    public boolean is(Flag flag) {
        return flags.contains(flag);
    }

    public boolean armoured(int tick) {
        return is(Flag.UNBREAKABLE) || tick >= armourFrom && tick <= armourTo;
    }

    /** First tick of the first window, or -1 for a move that never hurts. */
    public int firstActive() {
        int first = -1;
        for (Window w : windows) first = first < 0 ? w.from() : Math.min(first, w.from());
        return first;
    }

    public int lastActive() {
        int last = -1;
        for (Window w : windows) last = Math.max(last, w.to());
        return last;
    }

    /** Whether any of its windows is a heavy blow. */
    public boolean heavy() {
        for (Window w : windows) if (w.hit().heavy()) return true;
        return false;
    }

    /** The clip playing at {@code tick}. */
    public Clip clipAt(float tick) {
        Clip current = null;
        for (Clip clip : clips) if (clip.from() <= tick) current = clip;
        return current;
    }

    @Override
    public String toString() {
        return name;
    }

    public static Builder move(int id, String name, int end) {
        return new Builder(id, name, end);
    }

    public static final class Builder {
        private final int id, end;
        private final String name;
        private int lock, cooldown, minPhase = 1, trackSlowFrom = Integer.MAX_VALUE, trailFrom = -1, armourFrom = -1, armourTo = -1;
        private float trackFast, trackSlow;
        private double aimForward, trailSpeed;
        private int[] markTicks = {};
        private Aim aim = Aim.FACING;
        private EndMode endMode = EndMode.KEEP;
        private final Set<Flag> flags = EnumSet.noneOf(Flag.class);
        private final List<Window> windows = new ArrayList<>();
        private final List<Link> links = new ArrayList<>();
        private final List<RootMotion> motions = new ArrayList<>();
        private final List<Clip> clips = new ArrayList<>();
        private ToDoubleFunction<Situation> fit;

        private Builder(int id, String name, int end) {
            this.id = id;
            this.name = name;
            this.end = end;
        }

        public Builder lock(int tick) {
            lock = tick;
            return this;
        }

        public Builder cooldown(int ticks) {
            cooldown = ticks;
            return this;
        }

        public Builder phase(int min) {
            minPhase = min;
            return this;
        }

        public Builder flags(Flag... add) {
            flags.addAll(List.of(add));
            return this;
        }

        /** Turns {@code fast} degrees a tick until the lock. */
        public Builder track(float fast) {
            trackFast = trackSlow = fast;
            return this;
        }

        /** Turns {@code fast} degrees a tick until {@code slowFrom}, then {@code slow} until the lock. */
        public Builder track(float fast, int slowFrom, float slow) {
            trackFast = fast;
            trackSlowFrom = slowFrom;
            trackSlow = slow;
            return this;
        }

        public Builder aim(Aim kind) {
            aim = kind;
            return this;
        }

        public Builder aimForward(double distance) {
            aim = Aim.FORWARD;
            aimForward = distance;
            return this;
        }

        public Builder trail(int from, double speed) {
            aim = Aim.TARGET_GROUND;
            trailFrom = from;
            trailSpeed = speed;
            return this;
        }

        public Builder marks(int... ticks) {
            markTicks = ticks;
            return this;
        }

        public Builder armour(int from, int to) {
            armourFrom = from;
            armourTo = to;
            return this;
        }

        public Builder ends(EndMode mode) {
            endMode = mode;
            return this;
        }

        public Builder window(int from, int to, Volume volume, Hit hit) {
            windows.add(new Window(from, to, volume, hit, -1));
            return this;
        }

        public Builder window(int from, int to, Volume volume, Hit hit, int tellFrom) {
            windows.add(new Window(from, to, volume, hit, tellFrom));
            return this;
        }

        /** A link the chain may or may not take, open on {@code from}..{@code to}. */
        public Builder link(int from, int to, String target, Predicate<Link.Context> when) {
            links.add(new Link(from, to, target, false, when));
            return this;
        }

        /** The next part of the same blow. */
        public Builder then(int from, int to, String target, Predicate<Link.Context> when) {
            links.add(new Link(from, to, target, true, when));
            return this;
        }

        public Builder motion(RootMotion motion) {
            motions.add(motion);
            return this;
        }

        public Builder clip(String name) {
            clips.add(new Clip(0, name, false));
            return this;
        }

        /** One clip for the whole move, standing still at its tick {@code at} for {@code ticks}. */
        public Builder clipHeld(String name, int at, int ticks) {
            clips.add(new Clip(0, name, false, at, ticks));
            return this;
        }

        public Builder clip(int from, String name, boolean loop) {
            clips.add(new Clip(from, name, loop));
            return this;
        }

        /** Makes it an opener. */
        public Builder fit(ToDoubleFunction<Situation> score) {
            fit = score;
            flags.add(Flag.OPENER);
            return this;
        }

        public MoveDef build() {
            return new MoveDef(this);
        }
    }
}
