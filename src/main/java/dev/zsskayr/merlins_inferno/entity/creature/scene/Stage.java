package dev.zsskayr.merlins_inferno.entity.creature.scene;

import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.Semaphore;
import java.util.function.BooleanSupplier;

/**
 * Plays a scene through, off the game's own thread and much faster than it will be seen. Each of the two does its part as if it were
 * alone, and waits for the clock or for the other wherever the part says so: they take turns, sixty times a second of the scene, and
 * never run at once.
 */
final class Stage {
    static final int HZ = 60, EACH = 3;
    /** Seconds that the longest of them may take, and those that go on after both are done. */
    static final int LONGEST = 100;
    private static final double AFTER = 1.8;

    final Land land;
    final Doer a, b;
    private final Part[] parts;
    private final List<Take.Cued> cues = new ArrayList<>();
    private boolean cut;
    /** How far it has got, in frames of {@link #HZ} to the second. */
    int now;

    Stage(Land land, Doer a, Doer b, Runnable first, Runnable second) {
        this.land = land;
        this.a = a;
        this.b = b;
        a.stage = b.stage = this;
        parts = new Part[]{new Part(first), new Part(second)};
        a.part = parts[0];
        b.part = parts[1];
    }

    /** Null when it did not come to an end in time. */
    Take play(boolean stays) {
        Take.Role[] roles = {new Take.Role(a.flip), new Take.Role(b.flip)};
        List<List<float[]>> kept = List.of(new ArrayList<>(), new ArrayList<>());
        int ends = -1;
        try {
            for (int n = 0; ends < 0 || n < ends + AFTER * HZ; n++) {
                if (n > LONGEST * HZ) return null;
                now = n;
                if (ends < 0 && parts[0].done && parts[1].done) ends = n;
                for (Part p : parts) p.turn();
                a.tick(1.0 / HZ, b);
                b.tick(1.0 / HZ, a);
                if (n % EACH != 0) continue;
                a.keep(roles[0], kept.get(0));
                b.keep(roles[1], kept.get(1));
            }
        } finally {
            cut = true;
            for (Part p : parts) p.go.release();
        }
        for (int i = 0; i < 2; i++) roles[i].done(kept.get(i));
        return new Take(land, roles, stays, List.copyOf(cues));
    }
    void cue(Cue what, int which, double seconds) { cues.add(new Take.Cued(what, which, now / EACH, Math.max(1, (int) Math.round(seconds * HZ / EACH)))); }

    private static final class Cut extends RuntimeException {
        Cut() { super(null, null, false, false); }
    }
    /** One of the two's part, on a thread of its own that only runs while the clock waits for it. */
    final class Part {
        private final Runnable does;
        private final Semaphore go = new Semaphore(0), back = new Semaphore(0);
        private Thread on;
        private volatile boolean done;
        private RuntimeException fault;
        private Part(Runnable does) { this.does = does; }

        private void turn() {
            if (done) return;
            if (on == null) on = Thread.ofVirtual().name("mount scene").start(this::run);
            else go.release();
            back.acquireUninterruptibly();
            if (fault != null) throw fault;
        }
        private void run() {
            try {
                does.run();
            } catch (Cut e) { // nobody waits for it any more
            } catch (RuntimeException e) {
                fault = e;
            } finally {
                done = true;
                back.release();
            }
        }
        /** To the next frame. */
        void pause() {
            back.release();
            go.acquireUninterruptibly();
            if (cut) throw new Cut();
        }
        void pause(double seconds) { for (long i = Math.round(seconds * HZ); i > 0; i--) pause(); }
        void until(BooleanSupplier is, double most) { for (int i = 0; i < most * HZ && !is.getAsBoolean(); i++) pause(); }
    }
}
