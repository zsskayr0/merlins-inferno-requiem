package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import net.minecraft.world.effect.MobEffectInstance;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.extensions.common.IClientMobEffectExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** Circe's hex has no icon, on the HUD or in the inventory: whoever bears it hears what it is. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, bus = EventBusSubscriber.Bus.MOD, value = Dist.CLIENT)
final class HexedDisplay {
    private HexedDisplay() {}

    @SubscribeEvent
    static void register(RegisterClientExtensionsEvent event) {
        event.registerMobEffect(new IClientMobEffectExtensions() {
            @Override public boolean isVisibleInInventory(MobEffectInstance hex) { return false; }
            @Override public boolean isVisibleInGui(MobEffectInstance hex) { return false; }
        }, ModEffects.HEXED.get());
    }
}
