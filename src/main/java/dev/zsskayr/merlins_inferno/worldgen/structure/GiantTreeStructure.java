package dev.zsskayr.merlins_inferno.worldgen.structure;

import java.util.Locale;
import java.util.Optional;

import com.mojang.serialization.Codec;
import com.mojang.serialization.MapCodec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureType;

import dev.zsskayr.merlins_inferno.registry.ModStructureTypes;
import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.GiantTree;

/**
 * A monumental tree of the Evergarden, 40 to 85 blocks tall: a landmark, not a forest. It is a structure so that its
 * structure set spaces the trees apart and {@code /locate} finds them, and so that it never grows from a sapling.
 * The shape is built in code ({@link GiantTree}) from the family named in the JSON:
 * {@code {"type": "merlins_inferno:giant_tree", "kind": "oak", ...}}.
 */
public class GiantTreeStructure extends Structure {
    private static final Codec<GiantTree.Kind> KIND = Codec.STRING.xmap(s -> GiantTree.Kind.valueOf(s.toUpperCase(Locale.ROOT)),
            k -> k.name().toLowerCase(Locale.ROOT));
    public static final MapCodec<GiantTreeStructure> CODEC = RecordCodecBuilder.mapCodec(instance -> instance.group(
            settingsCodec(instance), KIND.fieldOf("kind").forGetter(s -> s.kind)
    ).apply(instance, GiantTreeStructure::new));

    /** The ground under the trunk may not differ by more than this between the foot and the points around it. */
    private static final int MAX_UNEVENNESS = 5;
    private static final int FOOT = 7;

    private final GiantTree.Kind kind;

    public GiantTreeStructure(Structure.StructureSettings settings, GiantTree.Kind kind) {
        super(settings);
        this.kind = kind;
    }

    @Override
    public Optional<Structure.GenerationStub> findGenerationPoint(Structure.GenerationContext context) {
        ChunkPos chunkPos = context.chunkPos();
        int x = chunkPos.getMiddleBlockX(), z = chunkPos.getMiddleBlockZ();
        int ground = height(context, x, z);
        if (ground <= context.chunkGenerator().getSeaLevel() + 1 || ground + kind.maxHeight() >= context.heightAccessor().getMaxBuildHeight()) {
            return Optional.empty();
        }
        for (int[] d : new int[][] {{FOOT, 0}, {-FOOT, 0}, {0, FOOT}, {0, -FOOT}}) {
            // WORLD_SURFACE sees water where OCEAN_FLOOR does not: a foot in a river or lake is refused
            if (Math.abs(height(context, x + d[0], z + d[1]) - ground) > MAX_UNEVENNESS
                    || surface(context, x + d[0], z + d[1]) != height(context, x + d[0], z + d[1])) {
                return Optional.empty();
            }
        }
        BlockPos foot = new BlockPos(x, ground, z);
        long seed = context.seed() ^ chunkPos.toLong() * 0x9E3779B97F4A7C15L;
        return Optional.of(new Structure.GenerationStub(foot, builder -> builder.addPiece(new GiantTreePiece(kind, seed, foot))));
    }

    private static int height(Structure.GenerationContext context, int x, int z) {
        return context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState());
    }

    private static int surface(Structure.GenerationContext context, int x, int z) {
        return context.chunkGenerator().getBaseHeight(x, z, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.GIANT_TREE.get();
    }
}
