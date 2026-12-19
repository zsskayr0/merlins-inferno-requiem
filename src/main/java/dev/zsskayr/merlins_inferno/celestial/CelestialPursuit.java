package dev.zsskayr.merlins_inferno.celestial;

import java.util.EnumSet;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

/**
 * The world's Sin Counter and the celestial pursuit it wakes (handoff RC-C2). One per world, saved in {@link SinCounterData};
 * the rules live here, free of the game, so they can be tested on their own, and {@link CelestialPursuitHandler} feeds them
 * the world's events. Nothing of it is ever sent to a client.
 * <p>
 * "The heavens react to the world's transgressions, but punish those who committed them":
 * <ul>
 *     <li>The count, the switch, the daily chance, the current angel and the defeats are global. Each player's share of the
 *     count is also kept, by UUID, only to tell who may be hunted: a player who never sinned is never the target.</li>
 *     <li>Reaching {@link PursuitSettings#sinThreshold} switches the pursuit on for good; more sins never raise the chance.</li>
 *     <li>Once per Minecraft day the current angel gets one roll ({@link #evaluateDay}). Each quiet day moves the chance up the
 *     curve; a success marks a manifestation as pending. Waiting for a fair moment never re-rolls.</li>
 *     <li>Only one manifestation at a time: while one is pending or under way, days pass without rolls.</li>
 *     <li>Only two things put the chance back at the start of the curve: the angel killing its prey ({@link #endHunt}) and the
 *     angel falling ({@link #onDefeated}), which also moves the whole world on: Gevri'el, then Mîkha'el, then
 *     {@link CelestialStage#DONE}.</li>
 *     <li>Anything else that ends a manifestation - the prey escaping, logging out, changing dimension, the time running out,
 *     the angel being lost to a chunk unload or a restart - only interrupts it ({@link #interruptHunt}): the angel is pending
 *     again and may return after a cooldown. The chance is untouched, so none of these gets anyone out of the pursuit.</li>
 * </ul>
 */
public final class CelestialPursuit {
    /** No day evaluated yet. */
    public static final long NEVER = Long.MIN_VALUE;

    public static final Codec<CelestialPursuit> CODEC = RecordCodecBuilder.create(instance -> instance.group(
            Codec.INT.optionalFieldOf("sins", 0).forGetter(p -> p.sins),
            Codec.unboundedMap(UUIDUtil.STRING_CODEC, Codec.INT).optionalFieldOf("contributions", Map.of()).forGetter(p -> p.contributions),
            Codec.BOOL.optionalFieldOf("enabled", false).forGetter(p -> p.enabled),
            CelestialStage.CODEC.optionalFieldOf("current_target", CelestialStage.GEVRIEL).forGetter(p -> p.stage),
            Codec.INT.optionalFieldOf("days_since_reset", 0).forGetter(p -> p.quietDays),
            Codec.LONG.optionalFieldOf("last_day", NEVER).forGetter(p -> p.lastEvaluatedDay),
            Codec.BOOL.optionalFieldOf("pending", false).forGetter(p -> p.pending),
            Codec.LONG.optionalFieldOf("pending_since", 0L).forGetter(p -> p.pendingSince),
            Codec.LONG.optionalFieldOf("retry_after", 0L).forGetter(p -> p.retryAfter),
            UUIDUtil.CODEC.optionalFieldOf("hunter").forGetter(p -> Optional.ofNullable(p.hunter)),
            UUIDUtil.CODEC.optionalFieldOf("hunted").forGetter(p -> Optional.ofNullable(p.hunted)),
            Codec.LONG.optionalFieldOf("manifested_at", 0L).forGetter(p -> p.manifestedAt),
            Codec.BOOL.optionalFieldOf("gevriel_defeated", false).forGetter(p -> p.gevrielDefeated),
            Codec.BOOL.optionalFieldOf("mikhael_defeated", false).forGetter(p -> p.mikhaelDefeated),
            CelestialStage.CODEC.listOf().optionalFieldOf("descended", List.of()).forGetter(p -> List.copyOf(p.descended))
    ).apply(instance, CelestialPursuit::new));

    /** What one daily evaluation did. Never shown to players. */
    public enum DayResult {
        /** The pursuit is not switched on. */
        DISABLED,
        /** This day was already evaluated. */
        ALREADY_EVALUATED,
        /** The world's clock went backwards (a command): the day is noted, nothing is rolled. */
        CLOCK_REWOUND,
        /** A manifestation is pending or under way: the day passes without a roll and does not count as quiet. */
        BUSY,
        /** Both named angels have fallen. */
        DONE,
        /** The roll failed: the next day's chance climbs. */
        QUIET,
        /** The roll succeeded: a manifestation is now pending. */
        MANIFEST
    }

