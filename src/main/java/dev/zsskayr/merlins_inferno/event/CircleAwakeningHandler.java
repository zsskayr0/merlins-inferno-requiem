package dev.zsskayr.merlins_inferno.event;

import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import dev.zsskayr.merlins_inferno.attachment.CircleChangedEvent;
import dev.zsskayr.merlins_inferno.registry.ModSounds;

/**
 * When the world's Circle rises, everyone hears it: the Circle's title on every screen (grimmorium.CircleHerald), a sequence of sounds, and the Overworld sky breaks into a
 * thunderstorm. For the first 13 seconds harmless lightning (visual only: no fire, no damage) falls around every
 * player, in whatever open-sky dimension they stand; after that the storm carries on as ordinary vanilla weather. A Circle
 * opening is only seen and heard: it grants no advancement.
 */
public class CircleAwakeningHandler {
    private static final int BARRAGE_TICKS = 13 * 20;
    /** Chance, per tick and per player, of a bolt during the barrage. */
    private static final float BOLT_CHANCE = 0.6F;
    /** How long the storm lasts as vanilla weather once it starts (10 minutes). */
    private static final int STORM_TICKS = 10 * 60 * 20;

    private int barrageLeft;

    @SubscribeEvent
    public void onCircleChanged(CircleChangedEvent event) {
        if (!event.isIncrease()) return;
        MinecraftServer server = event.getServer();
        int circle = event.getNewCircle();
        // Boom at once, the monster 1.6 s later, the scream 1.5 s after the monster starts.
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            queueSound(player, 0, ModSounds.CIRCLE_BOOM.get());
            queueSound(player, 32, ModSounds.CIRCLE_MONSTER.get());
            queueSound(player, 62, ModSounds.CIRCLE_SCREAM.get());
        }
        server.overworld().setWeatherParameters(0, STORM_TICKS, true, true);
        barrageLeft = BARRAGE_TICKS;
    }

    private record PendingSound(java.util.UUID player, SoundEvent sound, int[] left) {}

    private final java.util.List<PendingSound> pending = new java.util.ArrayList<>();

    private void queueSound(ServerPlayer player, int delay, SoundEvent sound) {
        pending.add(new PendingSound(player.getUUID(), sound, new int[] {delay}));
    }

    private void tickSounds(MinecraftServer server) {
        var it = pending.iterator();
        while (it.hasNext()) {
            PendingSound p = it.next();
            if (p.left()[0]-- > 0) continue;
            it.remove();
            ServerPlayer player = server.getPlayerList().getPlayer(p.player());
            if (player != null) player.serverLevel().playSound(null, player.blockPosition(), p.sound(), SoundSource.AMBIENT, 2.0F, 1.0F);
        }
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (!pending.isEmpty()) tickSounds(event.getServer());
        if (barrageLeft <= 0) return;
        if (--barrageLeft == 0) return;
        for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) {
            ServerLevel level = player.serverLevel();
            if (level.dimensionType().hasCeiling()) continue;
            RandomSource random = level.random;
            if (random.nextFloat() < BOLT_CHANCE) {
                double angle = random.nextDouble() * Math.PI * 2;
                double distance = 6 + random.nextDouble() * 42;
                int x = (int) Math.floor(player.getX() + Math.cos(angle) * distance);
                int z = (int) Math.floor(player.getZ() + Math.sin(angle) * distance);
                if (!level.hasChunkAt(new BlockPos(x, 0, z))) continue;
                BlockPos ground = level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING, new BlockPos(x, 0, z));
                LightningBolt bolt = EntityType.LIGHTNING_BOLT.create(level);
                if (bolt == null) continue;
                bolt.moveTo(ground.getX() + 0.5, ground.getY(), ground.getZ() + 0.5);
                bolt.setVisualOnly(true);
                level.addFreshEntity(bolt);
            }
        }
    }
}
