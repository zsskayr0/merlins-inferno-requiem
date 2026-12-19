package dev.zsskayr.merlins_inferno.client.cain;

import dev.zsskayr.merlins_inferno.entity.cain.CainMotion;
import org.joml.Vector3f;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

class CainAnimationTest {
    private static CainRig rig;

    @BeforeAll
    static void load() throws IOException {
        try (var model = resource("rig"); var animation = resource("motion")) {
            rig = new CainRig(model, animation);
        }
    }

    private static InputStreamReader resource(String key) {
        return new InputStreamReader(Objects.requireNonNull(CainAnimationTest.class.getResourceAsStream(
                "/assets/merlins_inferno/cain/" + key + ".json")), StandardCharsets.UTF_8);
    }

    @Test
    void shippedRigAndAllAuthoredChannelsAreWellFormed() throws IOException {
        var atlas = ImageIO.read(Objects.requireNonNull(getClass().getResource(
                "/assets/merlins_inferno/textures/entity/cain/cain.png")));
        assertEquals(384, atlas.getWidth());
        assertEquals(256, atlas.getHeight());
        assertEquals(79, rig.bones.length);
        assertEquals(1561, Arrays.stream(rig.bones).mapToInt(b -> b.faces().length).sum());
        for (int i = 0; i < rig.bones.length; i++) {
            var bone = rig.bones[i];
            assertTrue(bone.parent() < i);
            for (float[] face : bone.faces()) {
                assertEquals(13, face.length);
                for (int j = 9; j < 13; j++) assertTrue(face[j] >= 0 && face[j] <= 1);
            }
        }
        assertEquals(34, rig.clips.size());
        rig.clips.forEach((name, clip) -> {
            for (var track : clip.tracks()) {
                float[] keys = track.keys();
                assertTrue(keys.length >= 8 && keys.length % 4 == 0);
                assertTrue(track.offset() >= 0 && track.offset() + 2 < rig.pose.length);
                assertEquals(0f, keys[0]);
                assertEquals(clip.seconds(), keys[keys.length-4]);
                for (int i = 4; i < keys.length; i += 4) assertTrue(keys[i] > keys[i-4], name);
                if (clip.loop()) for (int j = 1; j <= 3; j++) {
                    assertEquals(keys[j], keys[keys.length - 4 + j], .0001f, name);
                }
            }
            for (int tick = 0; tick <= Math.ceil(clip.seconds() * 20); tick++) {
                rig.sample(name, tick / 20f, rig.pose);
                rig.updateMatrices();
                for (var matrix : rig.matrices) assertTrue(matrix.isFinite(), name);
            }
        });
    }

    private Vector3f point(String name, float x, float y, float z) {
        return rig.matrices[rig.index(name)].transformPosition(new Vector3f(x, y, z));
    }

    @Test
    void covenGripStaysInTheHandAndTipFollowsTheStrike() {
        var sprite = CainPose.darkCovenTransform();
        // The generated item's origin is the center of the texture, with Y pointing up.
        var grip = sprite.transformPosition(new Vector3f(-1F/3, -1F/3, 0));
        var tip = sprite.transformPosition(new Vector3f(15F/36, 15F/36, 0));
        var edge = sprite.transformPosition(new Vector3f(3F/36, -3F/36, 0));
        assertEquals(0, grip.length(), .00001f);
        assertTrue(edge.y > 0);
        assertTrue(tip.z < -1.5f);
        assertEquals(0, tip.y, .00001f);
        assertEquals(0, tip.x, .00001f);
        rig.sample("attack", .3f, rig.pose);
        rig.updateMatrices();
        var socket = rig.bones[rig.index("weapon_socket_R")].pivot();
        var contact = tip.mul(16).add(socket[0], socket[1], socket[2]);
        rig.matrices[rig.index("weapon_socket_R")].transformPosition(contact);
        assertEquals(0, contact.x, .2f);
        assertEquals(18.2f, contact.y, .1f);
        assertTrue(contact.z < -38);
    }

    // Reference coordinates measured independently in the approved BB preview.
    @Test
    void instantAndAnnouncedHitsBothReachTheOriginalContactFrame() {
        CainPose animator = new CainPose(rig);
        for (boolean announced : new boolean[]{false, true}) {
            CainMotion state = new CainMotion();
            if (announced) {
                state.anticipate(100);
                assertTrue(state.action(105, 0, 0, 0, false).seconds() < .3f);
            }
            state.strike(106);
            for (float tick : new float[]{106, 106.75f, 107}) {
                var action = state.action(tick, 0, 9, 0, false);
                assertEquals("attack", action.clip());
                assertEquals(.3f, action.seconds());
                animator.evaluate(state, action, 12, 0, true, false, 30, 15);
                assertTrue(point("weapon_socket_R", 5.23f, 12.01f, 0)
                        .distance(.30604f, 18.19499f, -13.11225f) < .001);
                assertTrue(point("weapon_socket_R", 5.23f, 12.01f, -26)
                        .distance(-.11061f, 18.21246f, -39.1089f) < .001);
                assertTrue(point("head", 0, 28, -4).distance(-1.70998f, 26.40063f, -7.07743f) < .001);
            }
            assertTrue(state.action(111, 0, 0, 0, false).seconds() > .3f);
            assertNull(state.action(121, 0, 0, 0, false));
        }
    }