    private int sins;
    private final Map<UUID, Integer> contributions;
    private boolean enabled;
    private CelestialStage stage;
    private int quietDays;
    private long lastEvaluatedDay;
    private boolean pending;
    private long pendingSince;
    /** Game time before which an interrupted manifestation may not come back. */
    private long retryAfter;
    private UUID hunter;
    private UUID hunted;
    private long manifestedAt;
    private boolean gevrielDefeated;
    private boolean mikhaelDefeated;
    /** The angels that have come down at least once: until then the Grimmorium does not write their names. */
    private final Set<CelestialStage> descended;

    public CelestialPursuit() {
        this(0, Map.of(), false, CelestialStage.GEVRIEL, 0, NEVER, false, 0L, 0L, Optional.empty(), Optional.empty(), 0L, false, false, List.of());
    }

    private CelestialPursuit(int sins, Map<UUID, Integer> contributions, boolean enabled, CelestialStage stage, int quietDays,
            long lastEvaluatedDay, boolean pending, long pendingSince, long retryAfter, Optional<UUID> hunter, Optional<UUID> hunted, long manifestedAt,
            boolean gevrielDefeated, boolean mikhaelDefeated, List<CelestialStage> descended) {
        this.sins = Math.max(0, sins);
        this.contributions = new HashMap<>(contributions);
        this.enabled = enabled;
        this.stage = stage;
        this.quietDays = Math.max(0, quietDays);
        this.lastEvaluatedDay = lastEvaluatedDay;
        this.pending = pending;
        this.pendingSince = pendingSince;
        this.retryAfter = retryAfter;
        this.hunter = hunter.orElse(null);
        this.hunted = hunted.orElse(null);
        this.manifestedAt = manifestedAt;
        this.gevrielDefeated = gevrielDefeated;
        this.mikhaelDefeated = mikhaelDefeated;
        this.descended = EnumSet.noneOf(CelestialStage.class);
        this.descended.addAll(descended);
        // a fallen angel had come down (saves from before this was recorded)
        if (gevrielDefeated) this.descended.add(CelestialStage.GEVRIEL);
        if (mikhaelDefeated) this.descended.add(CelestialStage.MIKHAEL);
        // the stage can only be as far as the defeats say (guards against a hand-edited save)
        if (mikhaelDefeated) {
            this.stage = CelestialStage.DONE;
        } else if (gevrielDefeated && this.stage == CelestialStage.GEVRIEL) {
            this.stage = CelestialStage.MIKHAEL;
        }
        if (this.hunter == null) {
            this.hunted = null;
        }
    }

    public CelestialPursuit copy() {
        return new CelestialPursuit(this.sins, this.contributions, this.enabled, this.stage, this.quietDays, this.lastEvaluatedDay,
                this.pending, this.pendingSince, this.retryAfter, Optional.ofNullable(this.hunter), Optional.ofNullable(this.hunted), this.manifestedAt,
                this.gevrielDefeated, this.mikhaelDefeated, List.copyOf(this.descended));
    }

    // --- sins ---

    /**
     * {@code player} committed {@code amount} sins. Returns {@code true} only on the call that switches the pursuit on, so the
     * caller says the one line ever said about sins. The first roll comes on the day after {@code today}.
     */
    public boolean addSins(UUID player, int amount, long today, PursuitSettings settings) {
        if (amount <= 0 || player == null) {
            return false;
        }
        this.contributions.merge(player, amount, (a, b) -> (int) Math.min(Integer.MAX_VALUE, (long) a + b));
        this.sins = (int) Math.min(Integer.MAX_VALUE, (long) this.sins + amount);
        if (this.enabled || this.sins < settings.sinThreshold()) {
            return false;
        }
        this.enabled = true;
        this.quietDays = 0;
        this.lastEvaluatedDay = today;
        return true;
    }

    /** Whether {@code player} ever added to the count: only such players may be hunted. */
    public boolean isSinner(UUID player) {
        return player != null && this.contributions.getOrDefault(player, 0) > 0;
    }

    public int sinsOf(UUID player) {
        return this.contributions.getOrDefault(player, 0);
    }

    /** Debug: clears the count and every share. Switching on is permanent, so an enabled pursuit stays enabled. */
    public void clearSins() {
        this.sins = 0;
        this.contributions.clear();
    }

    // --- the daily roll ---

    /** Today's chance for the current angel; 0 while switched off or done. */
    public double currentChance(PursuitSettings settings) {
        return this.enabled && this.stage.isNamed() ? settings.chanceAfter(this.quietDays) : 0.0;
    }

    /** The one evaluation of {@code day}. {@code roll} is uniform in [0, 1); it is only used if a roll actually happens. */
    public DayResult evaluateDay(long day, double roll, long gameTime, PursuitSettings settings) {
        if (!this.enabled) {
            return DayResult.DISABLED;
        }
        if (this.lastEvaluatedDay != NEVER) {
            if (day == this.lastEvaluatedDay) {
                return DayResult.ALREADY_EVALUATED;
            }
            if (day < this.lastEvaluatedDay) {
                this.lastEvaluatedDay = day;
                return DayResult.CLOCK_REWOUND;
            }
        }
        this.lastEvaluatedDay = day;
        if (!this.stage.isNamed()) {
            return DayResult.DONE;
        }
        if (this.pending || this.hunter != null) {
            return DayResult.BUSY;
        }
        if (roll < this.currentChance(settings)) {
            this.markPending(gameTime);
            return DayResult.MANIFEST;
        }
        this.quietDays = Math.min(this.quietDays + 1, 100_000);
        return DayResult.QUIET;
    }

