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
 * <p><b>No undead, save where death has stopped working.</b> Nothing undead comes into being in the Evergarden: not
 * from the night, a spawner, a structure or a reinforcement call; only a spawn egg or a command still makes one. The
 * exception is the biomes tagged {@code #merlins_inferno:undead_haunts} (the Gloommire): there the dead rise as
 * anywhere, by day as by night, and the sun does not burn them (see {@link GloommireUndead}).
 *
 * <p><b>Light still keeps them off.</b> In a haunt the daylight does not stop a monster spawning, but a block lit by
 * torches or lamps (any block light above 0) does.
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
    /** Biomes where the undead may come into being in the Evergarden, spawn by day and do not burn in the sun. */
    public static final TagKey<Biome> UNDEAD_HAUNTS = TagKey.create(Registries.BIOME,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "undead_haunts"));

    private static final int SURFACE_CAP = 6;
    private static final int CAP_RADIUS = 40;
    private static final int LEASH_PERIOD = 40;
    private static final int LEASH_REACH = 48;
    /** Leash checks (2 seconds each) a strayed monster survives with no player near before it is removed. */
    private static final int STRAY_CHECKS = 6;
    private static final String STRAY_KEY = "merlins_inferno_evergarden_stray";

    private EvergardenRules() {
    }

    /** The open land, the ground under tree crowns included: only rock and roofs make cover, never leaves. */
    private static boolean surface(ServerLevelAccessor level, BlockPos pos) {
        return level.getFluidState(pos).isEmpty()
                && pos.getY() >= level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES,
                        pos.getX(), pos.getZ());
    }

    /** Monster counts per 16-block section for the current tick; server thread only. */
    private static final it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap NEAR = new it.unimi.dsi.fastutil.longs.Long2IntOpenHashMap();
    private static long nearTick = Long.MIN_VALUE;

    /**
     * Monsters within {@value #CAP_RADIUS} blocks. On the live level the count is taken once per section and tick around the
     * section's centre (the spawner tries many spots in the same few sections each tick); a chunk still being generated
     * sees no entities and goes through the accessor.
     */
    private static int monstersNear(ServerLevelAccessor level, BlockPos pos) {
        if (!(level instanceof ServerLevel server)) {
            return level.getEntitiesOfClass(Mob.class, new AABB(pos).inflate(CAP_RADIUS),
                    other -> other.getType().getCategory() == MobCategory.MONSTER).size();
        }
        long tick = server.getGameTime();
        if (tick != nearTick) {
            NEAR.clear();
            nearTick = tick;
        }
        long key = net.minecraft.core.SectionPos.asLong(pos);
        int known = NEAR.getOrDefault(key, -1);
        if (known < 0) {
            BlockPos centre = net.minecraft.core.SectionPos.of(pos).center();
            known = server.getEntitiesOfClass(Mob.class, new AABB(centre).inflate(CAP_RADIUS),
                    other -> other.getType().getCategory() == MobCategory.MONSTER).size();
            NEAR.put(key, known);
        }
        return known;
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
        if (surface(level, pos) && level.getBiome(pos).is(HOSTILE_SURFACE) && level.getBlockState(pos.below()).isSolid()
                && (!level.getBiome(pos).is(UNDEAD_HAUNTS) || level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos) == 0)) {
            event.setResult(MobSpawnEvent.SpawnPlacementCheck.Result.SUCCEED);
        } else if (level.getBiome(pos).is(UNDEAD_HAUNTS) && level.getFluidState(pos).isEmpty() && level.getBlockState(pos.below()).isSolid()
                && level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos) == 0
                && level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos) > 0) {
            // in a haunt the dead rise in the half-light under the crowns as well, where the sky is not seen but day
            // still filters through (caves keep vanilla's rules); only lamplight keeps them off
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
                && event.getEntity().getType().is(net.minecraft.tags.EntityTypeTags.UNDEAD)
                && !event.getLevel().getBiome(event.getEntity().blockPosition()).is(UNDEAD_HAUNTS)) {
            event.setSpawnCancelled(true);
        }
    }

    /**
     * Also runs for chunk-generation spawns, on a worldgen thread with a {@code WorldGenRegion} as the level. The monster
     * count therefore goes through the accessor (which sees no entities while generating) and never the ServerLevel.
     */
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
        if (level.getBiome(pos).is(UNDEAD_HAUNTS) && level.getBrightness(net.minecraft.world.level.LightLayer.SKY, pos) > 0) {
            // a haunt, in the open or under its crowns: daylight does not turn a monster away, lamplight does, and the
            // same ceiling on the hunt holds
            boolean lit = level.getBrightness(net.minecraft.world.level.LightLayer.BLOCK, pos) > 0;
            event.setResult(lit || monstersNear(level, pos) >= SURFACE_CAP
                    ? MobSpawnEvent.PositionCheck.Result.FAIL : MobSpawnEvent.PositionCheck.Result.SUCCEED);
            return;
        }
        if (!surface(level, pos)) {
            return;
        }
        if (!level.getBiome(pos).is(HOSTILE_SURFACE)) {
            event.setResult(MobSpawnEvent.PositionCheck.Result.FAIL);
            return;
        }
        if (monstersNear(level, pos) >= SURFACE_CAP) {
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
