package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.registry.ModBlockEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModMenuTypes;
import dev.zsskayr.merlins_inferno.menu.NestMenu;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.core.component.DataComponentType;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.neoforge.common.extensions.IMenuTypeExtension;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredItem;

/** The wyverns' eggs and the block that builds them a nest, registered with the rest of the mod's things. */
public final class NestContent {
    public static final DeferredHolder<DataComponentType<?>, DataComponentType<EggData>> EGG_DATA = ModDataComponents.DATA_COMPONENTS.register("wyvern_egg",
            () -> DataComponentType.<EggData>builder().persistent(EggData.CODEC).networkSynchronized(EggData.STREAM_CODEC).build());

    public static final Map<WyvernSpecies, DeferredBlock<WyvernEggBlock>> EGGS = new EnumMap<>(WyvernSpecies.class);
    public static final Map<WyvernSpecies, DeferredItem<WyvernEggItem>> EGG_ITEMS = new EnumMap<>(WyvernSpecies.class);
    static {
        for (WyvernSpecies species : WyvernSpecies.values()) {
            DeferredBlock<WyvernEggBlock> block = ModBlocks.BLOCKS.registerBlock(species.id() + "_egg", p -> new WyvernEggBlock(species, p),
                    BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).strength(-1, 3600000).sound(SoundType.BASALT).noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK));
            EGGS.put(species, block);
            EGG_ITEMS.put(species, ModItems.ITEMS.registerItem(species.id() + "_egg", p -> new WyvernEggItem(block.get(), p), new Item.Properties().stacksTo(1).fireResistant()));
        }
    }
    public static final DeferredBlock<NestBlock> NEST = ModBlocks.BLOCKS.registerBlock("nest", NestBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2, 6).sound(SoundType.AZALEA).noOcclusion().pushReaction(PushReaction.BLOCK));
    public static final DeferredItem<BlockItem> NEST_ITEM = ModItems.ITEMS.registerSimpleBlockItem(NEST);

    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<WyvernEggBlockEntity>> EGG_ENTITY = ModBlockEntityTypes.BLOCK_ENTITY_TYPES.register("wyvern_egg",
            () -> BlockEntityType.Builder.of(WyvernEggBlockEntity::new, EGGS.values().stream().map(DeferredBlock::get).toArray(Block[]::new)).build(null));
    public static final DeferredHolder<BlockEntityType<?>, BlockEntityType<NestBlockEntity>> NEST_ENTITY = ModBlockEntityTypes.BLOCK_ENTITY_TYPES.register("nest",
            () -> BlockEntityType.Builder.of(NestBlockEntity::new, NEST.get()).build(null));
    public static final DeferredHolder<EntityType<?>, EntityType<LooseEgg>> LOOSE_EGG = ModEntityTypes.ENTITY_TYPES.register("wyvern_egg",
            () -> EntityType.Builder.<LooseEgg>of(LooseEgg::new, MobCategory.MISC).sized(.8F, .9F).noSummon().fireImmune().clientTrackingRange(8).updateInterval(2)
                    .build(Merlins_inferno.MODID + ":wyvern_egg"));
    public static final DeferredHolder<MenuType<?>, MenuType<NestMenu>> NEST_MENU = ModMenuTypes.MENU_TYPES.register("nest", () -> IMenuTypeExtension.create(NestMenu::new));
    public static final DeferredHolder<MenuType<?>, MenuType<dev.zsskayr.merlins_inferno.menu.EggMenu>> EGG_MENU = ModMenuTypes.MENU_TYPES.register("wyvern_egg", () -> IMenuTypeExtension.create(dev.zsskayr.merlins_inferno.menu.EggMenu::new));

    private NestContent() {}

    /** Called before the registries are handed over, so that all of the above is in them. */
    public static void bootstrap() {}

    public static ItemStack egg(WyvernSpecies species, EggData data) {
        ItemStack stack = new ItemStack(EGG_ITEMS.get(species).get());
        stack.set(EGG_DATA.get(), data);
        return stack;
    }
    /** The species of an egg, or null for anything else. */
    public static WyvernSpecies species(ItemStack stack) { return stack.getItem() instanceof WyvernEggItem egg ? egg.species() : null; }
}
