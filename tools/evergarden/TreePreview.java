import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.GiantTree;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;

/**
 * Side views of the Evergarden's monumental trees, three seeds per family, 4 px per block, with their block counts.
 *
 * <pre>
 * javac -d OUT src/main/java/dev/zsskayr/merlins_inferno/worldgen/evergarden/core/*.java tools/evergarden/TreePreview.java
 * java -Djava.awt.headless=true -cp OUT TreePreview OUT.png
 * </pre>
 */
public final class TreePreview {
    public static void main(String[] a) throws Exception {
        int cell = 80, scale = 4, rows = GiantTree.Kind.values().length, cols = 3, tall = 110;
        BufferedImage img = new BufferedImage(cols * cell * scale, rows * tall * scale, BufferedImage.TYPE_INT_RGB);
        for (int y = 0; y < img.getHeight(); y++) {
            for (int x = 0; x < img.getWidth(); x++) {
                img.setRGB(x, y, 0xbcd6ee);
            }
        }
        for (GiantTree.Kind kind : GiantTree.Kind.values()) {
            for (int c = 0; c < cols; c++) {
                GiantTree tree = new GiantTree(kind, 1000L + c * 77);
                int logs = 0, leaves = 0, top = 0, wide = 0;
                // nearest voxel along z wins, as seen from the south
                int[] depth = new int[cell * tall];
                java.util.Arrays.fill(depth, Integer.MIN_VALUE);
                int[] colour = new int[cell * tall];
                for (int i = 0; i < tree.positions.length; i++) {
                    int x = GiantTree.x(tree.positions[i]), y = GiantTree.y(tree.positions[i]), z = GiantTree.z(tree.positions[i]);
                    boolean leaf = tree.kinds[i] == GiantTree.LEAVES;
                    if (leaf) {
                        leaves++;
                    } else {
                        logs++;
                    }
                    top = Math.max(top, y);
                    wide = Math.max(wide, Math.max(Math.abs(x), Math.abs(z)));
                    int px = x + cell / 2, py = tall - 12 - y;
                    if (px < 0 || px >= cell || py < 0 || py >= tall) {
                        continue;
                    }
                    if (z > depth[py * cell + px]) {
                        depth[py * cell + px] = z;
                        int shade = Math.max(-40, Math.min(40, z * 2));
                        colour[py * cell + px] = leaf ? rgb(60 + shade / 2, 130 + shade, 55 + shade / 2) : rgb(105 + shade / 2, 78 + shade / 2, 50);
                    }
                }
                for (int py = 0; py < tall; py++) {
                    for (int px = 0; px < cell; px++) {
                        int rgb = py == tall - 12 ? 0x5a4a32 : colour[py * cell + px];
                        if (rgb == 0) {
                            continue;
                        }
                        for (int sy = 0; sy < scale; sy++) {
                            for (int sx = 0; sx < scale; sx++) {
                                img.setRGB((c * cell + px) * scale + sx, (kind.ordinal() * tall + py) * scale + sy, rgb);
                            }
                        }
                    }
                }
                System.out.printf("%-9s seed %d: height %d, reach %d (box %d), logs %d, leaves %d%n", kind, 1000 + c * 77, top, wide, kind.reach(), logs, leaves);
            }
        }
        ImageIO.write(img, "png", new File(a[0]));
    }

    private static int rgb(int r, int g, int b) {
        return Math.max(0, Math.min(255, r)) << 16 | Math.max(0, Math.min(255, g)) << 8 | Math.max(0, Math.min(255, b));
    }
}
