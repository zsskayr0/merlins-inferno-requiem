package dev.zsskayr.merlins_inferno.entity.combat.kernel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Chooses what the body opens with. Every opener scores the situation itself ({@link MoveDef#fit}); the director adds
 * what no single move can know: its cooldown, the phase, what was used lately, and what the first phase has yet to show.
 * The best three are then weighed against each other, so the fight is neither a script nor a lottery. When nothing fits
 * it answers {@code null} and the body keeps positioning: it never forces a blow.
 */
public final class Director {
    public record Scored(MoveDef move, double score) {
    }

    public static final double REPEAT = .35, RECENT = .7, UNSEEN = 2.5;
    private static final int MEMORY = 6, SHORTLIST = 3;

    private final Map<String, Long> readyAt = new HashMap<>();
    private final ArrayDeque<String> memory = new ArrayDeque<>();
    private final Set<String> shown = new HashSet<>();
    private List<Scored> lastScores = List.of();

    public boolean ready(MoveDef move, long now) {
        return now >= readyAt.getOrDefault(move.name, Long.MIN_VALUE);
    }

    public long readyAt(MoveDef move) {
        return readyAt.getOrDefault(move.name, Long.MIN_VALUE);
    }

    /** Tick zero of a move: its cooldown runs from here, and it joins the memory. */
    public void started(MoveDef move, long now) {
        if (move.cooldown > 0) readyAt.put(move.name, now + move.cooldown);
        if (!move.is(MoveDef.Flag.OFFENSIVE)) return;
        shown.add(move.name);
        memory.addFirst(move.name);
        while (memory.size() > MEMORY) memory.removeLast();
    }

    public boolean shown(MoveDef move) {
        return shown.contains(move.name);
    }

    public List<String> memory() {
        return List.copyOf(memory);
    }

    /** What the last choice weighed, best first, for the debug trace. */
    public List<Scored> lastScores() {
        return lastScores;
    }

    /** Whether {@code move} may be used at all in this situation. */
    public boolean usable(MoveDef move, Situation s, long now) {
        if (move.fit == null || s.phase() < move.minPhase || !ready(move, now)) return false;
        if (move.is(MoveDef.Flag.GROUND_ONLY) && s.airborne()) return false;
        return !move.is(MoveDef.Flag.AIR_ONLY) || s.airborne();
    }

    public double score(MoveDef move, Situation s, long now, MoveSet set) {
        if (!usable(move, s, now)) return 0;
        if (move.is(MoveDef.Flag.LATE) && s.phase() == 1 && !othersShown(move, set)) return 0;
        double score = move.fit.applyAsDouble(s);
        if (score <= 0) return 0;
        if (move.is(MoveDef.Flag.OFFENSIVE)) {
            int age = 0;
            for (String name : memory) {
                if (name.equals(move.name)) {
                    score *= age == 0 ? REPEAT : age < 3 ? RECENT : 1;
                    break;
                }
                age++;
            }
            if (s.phase() == 1 && !shown.contains(move.name)) score *= UNSEEN;
        }
        return score;
    }

    private boolean othersShown(MoveDef late, MoveSet set) {
        for (MoveDef move : set.openers()) {
            if (move == late || move.minPhase > 1 || move.is(MoveDef.Flag.LATE) || !move.is(MoveDef.Flag.OFFENSIVE)) continue;
            if (!shown.contains(move.name)) return false;
        }
        return true;
    }

    public MoveDef choose(MoveSet set, Situation s, long now, RandomGenerator random) {
        return choose(set, s, now, random, move -> 1);
    }

    /**
     * The same, with {@code bias} weighing each opener by what the body is trying to do over a longer stretch than one
     * move can see: nothing it scores zero is chosen, whatever the moment says.
     */
    public MoveDef choose(MoveSet set, Situation s, long now, RandomGenerator random, java.util.function.ToDoubleFunction<MoveDef> bias) {
        List<Scored> scored = new ArrayList<>();
        for (MoveDef move : set.openers()) {
            double score = score(move, s, now, set);
            if (score > 0) score *= Math.max(0, bias.applyAsDouble(move));
            if (score > 0) scored.add(new Scored(move, score));
        }
        scored.sort(Comparator.comparingDouble(Scored::score).reversed());
        lastScores = List.copyOf(scored);
        if (scored.isEmpty()) return null;
        List<Scored> shortlist = scored.subList(0, Math.min(SHORTLIST, scored.size()));
        double total = 0;
        for (Scored option : shortlist) total += option.score();
        double pick = random.nextDouble() * total;
        for (Scored option : shortlist) {
            pick -= option.score();
            if (pick < 0) return option.move();
        }
        return shortlist.get(0).move();
    }

    public void forget() {
        readyAt.clear();
        memory.clear();
    }
}