    private void markPending(long gameTime) {
        this.pending = true;
        this.pendingSince = gameTime;
        this.retryAfter = 0L; // a fresh roll carries no cooldown; only an interruption does
    }

    /** Whether a pending angel may descend at {@code gameTime} (an interrupted one waits out its cooldown). */
    public boolean mayDescend(long gameTime) {
        return this.pending && this.hunter == null && this.stage.isNamed() && gameTime >= this.retryAfter;
    }

    /** Debug: the current angel becomes pending at once, outside the daily roll. False if one is already pending or out. */
    public boolean forcePending(long gameTime) {
        if (this.pending || this.hunter != null || !this.stage.isNamed()) {
            return false;
        }
        this.markPending(gameTime);
        return true;
    }

    // --- manifestations ---

    /** The current angel has descended upon {@code prey}: the world's one manifestation. */
    public void beginHunt(UUID hunterId, UUID prey, long gameTime) {
        this.pending = false;
        this.hunter = hunterId;
        this.hunted = prey;
        this.manifestedAt = gameTime;
        this.descended.add(this.stage);
    }

    /**
     * The angel killed its prey. The pursuit stays on, the same angel comes next, and the chance starts over. Returns whether a
     * manifestation was under way.
     */
    public boolean endHunt() {
        boolean had = this.hunter != null;
        this.hunter = null;
        this.hunted = null;
        this.quietDays = 0;
        return had;
    }

    /**
     * The manifestation was cut short without a death on either side (escape, logout, dimension change, time limit, the angel
     * lost to an unload or a restart). The same angel is pending again and may come back once {@code cooldownTicks} have
     * passed; the chance and the days since reset are untouched. Returns whether a manifestation was under way.
     */
    public boolean interruptHunt(long gameTime, int cooldownTicks) {
        if (this.hunter == null) {
            return false;
        }
        this.hunter = null;
        this.hunted = null;
        this.pending = true;
        this.pendingSince = gameTime;
        this.retryAfter = gameTime + Math.max(0, cooldownTicks);
        return true;
    }

    /**
     * The world's angel of {@code which} fell. The defeat is recorded for good; if it was the current angel the sequence moves on
     * and the chance starts over. A defeat never re-arms an earlier angel.
     */
    public void onDefeated(CelestialStage which) {
        this.hunter = null;
        this.hunted = null;
        this.pending = false;
        this.quietDays = 0;
        if (which == CelestialStage.GEVRIEL) {
            this.gevrielDefeated = true;
            if (this.stage == CelestialStage.GEVRIEL) {
                this.stage = CelestialStage.MIKHAEL;
            }
        } else if (which == CelestialStage.MIKHAEL) {
            this.gevrielDefeated = true;
            this.mikhaelDefeated = true;
            this.stage = CelestialStage.DONE;
        }
    }

    /** Debug: the whole world back to before its first sin. */
    public void reset() {
        this.sins = 0;
        this.contributions.clear();
        this.enabled = false;
        this.stage = CelestialStage.GEVRIEL;
        this.quietDays = 0;
        this.lastEvaluatedDay = NEVER;
        this.pending = false;
        this.pendingSince = 0L;
        this.retryAfter = 0L;
        this.hunter = null;
        this.hunted = null;
        this.manifestedAt = 0L;
        this.gevrielDefeated = false;
        this.mikhaelDefeated = false;
        this.descended.clear();
    }

    // --- reads ---

    public int sins() { return this.sins; }
    public Map<UUID, Integer> contributions() { return Map.copyOf(this.contributions); }
    public boolean enabled() { return this.enabled; }
    public CelestialStage stage() { return this.stage; }
    public int quietDays() { return this.quietDays; }
    public long lastEvaluatedDay() { return this.lastEvaluatedDay; }
    public boolean pending() { return this.pending; }
    public long pendingSince() { return this.pendingSince; }
    public long retryAfter() { return this.retryAfter; }
    public Optional<UUID> hunter() { return Optional.ofNullable(this.hunter); }
    public Optional<UUID> hunted() { return Optional.ofNullable(this.hunted); }
    public long manifestedAt() { return this.manifestedAt; }
    public boolean gevrielDefeated() { return this.gevrielDefeated; }
    public boolean mikhaelDefeated() { return this.mikhaelDefeated; }
    /** Whether {@code which} has come down at least once in this world. */
    public boolean hasDescended(CelestialStage which) { return this.descended.contains(which); }
    public boolean isHunter(UUID id) { return id != null && id.equals(this.hunter); }
}
