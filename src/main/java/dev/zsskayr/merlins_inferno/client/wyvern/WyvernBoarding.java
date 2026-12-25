package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernPart;
import dev.zsskayr.merlins_inferno.network.WyvernFlightPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The use button at one's own wyvern in the air: onto its back, from further than an arm reaches. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class WyvernBoarding {
    /** Ticks the button has been down: held on, as wings are held open, it takes hold of nobody who happens to fly by. */
    private static int held;
    private WyvernBoarding() {}

    @SubscribeEvent static void tick(ClientTickEvent.Pre event) { held = Minecraft.getInstance().options.keyUse.isDown() ? held + 1 : 0; }

    @SubscribeEvent(priority = EventPriority.HIGHEST) static void use(InputEvent.InteractionKeyMappingTriggered event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.isUseItem() || event.getHand() != InteractionHand.MAIN_HAND || held > 2 || mc.player == null || mc.player.isSpectator()
                || mc.hitResult != null && mc.hitResult.getType() != HitResult.Type.MISS || mc.player.getMainHandItem().getUseAnimation() != UseAnim.NONE) return;
        WyvernEntity mob = aimed(mc.player);
        if (mob == null || mob.moment() == null) return;
        PacketDistributor.sendToServer(new WyvernFlightPayload(mob.getId(), WyvernFlightPayload.BOARD, 0, mob.moment()));
        event.setCanceled(true);
    }
    /** The one that is looked at, a little to the side of it still counts. */
    private static WyvernEntity aimed(Player player) {
        Vec3 eye = player.getEyePosition(), to = eye.add(player.getViewVector(1).scale(WyvernEntity.GRASP + 4));
        WyvernEntity best = null;
        double least = Double.MAX_VALUE;
        for (WyvernEntity mob : player.level().getEntitiesOfClass(WyvernEntity.class, player.getBoundingBox().inflate(WyvernEntity.GRASP + 8), one -> one.boards(player))) {
            double near = hit(mob.getBoundingBox(), eye, to);
            for (WyvernPart part : mob.getParts()) near = Math.min(near, hit(part.getBoundingBox(), eye, to));
            if (near < least) {
                least = near;
                best = mob;
            }
        }
        return best;
    }
    private static double hit(AABB box, Vec3 eye, Vec3 to) {
        AABB wide = box.inflate(.4);
        return wide.contains(eye) ? 0 : wide.clip(eye, to).map(at -> at.distanceToSqr(eye)).orElse(Double.MAX_VALUE);
    }
}
