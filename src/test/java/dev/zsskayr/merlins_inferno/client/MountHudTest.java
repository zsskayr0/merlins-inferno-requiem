package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDye;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalVariant;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.awt.image.BufferedImage;
import java.io.IOException;
import javax.imageio.ImageIO;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

class MountHudTest {
    @Test void orderBoard() throws IOException {
        int w = HydeOrderWheel.BANNER_W, h = HydeOrderWheel.BANNER_H;
        var banners = texture("orders/banners", 4 * w, 2 * h);
        for (int i = 0; i < 4; i++) {
            // Two points: cut away in the middle, whole at both sides. Grey lies under the colour, with the same outline.
            assertEquals(0, banners.getRGB(w * i + w / 2, h - 1) >>> 24);
            assertEquals(255, banners.getRGB(w * i, h - 1) >>> 24);
            assertEquals(255, banners.getRGB(w * i + w - 1, h - 1) >>> 24);
            for (int y = 0; y < h; y++)
                for (int x = w * i; x < w * i + w; x++)
                    assertEquals(banners.getRGB(x, y) >>> 24 > 0, banners.getRGB(x, y + h) >>> 24 > 0);
        }
        texture("orders/tag", 21, 14);
        texture("orders/seal", 12, 13);
        texture("orders/icons", 96, 24);
        assertEquals(-1, MountHudLayout.order(0, 0));
        assertEquals(-1, MountHudLayout.order(-39, 0));
        assertTrue(MountHudLayout.page(0, 0) && MountHudLayout.page(-39, 40) && !MountHudLayout.page(0, 90) && !MountHudLayout.page(60, 0));
        for (int i = 0; i < 4; i++) {
            // Every banner answers over all of it, raised or not, and nothing beside, above or below does.
            for (int x : new int[]{1, w - 1}) for (int y : new int[]{-10, 1, h - 1}) assertEquals(i, MountHudLayout.order(HydeOrderWheel.X[i] + x, HydeOrderWheel.TOP + y));
            assertEquals(-1, MountHudLayout.order(HydeOrderWheel.X[i] + 20, HydeOrderWheel.TOP - 30));
            assertEquals(-1, MountHudLayout.order(HydeOrderWheel.X[i] + 20, HomeSlip.TOP));
        }
        assertEquals(-1, MountHudLayout.order(400, 0));
        assertEquals(-1, MountHudLayout.order(-400, 0));
        assertFalse(Order.GUARD.available(Friendship.TOLERANT));
        assertTrue(Order.GUARD.available(Friendship.FRIENDS));
        assertTrue(Order.FOLLOW.available(Friendship.UNEASY));
    }

    private static BufferedImage texture(String key, int width, int height) throws IOException {
        var url = MountHudTest.class.getResource("/assets/merlins_inferno/textures/gui/mount_hud/" + key + ".png");
        assertNotNull(url, key);
        var image = ImageIO.read(url);
        assertEquals(width, image.getWidth(), key);
        assertEquals(height, image.getHeight(), key);
        if (!key.startsWith("ribbon/") && !key.startsWith("banner/") && !key.startsWith("orders/")) assertEquals(0, image.getRGB(width - 1, 0) >>> 24, key);
        assertTrue(image.getColorModel().hasAlpha(), key);
        return image;
    }

