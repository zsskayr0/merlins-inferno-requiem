package dev.zsskayr.merlins_inferno.client.inspection;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderBlockScreenEffectEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderHandEvent;
import net.neoforged.neoforge.client.event.RenderHighlightEvent;
import net.neoforged.neoforge.client.event.RenderNameTagEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.common.util.TriState;

/**
 * Orbits a creature in the world while a screen inspects it. Client side only.
 *
 * <p>The view is laid over the one the game has just worked out (see InspectionCameraMixin) and faded in and out of it.
 * Neither the perspective, the field of view, the HUD option nor the camera entity is ever changed, so there is nothing
 * to put back: however the screen goes away, dropping the session is the restoration.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class InspectionCamera {
    /** Where the camera ended up this frame. */
    public record Pose(Vec3 position, float yaw, float pitch, float roll, boolean showPlayer) {}

    private static final double ENTER_MS = 900, LEAVE_MS = 480, CUT_MS = 130;
    private static final double TAN_BASE = Math.tan(Math.toRadians(46 / 2.0));
    private static final double TAN_NARROW = Math.tan(Math.toRadians(16 / 2.0)), TAN_WIDE = Math.tan(Math.toRadians(80 / 2.0));
    private static final float MIN_PITCH = -35, MAX_PITCH = 85, MIN_ZOOM = .55F, MAX_ZOOM = 3F, CLOSE_UP = 1.7F;
    /** Degrees off the creature's front, best first, and how far down the camera looks. */
    private static final float[] SIDES = {38, -38, 58, -58, 20, -20, 85, -85, 120, -120, 150, -150, 180};
    private static final float[] TILTS = {9, 24, 45};
    /** Half the side of the box swept along the line of sight: wider than the near plane at any field of view used. */
    private static final double LENS = .16;

    private static Session session;

    private InspectionCamera() {}

    private static final class Session {
        final Screen owner;
        final LivingEntity subject;
        final double enter, leave;
        /** The side of its front it had better be seen from: below 0 it faces the left of the window, above 0 the right. */
        final float side;
        double amount;
        boolean leaving, placed;
        float yaw, pitch, zoom = 1, targetYaw, targetPitch, targetZoom = 1, homeYaw, homePitch;
        /** The angle actually shown: the one asked for, unless a wall leaves no room there. */
        float viewYaw, viewPitch;
        /** Rises to 1 and falls back over a cut between two angles with a wall between them. */
        double cut;
        boolean cutting;
        /** A wall has kept the shown angle off the one asked for, and it has not caught up since. */
        boolean held;
        /** Distance in use, after walls. */
        double reach;
        double tan = TAN_BASE;
        /** Share of the window's width left free for the creature. */
        double gap = 1;
        float lastBody;
        /** The player looks at themselves, turned to face this way meanwhile, and once it is over looks where they did. */
        boolean self, released;
        float front, ownYaw, ownPitch;
        long last = Util.getNanos();

        Session(Screen owner, LivingEntity subject, float motion, float side) {
            this.side = side;
            this.owner = owner;
            this.subject = subject;
            enter = ENTER_MS * motion;
            leave = LEAVE_MS * motion;
        }
    }

    /** Starts moving to the creature. The session lasts while {@code owner} is the open screen. */
    public static void open(Screen owner, LivingEntity subject, float motion) { open(owner, subject, motion, 0); }

    /** The same, for one that had better face the left ({@code side} below 0) or the right of the window. */
    public static void open(Screen owner, LivingEntity subject, float motion, float side) {
        double amount = session != null && session.subject == subject ? session.amount : 0;
        drop();
        session = new Session(owner, subject, motion, side);
        session.amount = amount;
    }

    /** The player themselves, seen from outside and facing {@code front}, a yaw, for as long as it lasts. */
    public static void openOnSelf(Screen owner, net.minecraft.client.player.LocalPlayer player, float motion, float front) {
        open(owner, player, motion, 0);
        session.self = true;
        session.front = front;
        session.ownYaw = player.getYRot();
        session.ownPitch = player.getXRot();
    }
    private static void look(LivingEntity one, float yaw, float pitch) {
        one.setYRot(yaw);
        one.yRotO = yaw;
        one.setXRot(pitch);
        one.xRotO = pitch;
    }
    private static void stand(LivingEntity one, float yaw) { one.yBodyRot = one.yBodyRotO = one.yHeadRot = one.yHeadRotO = yaw; }
    /** On the way back they may walk already: only the body still stands as it was seen. */
    private static void release(Session s) {
        if (!s.self || s.released) return;
        s.released = true;
        look(s.subject, s.ownYaw, s.ownPitch);
    }
    private static void drop() {
        Session was = session;
        session = null;
        if (was == null || !was.self) return;
        release(was);
        stand(was.subject, was.subject.getYRot());
    }

    /** Starts the way back; the screen may close at once or a moment later. */
    public static void leave(Screen owner) {
        if (session != null && session.owner == owner) session.leaving = true;
    }

    /** The part of the window's width, centred, that no panel covers. The creature is framed inside it. */
    public static void frame(Screen owner, double gap) {
        if (session != null && session.owner == owner) session.gap = Mth.clamp(gap, .2, 1);
    }

    public static void orbit(float yaw, float pitch) {
        if (session == null || session.leaving) return;
        session.targetYaw += yaw;
        session.targetPitch = Mth.clamp(session.targetPitch + pitch, MIN_PITCH, MAX_PITCH);
    }

    public static void zoom(float factor) {
        if (session != null) session.targetZoom = Mth.clamp(session.targetZoom * factor, MIN_ZOOM, MAX_ZOOM);
    }

    public static void toggleCloseUp() {
        if (session != null) session.targetZoom = session.targetZoom > 1.05F ? 1 : CLOSE_UP;
    }

    /** The player let go: an angle asked for inside a wall is forgotten. */
    public static void settle() {
        if (session == null || session.cutting || session.viewYaw == session.yaw && session.viewPitch == session.pitch) return;
        session.yaw = session.targetYaw = session.viewYaw;
        session.pitch = session.targetPitch = session.viewPitch;
    }

    /** Back to the opening view, the short way round. */
    public static void reset() {
        if (session == null) return;
        session.targetZoom = 1;
        session.targetPitch = session.homePitch;
        session.targetYaw = session.homeYaw + 360 * Math.round((session.yaw - session.homeYaw) / 360);
    }

    /** 0 on the player's own view, 1 on the creature. */
    /**
     * Whether a point of the window lies on the creature, {@code u} to the right and {@code v} up, each from -1 to 1 across
     * the window: the line of sight through it against the rig's box, which is the creature with a little to spare.
     */
    public static boolean over(double u, double v) {
        Session s = session;
        if (s == null || !s.placed || s.leaving) return false;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        InspectionRig rig = InspectionRig.of(s.subject);
        Vec3 ahead = Vec3.directionFromRotation(0, s.subject.yBodyRot), across = new Vec3(ahead.z, 0, -ahead.x);
        Vec3 sight = new Vec3(camera.getLookVector()).add(new Vec3(camera.getLeftVector()).scale(-u * s.tan * aspect()))
                .add(new Vec3(camera.getUpVector()).scale(v * s.tan));
        Vec3 from = camera.getPosition().subtract(s.subject.position());
        double[] start = {from.dot(across), from.y, from.dot(ahead)}, way = {sight.dot(across), sight.y, sight.dot(ahead)};
        double[] low = {-rig.side(), 0, -rig.back()}, high = {rig.side(), rig.height(), rig.front()};
        double near = 0, far = Double.MAX_VALUE;
        for (int i = 0; i < 3; i++) {
            if (Math.abs(way[i]) < 1e-9) {
                if (start[i] < low[i] || start[i] > high[i]) return false;
                continue;
            }
            double a = (low[i] - start[i]) / way[i], b = (high[i] - start[i]) / way[i];
            near = Math.max(near, Math.min(a, b));
            far = Math.min(far, Math.max(a, b));
        }
        return near <= far;
    }

    /** Where a point of the world is in the window, each from -1 to 1, u to the right and v up; null behind the camera. */
    public static double[] window(Vec3 point) {
        Session s = session;
        if (s == null || !s.placed) return null;
        var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
        Vec3 to = point.subtract(camera.getPosition());
        double deep = to.dot(new Vec3(camera.getLookVector()));
        return deep < .1 ? null : new double[]{-to.dot(new Vec3(camera.getLeftVector())) / deep / s.tan / aspect(), to.dot(new Vec3(camera.getUpVector())) / deep / s.tan};
    }

    public static float amount() { return session == null ? 0 : (float) ease(session.amount); }

    public static boolean active() { return session != null; }

    /** How far the picture is faded out over a cut, 0 to 1. The screen draws it, under its panels. */
    public static float cut() { return session == null ? 0 : (float) session.cut; }

    /** A little light on the creature being inspected, so that it reads in a dark cave. */
    public static int light(Entity entity, int block) {
        return session == null || session.subject != entity ? block : Math.max(block, Math.round(10 * amount()));
    }

    // ---- the view

    private static double ease(double t) { return t * t * t * (t * (t * 6 - 15) + 10); }

    /** Called last in Camera.setup with the view the game would use; null leaves it alone. */
    public static Pose view(BlockGetter level, Entity viewer, Vec3 eye, float yaw, float pitch, float roll,
                            boolean detached, float partial) {
        Session s = session;
        if (s == null || !valid(s)) return null;
        long now = Util.getNanos();
        double ms = Math.min(100, (now - s.last) / 1e6);
        s.last = now;
        double span = s.leaving ? s.leave : s.enter;
        s.amount = span <= 0 ? (s.leaving ? 0 : 1) : Mth.clamp(s.amount + (s.leaving ? -ms : ms) / span, 0, 1);
        if (s.leaving && s.amount <= 0) {
            drop();
            return null;
        }
        if (s.self) {
            if (s.leaving) release(s);
            else look(s.subject, s.front, 0);
            stand(s.subject, s.front);
            // once they look about again, it is to there that the view returns
            yaw = s.released ? s.subject.getYRot() : s.ownYaw;
            pitch = s.released ? s.subject.getXRot() : s.ownPitch;
        }
        InspectionRig rig = InspectionRig.of(s.subject);
        float body = Mth.rotLerp(partial, s.subject.yBodyRotO, s.subject.yBodyRot);
        Vec3 ahead = Vec3.directionFromRotation(0, body);
        Vec3 feet = s.subject.getPosition(partial);
        // Clear of the floor and inside the hitbox, so the lines of sight start in the open.
        Vec3 core = feet.add(0, Math.min(rig.height() * .5, s.subject.getBbHeight() * .8), 0);
        double aspect = aspect();
        if (!s.placed) {
            place(s, level, viewer, core, ahead, rig, aspect, eye, body);
            s.lastBody = body;
        }
        // A ridden creature carries the view round with it. A loose one only fidgets, and the view stays still.
        if (s.subject.isVehicle()) {
            float turned = Mth.wrapDegrees(body - s.lastBody);
            s.yaw += turned;
            s.targetYaw += turned;
            s.homeYaw += turned;
            s.viewYaw += turned;
        }
        s.lastBody = body;
        float follow = s.enter <= 0 ? 1 : 1 - (float) Math.exp(-ms / 75);
        s.yaw += (s.targetYaw - s.yaw) * follow;
        s.pitch += (s.targetPitch - s.pitch) * follow;
        s.zoom += (s.targetZoom - s.zoom) * follow;

        Vec3 focus = focus(level, viewer, s, rig, feet, core, ahead);
        // Fitted at the opening angle only: turning the view must not push it back and forth.
        double wanted = fit(rig, Mth.wrapDegrees(s.homeYaw - body), s.homePitch, aspect, s.gap) / s.zoom;
        boolean jumped = steer(s, level, viewer, focus, rig, body, wanted, ms);
        Vec3 out = Vec3.directionFromRotation(s.viewPitch, s.viewYaw).reverse();
        double nearest = shell(rig, s.viewYaw - body, s.viewPitch) + .35;
        double room = room(level, viewer, focus, out, Math.max(wanted, nearest) + .3);
        double allowed = Math.min(Math.max(wanted, nearest), room);
        // Feel for walls a little to either side, to start drawing in before one gets in the way.
        for (int i = 1; i <= 2; i++) for (int side = -1; side <= 1; side += 2) {
            Vec3 feeler = Vec3.directionFromRotation(s.viewPitch, s.viewYaw + side * 9 * i).reverse();
            double free = room(level, viewer, focus, feeler, wanted + .3);
            if (free < allowed) allowed = Math.max(Math.min(allowed, nearest), Mth.lerp(i == 1 ? .5 : .2, allowed, free));
        }
        boolean at = jumped || s.reach <= 0 || s.enter <= 0;
        s.reach = at ? allowed : Mth.lerp(1 - Math.exp(-ms / (allowed < s.reach ? 90 : 260)), s.reach, allowed);
        s.reach = Math.min(s.reach, room);
        // What the distance cannot give, the lens does: wider against a wall, narrower once as close as it may get.
        double lens = Mth.clamp(TAN_BASE * wanted / Math.max(.2, s.reach), TAN_NARROW, TAN_WIDE);
        s.tan = at || !s.placed ? lens : Mth.lerp(1 - Math.exp(-ms / 110), s.tan, lens);
        s.placed = true;

        double e = ease(s.amount);
        boolean riding = s.self || viewer.getVehicle() == s.subject; // either way it begins inside what is looked at
        // From the saddle the turn waits for the climb.
        float turn = (float) (riding ? ease(Mth.clamp((s.amount - .22) / .78, 0, 1)) : e);
        Vec3 from = eye.subtract(focus);
        double start = from.length();
        Vec3 line = start < 1e-3 ? Vec3.directionFromRotation(pitch, yaw) : from.scale(-1 / start);
        float startYaw = (float) Math.toDegrees(Math.atan2(-line.x, line.z));
        float startPitch = (float) -Math.toDegrees(Math.asin(Mth.clamp(line.y, -1, 1)));
        float pathYaw = Mth.rotLerp(turn, startYaw, s.viewYaw), pathPitch = Mth.lerp(turn, startPitch, s.viewPitch);
        Vec3 path = Vec3.directionFromRotation(pathPitch, pathYaw).reverse();
        double distance = Mth.lerp(riding ? ease(Math.min(1, s.amount * 1.7)) : e, start, s.reach);
        if (e < 1) {
            // From the saddle the way out starts inside the creature: up and clear of it first, then round to the front.
            double clear = shell(rig, pathYaw - body, pathPitch) + .45;
            distance = Math.max(distance, Mth.lerp(Math.min(1, e * 8), distance, clear));
            // The swing keeps out of walls too, easing in because the player's eyes may be behind one.
            double free = Math.min(distance, room(level, viewer, focus, path, distance));
            distance = Mth.lerp(Math.min(1, e * 5), distance, free);
        }
        Vec3 position = focus.add(path.scale(distance));
        // The eyes find the creature well before the swing is over, so it never leaves the picture on the way.
        float look = (float) ease(Math.min(1, s.amount * 1.7));
        float viewYaw = Mth.rotLerp(look, yaw, pathYaw), viewPitch = Mth.lerp(look, pitch, pathPitch);
        // On foot the player would only stand in the way. A rider belongs in the picture, once the camera is out of their head.
        boolean show = riding ? position.distanceTo(viewer.getEyePosition(partial)) > 1.2 : detached && e < .3;
        return new Pose(position, viewYaw, viewPitch, (float) (roll * (1 - e)), show);
    }

    /**
     * Keeps the shown angle where there is room for it. With a wall in the way the view waits at the last clear angle, and
     * once the far side is nearer it cuts across, rather than squeeze between the wall and the fur. True on the frame it lands.
     */
    private static boolean steer(Session s, BlockGetter level, Entity viewer, Vec3 focus, InspectionRig rig, float body,
                                 double wanted, double ms) {
        float yaw = s.yaw, pitch = s.pitch;
        search:
        for (int step = 0; step <= 18; step++) for (int side = -1; side <= 1; side += 2) for (int lift = 0; lift <= 40; lift += 20) {
            float y = s.yaw + side * step * 10, p = Math.min(MAX_PITCH, s.pitch + lift);
            double need = Math.min(wanted, Math.max(shell(rig, y - body, p) + 1.2, wanted * .55));
            if (room(level, viewer, focus, Vec3.directionFromRotation(p, y).reverse(), need) >= need - 1e-3) {
                yaw = y;
                pitch = p;
                break search;
            }
        }
        if (!s.placed) {
            s.viewYaw = yaw;
            s.viewPitch = pitch;
            return true;
        }
        float apart = Math.max(Math.abs(yaw - s.viewYaw), Math.abs(pitch - s.viewPitch));
        boolean open = yaw == s.yaw && pitch == s.pitch;
        if (!open) s.held = true;
        // Only a wall makes a cut. However hard the view is thrown round on open ground, it is simply followed.
        if (!s.cutting && s.held && apart > 22 && s.enter > 0) s.cutting = true;
        if (s.cutting) {
            s.cut = Math.min(1, s.cut + ms / CUT_MS);
            if (s.cut < 1) return false;
            s.cutting = false;
            s.held = !open;
            s.viewYaw = yaw;
            s.viewPitch = pitch;
            return true;
        }
        s.cut = Math.max(0, s.cut - ms / CUT_MS / 1.4);
        // On open ground the shown angle is the one asked for; a held one is eased along the wall's edge and back off it.
        float follow = !s.held || s.enter <= 0 ? 1 : 1 - (float) Math.exp(-ms / 60);
        s.viewYaw += (yaw - s.viewYaw) * follow;
        s.viewPitch += (pitch - s.viewPitch) * follow;
        if (open && Math.max(Math.abs(yaw - s.viewYaw), Math.abs(pitch - s.viewPitch)) < 1) s.held = false;
        return false;
    }

    /** From the middle of the rig to its surface, in this direction. Any closer and the camera is inside the creature. */
    private static double shell(InspectionRig rig, float yawFromBody, float pitch) {
        Vec3 d = Vec3.directionFromRotation(pitch, yawFromBody);
        double half = (rig.front() + rig.back()) * .5;
        return Math.min(half / Math.max(1e-3, Math.abs(d.z)), Math.min(rig.side() / Math.max(1e-3, Math.abs(d.x)),
                rig.height() * .5 / Math.max(1e-3, Math.abs(d.y))));
    }

    /** The middle of the creature, drifting up to its face in a close-up. */
    private static Vec3 focus(BlockGetter level, Entity viewer, Session s, InspectionRig rig, Vec3 feet, Vec3 core, Vec3 ahead) {
        Vec3 middle = feet.add(ahead.scale((rig.front() - rig.back()) * .5)).add(0, rig.height() * .5, 0);
        Vec3 face = feet.add(ahead.scale(rig.faceAhead())).add(0, rig.faceUp(), 0);
        Vec3 aim = middle.lerp(face, Mth.smoothstep(Mth.clamp((s.zoom - 1) / 1.1, 0, 1)));
        Vec3 way = aim.subtract(core);
        double length = way.length();
        if (length < 1e-3) return core;
        Vec3 direction = way.scale(1 / length);
        return core.add(direction.scale(Math.min(length, room(level, viewer, core, direction, length))));
    }

    /** Picks the opening angle: three quarters from the front, unless a wall leaves a better view elsewhere. */
    private static void place(Session s, BlockGetter level, Entity viewer, Vec3 core, Vec3 ahead, InspectionRig rig,
                              double aspect, Vec3 eye, float body) {
        Vec3 to = core.subtract(eye);
        float eyeYaw = (float) Math.toDegrees(Math.atan2(-to.x, to.z));
        double best = Double.NEGATIVE_INFINITY;
        for (int t = 0; t < TILTS.length; t++) for (float side : SIDES) {
            float yaw = body + 180 + side;
            double score = score(level, viewer, core, rig, body, yaw, TILTS[t], aspect, s.gap)
                    - 2 * screened(level, core, ahead, rig, body, yaw, TILTS[t], aspect, s.gap)
                    - Math.abs(Math.abs(side) - 38) / 60 - .35 * t - .4 * Math.abs(Mth.wrapDegrees(yaw - eyeYaw)) / 180 - (side * s.side < 0 ? .5 : 0);
            if (score <= best) continue;
            best = score;
            s.homeYaw = yaw;
            s.homePitch = TILTS[t];
        }
        // Boxed in all round, the player's own line of sight is at least known to be clear.
        float eyePitch = Mth.clamp((float) -Math.toDegrees(Math.atan2(to.y, to.horizontalDistance())), 0, MAX_PITCH);
        if (score(level, viewer, core, rig, body, eyeYaw, eyePitch, aspect, s.gap) - 1.6 > best) {
            s.homeYaw = eyeYaw;
            s.homePitch = eyePitch;
        }
        s.yaw = s.targetYaw = s.homeYaw;
        s.pitch = s.targetPitch = s.homePitch;
    }

    private static double score(BlockGetter level, Entity viewer, Vec3 core, InspectionRig rig, float body, float yaw, float pitch,
                                double aspect, double gap) {
        double wanted = fit(rig, yaw - body, pitch, aspect, gap);
        double room = room(level, viewer, core, Vec3.directionFromRotation(pitch, yaw).reverse(), wanted);
        return 3 * room / wanted - (room < shell(rig, yaw - body, pitch) + .5 ? 2 : 0);
    }

    /** Share of the creature hidden from this angle by grass and flowers, which stop nothing but the eye. */
    private static double screened(BlockGetter level, Vec3 core, Vec3 ahead, InspectionRig rig, float body, float yaw,
                                   float pitch, double aspect, double gap) {
        Vec3 camera = core.add(Vec3.directionFromRotation(pitch, yaw).scale(-fit(rig, yaw - body, pitch, aspect, gap)));
        int hidden = 0, lines = 0;
        for (double along : new double[]{rig.front() * .9, 0, -rig.back() * .9}) for (double up : new double[]{-.3, .3}) {
            Vec3 line = core.add(ahead.scale(along)).add(0, rig.height() * up, 0).subtract(camera);
            double length = line.length();
            lines++;
            for (double d = 0; d < length - rig.side(); d += .25) {
                Vec3 at = camera.add(line.scale(d / length));
                BlockPos pos = BlockPos.containing(at);
                var state = level.getBlockState(pos);
                if (state.isAir() || !state.getCollisionShape(level, pos).isEmpty()) continue;
                var shape = state.getShape(level, pos);
                if (shape.isEmpty() || at.y - pos.getY() > shape.max(Direction.Axis.Y)) continue;
                hidden++;
                break;
            }
        }
        return hidden / (double) lines;
    }

    /** How far back the base lens has to stand for the whole rig to fit the free part of the window. */
    private static double fit(InspectionRig rig, float yawFromBody, float pitch, double aspect, double gap) {
        Vec3 look = Vec3.directionFromRotation(pitch, yawFromBody);
        Vec3 right = Vec3.directionFromRotation(0, yawFromBody + 90), up = right.cross(look);
        double halfLength = (rig.front() + rig.back()) * .5, distance = 0;
        double across = TAN_BASE * aspect * gap * .96, along = TAN_BASE * .72;
        for (int i = 0; i < 8; i++) {
            Vec3 corner = new Vec3((i & 1) == 0 ? rig.side() : -rig.side(), ((i & 2) == 0 ? .5 : -.5) * rig.height(),
                    (i & 4) == 0 ? halfLength : -halfLength);
            double depth = corner.dot(look);
            distance = Math.max(distance, Math.max(Math.abs(corner.dot(right)) / across, Math.abs(corner.dot(up)) / along) - depth);
        }
        return distance;
    }

    /** The free distance from a point, up to {@code most}, for something as wide as the lens. */
    private static double room(BlockGetter level, Entity viewer, Vec3 from, Vec3 direction, double most) {
        double free = most;
        for (int i = 0; i < 8; i++) {
            Vec3 start = from.add((i & 1) == 0 ? LENS : -LENS, (i & 2) == 0 ? LENS : -LENS, (i & 4) == 0 ? LENS : -LENS);
            var hit = level.clip(new ClipContext(start, start.add(direction.scale(most)), ClipContext.Block.VISUAL,
                    ClipContext.Fluid.NONE, viewer));
            if (hit.getType() != HitResult.Type.MISS) free = Math.min(free, hit.getLocation().distanceTo(start));
        }
        return free;
    }

    private static double aspect() {
        var window = Minecraft.getInstance().getWindow();
        return window.getWidth() / (double) Math.max(1, window.getHeight());
    }

    // ---- safety: the session ends by itself, whatever closed the screen

    private static boolean valid(Session s) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || mc.level == null || s.subject.isRemoved() || s.subject.level() != mc.level
                || mc.getCameraEntity() != mc.player || !mc.player.isAlive()) {
            drop();
            return false;
        }
        if (mc.screen != s.owner) s.leaving = true;
        return true;
    }

    @SubscribeEvent static void tick(ClientTickEvent.Post event) { if (session != null) valid(session); }
    @SubscribeEvent static void logout(ClientPlayerNetworkEvent.LoggingOut event) { drop(); }

    // ---- what belongs to the player's own view is left out of this one. First in line: Epic Fight draws its own hands and HUD.

    @SubscribeEvent(priority = EventPriority.LOWEST) static void fov(ViewportEvent.ComputeFov event) {
        if (session == null || !session.placed || !event.usedConfiguredFov()) return;
        double own = Math.tan(Math.toRadians(event.getFOV() / 2));
        event.setFOV(2 * Math.toDegrees(Math.atan(Mth.lerp(amount(), own, session.tan))));
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST) static void hand(RenderHandEvent event) { if (amount() > .02F) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void overlay(RenderBlockScreenEffectEvent event) { if (amount() > .02F) event.setCanceled(true); }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void outline(RenderHighlightEvent.Block event) { if (session != null) event.setCanceled(true); }
    @SubscribeEvent static void nameTag(RenderNameTagEvent event) {
        if (session != null && (event.getEntity() == session.subject || event.getEntity() == Minecraft.getInstance().player))
            event.setCanRender(TriState.FALSE);
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void hud(RenderGuiEvent.Pre event) {
        if (session != null && Minecraft.getInstance().screen == session.owner) event.setCanceled(true);
    }
}
