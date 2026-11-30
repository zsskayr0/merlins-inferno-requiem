package dev.zsskayr.merlins_inferno.worldgen.structure;

import java.util.List;
import java.util.Optional;

import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.zsskayr.merlins_inferno.registry.ModStructureTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Vec3i;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * The Gloommire's great willow and any other willow wider than a feature may write (about 80 by 96 blocks), so
 * they are placed as a structure, whole, across the chunks they cover. One is picked at random, its foot set into the
 * ground at the middle of the chunk the structure set picks, turned at random.
 */
public class GloommireWillowStructure extends Structure {
    public static final MapCodec<GloommireWillowStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            ResourceLocation.CODEC.listOf().fieldOf("templates").forGetter(s -> s.templates)
    ).apply(instance, GloommireWillowStructure::new));

    private final List<ResourceLocation> templates;

    public GloommireWillowStructure(StructureSettings settings, List<ResourceLocation> templates) {
        super(settings);
        this.templates = templates;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
        int ground = context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
        Rotation rotation = Rotation.getRandom(context.random());
        ResourceLocation template = templates.get(context.random().nextInt(templates.size()));
        Vec3i size = context.structureTemplateManager().getOrCreate(template).getSize();
        BlockPos pivot = new BlockPos(size.getX() / 2, 0, size.getZ() / 2);
        BlockPos pivotWorld = new BlockPos(x, ground - 1, z);
        BlockPos templatePos = pivotWorld.subtract(pivot);
        return Optional.of(new GenerationStub(pivotWorld, builder -> builder.addPiece(new EmeraldGrovePiece(
                context.structureTemplateManager(), template, templatePos, rotation, pivot, false))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.GLOOMMIRE_WILLOW.get();
    }
}
