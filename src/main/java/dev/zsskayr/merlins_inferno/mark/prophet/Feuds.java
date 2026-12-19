package dev.zsskayr.merlins_inferno.mark.prophet;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/**
 * Who started it, between a bearer and the followers of El - the question the Silence of El turns on. Free of the game.
 * <ul>
 *     <li>A <b>feud</b> is one follower and one bearer. Its first hostile act decides it for as long as it lasts: a follower that
 *     answers the bearer's blow is retaliating, however many blows it lands afterwards; a bearer who answers a follower's blow is
 *     defending themself. A feud lasts {@link ProphetSettings#feudMemoryTicks} past its last act.</li>
 *     <li>A bearer who <b>starts</b> a feud (or kills a follower without one) is the <b>aggressor</b> to the whole congregation for
 *     as long: a follower whose first act against them falls in that time is answering for its brethren (the faithful call each
 *     other to arms), so that feud counts as the bearer's too.</li>
 *     <li>Killing a follower is a transgression unless its feud was started by the follower; with no feud, unless the follower was
 *     hunting the bearer and the bearer was not the aggressor.</li>
 * </ul>
 * Kept in memory only; a restart forgets the feuds, which at worst lets a fight resumed across a restart count as fresh.
 */
public final class Feuds {
    public enum Side {
        FOLLOWER, BEARER
    }

    private record Feud(Side startedBy, long lastAt) {
    }

    /** follower -> bearer -> feud. */
    private final Map<UUID, Map<UUID, Feud>> feuds = new HashMap<>();
    /** bearer -> until when they are the aggressor to the faithful. */
    private final Map<UUID, Long> aggressorUntil = new HashMap<>();

    /** A hostile act at {@code now}: {@code by} struck (or tried to strike) the other. */
    public void act(UUID follower, UUID bearer, Side by, long now, ProphetSettings s) {
        Map<UUID, Feud> byBearer = this.feuds.computeIfAbsent(follower, f -> new HashMap<>());
        Feud feud = live(byBearer.get(bearer), now, s);
        Side startedBy;
        if (feud != null) {
            startedBy = feud.startedBy();
        } else if (by == Side.FOLLOWER && this.isAggressor(bearer, now)) {
            startedBy = Side.BEARER; // answering for its brethren
        } else {
            startedBy = by;
        }
        byBearer.put(bearer, new Feud(startedBy, now));
        if (startedBy == Side.BEARER && by == Side.BEARER) {
            this.markAggressor(bearer, now, s);
        }
    }

    /**
     * Whether the bearer killing this follower at {@code now} transgresses. {@code huntingBearer}: the follower had the bearer as
     * its target when it fell.
     */
    public boolean transgresses(UUID follower, UUID bearer, long now, boolean huntingBearer, ProphetSettings s) {
        Map<UUID, Feud> byBearer = this.feuds.get(follower);
        Feud feud = byBearer == null ? null : live(byBearer.get(bearer), now, s);
        if (feud != null) {
            return feud.startedBy() == Side.BEARER;
        }
        return !huntingBearer || this.isAggressor(bearer, now);
    }

    /** The bearer killed one of the faithful unprovoked: they are the aggressor to the rest. */
    public void markAggressor(UUID bearer, long now, ProphetSettings s) {
        this.aggressorUntil.merge(bearer, now + s.feudMemoryTicks(), Math::max);
    }

    public boolean isAggressor(UUID bearer, long now) {
        Long until = this.aggressorUntil.get(bearer);
        return until != null && now <= until;
    }

    public void forgetFollower(UUID follower) {
        this.feuds.remove(follower);
    }

    public void prune(long now, ProphetSettings s) {
        this.feuds.values().forEach(byBearer -> byBearer.values().removeIf(feud -> live(feud, now, s) == null));
        this.feuds.values().removeIf(Map::isEmpty);
        this.aggressorUntil.values().removeIf(until -> now > until);
    }

    public boolean isEmpty() {
        return this.feuds.isEmpty() && this.aggressorUntil.isEmpty();
    }

    public void clear() {
        this.feuds.clear();
        this.aggressorUntil.clear();
    }

    private static Feud live(Feud feud, long now, ProphetSettings s) {
        return feud != null && now - feud.lastAt() <= s.feudMemoryTicks() ? feud : null;
    }
}
