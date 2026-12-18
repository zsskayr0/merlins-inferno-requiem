package dev.zsskayr.merlins_inferno.celestial;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.UUID;

import javax.annotation.Nullable;

import com.mojang.logging.LogUtils;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LightningBolt;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.OwnableEntity;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.entity.player.PlayerWakeUpEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import org.slf4j.Logger;

import dev.zsskayr.merlins_inferno.Config;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.attachment.ProgressionHelper;
import dev.zsskayr.merlins_inferno.entity.celestial.CelestialBossEntity;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModTags;

/**
 * Feeds the world's {@link CelestialPursuit} with what happens in the world (handoff RC-C2). Everything here is dormant below
 * Circle II.
 * <ul>
 *     <li><b>Sins:</b> a player (or their tamed animal) killing an entity of {@code merlins_inferno:sinful_kills} adds its
 *     configured weight to the world's count and to that player's share.</li>
 *     <li><b>The daily roll:</b> once per Overworld day, while anyone is online ({@link CelestialPursuit#evaluateDay}).</li>
 *     <li><b>The descent:</b> a pending angel goes to a sinner (a player with a share of the count) who is online and fit for
 *     it: alive, in survival, on solid ground, out of combat, at more than half health, not just arrived. Waking up after
 *     sleeping comes first; a sinner who does not sleep is visited after {@link PursuitSettings#calmTicks}. The angel needs a
 *     fair spot ({@link CelestialManifestation}); if no sinner or no spot fits, it stays pending, without a new roll.</li>
 *     <li><b>Outcomes:</b> the angel killing its prey ends the manifestation and puts the chance back at the start; the angel
 *     falling is the world's victory (see {@link #onHunterFell} for whose blows count). Everything else - the prey getting away,
 *     logging out, changing dimension or dying some other way, the time running out, the angel lost or dying with no player's
 *     blow - only interrupts it: the angel ascends and is pending again, back after
 *     {@link PursuitSettings#retryCooldownTicks}, with the chance untouched.</li>
 * </ul>
 * One angel at a time per world: the pursuit tracks a single hunter by UUID. The hunter is never saved to disk, so a lost
 * reference (unloaded chunk, restart, crash) is noticed by the watchdog and interrupts the manifestation like an escape: a
 * restart or an unload never gets anyone out of the pursuit, and never duplicates the angel.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class CelestialPursuitHandler {
    private static final Logger LOGGER = LogUtils.getLogger();
    private static final long DAY_LENGTH = 24000L;
    private static final int CHECK_INTERVAL = 20;
    /** Ticks after waking in which a pending angel takes that moment. */
    private static final long WAKE_WINDOW = 200L;
    /** Ticks since the last blow given or taken for a player to count as out of combat. */
    private static final int COMBAT_COOLDOWN = 200;
    /** Ticks a missing hunter is given (it may still be loading) before the watchdog ends its manifestation. */
    private static final long LOST_HUNTER_GRACE = 100L;

    private static final TextColor OMEN = TextColor.fromRgb(0xE6D7A3);
    private static final TextColor DESCENT = TextColor.fromRgb(0xF5EBC4);
    private static final TextColor SILENCE = TextColor.fromRgb(0xA9B8CF);

    private CelestialPursuitHandler() {
    }

    static PursuitSettings settings() {
        return Config.celestialPursuit;
    }

    public static long today(MinecraftServer server) {
        return Math.floorDiv(server.overworld().getDayTime(), DAY_LENGTH);
    }

    public static boolean isOpen(MinecraftServer server) {
        return ProgressionHelper.circle(server) >= ProgressionHelper.SECOND_CIRCLE;
    }

    // --- sins and deaths ---

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onLivingDeath(LivingDeathEvent event) {
        LivingEntity victim = event.getEntity();
        if (!(victim.level() instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        if (victim instanceof ServerPlayer player) {
            onPlayerDeath(server, player, event.getSource());
        } else if (victim.getType().is(ModTags.EntityTypes.SINFUL_KILLS) && isOpen(server)) {
            ServerPlayer sinner = sinner(event.getSource());
            if (sinner != null) {
                addSins(server, sinner, settings().weightOf(BuiltInRegistries.ENTITY_TYPE.getKey(victim.getType()).toString()));
            }
        }
    }

    /** The player a death is blamed on: the killer, or the owner of the tamed animal that killed. */
    @Nullable
    static ServerPlayer sinner(DamageSource source) {
        Entity killer = source.getEntity();
        if (killer instanceof ServerPlayer player) {
            return player;
        }
        if (killer instanceof OwnableEntity owned && owned.getOwner() instanceof ServerPlayer owner) {
            return owner;
        }
        return null;
    }

    /** Adds sins in {@code player}'s name; says the one line ever said about them when the pursuit wakes. */
    public static void addSins(MinecraftServer server, ServerPlayer player, int amount) {
        SinCounterData data = SinCounterData.get(server);
        if (amount <= 0) {
            return;
        }
        boolean woke = data.pursuit().addSins(player.getUUID(), amount, today(server), settings());
        data.changed();
        if (woke) {
            LOGGER.debug("The celestial pursuit woke (sins {})", data.pursuit().sins());
            for (ServerPlayer online : server.getPlayerList().getPlayers()) {
                if (data.pursuit().isSinner(online.getUUID())) {
                    online.sendSystemMessage(line("message.merlins_inferno.celestial.noticed", OMEN));
                }
            }
        }
    }

    private static void onPlayerDeath(MinecraftServer server, ServerPlayer player, DamageSource source) {
        SinCounterData data = SinCounterData.get(server);
        CelestialPursuit pursuit = data.pursuit();
        if (!player.getUUID().equals(pursuit.hunted().orElse(null))) {
            return;
        }
        CelestialBossEntity hunter = findHunter(server, pursuit.hunter().orElse(null));
        boolean byHunter = hunter != null && (source.getEntity() == hunter || player.getKillCredit() == hunter);
        if (byHunter) {
            pursuit.endHunt(); // the angel's work is done: same angel next time, chance from the start
            data.changed();
            hunter.ascend();
            player.sendSystemMessage(line("message.merlins_inferno.celestial.not_forgotten", OMEN));
        } else {
            interrupt(server, data, hunter); // died to something else: the angel will be back
        }
    }

    /**
     * Whether a Celestial's death is a valid defeat, decided just before its loot drops: a player must have hurt it (whoever
     * struck last), and a hunter sent by the pursuit must still be the world's current one. An invalid death (a {@code /kill},
     * the void, the environment alone, a stray hunter) earns no rewards ({@link CelestialRewards#earned}).
     */
    public static boolean isValidDefeat(CelestialBossEntity boss) {
        if (!(boss.level() instanceof ServerLevel level)) {
            return false;
        }
        boolean sent = boss.hunted() != null;
        return CelestialRewards.earned(boss.wasHurtByAnyPlayer(), sent,
                sent && SinCounterData.get(level.getServer()).pursuit().isHunter(boss.getUUID()));
    }

    /**
     * The world's hunter fell. A valid defeat ({@link #isValidDefeat}) is the world's victory; any other death only interrupts
     * its manifestation - the encounter is pending again, with no rewards and no progress.
     */
    public static void onHunterFell(CelestialBossEntity boss) {
        if (!(boss.level() instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        SinCounterData data = SinCounterData.get(server);
        CelestialPursuit pursuit = data.pursuit();
        if (!pursuit.isHunter(boss.getUUID())) {
            return;
        }
        if (boss.rewardsEarned()) {
            pursuit.onDefeated(boss.stage());
            data.changed();
            broadcast(server, line(boss.stage() == CelestialStage.GEVRIEL
                    ? "message.merlins_inferno.celestial.gevriel.fallen" : "message.merlins_inferno.celestial.mikhael.fallen", SILENCE));
        } else {
            interrupt(server, data, null);
        }
    }

    // --- the hunter's own checks ---

    /** Run by a hunting angel every second: it ascends when its manifestation is interrupted. */
    public static void checkHunter(CelestialBossEntity boss) {
        if (!(boss.level() instanceof ServerLevel level)) {
            return;
        }
        MinecraftServer server = level.getServer();
        SinCounterData data = SinCounterData.get(server);
        CelestialPursuit pursuit = data.pursuit();
        if (!pursuit.isHunter(boss.getUUID())) {
            boss.ascend(); // a stray: its manifestation was ended or reset
            return;
        }
        ServerPlayer prey = boss.prey();
        if (prey != null && !prey.isAlive()) {
            return; // the death handler settles it
        }
        PursuitSettings settings = settings();
        boolean over = prey == null || prey.level() != boss.level()
                || prey.distanceToSqr(boss) > (double) settings.leashDistance() * settings.leashDistance()
                || level.getGameTime() - pursuit.manifestedAt() > settings.maxManifestationTicks();
        if (over) {
            interrupt(server, data, boss);
        }
    }

    // --- the world clock ---

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        if (server.getTickCount() % CHECK_INTERVAL != 0 || !isOpen(server)) {
            return;
        }
        SinCounterData data = SinCounterData.get(server);
        CelestialPursuit pursuit = data.pursuit();
        if (!pursuit.enabled()) {
            return;
        }
        long now = server.overworld().getGameTime();
        if (!server.getPlayerList().getPlayers().isEmpty()) {
            CelestialPursuit.DayResult result = pursuit.evaluateDay(today(server), server.overworld().random.nextDouble(), now, settings());
            if (result != CelestialPursuit.DayResult.ALREADY_EVALUATED) {
                data.changed();
                LOGGER.debug("Celestial pursuit, day {}: {}", today(server), result);
            }
        }
        if (pursuit.hunter().isPresent() && findHunter(server, pursuit.hunter().get()) == null
                && now - pursuit.manifestedAt() > LOST_HUNTER_GRACE) {
            interrupt(server, data, null); // the hunter was lost (unloaded, restart): it will be back

        }
        if (pursuit.mayDescend(now)) {
            tryManifest(server, null);
        }
    }

    @SubscribeEvent
    static void onWakeUp(PlayerWakeUpEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            player.setData(ModAttachments.CELESTIAL_WOKE_AT, player.serverLevel().getGameTime());
        }
    }

    @SubscribeEvent
    static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            preyLeft(player);
        }
    }

    @SubscribeEvent
    static void onChangedDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            preyLeft(player);
        }
    }

    /** The prey left the hunter's reach: the manifestation is interrupted, the hunter ascends and will be back. */
    private static void preyLeft(ServerPlayer player) {
        MinecraftServer server = player.server;
        SinCounterData data = SinCounterData.get(server);
        CelestialPursuit pursuit = data.pursuit();
        if (!player.getUUID().equals(pursuit.hunted().orElse(null))) {
            return;
        }
        interrupt(server, data, findHunter(server, pursuit.hunter().orElse(null)));
    }

    /** Interrupts the current manifestation: the angel (if loaded) ascends and is pending again after the cooldown. */
    private static void interrupt(MinecraftServer server, SinCounterData data, @Nullable CelestialBossEntity hunter) {
        if (data.pursuit().interruptHunt(server.overworld().getGameTime(), settings().retryCooldownTicks())) {
            data.changed();
        }
        if (hunter != null) {
            hunter.ascend();
        }
    }

    // --- the descent ---

    /**
     * Sends the pending angel, if its cooldown is over, a sinner is fit for it and a spot is found. With {@code forced} (debug)
     * only that player is considered, and only the spot is asked (no cooldown, no fitness). Returns the angel, or {@code null}
     * if it stays pending.
     */
    @Nullable
    public static CelestialBossEntity tryManifest(MinecraftServer server, @Nullable ServerPlayer forced) {
        SinCounterData data = SinCounterData.get(server);
        CelestialPursuit pursuit = data.pursuit();
        long now = server.overworld().getGameTime();
        if (!pursuit.pending() || pursuit.hunter().isPresent() || !pursuit.stage().isNamed()
                || forced == null && !pursuit.mayDescend(now)) {
            return null;
        }
        PursuitSettings settings = settings();
        List<ServerPlayer> candidates = new ArrayList<>();
        if (forced != null) {
            candidates.add(forced);
        } else {
            List<ServerPlayer> woke = new ArrayList<>();
            List<ServerPlayer> calm = new ArrayList<>();
            for (ServerPlayer player : server.getPlayerList().getPlayers()) {
                if (!pursuit.isSinner(player.getUUID()) || !isFit(player, settings)) {
                    continue;
                }
                long wokeAt = player.getData(ModAttachments.CELESTIAL_WOKE_AT);
                if (wokeAt != Long.MIN_VALUE && wokeAt >= pursuit.retryAfter() && player.serverLevel().getGameTime() - wokeAt <= WAKE_WINDOW) {
                    woke.add(player);
                } else if (now - pursuit.pendingSince() >= settings.calmTicks()) {
                    calm.add(player);
                }
            }
            Collections.shuffle(woke, new java.util.Random(server.overworld().random.nextLong()));
            Collections.shuffle(calm, new java.util.Random(server.overworld().random.nextLong()));
            candidates.addAll(woke);
            candidates.addAll(calm);
        }
        for (ServerPlayer prey : candidates) {
            CelestialBossEntity angel = descend(server, data, prey, settings);
            if (angel != null) {
                return angel;
            }
        }
        return null;
    }

    /** Whether {@code player} may receive an angel now. */
    public static boolean isFit(ServerPlayer player, PursuitSettings settings) {
        ServerLevel level = player.serverLevel();
        return player.isAlive() && !player.isSpectator() && !player.isCreative() && !player.isSleeping()
                && level.getDifficulty() != Difficulty.PEACEFUL
                && !settings.excludedDimensions().contains(level.dimension().location().toString())
                && player.onGround() && !player.isInLiquid() && !player.isFallFlying() && !player.isPassenger()
                && player.getHealth() >= player.getMaxHealth() * 0.5F
                && player.tickCount >= settings.arrivalGraceTicks()
                && outOfCombat(player);
    }

    private static boolean outOfCombat(ServerPlayer player) {
        boolean hurt = player.getLastHurtByMob() != null && player.tickCount - player.getLastHurtByMobTimestamp() < COMBAT_COOLDOWN;
        boolean hitting = player.getLastHurtMob() != null && player.tickCount - player.getLastHurtMobTimestamp() < COMBAT_COOLDOWN;
        return !hurt && !hitting;
    }

    @Nullable
    private static CelestialBossEntity descend(MinecraftServer server, SinCounterData data, ServerPlayer prey, PursuitSettings settings) {
        CelestialPursuit pursuit = data.pursuit();
        ServerLevel level = prey.serverLevel();
        EntityType<? extends CelestialBossEntity> type = pursuit.stage() == CelestialStage.GEVRIEL
                ? ModEntityTypes.GEVRIEL.get() : ModEntityTypes.MIKHAEL.get();
        CelestialBossEntity angel = type.create(level);
        if (angel == null) {
            return null;
        }
        BlockPos spot = CelestialManifestation.findSpot(level, prey, angel, settings);
        if (spot == null) {
            return null;
        }
        float yaw = (float) (Math.atan2(prey.getZ() - (spot.getZ() + 0.5), prey.getX() - (spot.getX() + 0.5)) * (180.0 / Math.PI)) - 90.0F;
        angel.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5, yaw, 0.0F);
        angel.setYHeadRot(yaw);
        angel.setOnGround(false);
        angel.setHunted(prey.getUUID());
        angel.setLastSafeGround(spot);
        angel.finalizeSpawn(level, level.getCurrentDifficultyAt(spot), MobSpawnType.EVENT, null);
        if (!level.addFreshEntity(angel)) {
            return null;
        }
        angel.setTarget(prey);
        pursuit.beginHunt(angel.getUUID(), prey.getUUID(), level.getGameTime());
        data.changed();

        LightningBolt light = EntityType.LIGHTNING_BOLT.create(level);
        if (light != null) {
            light.moveTo(spot.getX() + 0.5, spot.getY(), spot.getZ() + 0.5);
            light.setVisualOnly(true);
            level.addFreshEntity(light);
        }
        level.sendParticles(ParticleTypes.END_ROD, spot.getX() + 0.5, spot.getY() + 1.5, spot.getZ() + 0.5, 80, 0.5, 2.5, 0.5, 0.04);
        broadcast(server, line(angel.stage() == CelestialStage.GEVRIEL
                ? "message.merlins_inferno.celestial.gevriel.descended" : "message.merlins_inferno.celestial.mikhael.descended", DESCENT));
        LOGGER.debug("{} descended upon {} at {}", type, prey.getGameProfile().getName(), spot);
        return angel;
    }

    // --- helpers ---

    @Nullable
    public static CelestialBossEntity findHunter(MinecraftServer server, @Nullable UUID id) {
        if (id == null) {
            return null;
        }
        for (ServerLevel level : server.getAllLevels()) {
            if (level.getEntity(id) instanceof CelestialBossEntity boss && boss.isAlive()) {
                return boss;
            }
        }
        return null;
    }

    private static MutableComponent line(String key, TextColor color) {
        return Component.translatable(key).withStyle(style -> style.withColor(color));
    }

    /** World events are told to everyone, like Terraria's; nothing personal (sins, chances, rolls) ever is. */
    private static void broadcast(MinecraftServer server, Component message) {
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            player.sendSystemMessage(message);
        }
    }
}
