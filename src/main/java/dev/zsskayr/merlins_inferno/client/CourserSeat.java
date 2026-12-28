package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.courser.CourserEntity;
import dev.zsskayr.merlins_inferno.entity.courser.CourserTuning;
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
import net.neoforged.neoforge.client.event.ViewportEvent;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.object.GeoBone;

/** Keeps a Courser's riders in their saddle as its clips move it, up on two legs and down on four. Drawing only, as {@link KrandalSeat}: the seats themselves, the view and the reach are untouched. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class CourserSeat {
    /** Where a seat has gone from its place at rest, and how the body under it is turned, both in the world's axes. */
    private record Place(Vec3 shift, Quaternionf turn) {}
    private record Sample(int tick, Place front, Place behind) {}
    private static final Map<CourserEntity, Sample> SEATS = new WeakHashMap<>();
    /** A rider is held at the hips, so far over their feet; and over the back, in the model's units, on either seat. */
    private static final float HOLD = .6F, OVER = 1.9F, OVER_BEHIND = 1.9F;
    /** How much more is seen at a gallop. */
    private static final float VIEW_OPEN = .14F;

    private static Player turned;
    private static float headYaw, headYawO;
    private static final class Glance { float degrees; long at = Util.getMillis(); }
    private static final Map<Player, Glance> GLANCES = new WeakHashMap<>();
    private static final float GLANCE_MS = 110;

    private CourserSeat() {}

    /** Called once the frame's clip is on the bones. */
    static void track(CourserEntity courser, GeoBone root, GeoBone body, GeoBone front, GeoBone behind) {
        if (root == null || body == null || front == null || behind == null) return;
        Matrix4f back = KrandalSeat.bone(KrandalSeat.bone(new Matrix4f(), root), body);
        float yaw = courser.yBodyRot * Mth.DEG_TO_RAD;
        boolean two = courser.twoSeats();
        SEATS.put(courser, new Sample(courser.tickCount, two ? place(back, front, OVER, 0, CourserTuning.FRONT_HEIGHT, CourserTuning.FRONT_AHEAD, yaw)
                : place(back, front, OVER, CourserTuning.SEAT_BACK, CourserTuning.SEAT_HEIGHT, CourserTuning.SEAT_AHEAD, yaw), place(back, behind, OVER_BEHIND, 0, CourserTuning.PILLION_HEIGHT, CourserTuning.PILLION_AHEAD, yaw)));
    }
    /** The model faces -z and is drawn turned to the body's yaw: half a turn and that yaw carry its axes to the world's. */
    private static Place place(Matrix4f back, GeoBone anchor, float over, float along, double height, double ahead, float yaw) {
        // from the seat that the game has it on, wherever the back of this one is
        Vector3f now = back.transformPosition(new Vector3f(0, over, along).rotateX(anchor.getRotX()).add(anchor.getPivotX(), anchor.getPivotY(), anchor.getPivotZ()).div(16)).sub(0, (float) height, (float) -ahead);
        Quaternionf toWorld = new Quaternionf().rotationY(Mth.PI - yaw);
        Quaternionf turn = new Quaternionf(toWorld).mul(back.getNormalizedRotation(new Quaternionf())).mul(toWorld.conjugate(new Quaternionf()));
        return new Place(new Vec3(-now.x, now.y, -now.z).yRot(-yaw), turn);
    }

    @SubscribeEvent public static void ride(RenderPlayerEvent.Pre event) {
        Player player = event.getEntity();
        if (!(player.getVehicle() instanceof CourserEntity courser)) return;
        face(player, courser);
        if (player == Minecraft.getInstance().player && Minecraft.getInstance().options.getCameraType().isFirstPerson()) return;
        Sample sample = SEATS.get(courser);
        if (sample == null || courser.tickCount - sample.tick > 1) return;
        Place place = courser.behind(player) ? sample.behind : sample.front;
        Vec3 shift = place.shift.scale(courser.getScale());
        var pose = event.getPoseStack();
        pose.translate(shift.x, shift.y + HOLD, shift.z);
        pose.mulPose(place.turn);
        pose.translate(0, -HOLD, 0);
    }

    /** As on the Hyde: the rider faces the way the animal does, and a glance turns the head only, up to 50 degrees. */
    private static void face(Player player, CourserEntity courser) {
        turned = player;
        headYaw = player.yHeadRot;
        headYawO = player.yHeadRotO;
        Glance glance = GLANCES.computeIfAbsent(player, key -> new Glance());
        long now = Util.getMillis();
        float look = Mth.wrapDegrees(headYaw - courser.yBodyRot), target = Math.abs(look) > 50 ? 0 : look;
        glance.degrees += (target - glance.degrees) * (1 - (float) Math.exp(-(now - glance.at) / GLANCE_MS));
        glance.at = now;
        player.yHeadRot = courser.yBodyRot + glance.degrees;
        player.yHeadRotO = courser.yBodyRotO + glance.degrees;
        player.yBodyRot = courser.yBodyRot;
        player.yBodyRotO = courser.yBodyRotO;
    }
    @SubscribeEvent public static void faced(RenderPlayerEvent.Post event) {
        if (event.getEntity() != turned) return;
        turned.yHeadRot = headYaw;
        turned.yHeadRotO = headYawO;
        turned = null;
    }

    /** The view opens up at a gallop, by as much as the game's own FOV effects are allowed to. */
    @SubscribeEvent public static void fov(ViewportEvent.ComputeFov event) {
        Minecraft mc = Minecraft.getInstance();
        if (!event.usedConfiguredFov() || mc.player == null || !(mc.player.getVehicle() instanceof CourserEntity courser)) return;
        float open = VIEW_OPEN * courser.poise().rush((float) event.getPartialTick()) * mc.options.fovEffectScale().get().floatValue();
        if (open > .0005F) event.setFOV(event.getFOV() * (1 + open));
    }
}
