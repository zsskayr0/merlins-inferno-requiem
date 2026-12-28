package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FluidState;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

/** The light asks an egg how much of it gets through from its own thread, while chunks are being made. An egg that looks at the world then stops the server for good. */
class EggLightTest {
    /** A world that nobody may look at. */
    private static final BlockGetter CLOSED = new BlockGetter() {
        @Override public BlockEntity getBlockEntity(BlockPos pos) { throw new IllegalStateException("looked at the world"); }
        @Override public BlockState getBlockState(BlockPos pos) { throw new IllegalStateException("looked at the world"); }
        @Override public FluidState getFluidState(BlockPos pos) { throw new IllegalStateException("looked at the world"); }
        @Override public int getHeight() { return 384; }
        @Override public int getMinBuildHeight() { return -64; }
    };

    @BeforeAll static void boot() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ((MappedRegistry<Block>) BuiltInRegistries.BLOCK).unfreeze();
    }

    @Test void theLightNeverLooksAtTheWorldForAnEgg() {
        for (WyvernSpecies species : WyvernSpecies.values()) {
            Block egg = Registry.register(BuiltInRegistries.BLOCK, ResourceLocation.fromNamespaceAndPath("egg_light_test", species.id()),
                    new WyvernEggBlock(species, BlockBehaviour.Properties.of().noOcclusion()));
            for (BlockState state : egg.getStateDefinition().getPossibleStates()) {
                assertThrows(IllegalStateException.class, () -> state.getShape(CLOSED, BlockPos.ZERO), "its shape does look");
                assertEquals(state.getValue(WyvernEggBlock.WATERLOGGED) ? 1 : 0, state.getLightBlock(CLOSED, BlockPos.ZERO));
                assertFalse(state.canOcclude());
            }
        }
    }
}
