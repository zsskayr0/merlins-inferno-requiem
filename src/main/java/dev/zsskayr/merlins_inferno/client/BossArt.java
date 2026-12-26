package dev.zsskayr.merlins_inferno.client;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.util.Mth;

/**
 * The life of each boss as a thing of the boss's own, on a canvas 330 wide with the bar from 45 to 285. Its texture holds the
 * live bar, the spent one under it, and a row of loose pieces, each about the middle of a cell of 24 by 40.
 */
enum BossArt {
    /** The chain of a debt: what is paid of it breaks off, and the last link glows. */
    ANDRAS(64) {
        @Override int parts() { return 20; }
        @Override void part(Pen pen, int i, boolean live, boolean last, float now) {
            if (live) pen.piece((last ? 2 : 0) + i % 2, X + i * 12 + 7 - i % 2, 44);
        }
        @Override void draw(Pen pen, float life, float now, State state) {
            int n = live(life);
            pen.spent(X + n * 12, WIDTH);
            for (int odd = 0; odd < 2; odd++) for (int i = odd; i < n; i += 2) part(pen, i, true, i == n - 1, now);
            if (n > 0) pen.glow(X + n * 12 - 5, 44, 14, 12, 0xff6e28, .55F + .15F * Mth.sin(now * 5));
        }
        @Override void fall(State state, int i) { state.drop(2 + i % 2, X + i * 12 + 7, 44); }
    },
    /** The rope of the Great Bell, cut where he falls into fury, and a bell for each toll. */
    ELIAS(66) {
        @Override void draw(Pen pen, float life, float now, State state) {
            int w = Math.round(LONG * life);
            pen.live(0, X + w, state.fury ? 0xff8a70 : 0xffffff);
            pen.spent(X + w, WIDTH);
            if (w > 0 && w < LONG) pen.glow(X + w, 43, 9, 12, state.fury ? 0xff5a32 : 0xffe08c, .7F);
            if (state.tolls >= 0) for (int i = 0; i < 7; i++) {
                int x = 165 + (i - 3) * 20;
                boolean rung = i < state.tolls;
                if (rung) pen.glow(x, 55, 10, 10, 0xffd678, i == state.tolls - 1 ? .55F + .2F * Mth.sin(now * 3) : .35F);
                pen.piece(rung ? 1 : 0, x, 55);
            }
        }
    },
    /** A branch in bloom that withers from its end. */
    OSTARA(64) {
        /** The leaves first, one every eleven, and then the seven roses, one every thirty-two. */
        @Override int parts() { return 29; }
        private int at(int i) { return i < 22 ? 8 + 11 * i : 16 + 32 * (i - 22); }
        private int height(int i) { return Math.round(44 + 2.2F * Mth.sin(at(i) * .07F) + Mth.sin(at(i) * .19F)); }
        @Override boolean live(int i, float life) { return at(i) < LONG * life; }
        @Override void part(Pen pen, int i, boolean live, boolean last, float now) {
            int leaf = (at(i) / 11) % 2 == 1 ? 0 : 1;
            if (i >= 22) { if (live) pen.piece(2, X + at(i), height(i)); }
            else if (live) pen.piece(leaf, X + at(i), height(i));
            else if ((at(i) / 11) % 3 == 0) pen.piece(3 + leaf, X + at(i), height(i));
        }
        @Override void draw(Pen pen, float life, float now, State state) {
            int w = Math.round(LONG * life);
            pen.live(0, X + w, 0xffffff);
            pen.spent(X + w, WIDTH);
            for (int i = 0; i < parts(); i++) part(pen, i, live(i, life), false, now);
        }
        @Override void fall(State state, int i) {
            if (i < 22) state.drop((at(i) / 11) % 2 == 1 ? 0 : 1, X + at(i), height(i));
            else for (int k = -2; k <= 2; k++) state.drop(5, X + at(i) + 3 * k, height(i) + (k & 1) * 3);
        }
    },
    /** The Dark Coven, its red running out; the pact is at the mark in its middle. */
    CAIN(66) {
        @Override void draw(Pen pen, float life, float now, State state) {
            int w = Math.round(LONG * life);
            if (life > .5F) pen.live(0, X, 0xffffff);
            else pen.spent(0, X);
            pen.live(X, X + w, 0xffffff);
            pen.spent(X + w, WIDTH);
            if (w > 0 && w < LONG) pen.glow(X + w, 47, 11, 13, 0xff4628, .6F + .12F * Mth.sin(now * 4));
            if (life <= .5F) pen.glow(42.5F, 47, 9, 9, 0xffa050, .45F + .25F * Mth.sin(now * 6));
        }
    },
    /** Her cord of teeth; past the violet bead the spell slips out of her hands. */
    CIRCE(66) {
        @Override int parts() { return 20; }
        private int x(int i) { return X + i * 12 + 6; }
        private int y(int i) { return 43 + Math.round(5 * Mth.sin((i * 12 + 6) / (float) LONG * Mth.PI)); }
        private int tooth(int i) { return i == 7 ? 3 : i % 2; }
        @Override void part(Pen pen, int i, boolean live, boolean last, float now) { pen.piece(live ? tooth(i) : i == 7 ? 4 : 2, x(i), y(i)); }
        @Override void draw(Pen pen, float life, float now, State state) {
            int n = live(life);
            pen.live(0, X + n * 12, 0xffffff);
            pen.spent(X + n * 12, WIDTH);
            if (n > 7) pen.glow(x(7), y(7) + 1, 9, 9, 0xb45cf0, .4F + .2F * Mth.sin(now * 2.5F));
            for (int i = 0; i < 20; i++) part(pen, i, i < n, false, now);
        }
        @Override void fall(State state, int i) { state.drop(tooth(i), x(i), y(i)); }
    },
    /** His message: it rolls up, and the seal in its middle breaks. */
    GEVRIEL(68) {
        @Override int parts() { return 2; }
        @Override boolean live(int i, float life) { return i == 0 ? life > 0 : life > .5F; }
        @Override void draw(Pen pen, float life, float now, State state) {
            int w = Math.round(LONG * life), wide = 7 + Math.round(7 * (1 - life));
            pen.spent(X + w, WIDTH);
            if (w > 3) pen.live(0, X + w, 0xffffff);
            pen.piece(0, X - 3, 47);
            pen.piece(wide - 6, X + w - 1 + wide / 2, 47);
        }
        @Override void fall(State state, int i) { if (i == 1) state.drop(9, X + 120, 47); }
    },
    /** A sword that faces the other way from Cain's, with the hilt of the Last Prophet's; his ways change at its marks. */
    MIKHAEL(66) {
        @Override void draw(Pen pen, float life, float now, State state) {
            int from = X + LONG - Math.round(LONG * life);
            pen.spent(0, from);
            pen.live(from, WIDTH, 0xffffff);
            if (life > 0 && life < 1) pen.glow(from, 47, 11, 15, 0xfff4c4, .75F + .12F * Mth.sin(now * 3));
        }
    };

