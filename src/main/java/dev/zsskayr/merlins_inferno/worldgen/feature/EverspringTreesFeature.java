package dev.zsskayr.merlins_inferno.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.BlockIgnoreProcessor;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;

/** Authored trees restricted to Everspring; all checks finish before any block is written. */
public final class EverspringTreesFeature extends Feature<EverspringTreesFeature.Config> {
    private static final ResourceLocation EVERSPRING = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "everspring");

    public record Config(List<ResourceLocation> oak, List<ResourceLocation> cherry, float cherryChance,
                         int clusterScale, int maxUnevenness) implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.listOf().fieldOf("oak").forGetter(Config::oak),
                ResourceLocation.CODEC.listOf().fieldOf("cherry").forGetter(Config::cherry),
                Codec.floatRange(0, 1).optionalFieldOf("cherry_chance", 0.25F).forGetter(Config::cherryChance),
                Codec.intRange(16, 256).optionalFieldOf("cluster_scale", 64).forGetter(Config::clusterScale),
                Codec.intRange(0, 4).optionalFieldOf("max_unevenness", 2).forGetter(Config::maxUnevenness)
        ).apply(i, Config::new));
    }

    public EverspringTreesFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        var level = context.level();
        var random = context.random();
        var config = context.config();
        var origin = context.origin();
        if (!level.getBiome(origin).is(EVERSPRING)) return false;

        // The same family occupies a loose patch, while placements themselves remain random.
        // Uniform seeded cell selection keeps the expected family split at cherry_chance.
        long patch = Mth.getSeed(Math.floorDiv(origin.getX(), config.clusterScale()),
                (int)(level.getSeed() ^ (level.getSeed() >>> 32)), Math.floorDiv(origin.getZ(), config.clusterScale()));
        double sample = net.minecraft.util.RandomSource.create(patch).nextDouble();
        boolean cherry = sample < config.cherryChance();
        var pool = cherry ? config.cherry() : config.oak();
        if (pool.isEmpty()) return false;
        if (cherry) origin = preferBank(level, origin);
        var loaded = level.getLevel().getServer().getStructureManager().get(pool.get(random.nextInt(pool.size())));
        if (loaded.isEmpty()) return false;
        var tree = loaded.get();
        var settings = new StructurePlaceSettings().setRotation(Rotation.getRandom(random))
                .setMirror(random.nextBoolean() ? Mirror.FRONT_BACK : Mirror.NONE)
                .setIgnoreEntities(true).addProcessor(BlockIgnoreProcessor.STRUCTURE_AND_AIR);
        var local = blocks(tree, settings);
        var roots = local.stream().filter(b -> b.state().is(BlockTags.LOGS) && b.pos().getY() == 0).toList();
        if (roots.isEmpty()) return false;
        var anchor = roots.get(random.nextInt(roots.size())).pos();
        BlockPos corner = origin.subtract(anchor);
        int minX = local.stream().mapToInt(b -> b.pos().getX()).min().orElseThrow();
        int maxX = local.stream().mapToInt(b -> b.pos().getX()).max().orElseThrow();
        int minZ = local.stream().mapToInt(b -> b.pos().getZ()).min().orElseThrow();
        int maxZ = local.stream().mapToInt(b -> b.pos().getZ()).max().orElseThrow();
        if (corner.getY() < level.getMinBuildHeight() || corner.getY()+tree.getSize().getY() > level.getMaxBuildHeight()) return false;

        // Read the complete footprint, including the edges; large models cannot bridge steep slopes.
        int lowest = Integer.MAX_VALUE, highest = Integer.MIN_VALUE;
        for (int x = minX; x <= maxX; x++) {
            for (int z = minZ; z <= maxZ; z++) {
                var pos = corner.offset(x, 0, z);
                if (!level.ensureCanWrite(pos)) return false;
                int y = level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, pos.getX(), pos.getZ());
                lowest = Math.min(lowest, y);
                highest = Math.max(highest, y);
                if (highest-lowest > config.maxUnevenness()) return false;
            }
        }
        for (var info : local) {
            var pos = corner.offset(info.pos());
            if (!level.ensureCanWrite(pos) || !level.getBiome(pos).is(EVERSPRING)) return false;
            var existing = level.getBlockState(pos);
            if (!existing.getFluidState().isEmpty() || existing.is(BlockTags.LOGS) || existing.is(BlockTags.LEAVES)
                    || !(existing.isAir() || existing.canBeReplaced()) || level.getBlockEntity(pos) != null) return false;
            // Every authored ground contact must have dry, valid soil, not just the center log.
            if (info.pos().getY() == 0 && !Blocks.OAK_SAPLING.defaultBlockState().canSurvive(level, pos)) return false;
        }
        return tree.placeInWorld(level, corner, corner, settings, random, 4);
    }

    private static BlockPos preferBank(WorldGenLevel level, BlockPos origin) {
        // Move only when a nearby dry bank is available; cherries still occur inland.
        for (int radius = 2; radius <= 6; radius += 2) {
            for (var direction : net.minecraft.core.Direction.Plane.HORIZONTAL) {
                var column = origin.relative(direction, radius);
                if (!level.ensureCanWrite(column)) continue;
                var bank = new BlockPos(column.getX(), level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG,
                        column.getX(), column.getZ()), column.getZ());
                if (!level.getBiome(bank).is(EVERSPRING) || !level.getFluidState(bank).isEmpty()
                        || !Blocks.CHERRY_SAPLING.defaultBlockState().canSurvive(level, bank)) continue;
                var water = bank.relative(direction, 2).below();
                if (level.ensureCanWrite(water) && level.getFluidState(water).is(FluidTags.WATER)) return bank;
            }
        }
        return origin;
    }

    private static List<StructureTemplate.StructureBlockInfo> blocks(StructureTemplate tree, StructurePlaceSettings settings) {
        var result = new ArrayList<StructureTemplate.StructureBlockInfo>();
        var seen = new HashSet<ResourceLocation>();
        // Query all authored materials, including fences, slabs, walls and ground decorations.
        var palette = tree.save(new CompoundTag()).getList("palette", 10);
        for (int i = 0; i < palette.size(); i++) {
            var id = ResourceLocation.parse(palette.getCompound(i).getString("Name"));
            if (seen.add(id)) {
                var block = BuiltInRegistries.BLOCK.get(id);
                if (block != Blocks.AIR && block != Blocks.STRUCTURE_VOID)
                    result.addAll(tree.filterBlocks(BlockPos.ZERO, settings, block));
            }
        }
        return result;
    }
}
