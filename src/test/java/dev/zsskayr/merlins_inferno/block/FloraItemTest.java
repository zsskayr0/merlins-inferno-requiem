package dev.zsskayr.merlins_inferno.block;

import dev.zsskayr.merlins_inferno.block.flora.FloraBlock;
import dev.zsskayr.merlins_inferno.block.flora.FloraFamily;
import dev.zsskayr.merlins_inferno.block.flora.FloraItem;
import dev.zsskayr.merlins_inferno.block.flora.FloraSpecies;
import dev.zsskayr.merlins_inferno.block.flora.TallFloraBlock;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import net.minecraft.SharedConstants;
import net.minecraft.core.MappedRegistry;
import net.minecraft.core.Registry;
import net.minecraft.core.component.DataComponents;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class FloraItemTest {
    private static Block low, tall, reeds;
    private static FloraItem flowers, reedsItem;

    @BeforeAll
    static void boot() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        ((MappedRegistry<Block>) BuiltInRegistries.BLOCK).unfreeze();
        ((MappedRegistry<Item>) BuiltInRegistries.ITEM).unfreeze();
        low = register("low", () -> new FloraBlock.Wildflowers(BlockBehaviour.Properties.of()));
        tall = register("tall", () -> new TallFloraBlock.TallWildflowers(BlockBehaviour.Properties.of()));
        reeds = register("reeds", () -> new TallFloraBlock.Reeds(BlockBehaviour.Properties.of()));
        flowers = item("low", low, tall);
        reedsItem = item("reeds", reeds);
    }

    private static Block register(String name, Supplier<Block> block) {
        return Registry.register(BuiltInRegistries.BLOCK, ResourceLocation.fromNamespaceAndPath("flora_test", name), block.get());
    }

    private static FloraItem item(String name, Block... blocks) {
        FloraItem item = Registry.register(BuiltInRegistries.ITEM, ResourceLocation.fromNamespaceAndPath("flora_test", name), new FloraItem(new Item.Properties(), blocks));
        item.registerBlocks(Item.BY_BLOCK, item);
        return item;
    }

    @Test
    void aFreshItemIsAnyPlantOfTheFamily() {
        ItemStack fresh = new ItemStack(flowers);
        assertNull(flowers.species(fresh));
        assertEquals(0, flowers.modelIndex(fresh));
        assertEquals(low.getDescriptionId(), flowers.getDescriptionId(fresh));
    }

    @Test
    void aPickedPlantKeepsItsSpeciesWhicheverBlockHoldsIt() {
        List<String> names = new ArrayList<>();
        for (Block block : List.of(low, tall)) {
            var property = ((FloraFamily) block).species();
            for (FloraSpecies species : property.getPossibleValues()) {
                BlockState state = ((FloraFamily) block).withSpecies(block.defaultBlockState(), species);
                assertEquals(species, ((FloraFamily) block).speciesOf(state));
                ItemStack picked = ((FloraFamily) block).stackOf(state);
                assertSame(flowers, picked.getItem(), "the two-block flowers have the item of the family");
                assertEquals(species, flowers.species(picked));
                assertEquals((species.ordinal() + 1) / 8F, flowers.modelIndex(picked));
                assertEquals(state, picked.get(DataComponents.BLOCK_STATE).apply(block.defaultBlockState()));
                assertTrue(ItemStack.isSameItemSameComponents(picked, ((FloraFamily) block).stackOf(state)), "two of one plant stack");
                assertFalse(ItemStack.isSameItemSameComponents(picked, new ItemStack(flowers)));
                names.add(flowers.getDescriptionId(picked));
            }
        }
        assertEquals(6, names.stream().distinct().count());
    }

    @Test
    void weedsAreAlwaysFullOfWaterAndShareOneItem() {
        Block weed = register("weed", () -> new dev.zsskayr.merlins_inferno.block.flora.RiverWeedBlock(BlockBehaviour.Properties.of()));
        Block tallWeed = register("tall_weed", () -> new dev.zsskayr.merlins_inferno.block.flora.RiverWeedBlock.Tall(BlockBehaviour.Properties.of()));
        FloraItem item = item("weed", weed, tallWeed);
        for (Block block : List.of(weed, tallWeed)) {
            for (BlockState state : block.getStateDefinition().getPossibleStates()) {
                state.initCache();
                assertTrue(state.getFluidState().isSource());
                assertSame(item, ((FloraFamily) block).stackOf(state).getItem());
            }
        }
        assertEquals(3 / 8F, item.modelIndex(((FloraFamily) tallWeed).stackOf(tallWeed.defaultBlockState())));
    }

    @Test
    void reedsStartDryAndCountFromTheirOwnFamily() {
        assertFalse(reeds.defaultBlockState().getValue(TallFloraBlock.Reeds.WATERLOGGED));
        ItemStack rush = ((FloraFamily) reeds).stackOf(reeds.defaultBlockState().setValue(FloraSpecies.REEDS, FloraSpecies.SOFT_RUSH));
        assertEquals(3 / 8F, reedsItem.modelIndex(rush));
        BlockState wet = reeds.defaultBlockState().setValue(TallFloraBlock.Reeds.WATERLOGGED, true);
        wet.initCache(); // the game does it for every state when the registries are ready
        assertTrue(wet.getFluidState().isSource());
    }
}
