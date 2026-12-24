package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * Keeps a Krandal's riders on its back as the clips move it: the place under them rises, dips, banks and, through the
 * roll, goes all the way round, and they go with it. Drawing only, as HydeSeat is for the Hyde: the logical seat, the
 * view, reach and the vehicle packets are untouched.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class KrandalSeat {
    /** Where a seat has gone from its place at rest, and how the body under it is turned, both in the world's axes. */
    private record Place(Vec3 shift, Quaternionf turn) {}
    private record Sample(int tick, Place front, Place behind) {}
    private static final Map<KrandalEntity, Sample> SEATS = new WeakHashMap<>();
    /** A rider is held at the hips: this far over the feet, the point the body's turning swings them about. */
    private static final float HOLD = .6F;

    private static Player turned;
    private static float headYaw, headYawO;
    private static final class Glance { float degrees; long at = Util.getMillis(); }
    private static final Map<Player, Glance> GLANCES = new WeakHashMap<>();
    private static final float GLANCE_MS = 110;

    private KrandalSeat() {}

    /** Called once the frame's clip is on the bones. The first rider lies on the thorax, the second sits on the body. */
    static void track(KrandalEntity krandal, dev.zsskayr.merlins_inferno.client.ages.Aged aged, GeoBone root, GeoBone body, GeoBone thorax) {
        Matrix4f back = bone(bone(new Matrix4f(), root), body);
        Matrix4f chest = bone(new Matrix4f(back), thorax);
        float yaw = krandal.yBodyRot * Mth.DEG_TO_RAD;
        Vector3f front = new Vector3f(0, (float) KrandalTuning.SEAT_HEIGHT, (float) -KrandalTuning.SEAT_AHEAD),
                behind = new Vector3f(0, (float) KrandalTuning.PILLION_HEIGHT, (float) KrandalTuning.PILLION_BACK);
        SEATS.put(krandal, new Sample(krandal.tickCount, place(chest, on(aged, "thorax", front), front, yaw), place(back, on(aged, "body", behind), behind, yaw)));
    }
    /** Where that place is on the back of this one: the seat itself is where a grown one's is, at its size. */
    private static Vector3f on(dev.zsskayr.merlins_inferno.client.ages.Aged aged, String bone, Vector3f p) {
        return aged == null ? new Vector3f(p) : aged.on(bone, p.x * 16, p.y * 16, p.z * 16).div(16);
    }

    /** One bone's part in where its children end up, as GeckoLib's renderer works it out (model space, blocks). */
    private static Matrix4f bone(Matrix4f matrix, GeoBone bone) {
        float x = bone.getPivotX() / 16, y = bone.getPivotY() / 16, z = bone.getPivotZ() / 16;
        return matrix.translate(-bone.getPosX() / 16, bone.getPosY() / 16, bone.getPosZ() / 16)
                .translate(x, y, z).rotateZ(bone.getRotZ()).rotateY(bone.getRotY()).rotateX(bone.getRotX()).translate(-x, -y, -z);
    }

    /** The model faces -z and is drawn turned to the body's yaw: half a turn and that yaw carry its axes to the world's. */
    private static Place place(Matrix4f moved, Vector3f on, Vector3f rest, float yaw) {
        Vector3f now = moved.transformPosition(on).sub(rest);
        Vec3 shift = new Vec3(-now.x, now.y, -now.z).yRot(-yaw);
        Quaternionf toWorld = new Quaternionf().rotationY(Mth.PI - yaw);
        Quaternionf turn = new Quaternionf(toWorld).mul(moved.getNormalizedRotation(new Quaternionf())).mul(toWorld.conjugate());
        return new Place(shift, turn);
    }

    @SubscribeEvent public static void ride(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        if (!(player.getVehicle() instanceof KrandalEntity krandal)) return;
        face(player, krandal);
        if (player == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        Sample sample = SEATS.get(krandal);
        if (sample == null || krandal.tickCount - sample.tick > 1) return;
        Place place = krandal.behind(player) ? sample.behind : sample.front;
        var pose = event.getPoseStack();
        // The seat itself already went round with the tipped body; only what the clip adds to that is left to draw.
        Vec3 shift = place.shift.scale(krandal.getScale()).subtract(krandal.seatShift(player));
        pose.translate(shift.x, shift.y + HOLD, shift.z);
        pose.mulPose(place.turn);
        pose.translate(0, -HOLD, 0);
    }

    /** As on the Hyde: the rider faces the way the animal does, and a glance turns the head only, up to 50 degrees. */
    private static void face(Player player, KrandalEntity krandal) {
        turned = player;
        headYaw = player.yHeadRot;
        headYawO = player.yHeadRotO;
        Glance glance = GLANCES.computeIfAbsent(player, key -> new Glance());
        long now = Util.getMillis();
        float look = Mth.wrapDegrees(headYaw - krandal.yBodyRot), target = Math.abs(look) > 50 ? 0 : look;
        glance.degrees += (target - glance.degrees) * (1 - (float) Math.exp(-(now - glance.at) / GLANCE_MS));
        glance.at = now;
        player.yHeadRot = krandal.yBodyRot + glance.degrees;
        player.yHeadRotO = krandal.yBodyRotO + glance.degrees;
        player.yBodyRot = krandal.yBodyRot;
        player.yBodyRotO = krandal.yBodyRotO;
    }

    /** The view opens up with its pace, by as much as the game's own FOV effects are allowed to. */
    @SubscribeEvent public static void fov(net.neoforged.neoforge.client.event.ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.usedConfiguredFov() || mc.player == null || !(mc.player.getVehicle() instanceof KrandalEntity krandal)) return;
        float open = KrandalTuning.VIEW_OPEN * krandal.rush((float) event.getPartialTick()) * mc.options.fovEffectScale().get().floatValue();
        if (open > .0005F) event.setFOV(event.getFOV() * (1 + open));
    }

    @SubscribeEvent public static void faced(RenderPlayerEvent.Post event) {
        if (event.getEntity() != turned) return;
        turned.yHeadRot = headYaw;
        turned.yHeadRotO = headYawO;
        turned = null;
    }
}
