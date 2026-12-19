package dev.zsskayr.merlins_inferno.mark.prophet;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Iterator;
import java.util.Map;
import java.util.UUID;

/**
 * What each bearer has done to each target lately, free of the game: the <b>Echo of Punishment</b> (damage dealt within
 * {@link ProphetSettings#echoWindowTicks}) and the <b>consecration</b> (when the bearer last raised the target, and until when it
 * holds). Kept in memory only, per server: nothing here outlives a restart, which only loses a few seconds of a fight.
 * <p>
 * Keyed by bearer and target, so every Prophet on the same foe has a <b>stake</b> of their own (an Echo, or a consecration that
 * still holds). A Smite uses the Echo they all share ({@link #sharedEcho}) and spends all of it ({@link #detonated}); a Prophet
 * with no stake cannot detonate a foe others hold ({@link #mayDetonate}), so nobody throws another's work away at the floor value.
 * <p>
 * <b>Embers</b> come from a fresh consecration, but each foe gives them to each bearer once, until a Smite consumes it or
 * {@link ProphetSettings#emberRenewTicks} go by: letting the consecration lapse on the same foe (a caged one) renews nothing.
 */
public final class EchoLedger {
    private record Hit(long time, double amount) {
    }

    private static final class Track {
        final ArrayDeque<Hit> hits = new ArrayDeque<>();
        long lastRaiseAt = Long.MIN_VALUE;
        long consecratedUntil = Long.MIN_VALUE;
        /** When this foe gives this bearer embers again; set by the embers it gave, cleared by a Smite. */
        long embersRenewAt = Long.MIN_VALUE;
    }

    /** target -> bearer -> track. */
    private final Map<UUID, Map<UUID, Track>> tracks = new HashMap<>();

    private Track track(UUID target, UUID bearer) {
        return this.tracks.computeIfAbsent(target, t -> new HashMap<>()).computeIfAbsent(bearer, b -> new Track());
    }

    /** The bearer dealt {@code amount} to the target. */
    public void record(UUID target, UUID bearer, long now, double amount) {
        if (amount > 0.0 && Double.isFinite(amount)) {
            this.track(target, bearer).hits.addLast(new Hit(now, amount));
        }
    }

    /** The bearer's Echo on the target: their damage within the window. Older hits are forgotten as it is read. */
    public double echo(UUID target, UUID bearer, long now, ProphetSettings s) {
        Map<UUID, Track> byBearer = this.tracks.get(target);
        Track track = byBearer == null ? null : byBearer.get(bearer);
        return track == null ? 0.0 : echo(track, now, s);
    }

    /** Every Prophet's Echo on the target, added up: what a Smite echoes (the cap then holds for the sum, not for each). */
    public double sharedEcho(UUID target, long now, ProphetSettings s) {
        Map<UUID, Track> byBearer = this.tracks.get(target);
        if (byBearer == null) {
            return 0.0;
        }
        double total = 0.0;
        for (Track track : byBearer.values()) {
            total += echo(track, now, s);
        }
        return total;
    }

    /**
     * Whether the bearer may detonate the target: they hold a stake in it (an Echo or a consecration of their own), or no other
     * Prophet does - a foe Sanctified only by a blade, a geode or Lyrium is anyone's to strike.
     */
    public boolean mayDetonate(UUID target, UUID bearer, long now, ProphetSettings s) {
        Map<UUID, Track> byBearer = this.tracks.get(target);
        if (byBearer == null) {
            return true;
        }
        Track own = byBearer.get(bearer);
        if (own != null && holds(own, now, s)) {
            return true;
        }
        for (Map.Entry<UUID, Track> entry : byBearer.entrySet()) {
            if (!entry.getKey().equals(bearer) && holds(entry.getValue(), now, s)) {
                return false;
            }
        }
        return true;
    }

    private static boolean holds(Track track, long now, ProphetSettings s) {
        return track.consecratedUntil >= now || echo(track, now, s) > 0.0;
    }

    private static double echo(Track track, long now, ProphetSettings s) {
        trim(track, now, s);
        double total = 0.0;
        for (Hit hit : track.hits) {
            total += hit.amount();
        }
        return total;
    }

