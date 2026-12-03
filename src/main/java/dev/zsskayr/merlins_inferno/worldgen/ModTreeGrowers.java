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
    public static final TreeGrower PALM = new TreeGrower("merlins_inferno:palm", Optional.empty(), Optional.of(net.minecraft.resources.ResourceKey.create(
            net.minecraft.core.registries.Registries.CONFIGURED_FEATURE,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(dev.zsskayr.merlins_inferno.Merlins_inferno.MODID, "evergarden/palm_growth"))), Optional.empty());
    public static final TreeGrower ASHWOOD = new TreeGrower("ashwood", Optional.empty(), Optional.of(ModConfiguredFeatures.ASHWOOD_TREE), Optional.empty());

    /** Briarwood grows into Ashwood's shapes in its own wood (data/.../configured_feature/evergarden/briarwood_tree.json). */
    public static final TreeGrower BRIARWOOD = new TreeGrower("briarwood", Optional.empty(), Optional.of(net.minecraft.resources.ResourceKey.create(
            net.minecraft.core.registries.Registries.CONFIGURED_FEATURE,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(dev.zsskayr.merlins_inferno.Merlins_inferno.MODID, "evergarden/briarwood_tree"))),
            Optional.empty());
    // No Rowanwood grower on purpose - no sapling exists for it (see ModBlocks). Its
    // ConfiguredFeature is still registered and placed naturally (see ModTreeProvider), just never
    // reachable from a player-planted sapling.

    public static final TreeGrower AMBER = new TreeGrower("amber", Optional.empty(), Optional.of(net.minecraft.resources.ResourceKey.create(
            net.minecraft.core.registries.Registries.CONFIGURED_FEATURE,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(dev.zsskayr.merlins_inferno.Merlins_inferno.MODID, "evergarden/amberwood_tree"))), Optional.empty());

    public static final TreeGrower HAUNTED = new TreeGrower("merlins_inferno:haunted", Optional.empty(), Optional.of(net.minecraft.resources.ResourceKey.create(
            net.minecraft.core.registries.Registries.CONFIGURED_FEATURE,
            net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(dev.zsskayr.merlins_inferno.Merlins_inferno.MODID, "haunted_tree"))), Optional.empty());

    private ModTreeGrowers() {
    }
}
