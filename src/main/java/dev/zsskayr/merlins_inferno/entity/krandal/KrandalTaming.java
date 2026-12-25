package dev.zsskayr.merlins_inferno.entity.krandal;

import static dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.*;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;

/**
 * Taming by submission: three rounds of fight and food with one challenger. Beaten down to a fifth of its health it
 * stops fighting and yields; fed, it takes part of its strength back and, the first two times, turns on the challenger
 * again. The third time it accepts them. Pure rules and state: the entity reports blows, meals and who is near, and
 * does what {@link Phase} says (the clip to play, whether it may be hurt, whether it fights).
 *
 * <p>What keeps it honest in company: only the player who did most of a round's damage is yielded to, and it must be
 * the same one every round; nobody else can feed it; nothing hurts it while it yields; and a challenger who leaves, dies
 * or lets the wait run out loses every round won.
 */
public final class KrandalTaming {
    public enum Phase {
        /** Wild and fighting, or not in a duel at all. */
        NONE(null, 0),
        ENTER(KrandalClip.SUBMIT_ENTER, 0),
        /** Down and waiting to be fed. */
        WAIT(KrandalClip.SUBMIT, 0),
        ACCEPT(KrandalClip.SUBMIT_ACCEPT, 0),
        RECOVER(KrandalClip.SUBMIT_RECOVER, 0),
        /** Back on its feet and against the challenger: the end of rounds one and two, and of a wait that ran out. */
        REJECT(KrandalClip.SUBMIT_REJECT, 0),
        BOND(KrandalClip.SUBMIT_BOND, 0);

        public final KrandalClip clip;
        Phase(KrandalClip clip, int unused) { this.clip = clip; }
        /** Nothing reaches it from the moment it yields until it is back in the fight. */
        public boolean shielded() { return this != NONE; }
    }

    /** What a tick or a meal just caused, for the entity to act on once. */
    public enum Event { NOTHING, YIELDED, FED, RECOVERED, RESUMED, ABANDONED, TAMED }

    public enum Refusal { NOT_YIELDING, NOT_CHALLENGER, NOT_FOOD, TOO_FAR }

    private Phase phase = Phase.NONE;
    private int rounds, ticks, quiet;
    private UUID challenger;
    private boolean abandoned;
    /** Damage of the round under way, by player; everything else under {@link #OTHERS}. */
    private final Map<UUID, Float> ledger = new HashMap<>();
    private static final UUID OTHERS = new UUID(0, 0);

    public Phase phase() { return phase; }
    /** Rounds already won by the challenger: 0 to 2 while the duel lasts. */
    public int rounds() { return rounds; }
    public UUID challenger() { return challenger; }
    public boolean yielding() { return phase != Phase.NONE; }
    public boolean waiting() { return phase == Phase.WAIT; }
    public boolean duelling() { return challenger != null; }

    /** Health below which a blow makes it yield, and what such a blow leaves it with. */
    public static float threshold(float maxHealth) { return maxHealth * SUBMIT_AT; }
    public static float floor(float maxHealth) { return Math.max(1, maxHealth * SUBMIT_FLOOR); }

    /** A blow that landed while it fights. {@code player} is null for anything that is not a player's doing. */
    public void struck(UUID player, float amount) {
        if (phase != Phase.NONE || amount <= 0) return;
        ledger.merge(player == null ? OTHERS : player, amount, Float::sum);
        quiet = 0;
    }

    /** The player it would yield to for this round: whoever did most of it, if that is enough of it and the right one. */
    public UUID victor() {
        float total = 0, best = 0;
        UUID top = null;
        for (var entry : ledger.entrySet()) {
            total += entry.getValue();
            if (entry.getValue() > best) {
                best = entry.getValue();
                top = entry.getKey();
            }
        }
        if (top == null || top.equals(OTHERS) || best < total * CHALLENGER_SHARE) return null;
        return challenger == null || challenger.equals(top) ? top : null;
    }

    /**
     * How much of a blow it takes. One that would carry it under the threshold is cut short at the floor when there is
     * a victor to yield to; with none (mobs, a crowd, somebody else's hunt) it is an ordinary blow and may kill.
     */
    public float temper(float health, float maxHealth, float amount) {
        if (phase.shielded()) return 0;
        if (health - amount > threshold(maxHealth) || victor() == null) return amount;
        return Math.max(0, health - floor(maxHealth));
    }

