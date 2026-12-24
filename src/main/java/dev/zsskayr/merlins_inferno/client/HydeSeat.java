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
    private static net.minecraft.world.entity.player.Player turned;
    private static float headYaw, headYawO;
    /** Where each rider's head is drawn, relative to the Hyde, and when it was last moved. */
    private static final class Glance { float degrees; long at = net.minecraft.Util.getMillis(); }
    private static final Map<net.minecraft.world.entity.player.Player, Glance> GLANCES = new WeakHashMap<>();
    /** The head covers most of the way to where it is headed in about three of these. */
    private static final float GLANCE_MS = 110;
    private HydeSeat() {}

    static void track(HydeEntity hyde, dev.zsskayr.merlins_inferno.client.ages.Aged aged, GeoBone body) {
        if (!hyde.isVehicle()) return;
        // saddle_anchor (0,23.2,2), where the logical seat is, against where it is on the back of this one, as it is posed.
        Vector3f joint = new Vector3f(body.getPivotX(), body.getPivotY(), body.getPivotZ());
        Vector3f delta = (aged == null ? new Vector3f(0, 23.2F, 2) : aged.on("body", 0, 23.2F, 2)).sub(joint)
                .rotateX(body.getRotX()).rotateY(body.getRotY()).rotateZ(body.getRotZ()).add(joint)
                .add(-body.getPosX(), body.getPosY() - 23.2F, body.getPosZ() - 2);
        Vec3 offset = new Vec3(-delta.x, delta.y, -delta.z).scale(hyde.getScale() / 16)
                .yRot(-hyde.yBodyRot * Mth.DEG_TO_RAD);
        SEATS.put(hyde, new Sample(hyde.tickCount, offset));
    }

    /**
     * The rider sits facing the way the Hyde does: a glance turns the head only, and past the 50 degrees where vanilla would
     * start dragging the body along, the head goes back to straight ahead. Held back for the drawing alone and put back right
     * after, so view and aim are untouched.
     */
    private static void face(net.minecraft.world.entity.player.Player player, HydeEntity hyde) {
        turned = player;
        headYaw = player.yHeadRot;
        headYawO = player.yHeadRotO;
        float degrees = glance(player, Mth.wrapDegrees(headYaw - hyde.yBodyRot));
        player.yHeadRot = hyde.yBodyRot + degrees;
        player.yHeadRotO = hyde.yBodyRotO + degrees;
    }

    /** Eases towards the look, or back to straight ahead once the look is past 50 degrees, at any frame rate. */
    private static float glance(net.minecraft.world.entity.player.Player player, float look) {
        Glance glance = GLANCES.computeIfAbsent(player, key -> new Glance());
        long now = net.minecraft.Util.getMillis();
        float target = Math.abs(look) > 50 ? 0 : look;
        glance.degrees += (target - glance.degrees) * (1 - (float)Math.exp(-(now - glance.at) / GLANCE_MS));
        glance.at = now;
        return glance.degrees;
    }

    @SubscribeEvent public static void faced(RenderPlayerEvent.Post event) {
        if (event.getEntity() != turned) return;
        turned.yHeadRot = headYaw;
        turned.yHeadRotO = headYawO;
        turned = null;
    }

    @SubscribeEvent public static void ride(RenderPlayerEvent.Pre event) {
        if (!(event.getEntity().getVehicle() instanceof HydeEntity hyde)) return;
        face(event.getEntity(), hyde);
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
                .add(0, .8 * scale * wall, hyde.getBbWidth() * .5 * wall);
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
