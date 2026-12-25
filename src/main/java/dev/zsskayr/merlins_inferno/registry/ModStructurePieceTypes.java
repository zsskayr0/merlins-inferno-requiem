package dev.zsskayr.merlins_inferno.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.worldgen.structure.DruidSanctuaryPiece;
import dev.zsskayr.merlins_inferno.worldgen.structure.AncientBattlefieldPiece;
import dev.zsskayr.merlins_inferno.worldgen.structure.AncientBattlefieldScrubPiece;
import dev.zsskayr.merlins_inferno.worldgen.structure.RowanwoodTreePiece;
import dev.zsskayr.merlins_inferno.worldgen.structure.SacredChurchPiece;
import dev.zsskayr.merlins_inferno.worldgen.structure.GeodeFortPiece;
import dev.zsskayr.merlins_inferno.worldgen.structure.GiantGeodePiece;

/** Custom {@code StructurePieceType}s this mod adds. */
public final class ModStructurePieceTypes {
    public static final DeferredRegister<StructurePieceType> STRUCTURE_PIECE_TYPES =
            DeferredRegister.create(Registries.STRUCTURE_PIECE, Merlins_inferno.MODID);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> ROWANWOOD_TREE = STRUCTURE_PIECE_TYPES.register("rowanwood_tree",
            () -> (StructurePieceType.StructureTemplateType) RowanwoodTreePiece::new);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> DRUID_SANCTUARY = STRUCTURE_PIECE_TYPES.register("druid_sanctuary",
            () -> (StructurePieceType) (context, tag) -> new DruidSanctuaryPiece(tag));

    public static final DeferredHolder<StructurePieceType, StructurePieceType> SACRED_CHURCH = STRUCTURE_PIECE_TYPES.register("sacred_church",
            () -> (StructurePieceType.StructureTemplateType) SacredChurchPiece::new);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> ANCIENT_BATTLEFIELD = STRUCTURE_PIECE_TYPES.register("ancient_battlefield",
            () -> (StructurePieceType.StructureTemplateType) AncientBattlefieldPiece::new);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> ANCIENT_BATTLEFIELD_SCRUB = STRUCTURE_PIECE_TYPES.register("ancient_battlefield_scrub",
            () -> (StructurePieceType) (context, tag) -> new AncientBattlefieldScrubPiece(tag));

    public static final DeferredHolder<StructurePieceType, StructurePieceType> GRAVEYARD = STRUCTURE_PIECE_TYPES.register("graveyard",
            () -> (StructurePieceType) (context, tag) -> new dev.zsskayr.merlins_inferno.worldgen.structure.GraveyardPiece(tag));

    public static final DeferredHolder<StructurePieceType, StructurePieceType> GEODE_FORT = STRUCTURE_PIECE_TYPES.register("geode_fort",
            () -> (StructurePieceType) (context, tag) -> new GeodeFortPiece(tag));

    public static final DeferredHolder<StructurePieceType, StructurePieceType> GIANT_GEODE = STRUCTURE_PIECE_TYPES.register("giant_geode",
            () -> (StructurePieceType.StructureTemplateType) GiantGeodePiece::new);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> GIANT_TREE = STRUCTURE_PIECE_TYPES.register("giant_tree",
            () -> (StructurePieceType.ContextlessType) dev.zsskayr.merlins_inferno.worldgen.structure.GiantTreePiece::new);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> EMERALD_GROVE = STRUCTURE_PIECE_TYPES.register("emerald_grove",
            () -> (StructurePieceType.StructureTemplateType) dev.zsskayr.merlins_inferno.worldgen.structure.EmeraldGrovePiece::new);

    private ModStructurePieceTypes() {
    }

    public static final DeferredHolder<StructurePieceType, StructurePieceType> SOUL_CALDERA = STRUCTURE_PIECE_TYPES.register("soul_caldera",
            () -> (StructurePieceType) (context, tag) -> new dev.zsskayr.merlins_inferno.worldgen.structure.SoulCalderaPiece(tag));
    public static final DeferredHolder<StructurePieceType, StructurePieceType> HYDE_DEN = STRUCTURE_PIECE_TYPES.register("hyde_den",
            () -> (StructurePieceType.StructureTemplateType) dev.zsskayr.merlins_inferno.worldgen.structure.HydeDenPiece::new);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> DUNGEON_ROOM = STRUCTURE_PIECE_TYPES.register("dungeon_room",
            () -> (StructurePieceType.StructureTemplateType) dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonRoomPiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> DUNGEON_SURFACE = STRUCTURE_PIECE_TYPES.register("dungeon_surface",
            () -> (StructurePieceType.StructureTemplateType) dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonSurfacePiece::new);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> DUNGEON_STAIR = STRUCTURE_PIECE_TYPES.register("dungeon_stair",
            () -> (StructurePieceType) (context, tag) -> new dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonShapedPiece.Stair(tag));
    public static final DeferredHolder<StructurePieceType, StructurePieceType> DUNGEON_CORRIDOR = STRUCTURE_PIECE_TYPES.register("dungeon_corridor",
            () -> (StructurePieceType) (context, tag) -> new dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonShapedPiece.Corridor(tag));
    public static final DeferredHolder<StructurePieceType, StructurePieceType> DUNGEON_SEAL = STRUCTURE_PIECE_TYPES.register("dungeon_seal",
            () -> (StructurePieceType) (context, tag) -> new dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonShapedPiece.Seal(tag));

    public static final DeferredHolder<StructurePieceType, StructurePieceType> OBLIVION_SWORD = STRUCTURE_PIECE_TYPES.register("oblivion_sword",
            () -> (StructurePieceType.StructureTemplateType) dev.zsskayr.merlins_inferno.worldgen.structure.OblivionSwordPiece::new);

    public static final DeferredHolder<StructurePieceType, StructurePieceType> CIRCE_HOUSE = STRUCTURE_PIECE_TYPES.register("circe_house",
            () -> (StructurePieceType.StructureTemplateType) dev.zsskayr.merlins_inferno.worldgen.structure.CirceHousePiece::new);

    public static void register(IEventBus modEventBus) {
        STRUCTURE_PIECE_TYPES.register(modEventBus);
    }
}
