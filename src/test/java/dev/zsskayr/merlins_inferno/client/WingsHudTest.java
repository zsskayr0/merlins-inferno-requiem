package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.client.WingsHud.Look;
import dev.zsskayr.merlins_inferno.client.WingsHud.Mode;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import java.io.IOException;
import javax.imageio.ImageIO;
import net.minecraft.resources.ResourceLocation;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class WingsHudTest {
    private static java.awt.image.BufferedImage image(ResourceLocation at, int w, int h) throws IOException {
        var url = WingsHudTest.class.getResource("/assets/" + at.getNamespace() + "/" + at.getPath());
        assertNotNull(url, at.toString());
        var image = ImageIO.read(url);
        assertEquals(w, image.getWidth(), at.toString());
        assertEquals(h, image.getHeight(), at.toString());
        return image;
    }

    @Test void everyPairHasItsArt() throws IOException {
        int f = WingsHud.FRAME * 4;
        for (var look : Look.values()) {
            var sheet = image(look.frames, WingsHud.FRAMES * f, WingsHud.ROWS * f);
            for (int i = 0; i < WingsHud.FRAMES * WingsHud.ROWS; i++) {
                int x = i % WingsHud.FRAMES * f, y = i / WingsHud.FRAMES * f, seen = 0;
                for (int j = 0; j < f; j++) {
                    // someone in every frame, and nobody over its edge
                    seen += sheet.getRGB(x + WingsHud.MIDDLE_X * 4, y + j) >>> 24;
                    assertEquals(0, (sheet.getRGB(x, y + j) | sheet.getRGB(x + f - 1, y + j) | sheet.getRGB(x + j, y) | sheet.getRGB(x + j, y + f - 1)) >>> 24, look + " " + i);
                }
                assertTrue(seen > 1000, look + " " + i);
            }
            var banner = image(look.banner, 2 * WingsHud.BANNER_W, WingsHud.BANNER_H);
            for (int y = 0; y < WingsHud.BANNER_H; y++) for (int x = 0; x < WingsHud.BANNER_W; x++)
                assertEquals(banner.getRGB(x, y) >>> 24, banner.getRGB(x + WingsHud.BANNER_W, y) >>> 24);
            image(look.emblem, 4 * WingsHud.BANNER_W, 4 * WingsHud.BANNER_H);
            for (var smooth : new ResourceLocation[]{look.frames, look.emblem})
                assertNotNull(WingsHudTest.class.getResource("/assets/" + smooth.getNamespace() + "/" + smooth.getPath() + ".mcmeta"));
        }
    }

    /** The player stays on the slip and clear of the number at any speed; what hangs from it stays within the HUD's height. */
    @Test void theSlipHoldsThePlayer() {
        for (int push : new int[]{0, SpeedGauge.DIGIT, 2 * SpeedGauge.DIGIT}) {
            assertTrue(SpeedGauge.at(0, FlightSpecies.SOLSTICE, push) - WingsHud.MIDDLE_X >= WingsHud.X);
            assertTrue(SpeedGauge.at(400, FlightSpecies.SOLSTICE, push) + 6 < SpeedGauge.METRES - push - 10);
        }
        assertTrue(WingsHud.LINE_Y - WingsHud.MIDDLE_Y >= 0 && WingsHud.LINE_Y + WingsHud.MIDDLE_Y <= PaperPiece.WINGS_SLIP.height);
        assertTrue(WingsHud.Y + PaperPiece.WINGS_SLIP.height + WingsHud.DOWN < MountHudLayout.HEIGHT);
        assertTrue(WingsHud.DOWN < WingsHud.BANNER_H && WingsHud.WAITING < WingsHud.DOWN);
    }

    /** What the Tattered and the Fallen Wings, and the Seraph Wings, hold to: 34 and 50 blocks a second. */
    @Test void theNotchIsTheWingsOwnPace() {
        assertEquals(34, WingsHud.steady(.992), 1);
        assertEquals(50, WingsHud.steady(.9945), 1);
        assertTrue(WingsHud.steady(.99) < WingsHud.steady(.992));
    }

    @Test void aBoostPullsTheBannerInAndItComesDownAgain() {
        var s = new WingsHud.State();
        for (int i = 0; i < 100; i++) s.update(true, Look.SERAPH, 40, Mode.GLIDE, 0, 1, 10, 1);
        assertEquals(WingsHud.DOWN, s.down, .1F);
        assertEquals(1, s.flood);
        for (int i = 0; i < 10; i++) {
            s.update(true, Look.SERAPH, 70, Mode.BOOST, 0, i / 700F, 10, 1);
            assertEquals(1, s.flood); // in colour, until it is gone
        }
        assertTrue(s.down < 25);
        for (int i = 10; i < 30; i++) s.update(true, Look.SERAPH, 70, Mode.BOOST, 0, i / 700F, 10, 1);
        float before = 0;
        for (int i = 30; i < 700; i++) {
            s.update(true, Look.SERAPH, 60, Mode.GLIDE, 0, i / 700F, 10, 1);
            assertEquals(0, s.flood);
            assertTrue(s.down >= before && s.down <= WingsHud.WAITING);
            assertFalse(s.rang);
            before = s.down;
        }
        assertEquals(WingsHud.WAITING, before, .2F);
        s.update(true, Look.SERAPH, 60, Mode.GLIDE, 0, 1, 10, 1);
        assertTrue(s.rang);
        for (int i = 0; i < 200; i++) {
            s.update(true, Look.SERAPH, 60, Mode.GLIDE, 0, 1, 10, 1);
            assertTrue(!s.rang && s.down > WingsHud.WAITING - 1 && s.down < WingsHud.BANNER_H);
        }
        assertEquals(1, s.flood);
        assertEquals(WingsHud.DOWN, s.down, .1F);
        // landing puts it all away, and the next flight begins anew
        for (int i = 0; i < 60; i++) s.update(false, Look.SERAPH, 0, Mode.BEAT, 0, 1, 10, 1);
        assertEquals(0, s.gauge.out);
        s.update(true, Look.TATTERED, 20, Mode.BEAT, 0, 1, 10, 1);
        assertTrue(s.down < 1 && !s.rang);
    }

    @Test void withoutMotionItIsThereAtOnce() {
        var s = new WingsHud.State();
        s.update(true, Look.FALLEN, 30, Mode.GLIDE, 30, 1, 10, 0);
        assertEquals(1, s.gauge.out);
        assertEquals(WingsHud.DOWN, s.down);
        assertEquals(0, s.sway);
        s.update(true, Look.FALLEN, 50, Mode.BOOST, 0, 0, 10, 0);
        assertEquals(0, s.down);
        s.update(true, Look.FALLEN, 50, Mode.GLIDE, 0, .5F, 10, 0);
        assertEquals(WingsHud.WAITING / 2F, s.down);
        assertEquals(0, s.flood);
    }

    /** The wings fold for a dive and spread again through every frame between, and a frame is always one of the sheet's. */
    @Test void theWingsFoldAndSpread() {
        assertEquals(Mode.BOOST, Mode.of(Mode.DIVE, true, 60, 100));
        assertEquals(Mode.DIVE, Mode.of(Mode.DIVE, false, 35, 100));
        assertEquals(Mode.GLIDE, Mode.of(Mode.GLIDE, false, 35, 100));
        assertEquals(Mode.BEAT, Mode.of(Mode.GLIDE, false, 0, 10));
        var s = new WingsHud.State();
        for (int i = 0; i < 80; i++) s.update(true, Look.FALLEN, 30, Mode.GLIDE, 0, 1, 10, 1);
        assertEquals(0, s.row);
        int row = 0, frame = 0;
        for (int i = 0; i < 60; i++) {
            s.update(true, Look.FALLEN, 40, Mode.DIVE, 0, 1, 10, 1);
            if (s.row == 2 && row == 2) assertTrue(s.frame - frame <= 1);
            row = s.row;
            frame = s.frame;
        }
        assertEquals(3, s.row);
        for (int i = 0; i < 135; i++) s.update(true, Look.FALLEN, 50, Mode.BOOST, 0, 0, 10, 1);
        assertEquals(4, s.row);
        s.update(true, Look.FALLEN, 50, Mode.GLIDE, 0, .1F, 10, 1);
        assertEquals(2, s.row); // folded from the boost, it spreads
        for (int i = 0; i < 60; i++) s.update(true, Look.FALLEN, 40, Mode.GLIDE, 40, .2F, 10, 1);
        assertEquals(0, s.row);
        assertEquals(WingsHud.FRAMES - 1, s.frame);
        for (float lean = -90; lean < 90; lean += 5) {
            s.update(true, Look.FALLEN, 40, Mode.GLIDE, lean, .2F, 10, 1);
            assertTrue(s.frame >= 0 && s.frame < WingsHud.FRAMES);
        }
    }

    /** On the ground it comes back twice as fast, while the game's own share of it keeps starting anew. */
    @Test void theBoostComesBack() {
        var r = new WingsHud.Recharge();
        assertEquals(1, r.back(0));
        Object wings = new Object();
        r.tick(wings, 1, 140, 1, false, true);
        assertEquals(0, r.back(0), .01F);
        for (int i = 1; i <= 70; i++) r.tick(wings, 1 - i / 140F, 140, 1, false, i < 30);
        assertEquals(.5F, r.back(0), .01F);
        for (int i = 0; i < 20; i++) r.tick(wings, 1, 140, 1, true, false);
        assertEquals(110 / 140F, r.back(0), .01F);
        r.tick(wings, .9F, 140, 1, false, false);
        assertEquals(111 / 140F, r.back(0), .01F);
        r.tick(wings, 0, 140, 1, false, false);
        assertEquals(1, r.back(0));
        // another pair has its own
        r.tick(wings, .5F, 140, 1, false, false);
        r.tick(new Object(), .25F, 460, 1, false, false);
        assertEquals(.75F, r.back(0), .01F);
    }
}
