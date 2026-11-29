package dev.zsskayr.merlins_inferno.event;

import net.minecraft.advancements.AdvancementHolder;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.attachment.CircleChangedEvent;
import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;

/**
 * When the world's Circle rises, everyone hears it: a message to the whole server, a roar, and the Overworld sky breaks into a
 * thunderstorm. For the first 13 seconds harmless lightning (visual only: no fire, no damage) falls around every
 * player in the Overworld; after that the storm carries on as ordinary vanilla weather. Every player - online when the bolts stop, or the next time
 * they log in - earns the Circle's advancement, so a late joiner is never left out and nothing is ever handed out twice.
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
        server.getPlayerList().broadcastSystemMessage(Component.translatable("message.merlins_inferno.circle.opened." + circle), false);
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.serverLevel().playSound(null, player.blockPosition(), SoundEvents.ENDER_DRAGON_GROWL, SoundSource.AMBIENT, 1.0F, 0.5F);
        }
        server.overworld().setWeatherParameters(0, STORM_TICKS, true, true);
        barrageLeft = BARRAGE_TICKS;
        net.neoforged.neoforge.network.PacketDistributor.sendToAllPlayers(new dev.zsskayr.merlins_inferno.network.BloodRainPayload(BARRAGE_TICKS));
    }

    @SubscribeEvent
    public void onServerTick(ServerTickEvent.Post event) {
        if (barrageLeft <= 0) return;
        if (--barrageLeft == 0) {
            // The advancement comes once the sky calms down.
            for (ServerPlayer player : event.getServer().getPlayerList().getPlayers()) awardCircles(player);
            return;
        }
        ServerLevel level = event.getServer().overworld();
        RandomSource random = level.random;
        for (ServerPlayer player : level.players()) {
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

    @SubscribeEvent
    public void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        // During the barrage the end of it hands the advancement out.
        if (barrageLeft <= 0 && event.getEntity() instanceof ServerPlayer player) awardCircles(player);
    }

    /** Grants the advancement of every Circle the world has reached; granting one already held does nothing. */
    private static void awardCircles(ServerPlayer player) {
        int circle = ProgressionHelper.circle(player.server);
        if (circle >= ProgressionHelper.SECOND_CIRCLE) award(player, "second_circle");
        if (circle >= ProgressionHelper.THIRD_CIRCLE) award(player, "third_circle");
    }

    private static void award(ServerPlayer player, String path) {
        AdvancementHolder holder = player.server.getAdvancements().get(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path));
        if (holder != null) player.getAdvancements().award(holder, "reached");
    }
}
