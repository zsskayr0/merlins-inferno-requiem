package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.manners.Sign;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import java.util.Map;
import java.util.WeakHashMap;
import java.util.function.Function;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.util.Mth;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;
import software.bernie.geckolib.cache.object.GeoBone;

/**
 * What a Hyde says with its head, chest and ears: the movements of {@link Sign} laid over whatever its body does. Angles in
 * degrees as in the animation file: yaw to its right, pitch down.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class HydeSigns {
    private static final Map<HydeEntity, HydeSigns> ALL = new WeakHashMap<>();
    /** How far each turns at most, and where it looks to see who is on its back. */
    static final double CHEST = 14, NECK = 38, HEAD = 46, BACK = 105;
    /** How far a leg leans under the chest that goes over it, and how far it steps. */
    private static final double LEAN = .73, STEP = -.5, DEGREES = 180 / Math.PI;
    /** How far its chest may turn on its way, and the pace in blocks a tick from which it does not at all. */
    private static final double GOING = .45, FAST = .45, STANDS = .017;

    /** What goes on each bone; {@code toward} is how much of its own looking about gives way to it. */
    record Pose(double toward, double chest, double neck, double head, double neckPitch, double headPitch, double neckRoll, double headRoll, double jaw, double ears) {}

    private int serial = -1;
    private double began = Double.NEGATIVE_INFINITY, last = Double.NaN;
    private double toward, yaw, pitch, raised, swept, leant, hangs, ears, chest;

    static void forgetAll() { ALL.clear(); }

    // ---- when

    @SubscribeEvent static void tick(EntityTickEvent.Post event) {
        if (!(event.getEntity() instanceof HydeEntity hyde) || !(hyde.level() instanceof ClientLevel)) return;
        HydeSigns signs = ALL.computeIfAbsent(hyde, h -> new HydeSigns());
        if (signs.serial == hyde.signSerial()) return;
        // what it said before anybody was looking is over
        if (signs.serial >= 0) {
            signs.began = hyde.tickCount;
            if (hyde.sign() == Sign.ROAR && hyde.motion().signs()) HydeVoice.roars(hyde);
        }
        signs.serial = hyde.signSerial();
    }

    /** Its pose at this moment of the frame. */
    static Pose of(HydeEntity hyde, float partial) {
        return ALL.computeIfAbsent(hyde, h -> new HydeSigns()).at(hyde, partial);
    }
    private Pose at(HydeEntity hyde, float partial) {
        double time = hyde.tickCount + partial, dt = Double.isNaN(last) || time < last - 2 ? 1 : Math.max(0, (time - last) / 20);
        last = Double.isNaN(last) || time < last - 2 ? time : Math.max(last, time);
        Sign sign = hyde.sign();
        double t = (time - began) / 20;
        Sign.Pose pose = t < sign.seconds && hyde.motion().signs() ? sign.at(t) : Sign.NONE;
        double to = 0, down = 0;
        if (pose.toward() > 0 && sign != Sign.RIDER) {
            Vec3 meant = hyde.signed();
            if (meant != null) {
                float size = hyde.getScale(), faces = Mth.rotLerp(partial, hyde.yBodyRotO, hyde.yBodyRot);
                Vec3 at = hyde.getPosition(partial), way = meant.subtract(at);
                double far = Math.max(.5, way.horizontalDistance());
                to = Mth.wrapDegrees(Mth.atan2(way.z, way.x) * DEGREES - 90 - faces);
                down = Math.atan2(1.45 * size - way.y, far) * DEGREES;
            }
        }
        tick(dt, sign, pose, to, down, free(hyde.movementState(), hyde.groundSpeed(), Math.abs(Mth.wrapDegrees(hyde.yBodyRot - hyde.yBodyRotO)) > .5F), (hyde.signSerial() & 1) == 0 ? 1 : -1);
        return pose();
    }

    /** How far its chest may turn: wholly on four planted feet, less as it goes, and not at all at a run, in the air or lying. */
    static double free(HydeMovementState state, double pace, boolean turning) {
        return switch (state) {
            case IDLE, SIT -> pace < STANDS && !turning ? 1 : GOING;
            case WALK, TROT -> pace < FAST ? GOING : 0;
            default -> 0;
        };
    }

    // ---- how

    /** {@code to} and {@code down}: what it means, from its own shoulders. {@code side} is the one it looks back over at its rider. */
    void tick(double dt, Sign sign, Sign.Pose pose, double to, double down, double free, int side) {
        double soon = 1 - Math.exp(-dt * 9), quick = 1 - Math.exp(-dt * 18), aside = yaw, low = pitch;
        if (pose.toward() > 0) {
            if (sign == Sign.RIDER) {
                aside = side * BACK;
                low = -8;
            } else {
                // right behind it: over the shoulder it began with
                if (toward >= .03 && Math.abs(to) > 140 && to * yaw < 0) to = -to;
                aside = Math.clamp(to, -CHEST - NECK - HEAD, CHEST + NECK + HEAD);
                low = Math.clamp(down, -34, 34);
            }
        }
        if (toward < .03) {
            yaw = aside;
            pitch = low;
        }
        yaw += (aside - yaw) * soon;
        pitch += (low - pitch) * soon;
        chest += (free - chest) * soon;
        toward += (pose.toward() - toward) * quick;
        raised += (pose.pitch() - raised) * quick;
        swept += (pose.yaw() - swept) * quick;
        leant += (pose.roll() - leant) * quick;
        hangs += (pose.jaw() - hangs) * quick;
        ears += (ears(sign) * pose.toward() - ears) * quick;
    }
    private static double ears(Sign sign) {
        return switch (sign) {
            case LOOK -> 9;
            case SHOW -> 11;
            case LEAD -> 8;
            case RIDER -> -4;
            case ASK -> 5;
            case ROAR -> -16;
        };
    }

    /** Its chest goes first and least, then its neck, then its head: what one cannot reach the next one does. */
    Pose pose() {
        double k = toward, all = yaw * k - swept * DEGREES * k, body = Math.clamp(all * .17, -CHEST, CHEST) * chest, rest = all - body;
        double neck = Math.clamp(rest * .46, -NECK, NECK), head = Math.clamp(rest - neck, -HEAD, HEAD);
        double high = pitch * k - raised * DEGREES * k, lean = leant * DEGREES * k * (all < 0 ? -1 : 1);
        return new Pose(k, body, neck, head, high * .5, high * .5, lean * .3, lean * .7, hangs * DEGREES * k, ears);
    }

    /** Lays it over the bones as they are posed. */
    static void lay(Pose p, Function<String, GeoBone> bones) {
        if (p.toward < .001 && Math.abs(p.chest) < .01 && Math.abs(p.ears) < .01) return;
        chest(bones, p.chest);
        turn(bones, "neck", p.neckPitch, p.neck, p.neckRoll);
        turn(bones, "head", p.headPitch, p.head, p.headRoll);
        turn(bones, "jaw", p.jaw, 0, 0);
        turn(bones, "ear_L", p.ears, 0, 0);
        turn(bones, "ear_R", p.ears, 0, 0);
    }
    /** Turns its chest over paws that stay where they are: it has no bone of its own, so the hips turn back under the body. */
    static void chest(Function<String, GeoBone> bones, double degrees) {
        double much = Math.sin(degrees / DEGREES) * DEGREES, over = -much * LEAN, step = much * STEP;
        turn(bones, "body", 0, degrees, 0);
        turn(bones, "pelvis", 0, -degrees, 0);
        for (String side : new String[]{"_L", "_R"}) {
            double forward = side.equals("_L") ? step : -step;
            turn(bones, "front" + side, forward, 0, over);
            turn(bones, "hand" + side, -forward, -degrees, -over);
            turn(bones, "hind" + side, 0, 0, -over);
            turn(bones, "foot" + side, 0, 0, over);
        }
    }
    /** The bone's own X and Y turn the other way from the file's. */
    private static void turn(Function<String, GeoBone> bones, String name, double pitch, double yaw, double roll) {
        GeoBone bone = bones.apply(name);
        if (bone == null) return;
        bone.setRotX(bone.getRotX() - (float) (pitch / DEGREES));
        bone.setRotY(bone.getRotY() - (float) (yaw / DEGREES));
        bone.setRotZ(bone.getRotZ() + (float) (roll / DEGREES));
    }
}
