package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import java.util.List;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.MutableComponent;
import org.junit.jupiter.api.Test;

class WrittenPlaceTest {
    private static void is(String words, String name, String dimension, int x, int z) { assertEquals(new WrittenPlace(name, dimension, x, z), WrittenPlace.read(words), words); }
    private static MutableComponent clicked(String text, ClickEvent.Action action, String value) { return Component.literal(text).withStyle(s -> s.withClickEvent(new ClickEvent(action, value))); }

    @Test void coordinatesAsPeopleWriteThem() {
        for (String s : List.of("7216 ~ -5984", "7216 81 -5984", "7216, -5984", "7216 -5984", "[7216, ~, -5984]", "/tp @s 7216 ~ -5984", " 7216.500000, 81.5, -5984.5 ", "7216 / 81 / -5984", "my base is at 7216 81 -5984."))
            is(s, "", "", 7216, -5984);
        is("X: 7216 Y: 81 Z: -5984", "", "", 7216, -5984);
        is("The nearest merlins_inferno:circe_house is at [7216, ~, -5984] (9371 blocks away)", "Circe House", "", 7216, -5984);
        is("[12:41:07] [Render thread/INFO]: [CHAT] The nearest #minecraft:village (minecraft:village_plains) is at [120, ~, 64] (80 blocks away)", "Village", "", 120, 64);
        is("/execute in merlins_inferno:evergarden run tp @s -5183.52 173.00 -3706.10 12.3 4.5", "", "merlins_inferno:evergarden", -5183, -3706);
    }
    @Test void nothingElseIsAPlace() {
        for (String s : new String[]{null, "", "hello", "I have 3, 4 apples", "7216", "2026-12-24", "99999999 64 0", "1.21.1 and 2", "https://example.com/1/2/3"}) assertNull(WrittenPlace.read(s), s);
    }
    @Test void whatTheMapsShare() {
        is("xaero-waypoint:My-Base^min^2:M:1240:71:-880:4:false:0:Internal-overworld-waypoints", "My_Base-2", "overworld", 1240, -880);
        is("<Steve> xaero-waypoint:Grove^col^ old:G:5:~:-9:4:false:0:Internal-dim%merlins-inferno$evergarden-waypoints", "Grove: old", "merlins-inferno:evergarden", 5, -9);
        is("/xaero_waypoint_add:My_Base:M:1240:71:-880:4:false:0:External", "My_Base", "", 1240, -880);
        is("[name:\"Old Mine\", x:12, y:40, z:-7, dim:minecraft:the_nether]", "Old Mine", "minecraft:the_nether", 12, -7);
        is("/jmc wpshare Steve [x:12, y:40, z:-7]", "", "", 12, -7);
        assertTrue(new WrittenPlace("", "merlins-inferno:evergarden", 0, 0).in("merlins_inferno:evergarden"));
        assertTrue(new WrittenPlace("", "the-nether", 0, 0).in("minecraft:the_nether"));
        assertFalse(new WrittenPlace("", "overworld", 0, 0).in("minecraft:the_nether"));
    }
    @Test void linesOfTheChat() {
        Component where = clicked("[7216, ~, -5984]", ClickEvent.Action.SUGGEST_COMMAND, "/tp @s 7216 ~ -5984");
        assertEquals(new WrittenPlace("Circe House", "", 7216, -5984), WyvernGoTo.find(Component.translatable("commands.locate.structure.success", "merlins_inferno:circe_house", where, 9371), 0));
        assertEquals(new WrittenPlace("Village Plains", "", 7216, -5984), WyvernGoTo.find(Component.translatable("commands.locate.structure.success", "#minecraft:village (minecraft:village_plains)", where, 9371), 0));
        assertNull(WyvernGoTo.find(Component.translatable("commands.teleport.success.location.single", "Dev", "0.5", "300.0", "0.5"), 0), "a teleport");
        Component xaero = clicked("Steve shared a waypoint", ClickEvent.Action.RUN_COMMAND, "/xaero_waypoint_add:Base:B:1240:71:-880:4:false:0:Internal-overworld-waypoints");
        assertEquals(new WrittenPlace("Base", "overworld", 1240, -880), WyvernGoTo.find(xaero, 0));
        Component journey = Component.translatable("chat.type.text", "Steve", Component.literal("").append(clicked("Waypoint Shared: Base", ClickEvent.Action.RUN_COMMAND, "/jmc wpshare Steve [name:\"Base\", x:1240, y:71, z:-880, dim:minecraft:overworld]")));
        assertEquals(new WrittenPlace("Base", "minecraft:overworld", 1240, -880), WyvernGoTo.find(journey, 0));
        assertNull(WyvernGoTo.find(Component.literal("<Steve> meet me at 10 64 20"), 0), "only what was shared as a place");
        assertNull(WyvernGoTo.find(clicked("[Go to]", ClickEvent.Action.RUN_COMMAND, "/wyvern_goto 1 2 minecraft:overworld Base"), 0));
    }
}