    static final int WIDTH = 330, X = 45, LONG = 240, TOP = 30, TALL = 48, SHEET = 136;
    /** How much of the screen's height it takes. */
    final int height;

    BossArt(int height) { this.height = height; }

    /** Those of its parts that come off whole. */
    int parts() { return 0; }
    /** How many are left, of a bar all of like parts. */
    final int live(float life) { return Mth.clamp(Mth.ceil(parts() * life - .01F), 0, parts()); }
    boolean live(int i, float life) { return i < live(life); }
    void part(Pen pen, int i, boolean live, boolean last, float now) {}
    void fall(State state, int i) {}
    abstract void draw(Pen pen, float life, float now, State state);

    /** Where it is drawn. */
    interface Pen {
        /** A piece of the sheet: from u, v on, at x, y of the canvas. */
        void put(int u, int v, int w, int h, float x, float y, int rgb, float alpha);
        void glow(float x, float y, float rx, float ry, int rgb, float alpha);

        default void live(int from, int to, int rgb) { if (to > from) put(from, 0, to - from, TALL, from, TOP, rgb, 1); }
        default void spent(int from, int to) { if (to > from) put(from, TALL, to - from, TALL, from, TOP, 0xffffff, 1); }
        default void piece(int i, float x, float y) { put(24 * i, 2 * TALL, 24, 40, x - 12, y - 20, 0xffffff, 1); }
    }

    private record Loose(int piece, float x, float y, float aside, float since) {}
    /** What is remembered of a bar from one frame to the next. */
    static final class State {
        private static final float FALLS = .9F;
        /** The tolls of the Great Bell, or less than none with no bell. */
        int tolls = -1;
        boolean fury;
        private float before = -1, now;
        private final List<Loose> loose = new ArrayList<>();

        void drop(int piece, float x, float y) { loose.add(new Loose(piece, x, y, (loose.size() * 7 % 5 - 2) * 5, now)); }
        int falling() { return loose.size(); }
        /** With {@code moves} off nothing falls: it is just gone. */
        void draw(BossArt art, Pen pen, float life, float now, boolean moves) {
            this.now = now;
            loose.removeIf(l -> now - l.since > FALLS || now < l.since);
            if (moves && before > life) for (int i = 0; i < art.parts(); i++) if (art.live(i, before) && !art.live(i, life)) art.fall(this, i);
            before = life;
            art.draw(pen, life, now, this);
            for (Loose l : loose) {
                float t = now - l.since, left = 1 - t / FALLS;
                pen.put(24 * l.piece, 2 * TALL, 24, 40, l.x - 12 + l.aside * t, l.y - 20 - 10 * t + 60 * t * t, 0xffffff, Math.min(1, left * 2));
            }
        }
    }
}
