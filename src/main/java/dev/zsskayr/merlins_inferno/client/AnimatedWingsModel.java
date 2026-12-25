package dev.zsskayr.merlins_inferno.client;

import java.io.IOException;
import java.util.Arrays;
import java.util.Map;
import java.util.WeakHashMap;

import com.google.gson.Gson;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;
import net.minecraft.util.Mth;
import net.minecraft.client.renderer.texture.OverlayTexture;
import org.joml.Quaternionf;

/** The two UV-mapped faces of each feather and the authored bone tracks are baked from the same bbmodel. */
final class AnimatedWingsModel {

    private static final Map<AbstractClientPlayer, Playback> PLAYERS = new WeakHashMap<>();
    private static final int SHOULDER_CHANNEL = 0; // "wing" in bake_tattered_wings.py
    private static final float GLIDING_WING_TILT = 32.0F;
    private static final float CHEST_JOINT_GLIDING_WING_TILT = 26.0F;
    /** Recess the attachment behind the armour, in the chest joint's local back direction. */
    private static final float BACK_OFFSET = 2.0F / 16;
    private static final float CHEST_JOINT_DOWN_OFFSET = 5.0F / 16;
    private static final float FLAP_AMPLITUDE = 0.75F;
    private static Model sharedModel;

    private record Model(Bone root, Map<String, Clip> clips) {}
    private record Bone(float[] offset, float[] rest, int channel, int mirror, float[][] faces, Bone[] children) {
        void draw(PoseStack stack, VertexConsumer buffer, int light, int color, float[] frame, boolean root, float flightTilt, float diveFold) {
            stack.pushPose();
            stack.translate(offset[0], offset[1], offset[2]);
            if (channel == SHOULDER_CHANNEL && diveFold > 0)
                stack.mulPose(Axis.ZP.rotationDegrees(-mirror * 65 * diveFold));
            // Pitch the whole fan about its attachment before the local flap and wrist rotations.
            if (channel == SHOULDER_CHANNEL && flightTilt != 0) stack.mulPose(Axis.XP.rotationDegrees(flightTilt));
            int i = 1 + 3 * channel;
            float x = rest[0], y = rest[1], z = rest[2];
            if (channel >= 0) {
                x -= frame[i];
                y -= mirror * frame[i + 1];
                z += mirror * frame[i + 2];

            }
            if (x != 0 || y != 0 || z != 0)
                stack.mulPose(new Quaternionf().rotationZYX(z * Mth.DEG_TO_RAD, y * Mth.DEG_TO_RAD, x * Mth.DEG_TO_RAD));
            if (root && frame[0] != 1) stack.scale(frame[0], frame[0], frame[0]);
            var pose = stack.last();
            for (float[] face : faces) {
                for (int v = 3; v < face.length; v += 5) {
                    buffer.addVertex(pose, face[v], face[v+1], face[v+2]).setColor(color)
                            .setUv(face[v+3], face[v+4]).setOverlay(OverlayTexture.NO_OVERLAY)
                            .setLight(light).setNormal(pose, face[0], face[1], face[2]);
                }
            }
            for (Bone child : children) child.draw(stack, buffer, light, color, frame, false, flightTilt, diveFold);
            stack.popPose();
        }
    }

    private record Clip(float length, boolean loop, float[][] frames) {
        void sample(double elapsed, float[] result) {
            double time = Math.max(0, elapsed);
            if (loop && length > 0) time %= length;
            float index = length == 0 ? 0 : (float)Math.min(1, time / length) * (frames.length - 1);
            int a = (int)index, b = Math.min(a + 1, frames.length - 1);
            for (int i = 0; i < result.length; i++)
                result[i] = Mth.lerp(index - a, frames[a][i], frames[b][i]);
        }
    }

    private enum Mode {
        GROUNDED("grounded"), FLIGHT("flight"), GLIDE("glide"), DIVE("dive"), BOOST("boost"), HOVER("hover");
        final String clip;
        Mode(String clip) { this.clip = clip; }
    }

    private static final class Playback {
        final Model model;
        Mode mode = Mode.GROUNDED;
        Clip transition;
        double start;
        double bankTime;
        float bank;
        float hoverBackOffset;
        final float[] pose;
        final float[] entryPose;

        Playback(Model model) {
            this.model = model;
            pose = new float[model.clips.get("grounded").frames[0].length];
            entryPose = new float[pose.length];
        }
        boolean blendEntry;

