package dev.zsskayr.merlins_inferno.entity.celestial.gevriel;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.random.RandomGenerator;

/**
 * Gevri'el's choices, free of the world so they can be tested: cooldowns from each action's start, the global recovery, the
 * phase, which families the first phase has already shown, the no-repeat rule and the second phase's chains.
 * <p>
 * One offensive action at a time. When nothing fits, {@link #choose} answers {@code null} and the body keeps its distance,
 * changes the angle or waits: it never forces a shot.
 */
public final class GevrielTactics {
    /**
     * What the controller saw this tick.
     *
     * @param distance   horizontal centre-to-centre distance to the target
     * @param gap        horizontal gap between the two hitboxes
     * @param heightDiff target feet minus Gevri'el's feet
     * @param sight      direct line of sight
     * @param leftFree   a sidestep to Gevri'el's left is clear and lands on a floor
     * @param descentClear the descent's flight to the target is clear
     */
    public record Situation(double distance, double gap, double heightDiff, boolean sight, boolean leftFree, boolean rightFree,
                            boolean descentClear) {}

    /** @param side -1 for Gevri'el's left, +1 for his right, 0 when the action has no side */
    public record Choice(GevrielAction action, int side, boolean chained) {}

    public static final double CHAIN_AFTER_BLADE = .55, CHAIN_AFTER_BEAM = .5;

    private final Map<GevrielAction, Long> readyAt = new EnumMap<>(GevrielAction.class);
    private final Set<GevrielAction> introduced = EnumSet.noneOf(GevrielAction.class);
    private final ArrayDeque<GevrielAction> chain = new ArrayDeque<>();
    private GevrielAction lastOffensive;
    private int phase = 1;
    private long recoveryEnd = Long.MIN_VALUE, decideAt = Long.MIN_VALUE;

    public boolean ready(GevrielAction action, long now) {
        return now >= readyAt.getOrDefault(action, Long.MIN_VALUE);
    }

    public long readyAt(GevrielAction action) {
        return readyAt.getOrDefault(action, Long.MIN_VALUE);
    }

    /** Records tick zero of an action: its cooldown and the global recovery both start here. */
    public void started(GevrielAction action, long now) {
        readyAt.put(action, now + action.cooldown);
        recoveryEnd = now + action.decide;
        decideAt = recoveryEnd;
        if (action.offensive) {
            lastOffensive = action;
            introduced.add(action);
        }
    }

    /** An action cut short (target lost, death, leash): the recovery still ends when it would have. */
    public void cancelled(long now) {
        chain.clear();
        decideAt = Math.max(decideAt, now);
    }

    public boolean canDecide(long now) {
        return now >= decideAt;
    }

    /** A pause to observe before the next choice. Never shortens the recovery. */
    public void observe(long now, int ticks) {
        decideAt = Math.max(Math.max(decideAt, recoveryEnd), now + ticks);
    }

    /** Takes back part of an observation pause (being struck up close); the recovery itself is untouched. */
    public void hurry(long now, int ticks) {
        decideAt = Math.max(recoveryEnd, Math.min(decideAt, now + ticks));
    }

    public int phase() {
        return phase;
    }

    public boolean shouldEnterPhaseTwo(float healthFraction) {
        return phase == 1 && healthFraction <= GevrielTuning.PHASE_TWO_HEALTH;
    }

    public void enterPhaseTwo() {
        phase = 2;
        chain.clear();
    }

    public GevrielAction lastOffensive() {
        return lastOffensive;
    }

    public boolean introduced(GevrielAction action) {
        return introduced.contains(action);
    }

    public List<GevrielAction> pendingChain() {
        return List.copyOf(chain);
    }

    public void clearChain() {
        chain.clear();
    }

    public Choice choose(Situation s, long now, RandomGenerator random) {
        if (!canDecide(now)) return null;
        GevrielAction link = chain.poll();
        if (link != null) {
            Choice chained = fits(link, s, now, true, random);
            if (chained != null) {
                queueChain(chained.action(), random);
                return chained;
            }
            chain.clear(); // the target or the situation changed: drop the rest of the chain
        }
        List<Choice> options = new ArrayList<>();
        List<Double> weights = new ArrayList<>();
        for (GevrielAction action : GevrielAction.values()) {
            if (action == GevrielAction.PHASE_SHIFT) continue;
            if (action.offensive && action == lastOffensive) continue;
            Choice choice = fits(action, s, now, false, random);
            if (choice == null) continue;
            double weight = weight(action, s, now);
            if (weight <= 0) continue;
            options.add(choice);
            weights.add(weight);
        }
        if (options.isEmpty()) return null;
        double total = 0;
        for (double w : weights) total += w;
        double pick = random.nextDouble() * total;
        Choice chosen = options.get(options.size() - 1);
        for (int i = 0; i < options.size(); i++) {
            pick -= weights.get(i);
            if (pick < 0) {
                chosen = options.get(i);
                break;
            }
        }
        queueChain(chosen.action(), random);
        return chosen;
    }

    private void queueChain(GevrielAction action, RandomGenerator random) {
        if (phase < 2 || !chain.isEmpty()) return;
        if (action == GevrielAction.BLADE && random.nextDouble() < CHAIN_AFTER_BLADE) {
            chain.add(GevrielAction.STEP);
            chain.add(GevrielAction.BEAM);
        } else if (action == GevrielAction.BEAM && random.nextDouble() < CHAIN_AFTER_BEAM) {
            chain.add(GevrielAction.DESCENT);
        }
    }

    /** Whether {@code action} may start now; a chained step repositions at any distance. */
    Choice fits(GevrielAction action, Situation s, long now, boolean chained, RandomGenerator random) {
        if (!ready(action, now)) return null;
        double h = Math.abs(s.heightDiff());
        return switch (action) {
            case PALM -> s.gap() <= GevrielTuning.PALM_REACH && s.sight() && h <= 2.5 ? new Choice(action, 0, chained) : null;
            case STEP -> {
                if (!s.leftFree() && !s.rightFree()) yield null;
                if (!chained && s.gap() > GevrielTuning.STEP_DISTANCE) yield null;
                int side = s.leftFree() && s.rightFree() ? (random.nextBoolean() ? -1 : 1) : s.leftFree() ? -1 : 1;
                yield new Choice(action, side, chained);
            }
            case DESCENT -> action.inRange(s.distance()) && s.descentClear() && h <= 6 ? new Choice(action, 0, chained) : null;
            case BEAM -> action.inRange(s.distance()) && s.sight() && h <= s.distance() * 1.2 ? new Choice(action, 0, chained) : null;
            case BLADE -> action.inRange(s.distance()) && h <= 6 ? new Choice(action, 0, chained) : null;
            case PHASE_SHIFT -> null;
        };
    }

    double weight(GevrielAction action, Situation s, long now) {
        double w = switch (action) {
            case PALM -> 5;
            case STEP -> ready(GevrielAction.PALM, now) && s.sight() ? 1 : 3;
            case DESCENT -> phase == 1 ? 2 : 3;
            case BEAM -> 3;
            case BLADE -> s.sight() ? 3 : 6; // the hidden target meets the blade and its local warning
            case PHASE_SHIFT -> 0;
        };
        if (phase == 1 && action.offensive && !introduced.contains(action)) w *= 3;
        return w;
    }
}
