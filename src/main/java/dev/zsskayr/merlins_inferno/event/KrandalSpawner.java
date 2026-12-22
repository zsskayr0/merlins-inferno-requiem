package dev.zsskayr.merlins_inferno.event;

import static dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.*;

import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.portal.OblivionDimension;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModFluids;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.OblivionTerrain;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionColumn;
import dev.zsskayr.merlins_inferno.worldgen.oblivion.core.OblivionWorld;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Krandals live in the Soul Lava of the Oblivion's ocean trenches and nowhere else. As with the Cinder, the place is the
 * gate, not a biome modifier: a column well out over the trench, a spot in the Soul Lava itself with room for a body
 * fourteen blocks long. Few, far apart, and never in sight of the player they are spawned for.
 */
public final class KrandalSpawner {
    private static final String NEXT_SPAWN = "MerlinsKrandalNextSpawn";
    /** How far out over the trench a column has to be (0 the shelf, 1 the deep floor). */
    private static final double TRENCH_SHARE = .6;

    @SubscribeEvent public void tick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.dimension() != OblivionDimension.LEVEL
                || level.getDifficulty() == Difficulty.PEACEFUL || level.getGameTime() % SPAWN_INTERVAL != 0
                || !level.getGameRules().getBoolean(GameRules.RULE_DOMOBSPAWNING)) return;
        for (ServerPlayer player : level.players()) {
            if (player.isSpectator() || player.getPersistentData().getLong(NEXT_SPAWN) > level.getGameTime()
                    || level.random.nextInt(SPAWN_CHANCE) != 0) continue;
            for (int attempt = 0; attempt < SPAWN_ATTEMPTS; attempt++) {
                double angle = level.random.nextDouble() * Math.PI * 2;
                double radius = SPAWN_MIN_RADIUS + level.random.nextDouble() * SPAWN_EXTRA_RADIUS;
                int x = player.getBlockX() + (int) (Math.cos(angle) * radius), z = player.getBlockZ() + (int) (Math.sin(angle) * radius);
                if (!trySpawn(level, x, z)) continue;
                player.getPersistentData().putLong(NEXT_SPAWN, level.getGameTime() + SPAWN_COOLDOWN + level.random.nextInt(SPAWN_COOLDOWN));
                break;
            }
        }
    }

    /** Whether this column is trench enough for one to live under it. */
    public static boolean habitat(int x, int z) {
        OblivionColumn column = OblivionTerrain.column(x, z);
        return column.lava == OblivionColumn.LAVA_OCEAN && column.trench >= TRENCH_SHARE;
    }

    private static boolean trySpawn(ServerLevel level, int x, int z) {
        if (!level.hasChunk(x >> 4, z >> 4) || !habitat(x, z)) return false;
        int y = OblivionWorld.SOUL_TOP - SPAWN_DEPTH - level.random.nextInt(24);
        BlockPos pos = new BlockPos(x, y, z);
        if (!soul(level, pos) || !soul(level, pos.above(SPAWN_DEPTH)) || !soul(level, pos.below(3))) return false;
        if (level.getNearestPlayer(x + .5, y, z + .5, SPAWN_CLEARANCE, false) != null) return false;
        if (level.getEntitiesOfClass(KrandalEntity.class, new AABB(pos).inflate(SPAWN_CAP_RADIUS), KrandalEntity::isAlive).size() >= SPAWN_CAP)
            return false;
        float yaw = level.random.nextFloat() * 360;
        boolean fits = false;
        for (int turn = 0; turn < 12 && !fits; turn++, yaw = (yaw + 30) % 360) fits = fits(level, pos, yaw);
        if (!fits) return false;
        KrandalEntity krandal = ModEntityTypes.KRANDAL.get().create(level);
        if (krandal == null) return false;
        krandal.moveTo(x + .5, y, z + .5, yaw, 0);
        krandal.finalizeSpawn(level, level.getCurrentDifficultyAt(pos), MobSpawnType.NATURAL, null);
        if (!level.noCollision(krandal)) {
            krandal.discard();
            return false;
        }
        level.addFreshEntity(krandal);
        return true;
    }

    private static boolean soul(ServerLevel level, BlockPos pos) {
        return level.getFluidState(pos).getFluidType() == ModFluids.SOUL_LAVA_TYPE.get();
    }

    /** Open Soul Lava along its whole length, nose to tail. */
    private static boolean fits(ServerLevel level, BlockPos pos, float yaw) {
        double angle = Math.toRadians(yaw);
        for (int i = -SPAWN_RUN - 2; i <= SPAWN_RUN; i++) {
            BlockPos sample = pos.offset((int) (-Math.sin(angle) * i), 0, (int) (Math.cos(angle) * i));
            if (!level.hasChunkAt(sample) || !soul(level, sample) || !soul(level, sample.above())) return false;
        }
        return true;
    }
}
