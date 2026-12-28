package dev.zsskayr.merlins_inferno.registry;

import java.util.function.Supplier;

import net.minecraft.util.valueproviders.UniformInt;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.ButtonBlock;
import net.minecraft.world.level.block.CarpetBlock;
import net.minecraft.world.level.block.CeilingHangingSignBlock;
import net.minecraft.world.level.block.ChainBlock;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.DropExperienceBlock;
import net.minecraft.world.level.block.FenceBlock;
import net.minecraft.world.level.block.FenceGateBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.PressurePlateBlock;
import net.minecraft.world.level.block.RotatedPillarBlock;
import net.minecraft.world.level.block.SaplingBlock;
import net.minecraft.world.level.block.SlabBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.StairBlock;
import net.minecraft.world.level.block.StandingSignBlock;
import net.minecraft.world.level.block.TrapDoorBlock;
import net.minecraft.world.level.block.WallBlock;
import net.minecraft.world.level.block.WallHangingSignBlock;
import net.minecraft.world.level.block.WallSignBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.NoteBlockInstrument;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.material.PushReaction;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.block.tomb.CoffinBlock;
import dev.zsskayr.merlins_inferno.block.tomb.SarcophagusBlock;
import dev.zsskayr.merlins_inferno.block.tomb.TombBlock;
import dev.zsskayr.merlins_inferno.block.BlackNyliumBlock;
import dev.zsskayr.merlins_inferno.block.BlightstoneNyliumBlock;
import dev.zsskayr.merlins_inferno.block.CorruptedObsidianBlock;
import dev.zsskayr.merlins_inferno.block.YmirTouchedLogBlock;
import dev.zsskayr.merlins_inferno.block.DryingRackBlock;
import dev.zsskayr.merlins_inferno.block.PandoraBoxBlock;
import dev.zsskayr.merlins_inferno.block.EdenweedBushBlock;
import dev.zsskayr.merlins_inferno.block.GreatDoorBlock;
import dev.zsskayr.merlins_inferno.block.HellForgeControllerBlock;
import dev.zsskayr.merlins_inferno.block.HellForgeCoreBlock;
import dev.zsskayr.merlins_inferno.multiblock.HellForgeStructure.Layout;
import dev.zsskayr.merlins_inferno.block.HellForgeVaultBlock;
import dev.zsskayr.merlins_inferno.block.LyriumBlock;
import dev.zsskayr.merlins_inferno.block.SoulShroomlightBlock;
import dev.zsskayr.merlins_inferno.block.NetherDoublePlantBlock;
import dev.zsskayr.merlins_inferno.block.NetherFlowerBlock;
import dev.zsskayr.merlins_inferno.block.SacredAltarBlock;
import dev.zsskayr.merlins_inferno.block.SacredAltarPartBlock;
import dev.zsskayr.merlins_inferno.block.LyriumClusterBlock;
import dev.zsskayr.merlins_inferno.block.RowanwoodLogBlock;
import dev.zsskayr.merlins_inferno.worldgen.ModTreeGrowers;

/**
 * Central registry for every {@code Block} the mod adds.
 * <p>
 * Remember: registering a block here does NOT give it an inventory item.
 * Pair each block with a {@code BlockItem} registration in {@link ModItems}
 * (e.g. via {@code ModItems.ITEMS.registerSimpleBlockItem(...)}) if the player
 * should be able to hold/place it.
 */
public final class ModBlocks {
    public static final DeferredRegister.Blocks BLOCKS = DeferredRegister.createBlocks(Merlins_inferno.MODID);

