package dev.zsskayr.merlins_inferno.worldgen.wildnest;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.EvergardenChunkGenerator;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestPlan;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestSite;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.packs.resources.ResourceManager;

/** The plans of the wild nests somebody lives in. To make one the nest is grown again, away from the game's own thread. */
public final class NestPlans {
    private static final int KEPT = 12;
    private record Key(long seed, NestSite site) {}
    private static final Map<Key, CompletableFuture<NestPlan>> PLANS = new LinkedHashMap<>(16, .75F, true) {
        @Override protected boolean removeEldestEntry(Map.Entry<Key, CompletableFuture<NestPlan>> eldest) { return size() > KEPT; }
    };

    private NestPlans() {}

    /** That of the wild nest whose land that place lies in, once it is ready; it comes to null where there is none. */
    public static CompletableFuture<NestPlan> about(ServerLevel level, BlockPos home) {
        WildNestPlacement placement = level.getChunkSource().getGenerator() instanceof EvergardenChunkGenerator ? WildNestPlacement.of(level.registryAccess()) : null;
        if (placement == null) return CompletableFuture.completedFuture(null);
        long seed = level.getSeed();
        ResourceManager files = level.getServer().getResourceManager();
        return CompletableFuture.supplyAsync(() -> placement.sites(seed).at(home.getX(), home.getZ(), 0), Util.backgroundExecutor())
                .thenCompose(site -> site == null ? CompletableFuture.completedFuture(null) : of(new Key(seed, site), files));
    }
    private static CompletableFuture<NestPlan> of(Key key, ResourceManager files) {
        synchronized (PLANS) {
            return PLANS.computeIfAbsent(key, k -> CompletableFuture.supplyAsync(() -> NestDwellers.plan(GrownNests.of(k.seed, k.site, files)), Util.backgroundExecutor()));
        }
    }
}
