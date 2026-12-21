package dev.zsskayr.merlins_inferno.worldgen.structure;

import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import dev.zsskayr.merlins_inferno.registry.ModStructureTypes;

/**
 * Downreach, the central tower of the trench tunnels, as a name for {@code /locate}. Oblivion's generator builds the towers with the
 * terrain and answers where the nearest one stands; this structure never builds anything itself.
 */
public final class TrenchTowerStructure extends Structure {
    public static final MapCodec<TrenchTowerStructure> CODEC = simpleCodec(TrenchTowerStructure::new);

    public TrenchTowerStructure(Structure.StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        return Optional.empty();
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.TRENCH_TOWER.get();
    }
}
