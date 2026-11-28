package dev.zsskayr.merlins_inferno.event;

import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.TagKey;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.MobSpawnEvent;
import net.neoforged.neoforge.event.level.SleepFinishedTimeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.portal.EvergardenDimension;

/**
 * The rules of living in the Evergarden.
 *
 * <p><b>Danger by habitat, not by the hour.</b> Under the open sky, monsters spawn only in the biomes tagged
 * {@code #merlins_inferno:evergarden_hostile_surface} (Blackbriar Forest, Drownveil), and there they spawn by day as
 * well as by night. Everywhere else the surface is safe at any hour. Underground and under cover monsters spawn as
 * anywhere, so caves stay dangerous and mob farms keep working. Water dwellers are left alone.
 *
 * <p><b>No undead.</b> Nothing undead comes into being in the Evergarden: not from the night, a spawner, a structure
 * or a reinforcement call. Only a spawn egg or a command still makes one.
 *
 * <p><b>A ceiling on the hunt.</b> The wild country never fills up: a monster does not spawn on the surface there
 * with {@value #SURFACE_CAP} others already within {@value #CAP_RADIUS} blocks.
 *
 * <p><b>The hunt ends at the border.</b> A monster that follows a player out of the wild country, under the open
 * sky, loses the trail; if it lingers out there with no one close, it is gone. Nothing chases anyone home.
 *
 * <p><b>Sleeping.</b> Only the Overworld owns the day time, so a night slept through in the Evergarden is passed on to it.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class EvergardenRules {
    public static final TagKey<Biome> HOSTILE_SURFACE = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "evergarden_hostile_surface"));

    private static final int SURFACE_CAP = 6;
    private static final int CAP_RADIUS = 40;
    private static final int LEASH_PERIOD = 40;
    private static final int LEASH_REACH = 48;
    /** Leash checks (2 seconds each) a strayed monster survives with no player near before it is removed. */
    private static final int STRAY_CHECKS = 6;
    private static final String STRAY_KEY = "merlins_inferno_evergarden_stray";

    private EvergardenRules() {
    }

    private static boolean surface(ServerLevelAccessor level, BlockPos pos) {
        return level.getFluidState(pos).isEmpty() && level.canSeeSky(pos);
    }

    private static boolean natural(MobSpawnType type) {
        return type == MobSpawnType.NATURAL || type == MobSpawnType.CHUNK_GENERATION;
    }

    /** In the wild country the sun does not keep monsters from spawning. */
    @SubscribeEvent
    public static void onPlacementCheck(MobSpawnEvent.SpawnPlacementCheck event) {
        if (event.getDefaultResult() || !natural(event.getSpawnType()) || event.getEntityType().getCategory() != MobCategory.MONSTER) {
            return;
        }
        ServerLevelAccessor level = event.getLevel();
        BlockPos pos = event.getPos();
        if (level.getLevel().dimension() != EvergardenDimension.LEVEL || level.getDifficulty() == Difficulty.PEACEFUL) {
            return;
        }
        if (surface(level, pos) && level.getBiome(pos).is(HOSTILE_SURFACE) && level.getBlockState(pos.below()).isSolid()) {
            event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.SUCCEED);
        }
    }

    @SubscribeEvent
    public static void onFinalizeSpawn(net.neoforged.neoforge.event.entity.living.FinalizeSpawnEvent event) {
        MobSpawnType type = event.getSpawnType();
        if (type == MobSpawnType.SPAWN_EGG || type == MobSpawnType.COMMAND || type == MobSpawnType.DISPENSER || type == MobSpawnType.BUCKET) {
            return;
        }
        if (event.getLevel().getLevel().dimension() == EvergardenDimension.LEVEL
                && event.getEntity().getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD)) {
            event.setSpawnCancelled(true);
        }
    }

    @SubscribeEvent
    public static void onPositionCheck(MobSpawnEvent.PositionCheck event) {
        if (!natural(event.getSpawnType())) {
            return;
        }
        Mob mob = event.getEntity();
        ServerLevelAccessor level = event.getLevel();
        if (level.getLevel().dimension() != EvergardenDimension.LEVEL || mob.getType().getCategory() != MobCategory.MONSTER) {
            return;
        }
        BlockPos pos = mob.blockPosition();
        if (!surface(level, pos)) {
            return;
        }
        if (!level.getBiome(pos).is(HOSTILE_SURFACE)) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            return;
        }
        int near = level.getLevel().getEntitiesOfClass(Mob.class, new AABB(pos).inflate(CAP_RADIUS),
                other -> other.getType().getCategory() == MobCategory.MONSTER).size();
        if (near >= SURFACE_CAP) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        ServerLevel level = event.getServer().getLevel(EvergardenDimension.LEVEL);
        if (level == null || level.getGameTime() % LEASH_PERIOD != 0) {
            return;
        }
        for (ServerPlayer player : level.players()) {
            if (level.getBiome(player.blockPosition()).is(HOSTILE_SURFACE)) {
                continue; // inside the wild country the hunt goes on
            }
            for (Mob mob : level.getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(LEASH_REACH),
                    m -> m.getType().getCategory() == MobCategory.MONSTER && !m.isPersistenceRequired() && !m.hasCustomName())) {
                BlockPos at = mob.blockPosition();
                if (!surface(level, at) || level.getBiome(at).is(HOSTILE_SURFACE)) {
                    mob.getPersistentData().remove(STRAY_KEY);
                    continue;
                }
                if (mob.getTarget() == player) {
                    mob.setTarget(null);
                    mob.getNavigation().stop();
                }
                int strayed = mob.getPersistentData().getInt(STRAY_KEY) + 1;
                mob.getPersistentData().putInt(STRAY_KEY, strayed);
                if (strayed >= STRAY_CHECKS && mob.distanceToSqr(player) > 12 * 12) {
                    mob.discard();
                }
            }
        }
    }

    @SubscribeEvent
    public static void onSleepFinished(SleepFinishedTimeEvent event) {
        if (event.getLevel() instanceof ServerLevel level && level.dimension() == EvergardenDimension.LEVEL) {
            level.getServer().overworld().setDayTime(event.getNewTime());
        }
    }
}
