package dev.zsskayr.merlins_inferno.client;

import java.util.ArrayList;
import java.util.List;
import org.joml.Vector3f;

/**
 * The roots that hold a body, as boxes, in blocks from its feet: up out of the ground all round it, each once about it and then
 * gripping. Fitted to how wide and high the body is, and never the same for two of them.
 */
final class RootShape {
    /** Links in each root; the last three are green. */
    static final int LINKS = 12, GREEN = 9;
    private static final float UNIT = 1 / 16F;
    /** A box: its middle, its own three ways, its half sizes, the texture's column it is painted from, and which link it belongs to. */
    record Piece(Vector3f at, Vector3f right, Vector3f up, Vector3f ahead, float w, float h, float l, int skin, int link) {}
    interface Corner { void put(float x, float y, float z, float u, float v, float nx, float ny, float nz); }

    final List<Piece> pieces = new ArrayList<>();

    RootShape(float wide, float high, int seed) {
        double w = wide * 16 * 1.12, h = Math.min(high * 16, 27 + high * 4), half = w / 2;
        int roots = (int) Math.clamp(Math.round(5 + w / 6), 6, 16);
        double thick = Math.clamp(Math.sqrt(Math.max(w, h) / 24), .85, 2.2);
        double turn = hash(seed, 1) * 6.283;
        for (int k = 0; k < roots; k++) {
            double from = k * 2 * Math.PI / roots + turn, top = h * (.62 + .34 * hash(seed + k, 5)), about = (k % 3 == 0 ? -1 : 1) * (2 + 1.1 * hash(seed + k, 9));
            Vector3f[] way = new Vector3f[LINKS + 1];
            for (int i = 0; i <= LINKS; i++) {
                double t = i / (double) LINKS, a = from + t * about, c = Math.cos(a), s = Math.sin(a), out = 9 * thick * Math.pow(1 - Math.min(1, t * 2.4), 2);
                // round the corners of a square body, not through them
                double edge = 1 / Math.pow(Math.pow(Math.abs(c / (half + 1.8)), 4) + Math.pow(Math.abs(s / (half + 1.8)), 4), .25);
                way[i] = new Vector3f((float) (c * (edge + out)), (float) (i == 0 ? -1 : top * Math.pow(t, 1.15)), (float) (s * (edge + out)));
            }
            for (int i = 0; i < LINKS; i++) link(way[i], way[i + 1], (float) (thick * Math.max(1.1, 3 - 2.1 * i / LINKS)), i);
            for (int i = 5; i < LINKS; i += 3) if (hash(seed + k * 31 + i, 3) > .35) leaf(way[i], k * 50 + i * 20, (float) thick, i);
        }
    }
    private void link(Vector3f a, Vector3f b, float w, int i) {
        Vector3f ahead = new Vector3f(b).sub(a);
        float length = ahead.length();
        ahead.div(length);
        Vector3f right = new Vector3f(0, 1, 0).cross(ahead);
        if (right.lengthSquared() < 1e-4F) right.set(1, 0, 0);
        right.normalize();
        add(new Vector3f(a).add(b).div(2), right, new Vector3f(ahead).cross(right), ahead, w, w, length + w * .5F, i < GREEN ? 0 : 1, i);
    }
    private void leaf(Vector3f at, float degrees, float size, int i) {
        float a = (float) Math.toRadians(degrees), c = (float) Math.cos(a), s = (float) Math.sin(a);
        Vector3f ahead = new Vector3f(s * .94F, .34F, c * .94F).normalize(), right = new Vector3f(0, 1, 0).cross(ahead).normalize();
        add(new Vector3f(at).add(0, 1.4F * size, 0), right, new Vector3f(ahead).cross(right), ahead, 3.2F * size, .8F * size, 2.4F * size, 2, i);
    }
    private void add(Vector3f at, Vector3f right, Vector3f up, Vector3f ahead, float w, float h, float l, int skin, int link) {
        pieces.add(new Piece(at.mul(UNIT), right, up, ahead, w * UNIT / 2, h * UNIT / 2, l * UNIT / 2, skin, link));
    }

    /** Every face of it, four corners each, grown so far: 0 not at all, 1 whole. */
    void draw(float grown, Corner out) {
        int n = 0;
        for (Piece piece : pieces) {
            n++;
            float size = Math.clamp(grown * (LINKS + 1) - piece.link, 0, 1);
            if (size <= 0) continue;
            Vector3f r = new Vector3f(piece.right).mul(piece.w * size), u = new Vector3f(piece.up).mul(piece.h * size), f = new Vector3f(piece.ahead).mul(piece.l * size);
            face(piece, r, u, f, piece.w, piece.h, n, out);
            face(piece, new Vector3f(r).negate(), u, new Vector3f(f).negate(), piece.w, piece.h, n + 3, out);
            face(piece, f, u, new Vector3f(r).negate(), piece.l, piece.h, n + 5, out);
            face(piece, new Vector3f(f).negate(), u, r, piece.l, piece.h, n + 7, out);
            face(piece, r, new Vector3f(f).negate(), u, piece.w, piece.l, n + 9, out);
            face(piece, r, f, new Vector3f(u).negate(), piece.w, piece.l, n + 11, out);
        }
    }
    /** The face out along {@code o}, whose corners go round against the clock as seen from out there. */
    private static void face(Piece piece, Vector3f a, Vector3f b, Vector3f o, float wide, float high, int salt, Corner out) {
        float x0 = piece.skin == 0 ? 0 : piece.skin == 1 ? 16 : 24, room = piece.skin == 0 ? 16 : 8;
        float w = Math.min(room, Math.max(1, Math.round(wide * 32))), h = Math.min(16, Math.max(1, Math.round(high * 32)));
        float u0 = (x0 + (int) (hash(salt, 2) * (room - w + .99F))) / 32, v0 = (int) (hash(salt, 4) * (32 - h)) / 32F, u1 = u0 + w / 32, v1 = v0 + h / 32;
        Vector3f n = new Vector3f(o).normalize(), at = piece.at;
        out.put(at.x + o.x - a.x - b.x, at.y + o.y - a.y - b.y, at.z + o.z - a.z - b.z, u0, v1, n.x, n.y, n.z);
        out.put(at.x + o.x + a.x - b.x, at.y + o.y + a.y - b.y, at.z + o.z + a.z - b.z, u1, v1, n.x, n.y, n.z);
        out.put(at.x + o.x + a.x + b.x, at.y + o.y + a.y + b.y, at.z + o.z + a.z + b.z, u1, v0, n.x, n.y, n.z);
        out.put(at.x + o.x - a.x + b.x, at.y + o.y - a.y + b.y, at.z + o.z - a.z + b.z, u0, v0, n.x, n.y, n.z);
    }
    private static float hash(int a, int b) {
        int h = a * 374761393 ^ b * 668265263;
        h = (h ^ h >>> 13) * 1274126177;
        return ((h ^ h >>> 16) & 0xFFFF) / 65536F;
    }
}
