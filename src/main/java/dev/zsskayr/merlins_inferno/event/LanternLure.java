package dev.zsskayr.merlins_inferno.event;

import java.util.ArrayList;
import java.util.Collections;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.WeakHashMap;

import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.EntityTypeTags;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.MobSpawnSettings.SpawnerData;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.LevelEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * The Witchlight Lantern draws the dead at night. Now and then (a placed lantern on its random tick, a carried one on a timer in
 * {@link WitchlightCarryHandler}) it starts a lure: for a minute, natural monster spawns near it weigh undead entries
 * {@value #UNDEAD_WEIGHT_MULT}x, so the undead take a larger share of what spawns. Where the biome lists no undead at all, a
 * zombie and a skeleton entry are offered instead.
 *
 * <p>Vanilla checks a chosen spawn against the list again (by identity), so the boosted entries are cached and handed out as
 * the same objects every time.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class LanternLure {
    public static final int LURE_TICKS = 1200;
    private static final int RADIUS = 32;
    private static final int UNDEAD_WEIGHT_MULT = 4;

    private record Lure(BlockPos pos, UUID player, long until) {}

    private static final Map<ResourceKey<Level>, List<Lure>> LURES = new HashMap<>();
    private static final Map<SpawnerData, SpawnerData> BOOSTED = Collections.synchronizedMap(new WeakHashMap<>());
    private static final List<SpawnerData> FALLBACK = List.of(
            new SpawnerData(EntityType.ZOMBIE, 100 * UNDEAD_WEIGHT_MULT, 1, 3),
            new SpawnerData(EntityType.SKELETON, 100 * UNDEAD_WEIGHT_MULT, 1, 3));

    private LanternLure() {}

    /** A lure fixed at a placed lantern. */
    public static void lureAt(ServerLevel level, BlockPos pos) {
        add(level, new Lure(pos.immutable(), null, level.getGameTime() + LURE_TICKS));
    }

    /** A lure that follows the player carrying the lantern. */
    public static void lurePlayer(ServerPlayer player) {
        ServerLevel level = player.serverLevel();
        add(level, new Lure(null, player.getUUID(), level.getGameTime() + LURE_TICKS));
    }

    private static synchronized void add(ServerLevel level, Lure lure) {
        LURES.computeIfAbsent(level.dimension(), key -> new ArrayList<>()).add(lure);
    }

    private static synchronized boolean lured(ServerLevel level, BlockPos pos) {
        List<Lure> lures = LURES.get(level.dimension());
        if (lures == null || lures.isEmpty()) return false;
        long now = level.getGameTime();
        lures.removeIf(lure -> lure.until() < now);
        double reach = (double) RADIUS * RADIUS;
        for (Lure lure : lures) {
            BlockPos at = lure.pos();
            if (lure.player() != null) {
                Player player = level.getPlayerByUUID(lure.player());
                if (player == null) continue;
                at = player.blockPosition();
            }
            if (at.distSqr(pos) <= reach) return true;
        }
        return false;
    }

    @SubscribeEvent
    public static void potentialSpawns(LevelEvent.PotentialSpawns event) {
        if (event.getMobCategory() != MobCategory.MONSTER || !(event.getLevel() instanceof ServerLevel level)) return;
        if (!lured(level, event.getPos())) return;

        boolean anyUndead = false;
        for (SpawnerData data : List.copyOf(event.getSpawnerDataList())) {
            if (!data.type.is(EntityTypeTags.UNDEAD)) continue;
            anyUndead = true;
            if (BOOSTED.containsValue(data)) continue;
            SpawnerData boosted = BOOSTED.computeIfAbsent(data, original -> new SpawnerData(original.type,
                    original.getWeight().asInt() * UNDEAD_WEIGHT_MULT, original.minCount, original.maxCount));
            event.removeSpawnerData(data);
            event.addSpawnerData(boosted);
        }
        if (!anyUndead) FALLBACK.forEach(event::addSpawnerData);
    }
}
