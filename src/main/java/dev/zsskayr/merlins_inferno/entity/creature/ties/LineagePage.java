package dev.zsskayr.merlins_inferno.entity.creature.ties;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.wyvern.CallKind;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.server.MinecraftServer;

/**
 * Where a mount comes from and who came from it, as its owner is sent it. {@code parents}: mother, father, then her mother and father
 * and his; nothing for one nobody knows of. {@code blood}: only once it was read.
 */
public record LineagePage(List<Optional<Relative>> parents, List<Relative> siblings, List<Relative> young, Optional<Blood> blood) {
    static final int MOTHER = 0, FATHER = 1, PARENTS = 6, MOST = 24;

    /**
     * One of its line: {@code symbol} is the name of its kind's mark, {@code coat} what it looks like, {@code died} the world's day it died on, the first being 1,
     * or 0; {@code keeper} whose it is, or nothing for its own owner's; {@code wild} for one that never was anybody's; {@code half} for a brother or sister by one parent only.
     */
    public record Relative(String symbol, Component name, String coat, boolean female, int died, String keeper, boolean wild, boolean half) {
        public static final StreamCodec<RegistryFriendlyByteBuf, Relative> CODEC = StreamCodec.of((to, one) -> {
            to.writeUtf(one.symbol);
            ComponentSerialization.STREAM_CODEC.encode(to, one.name);
            to.writeUtf(one.coat);
            to.writeBoolean(one.female);
            to.writeVarInt(one.died);
            to.writeUtf(one.keeper);
            to.writeBoolean(one.wild);
            to.writeBoolean(one.half);
        }, from -> new Relative(from.readUtf(), ComponentSerialization.STREAM_CODEC.decode(from), from.readUtf(), from.readBoolean(), from.readVarInt(), from.readUtf(), from.readBoolean(), from.readBoolean()));
    }
    public static final StreamCodec<RegistryFriendlyByteBuf, LineagePage> CODEC = StreamCodec.composite(
            ByteBufCodecs.optional(Relative.CODEC).apply(ByteBufCodecs.list()), LineagePage::parents, Relative.CODEC.apply(ByteBufCodecs.list()), LineagePage::siblings,
            Relative.CODEC.apply(ByteBufCodecs.list()), LineagePage::young, ByteBufCodecs.optional(Blood.CODEC), LineagePage::blood, LineagePage::new);

    public Optional<Relative> mother() { return parents.get(MOTHER); }
    public Optional<Relative> father() { return parents.get(FATHER); }

    /** The ids of those above one: its mother and father, and theirs, in the order of the page; null where nobody knows. */
    static UUID[] above(Lineage all, UUID mother, UUID father) {
        UUID[] ids = new UUID[PARENTS];
        ids[MOTHER] = mother;
        ids[FATHER] = father;
        for (int i = 0; i < 2; i++) {
            Lineage.Entry one = all.of(ids[i]);
            if (one == null) continue;
            ids[2 + 2 * i] = one.mother();
            ids[3 + 2 * i] = one.father();
        }
        return ids;
    }

    /** Where one's blood was not read by whoever looks: nothing of it is told, its line neither. */
    private static final LineagePage UNREAD = new LineagePage(java.util.Collections.nCopies(PARENTS, Optional.empty()), List.of(), List.of(), Optional.empty());

    /** What it tells to one who reads it with that; null for nothing at all. Server only. */
    public static LineagePage of(CreatureMount mob, Blood.Reader by) {
        if (by == null) return UNREAD;
        MinecraftServer server = mob.level().getServer();
        Lineage all = Lineage.of(server);
        all.notes(mob);
        Lineage.Entry own = all.of(mob.getUUID());
        List<Optional<Relative>> parents = new ArrayList<>();
        for (UUID one : above(all, own.mother(), own.father())) parents.add(Optional.ofNullable(all.of(one)).map(other -> relative(server, other, own, false)));
        List<Relative> siblings = all.siblings(own).stream().sorted(Comparator.comparing((Lineage.Entry one) -> half(one, own))).limit(MOST).map(one -> relative(server, one, own, half(one, own))).toList();
        List<Relative> young = all.children(mob.getUUID()).stream().limit(MOST).map(one -> relative(server, one, own, false)).toList();
        return new LineagePage(List.copyOf(parents), siblings, young, Optional.of(Blood.of(by, mob.genes(), mob.coat())));
    }
    /** The mother and the father of one that is not born yet, to be told to anybody; {@code keeper} is whose it is, or null. Server only. */
    public static List<Optional<Relative>> parents(MinecraftServer server, UUID mother, UUID father, UUID keeper) {
        Lineage all = Lineage.of(server);
        Lineage.Entry to = new Lineage.Entry(new UUID(0, 0), "", "", false, keeper, mother, father, -1);
        return List.of(Optional.ofNullable(all.of(mother)).map(one -> relative(server, one, to, false)), Optional.ofNullable(all.of(father)).map(one -> relative(server, one, to, false)));
    }
    static boolean half(Lineage.Entry a, Lineage.Entry b) { return a.mother() == null || a.father() == null || !a.mother().equals(b.mother()) || !a.father().equals(b.father()); }
    private static Relative relative(MinecraftServer server, Lineage.Entry one, Lineage.Entry to, boolean half) {
        boolean ours = one.owner() == null || one.owner().equals(to.owner());
        return new Relative(CallKind.symbol(one.coat()), one.name().isEmpty() ? Component.translatable(CallKind.nameKey(one.coat())) : Component.literal(one.name()), one.coat(), one.female(), (int) (one.died() + 1),
                ours || server.getProfileCache() == null ? "" : server.getProfileCache().get(one.owner()).map(com.mojang.authlib.GameProfile::getName).orElse(""), one.owner() == null, half);
    }
}