        void sample(double now) {
            double elapsed = Math.max(0, now - start);
            if (transition != null && elapsed < transition.length) {
                transition.sample(elapsed, pose);
                // Enter from the pose actually on screen, including an interrupted transition.
                if (blendEntry) {
                    float t = (float)Math.min(1, elapsed / (mode == Mode.GROUNDED ? transition.length : Math.min(0.15, transition.length)));
                    float weight = t*t*(3 - 2*t);
                    for (int i = 0; i < pose.length; i++) pose[i] = Mth.lerp(weight, entryPose[i], pose[i]);
                }
            } else {
                model.clips.get(mode.clip).sample(elapsed - (transition == null ? 0 : transition.length), pose);
            }
        }

        void change(Mode next, double now, double started) {
            sample(now);
            transition = model.clips.get(mode.clip + "_to_" + next.clip);
            if (next == Mode.GROUNDED && mode != Mode.HOVER) {
                Clip opening = model.clips.get("grounded_to_" + mode.clip);
                float[][] reverse = opening.frames.clone();
                for (int i = 0; i < reverse.length; i++) reverse[i] = opening.frames[reverse.length - 1 - i];
                transition = new Clip(opening.length, false, reverse);
            }
            if (mode == Mode.HOVER || next == Mode.HOVER) {
                Clip target = model.clips.get(next.clip);
                float[] from = pose.clone();
                if (from[0] == 0) {
                    from = target.frames[0].clone();
                    from[0] = 0;
                }
                transition = new Clip(next == Mode.BOOST ? 0.20F : 0.30F, false,
                        new float[][] {from, target.frames[0]});
            }
            blendEntry = pose[0] > 0.001F && !Arrays.equals(pose, transition.frames[0]);
            System.arraycopy(pose, 0, entryPose, 0, pose.length);
            mode = next;
            start = started;
        }
    }

    static void reload(ResourceManager manager) {
        var file = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wings/tattered_wings.json");
        sharedModel = load(manager, file);
        PLAYERS.clear();
    }

    private static Model load(ResourceManager manager, ResourceLocation file) {
        try (var reader = manager.openAsReader(file)) {
            Model model = new Gson().fromJson(reader, Model.class);
            float[] glide = model.clips.get("glide").frames[0];
            float[][] hover = new float[25][];
            for (int i = 0; i < hover.length; i++) {
                double phase = 2 * Math.PI * i / (hover.length - 1);
                hover[i] = glide.clone();
                // Sweep the roots slightly aft for arm clearance. Let the wrists trail each shallow beat.
                hover[i][2] += 8;
                hover[i][3] += (float)(3 * Math.cos(phase));
                hover[i][6] += (float)(2 * Math.cos(phase - 0.5));
            }
            model.clips.put("hover", new Clip(2.8F, true, hover));
            return model;
        } catch (IOException e) {
            throw new IllegalStateException("Cannot load wings model " + file, e);
        }
    }

    static void forget(AbstractClientPlayer player) {
        PLAYERS.remove(player);
    }

    static boolean flying(AbstractClientPlayer player) {
        return player.isFallFlying() || player.getAbilities().flying || player.getData(ModAttachments.WINGS_ABILITY_FLIGHT);
    }

    private static Mode mode(AbstractClientPlayer player, Mode previous, long boostLeft) {
        if (boostLeft > 0 && player.isFallFlying()) return Mode.BOOST;
        if (!player.isFallFlying()) return Mode.HOVER;
        if (dev.zsskayr.merlins_inferno.item.WingsCruise.held.test(player)) return Mode.GLIDE;
        float pitch = player.getXRot();
        if (pitch > (previous == Mode.DIVE ? 32 : 43)) return Mode.DIVE;
        if (player.getFallFlyingTicks() < 32 || pitch < (previous == Mode.FLIGHT ? -10 : -18)) return Mode.FLIGHT;
        return Mode.GLIDE;
    }

    static void render(AbstractClientPlayer player, float partialTick, PoseStack stack, VertexConsumer buffer, int light,
                       boolean atChestJoint) {
        render(player, partialTick, stack, buffer, light, atChestJoint, -1);
    }

