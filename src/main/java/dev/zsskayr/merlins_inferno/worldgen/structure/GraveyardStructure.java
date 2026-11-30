package dev.zsskayr.merlins_inferno.worldgen.structure;

import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

import dev.zsskayr.merlins_inferno.registry.ModStructureTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

/**
 * The Gloommire's burial grounds: an old walled graveyard with a mausoleum over a crypt ({@code large}), or a few
 * graves left alone in the woods ({@code large = false}). Everything is laid out by {@link GraveyardPiece} from one
 * seed, following the ground column by column.
 */
public class GraveyardStructure extends Structure {
    public static final MapCodec<GraveyardStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance),
            Codec.BOOL.fieldOf("large").forGetter(s -> s.large)
    ).apply(instance, GraveyardStructure::new));

    private final boolean large;

    public GraveyardStructure(StructureSettings settings, boolean large) {
        super(settings);
        this.large = large;
    }

    @Override
    protected Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        int x = context.chunkPos().getMiddleBlockX(), z = context.chunkPos().getMiddleBlockZ();
        int ground = context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
        int surface = context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
        if (surface - ground > 1) {
            return Optional.empty(); // not in standing water
        }
        long seed = context.random().nextLong();
        return Optional.of(new GenerationStub(new BlockPos(x, ground, z),
                builder -> builder.addPiece(new GraveyardPiece(x, ground, z, large, seed))));
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.GRAVEYARD.get();
    }
}
