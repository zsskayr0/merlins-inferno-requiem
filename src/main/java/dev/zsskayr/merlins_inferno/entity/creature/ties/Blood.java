package dev.zsskayr.merlins_inferno.entity.creature.ties;

import dev.zsskayr.merlins_inferno.entity.creature.Coat;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Genes;
import io.netty.buffer.ByteBuf;
import java.util.List;
import java.util.Locale;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What is in the blood of one that was read: what it was born better or worse at than its kind, and what is wrong with it; and by the glasses alone
 * what it hides and may hand on: flaws, colours, and being all white or all black.
 */
public record Blood(Reader by, List<Mark> marks, List<Genes.Flaw> flaws, List<Genes.Flaw> hidden, List<Coat.Hidden> colours, List<Pigment> pigments) {
    /** With what it was read. */
    public enum Reader {
        /** A Collector's Lens: words, and what is to be seen anyway. */
        LENS,
        /** The Collector's Glasses: everything. */
        GLASSES
    }
    /** From the worst to the best there is. */
    public enum Word {
        POOR, WEAK, PLAIN, GOOD, STRONG, SUPERB;
        /** {@code share}: of the most that can be, from -1 to 1. */
        static Word of(double share) { return share <= -.5 ? POOR : share < -.13 ? WEAK : share <= .13 ? PLAIN : share < .45 ? GOOD : share < .75 ? STRONG : SUPERB; }
        public String key() { return "blood.merlins_inferno." + name().toLowerCase(Locale.ROOT); }
    }
    /** One thing it was born with; {@code tenths} of a percent more or less than its kind has of it, 0 when it was read with a lens. */
    public record Mark(Genes.Gift gift, Word word, int tenths) {
        static final StreamCodec<ByteBuf, Mark> CODEC = StreamCodec.composite(one(Genes.Gift.values()), Mark::gift, one(Word.values()), Mark::word, ByteBufCodecs.VAR_INT, Mark::tenths, Mark::new);
        /** As it is shown: "+5.6%". */
        public String percent() { return String.format(Locale.ROOT, "%s%.1f%%", tenths > 0 ? "+" : "", tenths / 10.0); }
    }
    private static <T extends Enum<T>> StreamCodec<ByteBuf, T> one(T[] all) { return ByteBufCodecs.VAR_INT.map(i -> all[Math.floorMod(i, all.length)], Enum::ordinal); }
    public static final StreamCodec<ByteBuf, Blood> CODEC = StreamCodec.composite(one(Reader.values()), Blood::by, Mark.CODEC.apply(ByteBufCodecs.list()), Blood::marks,
            one(Genes.Flaw.values()).apply(ByteBufCodecs.list()), Blood::flaws, one(Genes.Flaw.values()).apply(ByteBufCodecs.list()), Blood::hidden,
            Coat.Hidden.CODEC.apply(ByteBufCodecs.list()), Blood::colours, one(Pigment.values()).apply(ByteBufCodecs.list()), Blood::pigments, Blood::new);

    /** What it is called. */
    public static String key(Genes.Gift gift) { return "blood.merlins_inferno.gift." + gift.name().toLowerCase(Locale.ROOT); }
    public static String key(Genes.Flaw flaw) { return "blood.merlins_inferno.flaw." + flaw.name().toLowerCase(Locale.ROOT); }

    static Blood of(Reader by, Genes genes, Coat coat) {
        boolean all = by == Reader.GLASSES;
        return new Blood(by, java.util.Arrays.stream(Genes.Gift.values()).map(gift -> new Mark(gift, Word.of(genes.share(gift)), all ? (int) Math.round(genes.share(gift) * gift.most() * 1000) : 0)).toList(),
                java.util.Arrays.stream(Genes.Flaw.values()).filter(genes::has).toList(), java.util.Arrays.stream(Genes.Flaw.values()).filter(flaw -> all && genes.hides(flaw)).toList(), all ? coat.hides() : List.of(), all ? coat.melanin().hides() : List.of());
    }
}
