package dev.zsskayr.merlins_inferno.registry;

import dev.zsskayr.merlins_inferno.item.witchlight.WitchlightLanternItem;
import dev.zsskayr.merlins_inferno.item.witchlight.WitchlightTorchItem;

import net.minecraft.core.Direction;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.TagKey;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.StandingAndWallBlockItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.CandleBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.BlockEntityTypeAddBlocksEvent;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.block.witchlight.FaeMushroomBlock;
import dev.zsskayr.merlins_inferno.block.witchlight.FaeTallHerbBlock;
import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightBrazierBlock;
import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightCandelabrumBlock;
import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightCandleBlock;
import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightFireBlock;
import dev.zsskayr.merlins_inferno.block.witchlight.DawnLighting;
import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightGlowBlock;
import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightLanternBlock;
import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightLightBlock;
import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightSconceBlock;
import dev.zsskayr.merlins_inferno.block.witchlight.WitchlightWallSconceBlock;
import dev.zsskayr.merlins_inferno.item.MortarAndPestleItem;

/**
 * The Witchlight collection: the Evergarden's green fire and everything around it. Dawn Ash (ground from Fae Flora with the
 * Mortar and Pestle) and Dawn Coal (charred Briarwood, or Dawn Ash with any coal) are the two ways in; every light only needs one
 * of them, so no biome is required. All of it is vanilla behaviour with green flames: no block entity except the campfire's own
 * (vanilla's, shared), no ticking logic.
 * <p>
 * Shares {@link ModBlocks#BLOCKS} and {@link ModItems#ITEMS}; {@link #bootstrap()} is called from {@link ModItems#register}.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class WitchlightCollection {
    /** Blocks that turn any fire lit on them into Witchlight Fire. */
    public static final TagKey<Block> WITCHLIGHT_FIRE_BASE_BLOCKS = TagKey.create(Registries.BLOCK,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "witchlight_fire_base_blocks"));
    /** Plants and fungi the Mortar and Pestle grinds into Dawn Ash. */
    public static final TagKey<Item> DAWN_ASH_SOURCES = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "dawn_ash_sources"));
    /** Logs that char into Dawn Coal instead of Charcoal. */
    public static final TagKey<Item> DAWN_COAL_LOGS = TagKey.create(Registries.ITEM,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "dawn_coal_logs"));

    // --- Materials ---
    public static final DeferredItem<Item> DAWN_ASH = ModItems.ITEMS.registerSimpleItem("dawn_ash", new Item.Properties());
    public static final DeferredItem<Item> DAWN_COAL = ModItems.ITEMS.registerSimpleItem("dawn_coal", new Item.Properties());
    public static final DeferredBlock<Block> DAWN_COAL_BLOCK = ModBlocks.BLOCKS.registerBlock("dawn_coal_block", Block::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.COAL_BLOCK).mapColor(MapColor.COLOR_BLACK));
    public static final DeferredItem<BlockItem> DAWN_COAL_BLOCK_ITEM = ModItems.ITEMS.registerSimpleBlockItem(DAWN_COAL_BLOCK);
    public static final DeferredItem<MortarAndPestleItem> MORTAR_AND_PESTLE = ModItems.ITEMS.registerItem("mortar_and_pestle",
            MortarAndPestleItem::new, new Item.Properties().durability(256));

    // --- Fire ---
    public static final DeferredBlock<WitchlightFireBlock> WITCHLIGHT_FIRE = ModBlocks.BLOCKS.registerBlock("witchlight_fire",
            WitchlightFireBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GREEN).replaceable().noCollission()
                    .instabreak().lightLevel(state -> 12).sound(SoundType.WOOL).pushReaction(PushReaction.DESTROY).noLootTable());

    // --- Lights ---
    /** Standing: banded handle with an iron cup. On a wall it becomes the sconce (plate + collar); one item for both. */
    public static final DeferredBlock<WitchlightSconceBlock> WITCHLIGHT_TORCH = ModBlocks.BLOCKS.registerBlock("witchlight_torch",
            props -> new WitchlightSconceBlock(ModParticles.WITCHLIGHT_FLAME_TYPE, props),
            BlockBehaviour.Properties.ofFullCopy(Blocks.TORCH).lightLevel(state -> state.getValue(DawnLighting.LIT) ? 12 : 0));
    public static final DeferredBlock<WitchlightWallSconceBlock> WITCHLIGHT_WALL_TORCH = ModBlocks.BLOCKS.registerBlock("witchlight_wall_torch",
            props -> new WitchlightWallSconceBlock(ModParticles.WITCHLIGHT_FLAME_TYPE, props),
            BlockBehaviour.Properties.ofFullCopy(Blocks.WALL_TORCH).lightLevel(state -> state.getValue(DawnLighting.LIT) ? 12 : 0).lootFrom(WITCHLIGHT_TORCH));
    public static final DeferredItem<WitchlightTorchItem> WITCHLIGHT_TORCH_ITEM = ModItems.ITEMS.registerItem("witchlight_torch",
            props -> new WitchlightTorchItem(WITCHLIGHT_TORCH.get(), WITCHLIGHT_WALL_TORCH.get(), props));

    public static final DeferredBlock<WitchlightLanternBlock> WITCHLIGHT_LANTERN = ModBlocks.BLOCKS.registerBlock("witchlight_lantern",
            WitchlightLanternBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.LANTERN)
                    .lightLevel(state -> state.getValue(DawnLighting.LIT) ? 15 : 0));
    public static final DeferredItem<WitchlightLanternItem> WITCHLIGHT_LANTERN_ITEM = ModItems.ITEMS.registerItem("witchlight_lantern",
            props -> new WitchlightLanternItem(WITCHLIGHT_LANTERN.get(), props));

    /** Legacy ID for cleaning up old saves. Carried lights are rendered by the client. */
    public static final DeferredBlock<WitchlightGlowBlock> WITCHLIGHT_GLOW = ModBlocks.BLOCKS.registerBlock("witchlight_glow",
            WitchlightGlowBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.NONE).replaceable().noCollission()
                    .noOcclusion().noLootTable().instabreak().pushReaction(PushReaction.DESTROY).randomTicks());

    public static final DeferredBlock<WitchlightCandleBlock> WITCHLIGHT_CANDLE = ModBlocks.BLOCKS.registerBlock("witchlight_candle",
            WitchlightCandleBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CANDLE).mapColor(MapColor.SAND)
                    .lightLevel(CandleBlock.LIGHT_EMISSION));
    public static final DeferredItem<BlockItem> WITCHLIGHT_CANDLE_ITEM = ModItems.ITEMS.registerSimpleBlockItem(WITCHLIGHT_CANDLE);

    public static final DeferredBlock<CampfireBlock> WITCHLIGHT_CAMPFIRE = ModBlocks.BLOCKS.registerBlock("witchlight_campfire",
            props -> new CampfireBlock(true, 1, props),
            BlockBehaviour.Properties.ofFullCopy(Blocks.CAMPFIRE).lightLevel(state -> state.getValue(CampfireBlock.LIT) ? 15 : 0));
    public static final DeferredItem<BlockItem> WITCHLIGHT_CAMPFIRE_ITEM = ModItems.ITEMS.registerSimpleBlockItem(WITCHLIGHT_CAMPFIRE);

    public static final DeferredBlock<WitchlightBrazierBlock> WITCHLIGHT_BRAZIER = ModBlocks.BLOCKS.registerBlock("witchlight_brazier",
            WitchlightBrazierBlock::new, lightProperties(MapColor.STONE, SoundType.STONE).strength(2.0F, 6.0F)
                    .lightLevel(state -> WitchlightLightBlock.lightWhenLit(state, 15)));
    public static final DeferredItem<BlockItem> WITCHLIGHT_BRAZIER_ITEM = ModItems.ITEMS.registerSimpleBlockItem(WITCHLIGHT_BRAZIER);

    public static final DeferredBlock<WitchlightCandelabrumBlock> WITCHLIGHT_CANDELABRUM = ModBlocks.BLOCKS.registerBlock("witchlight_candelabrum",
            WitchlightCandelabrumBlock::new, lightProperties(MapColor.METAL, SoundType.LANTERN).strength(1.5F)
                    .lightLevel(state -> WitchlightLightBlock.lightWhenLit(state, 9)));
    public static final DeferredItem<BlockItem> WITCHLIGHT_CANDELABRUM_ITEM = ModItems.ITEMS.registerSimpleBlockItem(WITCHLIGHT_CANDELABRUM);

    // --- Fae Flora ---
    // Gloommire: Deathbell, two blocks high: a dark, crooked stem that drops cascades of tiered violet petals.
    public static final DeferredBlock<FaeTallHerbBlock> DEATHBELL = ModBlocks.BLOCKS.registerBlock("deathbell", props -> new FaeTallHerbBlock(props, 13),
            floraProperties(MapColor.COLOR_PURPLE, SoundType.GRASS));
    public static final DeferredItem<DoubleHighBlockItem> DEATHBELL_ITEM = ModItems.ITEMS.registerItem("deathbell",
            props -> new DoubleHighBlockItem(DEATHBELL.get(), props));
    // Emerald Grove: Queen's Veil, two blocks high: a sinuous glaucous stem with three tiers of leaves that fall like
    // cloth, fading sage -> ivory -> lilac, under a crown of petals with golden pearls. Bone meal drops a copy, like vanilla tall flowers.
    public static final DeferredBlock<FaeTallHerbBlock> QUEENS_VEIL = ModBlocks.BLOCKS.registerBlock("queens_veil", props -> new FaeTallHerbBlock(props, 16),
            floraProperties(MapColor.PLANT, SoundType.GRASS));
    public static final DeferredItem<DoubleHighBlockItem> QUEENS_VEIL_ITEM = ModItems.ITEMS.registerItem("queens_veil",
            props -> new DoubleHighBlockItem(QUEENS_VEIL.get(), props));
    // Sporebloom: Witchspore, a leaning cluster of boxy Witchlight-green caps with white spots and purple gills, glowing and shedding spores.
    public static final DeferredBlock<FaeMushroomBlock> WITCHSPORE = ModBlocks.BLOCKS.registerBlock("witchspore", FaeMushroomBlock::new,
            floraProperties(MapColor.COLOR_CYAN, SoundType.FUNGUS).randomTicks().lightLevel(state -> 3));
    public static final DeferredItem<BlockItem> WITCHSPORE_ITEM = ModItems.ITEMS.registerSimpleBlockItem(WITCHSPORE);

    private WitchlightCollection() {
    }

    /** Loads this class so its entries join the deferred registers before they fire. */
    static void bootstrap() {
    }

    private static BlockBehaviour.Properties lightProperties(MapColor color, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASEDRUM).requiresCorrectToolForDrops()
                .sound(sound).noOcclusion().pushReaction(PushReaction.DESTROY);
    }

    private static BlockBehaviour.Properties floraProperties(MapColor color, SoundType sound) {
        return BlockBehaviour.Properties.of().mapColor(color).noCollission().instabreak().sound(sound)
                .offsetType(BlockBehaviour.OffsetType.XZ).pushReaction(PushReaction.DESTROY);
    }

    /** The Witchlight Campfire is a vanilla campfire: let it use (and be rendered by) the campfire block entity. */
    @SubscribeEvent
    static void addCampfireBlockEntity(BlockEntityTypeAddBlocksEvent event) {
        event.modify(BlockEntityType.CAMPFIRE, WITCHLIGHT_CAMPFIRE.get());
    }
}
