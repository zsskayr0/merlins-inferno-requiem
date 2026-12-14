package dev.zsskayr.merlins_inferno.block.tomb;

import javax.annotation.Nullable;

import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;

/**
 * The soil a buried coffin fills its cells with, so the grave matches the ground around it. Any block in
 * {@code #merlins_inferno:burial_soil} buries a coffin; the closest of these textures stands in for it (grass, podzol and the
 * like show as dirt, since their tops are tinted or overgrown).
 */
public enum CoffinSoil implements StringRepresentable {
    DIRT("dirt"),
    COARSE_DIRT("coarse_dirt"),
    MUD("mud"),
    GRAVEL("gravel"),
    SOUL_SOIL("soul_soil"),
    MIRE_SOIL("mire_soil"),
    GRAVE_SAND("grave_sand");

    public static final TagKey<Block> BURIAL_SOIL = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "burial_soil"));

    private final String name;

    CoffinSoil(String name) {
        this.name = name;
    }

    @Override
    public String getSerializedName() {
        return this.name;
    }

    /** The soil this block buries a coffin in, or null when it does not count as soil. */
    @Nullable
    public static CoffinSoil of(BlockState state) {
        if (!state.is(BURIAL_SOIL)) {
            return null;
        }
        if (state.is(ModBlocks.MIRE_SOIL.get())) {
            return MIRE_SOIL;
        }
        if (state.is(ModBlocks.GRAVE_SAND.get())) {
            return GRAVE_SAND;
        }
        if (state.is(Blocks.COARSE_DIRT)) {
            return COARSE_DIRT;
        }
        if (state.is(Blocks.MUD) || state.is(Blocks.MUDDY_MANGROVE_ROOTS)) {
            return MUD;
        }
        if (state.is(Blocks.GRAVEL)) {
            return GRAVEL;
        }
        if (state.is(Blocks.SOUL_SOIL) || state.is(Blocks.SOUL_SAND)) {
            return SOUL_SOIL;
        }
        return DIRT;
    }
}
