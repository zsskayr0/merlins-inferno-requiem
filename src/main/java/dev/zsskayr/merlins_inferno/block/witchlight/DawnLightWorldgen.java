package dev.zsskayr.merlins_inferno.block.witchlight;

import java.util.ArrayDeque;
import java.util.HashMap;
import java.util.Map;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceKey;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.level.ChunkEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * Dawn lights placed by worldgen (structures, dungeons) start the check cycle as soon as their chunk first loads,
 * instead of waiting for a random tick, which could leave them dark for minutes.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class DawnLightWorldgen {
    private static final Map<ResourceKey<Level>, ArrayDeque<Long>> PENDING = new HashMap<>();
    private static final int PER_TICK = 256;

    private DawnLightWorldgen() {}

    @SubscribeEvent
    public static void onChunkLoad(ChunkEvent.Load event) {
        if (!event.isNewChunk() || !(event.getLevel() instanceof ServerLevel level) || !(event.getChunk() instanceof LevelChunk chunk)) return;
        ArrayDeque<Long> queue = null;
        LevelChunkSection[] sections = chunk.getSections();
        int baseX = chunk.getPos().getMinBlockX(), baseZ = chunk.getPos().getMinBlockZ();
        for (int i = 0; i < sections.length; i++) {
            LevelChunkSection section = sections[i];
            if (section.hasOnlyAir() || !section.maybeHas(s -> s.is(DawnLighting.DAWN_LIGHTS))) continue;
            int baseY = chunk.getSectionYFromSectionIndex(i) << 4;
            for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) for (int x = 0; x < 16; x++) {
                if (!section.getBlockState(x, y, z).is(DawnLighting.DAWN_LIGHTS)) continue;
                if (queue == null) queue = PENDING.computeIfAbsent(level.dimension(), k -> new ArrayDeque<>());
                queue.add(BlockPos.asLong(baseX + x, baseY + y, baseZ + z));
            }
        }
    }

    @SubscribeEvent
    public static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        ArrayDeque<Long> queue = PENDING.get(level.dimension());
        if (queue == null || queue.isEmpty()) return;
        for (int n = 0; n < PER_TICK && !queue.isEmpty(); n++) {
            BlockPos pos = BlockPos.of(queue.poll());
            if (!level.isLoaded(pos)) continue;
            BlockState state = level.getBlockState(pos);
            if (state.is(DawnLighting.DAWN_LIGHTS) && state.hasProperty(DawnLighting.LIT)) {
                level.scheduleTick(pos, state.getBlock(), 1 + level.random.nextInt(20));
            }
        }
    }
}