    public static final DeferredBlock<LeavesBlock> AMBER_LEAVES = BLOCKS.registerBlock("amber_leaves",
            props -> new LeavesBlock(props), BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_LEAVES).mapColor(MapColor.COLOR_ORANGE));
    // the red and the brown of autumn: what a wild Tempest's nest is lined with, with the amber ones
    public static final DeferredBlock<LeavesBlock> SCARLET_LEAVES = BLOCKS.registerBlock("scarlet_leaves",
            props -> new LeavesBlock(props), BlockBehaviour.Properties.ofFullCopy(Blocks.BIRCH_LEAVES).mapColor(MapColor.COLOR_RED));
    public static final DeferredBlock<LeavesBlock> RUSSET_LEAVES = BLOCKS.registerBlock("russet_leaves",
            props -> new LeavesBlock(props), BlockBehaviour.Properties.ofFullCopy(Blocks.BIRCH_LEAVES).mapColor(MapColor.TERRACOTTA_ORANGE));
    public static final DeferredBlock<SaplingBlock> AMBER_SAPLING = BLOCKS.registerBlock("amber_sapling",
            props -> new SaplingBlock(ModTreeGrowers.AMBER, props), BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING));

    // --- Ashwood: the Hallowed Grove's common tree. Full building set (Rowanwood & Hallowed
    // Grove design doc, 3.1) - no gates, cuts with any axe like vanilla wood. Only the "vibe
    // wood" basics are here for now (log/wood/planks/leaves/sapling/stairs/slab/fence); door,
    // trapdoor, pressure plate, button and sign/hanging sign are a fast, separate follow-up -
    // they need their own WoodType/BlockSetType and (for signs) a BlockEntity, better done as
    // their own reviewable pass than folded into this one. ---

    public static final DeferredBlock<RotatedPillarBlock> ASHWOOD_LOG = BLOCKS.registerBlock("ashwood_log",
            props -> new RotatedPillarBlock(props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    public static final DeferredBlock<RotatedPillarBlock> ASHWOOD_WOOD = BLOCKS.registerBlock("ashwood_wood",
            props -> new RotatedPillarBlock(props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    public static final DeferredBlock<Block> ASHWOOD_PLANKS = BLOCKS.registerSimpleBlock("ashwood_planks",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F, 3.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    public static final DeferredBlock<LeavesBlock> ASHWOOD_LEAVES = BLOCKS.registerBlock("ashwood_leaves",
            props -> new LeavesBlock(props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .strength(0.2F)
                    .randomTicks()
                    .sound(SoundType.GRASS)
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)
                    .ignitedByLava()
                    .pushReaction(PushReaction.DESTROY)
                    .isRedstoneConductor((state, level, pos) -> false));
    public static final DeferredBlock<LeavesBlock> PINK_ASHWOOD_LEAVES = BLOCKS.registerBlock("pink_ashwood_leaves",
            props -> new LeavesBlock(props), cascadeLeavesProperties(MapColor.COLOR_PINK));
    public static final DeferredBlock<LeavesBlock> BLUE_SPRUCE_LEAVES = BLOCKS.registerBlock("blue_spruce_leaves",
            props -> new LeavesBlock(props), cascadeLeavesProperties(MapColor.COLOR_LIGHT_BLUE));
    public static final DeferredBlock<SaplingBlock> ASHWOOD_SAPLING = BLOCKS.registerBlock("ashwood_sapling",
            props -> new SaplingBlock(ModTreeGrowers.ASHWOOD, props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .noCollission()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.GRASS));
    public static final DeferredBlock<StairBlock> ASHWOOD_STAIRS = BLOCKS.registerBlock("ashwood_stairs",
            props -> new StairBlock(ASHWOOD_PLANKS.get().defaultBlockState(), props),
            BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS));
    public static final DeferredBlock<SlabBlock> ASHWOOD_SLAB = BLOCKS.registerBlock("ashwood_slab",
            props -> new SlabBlock(props),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredBlock<FenceBlock> ASHWOOD_FENCE = BLOCKS.registerBlock("ashwood_fence",
            props -> new FenceBlock(props),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava());

    // --- Rest of Ashwood's building set (design doc, 3.1): stripped variants, fence gate, door,
    // trapdoor, pressure plate, button and both kinds of sign. Wall signs have no item of their
    // own and drop the standing sign's (see wallSignProperties). Doors/signs need a
    // BlockSetType/WoodType - see ModWoodTypes. ---

    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_ASHWOOD_LOG = BLOCKS.registerBlock("stripped_ashwood_log",
            props -> new RotatedPillarBlock(props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_ASHWOOD_WOOD = BLOCKS.registerBlock("stripped_ashwood_wood",
            props -> new RotatedPillarBlock(props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    public static final DeferredBlock<FenceGateBlock> ASHWOOD_FENCE_GATE = BLOCKS.registerBlock("ashwood_fence_gate",
            props -> new FenceGateBlock(ModWoodTypes.ASHWOOD, props),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).forceSolidOn().instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredBlock<DoorBlock> ASHWOOD_DOOR = BLOCKS.registerBlock("ashwood_door",
            props -> new DoorBlock(ModWoodTypes.ASHWOOD_SET, props),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS)
                    .strength(3.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY));
    /** The Gothic Gate at 3 x 3: two spear-tipped leaves hung in the middle of the opening, in line with Gothic Iron Bars. */
    public static final DeferredBlock<GreatDoorBlock> GOTHIC_GREAT_GATE = BLOCKS.registerBlock("gothic_great_gate",
            props -> new GreatDoorBlock(ModWoodTypes.GOTHIC_IRON_SET, props, true),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops()
                    .strength(5.0F, 6.0F).noOcclusion().pushReaction(PushReaction.BLOCK));
    /** 3 x 3 double door: nine cells of one block, see GreatDoorBlock. */
    public static final DeferredBlock<GreatDoorBlock> ASHWOOD_GREAT_DOOR = BLOCKS.registerBlock("ashwood_great_door",
            props -> new GreatDoorBlock(ModWoodTypes.ASHWOOD_SET, props),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS)
                    .strength(4.0F).noOcclusion().ignitedByLava().pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<GreatDoorBlock> SPRUCE_GREAT_DOOR = BLOCKS.registerBlock("spruce_great_door",
            props -> new GreatDoorBlock(BlockSetType.SPRUCE, props),
            BlockBehaviour.Properties.of().mapColor(MapColor.PODZOL).instrument(NoteBlockInstrument.BASS)
                    .strength(4.0F).noOcclusion().ignitedByLava().pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<GreatDoorBlock> OAK_GREAT_DOOR = BLOCKS.registerBlock("oak_great_door",
            props -> new GreatDoorBlock(BlockSetType.OAK, props), greatDoorProperties(MapColor.WOOD, false));
    public static final DeferredBlock<GreatDoorBlock> BIRCH_GREAT_DOOR = BLOCKS.registerBlock("birch_great_door",
            props -> new GreatDoorBlock(BlockSetType.BIRCH, props), greatDoorProperties(MapColor.SAND, false));
    public static final DeferredBlock<GreatDoorBlock> JUNGLE_GREAT_DOOR = BLOCKS.registerBlock("jungle_great_door",
            props -> new GreatDoorBlock(BlockSetType.JUNGLE, props), greatDoorProperties(MapColor.DIRT, false));
    public static final DeferredBlock<GreatDoorBlock> ACACIA_GREAT_DOOR = BLOCKS.registerBlock("acacia_great_door",
            props -> new GreatDoorBlock(BlockSetType.ACACIA, props), greatDoorProperties(MapColor.COLOR_ORANGE, false));
    public static final DeferredBlock<GreatDoorBlock> DARK_OAK_GREAT_DOOR = BLOCKS.registerBlock("dark_oak_great_door",
            props -> new GreatDoorBlock(BlockSetType.DARK_OAK, props), greatDoorProperties(MapColor.COLOR_BROWN, false));
    public static final DeferredBlock<GreatDoorBlock> MANGROVE_GREAT_DOOR = BLOCKS.registerBlock("mangrove_great_door",
            props -> new GreatDoorBlock(BlockSetType.MANGROVE, props), greatDoorProperties(MapColor.COLOR_RED, false));
    public static final DeferredBlock<GreatDoorBlock> CHERRY_GREAT_DOOR = BLOCKS.registerBlock("cherry_great_door",
            props -> new GreatDoorBlock(BlockSetType.CHERRY, props), greatDoorProperties(MapColor.TERRACOTTA_WHITE, false));
    public static final DeferredBlock<GreatDoorBlock> BAMBOO_GREAT_DOOR = BLOCKS.registerBlock("bamboo_great_door",
            props -> new GreatDoorBlock(BlockSetType.BAMBOO, props), greatDoorProperties(MapColor.COLOR_YELLOW, false));
    public static final DeferredBlock<GreatDoorBlock> CRIMSON_GREAT_DOOR = BLOCKS.registerBlock("crimson_great_door",
            props -> new GreatDoorBlock(BlockSetType.CRIMSON, props), greatDoorProperties(MapColor.CRIMSON_STEM, true));
    public static final DeferredBlock<GreatDoorBlock> WARPED_GREAT_DOOR = BLOCKS.registerBlock("warped_great_door",
            props -> new GreatDoorBlock(BlockSetType.WARPED, props), greatDoorProperties(MapColor.WARPED_STEM, true));
    public static final DeferredBlock<GreatDoorBlock> HAUNTED_GREAT_DOOR = BLOCKS.registerBlock("haunted_great_door",
            props -> new GreatDoorBlock(ModWoodTypes.HAUNTED_SET, props), hauntedWood(4.0F).noOcclusion().pushReaction(PushReaction.BLOCK));
    /** Every great door, for the block entity type and the loot tables. */
    public static final java.util.List<DeferredBlock<GreatDoorBlock>> GREAT_DOORS = java.util.List.of(GOTHIC_GREAT_GATE, ASHWOOD_GREAT_DOOR, SPRUCE_GREAT_DOOR, OAK_GREAT_DOOR, BIRCH_GREAT_DOOR, JUNGLE_GREAT_DOOR, ACACIA_GREAT_DOOR, DARK_OAK_GREAT_DOOR, MANGROVE_GREAT_DOOR, CHERRY_GREAT_DOOR, BAMBOO_GREAT_DOOR, CRIMSON_GREAT_DOOR, WARPED_GREAT_DOOR, HAUNTED_GREAT_DOOR);
    public static final DeferredBlock<TrapDoorBlock> ASHWOOD_TRAPDOOR = BLOCKS.registerBlock("ashwood_trapdoor",
            props -> new TrapDoorBlock(ModWoodTypes.ASHWOOD_SET, props),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS)
                    .strength(3.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava()
                    .isValidSpawn((state, level, pos, type) -> false));
    public static final DeferredBlock<PressurePlateBlock> ASHWOOD_PRESSURE_PLATE = BLOCKS.registerBlock("ashwood_pressure_plate",
            props -> new PressurePlateBlock(ModWoodTypes.ASHWOOD_SET, props),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).forceSolidOn().instrument(NoteBlockInstrument.BASS)
                    .noCollission().strength(0.5F).sound(SoundType.WOOD).ignitedByLava().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<ButtonBlock> ASHWOOD_BUTTON = BLOCKS.registerBlock("ashwood_button",
            props -> new ButtonBlock(ModWoodTypes.ASHWOOD_SET, 30, props),
            BlockBehaviour.Properties.of().noCollission().strength(0.5F).sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY));

    public static final DeferredBlock<StandingSignBlock> ASHWOOD_SIGN = BLOCKS.registerBlock("ashwood_sign",
            props -> new StandingSignBlock(ModWoodTypes.ASHWOOD, props), signProperties());
    public static final DeferredBlock<WallSignBlock> ASHWOOD_WALL_SIGN = BLOCKS.registerBlock("ashwood_wall_sign",
            props -> new WallSignBlock(ModWoodTypes.ASHWOOD, props), wallSignProperties(ASHWOOD_SIGN));
    public static final DeferredBlock<CeilingHangingSignBlock> ASHWOOD_HANGING_SIGN = BLOCKS.registerBlock("ashwood_hanging_sign",
            props -> new CeilingHangingSignBlock(ModWoodTypes.ASHWOOD, props), signProperties());
    public static final DeferredBlock<WallHangingSignBlock> ASHWOOD_WALL_HANGING_SIGN = BLOCKS.registerBlock("ashwood_wall_hanging_sign",
            props -> new WallHangingSignBlock(ModWoodTypes.ASHWOOD, props), wallSignProperties(ASHWOOD_HANGING_SIGN));

    // --- Briarwood: the dark, twisted timber of the Blackbriar Forest, the Evergarden's one new wood. The same
    // building set as Ashwood, block for block. ---
    public static final DeferredBlock<RotatedPillarBlock> BRIARWOOD_LOG = BLOCKS.registerBlock("briarwood_log",
            props -> new RotatedPillarBlock(props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    public static final DeferredBlock<RotatedPillarBlock> BRIARWOOD_WOOD = BLOCKS.registerBlock("briarwood_wood",
            props -> new RotatedPillarBlock(props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    public static final DeferredBlock<Block> BRIARWOOD_PLANKS = BLOCKS.registerSimpleBlock("briarwood_planks",
            BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F, 3.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    public static final DeferredBlock<LeavesBlock> BRIARWOOD_LEAVES = BLOCKS.registerBlock("briarwood_leaves",
            props -> new LeavesBlock(props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .strength(0.2F)
                    .randomTicks()
                    .sound(SoundType.GRASS)
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)
                    .ignitedByLava()
                    .pushReaction(PushReaction.DESTROY)
                    .isRedstoneConductor((state, level, pos) -> false));
    public static final DeferredBlock<SaplingBlock> BRIARWOOD_SAPLING = BLOCKS.registerBlock("briarwood_sapling",
            props -> new SaplingBlock(ModTreeGrowers.BRIARWOOD, props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .noCollission()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.GRASS));
    public static final DeferredBlock<StairBlock> BRIARWOOD_STAIRS = BLOCKS.registerBlock("briarwood_stairs",
            props -> new StairBlock(BRIARWOOD_PLANKS.get().defaultBlockState(), props),
            BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_PLANKS));
    public static final DeferredBlock<SlabBlock> BRIARWOOD_SLAB = BLOCKS.registerBlock("briarwood_slab",
            props -> new SlabBlock(props),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredBlock<FenceBlock> BRIARWOOD_FENCE = BLOCKS.registerBlock("briarwood_fence",
            props -> new FenceBlock(props),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_BRIARWOOD_LOG = BLOCKS.registerBlock("stripped_briarwood_log",
            props -> new RotatedPillarBlock(props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_BRIARWOOD_WOOD = BLOCKS.registerBlock("stripped_briarwood_wood",
            props -> new RotatedPillarBlock(props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .strength(2.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    public static final DeferredBlock<FenceGateBlock> BRIARWOOD_FENCE_GATE = BLOCKS.registerBlock("briarwood_fence_gate",
            props -> new FenceGateBlock(ModWoodTypes.BRIARWOOD, props),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).forceSolidOn().instrument(NoteBlockInstrument.BASS)
                    .strength(2.0F, 3.0F).sound(SoundType.WOOD).ignitedByLava());
    public static final DeferredBlock<DoorBlock> BRIARWOOD_DOOR = BLOCKS.registerBlock("briarwood_door",
            props -> new DoorBlock(ModWoodTypes.BRIARWOOD_SET, props),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS)
                    .strength(3.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<TrapDoorBlock> BRIARWOOD_TRAPDOOR = BLOCKS.registerBlock("briarwood_trapdoor",
            props -> new TrapDoorBlock(ModWoodTypes.BRIARWOOD_SET, props),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS)
                    .strength(3.0F).sound(SoundType.WOOD).noOcclusion().ignitedByLava()
                    .isValidSpawn((state, level, pos, type) -> false));
    public static final DeferredBlock<PressurePlateBlock> BRIARWOOD_PRESSURE_PLATE = BLOCKS.registerBlock("briarwood_pressure_plate",
            props -> new PressurePlateBlock(ModWoodTypes.BRIARWOOD_SET, props),
            BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).forceSolidOn().instrument(NoteBlockInstrument.BASS)
                    .noCollission().strength(0.5F).sound(SoundType.WOOD).ignitedByLava().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<ButtonBlock> BRIARWOOD_BUTTON = BLOCKS.registerBlock("briarwood_button",
            props -> new ButtonBlock(ModWoodTypes.BRIARWOOD_SET, 30, props),
            BlockBehaviour.Properties.of().noCollission().strength(0.5F).sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<StandingSignBlock> BRIARWOOD_SIGN = BLOCKS.registerBlock("briarwood_sign",
            props -> new StandingSignBlock(ModWoodTypes.BRIARWOOD, props), signProperties());
    public static final DeferredBlock<WallSignBlock> BRIARWOOD_WALL_SIGN = BLOCKS.registerBlock("briarwood_wall_sign",
            props -> new WallSignBlock(ModWoodTypes.BRIARWOOD, props), wallSignProperties(BRIARWOOD_SIGN));
    public static final DeferredBlock<CeilingHangingSignBlock> BRIARWOOD_HANGING_SIGN = BLOCKS.registerBlock("briarwood_hanging_sign",
            props -> new CeilingHangingSignBlock(ModWoodTypes.BRIARWOOD, props), signProperties());
    public static final DeferredBlock<WallHangingSignBlock> BRIARWOOD_WALL_HANGING_SIGN = BLOCKS.registerBlock("briarwood_wall_hanging_sign",
            props -> new WallHangingSignBlock(ModWoodTypes.BRIARWOOD, props), wallSignProperties(BRIARWOOD_HANGING_SIGN));

    // --- Haunted wood: the Haunted Forest's full building set (log and leaves are defined further up). ---
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_HAUNTED_LOG = BLOCKS.registerBlock("stripped_haunted_log",
            props -> new RotatedPillarBlock(props), hauntedWood(2.0F));
    public static final DeferredBlock<RotatedPillarBlock> HAUNTED_WOOD = BLOCKS.registerBlock("haunted_wood",
            props -> new RotatedPillarBlock(props), hauntedWood(2.0F));
    public static final DeferredBlock<RotatedPillarBlock> STRIPPED_HAUNTED_WOOD = BLOCKS.registerBlock("stripped_haunted_wood",
            props -> new RotatedPillarBlock(props), hauntedWood(2.0F));
    public static final DeferredBlock<Block> HAUNTED_PLANKS = BLOCKS.registerSimpleBlock("haunted_planks", hauntedWood(2.0F).strength(2.0F, 3.0F));
    public static final DeferredBlock<StairBlock> HAUNTED_STAIRS = BLOCKS.registerBlock("haunted_stairs",
            props -> new StairBlock(HAUNTED_PLANKS.get().defaultBlockState(), props), hauntedWood(2.0F).strength(2.0F, 3.0F));
    public static final DeferredBlock<SlabBlock> HAUNTED_SLAB = BLOCKS.registerBlock("haunted_slab",
            props -> new SlabBlock(props), hauntedWood(2.0F).strength(2.0F, 3.0F));
    public static final DeferredBlock<FenceBlock> HAUNTED_FENCE = BLOCKS.registerBlock("haunted_fence",
            props -> new FenceBlock(props), hauntedWood(2.0F).strength(2.0F, 3.0F));
    public static final DeferredBlock<FenceGateBlock> HAUNTED_FENCE_GATE = BLOCKS.registerBlock("haunted_fence_gate",
            props -> new FenceGateBlock(ModWoodTypes.HAUNTED, props), hauntedWood(2.0F).forceSolidOn().strength(2.0F, 3.0F));
    public static final DeferredBlock<DoorBlock> HAUNTED_DOOR = BLOCKS.registerBlock("haunted_door",
            props -> new DoorBlock(ModWoodTypes.HAUNTED_SET, props),
            hauntedWood(3.0F).strength(3.0F).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<TrapDoorBlock> HAUNTED_TRAPDOOR = BLOCKS.registerBlock("haunted_trapdoor",
            props -> new TrapDoorBlock(ModWoodTypes.HAUNTED_SET, props),
            hauntedWood(3.0F).strength(3.0F).noOcclusion().isValidSpawn((state, level, pos, type) -> false));
    public static final DeferredBlock<PressurePlateBlock> HAUNTED_PRESSURE_PLATE = BLOCKS.registerBlock("haunted_pressure_plate",
            props -> new PressurePlateBlock(ModWoodTypes.HAUNTED_SET, props),
            hauntedWood(0.5F).forceSolidOn().noCollission().strength(0.5F).pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<ButtonBlock> HAUNTED_BUTTON = BLOCKS.registerBlock("haunted_button",
            props -> new ButtonBlock(ModWoodTypes.HAUNTED_SET, 30, props),
            BlockBehaviour.Properties.of().noCollission().strength(0.5F).sound(SoundType.WOOD).pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<StandingSignBlock> HAUNTED_SIGN = BLOCKS.registerBlock("haunted_sign",
            props -> new StandingSignBlock(ModWoodTypes.HAUNTED, props), hauntedSignProperties());
    public static final DeferredBlock<WallSignBlock> HAUNTED_WALL_SIGN = BLOCKS.registerBlock("haunted_wall_sign",
            props -> new WallSignBlock(ModWoodTypes.HAUNTED, props), hauntedSignProperties().lootFrom(HAUNTED_SIGN));
    public static final DeferredBlock<CeilingHangingSignBlock> HAUNTED_HANGING_SIGN = BLOCKS.registerBlock("haunted_hanging_sign",
            props -> new CeilingHangingSignBlock(ModWoodTypes.HAUNTED, props), hauntedSignProperties());
    public static final DeferredBlock<WallHangingSignBlock> HAUNTED_WALL_HANGING_SIGN = BLOCKS.registerBlock("haunted_wall_hanging_sign",
            props -> new WallHangingSignBlock(ModWoodTypes.HAUNTED, props), hauntedSignProperties().lootFrom(HAUNTED_HANGING_SIGN));

    private static BlockBehaviour.Properties tombProperties(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASEDRUM).strength(2.0F, 6.0F)
                .sound(SoundType.STONE).noOcclusion().pushReaction(PushReaction.BLOCK);
    }

    private static BlockBehaviour.Properties coffinProperties(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASS).strength(2.0F, 3.0F)
                .sound(SoundType.WOOD).noOcclusion().pushReaction(PushReaction.BLOCK).ignitedByLava();
    }

    private static BlockBehaviour.Properties hauntedSignProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).forceSolidOn().instrument(NoteBlockInstrument.BASS)
                .noCollission().strength(1.0F).sound(SoundType.WOOD);
    }

    private static BlockBehaviour.Properties hauntedWood(float strength) {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE).instrument(NoteBlockInstrument.BASS)
                .strength(strength).sound(SoundType.WOOD);
    }

    /** A great door's properties; the nether woods do not burn. */
    private static BlockBehaviour.Properties greatDoorProperties(MapColor color, boolean fireproof) {
        BlockBehaviour.Properties props = BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASS)
                .strength(4.0F).noOcclusion().pushReaction(PushReaction.BLOCK);
        return fireproof ? props : props.ignitedByLava();
    }

    private static BlockBehaviour.Properties signProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WOOD).forceSolidOn().instrument(NoteBlockInstrument.BASS)
                .noCollission().strength(1.0F).sound(SoundType.WOOD).ignitedByLava();
    }

    /** A wall sign has no item of its own - it breaks into the standing sign's item (same loot table). */
    private static BlockBehaviour.Properties wallSignProperties(Supplier<? extends Block> standingSign) {
        return signProperties().lootFrom(standingSign);
    }

    // --- Rowanwood: the mystical tree (3.2). No building set - just the tree itself.
    // "Bem parrudo" (per project decision): hardness AND blast resistance both match Obsidian, and
    // - since there's no tool-tier requirement at all, any axe eventually gets through it, per the
    // doc's "é sobre tempo de quebra, não tool tier mínimo" - see RowanwoodLogBlock, which doubles
    // that already-Obsidian-matching break time unless the axe has "Toque do Druida". The other
    // half of the enchant requirement (without the enchant it drops plain Ashwood) is a loot
    // table condition, same as vanilla gates ore self-drops behind Silk Touch - see
    // data/merlins_inferno/loot_table/blocks/rowanwood_log.json. ---

    public static final DeferredBlock<RowanwoodLogBlock> ROWANWOOD_LOG = BLOCKS.registerBlock("rowanwood_log",
            RowanwoodLogBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(50.0F, 1200.0F) // matches Obsidian on both hardness and blast resistance
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    // Rowanwood Wood: the bark-on-all-sides block (vanilla "oak_wood" equivalent), same toughness and
    // drop rules as the log (RowanwoodLogBlock), textured with the log's side texture on every face.
    public static final DeferredBlock<RowanwoodLogBlock> ROWANWOOD_WOOD = BLOCKS.registerBlock("rowanwood_wood",
            RowanwoodLogBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .strength(50.0F, 1200.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    // Ymir-Touched Log/Wood: a Rowanwood trunk block that took Ymir's Blood, found in 1% of the Emerald Grove's
    // trunk blocks (YmirTouchedProcessor). Smelted in the Magmatic Forge into Ymir's Blood. Drops itself only to an axe with Druid's Touch or a Eldren Axe
    // (hand-authored loot table, like the Rowanwood log).
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> YMIR_TOUCHED_LOG = BLOCKS.registerBlock("ymir_touched_log",
            YmirTouchedLogBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .strength(60.0F, 1200.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    public static final DeferredBlock<YmirTouchedLogBlock> YMIR_TOUCHED_WOOD = BLOCKS.registerBlock("ymir_touched_wood",
            YmirTouchedLogBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_GREEN)
                    .strength(60.0F, 1200.0F)
                    .sound(SoundType.WOOD)
                    .ignitedByLava());
    public static final DeferredBlock<LeavesBlock> ROWANWOOD_LEAVES = BLOCKS.registerBlock("rowanwood_leaves",
            props -> new LeavesBlock(props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .strength(0.2F)
                    .randomTicks()
                    .sound(SoundType.GRASS)
                    .noOcclusion()
                    .isValidSpawn((state, level, pos, type) -> false)
                    .isSuffocating((state, level, pos) -> false)
                    .isViewBlocking((state, level, pos) -> false)
                    .ignitedByLava()
                    .pushReaction(PushReaction.DESTROY)
                    .isRedstoneConductor((state, level, pos) -> false));
    // No Rowanwood sapling on purpose - see ModBlockLootProvider's comment: it'd let players farm
    // a 48x25x39 landmark structure paste from a sapling, wildly overpowered.

    // --- Compressed Netherrack: a Hell Forge ingredient and, with its building set (stairs, slab,
    // wall, button, pressure plate), a build block. Blast resistance matches Obsidian (1200) so it
    // holds up against explosions; hardness stays low enough to mine comfortably. ---
    public static final DeferredBlock<Block> COMPRESSED_NETHERRACK = BLOCKS.registerBlock("compressed_netherrack",
            Block::new, compressedNetherrackProperties());
    public static final DeferredBlock<StairBlock> COMPRESSED_NETHERRACK_STAIRS = BLOCKS.registerBlock("compressed_netherrack_stairs",
            props -> new StairBlock(COMPRESSED_NETHERRACK.get().defaultBlockState(), props), compressedNetherrackProperties());
    public static final DeferredBlock<SlabBlock> COMPRESSED_NETHERRACK_SLAB = BLOCKS.registerBlock("compressed_netherrack_slab",
            SlabBlock::new, compressedNetherrackProperties());
    public static final DeferredBlock<WallBlock> COMPRESSED_NETHERRACK_WALL = BLOCKS.registerBlock("compressed_netherrack_wall",
            WallBlock::new, compressedNetherrackProperties().forceSolidOn());

    // --- Blightstone: Oblivion's charcoal-grey building stone (plain, bricks, cracked, chiseled, plus
    // stairs/slab/wall for the plain and brick forms). Blackstone-tough, no special tool needed. ---
    public static final DeferredBlock<Block> BLIGHTSTONE = BLOCKS.registerBlock("blightstone",
            Block::new, blightstoneProperties());
    public static final DeferredBlock<StairBlock> BLIGHTSTONE_STAIRS = BLOCKS.registerBlock("blightstone_stairs",
            props -> new StairBlock(BLIGHTSTONE.get().defaultBlockState(), props), blightstoneProperties());
    public static final DeferredBlock<SlabBlock> BLIGHTSTONE_SLAB = BLOCKS.registerBlock("blightstone_slab",
            SlabBlock::new, blightstoneProperties());
    public static final DeferredBlock<WallBlock> BLIGHTSTONE_WALL = BLOCKS.registerBlock("blightstone_wall",
            WallBlock::new, blightstoneProperties().forceSolidOn());
    public static final DeferredBlock<Block> BLIGHTSTONE_BRICKS = BLOCKS.registerBlock("blightstone_bricks",
            Block::new, blightstoneProperties());
    public static final DeferredBlock<StairBlock> BLIGHTSTONE_BRICK_STAIRS = BLOCKS.registerBlock("blightstone_brick_stairs",
            props -> new StairBlock(BLIGHTSTONE_BRICKS.get().defaultBlockState(), props), blightstoneProperties());
    public static final DeferredBlock<SlabBlock> BLIGHTSTONE_BRICK_SLAB = BLOCKS.registerBlock("blightstone_brick_slab",
            SlabBlock::new, blightstoneProperties());
    public static final DeferredBlock<WallBlock> BLIGHTSTONE_BRICK_WALL = BLOCKS.registerBlock("blightstone_brick_wall",
            WallBlock::new, blightstoneProperties().forceSolidOn());
    public static final DeferredBlock<Block> POLISHED_BLIGHTSTONE = BLOCKS.registerBlock("polished_blightstone",
            Block::new, blightstoneProperties());
    public static final DeferredBlock<StairBlock> POLISHED_BLIGHTSTONE_STAIRS = BLOCKS.registerBlock("polished_blightstone_stairs",
            props -> new StairBlock(POLISHED_BLIGHTSTONE.get().defaultBlockState(), props), blightstoneProperties());
    public static final DeferredBlock<SlabBlock> POLISHED_BLIGHTSTONE_SLAB = BLOCKS.registerBlock("polished_blightstone_slab",
            SlabBlock::new, blightstoneProperties());
    public static final DeferredBlock<WallBlock> POLISHED_BLIGHTSTONE_WALL = BLOCKS.registerBlock("polished_blightstone_wall",
            WallBlock::new, blightstoneProperties().forceSolidOn());
    public static final DeferredBlock<Block> CHISELED_POLISHED_BLIGHTSTONE = BLOCKS.registerBlock("chiseled_polished_blightstone",
            Block::new, blightstoneProperties());
    public static final DeferredBlock<Block> BLIGHTSTONE_SMALL_BRICKS = BLOCKS.registerBlock("blightstone_small_bricks",
            Block::new, blightstoneProperties());
    public static final DeferredBlock<StairBlock> BLIGHTSTONE_SMALL_BRICK_STAIRS = BLOCKS.registerBlock("blightstone_small_brick_stairs",
            props -> new StairBlock(BLIGHTSTONE_SMALL_BRICKS.get().defaultBlockState(), props), blightstoneProperties());
    public static final DeferredBlock<SlabBlock> BLIGHTSTONE_SMALL_BRICK_SLAB = BLOCKS.registerBlock("blightstone_small_brick_slab",
            SlabBlock::new, blightstoneProperties());
    public static final DeferredBlock<WallBlock> BLIGHTSTONE_SMALL_BRICK_WALL = BLOCKS.registerBlock("blightstone_small_brick_wall",
            WallBlock::new, blightstoneProperties().forceSolidOn());
    public static final DeferredBlock<Block> CRACKED_BLIGHTSTONE_BRICKS = BLOCKS.registerBlock("cracked_blightstone_bricks",
            Block::new, blightstoneProperties());

    // --- Carmite & Ceramite: the Oblivion's red rock and the ceramic fired from it, the infernal twins of Arganite and
    // Porcelain. Carmite breaks into Cobbled Carmite; Polished Carmite joins its neighbours like Polished Blightstone. ---
    public static final DeferredBlock<Block> CARMITE = BLOCKS.registerBlock("carmite", Block::new, carmiteProperties());
    public static final DeferredBlock<StairBlock> CARMITE_STAIRS = BLOCKS.registerBlock("carmite_stairs",
            props -> new StairBlock(CARMITE.get().defaultBlockState(), props), carmiteProperties());
    public static final DeferredBlock<SlabBlock> CARMITE_SLAB = BLOCKS.registerBlock("carmite_slab",
            SlabBlock::new, carmiteProperties());
    public static final DeferredBlock<WallBlock> CARMITE_WALL = BLOCKS.registerBlock("carmite_wall",
            WallBlock::new, carmiteProperties().forceSolidOn());
    public static final DeferredBlock<Block> COBBLED_CARMITE = BLOCKS.registerBlock("cobbled_carmite",
            Block::new, cobbledCarmiteProperties());
    public static final DeferredBlock<StairBlock> COBBLED_CARMITE_STAIRS = BLOCKS.registerBlock("cobbled_carmite_stairs",
            props -> new StairBlock(COBBLED_CARMITE.get().defaultBlockState(), props), cobbledCarmiteProperties());
    public static final DeferredBlock<SlabBlock> COBBLED_CARMITE_SLAB = BLOCKS.registerBlock("cobbled_carmite_slab",
            SlabBlock::new, cobbledCarmiteProperties());
    public static final DeferredBlock<WallBlock> COBBLED_CARMITE_WALL = BLOCKS.registerBlock("cobbled_carmite_wall",
            WallBlock::new, cobbledCarmiteProperties().forceSolidOn());
    public static final DeferredBlock<Block> CARMITE_BRICKS = BLOCKS.registerBlock("carmite_bricks",
            Block::new, dressedCarmiteProperties());
    public static final DeferredBlock<StairBlock> CARMITE_BRICKS_STAIRS = BLOCKS.registerBlock("carmite_bricks_stairs",
            props -> new StairBlock(CARMITE_BRICKS.get().defaultBlockState(), props), dressedCarmiteProperties());
    public static final DeferredBlock<SlabBlock> CARMITE_BRICKS_SLAB = BLOCKS.registerBlock("carmite_bricks_slab",
            SlabBlock::new, dressedCarmiteProperties());
    public static final DeferredBlock<WallBlock> CARMITE_BRICKS_WALL = BLOCKS.registerBlock("carmite_bricks_wall",
            WallBlock::new, dressedCarmiteProperties().forceSolidOn());
    public static final DeferredBlock<Block> POLISHED_CARMITE = BLOCKS.registerBlock("polished_carmite",
            Block::new, dressedCarmiteProperties());
    public static final DeferredBlock<StairBlock> POLISHED_CARMITE_STAIRS = BLOCKS.registerBlock("polished_carmite_stairs",
            props -> new StairBlock(POLISHED_CARMITE.get().defaultBlockState(), props), dressedCarmiteProperties());
    public static final DeferredBlock<SlabBlock> POLISHED_CARMITE_SLAB = BLOCKS.registerBlock("polished_carmite_slab",
            SlabBlock::new, dressedCarmiteProperties());
    public static final DeferredBlock<WallBlock> POLISHED_CARMITE_WALL = BLOCKS.registerBlock("polished_carmite_wall",
            WallBlock::new, dressedCarmiteProperties().forceSolidOn());
    public static final DeferredBlock<Block> CERAMITE = BLOCKS.registerBlock("ceramite", Block::new, ceramiteProperties());
    public static final DeferredBlock<StairBlock> CERAMITE_STAIRS = BLOCKS.registerBlock("ceramite_stairs",
            props -> new StairBlock(CERAMITE.get().defaultBlockState(), props), ceramiteProperties());
    public static final DeferredBlock<SlabBlock> CERAMITE_SLAB = BLOCKS.registerBlock("ceramite_slab",
            SlabBlock::new, ceramiteProperties());
    public static final DeferredBlock<Block> CHISELED_CERAMITE = BLOCKS.registerBlock("chiseled_ceramite",
            Block::new, ceramiteProperties());
    public static final DeferredBlock<StairBlock> CHISELED_CERAMITE_STAIRS = BLOCKS.registerBlock("chiseled_ceramite_stairs",
            props -> new StairBlock(CHISELED_CERAMITE.get().defaultBlockState(), props), ceramiteProperties());
    public static final DeferredBlock<SlabBlock> CHISELED_CERAMITE_SLAB = BLOCKS.registerBlock("chiseled_ceramite_slab",
            SlabBlock::new, ceramiteProperties());
    public static final DeferredBlock<Block> TILED_CERAMITE = BLOCKS.registerBlock("tiled_ceramite",
            Block::new, ceramiteProperties());

    // --- Arganite & Porcelain: the angelic realm's pale rock (Arganite, Quartzite) and the porcelain built from it
    // (ground, mixed into dusts, smelted). Arganite hurts to land on (x2), porcelain is gentle (x0.2). ---
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.ArganiteBlock> ARGANITE = BLOCKS.registerBlock("arganite",
            dev.zsskayr.merlins_inferno.block.ArganiteBlock::new, arganiteProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.ArganiteBlock> MOSSY_ARGANITE = BLOCKS.registerBlock("mossy_arganite",
            dev.zsskayr.merlins_inferno.block.ArganiteBlock::new, arganiteProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.CascadeGrassBlock> CASCADE_GRASS = BLOCKS.registerBlock("cascade_grass",
            dev.zsskayr.merlins_inferno.block.CascadeGrassBlock::new,
            arganiteProperties().strength(1.2F, 6.0F).mapColor(MapColor.COLOR_PINK).randomTicks());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.PinkGrassBlock> PINK_GRASS = BLOCKS.registerBlock("pink_grass",
            dev.zsskayr.merlins_inferno.block.PinkGrassBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK).noCollission().instabreak().replaceable().sound(SoundType.GRASS));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.TallPinkGrassBlock> TALL_PINK_GRASS = BLOCKS.registerBlock("tall_pink_grass",
            dev.zsskayr.merlins_inferno.block.TallPinkGrassBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK).noCollission().instabreak().replaceable().sound(SoundType.GRASS));
    // --- Wild Grass: the Evergarden's own ground cover, tinted by the biome. Two blocks, five shapes each (weighted models). ---
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.WildGrassBlock> WILD_GRASS = BLOCKS.registerBlock("wild_grass",
            dev.zsskayr.merlins_inferno.block.WildGrassBlock::new, wildGrassProperties().offsetType(BlockBehaviour.OffsetType.XYZ));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.TallWildGrassBlock> TALL_WILD_GRASS = BLOCKS.registerBlock("tall_wild_grass",
            dev.zsskayr.merlins_inferno.block.TallWildGrassBlock::new, wildGrassProperties().offsetType(BlockBehaviour.OffsetType.XZ));

    /** Same as vanilla short and tall grass. */
    private static BlockBehaviour.Properties wildGrassProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).replaceable().noCollission().instabreak()
                .sound(SoundType.GRASS).ignitedByLava().pushReaction(PushReaction.DESTROY);
    }

    // --- Wild flora: four families of decorative plants, one item each; the plant is a block state. ---
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.flora.FloraBlock.Wildflowers> WILDFLOWERS = BLOCKS.registerBlock("wildflowers",
            dev.zsskayr.merlins_inferno.block.flora.FloraBlock.Wildflowers::new, wildFloraProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.flora.TallFloraBlock.TallWildflowers> TALL_WILDFLOWERS = BLOCKS.registerBlock("tall_wildflowers",
            dev.zsskayr.merlins_inferno.block.flora.TallFloraBlock.TallWildflowers::new, wildFloraProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.flora.FloraBlock.WildFern> WILD_FERN = BLOCKS.registerBlock("wild_fern",
            dev.zsskayr.merlins_inferno.block.flora.FloraBlock.WildFern::new, wildFloraProperties().replaceable());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.flora.TallFloraBlock.Reeds> REEDS = BLOCKS.registerBlock("reeds",
            dev.zsskayr.merlins_inferno.block.flora.TallFloraBlock.Reeds::new, wildFloraProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.flora.FloraBlock.WildShrub> WILD_SHRUB = BLOCKS.registerBlock("wild_shrub",
            dev.zsskayr.merlins_inferno.block.flora.FloraBlock.WildShrub::new, wildFloraProperties());

    // --- River flora and bed of the Evergarden: two families more. The bed is gravel, see RiverBedModel. ---
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.flora.RiverWeedBlock> RIVER_WEED = BLOCKS.registerBlock("river_weed", dev.zsskayr.merlins_inferno.block.flora.RiverWeedBlock::new, riverWeedProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.flora.RiverWeedBlock.Tall> TALL_RIVER_WEED = BLOCKS.registerBlock("tall_river_weed", dev.zsskayr.merlins_inferno.block.flora.RiverWeedBlock.Tall::new, riverWeedProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.flora.WaterLilyBlock> WATER_LILY = BLOCKS.registerBlock("water_lily", dev.zsskayr.merlins_inferno.block.flora.WaterLilyBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).instabreak().sound(SoundType.LILY_PAD).noOcclusion().pushReaction(PushReaction.DESTROY));

    /** What the Verdant Vine is picked from. */
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.flora.HangingVerdantVineBlock> HANGING_VERDANT_VINE = BLOCKS.registerBlock("hanging_verdant_vine", dev.zsskayr.merlins_inferno.block.flora.HangingVerdantVineBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().randomTicks().sound(SoundType.CAVE_VINES).ignitedByLava().pushReaction(PushReaction.DESTROY));

    private static BlockBehaviour.Properties riverWeedProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.WATER).replaceable().noCollission().instabreak().offsetType(BlockBehaviour.OffsetType.XZ)
                .sound(SoundType.WET_GRASS).pushReaction(PushReaction.DESTROY);
    }

    private static BlockBehaviour.Properties wildFloraProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.PLANT).noCollission().instabreak().offsetType(BlockBehaviour.OffsetType.XZ)
                .sound(SoundType.GRASS).ignitedByLava().pushReaction(PushReaction.DESTROY);
    }

    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.CascadeFlowerBlock> CASCADE_BLOSSOM = BLOCKS.registerBlock("cascade_blossom",
            dev.zsskayr.merlins_inferno.block.CascadeFlowerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PINK).noCollission().instabreak().sound(SoundType.GRASS));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.CascadeFlowerBlock> SUN_FLOWER = BLOCKS.registerBlock("sun_flower",
            dev.zsskayr.merlins_inferno.block.CascadeFlowerBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_YELLOW).noCollission().instabreak().sound(SoundType.GRASS));
    public static final DeferredBlock<StairBlock> ARGANITE_STAIRS = BLOCKS.registerBlock("arganite_stairs",
            props -> new StairBlock(ARGANITE.get().defaultBlockState(), props), arganiteProperties());
    public static final DeferredBlock<SlabBlock> ARGANITE_SLAB = BLOCKS.registerBlock("arganite_slab",
            SlabBlock::new, arganiteProperties());
    public static final DeferredBlock<WallBlock> ARGANITE_WALL = BLOCKS.registerBlock("arganite_wall",
            WallBlock::new, arganiteProperties().forceSolidOn());
    public static final DeferredBlock<Block> ARGANITE_BRICKS = BLOCKS.registerBlock("arganite_bricks",
            Block::new, arganiteProperties());
    public static final DeferredBlock<StairBlock> ARGANITE_BRICKS_STAIRS = BLOCKS.registerBlock("arganite_bricks_stairs",
            props -> new StairBlock(ARGANITE_BRICKS.get().defaultBlockState(), props), arganiteProperties());
    public static final DeferredBlock<SlabBlock> ARGANITE_BRICKS_SLAB = BLOCKS.registerBlock("arganite_bricks_slab",
            SlabBlock::new, arganiteProperties());
    public static final DeferredBlock<WallBlock> ARGANITE_BRICKS_WALL = BLOCKS.registerBlock("arganite_bricks_wall",
            WallBlock::new, arganiteProperties().forceSolidOn());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.CloudSeaBlock> CLOUD_SEA = BLOCKS.registerBlock("cloud_sea",
            dev.zsskayr.merlins_inferno.block.CloudSeaBlock::new, dev.zsskayr.merlins_inferno.block.CloudSeaBlock.blockProperties());
    public static final DeferredBlock<Block> QUARTZITE = BLOCKS.registerBlock("quartzite",
            Block::new, quartziteProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.PorcelainBlock> PORCELAIN = BLOCKS.registerBlock("porcelain",
            dev.zsskayr.merlins_inferno.block.PorcelainBlock::new, porcelainProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.PorcelainStairBlock> PORCELAIN_STAIRS = BLOCKS.registerBlock("porcelain_stairs",
            props -> new dev.zsskayr.merlins_inferno.block.PorcelainStairBlock(PORCELAIN.get().defaultBlockState(), props), porcelainProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.PorcelainSlabBlock> PORCELAIN_SLAB = BLOCKS.registerBlock("porcelain_slab",
            dev.zsskayr.merlins_inferno.block.PorcelainSlabBlock::new, porcelainProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.PorcelainBlock> POLISHED_PORCELAIN = BLOCKS.registerBlock("polished_porcelain",
            dev.zsskayr.merlins_inferno.block.PorcelainBlock::new, porcelainProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.PorcelainStairBlock> POLISHED_PORCELAIN_STAIRS = BLOCKS.registerBlock("polished_porcelain_stairs",
            props -> new dev.zsskayr.merlins_inferno.block.PorcelainStairBlock(POLISHED_PORCELAIN.get().defaultBlockState(), props), porcelainProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.PorcelainSlabBlock> POLISHED_PORCELAIN_SLAB = BLOCKS.registerBlock("polished_porcelain_slab",
            dev.zsskayr.merlins_inferno.block.PorcelainSlabBlock::new, porcelainProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.PorcelainBlock> TILED_PORCELAIN = BLOCKS.registerBlock("tiled_porcelain",
            dev.zsskayr.merlins_inferno.block.PorcelainBlock::new, tiledPorcelainProperties());
    // Crystal on Quartzite: an amethyst cluster's shape, no light, no regrowth. Loot table is hand-authored.
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.QuartzClusterBlock> QUARTZ_CLUSTER = BLOCKS.registerBlock("quartz_cluster",
            props -> new dev.zsskayr.merlins_inferno.block.QuartzClusterBlock(7.0F, 3.0F, props),
            BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_CLUSTER).lightLevel(state -> 0).mapColor(MapColor.QUARTZ));

    // Sacred white fire: infinite over Arganite (infiniburn tag), burns out elsewhere, never spreads. Lit with flint and steel on Arganite.
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.GraceFireBlock> GRACE_FIRE = BLOCKS.registerBlock("grace_fire",
            dev.zsskayr.merlins_inferno.block.GraceFireBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).replaceable()
                    .noCollission().instabreak().lightLevel(state -> 10).sound(SoundType.WOOL).pushReaction(PushReaction.DESTROY));

    /** Slightly under obsidian's 50. */
    public static final float METEORITE_HARDNESS = 40.0F;

    private static BlockBehaviour.Properties meteoriteProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().sound(SoundType.DEEPSLATE);
    }

    private static BlockBehaviour.Properties arganiteProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(1.5F, 6.0F).sound(SoundType.STONE);
    }

    private static BlockBehaviour.Properties quartziteProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.QUARTZ).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(1.5F, 6.0F).sound(SoundType.STONE);
    }

    private static BlockBehaviour.Properties porcelainProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.SNOW).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(1.5F, 6.0F).sound(SoundType.DEEPSLATE_BRICKS);
    }

    private static BlockBehaviour.Properties tiledPorcelainProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(1.5F, 6.0F).sound(SoundType.DEEPSLATE_BRICKS);
    }

    // --- Gates: rune-carved blocks that join one another and turn to ghosts when clicked; each lets one kind of creature pass. ---
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.GateBlock> RUNIC_GATE = BLOCKS.registerBlock("runic_gate",
            props -> new dev.zsskayr.merlins_inferno.block.GateBlock(dev.zsskayr.merlins_inferno.block.GateBlock.Kind.RUNIC, props), gateProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.GateBlock> MUNDANE_GATE = BLOCKS.registerBlock("mundane_gate",
            props -> new dev.zsskayr.merlins_inferno.block.GateBlock(dev.zsskayr.merlins_inferno.block.GateBlock.Kind.MUNDANE, props), gateProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.GateBlock> DEVIL_GATE = BLOCKS.registerBlock("devil_gate",
            props -> new dev.zsskayr.merlins_inferno.block.GateBlock(dev.zsskayr.merlins_inferno.block.GateBlock.Kind.DEVIL, props), gateProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.GateBlock> ANGEL_GATE = BLOCKS.registerBlock("angel_gate",
            props -> new dev.zsskayr.merlins_inferno.block.GateBlock(dev.zsskayr.merlins_inferno.block.GateBlock.Kind.ANGEL, props), gateProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.GateBlock> FAERIC_GATE = BLOCKS.registerBlock("faeric_gate",
            props -> new dev.zsskayr.merlins_inferno.block.GateBlock(dev.zsskayr.merlins_inferno.block.GateBlock.Kind.FAERIC, props), gateProperties());

    private static BlockBehaviour.Properties gateProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(5.0F, 1200.0F).sound(SoundType.DEEPSLATE_BRICKS)
                .isValidSpawn((s, l, p, t) -> false);
    }

    private static BlockBehaviour.Properties blightstoneProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(1.5F, 6.0F)
                .sound(SoundType.DEEPSLATE_BRICKS);
    }

    /**
     * The Carmite family is dungeon stone, locked until Circle 3 (tag circle_3_locked, see event.CircleLockedBlocks): bedrock's
     * blast resistance and no pistons, so nothing gets around the lock. Hardness only matters once it opens.
     */
    private static BlockBehaviour.Properties carmiteProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_RED).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(1.5F, CIRCLE_LOCKED_BLAST_RESISTANCE).sound(SoundType.STONE)
                .pushReaction(PushReaction.BLOCK);
    }

    /** Bedrock's blast resistance. */
    public static final float CIRCLE_LOCKED_BLAST_RESISTANCE = 3_600_000.0F;

    private static BlockBehaviour.Properties cobbledCarmiteProperties() {
        return carmiteProperties().strength(2.0F, CIRCLE_LOCKED_BLAST_RESISTANCE);
    }

    private static BlockBehaviour.Properties dressedCarmiteProperties() {
        return carmiteProperties().sound(SoundType.DEEPSLATE_BRICKS);
    }

    private static BlockBehaviour.Properties ceramiteProperties() {
        return BlockBehaviour.Properties.of().mapColor(MapColor.CRIMSON_NYLIUM).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(1.5F, CIRCLE_LOCKED_BLAST_RESISTANCE).sound(SoundType.DEEPSLATE_BRICKS)
                .pushReaction(PushReaction.BLOCK);
    }

    private static BlockBehaviour.Properties compressedNetherrackProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.NETHER)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .strength(2.0F, 1200.0F)
                .sound(SoundType.NETHERRACK);
    }

    // --- Lyrium (celestial): where Raw Lyrium comes from. Formed like amethyst (a geode lined with
    // Lyrium Block and studded with Lyrium Clusters) in mountains -
    // see datagen.worldgen.ModLyriumProvider. Mined stats copy the amethyst equivalents. ---
    // The geode blocks blaze at the maximum light level and sanctify undead/demons around them
    // (random ticks - see block.LyriumRadiance) - but only the world's own blocks: see LyriumBlock#PLACED.
    // The lining is immovable for pistons so a natural block can't be shoved into a base.
    // Deliberately no budding variant: a geode is finite.
    public static final DeferredBlock<LyriumBlock> LYRIUM_BLOCK = BLOCKS.registerBlock("lyrium_block",
            LyriumBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK).lightLevel(state -> 15).pushReaction(PushReaction.BLOCK));
    // Same shape/size as an amethyst cluster (height 7, offset 3), drops Raw Lyrium - see its loot table.
    public static final DeferredBlock<LyriumClusterBlock> LYRIUM_CLUSTER = BLOCKS.registerBlock("lyrium_cluster",
            props -> new LyriumClusterBlock(7.0F, 3.0F, props), BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_CLUSTER).lightLevel(state -> 15));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.RedLyriumBlock> RED_LYRIUM_BLOCK = BLOCKS.registerBlock("red_lyrium_block",
            dev.zsskayr.merlins_inferno.block.RedLyriumBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK).lightLevel(state -> 12).pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.RedLyriumClusterBlock> RED_LYRIUM_CLUSTER = BLOCKS.registerBlock("red_lyrium_cluster",
            props -> new dev.zsskayr.merlins_inferno.block.RedLyriumClusterBlock(7.0F, 3.0F, props),
            BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_CLUSTER).lightLevel(state -> 12));

    // --- Sacred Church (Elias's). The altar holds the church's state, so it can't be broken in survival and
    // drops nothing. The Great Bell that empowers Elias is built from vanilla blocks (see GreatBell). ---
    public static final DeferredBlock<SacredAltarBlock> SACRED_ALTAR = BLOCKS.registerBlock("sacred_altar",
            SacredAltarBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_QUARTZ_BLOCK).strength(-1.0F, 3600000.0F)
                    .noLootTable().lightLevel(state -> 8).pushReaction(PushReaction.BLOCK).noOcclusion());

    // The invisible parts that give the altar its 3 x 3 x 2 hitbox, see SacredAltarPartBlock. No item, never placed by hand.
    public static final DeferredBlock<SacredAltarPartBlock> SACRED_ALTAR_PART = BLOCKS.registerBlock("sacred_altar_part",
            SacredAltarPartBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_QUARTZ_BLOCK).strength(-1.0F, 3600000.0F)
                    .noLootTable().pushReaction(PushReaction.BLOCK).noOcclusion());

    // The Virtue Altar: the church's altar remade in Luminite, which feeds Gracious Halos (see VirtueAltarBlock). Unlike the church's it can be mined, with a
    // Luminite pickaxe and only that (see ModTiers.LUMINITE, the incorrect_for_netherite_tool tag). Its parts have the core's hardness so it breaks from any cell.
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.VirtueAltarBlock> VIRTUE_ALTAR = BLOCKS.registerBlock("virtue_altar",
            dev.zsskayr.merlins_inferno.block.VirtueAltarBlock::new, virtueAltarProperties());
    public static final DeferredBlock<SacredAltarPartBlock> VIRTUE_ALTAR_PART = BLOCKS.registerBlock("virtue_altar_part",
            SacredAltarPartBlock::new, virtueAltarProperties().noLootTable());

    // The divine altar (final name open): a halo laid on it calls its angel again (see DivineAltarBlock). Mined like the Virtue Altar.
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.DivineAltarBlock> DIVINE_ALTAR = BLOCKS.registerBlock("divine_altar",
            dev.zsskayr.merlins_inferno.block.DivineAltarBlock::new, virtueAltarProperties().lightLevel(state -> 3));
    public static final DeferredBlock<SacredAltarPartBlock> DIVINE_ALTAR_PART = BLOCKS.registerBlock("divine_altar_part",
            SacredAltarPartBlock::new, virtueAltarProperties().lightLevel(state -> 0).noLootTable());

    private static BlockBehaviour.Properties virtueAltarProperties() {
        return BlockBehaviour.Properties.ofFullCopy(Blocks.CHISELED_QUARTZ_BLOCK).strength(30.0F, 1200.0F).requiresCorrectToolForDrops()
                .sound(SoundType.AMETHYST).lightLevel(state -> 10).pushReaction(PushReaction.BLOCK).noOcclusion();
    }

    // The film of an Oblivion portal; lit with the Key of Oblivion (see OblivionKeyItem). No item, no drops.
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.OblivionPortalBlock> OBLIVION_PORTAL = BLOCKS.registerBlock("oblivion_portal",
            dev.zsskayr.merlins_inferno.block.OblivionPortalBlock::new, BlockBehaviour.Properties.of().noCollission().strength(-1.0F)
                    .sound(SoundType.GLASS).lightLevel(state -> 5).pushReaction(PushReaction.BLOCK).noLootTable());

    // The film of an Evergarden portal; lit with the Key of Evergarden in a Mossy Obsidian frame (see EvergardenKeyItem). No item, no drops.
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.EvergardenPortalBlock> EVERGARDEN_PORTAL = BLOCKS.registerBlock("evergarden_portal",
            dev.zsskayr.merlins_inferno.block.EvergardenPortalBlock::new, BlockBehaviour.Properties.of().noCollission().strength(-1.0F)
                    .sound(SoundType.GLASS).lightLevel(state -> 9).pushReaction(PushReaction.BLOCK).noLootTable());

    // The film of an El'ysium portal; lit with the Key of El'ysium (see ElysiumKeyItem). No item, no drops.
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.ElysiumPortalBlock> ELYSIUM_PORTAL = BLOCKS.registerBlock("elysium_portal",
            dev.zsskayr.merlins_inferno.block.ElysiumPortalBlock::new, BlockBehaviour.Properties.of().noCollission().strength(-1.0F)
                    .sound(SoundType.GLASS).lightLevel(state -> 8).pushReaction(PushReaction.BLOCK).noLootTable());

    // --- Purified Obsidian: the frame of an El'ysium portal. The Angelical route's mobs drop it from Circle 2 on (see
    // PurifiedObsidianDropHandler). Obsidian's own toughness. ---
    public static final DeferredBlock<Block> PURIFIED_OBSIDIAN = BLOCKS.registerBlock("purified_obsidian",
            Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.OBSIDIAN).requiresCorrectToolForDrops());

    // Hell Forge multiblock parts and interior catalysts.
    public static final DeferredBlock<HellForgeControllerBlock> HELL_FORGE_CONTROLLER = BLOCKS.registerBlock("hell_forge_controller",
            HellForgeControllerBlock::new, hellForgePartProperties().lightLevel(state -> 7)); // faint ambient glow, matches the "forge" theme

    public static final DeferredBlock<HellForgeCoreBlock> DEMONIC_CORE = BLOCKS.registerBlock("demonic_core",
            props -> new HellForgeCoreBlock(props, 1, Layout.CUBE_9), hellForgePartProperties());

    /** Heavy metal: Blightsteel lands with the deep thud of the Heavy Core, pitched down. */
    public static final SoundType BLIGHTSTEEL_SOUND = new SoundType(1.0F, 0.7F, net.minecraft.sounds.SoundEvents.HEAVY_CORE_BREAK,
            net.minecraft.sounds.SoundEvents.NETHERITE_BLOCK_STEP, net.minecraft.sounds.SoundEvents.HEAVY_CORE_PLACE,
            net.minecraft.sounds.SoundEvents.HEAVY_CORE_HIT, net.minecraft.sounds.SoundEvents.HEAVY_CORE_FALL);
    public static final SoundType RAW_BLIGHTSTEEL_SOUND = new SoundType(1.0F, 0.7F, net.minecraft.sounds.SoundEvents.ANCIENT_DEBRIS_BREAK,
            net.minecraft.sounds.SoundEvents.ANCIENT_DEBRIS_STEP, net.minecraft.sounds.SoundEvents.ANCIENT_DEBRIS_PLACE,
            net.minecraft.sounds.SoundEvents.ANCIENT_DEBRIS_HIT, net.minecraft.sounds.SoundEvents.ANCIENT_DEBRIS_FALL);

    // The Blighted Core forge: a second core, its Blightsteel shell and its own catalysts.
    public static final DeferredBlock<HellForgeCoreBlock> BLIGHTED_CORE = BLOCKS.registerBlock("blighted_core",
            props -> new HellForgeCoreBlock(props, 2, Layout.CUBE_9), hellForgePartProperties().sound(BLIGHTSTEEL_SOUND));
    public static final DeferredBlock<HellForgeControllerBlock> BLIGHTED_HELLFORGE_CONTROLLER = BLOCKS.registerBlock("blighted_hellforge_controller",
            HellForgeControllerBlock::new, hellForgePartProperties().lightLevel(state -> 7).sound(BLIGHTSTEEL_SOUND));
    public static final DeferredBlock<Block> RAW_BLIGHTSTEEL = BLOCKS.registerBlock("raw_blightsteel", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(6.0F, 12.0F)
                    .requiresCorrectToolForDrops().sound(RAW_BLIGHTSTEEL_SOUND));
    public static final DeferredBlock<Block> BLIGHTSTEEL_CASING = BLOCKS.registerBlock("blightsteel_casing", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(80.0F, 1200.0F)
                    .requiresCorrectToolForDrops().sound(BLIGHTSTEEL_SOUND).pushReaction(PushReaction.BLOCK));
    public static final DeferredBlock<Block> BLIGHTED_STABILIZER = BLOCKS.registerBlock("blighted_stabilizer", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(50.0F, 1200.0F)
                    .requiresCorrectToolForDrops().sound(BLIGHTSTEEL_SOUND).lightLevel(state -> 7));
    public static final DeferredBlock<Block> BLIGHTED_BELLOWS = BLOCKS.registerBlock("blighted_bellows", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(50.0F, 1200.0F)
                    .requiresCorrectToolForDrops().sound(BLIGHTSTEEL_SOUND).lightLevel(state -> 7));
    public static final DeferredBlock<Block> BLIGHTED_ECONOMIZER = BLOCKS.registerBlock("blighted_economizer", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(50.0F, 1200.0F)
                    .requiresCorrectToolForDrops().sound(BLIGHTSTEEL_SOUND).lightLevel(state -> 7));
    public static final DeferredBlock<Block> BLIGHTED_WARD = BLOCKS.registerBlock("blighted_ward", Block::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(50.0F, 1200.0F)
                    .requiresCorrectToolForDrops().sound(BLIGHTSTEEL_SOUND).lightLevel(state -> 7));

    // A Hellforge core that melts stone into lava (and, in a Blightsteel shell, Soul Lava) instead of smelting.
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.MagmaticCoreBlock> MAGMATIC_CORE = BLOCKS.registerBlock("magmatic_core",
            dev.zsskayr.merlins_inferno.block.MagmaticCoreBlock::new, hellForgePartProperties().lightLevel(state -> 9));

    public static final DeferredBlock<HellForgeVaultBlock> HELL_FORGE_VAULT = BLOCKS.registerBlock("hell_forge_vault",
            HellForgeVaultBlock::new, hellForgePartProperties());
    // Circle 2 vault: Blightsteel-built, moves four times as much per automatic transfer.
    public static final DeferredBlock<HellForgeVaultBlock> BLIGHTED_HELL_FORGE_VAULT = BLOCKS.registerBlock("blighted_hell_forge_vault",
            props -> new HellForgeVaultBlock(props, 4), hellForgePartProperties().sound(BLIGHTSTEEL_SOUND));

    public static final DeferredBlock<Block> HELL_FORGE_SPEED_CATALYST = BLOCKS.registerBlock("hell_forge_speed_catalyst",
            Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.NETHER_BRICKS).lightLevel(state -> 7));
    public static final DeferredBlock<Block> HELL_FORGE_YIELD_CATALYST = BLOCKS.registerBlock("hell_forge_yield_catalyst",
            Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.NETHER_BRICKS).lightLevel(state -> 7));

    /** Shared by every structural Hell Forge block: Obsidian-tier blast resistance, meant to feel like a serious, rare structure. */
    private static BlockBehaviour.Properties hellForgePartProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_BLACK)
                .strength(50.0F, 1200.0F)
                .sound(SoundType.NETHERRACK);
    }

    // --- Corrupted Obsidian: crying obsidian's demonic cousin, red instead of purple. Andras' Ancient Battlefield's boss room
    // uses it for its portal frame - decorative only for now (the Oblivion portal frame, which it is
    // meant to become, is wired up separately). Unbreakable in Circle 1 (see CorruptedObsidianBlock); from Circle 2 on it's minable, at
    // 3x Obsidian's hardness and gated behind a tool tier above Netherite that doesn't exist yet (see
    // data/minecraft/tags/block/incorrect_for_netherite_tool.json). Not craftable - only found generated. ---
    public static final DeferredBlock<CorruptedObsidianBlock> CORRUPTED_OBSIDIAN = BLOCKS.registerBlock("corrupted_obsidian",
            CorruptedObsidianBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CRYING_OBSIDIAN)
                    .strength(CorruptedObsidianBlock.HARDNESS, 1200.0F).requiresCorrectToolForDrops());

    // --- Luminite Cluster: the crystal of fallen meteors (MeteorSite grows them inside the crater's geode) and, very rarely, of untouched
    // Lyrium geodes (LyriumBlock). An amethyst cluster in every way but its drop: the Luminite Gem (Silk Touch keeps the block). ---
    public static final DeferredBlock<net.minecraft.world.level.block.AmethystClusterBlock> LUMINITE_CLUSTER = BLOCKS.registerBlock("luminite_cluster",
            props -> new net.minecraft.world.level.block.AmethystClusterBlock(7.0F, 3.0F, props), BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_CLUSTER).lightLevel(state -> 8));

    // Block of Luminite: the lining of Luminite geodes in El'ysium, a recolor of the Lyrium Block without its radiance or crystal growth.
    public static final DeferredBlock<Block> LUMINITE_BLOCK = BLOCKS.registerBlock("luminite_block",
            Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.AMETHYST_BLOCK).lightLevel(state -> 12).pushReaction(PushReaction.BLOCK));

    // --- Eldren: Circle 2's Mundane route metal. Its ore belongs to the Mundane dimension (not built yet), so it does not generate;
    // the ingot is not craftable either (it will come from trades, like Seraphium). Ore and raw block take a diamond pickaxe. ---
    public static final DeferredBlock<DropExperienceBlock> ELDREN_ORE = BLOCKS.registerBlock("eldren_ore",
            props -> new DropExperienceBlock(UniformInt.of(3, 7), props),
            BlockBehaviour.Properties.ofFullCopy(Blocks.DIAMOND_ORE).strength(5.0F, 9.0F));
    public static final DeferredBlock<DropExperienceBlock> DEEPSLATE_ELDREN_ORE = BLOCKS.registerBlock("deepslate_eldren_ore",
            props -> new DropExperienceBlock(UniformInt.of(3, 7), props),
            BlockBehaviour.Properties.ofFullCopy(Blocks.DEEPSLATE_DIAMOND_ORE).strength(6.0F, 9.0F));
    public static final DeferredBlock<Block> RAW_ELDREN_BLOCK = BLOCKS.registerBlock("raw_eldren_block", Block::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.RAW_IRON_BLOCK).mapColor(MapColor.METAL).strength(6.0F, 9.0F));
    public static final DeferredBlock<Block> ELDREN_BLOCK = BLOCKS.registerBlock("eldren_block", Block::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.NETHERITE_BLOCK).mapColor(MapColor.METAL));

    // --- Meteorite: the black, star-flecked rock of fallen meteors. Raw Meteorite is nearly as hard as obsidian (a diamond pickaxe
    // or better), so breaking a meteor is felt; Smooth Meteorite (smelted) and its bricks are for building and take an iron pickaxe. ---
    public static final DeferredBlock<Block> METEORITE = BLOCKS.registerBlock("meteorite",
            Block::new, meteoriteProperties().strength(METEORITE_HARDNESS, 1200.0F).lightLevel(state -> 2));
    public static final DeferredBlock<Block> SMOOTH_METEORITE = BLOCKS.registerBlock("smooth_meteorite",
            Block::new, meteoriteProperties().strength(3.5F, 12.0F));
    public static final DeferredBlock<StairBlock> SMOOTH_METEORITE_STAIRS = BLOCKS.registerBlock("smooth_meteorite_stairs",
            props -> new StairBlock(SMOOTH_METEORITE.get().defaultBlockState(), props), meteoriteProperties().strength(3.5F, 12.0F));
    public static final DeferredBlock<SlabBlock> SMOOTH_METEORITE_SLAB = BLOCKS.registerBlock("smooth_meteorite_slab",
            SlabBlock::new, meteoriteProperties().strength(3.5F, 12.0F));
    public static final DeferredBlock<WallBlock> SMOOTH_METEORITE_WALL = BLOCKS.registerBlock("smooth_meteorite_wall",
            WallBlock::new, meteoriteProperties().strength(3.5F, 12.0F).forceSolidOn());
    public static final DeferredBlock<Block> METEORITE_BRICKS = BLOCKS.registerBlock("meteorite_bricks",
            Block::new, meteoriteProperties().strength(3.5F, 12.0F));
    public static final DeferredBlock<StairBlock> METEORITE_BRICKS_STAIRS = BLOCKS.registerBlock("meteorite_bricks_stairs",
            props -> new StairBlock(METEORITE_BRICKS.get().defaultBlockState(), props), meteoriteProperties().strength(3.5F, 12.0F));
    public static final DeferredBlock<SlabBlock> METEORITE_BRICKS_SLAB = BLOCKS.registerBlock("meteorite_bricks_slab",
            SlabBlock::new, meteoriteProperties().strength(3.5F, 12.0F));
    public static final DeferredBlock<WallBlock> METEORITE_BRICKS_WALL = BLOCKS.registerBlock("meteorite_bricks_wall",
            WallBlock::new, meteoriteProperties().strength(3.5F, 12.0F).forceSolidOn());

    // Block of Ebony: nine Ebony Bars. Fireproof like the bar, as hard as a Netherite block.
    public static final DeferredBlock<Block> EBONY_BLOCK = BLOCKS.registerBlock("ebony_block",
            Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.NETHERITE_BLOCK));

    public static final DeferredBlock<Block> DEMONBLOOD_BLOCK = BLOCKS.registerBlock("demonblood_block",
            Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.NETHERITE_BLOCK));

    public static final DeferredBlock<Block> SERAPHIUM_BLOCK = BLOCKS.registerBlock("seraphium_block",
            Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.DIAMOND_BLOCK));

    public static final DeferredBlock<Block> SYLVAN_BLOCK = BLOCKS.registerBlock("sylvan_block",
            Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.IRON_BLOCK));

    // --- Ebony Debris: Circle 2's answer to Ancient Debris, found in Oblivion. Drops Ebony Scrap (Silk Touch keeps the block). ---
    public static final DeferredBlock<Block> EBONY_DEBRIS = BLOCKS.registerBlock("ebony_debris",
            dev.zsskayr.merlins_inferno.block.EbonyDebrisBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.ANCIENT_DEBRIS));

    // --- Petrified Skull: crafted from Wither Skulls, Withered Bone and Compressed Netherrack. Obsidian's own
    // hardness/blast resistance ("a resistência de obsidian"), nothing else special yet. ---
    public static final DeferredBlock<Block> PETRIFIED_SKULL = BLOCKS.registerBlock("petrified_skull",
            Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.OBSIDIAN));

    // --- Withered Obsidian: mined from the Dreadspire Hills' spires. Far tougher than Obsidian: 5x its hardness and a blast resistance
    // so high that no explosion, Wither or Ender Dragon breaks it, and pistons can't move it. ---
    public static final DeferredBlock<Block> WITHERED_OBSIDIAN = BLOCKS.registerBlock("withered_obsidian",
            Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.OBSIDIAN)
                    .strength(250.0F, 3600000.0F).requiresCorrectToolForDrops().pushReaction(PushReaction.BLOCK));

    // Decorative obsidian reclaimed by moss; keeps ordinary obsidian's mining properties.
    public static final DeferredBlock<Block> MOSSY_OBSIDIAN = BLOCKS.registerBlock("mossy_obsidian",
            Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.OBSIDIAN).requiresCorrectToolForDrops());

    // --- Flesh: Netherrack-like, the Nether's answer to Moss Block (slab and carpet included). Not craftable -
    // only found in the world; the slab/carpet recipes go from and back to the block. ---
    public static final DeferredBlock<Block> FLESH_BLOCK = BLOCKS.registerBlock("flesh_block",
            Block::new, fleshProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.MouthBlock> MOUTH_BLOCK =
            BLOCKS.registerBlock("mouth_block", dev.zsskayr.merlins_inferno.block.MouthBlock::new,
                    fleshProperties().noOcclusion().isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    // Gloommire mud: Mire Soil slows and sinks a walker a little; Quicksilt swallows whoever steps in (see the classes).
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.MireSoilBlock> MIRE_SOIL =
            BLOCKS.registerBlock("mire_soil", dev.zsskayr.merlins_inferno.block.MireSoilBlock::new,
                    BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.MUD));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.QuicksiltBlock> QUICKSILT =
            BLOCKS.registerBlock("quicksilt", dev.zsskayr.merlins_inferno.block.QuicksiltBlock::new,
                    BlockBehaviour.Properties.ofFullCopy(net.minecraft.world.level.block.Blocks.MUD).noOcclusion().dynamicShape()
                            .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false).isRedstoneConductor((s, l, p) -> false));
    public static final DeferredBlock<SlabBlock> FLESH_SLAB = BLOCKS.registerBlock("flesh_slab",
            SlabBlock::new, fleshProperties());
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.OrnatedCarpetBlock> ORNATED_CARPET =
            BLOCKS.registerBlock("ornated_carpet", dev.zsskayr.merlins_inferno.block.OrnatedCarpetBlock::new,
                    BlockBehaviour.Properties.ofFullCopy(Blocks.RED_CARPET).noOcclusion());

    public static final DeferredBlock<CarpetBlock> FLESH_CARPET = BLOCKS.registerBlock("flesh_carpet",
            CarpetBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .strength(0.1F)
                    .sound(SoundType.NETHERRACK)
                    .pushReaction(PushReaction.DESTROY));

    // --- Carnal Heap (the Oblivion's flesh biome): pitted flesh, hanging tendons, hair and the eyebulb. ---
    public static final DeferredBlock<Block> POROUS_FLESH = BLOCKS.registerBlock("porous_flesh",
            Block::new, fleshProperties());
    // Haunted Forest trees (the Oblivion Forest biome): logs and the weeping leaves.
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> HAUNTED_LOG = BLOCKS.registerBlock("haunted_log",
            net.minecraft.world.level.block.RotatedPillarBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CRIMSON_STEM)
                    .mapColor(MapColor.COLOR_PURPLE));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.ShelfShroomBlock> HAUNTED_SHELF_SHROOM = BLOCKS.registerBlock("haunted_shelf_shroom",
            dev.zsskayr.merlins_inferno.block.ShelfShroomBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_PURPLE)
                    .noCollission().instabreak().sound(SoundType.FUNGUS).noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<net.minecraft.world.level.block.LeavesBlock> HAUNTED_LEAVES = BLOCKS.registerBlock("haunted_leaves",
            net.minecraft.world.level.block.LeavesBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED).strength(0.2F).randomTicks().lightLevel(state -> 14)
                    .sound(SoundType.GRASS).noOcclusion().isValidSpawn((state, level, pos, type) -> false)
                    .isSuffocating((state, level, pos) -> false).isViewBlocking((state, level, pos) -> false)
                    .isRedstoneConductor((state, level, pos) -> false).pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.HauntedSaplingBlock> HAUNTED_SAPLING = BLOCKS.registerBlock("haunted_sapling",
            dev.zsskayr.merlins_inferno.block.HauntedSaplingBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_PURPLE).noCollission().randomTicks().instabreak().sound(SoundType.FUNGUS)
                    .pushReaction(PushReaction.DESTROY));
    // Mineral sand found in veins along Vestra's beaches.
    public static final DeferredBlock<LeavesBlock> PALM_LEAVES = BLOCKS.registerBlock("palm_leaves",
            LeavesBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.JUNGLE_LEAVES));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.PalmSaplingBlock> PALM_SAPLING = BLOCKS.registerBlock("palm_sapling",
            dev.zsskayr.merlins_inferno.block.PalmSaplingBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT).noCollission().randomTicks().instabreak().sound(SoundType.GRASS));
    public static final DeferredBlock<net.minecraft.world.level.block.ColoredFallingBlock> MONAZITE_SAND = BLOCKS.registerBlock("monazite_sand",
            props -> new net.minecraft.world.level.block.ColoredFallingBlock(new net.minecraft.util.ColorRGBA(0x755851), props),
            BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN).instrument(NoteBlockInstrument.SNARE)
                    .strength(0.5F).sound(SoundType.SAND));
    public static final DeferredBlock<Block> MONAZITE_BLOCK = BLOCKS.registerBlock("monazite_block",
            Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_BROWN)
                    .requiresCorrectToolForDrops().strength(1.5F, 1.5F).sound(SoundType.STONE));
    // Pale grave dust of the Carnal Heap. Smelts into Crypt Glass, which mixes with netherrack or flesh into Hellglass.
    public static final DeferredBlock<net.minecraft.world.level.block.ColoredFallingBlock> GRAVE_SAND = BLOCKS.registerBlock("grave_sand",
            props -> new net.minecraft.world.level.block.ColoredFallingBlock(new net.minecraft.util.ColorRGBA(0xA89F94), props),
            BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).instrument(NoteBlockInstrument.SNARE)
                    .strength(0.5F).sound(SoundType.SAND));
    // Road making: the powder sets into cement by itself, and cement is what tarmac is bound with.
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.CementPowderBlock> CEMENT_POWDER = BLOCKS.registerBlock("cement_powder",
            dev.zsskayr.merlins_inferno.block.CementPowderBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.TERRACOTTA_WHITE)
                    .instrument(NoteBlockInstrument.SNARE).randomTicks().strength(0.5F).sound(SoundType.SAND));
    public static final DeferredBlock<Block> CEMENT = BLOCKS.registerBlock("cement",
            Block::new, cementProperties(MapColor.TERRACOTTA_WHITE));
    /** Cured cement dyed for building. Only the natural one binds tarmac. */
    public static final java.util.Map<net.minecraft.world.item.DyeColor, DeferredBlock<Block>> COLORED_CEMENT = coloredCement();

    private static BlockBehaviour.Properties cementProperties(MapColor color) {
        return BlockBehaviour.Properties.of().mapColor(color).instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops().strength(1.8F, 6.0F);
    }

    private static java.util.Map<net.minecraft.world.item.DyeColor, DeferredBlock<Block>> coloredCement() {
        var blocks = new java.util.EnumMap<net.minecraft.world.item.DyeColor, DeferredBlock<Block>>(net.minecraft.world.item.DyeColor.class);
        for (var dye : net.minecraft.world.item.DyeColor.values()) {
            blocks.put(dye, BLOCKS.registerBlock(dye.getName() + "_cement", Block::new, cementProperties(dye.getMapColor())));
        }
        return java.util.Collections.unmodifiableMap(blocks);
    }
    // The four tarmacs break up over time (block/tarmac/TarmacWear); the client draws the stage over the top face.
    public static final DeferredBlock<Block> TARMAC = BLOCKS.registerBlock("tarmac",
            dev.zsskayr.merlins_inferno.block.tarmac.WearingTarmacBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops().strength(1.8F, 6.0F));
    public static final DeferredBlock<SlabBlock> TARMAC_SLAB = BLOCKS.registerBlock("tarmac_slab",
            dev.zsskayr.merlins_inferno.block.tarmac.WearingTarmacSlabBlock::new, cementProperties(MapColor.COLOR_BLACK));
    public static final DeferredBlock<StairBlock> TARMAC_STAIRS = BLOCKS.registerBlock("tarmac_stairs",
            props -> new dev.zsskayr.merlins_inferno.block.tarmac.WearingTarmacStairBlock(TARMAC.get().defaultBlockState(), props),
            cementProperties(MapColor.COLOR_BLACK));
    /** Tarmac with inlaid border lines, drawn by client/PolishedTarmacModel from the blocks around. */
    public static final DeferredBlock<Block> POLISHED_TARMAC = BLOCKS.registerBlock("polished_tarmac",
            dev.zsskayr.merlins_inferno.block.tarmac.WearingTarmacBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops().strength(1.8F, 6.0F));
    public static final DeferredBlock<Block> GRAVE_SANDSTONE = BLOCKS.registerBlock("grave_sandstone",
            Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_GRAY).instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops().strength(0.8F));
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> CRYPT_GLASS = BLOCKS.registerBlock("crypt_glass",
            net.minecraft.world.level.block.TransparentBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY)
                    .instrument(NoteBlockInstrument.HAT).strength(0.3F).sound(SoundType.GLASS).noOcclusion()
                    .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    // Obsidian-tough, and it does not need Silk Touch: a glass meant for building whole bases.
    public static final DeferredBlock<net.minecraft.world.level.block.TransparentBlock> HELLGLASS = BLOCKS.registerBlock("hellglass",
            net.minecraft.world.level.block.TransparentBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED)
                    .instrument(NoteBlockInstrument.HAT).strength(5.0F, 1200.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.GLASS).noOcclusion().lightLevel(s -> 3)
                    .isValidSpawn((s, l, p, t) -> false).isRedstoneConductor((s, l, p) -> false)
                    .isSuffocating((s, l, p) -> false).isViewBlocking((s, l, p) -> false));
    public static final DeferredBlock<net.minecraft.world.level.block.IronBarsBlock> CRYPT_GLASS_PANE = BLOCKS.registerBlock("crypt_glass_pane",
            net.minecraft.world.level.block.IronBarsBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_GRAY)
                    .instrument(NoteBlockInstrument.HAT).strength(0.3F).sound(SoundType.GLASS).noOcclusion());
    // Church-window tracery in black iron, the Crypt Glass pane's hard-wearing sibling.
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.GothicIronBarsBlock> GOTHIC_IRON_BARS = BLOCKS.registerBlock("gothic_iron_bars",
            dev.zsskayr.merlins_inferno.block.GothicIronBarsBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK)
                    .requiresCorrectToolForDrops().strength(5.0F, 6.0F).sound(SoundType.METAL).noOcclusion());
    // The tall hand-opened leaf to match the bars: spear-tipped pickets over a band of lozenges.
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.GothicGateBlock> GOTHIC_GATE = BLOCKS.registerBlock("gothic_gate",
            props -> new dev.zsskayr.merlins_inferno.block.GothicGateBlock(ModWoodTypes.GOTHIC_IRON_SET, props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).requiresCorrectToolForDrops().strength(5.0F, 6.0F).sound(SoundType.METAL)
                    .noOcclusion().pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<net.minecraft.world.level.block.IronBarsBlock> HELLGLASS_PANE = BLOCKS.registerBlock("hellglass_pane",
            net.minecraft.world.level.block.IronBarsBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_RED)
                    .instrument(NoteBlockInstrument.HAT).strength(5.0F, 1200.0F).requiresCorrectToolForDrops()
                    .sound(SoundType.GLASS).noOcclusion().lightLevel(s -> 3));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.ChurchCandelabreBlock> CHURCH_CANDELABRE = BLOCKS.registerBlock("church_candelabre",
            dev.zsskayr.merlins_inferno.block.ChurchCandelabreBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.METAL)
                    .strength(1.0F).sound(SoundType.LANTERN).noOcclusion().lightLevel(s -> 14).pushReaction(PushReaction.DESTROY));
    // Gloommire tombs: four sizes x four stone finishes, decorative, some with a write-once epitaph (see block.tomb.TombBlock).
    public static final DeferredBlock<TombBlock> SMALL_TOMB = BLOCKS.registerBlock("small_tomb", TombBlock.Small::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<TombBlock> MOSSY_SMALL_TOMB = BLOCKS.registerBlock("mossy_small_tomb", TombBlock.Small::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<TombBlock> DARK_SMALL_TOMB = BLOCKS.registerBlock("dark_small_tomb", TombBlock.Small::new, tombProperties(MapColor.DEEPSLATE));
    public static final DeferredBlock<TombBlock> MOSSY_DARK_SMALL_TOMB = BLOCKS.registerBlock("mossy_dark_small_tomb", TombBlock.Small::new, tombProperties(MapColor.DEEPSLATE));
    public static final DeferredBlock<TombBlock> STANDARD_TOMB = BLOCKS.registerBlock("standard_tomb", TombBlock.Standard::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<TombBlock> MOSSY_STANDARD_TOMB = BLOCKS.registerBlock("mossy_standard_tomb", TombBlock.Standard::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<TombBlock> DARK_STANDARD_TOMB = BLOCKS.registerBlock("dark_standard_tomb", TombBlock.Standard::new, tombProperties(MapColor.DEEPSLATE));
    public static final DeferredBlock<TombBlock> MOSSY_DARK_STANDARD_TOMB = BLOCKS.registerBlock("mossy_dark_standard_tomb", TombBlock.Standard::new, tombProperties(MapColor.DEEPSLATE));
    public static final DeferredBlock<TombBlock> GRAND_TOMB = BLOCKS.registerBlock("grand_tomb", TombBlock.Grand::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<TombBlock> MOSSY_GRAND_TOMB = BLOCKS.registerBlock("mossy_grand_tomb", TombBlock.Grand::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<TombBlock> DARK_GRAND_TOMB = BLOCKS.registerBlock("dark_grand_tomb", TombBlock.Grand::new, tombProperties(MapColor.DEEPSLATE));
    public static final DeferredBlock<TombBlock> MOSSY_DARK_GRAND_TOMB = BLOCKS.registerBlock("mossy_dark_grand_tomb", TombBlock.Grand::new, tombProperties(MapColor.DEEPSLATE));
    public static final DeferredBlock<TombBlock> MONUMENTAL_TOMB = BLOCKS.registerBlock("monumental_tomb", TombBlock.Monumental::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<TombBlock> MOSSY_MONUMENTAL_TOMB = BLOCKS.registerBlock("mossy_monumental_tomb", TombBlock.Monumental::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<TombBlock> DARK_MONUMENTAL_TOMB = BLOCKS.registerBlock("dark_monumental_tomb", TombBlock.Monumental::new, tombProperties(MapColor.DEEPSLATE));
    public static final DeferredBlock<TombBlock> MOSSY_DARK_MONUMENTAL_TOMB = BLOCKS.registerBlock("mossy_dark_monumental_tomb", TombBlock.Monumental::new, tombProperties(MapColor.DEEPSLATE));
    public static final java.util.List<DeferredBlock<TombBlock>> TOMBS = java.util.List.of(SMALL_TOMB, MOSSY_SMALL_TOMB, DARK_SMALL_TOMB, MOSSY_DARK_SMALL_TOMB, STANDARD_TOMB, MOSSY_STANDARD_TOMB, DARK_STANDARD_TOMB, MOSSY_DARK_STANDARD_TOMB, GRAND_TOMB, MOSSY_GRAND_TOMB, DARK_GRAND_TOMB, MOSSY_DARK_GRAND_TOMB, MONUMENTAL_TOMB, MOSSY_MONUMENTAL_TOMB, DARK_MONUMENTAL_TOMB, MOSSY_DARK_MONUMENTAL_TOMB);
    // Gloommire sarcophagi: three sizes x four stone finishes, loot containers (see block.tomb.SarcophagusBlock).
    public static final DeferredBlock<SarcophagusBlock> STANDARD_SARCOPHAGUS = BLOCKS.registerBlock("standard_sarcophagus", SarcophagusBlock.Standard::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<SarcophagusBlock> MOSSY_STANDARD_SARCOPHAGUS = BLOCKS.registerBlock("mossy_standard_sarcophagus", SarcophagusBlock.Standard::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<SarcophagusBlock> DARK_STANDARD_SARCOPHAGUS = BLOCKS.registerBlock("dark_standard_sarcophagus", SarcophagusBlock.Standard::new, tombProperties(MapColor.DEEPSLATE));
    public static final DeferredBlock<SarcophagusBlock> MOSSY_DARK_STANDARD_SARCOPHAGUS = BLOCKS.registerBlock("mossy_dark_standard_sarcophagus", SarcophagusBlock.Standard::new, tombProperties(MapColor.DEEPSLATE));
    public static final DeferredBlock<SarcophagusBlock> GRAND_SARCOPHAGUS = BLOCKS.registerBlock("grand_sarcophagus", SarcophagusBlock.Grand::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<SarcophagusBlock> MOSSY_GRAND_SARCOPHAGUS = BLOCKS.registerBlock("mossy_grand_sarcophagus", SarcophagusBlock.Grand::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<SarcophagusBlock> DARK_GRAND_SARCOPHAGUS = BLOCKS.registerBlock("dark_grand_sarcophagus", SarcophagusBlock.Grand::new, tombProperties(MapColor.DEEPSLATE));
    public static final DeferredBlock<SarcophagusBlock> MOSSY_DARK_GRAND_SARCOPHAGUS = BLOCKS.registerBlock("mossy_dark_grand_sarcophagus", SarcophagusBlock.Grand::new, tombProperties(MapColor.DEEPSLATE));
    public static final DeferredBlock<SarcophagusBlock> MONUMENTAL_SARCOPHAGUS = BLOCKS.registerBlock("monumental_sarcophagus", SarcophagusBlock.Monumental::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<SarcophagusBlock> MOSSY_MONUMENTAL_SARCOPHAGUS = BLOCKS.registerBlock("mossy_monumental_sarcophagus", SarcophagusBlock.Monumental::new, tombProperties(MapColor.STONE));
    public static final DeferredBlock<SarcophagusBlock> DARK_MONUMENTAL_SARCOPHAGUS = BLOCKS.registerBlock("dark_monumental_sarcophagus", SarcophagusBlock.Monumental::new, tombProperties(MapColor.DEEPSLATE));
    public static final DeferredBlock<SarcophagusBlock> MOSSY_DARK_MONUMENTAL_SARCOPHAGUS = BLOCKS.registerBlock("mossy_dark_monumental_sarcophagus", SarcophagusBlock.Monumental::new, tombProperties(MapColor.DEEPSLATE));
    public static final java.util.List<DeferredBlock<SarcophagusBlock>> SARCOPHAGI = java.util.List.of(STANDARD_SARCOPHAGUS, MOSSY_STANDARD_SARCOPHAGUS, DARK_STANDARD_SARCOPHAGUS, MOSSY_DARK_STANDARD_SARCOPHAGUS, GRAND_SARCOPHAGUS, MOSSY_GRAND_SARCOPHAGUS, DARK_GRAND_SARCOPHAGUS, MOSSY_DARK_GRAND_SARCOPHAGUS, MONUMENTAL_SARCOPHAGUS, MOSSY_MONUMENTAL_SARCOPHAGUS, DARK_MONUMENTAL_SARCOPHAGUS, MOSSY_DARK_MONUMENTAL_SARCOPHAGUS);
    // Wooden coffins for the graveyards, four woods in three looks (six-sided, six-sided with a grille, plain); they sink
    // into the soil of a grave (see block.tomb.CoffinBlock).
    public static final DeferredBlock<CoffinBlock> SPRUCE_COFFIN = BLOCKS.registerBlock("spruce_coffin", CoffinBlock.Standard::new, coffinProperties(MapColor.PODZOL));
    public static final DeferredBlock<CoffinBlock> DARK_OAK_COFFIN = BLOCKS.registerBlock("dark_oak_coffin", CoffinBlock.Standard::new, coffinProperties(MapColor.COLOR_BROWN));
    public static final DeferredBlock<CoffinBlock> BRIARWOOD_COFFIN = BLOCKS.registerBlock("briarwood_coffin", CoffinBlock.Standard::new, coffinProperties(MapColor.WOOD));
    public static final DeferredBlock<CoffinBlock> ROTTEN_COFFIN = BLOCKS.registerBlock("rotten_coffin", CoffinBlock.Standard::new, coffinProperties(MapColor.TERRACOTTA_GRAY));
    public static final DeferredBlock<CoffinBlock> SPRUCE_GRATED_COFFIN = BLOCKS.registerBlock("spruce_grated_coffin", CoffinBlock.Grated::new, coffinProperties(MapColor.PODZOL));
    public static final DeferredBlock<CoffinBlock> DARK_OAK_GRATED_COFFIN = BLOCKS.registerBlock("dark_oak_grated_coffin", CoffinBlock.Grated::new, coffinProperties(MapColor.COLOR_BROWN));
    public static final DeferredBlock<CoffinBlock> BRIARWOOD_GRATED_COFFIN = BLOCKS.registerBlock("briarwood_grated_coffin", CoffinBlock.Grated::new, coffinProperties(MapColor.WOOD));
    public static final DeferredBlock<CoffinBlock> ROTTEN_GRATED_COFFIN = BLOCKS.registerBlock("rotten_grated_coffin", CoffinBlock.Grated::new, coffinProperties(MapColor.TERRACOTTA_GRAY));
    public static final DeferredBlock<CoffinBlock> SPRUCE_PLAIN_COFFIN = BLOCKS.registerBlock("spruce_plain_coffin", CoffinBlock.Plain::new, coffinProperties(MapColor.PODZOL));
    public static final DeferredBlock<CoffinBlock> DARK_OAK_PLAIN_COFFIN = BLOCKS.registerBlock("dark_oak_plain_coffin", CoffinBlock.Plain::new, coffinProperties(MapColor.COLOR_BROWN));
    public static final DeferredBlock<CoffinBlock> BRIARWOOD_PLAIN_COFFIN = BLOCKS.registerBlock("briarwood_plain_coffin", CoffinBlock.Plain::new, coffinProperties(MapColor.WOOD));
    public static final DeferredBlock<CoffinBlock> ROTTEN_PLAIN_COFFIN = BLOCKS.registerBlock("rotten_plain_coffin", CoffinBlock.Plain::new, coffinProperties(MapColor.TERRACOTTA_GRAY));
    public static final java.util.List<DeferredBlock<CoffinBlock>> COFFINS = java.util.List.of(
            SPRUCE_COFFIN, DARK_OAK_COFFIN, BRIARWOOD_COFFIN, ROTTEN_COFFIN,
            SPRUCE_GRATED_COFFIN, DARK_OAK_GRATED_COFFIN, BRIARWOOD_GRATED_COFFIN, ROTTEN_GRATED_COFFIN,
            SPRUCE_PLAIN_COFFIN, DARK_OAK_PLAIN_COFFIN, BRIARWOOD_PLAIN_COFFIN, ROTTEN_PLAIN_COFFIN);
    public static final DeferredBlock<Block> CHARRED_FLESH = BLOCKS.registerBlock("charred_flesh",
            Block::new, fleshProperties().mapColor(MapColor.COLOR_BLACK).strength(0.6F));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.FleshTendonsBlock> TENDONS = BLOCKS.registerBlock("tendons",
            dev.zsskayr.merlins_inferno.block.FleshTendonsBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED).noCollission().instabreak().sound(SoundType.WEEPING_VINES)
                    .pushReaction(PushReaction.DESTROY));
    // Lichen-like veins of flesh that cling to any face (Oblivion, mostly Carnal Heaps). Drops nothing for now.
    public static final DeferredBlock<net.minecraft.world.level.block.GlowLichenBlock> VISCERA = BLOCKS.registerBlock("viscera",
            net.minecraft.world.level.block.GlowLichenBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED).replaceable().noCollission().strength(0.2F).sound(SoundType.WEEPING_VINES)
                    .pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<net.minecraft.world.level.block.NetherSproutsBlock> HAIR = BLOCKS.registerBlock("hair",
            net.minecraft.world.level.block.NetherSproutsBlock::new, netherPlantProperties(MapColor.COLOR_RED));
    public static final DeferredBlock<NetherDoublePlantBlock> EYEBULB = BLOCKS.registerBlock("eyebulb",
            NetherDoublePlantBlock::new, netherPlantProperties(MapColor.COLOR_RED).lightLevel(state -> 6));
    // Short version of the eyebulb (one block): same stalk, no extra length.
    public static final DeferredBlock<net.minecraft.world.level.block.NetherSproutsBlock> SMALL_EYEBULB = BLOCKS.registerBlock("small_eyebulb",
            net.minecraft.world.level.block.NetherSproutsBlock::new, netherPlantProperties(MapColor.COLOR_RED).lightLevel(state -> 5));

    // Carnal Heap undergrowth: skin ground and body-part plants (textures recoloured from packs).
    public static final DeferredBlock<Block> SKIN = BLOCKS.registerBlock("skin",
            Block::new, fleshProperties().sound(SoundType.NYLIUM));
    public static final DeferredBlock<net.minecraft.world.level.block.NetherSproutsBlock> NERVES = BLOCKS.registerBlock("nerves",
            net.minecraft.world.level.block.NetherSproutsBlock::new, netherPlantProperties(MapColor.COLOR_RED));
    public static final DeferredBlock<net.minecraft.world.level.block.NetherSproutsBlock> HEART = BLOCKS.registerBlock("heart",
            net.minecraft.world.level.block.NetherSproutsBlock::new, netherPlantProperties(MapColor.COLOR_RED));
    public static final DeferredBlock<net.minecraft.world.level.block.NetherSproutsBlock> CAPILLARIES = BLOCKS.registerBlock("capillaries",
            net.minecraft.world.level.block.NetherSproutsBlock::new, netherPlantProperties(MapColor.COLOR_RED));
    public static final DeferredBlock<net.minecraft.world.level.block.NetherSproutsBlock> ARTERIES = BLOCKS.registerBlock("arteries",
            net.minecraft.world.level.block.NetherSproutsBlock::new, netherPlantProperties(MapColor.COLOR_RED));

    private static BlockBehaviour.Properties fleshProperties() {
        return BlockBehaviour.Properties.of()
                .mapColor(MapColor.COLOR_RED)
                .instrument(NoteBlockInstrument.BASEDRUM)
                .requiresCorrectToolForDrops()
                .strength(0.4F)
                .sound(SoundType.NETHERRACK);
    }

    // --- Edenweed: a shrub that grows at the roots of the Hallowed Grove's Rowanwood trees (see RowanwoodTreePiece) and
    // regrows when picked. Not an item: it is found, not planted. The drying rack turns its buds into Dried Edenweed. ---
    public static final DeferredBlock<EdenweedBushBlock> EDENWEED_BUSH = BLOCKS.registerBlock("edenweed_bush",
            EdenweedBushBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.PLANT)
                    .noCollission()
                    .randomTicks()
                    .instabreak()
                    .sound(SoundType.SWEET_BERRY_BUSH)
                    .pushReaction(PushReaction.DESTROY));

    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.BenchBlock> BENCH = BLOCKS.registerBlock("bench",
            dev.zsskayr.merlins_inferno.block.BenchBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).strength(2.0F, 3.0F).sound(SoundType.WOOD).noOcclusion());

    /** Where Circle 2 armour is upgraded: see block.ArtificersTableBlock. */
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.ArtificersTableBlock> ARTIFICERS_TABLE = BLOCKS.registerBlock("artificers_table",
            dev.zsskayr.merlins_inferno.block.ArtificersTableBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD).instrument(NoteBlockInstrument.BASS).strength(2.5F).sound(SoundType.WOOD).noOcclusion()
                    .pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK));

    public static final DeferredBlock<DryingRackBlock> DRYING_RACK = BLOCKS.registerBlock("drying_rack",
            DryingRackBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.WOOD)
                    .instrument(NoteBlockInstrument.BASS)
                    .strength(1.0F)
                    .sound(SoundType.WOOD)
                    .noOcclusion()
                    .ignitedByLava());

    // Covenant Stones (covenant.Covenants): unbreakable monoliths three blocks tall, one per route, at the Covenant shrines.
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.CovenantStoneBlock> INFERNAL_COVENANT_STONE = BLOCKS.registerBlock("infernal_covenant_stone",
            props -> new dev.zsskayr.merlins_inferno.block.CovenantStoneBlock(dev.zsskayr.merlins_inferno.event.RouteHome.Route.INFERNAL, props),
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).noLootTable()
                    .lightLevel(dev.zsskayr.merlins_inferno.block.CovenantStoneBlock::light).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).sound(SoundType.STONE));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.CovenantStoneBlock> MUNDANE_COVENANT_STONE = BLOCKS.registerBlock("mundane_covenant_stone",
            props -> new dev.zsskayr.merlins_inferno.block.CovenantStoneBlock(dev.zsskayr.merlins_inferno.event.RouteHome.Route.MUNDANE, props),
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).noLootTable()
                    .lightLevel(dev.zsskayr.merlins_inferno.block.CovenantStoneBlock::light).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).sound(SoundType.STONE));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.CovenantStoneBlock> ANGELIC_COVENANT_STONE = BLOCKS.registerBlock("angelic_covenant_stone",
            props -> new dev.zsskayr.merlins_inferno.block.CovenantStoneBlock(dev.zsskayr.merlins_inferno.event.RouteHome.Route.ANGELICAL, props),
            BlockBehaviour.Properties.of().mapColor(MapColor.STONE).strength(-1.0F, 3600000.0F).noLootTable()
                    .lightLevel(dev.zsskayr.merlins_inferno.block.CovenantStoneBlock::light).noOcclusion().pushReaction(net.minecraft.world.level.material.PushReaction.BLOCK).sound(SoundType.STONE));
    /** The placed Pandora Box (GeckoLib-animated lid). Its item is {@code ModItems.PANDORA_BOX}. */
    public static final DeferredBlock<PandoraBoxBlock> PANDORA_BOX = BLOCKS.registerBlock("pandora_box",
            PandoraBoxBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .strength(3.0F, 1200.0F)
                    .sound(SoundType.METAL)
                    .noOcclusion());

    // Chain dyed with Nether Wart - same behaviour as the vanilla one.
    public static final DeferredBlock<ChainBlock> RED_CHAIN = BLOCKS.registerBlock("red_chain",
            ChainBlock::new, BlockBehaviour.Properties.ofFullCopy(Blocks.CHAIN));

    // --- Black nylium, the third nylium: joins the minecraft:nylium tag (roots/fungi grow on it, see
    // NetherPlants) and grows this mod's own plants under bonemeal. ---
    public static final DeferredBlock<BlackNyliumBlock> BLACK_NYLIUM = BLOCKS.registerBlock("black_nylium",
            BlackNyliumBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops()
                    .strength(0.4F)
                    .sound(SoundType.NYLIUM)
                    .randomTicks());

    // Black nylium's twin over Blightstone, the ground of the Oblivion: it turns back into Blightstone, not netherrack.
    public static final DeferredBlock<BlightstoneNyliumBlock> BLIGHTSTONE_NYLIUM = BLOCKS.registerBlock("blightstone_nylium",
            BlightstoneNyliumBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK)
                    .instrument(NoteBlockInstrument.BASEDRUM)
                    .requiresCorrectToolForDrops()
                    .strength(0.4F)
                    .sound(SoundType.NYLIUM)
                    .randomTicks());

    // --- The Oblivion Forest's fungus: crimson's stem and wart block in black, plus black roots (see TallFungusFeature). ---
    public static final DeferredBlock<net.minecraft.world.level.block.RotatedPillarBlock> BLACK_STEM = BLOCKS.registerBlock("black_stem",
            net.minecraft.world.level.block.RotatedPillarBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).instrument(NoteBlockInstrument.BASS).strength(2.0F).sound(SoundType.STEM));
    public static final DeferredBlock<Block> BLACK_WART_BLOCK = BLOCKS.registerBlock("black_wart_block",
            Block::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_BLACK).strength(1.0F).sound(SoundType.WART_BLOCK));
    public static final DeferredBlock<net.minecraft.world.level.block.RootsBlock> BLACK_ROOTS = BLOCKS.registerBlock("black_roots",
            net.minecraft.world.level.block.RootsBlock::new, netherPlantProperties(MapColor.COLOR_BLACK));

    // Planted by bonemeal into the Oblivion Forest's tall fungus (worldgen/configured_feature/tall_black_fungus.json).
    public static final DeferredBlock<net.minecraft.world.level.block.FungusBlock> BLACK_FUNGUS = BLOCKS.registerBlock("black_fungus",
            props -> new dev.zsskayr.merlins_inferno.block.BlackFungusBlock(net.minecraft.resources.ResourceKey.create(
                    net.minecraft.core.registries.Registries.CONFIGURED_FEATURE,
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath("merlins_inferno", "tall_black_fungus")),
                    BLACK_NYLIUM.get(), props),
            netherPlantProperties(MapColor.COLOR_BLACK).lightLevel(state -> 3));
    // Short black grass (the texture was already in the pack as black_nylium_grass.png); the low plant of the undergrowth.
    public static final DeferredBlock<net.minecraft.world.level.block.NetherSproutsBlock> BLACK_GRASS = BLOCKS.registerBlock("black_grass",
            net.minecraft.world.level.block.NetherSproutsBlock::new, netherPlantProperties(MapColor.COLOR_BLACK));
    public static final DeferredBlock<net.minecraft.world.level.block.NetherSproutsBlock> BLACK_SPROUTS = BLOCKS.registerBlock("black_sprouts",
            net.minecraft.world.level.block.NetherSproutsBlock::new, netherPlantProperties(MapColor.COLOR_BLACK));

    // Black vines: weeping vines in black, hanging under the Oblivion Forest's fungus; and a shroomlight of the Oblivion.
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.BlackVinesBlock> BLACK_VINES = BLOCKS.registerBlock("black_vines",
            dev.zsskayr.merlins_inferno.block.BlackVinesBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).randomTicks().noCollission().instabreak()
                    .sound(SoundType.WEEPING_VINES).pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.BlackVinesPlantBlock> BLACK_VINES_PLANT = BLOCKS.registerBlock("black_vines_plant",
            dev.zsskayr.merlins_inferno.block.BlackVinesPlantBlock::new, BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_BLACK).noCollission().instabreak()
                    .sound(SoundType.WEEPING_VINES).pushReaction(PushReaction.DESTROY));
    public static final DeferredBlock<Block> OBLIVION_SHROOMLIGHT = BLOCKS.registerBlock("oblivion_shroomlight",
            SoulShroomlightBlock::new, BlockBehaviour.Properties.of().mapColor(MapColor.COLOR_LIGHT_BLUE).strength(1.0F)
                    .sound(SoundType.SHROOMLIGHT).lightLevel(state -> 12));

    public static final DeferredBlock<NetherDoublePlantBlock> TALL_CRIMSON_ROOTS = BLOCKS.registerBlock("tall_crimson_roots",
            NetherDoublePlantBlock::new, netherPlantProperties(MapColor.COLOR_RED));
    public static final DeferredBlock<NetherDoublePlantBlock> TALL_BLACK_GRASS = BLOCKS.registerBlock("tall_black_grass",
            NetherDoublePlantBlock::new, netherPlantProperties(MapColor.COLOR_BLACK));
    public static final DeferredBlock<NetherFlowerBlock> LUST_FLOWER = BLOCKS.registerBlock("lust_flower",
            props -> new NetherFlowerBlock(MobEffects.DAMAGE_BOOST, 6.0F, props), BlockBehaviour.Properties.of()
                    .mapColor(MapColor.COLOR_RED)
                    .noCollission()
                    .instabreak()
                    .sound(SoundType.GRASS)
                    .offsetType(BlockBehaviour.OffsetType.XZ)
                    .pushReaction(PushReaction.DESTROY));

    private static BlockBehaviour.Properties cascadeLeavesProperties(MapColor color) {
        return BlockBehaviour.Properties.of()
                .mapColor(color).strength(0.2F).randomTicks().sound(SoundType.GRASS).noOcclusion()
                .isValidSpawn((state, level, pos, type) -> false)
                .isSuffocating((state, level, pos) -> false)
                .isViewBlocking((state, level, pos) -> false)
                .ignitedByLava().pushReaction(PushReaction.DESTROY)
                .isRedstoneConductor((state, level, pos) -> false);
    }

    private static BlockBehaviour.Properties netherPlantProperties(MapColor color) {
        return BlockBehaviour.Properties.of()
                .mapColor(color)
                .replaceable()
                .noCollission()
                .instabreak()
                .sound(SoundType.ROOTS)
                .offsetType(BlockBehaviour.OffsetType.XZ)
                .pushReaction(PushReaction.DESTROY);
    }

    private ModBlocks() {
    }

    /** The walls a Boreal Wyvern raises. No blast moves them and a pick hardly does; they go by themselves (see BorealIceBlock). */
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.BorealIceBlock> BOREAL_ICE = BLOCKS.registerBlock("boreal_ice",
            dev.zsskayr.merlins_inferno.block.BorealIceBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.ICE).instrument(NoteBlockInstrument.CHIME).strength(50, 3600000).requiresCorrectToolForDrops()
                    .friction(.98F).sound(SoundType.GLASS).noOcclusion().noLootTable().pushReaction(PushReaction.BLOCK)
                    .isValidSpawn((state, level, pos, type) -> false).isRedstoneConductor((state, level, pos) -> false));

    /** The mark of a Solstice's fire on whatever it struck; it cools and is gone by itself (see SolarScorchBlock). */
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.SolarScorchBlock> SOLAR_SCORCH = BLOCKS.registerBlock("solar_scorch",
            dev.zsskayr.merlins_inferno.block.SolarScorchBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).replaceable().noCollission().noOcclusion().instabreak().sound(SoundType.BASALT).noLootTable()
                    .pushReaction(PushReaction.DESTROY).lightLevel(state -> switch (state.getValue(dev.zsskayr.merlins_inferno.block.BreathMarkBlock.STAGE)) { case FRESH -> state.getValue(dev.zsskayr.merlins_inferno.block.SolarScorchBlock.FLAMES) ? 14 : 9; case FADING -> state.getValue(dev.zsskayr.merlins_inferno.block.SolarScorchBlock.FLAMES) ? 12 : 3; case LAST -> 0; })
                    .emissiveRendering((state, level, pos) -> dev.zsskayr.merlins_inferno.block.BreathMarkBlock.active(state)));
    /** Stone that fire has melted, until it is stone again (see MoltenStoneBlock). */
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.MoltenStoneBlock> MOLTEN_STONE = BLOCKS.registerBlock("molten_stone",
            dev.zsskayr.merlins_inferno.block.MoltenStoneBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.NETHER).instrument(NoteBlockInstrument.BASEDRUM).strength(1.5F, 6).requiresCorrectToolForDrops().noLootTable()
                    .lightLevel(state -> 3).isValidSpawn((state, level, pos, type) -> type.fireImmune()).hasPostProcess((state, level, pos) -> true)
                    .emissiveRendering((state, level, pos) -> true).pushReaction(PushReaction.BLOCK));

    /** The mark of a Boreal's breath on whatever it struck; it melts and is gone by itself (see BorealFrostBlock). */
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.BorealFrostBlock> BOREAL_FROST = BLOCKS.registerBlock("boreal_frost",
            dev.zsskayr.merlins_inferno.block.BorealFrostBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.NONE).replaceable().noCollission().noOcclusion().instabreak().sound(SoundType.GLASS).noLootTable().pushReaction(PushReaction.DESTROY));
    /** Water that it froze over, until it is water again (see ThinIceBlock). */
    public static final DeferredBlock<dev.zsskayr.merlins_inferno.block.ThinIceBlock> THIN_ICE = BLOCKS.registerBlock("thin_ice",
            dev.zsskayr.merlins_inferno.block.ThinIceBlock::new,
            BlockBehaviour.Properties.of().mapColor(MapColor.ICE).friction(.98F).strength(.5F).sound(SoundType.GLASS).noOcclusion().noLootTable()
                    .isValidSpawn((state, level, pos, type) -> type == net.minecraft.world.entity.EntityType.POLAR_BEAR).isRedstoneConductor((state, level, pos) -> false).pushReaction(PushReaction.BLOCK));

    /** Magma from the Oblivion's soul deltas; burns like magma. */
    public static final DeferredBlock<net.minecraft.world.level.block.MagmaBlock> SOUL_MAGMA = BLOCKS.registerBlock("soul_magma",
            net.minecraft.world.level.block.MagmaBlock::new,
            BlockBehaviour.Properties.ofFullCopy(Blocks.MAGMA_BLOCK).mapColor(MapColor.COLOR_CYAN));

    public static void register(IEventBus modEventBus) {
        // The Eldren material was named Paragonium until v0.0.26-alpha: keep the blocks already placed in players' worlds.
        for (String id : new String[]{"ore", "block"}) {
            BLOCKS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "paragonium_" + id),
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "eldren_" + id));
        }
        BLOCKS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "raw_paragonium_block"), RAW_ELDREN_BLOCK.getId());
        // Eldren was named Paragon until v0.0.26-alpha. These go away when the Circle 3 Paragon takes the old ids.
        for (String id : new String[]{"paragon_ore", "deepslate_paragon_ore", "raw_paragon_block", "paragon_block"}) {
            BLOCKS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, id),
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, id.replace("paragon", "eldren")));
        }
        // The Church Tombstone gave way to the Gloommire tombs: the ones already in players' worlds become small tombs.
        BLOCKS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "church_tombstone"), SMALL_TOMB.getId());
        // The pebbles of the Evergarden's rivers became plain gravel, which only looks like them under water.
        for (String look : new String[]{"", "mossy_", "murky_", "pale_", "dark_"}) {
            BLOCKS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, look + "river_pebbles"),
                    net.minecraft.resources.ResourceLocation.withDefaultNamespace("gravel"));
        }
        BLOCKS.register(modEventBus);
    }
}
