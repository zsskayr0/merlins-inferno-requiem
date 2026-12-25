package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import org.junit.jupiter.api.Test;

class WyvernPartsTest {
    @Test void eachStageIsShedOnce() {
        int last = WyvernAge.Stage.values().length - 1, all = 0;
        for (int i = 1; i <= last; i++) all += WyvernParts.moults(i - 1, i);
        assertEquals(all, WyvernParts.moults(0, last));
        assertEquals(36, all);
        assertEquals(0, WyvernParts.moults(3, 3));
        assertEquals(0, WyvernParts.moults(4, 2), "made younger it sheds nothing");
    }
    @Test void whatTheSlainLeaveFollowsTheirSize() {
        assertEquals(1, WyvernParts.shares(WyvernAge.ADULT), 1e-9);
        assertTrue(WyvernParts.shares(0) < .06);
        assertEquals(3.3, WyvernParts.shares(WyvernAge.OLDEST), .1);
    }
    @Test void everyKindLeavesItsOwnScale() throws Exception {
        for (WyvernSpecies kind : WyvernSpecies.values()) try (var in = new InputStreamReader(
                getClass().getResourceAsStream("/data/merlins_inferno/loot_table/entities/" + kind.id() + "_wyvern.json"), StandardCharsets.UTF_8)) {
            var pools = JsonParser.parseReader(in).getAsJsonObject().getAsJsonArray("pools");
            assertEquals("merlins_inferno:" + kind.id() + "_scale", pools.get(0).getAsJsonObject().getAsJsonArray("entries").get(0).getAsJsonObject().get("name").getAsString());
            assertEquals(4, pools.size());
        }
    }
}
