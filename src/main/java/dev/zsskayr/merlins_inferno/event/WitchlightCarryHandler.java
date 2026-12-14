package dev.zsskayr.merlins_inferno.event;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.block.witchlight.DawnLighting;
import dev.zsskayr.merlins_inferno.compat.OptionalCurios;
import dev.zsskayr.merlins_inferno.item.witchlight.WitchlightLanternItem;
import dev.zsskayr.merlins_inferno.item.witchlight.WitchlightTorchItem;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import dev.zsskayr.merlins_inferno.registry.WitchlightCollection;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** Tracks whether the carried flame burns. Its position comes from the player on the rendering client. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class WitchlightCarryHandler {
    public static final int BELT_LANTERN_LIGHT = 13;
    private static final int DARK_CHECK_TICKS = 40;
    private static final int LURE_CHECK_TICKS = 200;
    private static final float LURE_CHANCE = 0.25F;
    private static final Map<UUID, Boolean> DARK = new HashMap<>();

    private WitchlightCarryHandler() {}

    @SubscribeEvent
    public static void tick(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        int light = carriedLight(player);
        UUID id = player.getUUID();
        if (light == 0) {
            DARK.remove(id);
        } else {
            Boolean lit = DARK.get(id);
            if (lit == null || player.tickCount % DARK_CHECK_TICKS == 0) {
                lit = DawnLighting.shouldBeLit(player.serverLevel(), BlockPos.containing(player.getEyePosition()), Boolean.TRUE.equals(lit));
                DARK.put(id, lit);
            }
            if (!lit) light = 0;
        }
        if (player.getData(ModAttachments.WITCHLIGHT_HAND_LIGHT) != light)
            player.setData(ModAttachments.WITCHLIGHT_HAND_LIGHT, light);
        if (light >= BELT_LANTERN_LIGHT && player.tickCount % LURE_CHECK_TICKS == 0 && player.serverLevel().isNight()
                && player.getRandom().nextFloat() < LURE_CHANCE) {
            LanternLure.lurePlayer(player);
        }
    }

    private static int carriedLight(ServerPlayer player) {
        if (!player.isAlive() || player.isSpectator()) return 0;
        var lantern = WitchlightCollection.WITCHLIGHT_LANTERN_ITEM.get();
        if (player.isHolding(lantern)) return WitchlightLanternItem.LIGHT;
        if (OptionalCurios.isEquipped(player, lantern)) return BELT_LANTERN_LIGHT;
        return player.isHolding(WitchlightCollection.WITCHLIGHT_TORCH_ITEM.get()) ? WitchlightTorchItem.LIGHT : 0;
    }

    @SubscribeEvent
    public static void logout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) DARK.remove(player.getUUID());
    }

    @SubscribeEvent
    public static void changeDimension(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) DARK.remove(player.getUUID());
    }
}
