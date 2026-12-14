package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class HydeChaseCamera {
    private static final float[] DISTANCE = {4.5F, 7F, 10F};
    private static HydeEntity mount;
    private static CameraType previous;
    private static int mode;
    private static float distance;
    /** Zooming back to the previous view before handing the camera over to it. */
    private static boolean leaving;
    /** Closer than this the camera would be inside the rider, so first person swaps in here. */
    private static final float FIRST_PERSON = 1F, VANILLA_THIRD_PERSON = 4F;
    private static double lastFrame;
    private static float previousLean, lean, lastYaw;

    private HydeChaseCamera() {}

    static void tick(Minecraft mc, boolean cycle) {
        var vehicle = mc.player == null ? null : mc.player.getVehicle();
        if (mount != null) {
            previousLean = lean;
            float lateral = mc.screen == null ? (mc.options.keyRight.isDown() ? 1 : 0)
                    - (mc.options.keyLeft.isDown() ? 1 : 0) : 0;
            float turn = Mth.wrapDegrees(mount.getYRot() - lastYaw) + 2.75F * lateral;
            lean = WingsBank.mountedLean(lean, turn, mount.groundSpeed());
            lastYaw = mount.getYRot();
            if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
                mount = null; // Respect a manual perspective change (F5).
            } else if (vehicle != mount || !mount.isAlive()
                    || leaving && Math.abs(distance - exitDistance()) < .2F) {
                restore(mc);
                return;
            }
        }
        if (!cycle || !(vehicle instanceof HydeEntity hyde)) return;
        if (mount == null) {
            mount = hyde;
            lastYaw = hyde.getYRot();
            previousLean = lean = 0;
            previous = mc.options.getCameraType();
            mode = 0;
            leaving = false;
            distance = previous.isFirstPerson() ? FIRST_PERSON : VANILLA_THIRD_PERSON;
            lastFrame = mc.player.tickCount;
            perspective(mc, CameraType.THIRD_PERSON_BACK);
        } else if (leaving) {
            leaving = false;
            mode = 0;
        } else if (++mode == DISTANCE.length) {
            leaving = true;
            mode = DISTANCE.length - 1;
        }
    }

    private static float lean(float partial) {
        return Mth.lerp(partial, previousLean, lean);
    }

    public static double drift(HydeEntity hyde, float partial) {
        return WingsBank.DRIFT_SIGN * (hyde == mount ? 2.3 * lean(partial) : .40 * hyde.motion().bank(partial));
    }

    static float roll(HydeEntity hyde, float partial, boolean detached) {
        if (detached && hyde == mount) return 11F * lean(partial);
        return (detached ? 4F : 1.5F) * hyde.motion().bank(partial);
    }

    private static float exitDistance() {
        return previous.isFirstPerson() ? FIRST_PERSON : VANILLA_THIRD_PERSON;
    }

    private static void restore(Minecraft mc) {
        mount = null;
        perspective(mc, previous);
    }

    private static void perspective(Minecraft mc, CameraType type) {
        mc.options.setCameraType(type);
        if (mc.level != null) {
            mc.gameRenderer.checkEntityPostEffect(type.isFirstPerson() ? mc.getCameraEntity() : null);
            mc.levelRenderer.needsUpdate();
        }
    }

    static void updateZoom(ViewportEvent.ComputeCameraAngles event, HydeEntity hyde) {
        if (hyde != mount || Minecraft.getInstance().options.getCameraType() != CameraType.THIRD_PERSON_BACK) return;
        float partial = (float)event.getPartialTick();
        double now = event.getCamera().getEntity().tickCount + (double)partial;
        double dt = Mth.clamp(now - lastFrame, 0, 4);
        lastFrame = now;
        distance += ((leaving ? exitDistance() : DISTANCE[mode]) - distance) * (float)(1 - Math.exp(-dt / 3));
    }

    // NeoForge applies the vanilla obstruction checks after this event.
    @SubscribeEvent static void distance(CalculateDetachedCameraDistanceEvent event) {
        var player = Minecraft.getInstance().player;
        if (mount != null && player != null && event.getCamera().getEntity() == player
                && player.getVehicle() == mount && !event.isCameraFlipped()) {
            event.setDistance(distance);
        }
    }
}
