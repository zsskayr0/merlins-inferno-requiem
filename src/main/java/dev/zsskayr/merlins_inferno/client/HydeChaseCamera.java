package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.item.GraciousHaloItem;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import net.minecraft.client.CameraType;
import net.minecraft.client.Minecraft;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.CalculateDetachedCameraDistanceEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;

@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class HydeChaseCamera {
    private static final float[] DISTANCE = {4.5F, 7F, 10F};
    /** What the chase follows: the ridden Hyde, or the local player while flying on the mod's wings or a Gracious Halo. */
    private static Entity subject;
    private static CameraType previous;
    private static int mode;
    private static float distance;
    /** How far it is in the first of the views, 0 to 1, easing as the distance does. */
    private static float first;
    /** Zooming back to the previous view before handing the camera over to it. */
    private static boolean leaving;
    /** Closer than this the camera would be inside the rider, so first person swaps in here. */
    private static final float FIRST_PERSON = 1F, VANILLA_THIRD_PERSON = 4F;
    private static double lastFrame;
    private static float previousLean, lean, lastYaw;

    private HydeChaseCamera() {}

    static boolean flying(Player player) {
        if (player.getVehicle() != null) return false;
        if (player.getAbilities().flying && !GraciousHaloItem.find(player).isEmpty()) return true;
        return WingsItem.usesModWings(player) && (player.isFallFlying() || player.getAbilities().flying
                || player.getData(ModAttachments.WINGS_ABILITY_FLIGHT));
    }

    /** The Hyde being ridden, the player in wing flight, or nothing to chase. */
    private static Entity candidate(Minecraft mc) {
        if (mc.player == null) return null;
        if (mc.player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.creature.CreatureMount mount) return mount;
        return flying(mc.player) ? mc.player : null;
    }

    /** Ticks the views outlast what they followed while the player is in the air: from the saddle to the wings, or caught out of a fall. */
    static final int BETWEEN = 40;
    private static int between;

    enum Next { KEEP, PASS_ON, WAIT, RESTORE }
    /** What becomes of the views: they go with the player from the wings to a saddle, from one to another and back, as they are. */
    static Next next(boolean alive, boolean somebody, boolean same, boolean airborne, int waited) {
        if (!alive) return Next.RESTORE;
        if (somebody) return same ? Next.KEEP : Next.PASS_ON;
        return airborne && waited < BETWEEN ? Next.WAIT : Next.RESTORE;
    }
    private static void passTo(Entity other) {
        if (other == subject) return;
        subject = other;
        lastYaw = other.getYRot();
        previousLean = lean = 0;
    }

    static void tick(Minecraft mc, boolean cycle) {
        Entity current = candidate(mc);
        if (subject != null && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK) {
            var player = mc.player;
            between = current == null ? between + 1 : 0;
            Next next = next(player != null && player.isAlive() && (current == null || current.isAlive()), current != null, current == subject,
                    player != null && !player.onGround() && !player.isInWater() && !player.isPassenger(), between);
            if (next == Next.RESTORE) {
                restore(mc);
                return;
            }
            if (next != Next.KEEP) passTo(next == Next.WAIT ? player : current);
        }
        if (subject != null) {
            previousLean = lean;
            // Only the Hyde leans the view here; wing flight has its own bank.
            if (subject instanceof HydeEntity hyde) {
                float lateral = mc.screen == null ? (mc.options.keyRight.isDown() ? 1 : 0)
                        - (mc.options.keyLeft.isDown() ? 1 : 0) : 0;
                float turn = Mth.wrapDegrees(hyde.getYRot() - lastYaw) + 2.75F * lateral;
                lean = WingsBank.mountedLean(lean, turn, hyde.groundSpeed());
                lastYaw = hyde.getYRot();
            }
            if (mc.options.getCameraType() != CameraType.THIRD_PERSON_BACK) {
                subject = null; // Respect a manual perspective change (F5).
            } else if (leaving && Math.abs(distance - exitDistance()) < .2F) {
                restore(mc);
                return;
            }
        }
        if (!cycle || current == null) return;
        if (subject == null) {
            subject = current;
            lastYaw = current.getYRot();
            previousLean = lean = 0;
            previous = mc.options.getCameraType();
            mode = 0;
            first = 0;
            leaving = false;
            between = 0;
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

    /** How far the rider's eyes lean out from a wall, and up, in blocks. */
    private static final double WALL_LEAN = .6, WALL_RISE = .2;

    /**
     * On a wall the Hyde stands upright, and the first-person eyes would sit inside its neck and back. They are pulled
     * out behind it, easing with the pose.
     */
    public static Vec3 wallEyes(HydeEntity hyde, float partial) {
        float wall = hyde.wallAmount(partial);
        if (wall <= 0) return Vec3.ZERO;
        float yaw = Mth.rotLerp(partial, hyde.yBodyRotO, hyde.yBodyRot);
        return Vec3.directionFromRotation(0, yaw).scale(-WALL_LEAN * wall).add(0, WALL_RISE * wall, 0);
    }

    private static float lean(float partial) {
        return Mth.lerp(partial, previousLean, lean);
    }

    public static double drift(HydeEntity hyde, float partial) {
        return WingsBank.DRIFT_SIGN * (hyde == subject ? 2.3 * lean(partial) : .40 * hyde.motion().bank(partial));
    }

    static float roll(HydeEntity hyde, float partial, boolean detached) {
        if (detached && hyde == subject) return 11F * lean(partial);
        return (detached ? 4F : 1.5F) * hyde.motion().bank(partial);
    }

    /** A body fourteen blocks long needs the chase views further back to be seen whole. */
    private static float reach() {
        if (subject instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity wyvern) return dev.zsskayr.merlins_inferno.client.wyvern.WyvernView.reach(wyvern);
        if (subject instanceof dev.zsskayr.merlins_inferno.entity.courser.CourserEntity courser) return .7F + .3F * courser.getScale() + .15F * courser.poise().rush(1);
        // And the faster it goes the further the view falls behind it, coming back in as it slows.
        return subject instanceof dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity krandal
                ? 2F * krandal.getScale() * (1 + dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.VIEW_BACK * krandal.rush(1)) : 1F;
    }

    /** Whether the chase views are on for this one. */
    public static boolean chasing(Entity entity) { return entity != null && entity == subject; }

    /** How much of the first, closest view it is in; none without the chase views. */
    public static float closest(Entity entity) { return chasing(entity) ? first : 0; }

    private static float exitDistance() {
        return previous.isFirstPerson() ? FIRST_PERSON : VANILLA_THIRD_PERSON;
    }

    private static void restore(Minecraft mc) {
        subject = null;
        perspective(mc, previous);
    }

    private static void perspective(Minecraft mc, CameraType type) {
        mc.options.setCameraType(type);
        if (mc.level != null) {
            mc.gameRenderer.checkEntityPostEffect(type.isFirstPerson() ? mc.getCameraEntity() : null);
            mc.levelRenderer.needsUpdate();
        }
    }

    static void updateZoom(ViewportEvent.ComputeCameraAngles event, Entity chased) {
        if (chased != subject || Minecraft.getInstance().options.getCameraType() != CameraType.THIRD_PERSON_BACK) return;
        float partial = (float)event.getPartialTick();
        double now = event.getCamera().getEntity().tickCount + (double)partial;
        double dt = Mth.clamp(now - lastFrame, 0, 4);
        lastFrame = now;
        distance += ((leaving ? exitDistance() : DISTANCE[mode] * reach()) - distance) * (float)(1 - Math.exp(-dt / 3));
        first += ((mode == 0 && !leaving ? 1 : 0) - first) * (float)(1 - Math.exp(-dt / 3));
    }

    // NeoForge applies the vanilla obstruction checks after this event.
    @SubscribeEvent static void distance(CalculateDetachedCameraDistanceEvent event) {
        Minecraft mc = Minecraft.getInstance();
        var player = mc.player;
        // mounted since the last tick: not one frame is seen from anywhere else
        if (subject != null && mc.options.getCameraType() == CameraType.THIRD_PERSON_BACK && candidate(mc) instanceof Entity current) passTo(current);
        if (subject != null && player != null && event.getCamera().getEntity() == player
                && (subject == player || player.getVehicle() == subject) && !event.isCameraFlipped()) {
            event.setDistance(distance);
        }
    }
}
