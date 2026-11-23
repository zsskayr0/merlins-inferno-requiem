package dev.zsskayr.merlins_inferno.worldgen;

import java.util.Optional;

import net.minecraft.world.level.block.grower.TreeGrower;

/**
 * {@link TreeGrower}s for the saplings this mod adds - what a sapling actually grows into on
 * bonemeal/random tick, referencing the {@code ConfiguredFeature} keys in
 * {@link ModConfiguredFeatures}. {@code TreeGrower}'s constructor self-registers into its own
 * internal by-name map (same as vanilla's {@code TreeGrower.OAK} etc.), so just constructing
 * these is enough.
 */
public final class ModTreeGrowers {
    public static final TreeGrower ASHWOOD = new TreeGrower("ashwood", Optional.empty(), Optional.of(ModConfiguredFeatures.ASHWOOD_TREE), Optional.empty());

    /** Briarwood grows only as a 2 x 2 planting, into Dark Oak's shape (data/.../configured_feature/evergarden/briarwood.json). */
    public static final TreeGrower BRIARWOOD = new TreeGrower("briarwood", Optional.of(net.minecraft.resources.ResourceKey.create(
            net.minecraft.core.registries.Registries.CONFIGURED_FEATURE,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(dev.zsskayr.merlins_inferno.Merlins_inferno.MODID, "evergarden/briarwood"))),
            Optional.empty(), Optional.empty());
    // No Rowanwood grower on purpose - no sapling exists for it (see ModBlocks). Its
    // ConfiguredFeature is still registered and placed naturally (see ModTreeProvider), just never
    // reachable from a player-planted sapling.

    private ModTreeGrowers() {
    }
}