    @Test
    void anImmediateStrikeSupersedesDrawingTheSwordInEitherPacketOrder() {
        for (boolean eventFirst : new boolean[]{true, false}) {
            CainMotion state = new CainMotion();
            if (eventFirst) state.strike(20);
            state.tick(21, 0, 0, true, -1);
            if (!eventFirst) state.strike(21);
            assertEquals("attack", state.action(21, 0, 0, 0, false).clip());
            assertNull(state.action(37, 0, 0, 0, false));
            state.tick(38, 0, 0, false, -1);
            assertEquals("combat_exit", state.action(38, 0, 0, 0, false).clip());
        }
    }

    @Test
    void anActionDoesNotLeakToTheNextMobOnTheSameRenderer() {
        CainPose animator = new CainPose(rig);
        var first = new CainMotion();
        first.strike(44);
        animator.evaluate(first, first.action(44, 0, 0, 0, false), 0, 0, true, false, 0, 0);
        animator.evaluate(new CainMotion(), null, 0, 0, true, false, 0, 0);
        assertTrue(point("head", 0, 28, -4).distance(-.18203f, 27.77952f, -4.22991f) < .001);
        assertTrue(point("primary_outer_R", 35, 30, 4).distance(18.31858f, 13.72816f, 10.53205f) < .001);
    }

    @Test
    void abandonedWindupNeverReachesContact() {
        var state = new CainMotion();
        state.anticipate(100);
        for (float tick = 100; tick < 111; tick += .125f) {
            var action = state.action(tick, 0, 0, 0, false);
            assertTrue(action.seconds() < .3f);
        }
        assertNull(state.action(111, 0, 0, 0, false));
    }

    @Test
    void lateTrackerAndIndependentClocks() {
        var active = new CainMotion();
        var other = new CainMotion();
        active.tick(1, 0, 0, true, 93);
        assertNull(active.action(1, 0, 0, 0, false));
        assertTrue(active.pact());
        assertEquals(3.5f, active.pactSeconds(0));
        assertFalse(other.pact());
        other.tick(1, 0, 0, true, 0);
        assertEquals("pact_invoke", other.action(1, 0, 0, 0, false).clip());
        active.tick(68, 0, 0, true, -1);
        assertEquals("pact_release", active.action(68, 0, 0, 0, false).clip());
        assertEquals("hurt", active.action(69, 0, 10, 0, false).clip());
        active.strike(70);
        assertEquals("death", active.action(71, 0, 10, 1, true).clip());
        assertEquals(1f, active.action(90, 0, 0, 20, true).seconds());
    }

    @Test
    void distanceAdvancesTheActualPlantedFootAndTeleportsDoNot() {
        CainPose animator = new CainPose(rig);
        for (int mode = 0; mode < 3; mode++) {
            var state = new CainMotion();
            boolean pact = mode == 2;
            double distance = switch (mode) {
                case 0 -> .108;
                case 1 -> .244;
                default -> .477;
            };
            for (int i = 0; i < 50; i++) state.tick(i, distance, 0, false, pact ? 90 : -1);
            float duty = mode == 0 ? .55f : pact ? .25f : 1f / 3;
            int checked = 0;
            for (int i = 50; i < 95; i++) {
                state.tick(i, distance, 0, false, pact ? 90 : -1);
                if (state.phase(1) < state.phase(0) || state.phase(1) > duty) continue;
                animator.evaluate(state, null, 1, 0, true, false, 0, 0);
                Vector3f from = point("foot_R", 2.22f, 0, 0);
                animator.evaluate(state, null, 1, 1, true, false, 0, 0);
                Vector3f to = point("foot_R", 2.22f, 0, 0);
                assertEquals(0, from.y, .012);
                assertEquals(0, to.y, .012);
                assertEquals(distance, (to.z - from.z) * CainMotion.MODEL_SCALE / 16, .002);
                checked++;
            }
            assertTrue(checked > 0);
            state.tick(96, 30, 0, false, -1);
            assertEquals(state.phase(0), state.phase(1));
        }
    }
}
