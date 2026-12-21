package dev.zsskayr.merlins_inferno.compat.epicfight.vigil;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;

import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.world.capabilities.entitypatch.LivingEntityPatch;
import yesman.epicfight.world.capabilities.entitypatch.player.ServerPlayerPatch;

import dev.zsskayr.merlins_inferno.registry.ModItems;

/**
 * The Vigil's attacks that Epic Fight's combo list cannot express, swapped in for the next combo attack (server side):
 * <ul>
 *   <li>Absolution: an attack within {@value #RIPOSTE_TICKS} ticks of a parry.</li>
 *   <li>Grave Sweep: an attack while crouching on the ground.</li>
 *   <li>Descent: an attack while falling (Epic Fight only gives the air attack while rising).</li>
 * </ul>
 * Only while the Vigil fights alone (two-handed or behind a shield), not with a second Vigil in the off hand.
 */
public final class VigilCombatHooks {
    private VigilCombatHooks() {}

    public static final int RIPOSTE_TICKS = 24;
    private static final Map<UUID, Long> RIPOSTE_UNTIL = new ConcurrentHashMap<>();
    private static boolean registered;

    public static void register() {
        if (registered) return;
        registered = true;
        EpicFightEventHooks.Animation.BEGIN.registerEvent(event -> {
            LivingEntityPatch<?> patch = event.getEntityPatch();
            if (patch.isLogicalClient() || !(patch.getOriginal() instanceof Player player)) return;
            var anim = event.getAnimation();
            if (anim == VigilAnimations.PARRY_RIGHT || anim == VigilAnimations.PARRY_LEFT) {
                RIPOSTE_UNTIL.put(player.getUUID(), player.level().getGameTime() + RIPOSTE_TICKS);
            }
        }, "merlins_inferno:vigil_parry");

        EpicFightEventHooks.Player.COMBO_ATTACK.registerEvent(event -> {
            ServerPlayerPatch patch = event.getPlayerPatch();
            Player player = patch.getOriginal();
            if (!wieldsVigilAlone(player)) return;
            Long until = RIPOSTE_UNTIL.remove(player.getUUID());
            if (until != null && player.level().getGameTime() <= until) {
                event.cancel();
                patch.playAnimationSynchronized(VigilAnimations.ABSOLUTION, 0.0F);
            } else if (player.isShiftKeyDown() && player.onGround()) {
                event.cancel();
                patch.playAnimationSynchronized(VigilAnimations.GRAVE_SWEEP, 0.0F);
            } else if (!player.onGround() && !player.isInWater() && player.getDeltaMovement().y <= -0.05D && player.fallDistance > 0.8F) {
                event.cancel();
                patch.playAnimationSynchronized(VigilAnimations.DESCENT, 0.0F);
            }
        }, "merlins_inferno:vigil_specials");
    }

    private static boolean wieldsVigilAlone(Player player) {
        return player.getItemInHand(InteractionHand.MAIN_HAND).is(ModItems.VIGILS_SORROW.get())
                && !player.getItemInHand(InteractionHand.OFF_HAND).is(ModItems.VIGILS_SORROW.get());
    }
}
