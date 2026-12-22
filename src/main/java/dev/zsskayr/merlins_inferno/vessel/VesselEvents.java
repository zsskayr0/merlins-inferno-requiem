package dev.zsskayr.merlins_inferno.vessel;

import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import java.io.IOException;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;
import net.neoforged.neoforge.event.level.LevelEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import org.slf4j.Logger;

/** Keeps the ledger and the world agreeing. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class VesselEvents {
    private static final Logger LOGGER = LogUtils.getLogger();

    private VesselEvents() {}

    /** Before mobInteract, which would otherwise mount the creature. */
    @SubscribeEvent(priority = EventPriority.LOW)
    static void interact(PlayerInteractEvent.EntityInteract event) {
        var stack = event.getItemStack();
        // A long body is clicked on one of its parts: it is the animal that goes into the vessel.
        var target = event.getTarget() instanceof net.neoforged.neoforge.entity.PartEntity<?> part ? part.getParent() : event.getTarget();
        if (!stack.is(ModItems.SOUL_VESSEL.get()) || stack.has(ModDataComponents.SOUL_CONTENTS.get())
                || !(target instanceof VesselCreature)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (event.getEntity() instanceof ServerPlayer player && !player.getCooldowns().isOnCooldown(stack.getItem())
                && CreatureVessels.store(player, stack, target)) {
            player.getCooldowns().addCooldown(stack.getItem(), 10); // one click, one action
        }
    }

    /** First of all: a stale or copied creature must not reach anything that tracks it. */
    @SubscribeEvent(priority = EventPriority.HIGHEST)
    static void join(EntityJoinLevelEvent event) {
        var entity = event.getEntity();
        if (!(event.getLevel() instanceof ServerLevel level) || !(entity instanceof VesselCreature)
                || CreatureVessels.releasing(entity.getUUID())) return;
        var ledger = CreatureVessels.ledger(level.getServer());
        long seal = CreatureVessels.seal(entity);
        var join = ledger.join(entity.getUUID(), seal, event.loadedFromDisk());
        if (join.keep()) {
            if (join.seal() != seal) entity.getPersistentData().putLong(CreatureVessels.SEAL, join.seal());
        } else {
            LOGGER.warn("Discarding an outdated copy of {} {} at {} in {}; the Soul Vessel record is kept", entity.getType(),
                    entity.getUUID(), entity.blockPosition().toShortString(), level.dimension().location());
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void died(LivingDeathEvent event) {
        var entity = event.getEntity();
        if (!(entity.level() instanceof ServerLevel level) || !(entity instanceof VesselCreature)) return;
        try {
            CreatureVessels.ledger(level.getServer()).died(entity.getUUID(), level.dimension().location().toString());
        } catch (IOException failure) {
            LOGGER.error("Could not record the death of {}", entity.getUUID(), failure);
        }
    }

    @SubscribeEvent
    static void saved(LevelEvent.Save event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        var ledger = CreatureVessels.existingLedger(level.getServer());
        if (ledger == null) return;
        try {
            ledger.levelSaved(level.dimension().location().toString());
        } catch (IOException failure) {
            LOGGER.error("Could not confirm Soul Vessel releases", failure);
        }
    }

    @SubscribeEvent
    static void stopped(ServerStoppedEvent event) {
        var ledger = CreatureVessels.existingLedger(event.getServer());
        if (ledger != null) {
            try {
                ledger.confirmAll();
            } catch (IOException failure) {
                LOGGER.error("Could not confirm Soul Vessel releases", failure);
            }
        }
        CreatureVessels.close(event.getServer());
        VesselEffects.clear();
    }
}
