package dev.zsskayr.merlins_inferno.worldgen.wildnest;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.pieces.StructurePieceType;
import net.minecraft.world.level.levelgen.structure.placement.StructurePlacementType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

/** What the wild nests of the wyverns add to the game's registers. */
public final class WildNestContent {
    private static final DeferredRegister<StructurePlacementType<?>> PLACEMENTS = DeferredRegister.create(Registries.STRUCTURE_PLACEMENT, Merlins_inferno.MODID);
    private static final DeferredRegister<StructureType<?>> STRUCTURES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Merlins_inferno.MODID);
    private static final DeferredRegister<StructurePieceType> PIECES = DeferredRegister.create(Registries.STRUCTURE_PIECE, Merlins_inferno.MODID);

    public static final DeferredHolder<StructurePlacementType<?>, StructurePlacementType<WildNestPlacement>> PLACEMENT = PLACEMENTS.register("wild_nests", () -> () -> WildNestPlacement.CODEC);
    public static final DeferredHolder<StructureType<?>, StructureType<WildNestStructure>> STRUCTURE = STRUCTURES.register("wild_nest", () -> () -> WildNestStructure.CODEC);
    public static final DeferredHolder<StructurePieceType, StructurePieceType> PIECE = PIECES.register("wild_nest", () -> (StructurePieceType.ContextlessType) WildNestPiece::new);

    private WildNestContent() {}

    public static void register(IEventBus bus) {
        PLACEMENTS.register(bus);
        STRUCTURES.register(bus);
        PIECES.register(bus);
    }
}
