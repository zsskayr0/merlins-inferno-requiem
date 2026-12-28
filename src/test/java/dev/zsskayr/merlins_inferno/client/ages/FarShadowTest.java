package dev.zsskayr.merlins_inferno.client.ages;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.client.FarShadow;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernBodies;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.Arrays;
import org.junit.jupiter.api.Test;
import software.bernie.geckolib.cache.object.BakedGeoModel;

class FarShadowTest {
    private static void check(String body, int count) {
        int[] fine = FarShadow.faces(body, count, FarShadow.FINE), simple = FarShadow.faces(body, count, FarShadow.SIMPLE);
        assertNotNull(fine, body + " has a far shadow for the faces it has now");
        assertTrue(simple.length < fine.length && fine.length < count, body);
        for (int[] some : new int[][]{fine, simple}) {
            assertEquals(some.length, Arrays.stream(some).distinct().count(), body);
            assertTrue(Arrays.stream(some).allMatch(q -> q >= 0 && q < count), body);
        }
        assertTrue(Arrays.stream(simple).allMatch(q -> Arrays.binarySearch(fine, q) >= 0), body + ": the fine one has all of the simple one");
        assertNull(FarShadow.faces(body, count, FarShadow.WHOLE), "near by it is drawn whole");
        assertNull(FarShadow.faces(body, count + 1, FarShadow.SIMPLE), "and so is a body that is not the one they were chosen for");
    }
    @Test void everyBodyHasOne() {
        for (WyvernSpecies kind : WyvernSpecies.values()) for (boolean female : new boolean[]{false, true}) check(kind.id() + (female ? "_female" : "_male"), WyvernBodies.body(kind, female, WyvernAge.ADULT).owner.length);
        for (String sex : new String[]{"_male", "_female"}) check("hyde" + sex, AgedTest.rig(AgeForm.HYDE).cube.length);
    }
    /** The faces are numbered as its ages have them: each of those GeckoLib draws is one of them, on the model itself and on a body of another age. */
    @Test void theHydesFacesAreFound() throws Exception {
        BakedGeoModel model = AgedTest.model("hyde");
        AgeRig rig = AgedTest.rig(AgeForm.HYDE);
        for (BakedGeoModel body : new BakedGeoModel[]{model, AgedTest.aged(AgeForm.HYDE, AgedTest.hide(AgeForm.HYDE), model, 3, true).baked}) {
            var faces = Aged.faces(rig, body);
            assertEquals(rig.cube.length, faces.size());
            assertEquals(rig.cube.length, faces.values().stream().distinct().count());
        }
    }
}