    /** After a blow: at or under the threshold with a victor, it yields. */
    public Event wounded(float health, float maxHealth) {
        if (phase != Phase.NONE || health > threshold(maxHealth)) return Event.NOTHING;
        UUID victor = victor();
        if (victor == null) {
            // Brought down by others: whatever a challenger had won is gone. The round's tally stays, so whoever is
            // doing it now still has to have done most of it before it yields to them, from the first round.
            if (challenger != null && !ledger.isEmpty()) {
                challenger = null;
                rounds = quiet = 0;
            }
            return Event.NOTHING;
        }
        challenger = victor;
        enter(Phase.ENTER);
        ledger.clear();
        return Event.YIELDED;
    }

    /** Somebody holds food out to it. Null when it takes it. */
    public Refusal offer(UUID player, boolean food, double distance) {
        if (phase != Phase.WAIT) return Refusal.NOT_YIELDING;
        if (!player.equals(challenger)) return Refusal.NOT_CHALLENGER;
        if (!food) return Refusal.NOT_FOOD;
        if (distance > FEED_RANGE) return Refusal.TOO_FAR;
        enter(Phase.ACCEPT);
        return null;
    }

    /**
     * One tick. {@code challengerNear} is whether the challenger is alive, in this world and within range; it is only
     * asked about while the duel lasts.
     */
    public Event tick(boolean challengerNear) {
        if (phase == Phase.NONE) {
            if (challenger == null) return Event.NOTHING;
            // Between rounds: gone, or left alone for too long, and it is over.
            if (!challengerNear || ++quiet > DUEL_MEMORY) {
                forget();
                return Event.ABANDONED;
            }
            return Event.NOTHING;
        }
        ticks++;
        switch (phase) {
            case ENTER -> { if (ticks >= phase.clip.ticks) enter(Phase.WAIT); }
            case WAIT -> {
                if (!challengerNear || ticks >= SUBMIT_WINDOW) {
                    abandoned = true;
                    enter(Phase.REJECT);
                }
            }
            case ACCEPT -> {
                if (ticks >= phase.clip.ticks) {
                    if (rounds + 1 >= TAMING_CYCLES) enter(Phase.BOND);
                    else enter(Phase.RECOVER);
                    return Event.FED;
                }
            }
            case RECOVER -> {
                if (ticks >= phase.clip.ticks) {
                    rounds++;
                    enter(Phase.REJECT);
                    return Event.RECOVERED;
                }
            }
            case REJECT -> {
                if (ticks >= phase.clip.ticks) {
                    boolean lost = abandoned;
                    phase = Phase.NONE;
                    ticks = quiet = 0;
                    if (lost) {
                        forget();
                        return Event.ABANDONED;
                    }
                    return Event.RESUMED;
                }
            }
            case BOND -> {
                if (ticks >= phase.clip.ticks) {
                    UUID owner = challenger;
                    forget();
                    challenger = owner; // read once by the entity, then cleared
                    return Event.TAMED;
                }
            }
            default -> { }
        }
        return Event.NOTHING;
    }

    /** Health it is given back after the meal of the round just won (1 or 2), as a share of its maximum. */
    public static float recovery(int roundWon) { return RECOVER_TO[Math.clamp(roundWon - 1, 0, RECOVER_TO.length - 1)]; }

    private void enter(Phase next) {
        phase = next;
        ticks = 0;
    }

    /** The duel is off: no challenger, no rounds. */
    public void forget() {
        phase = Phase.NONE;
        rounds = ticks = quiet = 0;
        challenger = null;
        abandoned = false;
        ledger.clear();
    }

    /** So many rounds already won by this player, and the next one on: the Beast Editor's. None is no duel at all. */
    public void won(UUID player, int count) {
        forget();
        if (player == null || count <= 0) return;
        challenger = player;
        rounds = Math.min(count, TAMING_CYCLES - 1);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putInt("Rounds", rounds);
        tag.putString("Phase", phase.name());
        if (challenger != null) tag.putUUID("Challenger", challenger);
        return tag;
    }

    /** A saved moment of yielding comes back as the wait, with all of its time; a clip half played is not resumed. */
    public void load(CompoundTag tag) {
        forget();
        if (!tag.hasUUID("Challenger")) return;
        challenger = tag.getUUID("Challenger");
        rounds = Math.clamp(tag.getInt("Rounds"), 0, TAMING_CYCLES - 1);
        Phase saved;
        try { saved = Phase.valueOf(tag.getString("Phase")); } catch (IllegalArgumentException e) { saved = Phase.NONE; }
        if (saved == Phase.BOND) rounds = TAMING_CYCLES - 1;
        phase = saved == Phase.NONE || saved == Phase.REJECT ? Phase.NONE : saved == Phase.BOND ? Phase.BOND : Phase.WAIT;
        if (saved == Phase.RECOVER) {
            // The meal was eaten: the round counts.
            rounds = Math.min(TAMING_CYCLES - 1, rounds + 1);
            phase = Phase.NONE;
        }
    }
}
