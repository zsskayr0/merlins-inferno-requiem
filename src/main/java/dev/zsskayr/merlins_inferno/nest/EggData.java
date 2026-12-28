package dev.zsskayr.merlins_inferno.nest;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernWild;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.util.RandomSource;
import net.minecraft.world.item.ItemStack;

/**
 * What a wyvern's egg holds: the colours of the one inside, which dye its shell, how its scales fell (seed), its sex,
 * how long it has been kept as it must, who planted it last and where; and, of one that was laid by somebody's,
 * all it has of its parents. A client is told only what the shell shows.
 */
public record EggData(String coat, int seed, int sex, long warmth, Optional<UUID> keeper, Optional<GlobalPos> home, Optional<Unborn> line, boolean wild) {
    public EggData(String coat, int seed, int sex, long warmth, Optional<UUID> keeper, Optional<GlobalPos> home, Optional<Unborn> line) { this(coat, seed, sex, warmth, keeper, home, line, false); }
    public EggData(String coat, int seed, int sex, long warmth, Optional<UUID> keeper, Optional<GlobalPos> home) { this(coat, seed, sex, warmth, keeper, home, Optional.empty()); }
    /** Three days of the right place. */
    public static final long DAY = 24000, HATCHES = 3 * DAY;
    private static final int UNKNOWN = 0, MALE = 1, FEMALE = 2;
    public static final Codec<EggData> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("coat").forGetter(EggData::coat),
            Codec.INT.optionalFieldOf("seed", 0).forGetter(EggData::seed),
            Codec.INT.optionalFieldOf("sex", UNKNOWN).forGetter(EggData::sex),
            Codec.LONG.optionalFieldOf("warmth", 0L).forGetter(EggData::warmth),
            UUIDUtil.CODEC.optionalFieldOf("keeper").forGetter(EggData::keeper),
            GlobalPos.CODEC.optionalFieldOf("home").forGetter(EggData::home),
            Unborn.CODEC.optionalFieldOf("line").forGetter(EggData::line),
            Codec.BOOL.optionalFieldOf("wild", false).forGetter(EggData::wild)).apply(i, EggData::new));
    public static final StreamCodec<RegistryFriendlyByteBuf, EggData> STREAM_CODEC = StreamCodec.composite(
            ByteBufCodecs.STRING_UTF8, EggData::coat, ByteBufCodecs.INT, EggData::seed, EggData::shell);

    /** Only what its shell shows. */
    static EggData shell(String coat, int seed) { return new EggData(coat, seed, UNKNOWN, 0, Optional.empty(), Optional.empty()); }
    /** One laid in the wild. */
    public static EggData wild(WyvernSpecies species, RandomSource random) {
        return new EggData(WyvernWild.roll(species, random).id(), random.nextInt(), random.nextBoolean() ? FEMALE : MALE, 0, Optional.empty(), Optional.empty());
    }
    /** One laid in a wild nest by two that live there. */
    static EggData wild(Unborn line, RandomSource random) {
        return new EggData(line.coat(), random.nextInt(), line.female() ? FEMALE : MALE, 0, Optional.empty(), Optional.empty(), Optional.of(line), true);
    }
    /** One laid by one of theirs. */
    static EggData laid(Unborn line, UUID keeper, RandomSource random) {
        return new EggData(line.coat(), random.nextInt(), line.female() ? FEMALE : MALE, 0, Optional.ofNullable(keeper), Optional.empty(), Optional.of(line));
    }
    /** What this egg holds, or the plainest of its kind when nothing was ever written on it. */
    public static EggData of(ItemStack stack, WyvernSpecies species) {
        EggData data = stack.get(NestContent.EGG_DATA.get());
        return data == null ? plain(species) : data;
    }
    public static EggData plain(WyvernSpecies species) { return shell(WyvernCoat.of(species).id(), 7); }

    /** The colours of its shell; the plainest of its kind when what is written cannot be read. */
    public WyvernCoat colours(WyvernSpecies species) {
        WyvernCoat read = WyvernCoat.read(coat);
        return read != null && read.species == species ? read : WyvernCoat.of(species);
    }
    public boolean female(RandomSource random) { return sex == UNKNOWN ? random.nextBoolean() : sex == FEMALE; }
    /** Laid in the wild, and nobody has planted it yet. */
    public boolean waits() { return keeper.isEmpty() && (wild || line.isEmpty()); }
    public boolean ready() { return warmth >= HATCHES; }
    public EggData warmed(long ticks) { return new EggData(coat, seed, sex, Math.min(HATCHES, warmth + ticks), keeper, home, line, wild); }
    EggData at(long warmth) { return new EggData(coat, seed, sex, Math.clamp(warmth, 0, HATCHES), keeper, home, line, wild); }
    public EggData planted(GlobalPos where) { return new EggData(coat, seed, sex, warmth, keeper, Optional.of(where), line, wild); }
    public EggData keptBy(UUID who) { return new EggData(coat, seed, sex, warmth, Optional.of(who), home, line, wild); }
}
