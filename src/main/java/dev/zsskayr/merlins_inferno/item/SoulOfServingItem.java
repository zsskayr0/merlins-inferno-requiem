package dev.zsskayr.merlins_inferno.item;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour;
import dev.zsskayr.merlins_inferno.entity.courser.CourserBehaviour;
import dev.zsskayr.merlins_inferno.entity.courser.CourserEntity;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalBehaviour;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.NeutralMob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.EventHooks;
import net.neoforged.neoforge.event.entity.player.PlayerInteractEvent;

/** Reusable creative tool. Keep the mob's identity, equipment, age and appearance intact. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class SoulOfServingItem extends Item {
    public SoulOfServingItem(Properties properties) {
        super(properties);
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.AQUA));
    }

    // Run before mobInteract can mount a horse or change a seated pet's orders.
    @SubscribeEvent(priority = EventPriority.LOW)
    public static void interact(PlayerInteractEvent.EntityInteract event) {
        // A long body is clicked on one of its parts: the soul is meant for the animal they belong to.
        var target = event.getTarget() instanceof net.neoforged.neoforge.entity.PartEntity<?> part ? part.getParent() : event.getTarget();
        if (!(event.getItemStack().getItem() instanceof SoulOfServingItem soul) || !(target instanceof Mob mob)) return;
        event.setCanceled(true);
        event.setCancellationResult(InteractionResult.sidedSuccess(event.getLevel().isClientSide));
        if (!(event.getLevel() instanceof ServerLevel level)) return;

        Player player = event.getEntity();
        boolean strengthening = mob instanceof HydeEntity hyde && hyde.owned() || mob instanceof KrandalEntity krandal && krandal.owned() || mob instanceof CourserEntity courser && courser.owned();
        String reason = tryUse(player, mob);
        if (reason != null) {
            player.displayClientMessage(Component.translatable(soul.getDescriptionId() + "." + reason), true);
            return;
        }

        if (strengthening && mob instanceof HydeEntity hyde) {
            HydeBehaviour.tell(player, "bond", hyde.friendship());
        } else if (strengthening && mob instanceof KrandalEntity krandal) {
            KrandalBehaviour.tell(player, "bond", Component.translatable("message.merlins_inferno.hyde."
                    + krandal.friendship().name().toLowerCase(java.util.Locale.ROOT)));
        } else if (strengthening && mob instanceof CourserEntity courser) {
            CourserBehaviour.tell(player, "bond", Component.translatable("message.merlins_inferno.hyde." + courser.friendship().name().toLowerCase(java.util.Locale.ROOT)));
        } else if (mob instanceof KrandalEntity || mob instanceof CourserEntity || mob instanceof WyvernEntity) {
            // Its own taming has already said so and settled it.
        } else {
            mob.getNavigation().stop();
            mob.setTarget(null);
            if (mob instanceof NeutralMob neutral) neutral.stopBeingAngry();
            player.displayClientMessage(Component.translatable(soul.getDescriptionId() + ".tamed", mob.getDisplayName()), true);
        }
        if (!(mob instanceof AbstractHorse)) { // tameWithName already sends hearts
            level.sendParticles(ParticleTypes.HEART, mob.getX(), mob.getY(.9), mob.getZ(), 7, .4, .25, .4, .03);
        }
    }

    /** Returns the localized failure suffix or null after taming or advancing a bond. */
    private static String tryUse(Player player, Mob mob) {
        if (!player.isCreative() || player.isSpectator()) return "creative";
        if (!player.isAlive() || !mob.isAlive() || mob.isVehicle() || mob.level() != player.level()) return "unavailable";
        if (mob instanceof HydeEntity hyde) {
            if (!hyde.owned()) return hyde.bind(player) ? null : "unavailable";
            if (!hyde.mayRide(player)) return "owned";
            return hyde.advanceCreativeBond(player) ? null : "maximum";
        }
        if (mob instanceof KrandalEntity krandal) {
            if (!krandal.owned()) return krandal.bind(player) ? null : "unavailable";
            if (!krandal.mayRide(player)) return "owned";
            return krandal.advanceCreativeBond(player) ? null : "maximum";
        }
        if (mob instanceof CourserEntity courser) {
            if (!courser.owned()) return courser.bind(player) ? null : "unavailable";
            if (!courser.mayRide(player)) return "owned";
            return courser.advanceCreativeBond(player) ? null : "maximum";
        }
        if (mob instanceof WyvernEntity wyvern) {
            if (!wyvern.owned()) return wyvern.bind(player) ? null : "unavailable";
            if (!wyvern.mayRide(player)) return "owned";
            return wyvern.advanceCreativeBond(player) ? null : "maximum";
        }
        if (mob instanceof OwnableEntity owned && owned.getOwnerUUID() != null) return "owned";
        if (mob instanceof TamableAnimal animal) {
            if (animal.isTame()) return "owned";
            if (EventHooks.onAnimalTame(animal, player)) return "unavailable";
            animal.tame(player);
            return null;
        }
        if (mob instanceof AbstractHorse horse) {
            if (horse.isTamed()) return "owned";
            if (EventHooks.onAnimalTame(horse, player)) return "unavailable";
            return horse.tameWithName(player) ? null : "unavailable";
        }
        return "unsupported";
    }
}
