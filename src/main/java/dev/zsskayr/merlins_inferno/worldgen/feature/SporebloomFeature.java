package dev.zsskayr.merlins_inferno.worldgen.feature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.registry.SporebloomFlora;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CocoaBlock;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.feature.Feature;
import net.minecraft.world.level.levelgen.feature.FeaturePlaceContext;
import net.minecraft.world.level.levelgen.feature.configurations.FeatureConfiguration;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructurePlaceSettings;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

public final class SporebloomFeature extends Feature<SporebloomFeature.Config> {
    private static final ResourceLocation BIOME = SporebloomFlora.location("sporebloom");

    public record Config(List<ResourceLocation> models, List<ResourceLocation> amanitas, Optional<SporebloomFlora> species)
            implements FeatureConfiguration {
        public static final Codec<Config> CODEC = RecordCodecBuilder.create(i -> i.group(
                ResourceLocation.CODEC.listOf().fieldOf("models").forGetter(Config::models),
                ResourceLocation.CODEC.listOf().optionalFieldOf("amanitas", List.of()).forGetter(Config::amanitas),
                SporebloomFlora.CODEC.optionalFieldOf("species").forGetter(Config::species)
        ).apply(i, Config::new));
    }

    public SporebloomFeature() { super(Config.CODEC); }

    @Override
    public boolean place(FeaturePlaceContext<Config> context) {
        var level = context.level();
        var random = context.random();
        var origin = context.origin();
        var config = context.config();
        boolean planted = config.species().isPresent();
        SporebloomFlora species;
        if (planted) {
            species = config.species().orElseThrow();
        } else {
            if (!level.getBiome(origin).is(BIOME)) return false;
            long cell = Mth.getSeed(Math.floorDiv(origin.getX(), 32), 0, Math.floorDiv(origin.getZ(), 32));
            var patch = RandomSource.create(level.getSeed() ^ cell);
            if (patch.nextInt(6) == 0) return false;
            species = SporebloomFlora.pick(random.nextInt(5) == 0 ? random : patch);
        }
        var models = config.models();
        if (species == SporebloomFlora.REDCAP && !config.amanitas().isEmpty()
                && random.nextInt(models.size() + config.amanitas().size()) >= models.size())
            models = config.amanitas();
        if (models.isEmpty()) return false;
        var template = level.getLevel().getServer().getStructureManager().get(models.get(random.nextInt(models.size())));
        if (template.isEmpty()) return false;

        var settings = new StructurePlaceSettings().setRotation(Rotation.getRandom(random));
        var shape = template.get();
        var stems = shape.filterBlocks(BlockPos.ZERO, settings, Blocks.MUSHROOM_STEM);
        var root = stems.stream().filter(b -> b.pos().getY() == 0).findFirst();
        if (root.isEmpty()) return false;
        BlockPos corner = origin.subtract(root.get().pos());
        var blocks = new ArrayList<>(stems);
        for (Block material : List.of(Blocks.RED_MUSHROOM_BLOCK, Blocks.BROWN_MUSHROOM_BLOCK,
                SporebloomFlora.FLECK.get(), SporebloomFlora.PORES.get()))
            blocks.addAll(shape.filterBlocks(BlockPos.ZERO, settings, material));

        for (var info : blocks) {
            BlockPos pos = corner.offset(info.pos());
            if (level.isOutsideBuildHeight(pos) || !writable(level, pos)) return false;
            var existing = level.getBlockState(pos);
            if (!(existing.isAir() || existing.is(Blocks.SHORT_GRASS) || existing.is(Blocks.FERN))) return false;
            if (info.pos().getY() == 0 && info.state().is(Blocks.MUSHROOM_STEM)
                    && (!species.sporeling.get().defaultBlockState().canSurvive(level, pos)
                    || (!planted && !level.getBiome(pos).is(BIOME)))) return false;
        }

        List<BlockPos> supports = new ArrayList<>();
        for (var info : blocks) {
            var pos = corner.offset(info.pos());
            var state = info.state();
            if (state.is(Blocks.RED_MUSHROOM_BLOCK)) state = species.cap().defaultBlockState();
            level.setBlock(pos, state, Block.UPDATE_CLIENTS);
            if (info.pos().getY() <= 3 && (state.is(Blocks.MUSHROOM_STEM) || state.is(species.cap())))
                supports.add(pos);
        }
        seedFruit(level, species, supports, random);
        if (!planted) decorateGround(level, origin, random);
        return true;
    }

    private static boolean writable(WorldGenLevel level, BlockPos pos) {
        return level instanceof ServerLevel server ? server.hasChunkAt(pos) && server.getWorldBorder().isWithinBounds(pos)
                : level.ensureCanWrite(pos);
    }

    private static void seedFruit(WorldGenLevel level, SporebloomFlora species, List<BlockPos> supports, RandomSource random) {
        if (supports.isEmpty()) return;
        int target = 1 + random.nextInt(3);
        int start = random.nextInt(supports.size());
        var directions = Direction.Plane.HORIZONTAL;
        for (int i = 0; i < supports.size() && target > 0; i++) {
            var support = supports.get((start + i) % supports.size());
            Direction face = directions.getRandomDirection(random);
            for (int side = 0; side < 4; side++, face = face.getClockWise()) {
                var pos = support.relative(face);
                if (!writable(level, pos) || !level.isEmptyBlock(pos)) continue;
                var fruit = species.fruit.get().defaultBlockState().setValue(CocoaBlock.FACING, face.getOpposite())
                        .setValue(CocoaBlock.AGE, random.nextInt(3));
                level.setBlock(pos, fruit, Block.UPDATE_CLIENTS);
                target--;
                break;
            }
        }
    }

    private static void decorateGround(WorldGenLevel level, BlockPos origin, RandomSource random) {
        for (int i = 0; i < 18; i++) {
            var column = origin.offset(random.nextInt(4) - random.nextInt(4), 0, random.nextInt(4) - random.nextInt(4));
            if (!writable(level, column)) continue;
            // Use the host's base height. A canopy is already on the live surface heightmap.
            for (int dy = 1; dy >= -2; dy--) {
                var soil = column.above(dy);
                if (!level.getBlockState(soil).is(Blocks.GRASS_BLOCK) || !level.getBiome(soil).is(BIOME)) continue;
                level.setBlock(soil, random.nextInt(5) == 0 ? Blocks.PODZOL.defaultBlockState()
                        : Blocks.MYCELIUM.defaultBlockState(), Block.UPDATE_CLIENTS);
                break;
            }
        }
    }
}
