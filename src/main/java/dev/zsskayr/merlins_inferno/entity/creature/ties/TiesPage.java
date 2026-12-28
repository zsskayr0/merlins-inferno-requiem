package dev.zsskayr.merlins_inferno.entity.creature.ties;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Manner;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.Favourites;
import dev.zsskayr.merlins_inferno.entity.wyvern.CallKind;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernRoster;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** What a mount's profile tells of the company it keeps, as its owner is sent it. {@code grief}: whom it mourns, or nobody. */
public record TiesPage(boolean favourite, Optional<Manner> manner, String grief, boolean left, List<Other> others, List<Told> lately) {
    /** Another that it has met; {@code symbol} is the name of its kind's mark, {@code mate} whether the two are a couple,
     * and {@code keeper} whose it is, or nothing for its own owner's. */
    public record Other(String symbol, Component name, Tie.Word word, boolean mate, String keeper) {
        public Other(String symbol, Component name, Tie.Word word, boolean mate) { this(symbol, name, word, mate, ""); }
        public Other(String symbol, Component name, Tie.Word word) { this(symbol, name, word, false); }
        static final StreamCodec<RegistryFriendlyByteBuf, Other> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Other::symbol,
                ComponentSerialization.STREAM_CODEC, Other::name, one(Tie.Word.values()), Other::word,
                ByteBufCodecs.BOOL, Other::mate, ByteBufCodecs.STRING_UTF8, Other::keeper, Other::new);
        /** Here and not in the page: this has to load without it, for the page is made out of this. */
        private static <T extends Enum<T>> StreamCodec<io.netty.buffer.ByteBuf, T> one(T[] all) {
            return ByteBufCodecs.VAR_INT.map(i -> all[Math.floorMod(i, all.length)], Enum::ordinal);
        }
    }
    /** One line of its last days; the world's first day is 1. */
    public record Told(int day, Component sentence) {
        static final StreamCodec<RegistryFriendlyByteBuf, Told> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, Told::day,
                ComponentSerialization.STREAM_CODEC, Told::sentence, Told::new);
    }
    public static final StreamCodec<RegistryFriendlyByteBuf, TiesPage> CODEC = StreamCodec.composite(ByteBufCodecs.BOOL, TiesPage::favourite,
            ByteBufCodecs.optional(Other.one(Manner.values())), TiesPage::manner, ByteBufCodecs.STRING_UTF8, TiesPage::grief, ByteBufCodecs.BOOL, TiesPage::left,
            Other.CODEC.apply(ByteBufCodecs.list()), TiesPage::others, Told.CODEC.apply(ByteBufCodecs.list()), TiesPage::lately, TiesPage::new);

    /** The one it is a couple with, those there is trouble with, then the closest; the ones it hardly knows come last. */
    private static final List<Tie.Word> ORDER = List.of(Tie.Word.FEUDING, Tie.Word.RIVALS, Tie.Word.STRAINED, Tie.Word.FRIENDS, Tie.Word.FAMILIAR, Tie.Word.WARY, Tie.Word.STRANGERS);
    static List<Other> ordered(List<Other> others) {
        return others.stream().sorted(Comparator.comparingInt((Other o) -> o.mate ? -1 : ORDER.indexOf(o.word)).thenComparing(o -> o.name.getString())).toList();
    }

    /** Server only. */
    public static TiesPage of(CreatureMount mob) {
        var server = mob.level().getServer();
        Ties ties = Ties.of(server);
        Life life = mob.company.remembered();
        var roster = WyvernRoster.get(server);
        List<Other> others = new ArrayList<>();
        ties.each(mob.getUUID(), (id, tie) -> {
            var entry = roster.of(id);
            if (entry == null) return;
            boolean ours = entry.owner.equals(mob.getOwnerUUID());
            // of the others' only those that are something to it: there may be many
            if (!ours && !tie.mates() && (tie.word() == Tie.Word.STRANGERS || tie.word() == Tie.Word.WARY)) return;
            others.add(new Other(CallKind.symbol(entry.coat), entry.name.isEmpty() ? Component.translatable(CallKind.nameKey(entry.coat)) : Component.literal(entry.name), tie.word(), tie.mates(),
                    ours || server.getProfileCache() == null ? "" : server.getProfileCache().get(entry.owner).map(com.mojang.authlib.GameProfile::getName).orElse("")));
        });
        return new TiesPage(mob.getOwnerUUID() != null && mob.getUUID().equals(Favourites.of(server).of(mob.getOwnerUUID())), Optional.ofNullable(mob.bond().manner()),
                life.mourning == null ? "" : life.mourning.name, life.left(), ordered(others),
                life.lines().stream().map(line -> new Told((int) line.day() + 1, mob.company.sentence(line))).toList());
    }
}
