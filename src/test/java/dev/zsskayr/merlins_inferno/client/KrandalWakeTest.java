package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.client.ages.Turn;
import dev.zsskayr.merlins_inferno.client.scene.Skeleton;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.util.Random;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.GeoBone;

/** A part of it is in the world where it is drawn: the lava is thrown up there, and as the scenes have it. */
class KrandalWakeTest {
    private static GeoBone bone(GeoBone parent, String name, double[] pivot) {
        GeoBone bone = new GeoBone(parent, name, false, 0D, false, false);
        bone.updatePivot((float) pivot[0], (float) pivot[1], (float) pivot[2]);
        return bone;
    }
    @Test void itFacesTheWayItsBodyDoes() {
        GeoBone head = bone(null, "head", new double[]{0, 16, -32});
        // yaw 0 is south, 90 is west
        assertTrue(KrandalWake.joint(head, 0).distanceTo(new Vec3(0, 1, 2)) < 1e-4);
        assertTrue(KrandalWake.joint(head, 90).distanceTo(new Vec3(-2, 1, 0)) < 1e-4);
    }
    @Test void itIsWhereAScenePutsIt() {
        Random random = new Random(7);
        for (int n = 0; n < 50; n++) {
            double[][] pivot = {{0, 0, 0}, {0, 14, 3}, {2, 15, -20}};
            GeoBone[] all = new GeoBone[3];
            double[][] L = new double[3][];
            Skeleton model = new Skeleton() {
                @Override public int bone(String name) { return 2; }
                @Override public boolean jointed(String name) { return true; }
            };
            model.pivot = pivot;
            model.parent = new int[]{-1, 0, 1};
            for (int i = 0; i < 3; i++) {
                all[i] = bone(i == 0 ? null : all[i - 1], "b" + i, pivot[i]);
                all[i].updateRotation((float) random.nextGaussian(), (float) random.nextGaussian(), (float) random.nextGaussian());
                all[i].updatePosition((float) random.nextGaussian() * 4, (float) random.nextGaussian() * 4, (float) random.nextGaussian() * 4);
                double[] t = Turn.of(all[i].getRotX(), all[i].getRotY(), all[i].getRotZ());
                L[i] = Skeleton.local(t, -all[i].getPosX(), all[i].getPosY(), all[i].getPosZ());
            }
            float faces = random.nextFloat() * 360;
            double[] p = model.joint(L, 2);
            double h = Vec.fromGameYaw(faces), c = Math.cos(h), s = Math.sin(h);
            Vec3 scene = new Vec3(c * p[0] + s * p[2], p[1], c * p[2] - s * p[0]).scale(1 / 16.0), drawn = KrandalWake.joint(all[2], faces);
            assertTrue(scene.distanceTo(drawn) < 1e-3, scene + " " + drawn);
        }
    }
}
