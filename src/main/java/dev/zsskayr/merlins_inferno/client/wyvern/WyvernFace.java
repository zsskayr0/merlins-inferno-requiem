package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.Entity;

/**
 * A wyvern's face on Xaero's radar, in its own colours. Xaero knows a face by what {@link #variant} answers, asked right
 * before it draws one it has not kept: the one sprite both of a kind's sexes have is painted over in time for that.
 */
public final class WyvernFace {
    /** {@code name} is what Xaero's definition calls it; two of the same look share a face. */
    public record Seen(String name, String look) {
        @Override public String toString() { return name; }
    }
    private static final Map<String, int[][]> MAPS = new HashMap<>();
    private static final Map<String, DynamicTexture> SPRITES = new HashMap<>();
    private static final Map<String, String> PAINTED = new HashMap<>();

    private WyvernFace() {}

    /** Named in assets/xaerominimap/entity/icon/definition/merlins_inferno/&lt;species&gt;_wyvern.json. */
    public static Object variant(ResourceLocation texture, EntityRenderer<?> renderer, Entity entity) {
        if (!(entity instanceof WyvernEntity wyvern)) return texture;
        WyvernCoat coat = wyvern.coat();
        String sex = wyvern.female() ? "female" : "male", face = coat.species.id() + "_" + sex, old = coat.pigment() == dev.zsskayr.merlins_inferno.entity.creature.Pigment.OWN ? coat.old() : null;
        if (old != null) return new Seen(sex + "_" + old.substring(old.indexOf('/') + 1), "");
        if (!coat.look().equals(PAINTED.put(face, coat.look()))) {
            int[][] map = MAPS.computeIfAbsent(face, WyvernFace::read);
            DynamicTexture sprite = SPRITES.computeIfAbsent(face, f -> {
                var made = new DynamicTexture(64, 64, true);
                Minecraft.getInstance().getTextureManager().register(sprite(f), made);
                return made;
            });
            try (var painted = WyvernPaint.image(paint(map, coat, wyvern.female()))) {
                sprite.getPixels().copyFrom(painted);
            }
            sprite.upload();
        }
        return new Seen(sex, coat.look());
    }
    private static ResourceLocation sprite(String face) { return ResourceLocation.fromNamespaceAndPath("xaerominimap", "entity/icon/sprite/merlins_inferno/" + face + ".png"); }
    private static int[][] read(String face) { return WyvernPaint.read(sprite(face)); }

    /** As a body's map, but the blue is a share of plain white; the colours a little livelier, to be told apart that small. */
    static int[][] paint(int[][] map, WyvernCoat coat, boolean female) {
        double[][] colours = WyvernPaint.colours(coat, female);
        int[][] out = new int[map.length][map[0].length];
        for (int y = 0; y < map.length; y++) for (int x = 0; x < map[y].length; x++) {
            int m = map[y][x];
            if (m >>> 24 == 0) continue;
            double[] c = colours[Math.min(5, (m >> 16 & 255) / 28)];
            double shade = (m >> 8 & 255) / 127.5, white = (m & 255) / 255.0, light = c[0] * .299 + c[1] * .587 + c[2] * .114;
            double[] o = new double[3];
            for (int i = 0; i < 3; i++) o[i] = Math.max(0, light + (c[i] - light) * 1.25) * (1 - white) * shade + white;
            out[y][x] = WyvernPaint.argb(o[0], o[1], o[2]);
        }
        return out;
    }
}
