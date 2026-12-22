package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalVariant;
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
        assertEquals(-1, MountHudLayout.order(0));
        assertEquals(-1, MountHudLayout.order(-29));
        for (int i = 0; i < 4; i++) {
            // Every banner answers over all its width, and past the outer edge.
            assertEquals(i, MountHudLayout.order(HydeOrderWheel.X[i] + 1));
            assertEquals(i, MountHudLayout.order(HydeOrderWheel.X[i] + w - 1));
        }
        assertEquals(1, MountHudLayout.order(400));
        assertEquals(3, MountHudLayout.order(-400));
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
        for (String beast : new String[]{"hyde", "krandal"}) {
            var symbol = texture("symbol/" + beast, 256, 256);
            // At 59px, from x 9, it keeps inside the banner's ruled line.
            for (int y = 0; y < 256; y++)
                for (int x = 0; x < 256; x++)
                    if (symbol.getRGB(x, y) >>> 24 > 8) {
                        double at = 9 + (x + .5) * 59 / 256 - 11;
                        assertTrue(at > 4 && at < MountHud.BANNER_W - 4, beast + " " + x);
                    }
            texture("symbol/charge/" + beast, 224, 224);
            for (String icon : new String[]{"symbol/", "symbol/charge/"})
                assertNotNull(MountHudTest.class.getResource("/assets/merlins_inferno/textures/gui/mount_hud/" + icon + beast + ".png.mcmeta"));
        }
        texture("compass/socket", 86, 8);
        texture("compass/health", 80, 4);
        texture("compass/stamina", 80, 4);
        texture("pack/slip", 176, 68);
        texture("ribbon/jump", 16, 16);
        texture("ribbon/dismount", 16, 16);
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
