package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.ecology.TerritoryRegistry;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import java.util.EnumMap;
import java.util.Locale;
import java.util.Map;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.phys.AABB;

/**
 * Natural spawning of wandering Hydes, with a reason for every refusal. Groups and dens are not spawned here: they come
 * from worldgen and recolonisation. What keeps wanderers off a base is deliberately simple and documented: natural
 * ground only (a floor of planks, bricks or anything outside the surface tag never spawns one), no block light above the
 * habitat's limit, and never near a tamed Hyde.
 */
public final class HydeSpawnRules {
    public enum Verdict {
        OK, NOT_SERVER, DIMENSION, BIOME, CIRCLE, ALTITUDE, SURFACE, FLUID, LIGHT, VANILLA, TERRITORY, CROWDED, TAMED_NEARBY, CHANCE;
        public String id() { return name().toLowerCase(Locale.ROOT); }
    }

    private static final Map<Verdict, Long> TALLY = new EnumMap<>(Verdict.class);

    private HydeSpawnRules() {}

    public static boolean spawnAllowed(EntityType<HydeEntity> type, ServerLevelAccessor access, MobSpawnType reason,
                                       BlockPos pos, RandomSource random) {
        Verdict verdict = check(type, access, reason, pos, random, true);
        synchronized (TALLY) { TALLY.merge(verdict, 1L, Long::sum); }
        return verdict == Verdict.OK;
    }

    public static Map<Verdict, Long> tally() {
        synchronized (TALLY) { return new EnumMap<>(TALLY); }
    }

    public static void resetTally() { synchronized (TALLY) { TALLY.clear(); } }

    /** {@code roll} false skips the final chance, so a diagnosis says whether the place itself qualifies. */
    public static Verdict check(EntityType<HydeEntity> type, ServerLevelAccessor access, MobSpawnType reason, BlockPos pos,
                                RandomSource random, boolean roll) {
        if (!(access instanceof ServerLevel world)) return Verdict.NOT_SERVER;
        if (reason == MobSpawnType.SPAWNER || reason == MobSpawnType.TRIAL_SPAWNER) {
            return Mob.checkMobSpawnRules(type, access, reason, pos, random) ? Verdict.OK : Verdict.VANILLA;
        }
        HydeHabitat habitat = null;
        for (HydeHabitat h : HydeHabitat.all()) if (h.inDimension(world.dimension())) { habitat = h; break; }
        if (habitat == null) return Verdict.DIMENSION;
        habitat = HydeHabitat.at(world.dimension(), world.getBiome(pos));
        if (habitat == null) return Verdict.BIOME;
        if (!ProgressionHelper.hasReached(world, habitat.minCircle())) return Verdict.CIRCLE;
        if (pos.getY() < habitat.minY() || pos.getY() > habitat.maxY()) return Verdict.ALTITUDE;
        if (!world.getBlockState(pos.below()).is(habitat.surfaces())) return Verdict.SURFACE;
        if (!world.getFluidState(pos).isEmpty() || !world.getFluidState(pos.below()).isEmpty()) return Verdict.FLUID;
        if (world.getBrightness(LightLayer.BLOCK, pos) > habitat.maxBlockLight()) return Verdict.LIGHT;
        if (!Mob.checkMobSpawnRules(type, access, reason, pos, random)) return Verdict.VANILLA;
        if (TerritoryRegistry.get(world).at(pos, HydeEcology.SPECIES, 8) != null) return Verdict.TERRITORY;
        int spacing = habitat.wandererSpacing(), clearance = habitat.tamedClearance();
        int reach = Math.max(spacing, clearance);
        boolean crowded = false, tamed = false;
        for (HydeEntity other : world.getEntitiesOfClass(HydeEntity.class, new AABB(pos).inflate(reach, 32, reach), HydeEntity::isAlive)) {
            double d = other.distanceToSqr(pos.getX() + .5, pos.getY(), pos.getZ() + .5);
            if (other.owned()) tamed |= d <= (double) clearance * clearance;
            else crowded |= d <= (double) spacing * spacing;
        }
        if (tamed) return Verdict.TAMED_NEARBY;
        if (crowded) return Verdict.CROWDED;
        if (roll && random.nextFloat() >= habitat.wandererChance()) return Verdict.CHANCE;
        return Verdict.OK;
    }
}
