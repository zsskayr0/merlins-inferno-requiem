package dev.zsskayr.merlins_inferno.entity.creature.ties;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Heredity;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.IndividualityWeights;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.util.RandomSource;

/** One that is on its way: all it will have of its parents, settled while both were at hand. {@code nature} is written as {@link Individuality#encode}. */
public record Unborn(String coat, String nature, boolean female, UUID mother, UUID father) {
    public static final Codec<Unborn> CODEC = RecordCodecBuilder.create(i -> i.group(
            Codec.STRING.fieldOf("coat").forGetter(Unborn::coat), Codec.STRING.fieldOf("nature").forGetter(Unborn::nature),
            Codec.BOOL.fieldOf("female").forGetter(Unborn::female),
            UUIDUtil.CODEC.fieldOf("mother").forGetter(Unborn::mother), UUIDUtil.CODEC.fieldOf("father").forGetter(Unborn::father)).apply(i, Unborn::new));

    public static Unborn of(CreatureMount mother, CreatureMount father, String coat, String species) {
        RandomSource random = mother.getRandom();
        Individuality nature = Heredity.young(new Heredity.Parent(mother.individuality(), mother.getUUID()), new Heredity.Parent(father.individuality(), father.getUUID()),
                species, IndividualityWeights.of(species), random);
        return new Unborn(coat, nature.encode(), random.nextBoolean(), mother.getUUID(), father.getUUID());
    }
}
