package dev.zsskayr.merlins_inferno.client;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Locale;
import javax.imageio.ImageIO;
import net.minecraft.network.chat.Component;
import org.junit.jupiter.api.Test;

class BossBarsTest {
    private static final class Count implements BossArt.Pen {
        int live, spent;
        @Override public void put(int u, int v, int w, int h, float x, float y, int rgb, float alpha) {
            assertTrue(u >= 0 && v >= 0 && w > 0 && h > 0 && u + w <= BossArt.WIDTH && v + h <= BossArt.SHEET, u + " " + v + " " + w + " " + h);
            if (v == 0) live += w;
            if (v == BossArt.TALL) spent += w;
        }
        @Override public void glow(float x, float y, float rx, float ry, int rgb, float alpha) { assertTrue(alpha >= 0 && alpha <= 1); }
    }

    @Test
    void everyBossHasItsBarByItsName() {
        for (BossArt art : BossArt.values()) assertEquals(art, BossBars.of(Component.translatable("entity.merlins_inferno." + art.name().toLowerCase(Locale.ROOT))));
        assertEquals(BossArt.MIKHAEL, BossBars.of(Component.empty().append("[Red] ").append(Component.translatable("entity.merlins_inferno.mikhael"))));
        assertNull(BossBars.of(Component.translatable("entity.minecraft.wither")));
        assertNull(BossBars.of(Component.translatable("entity.merlins_inferno.dullahan")));
        assertNull(BossBars.of(Component.translatable("entity.merlins_inferno.sacred_priest")));
        assertNull(BossBars.of(Component.literal("Bob")));
    }
    @Test
    void theNameIsParted() {
        assertArrayEquals(new String[] {"Mikha'el", "the Unanswered"}, BossBars.title("Mikha'el, the Unanswered"));
        assertArrayEquals(new String[] {"Mikha'el", ""}, BossBars.title("Mikha'el"));
    }
    @Test
    void theSheetsAreThereAndEveryLifeStaysOnThem() throws Exception {
        for (BossArt art : BossArt.values()) {
            try (var in = BossBarsTest.class.getResourceAsStream("/assets/merlins_inferno/textures/gui/boss/" + art.name().toLowerCase(Locale.ROOT) + ".png")) {
                assertNotNull(in, art.name());
                var sheet = ImageIO.read(in);
                assertEquals(BossArt.WIDTH, sheet.getWidth());
                assertEquals(BossArt.SHEET, sheet.getHeight());
            }
            var state = new BossArt.State();
            state.tolls = 3;
            for (int i = 1000; i >= 0; i--) state.draw(art, new Count(), i / 1000F, 5 + (1000 - i) * .01F, true);
        }
    }
    @Test
    void aSwordIsWholeHoweverMuchIsSpent() {
        for (float life : new float[] {1, .77F, .5F, .31F, .01F, 0}) for (BossArt art : new BossArt[] {BossArt.CAIN, BossArt.MIKHAEL, BossArt.ELIAS, BossArt.OSTARA}) {
            var count = new Count();
            new BossArt.State().draw(art, count, life, 1, true);
            assertEquals(BossArt.WIDTH, count.live + count.spent, art + " at " + life);
        }
    }
    @Test
    void whatIsLostFallsOnceAndHealingDropsNothing() {
        var state = new BossArt.State();
        state.draw(BossArt.CIRCE, new Count(), .5F, 1, true);
        assertEquals(0, state.falling());
        state.draw(BossArt.CIRCE, new Count(), .4F, 1.1F, true);
        assertEquals(2, state.falling());
        state.draw(BossArt.CIRCE, new Count(), .4F, 1.2F, true);
        assertEquals(2, state.falling());
        state.draw(BossArt.CIRCE, new Count(), .9F, 2.5F, true);
        assertEquals(0, state.falling());
        state.draw(BossArt.CIRCE, new Count(), .2F, 2.6F, false);
        assertEquals(0, state.falling());
    }
    @Test
    void aBarKeepsItsLastPartUntilTheEnd() {
        assertEquals(20, BossArt.ANDRAS.live(1));
        assertEquals(1, BossArt.ANDRAS.live(.01F));
        assertEquals(0, BossArt.ANDRAS.live(0));
    }
}
