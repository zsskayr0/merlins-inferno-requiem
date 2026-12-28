package dev.zsskayr.merlins_inferno.mixin;

import java.util.List;
import java.util.function.Supplier;
import net.minecraft.world.level.biome.FeatureSorter;
import net.minecraft.world.level.chunk.ChunkGenerator;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** All that grows in the biomes of a dimension, in the order the game places it. */
@Mixin(ChunkGenerator.class)
public interface ChunkGeneratorAccessor {
    @Accessor("featuresPerStep") Supplier<List<FeatureSorter.StepFeatureData>> merlins_inferno$featuresPerStep();
}
