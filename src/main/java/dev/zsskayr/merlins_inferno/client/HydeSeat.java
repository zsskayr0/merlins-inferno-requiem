package dev.zsskayr.merlins_inferno.client;

import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;

/** Cosmetic saddle displacement in the entity dispatcher's per-player pose.
 * The logical seat, camera, reach and vehicle packets are untouched. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class HydeSeat {
    private record Sample(int tick, Vec3 shift) {}
    private static final Map<HydeEntity, Sample> SEATS = new WeakHashMap<>();
    private HydeSeat() {}

    static void track(HydeEntity hyde, GeoBone body) {
        if (!hyde.isVehicle()) return;
        // saddle_anchor (0,23.2,2) relative to body pivot (0,19,1).
        Vector3f delta = new Vector3f(0, 4.2F, 1)
                .rotateX(body.getRotX()).rotateY(body.getRotY()).rotateZ(body.getRotZ())
                .add(-body.getPosX(), body.getPosY() - 4.2F, body.getPosZ() - 1);
        Vec3 offset = new Vec3(-delta.x, delta.y, -delta.z).scale(1.0 / 16)
                .yRot(-hyde.yBodyRot * Mth.DEG_TO_RAD);
        SEATS.put(hyde, new Sample(hyde.tickCount, offset));
    }

    @SubscribeEvent public static void ride(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity().getVehicle() instanceof HydeEntity hyde)) return;
        Sample seat = SEATS.get(hyde);
        Vec3 shift = seat == null || hyde.tickCount - seat.tick > 1 ? Vec3.ZERO : seat.shift;
        var pose = event.getPoseStack();
        var player = event.getEntity();
        float partial = event.getPartialTick();
        float wall = hyde.wallAmount(partial);
        if (wall <= 0 || player == Minecraft.getInstance().player
                && Minecraft.getInstance().options.getCameraType().isFirstPerson()) {
            if (!hyde.onWall()) pose.translate(shift.x, shift.y, shift.z);
            return;
        }

        // Rotate the animated saddle with HydeRenderer, then pivot the rider at the hips.
        float yaw = Mth.rotLerp(partial, hyde.yBodyRotO, hyde.yBodyRot);
        float radians = yaw * Mth.DEG_TO_RAD;
        double scale = hyde.getScale();
        Vec3 anchor = new Vec3(0, 1.45 * scale, -.125 * scale)
                .add(shift.yRot(radians)).xRot(wall * Mth.HALF_PI)
                .add(0, .8 * wall, hyde.getBbWidth() * .5 * wall);
        double hips = .75 * player.getScale();
        Vec3 relative = player.getPosition(partial).subtract(hyde.getPosition(partial));
        Vec3 target = anchor.add(0, 0, -.08 * wall).yRot(-radians);
        Vec3 offset = shift.lerp(target.subtract(relative).subtract(0, hips, 0), wall);
        pose.translate(offset.x, offset.y + hips, offset.z);
        pose.mulPose(Axis.YP.rotationDegrees(-yaw));
        pose.mulPose(Axis.XP.rotationDegrees(-55 * wall));
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.translate(0, -hips, 0);
    }
}
