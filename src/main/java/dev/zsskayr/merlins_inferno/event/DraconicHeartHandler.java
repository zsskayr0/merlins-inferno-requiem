package dev.zsskayr.merlins_inferno.event;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.boss.enderdragon.EnderDragon;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;

import dev.zsskayr.merlins_inferno.registry.ModItems;

/** Every player in the dragon's dimension when it dies gets one Draconic Heart, straight into the inventory (dropped at their feet if full). */
public class DraconicHeartHandler {
    @SubscribeEvent
    public void onDeath(LivingDeathEvent event) {
        if (!(event.getEntity() instanceof EnderDragon dragon) || !(dragon.level() instanceof ServerLevel level)) return;
        for (ServerPlayer player : level.players()) {
            ItemStack heart = new ItemStack(ModItems.DRACONIC_HEART.get());
            if (!player.getInventory().add(heart)) player.drop(heart, false);
        }
    }
}
