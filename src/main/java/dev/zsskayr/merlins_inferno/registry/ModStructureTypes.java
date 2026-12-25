package dev.zsskayr.merlins_inferno.registry;

import net.minecraft.core.registries.Registries;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.worldgen.structure.DruidSanctuaryStructure;
import dev.zsskayr.merlins_inferno.worldgen.structure.AncientBattlefieldStructure;
import dev.zsskayr.merlins_inferno.worldgen.structure.RowanwoodTreeStructure;
import dev.zsskayr.merlins_inferno.worldgen.structure.SacredChurchStructure;
import dev.zsskayr.merlins_inferno.worldgen.structure.GeodeFortStructure;
import dev.zsskayr.merlins_inferno.worldgen.structure.GiantGeodeStructure;

/**
 * Custom {@code StructureType}s this mod adds (code-registered, unlike {@code Structure}s
 * themselves which are datapack entries built by {@code ModStructureProvider}).
 * <p>
 * This exists so Rowanwood is a real vanilla {@code Structure} (with its own {@code StructureSet}
 * for spacing) instead of a decoration {@code Feature} - the only way to make it findable with
 * {@code /locate}, which only knows about the structure registry.
 */
public final class ModStructureTypes {
    public static final DeferredRegister<StructureType<?>> STRUCTURE_TYPES = DeferredRegister.create(Registries.STRUCTURE_TYPE, Merlins_inferno.MODID);

    public static final DeferredHolder<StructureType<?>, StructureType<RowanwoodTreeStructure>> ROWANWOOD_TREE =
            STRUCTURE_TYPES.register("rowanwood_tree", () -> () -> RowanwoodTreeStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<DruidSanctuaryStructure>> DRUID_SANCTUARY =
            STRUCTURE_TYPES.register("druid_sanctuary", () -> () -> DruidSanctuaryStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<SacredChurchStructure>> SACRED_CHURCH =
            STRUCTURE_TYPES.register("sacred_church", () -> () -> SacredChurchStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<AncientBattlefieldStructure>> ANCIENT_BATTLEFIELD =
            STRUCTURE_TYPES.register("ancient_battlefield", () -> () -> AncientBattlefieldStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<GeodeFortStructure>> GEODE_FORT =
            STRUCTURE_TYPES.register("geode_fort", () -> () -> GeodeFortStructure.CODEC);

    public static final DeferredHolder<StructureType<?>, StructureType<GiantGeodeStructure>> GIANT_GEODE =
            STRUCTURE_TYPES.register("giant_geode", () -> () -> GiantGeodeStructure.CODEC);

    private ModStructureTypes() {
    }

    public static final DeferredHolder<StructureType<?>, StructureType<dev.zsskayr.merlins_inferno.worldgen.structure.SoulCalderaStructure>> SOUL_CALDERA =
            STRUCTURE_TYPES.register("soul_caldera", () -> () -> dev.zsskayr.merlins_inferno.worldgen.structure.SoulCalderaStructure.CODEC);

    /** A wild Hyde's den, pasted from a small, medium or large template (see HydeDenStructure). */
    public static final DeferredHolder<StructureType<?>, StructureType<dev.zsskayr.merlins_inferno.worldgen.structure.HydeDenStructure>> HYDE_DEN =
            STRUCTURE_TYPES.register("hyde_den", () -> () -> dev.zsskayr.merlins_inferno.worldgen.structure.HydeDenStructure.CODEC);

    /** The Evergarden's monumental trees; the family comes from the structure's JSON. */
    public static final DeferredHolder<StructureType<?>, StructureType<dev.zsskayr.merlins_inferno.worldgen.structure.GiantTreeStructure>> GIANT_TREE =
            STRUCTURE_TYPES.register("giant_tree", () -> () -> dev.zsskayr.merlins_inferno.worldgen.structure.GiantTreeStructure.CODEC);

    /** The Emerald Grove's trees and ruins, laid out together (see EmeraldGroveStructure). */
    public static final DeferredHolder<StructureType<?>, StructureType<dev.zsskayr.merlins_inferno.worldgen.structure.EmeraldGroveStructure>> EMERALD_GROVE =
            STRUCTURE_TYPES.register("emerald_grove", () -> () -> dev.zsskayr.merlins_inferno.worldgen.structure.EmeraldGroveStructure.CODEC);
    /** The Gloommire's graveyards and lone graves (see GraveyardStructure). */
    public static final DeferredHolder<StructureType<?>, StructureType<dev.zsskayr.merlins_inferno.worldgen.structure.GraveyardStructure>> GRAVEYARD =
            STRUCTURE_TYPES.register("graveyard", () -> () -> dev.zsskayr.merlins_inferno.worldgen.structure.GraveyardStructure.CODEC);
    /** The Gloommire's great willow, too wide for a feature (see GloommireWillowStructure). */
    public static final DeferredHolder<StructureType<?>, StructureType<dev.zsskayr.merlins_inferno.worldgen.structure.GloommireWillowStructure>> GLOOMMIRE_WILLOW =
            STRUCTURE_TYPES.register("gloommire_willow", () -> () -> dev.zsskayr.merlins_inferno.worldgen.structure.GloommireWillowStructure.CODEC);

    /** Template dungeons planned by {@code worldgen.dungeon.DungeonPlanner} from a datapack profile (Gloommire catacombs first). */
    public static final DeferredHolder<StructureType<?>, StructureType<dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonStructure>> DUNGEON =
            STRUCTURE_TYPES.register("dungeon", () -> () -> dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonStructure.CODEC);

    /** Andras' sword in Oblivion, at the coordinates of an Ancient Battlefield's portal (see OblivionSwords). */
    public static final DeferredHolder<StructureType<?>, StructureType<dev.zsskayr.merlins_inferno.worldgen.structure.OblivionSwordStructure>> OBLIVION_SWORD =
            STRUCTURE_TYPES.register("oblivion_sword", () -> () -> dev.zsskayr.merlins_inferno.worldgen.structure.OblivionSwordStructure.CODEC);

    /** Downreach, the trench tunnels' central tower: a name for /locate, built by Oblivion's own generator. */
    public static final DeferredHolder<StructureType<?>, StructureType<dev.zsskayr.merlins_inferno.worldgen.structure.TrenchTowerStructure>> TRENCH_TOWER =
            STRUCTURE_TYPES.register("downreach", () -> () -> dev.zsskayr.merlins_inferno.worldgen.structure.TrenchTowerStructure.CODEC);

    /** Circe's house in the Hallowed Grove (see CirceHouseStructure). */
    public static final DeferredHolder<StructureType<?>, StructureType<dev.zsskayr.merlins_inferno.worldgen.structure.CirceHouseStructure>> CIRCE_HOUSE =
            STRUCTURE_TYPES.register("circe_house", () -> () -> dev.zsskayr.merlins_inferno.worldgen.structure.CirceHouseStructure.CODEC);

    public static void register(IEventBus modEventBus) {
        STRUCTURE_TYPES.register(modEventBus);
    }
}
