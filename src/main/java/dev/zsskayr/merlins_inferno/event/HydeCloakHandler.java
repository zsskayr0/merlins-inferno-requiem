package dev.zsskayr.merlins_inferno.event;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.HydeCloak;
import dev.zsskayr.merlins_inferno.registry.ModTags;

/** The Hyde Cloak's two gifts: no fire harms its wearer, and soul ground and Hyde roads carry them as they carry a Hyde. */
public class HydeCloakHandler {
    private static final ResourceLocation STRIDE_ID = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_cloak_stride");
    private static final ResourceLocation FOOTING_ID = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_cloak_footing");
    private static final AttributeModifier STRIDE = new AttributeModifier(STRIDE_ID, HydeCloak.STRIDE, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    /** Soul sand does not drag at it, as it does not drag at a Hyde. */
    private static final AttributeModifier FOOTING = new AttributeModifier(FOOTING_ID, 1, AttributeModifier.Operation.ADD_VALUE);

    @SubscribeEvent
    public void onIncomingDamage(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof Player player) || player.level().isClientSide) return;
        if (!event.getSource().is(DamageTypeTags.IS_FIRE) || !HydeCloak.wearing(player)) return;
        event.setCanceled(true);
        player.clearFire();
    }

    /** Like Soul Speed, and like the Hyde's own: a hop keeps what the ground underneath gave. */
    @SubscribeEvent
    public void onPlayerTick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (player.level().isClientSide) return;
        AttributeInstance speed = player.getAttribute(Attributes.MOVEMENT_SPEED), footing = player.getAttribute(Attributes.MOVEMENT_EFFICIENCY);
        if (speed == null || footing == null) return;
        boolean had = speed.hasModifier(STRIDE_ID);
        if (!player.onGround() && had) return;
        boolean worn = (had || player.tickCount % 5 == 0) && HydeCloak.wearing(player);
        boolean soul = false, road = false;
        if (worn && player.onGround()) {
            BlockState under = player.level().getBlockState(player.getBlockPosBelowThatAffectsMyMovement());
            soul = under.is(BlockTags.SOUL_SPEED_BLOCKS);
            road = player.level().getBlockState(player.getOnPos()).is(ModTags.Blocks.HYDE_ROAD);
        }
        if (soul || road) {
            if (!had) speed.addTransientModifier(STRIDE);
        } else if (had) speed.removeModifier(STRIDE_ID);
        if (soul) {
            if (!footing.hasModifier(FOOTING_ID)) footing.addTransientModifier(FOOTING);
        } else footing.removeModifier(FOOTING_ID);
    }
}
