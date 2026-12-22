package dev.zsskayr.merlins_inferno.worldgen.structure;

import java.util.Optional;

import com.mojang.serialization.MapCodec;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.level.levelgen.NoiseBasedChunkGenerator;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.neoforged.neoforge.server.ServerLifecycleHooks;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.portal.OblivionSwords;
import dev.zsskayr.merlins_inferno.registry.ModStructureTypes;

/**
 * Andras' sword in Oblivion, at the coordinates of an Ancient Battlefield's portal in the Nether (see {@link OblivionSwords}): the
 * same sword travel raises, so that it is already there when Oblivion is generated. It shares the island's placement, so it
 * starts from the same chunks, and takes its place from the Nether's own generator.
 */
public final class OblivionSwordStructure extends Structure {
    public static final MapCodec<OblivionSwordStructure> CODEC = simpleCodec(OblivionSwordStructure::new);

    public OblivionSwordStructure(Structure.StructureSettings settings) {
        super(settings);
    }

    @Override
    public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        if (!(context.chunkGenerator() instanceof NoiseBasedChunkGenerator noise)
                || !noise.generatorSettings().is(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "oblivion"))) {
            return Optional.empty();
        }
        MinecraftServer server = ServerLifecycleHooks.getCurrentServer();
        if (server == null) {
            return Optional.empty();
        }
        var templates = context.structureTemplateManager();
        return OblivionSwords.plan(server, context.chunkPos(), context.chunkGenerator(), context.heightAccessor(), context.randomState(), templates)
                .map(plan -> new Structure.GenerationStub(plan.origin().offset(6, 1, 1),
                        builder -> builder.addPiece(new OblivionSwordPiece(templates, plan.origin(), plan.nether(), plan.exit()))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.OBLIVION_SWORD.get();
    }
}
