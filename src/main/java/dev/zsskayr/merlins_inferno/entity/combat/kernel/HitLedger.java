package dev.zsskayr.merlins_inferno.entity.combat.kernel;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/**
 * Who has been struck, so the engine can keep its promises: one hit per victim per group of a move, never two hits on
 * the same body inside its hurt immunity, and each further hit of a chain worth less than the last.
 */
public final class HitLedger {
    /** Vanilla's hurt immunity: a second blow inside it would be swallowed. */
    public static final int MIN_GAP = 10;
    private static final float[] SCALE = {1f, .85f, .7f, .6f};

    private record Mark(UUID victim, int group) {
    }

    private final Set<Mark> struck = new HashSet<>();
    private final Map<UUID, Integer> chainHits = new HashMap<>();
    private final Map<UUID, Long> last = new HashMap<>();

    public static float scale(int earlierHits) {
        return SCALE[Math.clamp(earlierHits, 0, SCALE.length - 1)];
    }

    /** A new move begins; {@code chained} keeps the chain's count going. */
    public void begin(boolean chained) {
        struck.clear();
        if (!chained) chainHits.clear();
    }

    public boolean mayStrike(UUID victim, int group, long now) {
        if (struck.contains(new Mark(victim, group))) return false;
        Long before = last.get(victim);
        return before == null || now - before >= MIN_GAP;
    }

    /** What the next blow on {@code victim} is worth in this chain. */
    public float worth(UUID victim) {
        return scale(chainHits.getOrDefault(victim, 0));
    }

    /** Takes the victim's slot for this group; a blow that landed also counts towards the chain. */
    public void strike(UUID victim, int group, long now, boolean landed) {
        struck.add(new Mark(victim, group));
        if (!landed) return;
        last.put(victim, now);
        chainHits.merge(victim, 1, Integer::sum);
    }

    public int chainHits(UUID victim) {
        return chainHits.getOrDefault(victim, 0);
    }

    public void forget() {
        struck.clear();
        chainHits.clear();
        last.clear();
    }
}
