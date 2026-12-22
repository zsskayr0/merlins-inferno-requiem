package dev.zsskayr.merlins_inferno.client.gevriel;

import dev.zsskayr.merlins_inferno.client.animation.BlockbenchRig;
import dev.zsskayr.merlins_inferno.entity.celestial.GevrielMotion;
import dev.zsskayr.merlins_inferno.entity.celestial.GevrielMotion.Cue;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Objects;

import static org.junit.jupiter.api.Assertions.*;

class GevrielAnimationTest {
    private static BlockbenchRig rig;
    private static final String ASSETS = "/assets/merlins_inferno/";

    @BeforeAll
    static void load() throws IOException {
        try (var model = file("rig"); var clips = file("motion")) {
            rig = new BlockbenchRig(model, clips);
        }
    }

    private static InputStreamReader file(String name) {
        return new InputStreamReader(Objects.requireNonNull(GevrielAnimationTest.class.getResourceAsStream(
                ASSETS + "gevriel/" + name + ".json")), StandardCharsets.UTF_8);
    }

    @Test
    void allThreeMaterialsAndAuthoredChannelsSurviveExport() throws IOException {
        assertEquals(58, rig.bones.length);
        assertEquals(40, rig.clips.size());
        int[] counts = new int[3];
        for (int i = 0; i < rig.bones.length; i++) {
            var bone = rig.bones[i];
            assertTrue(bone.parent() < i);
            counts[bone.texture()] += bone.faces().length;
            for (var face : bone.faces()) {
                assertEquals(13, face.length);
                for (int j = 9; j < 13; j++) assertTrue(face[j] >= 0 && face[j] <= 1);
            }
        }
        assertArrayEquals(new int[]{1320, 54, 6}, counts);
        String[] paths = {"entity/gevriel", "entity/wings/seraph_wings", "item/gracious_halo_worn_blue"};
        int[] widths = {512, 128, 88}, heights = {512, 128, 60};
        for (int i = 0; i < paths.length; i++) {
            var image = ImageIO.read(Objects.requireNonNull(getClass().getResource(ASSETS + "textures/" + paths[i] + ".png")));
            assertEquals(widths[i], image.getWidth());
            assertEquals(heights[i], image.getHeight());
        }
        rig.clips.forEach((name, clip) -> {
            for (var tr : clip.tracks()) {
                var keys = tr.keys();
                assertTrue(keys.length >= 8 && keys.length % 4 == 0);
                assertEquals(0, keys[0]);
                assertEquals(clip.seconds(), keys[keys.length - 4]);
                for (int k = 4; k < keys.length; k += 4) assertTrue(keys[k] > keys[k - 4]);
            }
            for (int t = 0; t <= Math.ceil(20 * clip.seconds()); t++) {
                rig.sample(name, t / 20f, rig.pose);
                rig.updateMatrices();
                for (var matrix : rig.matrices) assertTrue(matrix.isFinite(), name);
            }
        });
        assertEquals(GevrielMotion.DEATH_TICKS, Math.round(20 * rig.clips.get("death").seconds()));
        assertEquals(GevrielMotion.INTRO_TICKS, Math.round(20 * rig.clips.get("manifestation").seconds()));
    }

    @Test
    void lateTrackingDoesNotReplayTheIntroAndDeathAlwaysWins() {
        var state = new GevrielMotion();
        assertEquals(4, state.action(1, Cue.MANIFESTATION, 200, 80, 0, false, 0).seconds());
        assertNull(state.action(1, Cue.MANIFESTATION, 200, 128, 0, false, 0));
        state.tick(3, 0, 0, true, true, true, false, 282, Cue.MANIFESTATION, 200);
        assertEquals("melee_attack", state.action(4, Cue.MANIFESTATION, 200, 83, 0, false, 0).clip());
        assertNull(state.action(26, Cue.MANIFESTATION, 200, 105, 0, false, 0));
        assertEquals("death", state.action(26, Cue.CAST_PREPARE, 306, 0, 7, true, 0).clip());
        assertEquals("melee_attack", state.action(4, Cue.MELEE_ATTACK, 0, 300, 0, false, 0).clip());
    }

    @Test
    void allServerCuesResolveAndUseVisualTravelOnlyOnce() {
        var state = new GevrielMotion();
        var pose = new GevrielPose(rig);
        int root = rig.index("Gevriel") * 6;
        int halo = rig.index("halo_plane_A") * 6;
        for (Cue cue : Cue.values()) {
            if (cue == Cue.NONE) continue;
            var action = state.action(48, cue, 12, 21, 0, false, 0);
            assertNotNull(action);
            assertTrue(rig.clips.containsKey(action.clip()));
            pose.evaluate(state, action, 48, 0, 0, 0);
            assertEquals(36, rig.pose[halo + 1], .001);
            switch (cue) {
                case EVADE_LEFT, EVADE_RIGHT -> assertEquals(0, rig.pose[root + 3]);
                case AERIAL_DASH, WING_ASSISTED_DASH, AERIAL_ATTACK -> assertEquals(0, rig.pose[root + 5]);
            }
        }
        assertEquals("cast_sustain", state.action(60, Cue.CAST_PREPARE, 0, 60, 0, false, 0).clip());
        assertEquals("wing_recovery", state.action(40, Cue.WING_ASSISTED_DASH, 0, 40, 0, false, 0).clip());
        pose.evaluate(state, null, 0, 0, 0, 0);
        float[] idle = new float[rig.pose.length];
        rig.sample("ground_idle", 0, idle);
        assertArrayEquals(idle, rig.pose, .0001f);
    }

    @Test
    void locomotionUsesDistanceAndReturnsToGroundAfterPursuit() {
        var state = new GevrielMotion();
        for (int t = 1; t <= 90; t++) state.tick(t, .23, 0, true, true, false, false, t, Cue.NONE, -1);
        assertEquals(1, state.air(1), .001);
        assertEquals(1, state.run(1), .001);
        float phase = state.phase(1);
        state.tick(91, 50, 0, true, true, false, false, 91, Cue.NONE, -1);
        assertEquals(phase, state.phase(1), .00001);
        for (int t = 92; t <= 120; t++) state.tick(t, 0, 0, true, false, false, false, t, Cue.NONE, -1);
        assertEquals("descent", state.locomotion(120).clip());
        assertEquals("landing", state.locomotion(156).clip());
        assertNull(state.locomotion(200));
    }
}
