package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.entity.creature.ties.LineagePage.Relative;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What there is to be told of an egg that lies in a Nest: how far it has come, in days; the minutes left, or 0 while it only
 * waits; how it stands; its mother and father, where anybody knows of them; and whose it is, {@code mine} being whoever looks.
 * Its sex and its nature are for the day it hatches.
 */
public record EggPage(float days, int minutes, State state, List<Optional<Relative>> parents, String keeper, boolean mine) {
    /** The last three: why it does not come along. */
    public enum State { WARMS, READY, UNFINISHED, OTHER_KIND, FULL;
        public boolean stalled() { return ordinal() >= UNFINISHED.ordinal(); }
    }
    public static final StreamCodec<RegistryFriendlyByteBuf, EggPage> CODEC = StreamCodec.composite(
            ByteBufCodecs.FLOAT, EggPage::days, ByteBufCodecs.VAR_INT, EggPage::minutes,
            ByteBufCodecs.VAR_INT.map(i -> State.values()[Math.clamp(i, 0, State.values().length - 1)], State::ordinal), EggPage::state,
            ByteBufCodecs.optional(Relative.CODEC).apply(ByteBufCodecs.list()), EggPage::parents,
            ByteBufCodecs.STRING_UTF8, EggPage::keeper, ByteBufCodecs.BOOL, EggPage::mine, EggPage::new);

    /** The day it is in, of three. */
    public int day() { return Math.clamp((int) days + 1, 1, 3); }
    /** Minutes until it is ready at that speed, begun ones counted; 0 when it does not come along or is there. */
    static int minutes(long warmth, double speed) { return speed <= 0 ? 0 : (int) Math.ceil(Math.max(0, EggData.HATCHES - warmth) / speed / 1200); }
}