    /** {@code color} is the vertex colour (ARGB): white for the wings themselves, a tint for the glint pass drawn over them. */
    static void render(AbstractClientPlayer player, float partialTick, PoseStack stack, VertexConsumer buffer, int light,
                       boolean atChestJoint, int color) {
        Model model = sharedModel;
        Playback playback = PLAYERS.get(player);
        if (playback == null || playback.model != model) {
            if (!flying(player) || player.onGround()) return;
            playback = new Playback(model);
            PLAYERS.put(player, playback);
        }
        long boostLeft = player.getData(ModAttachments.WINGS_BOOST_UNTIL) - player.level().getGameTime();
        Mode next = flying(player) && !player.onGround() ? mode(player, playback.mode, boostLeft) : Mode.GROUNDED;
        // Begin folding before ground contact. Standing and ordinary jumps never show the wings.
        if (next != Mode.BOOST && player.isFallFlying() && player.getDeltaMovement().y < -0.08
                && !player.level().noCollision(player, player.getBoundingBox().move(0, -0.65, 0)))
            next = Mode.GROUNDED;

        double now = (player.tickCount + (double)partialTick) / 20;
        if (next != playback.mode) {
            double started = next == Mode.BOOST ? now - Math.max(0, WingsItem.BOOST_TICKS - boostLeft + partialTick) / 20 : now;
            playback.change(next, now, started);
        }
        playback.sample(now);
        if (playback.pose[0] <= 0.001F) {
            if (next == Mode.GROUNDED) forget(player);
            return;
        }
        float downOffset = atChestJoint ? CHEST_JOINT_DOWN_OFFSET : 0;
        float flightTilt = 0;
        if (player.isFallFlying() && !player.isAutoSpinAttack()) {
            // PlayerRenderer pitches the chest forward over the first ten ticks of elytra flight.
            float ticks = player.getFallFlyingTicks() + partialTick;
            flightTilt = GLIDING_WING_TILT * Mth.clamp(ticks * ticks / 100.0F, 0, 1);
        }
        // Bank about the forward axis of the prone torso, through the shoulder line.
        var velocity = player.getDeltaMovementLerped(partialTick);
        var look = player.getViewVector(partialTick);
        double error = Math.atan2(velocity.x * look.z - velocity.z * look.x, velocity.x * look.x + velocity.z * look.z);
        float target = player.isFallFlying() && velocity.horizontalDistanceSqr() > 0.0025 && look.horizontalDistanceSqr() > 0.0001
                ? (float)Math.clamp(Math.toDegrees(error) * 0.32, -16, 16) : 0;
        double dt = playback.bankTime == 0 ? 0 : Math.clamp(now - playback.bankTime, 0, 0.25);
        playback.bankTime = now;
        float smoothing = (float)-Math.expm1(-8 * dt);
        playback.bank = Mth.lerp(smoothing, playback.bank, target);
        float hoverBackOffset = atChestJoint && next == Mode.HOVER
                ? (2.0F / 16) * Mth.clamp((float)(velocity.horizontalDistance() - 0.02) / 0.10F, 0, 1)
                : 0;
        playback.hoverBackOffset = Mth.lerp(smoothing, playback.hoverBackOffset, hoverBackOffset);
        float backOffset = BACK_OFFSET + (atChestJoint ? playback.hoverBackOffset : 0);
        stack.pushPose();
        stack.translate(0, 1.5F + downOffset, -0.25F + backOffset);
        stack.scale(-1, -1, 1); // Blockbench is y-up, with the back at positive z.
        stack.translate(0, 22 / 16f, 7.2f / 16);
        stack.mulPose(Axis.YP.rotationDegrees(playback.bank));
        stack.translate(0, -22 / 16f, -7.2f / 16);
        float tuck = Mth.clamp((-playback.pose[3] - 20) / 30, 0, 1);
        tuck = tuck * tuck * (3 - 2 * tuck);
        if (atChestJoint) {
            // Blend back to the original tilt as the wings fold into a dive.
            flightTilt *= Mth.lerp(tuck, CHEST_JOINT_GLIDING_WING_TILT / GLIDING_WING_TILT, 1.0F);
        }
        float[] frame = playback.pose.clone();
        float[] level = model.clips.get("glide").frames[0];
        // Reduce the shoulder sweep about the gliding pose, including entry and exit clips.
        for (int i = 1; i <= 3; i++)
            frame[i] = Mth.lerp(FLAP_AMPLITUDE, level[i], frame[i]);
        if (tuck > 0) {
            // Keep the normal flight alignment; close the fan only around the torso's z axis.
            for (int i = 1; i < frame.length; i++) frame[i] = Mth.lerp(tuck, frame[i], level[i]);
        }
        model.root.draw(stack, buffer, light, color, frame, true, flightTilt, tuck);
        stack.popPose();
    }
}

