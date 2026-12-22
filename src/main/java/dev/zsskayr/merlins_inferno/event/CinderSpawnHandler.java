package dev.zsskayr.merlins_inferno.event;

import static dev.zsskayr.merlins_inferno.entity.cinder.CinderTuning.*;

import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.entity.CinderEntity;
import dev.zsskayr.merlins_inferno.portal.OblivionDimension;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.OblivionTerrain;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Cinders rise in every biome of the Oblivion, but only where the chosen spot is deep lava: lava is the gate,
 * not a biome modifier that would also fill the Nether. Near a volcano the lava is a nest: more of them, closer
 * together, many thrown straight into the crater's lake.
 */
public final class CinderSpawnHandler {
    private static final String NEXT_SPAWN = "MerlinsCinderNextSpawn";

    @SubscribeEvent public void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)
                || (level.dimension() != OblivionDimension.LEVEL && level.dimension() != net.minecraft.world.level.Level.NETHER)
                || level.getDifficulty() == Difficulty.PEACEFUL || level.getGameTime() % SPAWN_INTERVAL != 0
                || !level.getGameRules().getBoolean(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING)) return;
        boolean oblivion = level.dimension() == OblivionDimension.LEVEL;
        for (ServerPlayer player : level.players()) {
            // The Oblivion is free; the Nether lets them out only once the world has reached Circle 2.
            if (player.isSpectator() || (!oblivion && !ProgressionHelper.hasReached(player, ProgressionHelper.SECOND_CIRCLE))
                    || player.getPersistentData().getLong(NEXT_SPAWN) > level.getGameTime() || level.random.nextInt(SPAWN_CHANCE) != 0) continue;
            OblivionWorld.Volcano volcano = oblivion ? volcanoNear(player.getBlockX(), player.getBlockZ()) : null;
            int wanted = volcano != null ? 1 + level.random.nextInt(VOLCANO_PER_PASS) : 1, spawned = 0;
            for (int attempt = 0; attempt < SPAWN_ATTEMPTS && spawned < wanted; attempt++) {
                int x, z;
                if (volcano != null && level.random.nextDouble() < VOLCANO_CRATER_SHARE) {
                    double angle = level.random.nextDouble() * Math.PI * 2, radius = Math.sqrt(level.random.nextDouble()) * volcano.crater();
                    x = (int)Math.floor(volcano.x() + Math.cos(angle) * radius);
                    z = (int)Math.floor(volcano.z() + Math.sin(angle) * radius);
                } else {
                    double angle = level.random.nextDouble() * Math.PI * 2;
                    double radius = SPAWN_MIN_RADIUS + level.random.nextDouble() * SPAWN_EXTRA_RADIUS;
                    x = player.getBlockX() + (int)(Math.cos(angle) * radius);
                    z = player.getBlockZ() + (int)(Math.sin(angle) * radius);
                }
                if (trySpawn(level, x, z, player.getBlockY() + (volcano != null ? VOLCANO_SCAN_UP : SPAWN_SCAN_UP), player.getBlockY() - 72,
                        volcano != null)) spawned++;
            }
            if (spawned > 0) {
                int wait = volcano != null ? VOLCANO_COOLDOWN + level.random.nextInt(VOLCANO_COOLDOWN_JITTER)
                        : SPAWN_PLAYER_COOLDOWN + level.random.nextInt(SPAWN_PLAYER_COOLDOWN_JITTER);
                player.getPersistentData().putLong(NEXT_SPAWN, level.getGameTime() + wait);
            }
        }
    }

    /** Finds the lava surface in this column and puts a Cinder in it if the spot passes every check. */
    private static boolean trySpawn(ServerLevel level, int x, int z, int top, int bottom, boolean nest) {
        if (!level.hasChunk(x >> 4, z >> 4)) return false;
        top = Math.min(level.getMaxBuildHeight() - 4, top);
        bottom = Math.max(level.getMinBuildHeight() + 4, bottom);
        for (int y = top; y >= bottom; y--) {
            BlockPos surface = new BlockPos(x, y, z);
            // The spawn check: the spot must be the top of lava (soul lava counts), deep enough below it.
            if (!level.getFluidState(surface).is(FluidTags.LAVA) || level.getFluidState(surface.above()).is(FluidTags.LAVA)) continue;
            BlockPos pos = surface.below();
            if (!CinderEntity.checkCinderSpawnRules(ModEntityTypes.CINDER.get(), level, MobSpawnType.NATURAL, pos, level.random)) return false;
            if (level.getNearestPlayer(x + .5, y, z + .5, SPAWN_PLAYER_CLEARANCE, false) != null) return false;
            double spacing = nest ? VOLCANO_SPACING : SPAWN_SPACING;
            var nearby = level.getEntitiesOfClass(CinderEntity.class, new AABB(pos).inflate(SPAWN_CAP_RADIUS), CinderEntity::isAlive);
            if (nearby.size() >= (nest ? VOLCANO_CAP : SPAWN_CAP)
                    || nearby.stream().anyMatch(e -> e.distanceToSqr(x + .5, pos.getY(), z + .5) < spacing * spacing)) return false;
            // A random heading rarely has a straight run of lava in a river or a small lake: try a full turn of them.
            float yaw = level.random.nextFloat() * 360;
            boolean fits = false;
            for (int turn = 0; turn < 12 && !fits; turn++, yaw = (yaw + 30) % 360) fits = fitsLava(level, pos, yaw);
            if (!fits) return false;
            CinderEntity cinder = ModEntityTypes.CINDER.get().create(level);
            if (cinder == null) return false;
            cinder.moveTo(x + .5, pos.getY() - .2, z + .5, yaw, 0);
            cinder.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null);
            if (!level.noCollision(cinder)) { cinder.discard(); return false; }
            level.addFreshEntity(cinder);
            return true;
        }
        return false;
    }

    /** The volcano whose slopes (out to VOLCANO_REACH of its radius) hold this column, or null. */
    public static OblivionWorld.Volcano volcanoNear(int x, int z) {
        OblivionWorld world = OblivionTerrain.core().world();
        int vx = Math.floorDiv(x, OblivionWorld.VOLCANO_CELL), vz = Math.floorDiv(z, OblivionWorld.VOLCANO_CELL);
        for (int j = vz - 1; j <= vz + 1; j++) for (int i = vx - 1; i <= vx + 1; i++) {
            OblivionWorld.Volcano v = world.volcanoOf(i, j);
            if (v != null && Math.hypot(x - v.x(), z - v.z()) < v.radius() * VOLCANO_REACH) return v;
        }
        return null;
    }

    private static boolean fitsLava(ServerLevel level, BlockPos pos, float yaw) {
        double angle = Math.toRadians(yaw);
        for (int i = 0; i <= SPAWN_LAVA_RUN; i++) {
            BlockPos sample = pos.offset((int)(Math.sin(angle) * i), 0, -(int)(Math.cos(angle) * i));
            if (!level.hasChunkAt(sample) || !level.getFluidState(sample).is(FluidTags.LAVA)
                    || !level.getFluidState(sample.below()).is(FluidTags.LAVA)) return false;
        }
        return true;
    }
}
