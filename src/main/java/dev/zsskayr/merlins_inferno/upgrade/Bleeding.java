package dev.zsskayr.merlins_inferno.upgrade;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.Blocks;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Those whom a Hyde's claws opened: a wound each, once a second. A new one takes the place of the last. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
final class Bleeding {
    /** Ticks a wound waits for the moment after another blow to pass, so that it does not open them to the next. */
    private static final int YIELDS = 10;
    private static final Map<UUID, Bleeding> WOUNDED = new HashMap<>();
    private final LivingEntity one;
    private final UUID by;
    private final float each;
    private int left, wait = 20;

    private Bleeding(LivingEntity one, UUID by, float each, int seconds) { this.one = one; this.by = by; this.each = each; left = seconds; }

    static void open(LivingEntity one, Player by, float each, int seconds) {
        if (each > 0 && one.isAlive()) WOUNDED.put(one.getUUID(), new Bleeding(one, by.getUUID(), each, seconds));
    }

    private boolean over() {
        if (one.isRemoved() || !one.isAlive() || !(one.level() instanceof ServerLevel world)) return true;
        if (--wait > 0 || wait > -YIELDS && one.invulnerableTime > 10) return false;
        wait += 20;
        UpgradeEffects.wound(world, one, world.getServer().getPlayerList().getPlayer(by), UpgradeEffects.CLAWS, each);
        world.sendParticles(new BlockParticleOption(ParticleTypes.BLOCK, Blocks.REDSTONE_BLOCK.defaultBlockState()), one.getX(), one.getY(.6), one.getZ(), 6, one.getBbWidth() / 4, .15, one.getBbWidth() / 4, .02);
        return --left <= 0;
    }

    @SubscribeEvent static void tick(ServerTickEvent.Post event) {
        if (WOUNDED.isEmpty()) return;
        // one dying of it may have others opened by whatever answers its death
        for (Bleeding wound : WOUNDED.values().toArray(Bleeding[]::new)) if (wound.over()) WOUNDED.remove(wound.one.getUUID(), wound);
    }
    @SubscribeEvent static void stopped(ServerStoppedEvent event) { WOUNDED.clear(); }
}