    @Test void everyCoatHasItsClothAndSymbol() throws IOException {
        for (var coat : HydePhenotype.values()) {
            texture("banner/small/hyde/" + coat.id(), 27, 42);
            cloth("hyde/" + coat.id());
        }
        for (var coat : KrandalVariant.values()) cloth("krandal/" + coat.id());
        for (var dye : KrandalDye.of(KrandalDye.Part.HIDE)) cloth("krandal/" + dye.id());
        // A wyvern's is dyed as it is needed; those from before the regions kept theirs.
        for (var dye : dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye.values()) if (dye.old != null) {
            texture("banner/small/" + dye.old, 54, 42);
            cloth(dye.old);
        }
        for (String beast : new String[]{"hyde", "krandal", "courser", "solstice", "tempest", "boreal", "verdant"}) {
            var symbol = texture("symbol/" + beast, 256, 256);
            // At 59px, from x 9, it keeps inside the banner's ruled line.
            for (int y = 0; y < 256; y++)
                for (int x = 0; x < 256; x++)
                    if (symbol.getRGB(x, y) >>> 24 > 8) {
                        double at = 9 + (x + .5) * 59 / 256 - 11;
                        assertTrue(at > 4 && at < MountHud.BANNER_W - 4, beast + " " + x);
                    }
            assertNotNull(MountHudTest.class.getResource("/assets/merlins_inferno/textures/gui/mount_hud/symbol/" + beast + ".png.mcmeta"));
        }
        for (String icon : new String[]{"charge/hyde", "charge/krandal", "charge/courser", "charge/solstice", "fire/solstice", "charge/tempest", "fire/tempest", "fire/boreal", "charge/verdant", "fire/verdant", "dismount", "reins", "pin"}) {
            texture("symbol/" + icon, 224, 224);
            assertNotNull(MountHudTest.class.getResource("/assets/merlins_inferno/textures/gui/mount_hud/symbol/" + icon + ".png.mcmeta"));
        }
        for (var species : WyvernSpecies.values()) {
            texture("symbol/flying/" + species.id(), 80, 80);
            if (!species.flight.swings()) continue;
            var swing = texture("symbol/flying/" + species.id() + "_swing", SpeedGauge.SWINGS * 80, 80);
            // the further back its wings are, the narrower it is, and none runs into the next
            int wide = 81;
            for (int i = 0; i < SpeedGauge.SWINGS; i++) {
                int from = 80, to = 0;
                for (int y = 0; y < 80; y++) for (int x = 0; x < 80; x++) if (swing.getRGB(i * 80 + x, y) >>> 24 > 60) {
                    assertTrue(x > 0 && x < 79, species + " " + i);
                    from = Math.min(from, y);
                    to = Math.max(to, y);
                }
                assertTrue(to > from && to - from <= wide, species + " " + i);
                wide = to - from;
            }
        }
        assertEquals(0, SpeedGauge.frame(-.1F));
        assertEquals(SpeedGauge.SWINGS - 1, SpeedGauge.frame(1.05F));
        for (var beast : GroundPace.Beast.values()) {
            var sheet = texture("symbol/running/" + beast.name().toLowerCase(java.util.Locale.ROOT), GroundPace.FRAMES * GroundPace.FRAME_W * 4, beast.rows() * GroundPace.FRAME_H * 4);
            // a creature in every frame of every row
            for (int i = 0; i < GroundPace.FRAMES * beast.rows(); i++) {
                int x = (i % GroundPace.FRAMES * GroundPace.FRAME_W + GroundPace.MIDDLE) * 4, y = i / GroundPace.FRAMES * GroundPace.FRAME_H * 4, seen = 0;
                for (int j = 0; j < GroundPace.FRAME_H * 4; j++) seen += sheet.getRGB(x, y + j) >>> 24;
                assertTrue(seen > 1000, beast + " " + i);
            }
        }
        texture("compass/socket", 86, 8);
        texture("compass/health", 80, 4);
        texture("compass/stamina", 80, 4);
        texture("pack/slip", 176, 68);
        texture("ribbon/jump", 16, 16);
    }

