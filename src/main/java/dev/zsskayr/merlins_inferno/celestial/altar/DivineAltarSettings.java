package dev.zsskayr.merlins_inferno.celestial.altar;

import java.util.Optional;

/**
 * The divine altar's numbers, read from the config ({@code divineAltar}) into one immutable value so the rules
 * ({@link DivineAltarRules}) can be tested on their own. Every default is a placeholder.
 *
 * @param gevrielOffering        what calling Gevri'el costs, besides the halo (see {@link Offering#parse}); none by default
 * @param mikhaelOffering        the same for Mikha'el
 * @param defeatCooldownTicks    how long an altar rests after its angel is defeated (one game day, like the Sacred Altar)
 * @param failureCooldownTicks   how long it rests after an encounter that failed
 * @param leashRadius            how far (blocks) the angel may stray from its altar before it is pulled back
 * @param abandonTicks           the encounter fails when no participant has been within the leash for this long
 * @param clearWidth             the free space the altar needs around it (odd, centred on the altar)
 * @param clearHeight            and above its base
 */
public record DivineAltarSettings(Offering gevrielOffering, Offering mikhaelOffering, int defeatCooldownTicks,
        int failureCooldownTicks, int leashRadius, int abandonTicks, int clearWidth, int clearHeight) {

    public static final DivineAltarSettings DEFAULTS = new DivineAltarSettings(Offering.NONE, Offering.NONE, 24000, 1200, 32, 1200, 9, 8);

    public DivineAltarSettings {
        gevrielOffering = gevrielOffering == null ? Offering.NONE : gevrielOffering;
        mikhaelOffering = mikhaelOffering == null ? Offering.NONE : mikhaelOffering;
        defeatCooldownTicks = Math.max(0, defeatCooldownTicks);
        failureCooldownTicks = Math.max(0, failureCooldownTicks);
        leashRadius = Math.max(8, leashRadius);
        abandonTicks = Math.max(20, abandonTicks);
        clearWidth = Math.max(3, clearWidth | 1); // odd, so it centres on the altar
        clearHeight = Math.max(2, clearHeight);
    }

    public Offering offering(DivineAltarRules.Angel angel) {
        return angel == DivineAltarRules.Angel.GEVRIEL ? this.gevrielOffering : this.mikhaelOffering;
    }

    /**
     * An item and how many of it an invocation consumes. Written in the config as {@code "namespace:item"} or
     * {@code "namespace:item*count"}; an empty value is {@link #NONE} (nothing asked).
     */
    public record Offering(String itemId, int count) {
        public static final Offering NONE = new Offering("", 0);

        public Offering {
            itemId = itemId == null ? "" : itemId.trim();
            count = itemId.isEmpty() ? 0 : Math.max(1, count);
        }

        public boolean isNone() {
            return this.itemId.isEmpty();
        }

        /** The offering written in {@code text}, or empty if it cannot be read (the config then asks nothing). */
        public static Optional<Offering> parse(String text) {
            if (text == null || text.isBlank()) {
                return Optional.of(NONE);
            }
            String id = text.trim();
            int count = 1;
            int star = id.lastIndexOf('*');
            if (star >= 0) {
                try {
                    count = Integer.parseInt(id.substring(star + 1).trim());
                } catch (NumberFormatException e) {
                    return Optional.empty();
                }
                id = id.substring(0, star).trim();
                if (count < 1) {
                    return Optional.empty();
                }
            }
            if (id.isEmpty() || !id.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")) {
                return Optional.empty();
            }
            return Optional.of(new Offering(id, count));
        }
    }
}