    /**
     * Whether the bearer may raise the target's Sanctified now (at most once per {@link ProphetSettings#consecrationRaiseTicks}),
     * and if so whether it is a <b>fresh</b> consecration - the target held none of this bearer's (it lapsed, was detonated, or
     * never was) - and whether that one gives embers: only if the foe has not given this bearer embers since its last Smite, or
     * not for {@link ProphetSettings#emberRenewTicks}. {@code sanctifiedNow} is whether the target still has Sanctified at all:
     * milk or a cure ends the consecration too.
     */
    public Raise raise(UUID target, UUID bearer, long now, boolean sanctifiedNow, ProphetSettings s) {
        Track track = this.track(target, bearer);
        if (track.lastRaiseAt != Long.MIN_VALUE && now - track.lastRaiseAt < s.consecrationRaiseTicks()) {
            return Raise.TOO_SOON;
        }
        boolean fresh = !sanctifiedNow || track.consecratedUntil < now;
        track.lastRaiseAt = now;
        track.consecratedUntil = now + s.consecrationTicks();
        if (!fresh) {
            return Raise.DEEPER;
        }
        if (track.embersRenewAt != Long.MIN_VALUE && now < track.embersRenewAt) {
            return Raise.RENEWED;
        }
        track.embersRenewAt = now + s.emberRenewTicks();
        return Raise.FRESH;
    }

    public enum Raise {
        /** Too soon after the last raise by this bearer: nothing happens. */
        TOO_SOON,
        /** The target held none of this bearer's consecration: embers. */
        FRESH,
        /** Fresh again only because it lapsed (or was cured), on a foe whose embers this bearer already took: none. */
        RENEWED,
        /** Raising a consecration already held: no embers. */
        DEEPER
    }

    /**
     * A Smite consumed the target's Sanctified: every bearer's consecration on it is over (their next blow is fresh, with embers,
     * again), and the shared Echo is spent, everyone's - the same punishment cannot be echoed twice.
     */
    public void detonated(UUID target) {
        this.consumed(target, true);
    }

    /**
     * A Rebuke consumed the target's Sanctified: every consecration on it is over, as after a Smite, but no light fell, so the
     * Echo is not spent.
     */
    public void rebuked(UUID target) {
        this.consumed(target, false);
    }

    private void consumed(UUID target, boolean spendEcho) {
        Map<UUID, Track> byBearer = this.tracks.get(target);
        if (byBearer == null) {
            return;
        }
        for (Track track : byBearer.values()) {
            track.consecratedUntil = Long.MIN_VALUE;
            track.lastRaiseAt = Long.MIN_VALUE;
            track.embersRenewAt = Long.MIN_VALUE;
            if (spendEcho) {
                track.hits.clear();
            }
        }
    }

    public void forgetTarget(UUID target) {
        this.tracks.remove(target);
    }

    /** Drops everything gone stale, so the ledger never grows with entities long dead or out of reach. */
    public void prune(long now, ProphetSettings s) {
        Iterator<Map.Entry<UUID, Map<UUID, Track>>> targets = this.tracks.entrySet().iterator();
        while (targets.hasNext()) {
            Map<UUID, Track> byBearer = targets.next().getValue();
            byBearer.values().removeIf(track -> {
                trim(track, now, s);
                return track.hits.isEmpty() && track.consecratedUntil < now
                        && (track.lastRaiseAt == Long.MIN_VALUE || now - track.lastRaiseAt >= s.consecrationRaiseTicks())
                        && (track.embersRenewAt == Long.MIN_VALUE || now >= track.embersRenewAt);
            });
            if (byBearer.isEmpty()) {
                targets.remove();
            }
        }
    }

    public boolean isEmpty() {
        return this.tracks.isEmpty();
    }

    public void clear() {
        this.tracks.clear();
    }

    private static void trim(Track track, long now, ProphetSettings s) {
        while (!track.hits.isEmpty() && now - track.hits.peekFirst().time() > s.echoWindowTicks()) {
            track.hits.removeFirst();
        }
    }
}