    /** A banner cut to a point, and a ribbon sheet whose two states have the same outline. */
    private static void cloth(String coat) throws IOException {
        var banner = ImageIO.read(MountHudTest.class.getResource("/assets/merlins_inferno/textures/gui/mount_hud/banner/" + coat + ".png"));
        assertEquals(MountHud.BANNER_W, banner.getWidth(), coat);
        assertEquals(MountHud.BANNER_H, banner.getHeight(), coat);
        assertEquals(0, banner.getRGB(0, MountHud.BANNER_H - 1) >>> 24);
        assertEquals(255, banner.getRGB(MountHud.BANNER_W / 2, MountHud.BANNER_H - 1) >>> 24);
        int h = MountHud.RIBBON_H;
        var ribbon = texture("ribbon/" + coat, MountHud.RIBBON_W, 2 * h);
        for (int y = 0; y < h; y++)
            for (int x = 0; x < MountHud.RIBBON_W; x++)
                assertEquals(ribbon.getRGB(x, y) >>> 24, ribbon.getRGB(x, y + h) >>> 24, coat);
    }

    @Test void ribbonsSlideOutAndKeepApart() {
        assertEquals(0, MountHud.out(0));
        assertEquals(MountHud.RIBBON_W, MountHud.out(1));
        for (int i = 1; i <= 100; i++) assertTrue(MountHud.out(i / 100F) >= MountHud.out((i - 1) / 100F));
        assertTrue(MountHud.RIBBON_X + MountHud.RIBBON_W + 1 <= MountHudLayout.WIDTH);
        // Before it comes out, the whole of it lies under the page.
        assertTrue(MountHud.RIBBON_X - MountHud.RIBBON_W >= 4 && MountHud.RIBBON_X + MountHud.RIBBON_UNDER <= 4 + MountHud.PAGE_W);
        // Three rows, a pixel apart, all within the page's height.
        assertTrue(MountHud.RIBBON_STEP > MountHud.RIBBON_H);
        assertTrue(MountHud.RIBBON_Y > 4 && MountHud.RIBBON_Y + 2 * MountHud.RIBBON_STEP + MountHud.RIBBON_H <= 4 + MountHud.PAGE_H);
    }

    /** On the ground too: a body clear of the number at any speed, and the notches in order. */
    @Test void theGroundsLineHoldsBothBeasts() {
        var hyde = GroundPace.hyde(24, dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState.SPRINT, 24);
        var krandal = GroundPace.krandal(30, dev.zsskayr.merlins_inferno.entity.krandal.KrandalLocomotion.Medium.SURFACE, false, false, 1);
        var courser = GroundPace.courser(30, dev.zsskayr.merlins_inferno.entity.courser.CourserTuning.BASE, false, false, true);
        for (var pace : new GroundPace[]{hyde, krandal, courser})
            for (int i = 1; i < pace.notches().length; i++) assertTrue(pace.at(pace.notches()[i - 1], 5) + 2 < pace.at(pace.notches()[i], 5));
        for (int push : new int[]{0, SpeedGauge.DIGIT, 2 * SpeedGauge.DIGIT}) assertTrue(hyde.at(400, push) + 12 < SpeedGauge.METRES - push - 12);
        // its tail stays on the slip, and the lower line too
        assertTrue(hyde.at(0, 0) - 18 > SpeedGauge.X);
        assertTrue(SpeedGauge.Y + SpeedGauge.LINE_Y + GroundPace.LOW + 3 < SpeedGauge.Y + dev.zsskayr.merlins_inferno.client.paper.PaperPiece.MOUNT_SLIP.height);
    }

