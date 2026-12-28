package dev.zsskayr.merlins_inferno.worldgen.wildnest;

import dev.zsskayr.merlins_inferno.entity.wyvern.NestBrood;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.nest.WyvernEggBlock;
import dev.zsskayr.merlins_inferno.nest.WyvernEggBlockEntity;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.Bed;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestFit;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestPlan;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.WildNests.Kind;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;

/** Who lives in a wild nest from the start: in each bed the two it was made for and their eggs, and the game they hunt on the open ground about it. */
public final class NestDwellers {
    /** How many animals keep together. */
    private static final int LEAST = 2, MORE = 3;
    /** In place of a height: wherever the ground is. */
    private static final double UNDER_TREES = 1;

    private NestDwellers() {}

    static void settle(WorldGenLevel level, NestFit nest, BoundingBox chunk) {
        WyvernSpecies species = species(nest.site.kind());
        int n = 0;
        for (Bed bed : nest.land.beds) for (int side : new int[]{bed.side, -bed.side}) {
            BlockPos at = place(nest, bed, side);
            RandomSource random = random(nest, n++);
            if (!chunk.isInside(at)) continue;
            double[] home = nest.world(bed.x + .5, bed.y + 1, bed.z + .5);
            dwell(level, species, at, nest.site.facing(bed.facing), side == bed.side, bed.days, BlockPos.containing(home[0], home[1], home[2]), random);
        }
        settleYoung(level, nest, chunk, species);
        for (double[] egg : nest.land.eggs) {
            double[] at = nest.world(egg[0], egg[1], egg[2]);
            BlockPos pos = BlockPos.containing(at[0], at[1], at[2]);
            RandomSource random = random(nest, 100 + n++);
            if (chunk.isInside(pos) && level.getBlockState(pos.below()).getFluidState().isEmpty()) egg(species).lay(level, pos, random);
        }
        for (double[] glade : glades(nest)) {
            RandomSource random = random(nest, 200 + n++);
            for (int i = 0, all = LEAST + random.nextInt(MORE); i < all; i++) {
                double x = glade[0] + random.nextInt(9) - 4, z = glade[2] + random.nextInt(9) - 4;
                float yaw = random.nextFloat() * 360;
                BlockPos pos = BlockPos.containing(x, glade[1], z);
                if (!chunk.isInside(pos)) continue;
                if (glade[1] == UNDER_TREES) pos = pos.atY(level.getHeight(Heightmap.Types.OCEAN_FLOOR_WG, pos.getX(), pos.getZ()) - 2);
                graze(level, game(nest.site.kind()), pos, yaw);
            }
        }
    }
    /** Every other bed has a young one in it already, up to as many as there may be. */
    private static void settleYoung(WorldGenLevel level, NestFit nest, BoundingBox chunk, WyvernSpecies species) {
        int n = 0, all = 0;
        for (Bed bed : nest.land.beds) {
            RandomSource random = random(nest, 300 + n++);
            if (random.nextBoolean() || ++all > NestBrood.most(nest.land.beds.size())) continue;
            double[] home = nest.world(bed.x + .5, bed.y + 1, bed.z + .5);
            double facing = nest.site.facing(bed.facing);
            BlockPos at = BlockPos.containing(home[0] + Math.cos(facing) * bed.wide * .45, home[1], home[2] + Math.sin(facing) * bed.wide * .45);
            if (chunk.isInside(at) && !level.getBlockState(at).blocksMotion()) dwell(level, species, at, facing, random.nextBoolean(), 1 + random.nextInt(WyvernAge.ADULT - 10), BlockPos.containing(home[0], home[1], home[2]), random);
        }
    }
    /** The open ground about the nest. The Verdant's is all forest: there it is the shade of the trees round it, as high as the land is. */
    private static List<double[]> glades(NestFit nest) {
        List<double[]> glades = new ArrayList<>();
        for (int[] glade : nest.land.glades) glades.add(nest.world(glade[0] + .5, glade[1], glade[2] + .5));
        if (nest.site.kind() != Kind.VERDANT) return glades;
        RandomSource random = random(nest, 199);
        for (int i = 0, all = 3 + nest.site.size(); i < all; i++) {
            double turn = random.nextDouble() * Math.PI * 2, out = nest.site.reach() * (.5 + random.nextDouble() * .3);
            glades.add(new double[]{nest.site.x() + .5 + Math.cos(turn) * out, UNDER_TREES, nest.site.z() + .5 + Math.sin(turn) * out});
        }
        return glades;
    }
    /** All that those who live there know of it. */
    static NestPlan plan(NestFit nest) {
        NestPlan plan = new NestPlan(nest);
        for (double[] glade : glades(nest)) plan.glades.add(new double[]{glade[0], glade[2]});
        return plan;
    }
    /** Blocks about the middle of a glade that are still of it, and from which nobody is to see an animal come there. */
    private static final double GLADE = 14, SEEN = 48;
    /** One more animal comes to a glade that is all but hunted out, where nobody looks. */
    public static void strays(ServerLevel level, NestPlan plan, RandomSource random) {
        if (plan.glades.isEmpty()) return;
        double[] glade = plan.glades.get(random.nextInt(plan.glades.size()));
        double x = glade[0] + random.nextInt(9) - 4, z = glade[1] + random.nextInt(9) - 4;
        BlockPos at = BlockPos.containing(x, 0, z);
        if (level.getChunkSource().getChunkNow(at.getX() >> 4, at.getZ() >> 4) == null) return;
        at = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
        if (level.getNearestPlayer(x, at.getY(), z, SEEN, false) != null) return;
        if (level.getEntitiesOfClass(Animal.class, AABB.ofSize(at.getCenter(), 2 * GLADE, 32, 2 * GLADE)).stream().filter(one -> !(one instanceof WyvernEntity)).count() >= LEAST) return;
        graze(level, game(plan.site.kind()), at.below(2), random.nextFloat() * 360);
    }
    static BlockPos place(NestFit nest, Bed bed, int side) {
        double[] at = nest.lies(bed, side);
        return BlockPos.containing(at[0], at[1], at[2]);
    }
    /** The same for the same place, whichever chunk asks first. */
    private static RandomSource random(NestFit nest, int which) { return RandomSource.create(nest.site.seed() * 341873128712L + nest.site.x() * 132897987541L + nest.site.z() * 42317861L + which * 7919L); }

