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
    @Test void orderWheel() throws IOException {
        for (String art : new String[]{"wheel", "active"}) texture("orders/" + art, 224, 224);
        texture("orders/highlight", 224, 112);
        texture("orders/icons", 96, 24);
        assertEquals(-1, MountHudLayout.orderSector(10, 10, .5F));
        assertEquals(0, MountHudLayout.orderSector(0, -50, 1));
        assertEquals(1, MountHudLayout.orderSector(50, 0, 1));
        assertEquals(2, MountHudLayout.orderSector(0, 50, 1));
        assertEquals(3, MountHudLayout.orderSector(-50, 0, 1));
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
        if (!key.startsWith("bars/")) assertEquals(0, image.getRGB(width - 1, 0) >>> 24, key);
        assertTrue(image.getColorModel().hasAlpha(), key);
        return image;
    }

    @Test void allPortraitsFitTheBaseFrame() throws IOException {
        for (var coat : HydePhenotype.values()) {
            var face = texture("portrait/hyde/" + coat.id(), 64, 64);
            assertEquals(255, face.getRGB(32, 32) >>> 24);
            String folder = "compass/";
            var ring = texture(folder + "ring", 76, 76);
            assertEquals(0, ring.getRGB(38, 38) >>> 24);
            for (int y = 0; y < 64; y++) {
                for (int x = 0; x < 64; x++) {
                    if (Math.hypot(x - 31.5, y - 31.5) < 35) {
                        assertEquals(255, (face.getRGB(x, y) | ring.getRGB(x + 6, y + 6)) >>> 24);
                    }
                }
            }
        }
        texture("compass/panel", 208, 62);
        texture("compass/socket", 86, 8);
        for (String action : new String[]{"jump", "dismount"}) {
            var row = texture("compass/" + action + "_row", 142, 28);
            var fill = texture("compass/" + action + "_fill", action.equals("jump") ? 104 : 102, 4);
            if (action.equals("jump")) {
                for (int x = 0; x < fill.getWidth(); x++)
                    assertEquals(x % 18 < 14 ? 255 : 0, fill.getRGB(x, 2) >>> 24);
            }
            texture("compass/" + action + "_arc", 28, 840);
            for (int y = 0; y < 14; y++) {
                for (int x = 0; x < row.getWidth(); x++)
                    assertEquals(row.getRGB(x, y) >>> 24, row.getRGB(x, 27-y) >>> 24);
            }
        }
        for (String bar : new String[]{"health", "stamina"}) {
            texture("compass/" + bar, 80, 4);
        }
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
