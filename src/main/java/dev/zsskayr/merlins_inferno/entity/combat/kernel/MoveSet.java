package dev.zsskayr.merlins_inferno.entity.combat.kernel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A boss's whole repertoire, by name and by the stable id that travels over the network. Ids are never reused or
 * reordered: a new move takes a new number.
 */
public final class MoveSet {
    /** The shortest warning a blow chosen from neutral may have, and a heavy one. */
    public static final int MIN_OPENER_TELL = 12, MIN_HEAVY_TELL = 18;

    private final Map<String, MoveDef> byName = new LinkedHashMap<>();
    private final Map<Integer, MoveDef> byId = new LinkedHashMap<>();

    public MoveSet add(MoveDef move) {
        if (byName.put(move.name, move) != null) throw new IllegalArgumentException("duplicate move " + move.name);
        if (byId.put(move.id, move) != null) throw new IllegalArgumentException("duplicate id " + move.id);
        return this;
    }

    public MoveDef get(String name) {
        MoveDef move = byName.get(name);
        if (move == null) throw new IllegalArgumentException("no move " + name);
        return move;
    }

    public MoveDef find(String name) {
        return byName.get(name);
    }

    public MoveDef byId(int id) {
        return byId.get(id);
    }

    public Collection<MoveDef> all() {
        return Collections.unmodifiableCollection(byName.values());
    }

    public List<MoveDef> openers() {
        List<MoveDef> openers = new ArrayList<>();
        for (MoveDef move : byName.values()) if (move.is(MoveDef.Flag.OPENER)) openers.add(move);
        return openers;
    }

    /** Everything wrong with the authored data, as sentences; empty when it is sound. */
    public List<String> validate() {
        List<String> problems = new ArrayList<>();
        for (MoveDef move : byName.values()) {
            String n = move.name;
            if (move.end <= 0) problems.add(n + ": no duration");
            if (move.lock < 0 || move.lock > move.end) problems.add(n + ": lock outside the move");
            if (move.clips.isEmpty()) problems.add(n + ": no clip");
            for (Window w : move.windows) {
                if (w.from() < move.lock) problems.add(n + ": a window opens before the lock");
                if (w.to() > move.end) problems.add(n + ": a window outlasts the move");
                if (w.tellFrom() > w.from()) problems.add(n + ": a warning appears after its blow");
            }
            for (Link link : move.links) {
                if (link.to() > move.end || link.from() > link.to()) problems.add(n + ": link window to " + link.target() + " is off the timeline");
                if (!byName.containsKey(link.target())) problems.add(n + ": links to unknown " + link.target());
            }
            for (RootMotion motion : move.motions) {
                if (motion.from() > motion.to() || motion.to() > move.end) problems.add(n + ": motion off the timeline");
                if (motion instanceof RootMotion.Dash && motion.from() < move.lock) problems.add(n + ": charges before its lock");
            }
            if (move.is(MoveDef.Flag.OPENER)) {
                if (move.fit == null) problems.add(n + ": opener without a fit");
                int first = firstThreat(move, new HashSet<>());
                if (first >= 0 && first < (heavyThrough(move, new HashSet<>()) ? MIN_HEAVY_TELL : MIN_OPENER_TELL))
                    problems.add(n + ": hurts " + first + " ticks after it starts");
            }
            if (move.armourTo > move.end) problems.add(n + ": armour outlasts the move");
            if (move.trailFrom >= 0 && move.trailFrom > move.lock) problems.add(n + ": mark trails after the lock");
            for (int mark : move.markTicks) if (mark > move.end) problems.add(n + ": mark off the timeline");
        }
        if (cyclic()) problems.add("structural links form a cycle");
        return problems;
    }

    private boolean heavyThrough(MoveDef move, Set<String> seen) {
        if (!seen.add(move.name)) return false;
        if (move.firstActive() >= 0) return move.heavy();
        for (Link link : move.links) {
            MoveDef next = link.structural() ? byName.get(link.target()) : null;
            if (next != null && heavyThrough(next, seen)) return true;
        }
        return false;
    }

    /** Ticks from the start of {@code move} to the first tick anything in it (or in what structurally follows) can hurt. */
    public int firstThreat(MoveDef move, Set<String> seen) {
        if (!seen.add(move.name)) return -1;
        int first = move.firstActive();
        for (Link link : move.links) {
            if (!link.structural()) continue;
            MoveDef next = byName.get(link.target());
            if (next == null) continue;
            int through = firstThreat(next, seen);
            if (through >= 0 && (first < 0 || link.from() + through < first)) first = link.from() + through;
        }
        return first;
    }

    /** Structural links must end somewhere: a blow that could follow itself forever would never recover. */
    private boolean cyclic() {
        for (MoveDef start : byName.values()) {
            ArrayDeque<MoveDef> open = new ArrayDeque<>();
            Set<String> seen = new HashSet<>();
            open.add(start);
            while (!open.isEmpty()) {
                MoveDef move = open.poll();
                for (Link link : move.links) {
                    if (!link.structural()) continue;
                    if (link.target().equals(start.name)) return true;
                    MoveDef next = byName.get(link.target());
                    if (next != null && seen.add(next.name)) open.add(next);
                }
            }
        }
        return false;
    }

    /** The longest a blow can last from {@code move} through its structural links, to its final recovery. */
    public int longest(MoveDef move) {
        int longest = move.end;
        for (Link link : move.links) {
            if (!link.structural()) continue;
            MoveDef next = byName.get(link.target());
            if (next != null) longest = Math.max(longest, link.to() + longest(next));
        }
        return longest;
    }
}
