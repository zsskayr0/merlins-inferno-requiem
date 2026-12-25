package dev.zsskayr.merlins_inferno.entity.wyvern;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.ResourceKey;
import net.minecraft.world.level.Level;

/** A place a player has written down for their wyverns to fly to. {@code id} is the player's own count, never used twice while it is listed. */
public record SavedPlace(int id, String name, ResourceKey<Level> dimension, BlockPos pos, boolean favorite) {
    /** How many a player may keep, and how long a name may be. */
    public static final int MOST = 64, LONGEST = 24;

    public static final Codec<SavedPlace> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.INT.fieldOf("id").forGetter(SavedPlace::id), Codec.STRING.fieldOf("name").forGetter(SavedPlace::name),
            Level.RESOURCE_KEY_CODEC.fieldOf("dimension").forGetter(SavedPlace::dimension), BlockPos.CODEC.fieldOf("pos").forGetter(SavedPlace::pos),
            Codec.BOOL.optionalFieldOf("favorite", false).forGetter(SavedPlace::favorite)).apply(i, SavedPlace::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, SavedPlace> STREAM = StreamCodec.composite(
            ByteBufCodecs.VAR_INT, SavedPlace::id, ByteBufCodecs.STRING_UTF8, SavedPlace::name,
            ResourceKey.streamCodec(Registries.DIMENSION), SavedPlace::dimension, BlockPos.STREAM_CODEC, SavedPlace::pos,
            ByteBufCodecs.BOOL, SavedPlace::favorite, SavedPlace::new);

    // ---- a player's list; each change gives a new one

    /** What a name comes to once it is written, empty when there is nothing left of it. */
    public static String clean(String name) {
        StringBuilder out = new StringBuilder();
        name.codePoints().filter(c -> !Character.isISOControl(c) && c != 167 && Character.getType(c) != Character.FORMAT).forEach(out::appendCodePoint);
        String kept = out.toString().strip();
        return kept.length() <= LONGEST ? kept : kept.substring(0, kept.offsetByCodePoints(0, Math.min(LONGEST, kept.codePointCount(0, kept.length())))).strip();
    }
    /** The same list when it is full or the name is empty. */
    public static List<SavedPlace> with(List<SavedPlace> all, String name, ResourceKey<Level> dimension, BlockPos pos) {
        String kept = clean(name);
        if (kept.isEmpty() || all.size() >= MOST) return all;
        var out = new ArrayList<>(all);
        out.add(new SavedPlace(all.stream().mapToInt(SavedPlace::id).max().orElse(0) + 1, kept, dimension, pos, false));
        return List.copyOf(out);
    }
    public static List<SavedPlace> without(List<SavedPlace> all, int id) { return all.stream().filter(p -> p.id != id).toList(); }
    public static List<SavedPlace> favored(List<SavedPlace> all, int id) {
        return all.stream().map(p -> p.id == id ? new SavedPlace(id, p.name, p.dimension, p.pos, !p.favorite) : p).toList();
    }
}
