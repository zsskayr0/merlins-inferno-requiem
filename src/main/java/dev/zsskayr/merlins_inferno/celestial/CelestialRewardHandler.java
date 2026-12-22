package dev.zsskayr.merlins_inferno.celestial;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.TextColor;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingDropsEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.celestial.CelestialBossEntity;

/**
 * Makes sure a valid defeat's rewards can always be recovered (Mikha'el's Broken Trumpet and Celestial Key Fragment are needed
 * for progression, and he only falls once per world). Runs after {@code event.BossRewardChestHandler}, which already put the
 * reward chest at the angel's safe {@link CelestialBossEntity#rewardOrigin origin} if it could; when it could not (no Lootr,
 * no room), this takes the drops:
 * <ol>
 *     <li>with a safe origin, the drops are moved there and protected: they never despawn and nothing but the void destroys them;</li>
 *     <li>with none (death over the void or a lava lake, no safe ground remembered), they go into the world's custody
 *     ({@link RewardEscrow}) and are handed, whole and once, to the first of the players who fought it to stand on safe ground.</li>
 * </ol>
 * Each path takes the one set of drops the death produced, so nothing is duplicated. An invalid death drops nothing at all
 * (see {@link CelestialBossEntity#dropAllDeathLoot}).
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class CelestialRewardHandler {
    private static final int DELIVERY_INTERVAL = 20;
    private static final TextColor RECOVERED = TextColor.fromRgb(0xE6D7A3);

    private CelestialRewardHandler() {
    }

    @SubscribeEvent(priority = EventPriority.LOW)
    static void onDrops(LivingDropsEvent event) {
        if (!(event.getEntity() instanceof CelestialBossEntity boss) || !(boss.level() instanceof ServerLevel level)) {
            return;
        }
        if (!boss.rewardsEarned()) {
            event.setCanceled(true); // an invalid death never rewards
            return;
        }
        BlockPos origin = boss.rewardOrigin();
        if (origin != null) {
            Vec3 at = Vec3.atBottomCenterOf(origin).add(0.0, 0.25, 0.0);
            for (ItemEntity drop : event.getDrops()) {
                drop.setPos(at.x, at.y, at.z);
                drop.setDeltaMovement(Vec3.ZERO);
                protect(drop);
            }
            return;
        }
        List<ItemStack> rewards = new ArrayList<>();
        for (ItemEntity drop : event.getDrops()) {
            if (!drop.getItem().isEmpty()) {
                rewards.add(drop.getItem().copy());
            }
        }
        event.setCanceled(true); // the custody holds them now
        SinCounterData data = SinCounterData.get(level.getServer());
        if (data.escrow().deposit(rewards, boss.rewardClaimants())) {
            data.changed();
        }
        deliverAll(level.getServer());
    }

    /**
     * Gives {@code items} back to {@code owner}: straight into their inventory if they are online, near {@code near} and on safe
     * ground (what does not fit lands protected at their feet); otherwise into the world's custody, handed to them, whole and
     * once, as soon as they are (on their next safe step, or when they log in). Used by the divine altar for the halo and the
     * offering, which must never be lost or left where somebody else could pick them up.
     */
    public static void handOver(ServerLevel level, java.util.UUID owner, List<ItemStack> items, BlockPos near, double reach) {
        List<ItemStack> parcel = items.stream().filter(stack -> !stack.isEmpty()).map(ItemStack::copy).toList();
        if (parcel.isEmpty() || owner == null) {
            return;
        }
        ServerPlayer player = level.getServer().getPlayerList().getPlayer(owner);
        if (player != null && player.serverLevel() == level && canReceive(player)
                && player.distanceToSqr(Vec3.atCenterOf(near)) <= reach * reach) {
            for (ItemStack reward : parcel) {
                ItemStack stack = reward.copy();
                if (!player.getInventory().add(stack) && !stack.isEmpty()) {
                    ItemEntity drop = new ItemEntity(level, player.getX(), player.getY() + 0.25, player.getZ(), stack);
                    drop.setDeltaMovement(Vec3.ZERO);
                    drop.setNoPickUpDelay();
                    drop.setTarget(owner);
                    protect(drop);
                    level.addFreshEntity(drop);
                }
            }
            return;
        }
        SinCounterData data = SinCounterData.get(level.getServer());
        if (data.escrow().deposit(parcel, java.util.Set.of(owner))) {
            data.changed();
        }
        if (player != null) {
            deliver(data, player);
        }
    }

    /** A reward on the ground: never despawns, survives fire, lava, cactus and explosions. */
    static void protect(ItemEntity drop) {
        drop.setUnlimitedLifetime();
        drop.setInvulnerable(true);
    }

    @SubscribeEvent
    static void onServerTick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % DELIVERY_INTERVAL == 0) {
            deliverAll(event.getServer());
        }
    }

    @SubscribeEvent
    static void onLogin(PlayerEvent.PlayerLoggedInEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            deliver(SinCounterData.get(player.server), player);
        }
    }

    private static void deliverAll(MinecraftServer server) {
        SinCounterData data = SinCounterData.get(server);
        if (data.escrow().isEmpty()) {
            return;
        }
        for (ServerPlayer player : server.getPlayerList().getPlayers()) {
            deliver(data, player);
        }
    }

    /** Hands {@code player} every parcel they may claim, once they stand somewhere their overflow can safely land. */
    static void deliver(SinCounterData data, ServerPlayer player) {
        if (!data.escrow().canClaim(player.getUUID()) || !canReceive(player)) {
            return;
        }
        Optional<List<ItemStack>> parcel;
        while ((parcel = data.escrow().claim(player.getUUID())).isPresent()) {
            data.changed();
            for (ItemStack reward : parcel.get()) {
                ItemStack stack = reward.copy();
                if (!player.getInventory().add(stack) && !stack.isEmpty()) {
                    ItemEntity drop = new ItemEntity(player.serverLevel(), player.getX(), player.getY() + 0.25, player.getZ(), stack);
                    drop.setDeltaMovement(Vec3.ZERO);
                    drop.setNoPickUpDelay();
                    protect(drop);
                    player.serverLevel().addFreshEntity(drop);
                }
            }
            player.serverLevel().sendParticles(ParticleTypes.END_ROD, player.getX(), player.getY() + 1.0, player.getZ(), 20, 0.3, 0.6, 0.3, 0.02);
            player.sendSystemMessage(Component.translatable("message.merlins_inferno.celestial.rewards_recovered")
                    .withStyle(style -> style.withColor(RECOVERED)));
        }
    }

    /** Alive, in play, and on solid, dry ground: whatever does not fit in the inventory lands safely at their feet. */
    static boolean canReceive(ServerPlayer player) {
        return player.isAlive() && !player.isSpectator() && player.onGround() && !player.isInLiquid();
    }
}