    private static void dwell(WorldGenLevel level, WyvernSpecies species, BlockPos at, double facing, boolean female, int days, BlockPos home, RandomSource random) {
        WyvernEntity one = made(level.getLevel(), species, female, days * WyvernAge.DAY + random.nextInt((int) WyvernAge.DAY));
        if (one == null) return;
        // the game turns from south towards west, this from east towards south
        float yaw = (float) Math.toDegrees(facing) - 90;
        one.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, yaw, 0);
        one.yBodyRot = one.yHeadRot = yaw;
        one.nestsAt(home);
        one.setPersistenceRequired();
        level.addFreshEntityWithPassengers(one);
    }
    /** One of that age, and not in the world yet. */
    public static WyvernEntity made(ServerLevel level, WyvernSpecies species, boolean female, long age) {
        WyvernEntity one = WyvernEggBlockEntity.type(species).create(level);
        if (one == null) return null;
        // read as one that was saved: grown up to its age at once, with no look at whether there is room
        CompoundTag tag = new CompoundTag();
        one.addAdditionalSaveData(tag);
        tag.putLong("WyvernAge", age);
        tag.putInt("WyvernMoulted", -1);
        tag.putBoolean("WyvernFemale", female);
        one.readAdditionalSaveData(tag);
        one.setHealth(one.getMaxHealth());
        return one;
    }
    private static void graze(WorldGenLevel level, EntityType<? extends Animal> kind, BlockPos pos, float yaw) {
        for (int up = 0; up < 5; up++, pos = pos.above()) {
            if (!level.getBlockState(pos.below()).blocksMotion() || level.getBlockState(pos).blocksMotion() || level.getBlockState(pos.above()).blocksMotion() || !level.getFluidState(pos).isEmpty()) continue;
            Mob one = kind.create(level.getLevel());
            if (one == null) return;
            one.moveTo(pos.getX() + .5, pos.getY(), pos.getZ() + .5, yaw, 0);
            one.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.CHUNK_GENERATION, null);
            level.addFreshEntityWithPassengers(one);
            return;
        }
    }

    public static WyvernSpecies species(Kind kind) {
        return switch (kind) {
            case SOLSTICE -> WyvernSpecies.SOLSTICE;
            case TEMPEST -> WyvernSpecies.TEMPEST;
            case VERDANT -> WyvernSpecies.VERDANT;
            case BOREAL -> WyvernSpecies.BOREAL;
        };
    }
    private static EntityType<? extends Animal> game(Kind kind) {
        return switch (kind) {
            case SOLSTICE -> EntityType.SHEEP;
            case TEMPEST -> EntityType.COW;
            case VERDANT -> EntityType.PIG;
            case BOREAL -> EntityType.GOAT;
        };
    }
    public static WyvernEggBlock egg(WyvernSpecies species) { return dev.zsskayr.merlins_inferno.nest.NestContent.EGGS.get(species).get(); }
}
