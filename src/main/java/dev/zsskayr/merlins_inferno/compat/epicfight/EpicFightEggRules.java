package dev.zsskayr.merlins_inferno.compat.epicfight;

import dev.zsskayr.merlins_inferno.nest.EggCarrying;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import yesman.epicfight.api.event.EpicFightEventHooks;
import yesman.epicfight.skill.SkillSlot;
import yesman.epicfight.skill.SkillSlots;
import yesman.epicfight.world.capabilities.EpicFightCapabilities;
import yesman.epicfight.world.capabilities.entitypatch.player.PlayerPatch;

/**
 * Whoever has an egg under one arm fights with the other in battle mode too: a weapon Epic Fight wields with both hands,
 * from any mod, does not even begin its blow. Rolling and guarding go on. Only loaded when Epic Fight is present.
 */
public final class EpicFightEggRules {
    private EpicFightEggRules() {}

    public static void register() {
        EggCarrying.bothHands = EpicFightEggRules::bothHands;
        EpicFightEventHooks.Player.CAST_SKILL.registerEvent(event -> {
            SkillSlot slot = event.getSkillContainer().getSlot();
            if ((slot == SkillSlots.COMBO_ATTACKS || slot == SkillSlots.WEAPON_INNATE) && EggCarrying.hindered(event.getPlayerPatch().getOriginal())) event.cancel();
        }, "merlins_inferno:egg_under_the_arm");
    }

    private static boolean bothHands(Player player) {
        PlayerPatch<?> patch = EpicFightCapabilities.getEntityPatch(player, PlayerPatch.class);
        return patch != null && !patch.getHoldingItemCapability(InteractionHand.MAIN_HAND).getStyle(patch).canUseOffhand();
    }
}
