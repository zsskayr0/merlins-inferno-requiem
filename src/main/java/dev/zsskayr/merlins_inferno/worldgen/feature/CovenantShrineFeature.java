package dev.zsskayr.merlins_inferno.worldgen.feature;

import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.NoneFeatureConfiguration;

import dev.zsskayr.merlins_inferno.covenant.CovenantShrine;

/** A rare Covenant shrine out in the Overworld (new chunks only, as any feature); skipped on water or steep ground. */
public class CovenantShrineFeature extends Feature<NoneFeatureConfiguration> {
    public CovenantShrineFeature() {
        super(NoneFeatureConfiguration.CODEC);
    }

    @Override
    public boolean place(FeaturePlaceContext<NoneFeatureConfiguration> context) {
        if (!CovenantShrine.suitable(context.level(), context.origin())) return false;
        CovenantShrine.build(context.level(), context.origin(), context.random());
        return true;
    }
}
