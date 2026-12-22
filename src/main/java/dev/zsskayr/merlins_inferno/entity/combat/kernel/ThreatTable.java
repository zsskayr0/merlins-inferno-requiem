package dev.zsskayr.merlins_inferno.entity.combat.kernel;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.Predicate;

/** Who the body should be fighting when several are: recent damage, fading, with a pull towards whoever it has now. */
public final class ThreatTable {
    public static final double DECAY_PER_TICK = .995, SWITCH_MARGIN = 1.3;
    private final Map<UUID, Double> threat = new HashMap<>();

    public void add(UUID who, double amount) {
        threat.merge(who, amount, Double::sum);
    }

    public void tick() {
        threat.replaceAll((id, value) -> value * DECAY_PER_TICK);
        threat.values().removeIf(value -> value < .5);
    }

    public double of(UUID who) {
        return threat.getOrDefault(who, 0.0);
    }

    public void forget(UUID who) {
        threat.remove(who);
    }

    /** The one to turn to, or {@code current} unless someone else threatens clearly more. */
    public UUID pick(UUID current, Predicate<UUID> valid) {
        UUID best = current != null && valid.test(current) ? current : null;
        double bar = best == null ? 0 : of(best) * SWITCH_MARGIN;
        for (Map.Entry<UUID, Double> entry : threat.entrySet()) {
            if (entry.getKey().equals(best) || !valid.test(entry.getKey())) continue;
            if (entry.getValue() > bar) {
                best = entry.getKey();
                bar = entry.getValue();
            }
        }
        return best;
    }
}
