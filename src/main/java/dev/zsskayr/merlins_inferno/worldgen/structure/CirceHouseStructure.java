package dev.zsskayr.merlins_inferno.worldgen.structure;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;

import com.mojang.serialization.MapCodec;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.circe.CirceHouse;
import dev.zsskayr.merlins_inferno.registry.ModStructureTypes;
import dev.zsskayr.merlins_inferno.worldgen.ModStructureSets;
import net.minecraft.core.BlockPos;
import net.minecraft.core.QuartPos;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.level.levelgen.structure.StructureSet;
import net.minecraft.world.level.levelgen.structure.StructureType;
import net.minecraft.world.level.levelgen.structure.placement.RandomSpreadStructurePlacement;

/**
 * Circe's house in the Hallowed Grove (see {@link CirceHousePiece}). Grounds this wide seldom fit where a start chunk
 * happens to fall, and the road to the Second Circle goes through her, so the spots up to {@link #RINGS} chunks round it
 * are tried as well, nearest first: dry, even enough, all of it in the Grove, and clear of other structures.
 */
public class CirceHouseStructure extends Structure {
    public static final MapCodec<CirceHouseStructure> CODEC = simpleCodec(CirceHouseStructure::new);

    private static final int RINGS = 2, MAX_UNEVENNESS = 9;
    private static final List<int[]> SPOTS = spots(), SAMPLES = samples();

    /** Another structure's set, and how many blocks to keep between its middle and the house's. */
    private record Neighbour(ResourceKey<StructureSet> set, int apart) {}
    private static final List<Neighbour> NEIGHBOURS = List.of(
            new Neighbour(ModStructureSets.DRUID_SANCTUARY, 50),
            new Neighbour(ModStructureSets.ROWANWOOD_TREE, 80),
            new Neighbour(ResourceKey.create(Registries.STRUCTURE_SET, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "covenant_shrine_overworld")), 60),
            new Neighbour(ResourceKey.create(Registries.STRUCTURE_SET, ResourceLocation.withDefaultNamespace("villages")), 100));

    public CirceHouseStructure(Structure.StructureSettings settings) {
        super(settings);
    }

    private static List<int[]> spots() {
        List<int[]> spots = new ArrayList<>();
        for (int x = -RINGS; x <= RINGS; x++) for (int z = -RINGS; z <= RINGS; z++) spots.add(new int[] {x * 16, z * 16});
        spots.sort(Comparator.comparingInt(s -> s[0] * s[0] + s[1] * s[1]));
        return spots;
    }

    /** The middle, then the rim, where a bad spot shows first, then halfway. */
    private static List<int[]> samples() {
        List<int[]> samples = new ArrayList<>(List.of(new int[] {0, 0}));
        for (int[] ring : new int[][] {{CirceHousePiece.RADIUS, 12}, {CirceHousePiece.RADIUS / 2, 6}}) {
            for (int i = 0; i < ring[1]; i++) {
                double angle = i * Math.PI * 2 / ring[1];
                samples.add(new int[] {(int) Math.round(Math.cos(angle) * ring[0]), (int) Math.round(Math.sin(angle) * ring[0])});
            }
        }
        return samples;
    }

    @Override
    public Optional<GenerationStub> findGenerationPoint(GenerationContext context) {
        Rotation rotation = Rotation.getRandom(context.random());
        for (int[] spot : SPOTS) {
            int x = context.chunkPos().getMiddleBlockX() + spot[0], z = context.chunkPos().getMiddleBlockZ() + spot[1];
            if (crowded(context, x, z)) continue;
            int floor = floor(context, x, z);
            if (floor == Integer.MIN_VALUE) continue;
            CirceHouse house = new CirceHouse(new BlockPos(x, floor, z), rotation);
            return Optional.of(new GenerationStub(house.centre(), builder -> builder.addPiece(new CirceHousePiece(context.structureTemplateManager(), house))));
        }
        return Optional.empty();
    }

    /** The height of the ground's own top block the house would stand on, or MIN_VALUE where it cannot. */
    private static int floor(GenerationContext context, int x, int z) {
        int min = Integer.MAX_VALUE, max = Integer.MIN_VALUE, sum = 0;
        for (int[] sample : SAMPLES) {
            int sx = x + sample[0], sz = z + sample[1];
            int surface = context.chunkGenerator().getFirstOccupiedHeight(sx, sz, Heightmap.Types.WORLD_SURFACE_WG, context.heightAccessor(), context.randomState());
            if (!context.validBiome().test(context.biomeSource().getNoiseBiome(QuartPos.fromBlock(sx), QuartPos.fromBlock(surface), QuartPos.fromBlock(sz), context.randomState().sampler()))) return Integer.MIN_VALUE;
            if (surface != context.chunkGenerator().getFirstOccupiedHeight(sx, sz, Heightmap.Types.OCEAN_FLOOR_WG, context.heightAccessor(), context.randomState())) return Integer.MIN_VALUE; // water
            min = Math.min(min, surface);
            max = Math.max(max, surface);
            if (max - min > MAX_UNEVENNESS) return Integer.MIN_VALUE;
            sum += surface;
        }
        return Math.round(sum / (float) SAMPLES.size());
    }

    /** Whether a neighbour may stand too near: judged by where it would start, built there or not. */
    private static boolean crowded(GenerationContext context, int x, int z) {
        Registry<StructureSet> sets = context.registryAccess().registryOrThrow(Registries.STRUCTURE_SET);
        for (Neighbour neighbour : NEIGHBOURS) {
            StructureSet set = sets.get(neighbour.set());
            if (set == null || !(set.placement() instanceof RandomSpreadStructurePlacement placement)) continue;
            for (int i = -1; i <= 1; i++) for (int j = -1; j <= 1; j++) {
                ChunkPos start = placement.getPotentialStructureChunk(context.seed(), (x >> 4) + i * placement.spacing(), (z >> 4) + j * placement.spacing());
                long dx = start.getMiddleBlockX() - x, dz = start.getMiddleBlockZ() - z;
                if (dx * dx + dz * dz < (long) neighbour.apart() * neighbour.apart()) return true;
            }
        }
        return false;
    }

    @Override
    public StructureType<?> type() {
        return ModStructureTypes.CIRCE_HOUSE.get();
    }
}