    /** The speed's line, made from what each kind can do: its notches in order and apart for the slowest and the fastest of them, its mark clear of the number and of the page, and all of it hidden at first. */
    @Test void theSpeedsLineHoldsEveryWyvern() {
        var solstice = dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies.SOLSTICE;
        // half as fast again, and slow
        for (double fast : new double[]{1, 1.5, .55}) theSpeedsLineHolds(kind(solstice, fast));
    }
    private static dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies kind(dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies k, double fast) {
        return new dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies(k.glide() * fast, k.cruise() * fast, k.sprint() * fast, k.bolt() * fast, k.dive() * fast,
                k.barrier() * fast, k.stall(), k.gravity(), k.pull(), k.stamina(), k.halfSpan(), k.dragOpen(), k.dragTucked(), k.plunge());
    }
    private static void theSpeedsLineHolds(dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies k) {
        var slip = dev.zsskayr.merlins_inferno.client.paper.PaperPiece.MOUNT_SLIP;
        for (double speed : new double[]{1, 1.2, 1.4}) {
            var one = k.of(speed, 1, 1);
            float[] notches = SpeedGauge.notches(one);
            for (int i = 1; i < 3; i++) assertTrue(SpeedGauge.at(notches[i - 1], one, 2 * SpeedGauge.DIGIT) + 2 < SpeedGauge.at(notches[i], one, 2 * SpeedGauge.DIGIT), speed + " " + i);
        }
        assertTrue(k.bolt() < SpeedGauge.top(k));
        assertTrue(SpeedGauge.at(k.sprint(), k, 0) < SpeedGauge.LINE_X + SpeedGauge.LINE_W * .75F, "driven it is well short of the end");
        assertEquals(SpeedGauge.LINE_X + SpeedGauge.LINE_W, SpeedGauge.at(400, k, 0));
        // the mark leaves an eighth of its square bare on each side
        for (int push : new int[]{0, SpeedGauge.DIGIT, 2 * SpeedGauge.DIGIT}) { // with a hundred metres a second, too
            float number = SpeedGauge.METRES - push - 12;
            assertTrue(SpeedGauge.at(k.bolt(), k, push) + SpeedGauge.MARK * 3 / 8F < number);
            assertTrue(SpeedGauge.LINE_X + SpeedGauge.LINE_W - push + SpeedGauge.NOSE + 2 <= number);
        }
        int page = 4 + MountHud.PAGE_H, line = SpeedGauge.Y + SpeedGauge.LINE_Y;
        assertTrue(SpeedGauge.Y + slip.height - SpeedGauge.SHOWN <= page, "hidden");
        assertTrue(line - SpeedGauge.MARK * 3 / 8F > page && line + SpeedGauge.MARK * 3 / 8F < SpeedGauge.Y + slip.height, "between the page and the slip's edge");
        assertTrue(SpeedGauge.Y + slip.height <= MountHudLayout.HEIGHT);
        assertTrue(SpeedGauge.X + slip.width <= 4 + MountHud.PAGE_W);
    }

    @Test void bannerFallsALittleTooFarThenRests() {
        assertEquals(0, MountHud.fall(0), .0001);
        assertEquals(1, MountHud.fall(1), .0001);
        float most = 0;
        for (int i = 0; i <= 100; i++) most = Math.max(most, MountHud.fall(i / 100F));
        assertTrue(most > 1.01 && most < 1.06, "" + most);
    }

    @Test void scaledPanelStaysOnScreenAndClearOfHotbar() {
        var initial = MountHudLayout.place(1920, 1080, 3, 1, 0, 0, 94);
        assertEquals(18, initial.left());
        assertEquals(12, initial.top());
        for (var screen : new int[][]{{854, 480}, {1280, 720}, {1366, 768}, {1920, 1080}, {3840, 2160}}) {
            int w = screen[0], h = screen[1];
            for (int gui = 1; gui <= h / 240; gui++) {
                for (double scale : new double[]{.5, 1, 1.5, 3}) {
                    for (int offset : new int[]{-4000, 0, w / (2 * gui), 4000}) {
                        var layout = MountHudLayout.place(w, h, gui, scale, offset, offset, 122);
                        int right = layout.left() + layout.pixels() * MountHudLayout.WIDTH;
                        int bottom = layout.top() + layout.pixels() * MountHudLayout.HEIGHT;
                        assertTrue(layout.left() >= 0 && layout.top() >= 0 && right <= w && bottom <= h);
                        assertTrue(right <= w / 2 - 122 * gui || layout.left() >= w / 2 + 122 * gui
                                || bottom <= h - 58 * gui);
                    }
                }
            }
        }
    }
}
