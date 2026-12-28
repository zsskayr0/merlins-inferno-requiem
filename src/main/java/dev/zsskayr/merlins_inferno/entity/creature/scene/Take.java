package dev.zsskayr.merlins_inferno.entity.creature.scene;

import static dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import io.netty.buffer.Unpooled;
import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.BiConsumer;
import java.util.function.Function;
import java.util.zip.DataFormatException;
import java.util.zip.Deflater;
import java.util.zip.Inflater;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.Vec3;

/**
 * A scene that has been played through once and written down, a frame to a tick: where each of the two is, how it leans and steps, what it
 * is at and what it looks at. The server walks them along it and every client draws it, each the necks for itself, so all see the same.
 */
public final class Take {
    /** Numbers of a frame: where it is and how it faces, slopes, leans (six), how far each of four feet is from its place (three) and how much it is in the air, its tail, and the rest: up on its hind legs, and with its forepaws on the other one, among it. */
    public static final int X = 0, Y = 1, Z = 2, H = 3, PIT = 4, ROL = 5, BODY = 6, FEET = 12, WAG = 28, TAIL_UP = 29, LOOK = 30, HEAD = 31, DIR = 32, ROLL = 35, NOD = 36, TILT = 37, GAPE = 38, GOES = 39, QUICK = 40, REAR = 41, GRIP = 42, COUNT = 43;
    /** Up to here a number may bend between two frames; from here on it goes straight. */
    private static final int SMOOTH = LOOK;
    private static final double GRAIN = 2000;

    /** Something that came over whatever there was before it, and how far it had come with each frame. {@code time}: how far a move was through itself. */
    public static final class Strand<T> {
        public final T what;
        public final int from;
        private float[] share, time;
        private int size;
        private Strand(T what, int from, float[] share, float[] time) {
            this.what = what;
            this.from = from;
            this.share = share;
            this.time = time;
            size = share.length;
        }
        private Strand(T what, int from, boolean timed) {
            this(what, from, new float[16], timed ? new float[16] : null);
            size = 0;
        }
        private void add(double s, double t) {
            if (size == share.length) {
                share = Arrays.copyOf(share, size * 2);
                if (time != null) time = Arrays.copyOf(time, size * 2);
            }
            share[size] = (float) s;
            if (time != null) time[size] = (float) t;
            size++;
        }
        private void trim() {
            share = Arrays.copyOf(share, size);
            if (time != null) time = Arrays.copyOf(time, size);
        }
        private int to() { return from + size - 1; }
    }
    /** A part of its head and which side of it. */
    public record Bit(Aim.Part part, double side) {}
    /** What each of its forepaws is on, the right one first. */
    public record Hold(Aim right, Aim left) {}

    /** One of the two, all the way through. */
    public static final class Role {
        /** Whether all of it is seen in a mirror. */
        public final boolean flip;
        private float[][] numbers;
        private final List<Strand<String>> moves = new ArrayList<>(), faces = new ArrayList<>();
        private final List<Strand<Aim>> looks = new ArrayList<>(), heads = new ArrayList<>();
        private final List<Strand<Bit>> bits = new ArrayList<>();
        private final List<Strand<Hold>> holds = new ArrayList<>();
        private final Map<Object, Strand<?>> live = new IdentityHashMap<>();
        Role(boolean flip) { this.flip = flip; }

        void frame(List<float[]> all, double[] n) {
            float[] f = new float[COUNT];
            for (int i = 0; i < COUNT; i++) f[i] = (float) n[i];
            if (!all.isEmpty()) {
                float was = all.getLast()[H];
                f[H] = (float) (was + wrap(n[H] - was));
            }
            all.add(f);
        }
        <T> void strand(List<Strand<T>> in, Object key, T what, int frame, double share, double time, boolean timed) {
            @SuppressWarnings("unchecked") Strand<T> s = (Strand<T>) live.get(key);
            if (s == null) {
                in.add(s = new Strand<>(what, frame, timed));
                live.put(key, s);
            }
            s.add(share, time);
        }
        void done(List<float[]> all) {
            numbers = all.toArray(float[][]::new);
            live.clear();
            for (var list : List.of(moves, faces, looks, heads, bits, holds)) for (Strand<?> s : list) s.trim();
        }
        List<Strand<String>> moves() { return moves; }
        List<Strand<String>> faces() { return faces; }
        List<Strand<Aim>> looks() { return looks; }
        List<Strand<Aim>> heads() { return heads; }
        List<Strand<Bit>> bits() { return bits; }
        List<Strand<Hold>> holds() { return holds; }
    }

    /** One of the two at a moment. The lists go from what is under everything to what is over it, each with its share. */
    public static final class Moment {
        public final boolean flip;
        public final double[] n = new double[COUNT];
        public final List<Laid<String>> moves = new ArrayList<>(2), faces = new ArrayList<>(2);
        public final List<Laid<Aim>> looks = new ArrayList<>(2), heads = new ArrayList<>(2);
        public final List<Laid<Bit>> bits = new ArrayList<>(2);
        public final List<Laid<Hold>> holds = new ArrayList<>(1);
        public Moment(boolean flip) { this.flip = flip; }
        public double x() { return n[X]; }
        public double y() { return n[Y]; }
        public double z() { return n[Z]; }
        public double heading() { return n[H]; }
    }
    public record Laid<T>(T what, double share, double time) {}
    /** Something to be heard or felt of one of them, and from which frame on for how many: only the server knows of it. */
    record Cued(Cue what, int which, int from, int ticks) {}

    public final Land land;
    public final Role[] roles;
    public final int frames;
    /** Whether they stay as the last frame has them. */
    public final boolean stays;
    final List<Cued> cues;

    Take(Land land, Role[] roles, boolean stays, List<Cued> cues) {
        this.land = land;
        this.roles = roles;
        this.stays = stays;
        this.cues = cues;
        frames = roles[0].numbers.length;
    }

    /** One of the two so many frames in; before the first and after the last they are at what those have them at. */
    public Moment at(int which, double frame) {
        Role r = roles[which];
        double x = clamp(frame, 0, frames - 1), past = Math.max(0, frame - (frames - 1)) / 20;
        int i = Math.min(Math.max(0, frames - 2), (int) x), next = Math.min(frames - 1, i + 1);
        double u = x - i;
        Moment out = new Moment(r.flip);
        float[] a = r.numbers[Math.max(0, i - 1)], b = r.numbers[i], c = r.numbers[next], d = r.numbers[Math.min(frames - 1, i + 2)];
        for (int k = 0; k < COUNT; k++) out.n[k] = k >= SMOOTH ? b[k] + (c[k] - b[k]) * u
                : .5 * (2 * b[k] + (c[k] - a[k]) * u + (2 * a[k] - 5 * b[k] + 4 * c[k] - d[k]) * u * u + (3 * b[k] - a[k] - 3 * c[k] + d[k]) * u * u * u);
        // both that stay in the lava go on being lifted by it, and as one, for one may lie against the other
        if (land.lava && past > 0) out.n[Y] += .06 * smooth(Math.min(1, past / 4)) * Math.sin(past * 1.25);
        lay(r.moves, out.moves, i, next, u, past);
        lay(r.faces, out.faces, i, next, u, 0);
        lay(r.looks, out.looks, i, next, u, 0);
        lay(r.heads, out.heads, i, next, u, 0);
        lay(r.bits, out.bits, i, next, u, 0);
        lay(r.holds, out.holds, i, next, u, 0);
        return out;
    }
    private static <T> void lay(List<Strand<T>> from, List<Laid<T>> to, int i, int next, double u, double past) {
        for (Strand<T> s : from) {
            boolean now = s.from <= i && s.to() >= i, soon = s.from <= next && s.to() >= next;
            if (!now && !(soon && u > 0)) continue;
            int p = (now ? i : next) - s.from, q = (soon ? next : i) - s.from;
            // what is only there with the next frame comes in from nothing, and what is under it all is there whole
            double share = lerp(now ? s.share[p] : 0, s.share[q], u), time = s.time == null ? 0 : lerp(s.time[p], s.time[q], u) + past;
            to.add(new Laid<>(s.what, to.isEmpty() ? 1 : share, time));
        }
    }
    /** What one of them is at in a frame: the move that came last. */
    public String move(int which, int frame) {
        String out = "idle";
        int i = Math.clamp(frame, 0, frames - 1);
        for (Strand<String> s : roles[which].moves) if (s.from <= i) out = s.what;
        return out;
    }
    /** Blocks over the ground from which it stands on somebody, and is not only in a leap. */
    private static final double ON = 1;
    /** Where in the world one stands in a frame: its body turns about a point {@code ahead} of its middle, and is {@code wide} to either side of that. One that is on the other is up there. */
    public Vec3 feet(int which, int frame, double ahead, double wide) {
        double h = number(which, H, frame), x = number(which, X, frame) - Math.sin(h) * ahead, z = number(which, Z, frame) - Math.cos(h) * ahead;
        double on = number(which, Y, frame);
        if (land.lava) return new Vec3(land.x + x, land.y + on, land.z + z);
        double ground = land.stands(x, z, wide);
        return new Vec3(land.x + x, land.y + (on > ground + ON ? on : ground), land.z + z);
    }
    public double number(int which, int channel, int frame) { return roles[which].numbers[Math.clamp(frame, 0, frames - 1)][channel]; }

    // ---- as it is sent

    public byte[] packed() {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.buffer());
        try {
            land.write(buf);
            buf.writeVarInt(frames);
            buf.writeBoolean(stays);
            for (Role r : roles) {
                buf.writeBoolean(r.flip);
                for (int k = 0; k < COUNT; k++) {
                    int was = 0;
                    for (float[] f : r.numbers) was = step(buf, f[k], was);
                }
                strands(buf, r.moves, FriendlyByteBuf::writeUtf);
                strands(buf, r.faces, FriendlyByteBuf::writeUtf);
                strands(buf, r.looks, Take::write);
                strands(buf, r.heads, Take::write);
                strands(buf, r.bits, (b, bit) -> {
                    b.writeEnum(bit.part);
                    b.writeBoolean(bit.side < 0);
                });
                strands(buf, r.holds, (b, hold) -> {
                    write(b, hold.right);
                    write(b, hold.left);
                });
            }
            byte[] raw = new byte[buf.readableBytes()];
            buf.readBytes(raw);
            return deflate(raw);
        } finally {
            buf.release();
        }
    }
    public static Take unpacked(byte[] packed) {
        FriendlyByteBuf buf = new FriendlyByteBuf(Unpooled.wrappedBuffer(inflate(packed)));
        Land land = Land.read(buf);
        int frames = buf.readVarInt();
        if (frames < 1 || frames > Stage.LONGEST * 20 + 20) throw new IllegalArgumentException(frames + " frames");
        boolean stays = buf.readBoolean();
        Role[] roles = new Role[2];
        for (int i = 0; i < 2; i++) {
            Role r = roles[i] = new Role(buf.readBoolean());
            r.numbers = new float[frames][COUNT];
            for (int k = 0; k < COUNT; k++) {
                int was = 0;
                for (float[] f : r.numbers) f[k] = (float) ((was += read(buf)) / GRAIN);
            }
            strands(buf, r.moves, frames, true, FriendlyByteBuf::readUtf);
            strands(buf, r.faces, frames, false, FriendlyByteBuf::readUtf);
            strands(buf, r.looks, frames, false, Take::aim);
            strands(buf, r.heads, frames, false, Take::aim);
            strands(buf, r.bits, frames, false, b -> new Bit(b.readEnum(Aim.Part.class), b.readBoolean() ? -1 : 1));
            strands(buf, r.holds, frames, false, b -> new Hold(aim(b), aim(b)));
        }
        return new Take(land, roles, stays, List.of());
    }
    private static int step(FriendlyByteBuf buf, double v, int was) {
        int now = (int) Math.round(v * GRAIN), d = now - was;
        buf.writeVarInt(d << 1 ^ d >> 31);
        return now;
    }
    private static int read(FriendlyByteBuf buf) {
        int v = buf.readVarInt();
        return v >>> 1 ^ -(v & 1);
    }
    private static <T> void strands(FriendlyByteBuf buf, List<Strand<T>> all, BiConsumer<FriendlyByteBuf, T> write) {
        buf.writeVarInt(all.size());
        for (Strand<T> s : all) {
            write.accept(buf, s.what);
            buf.writeVarInt(s.from);
            buf.writeVarInt(s.size);
            int was = 0;
            for (int i = 0; i < s.size; i++) was = step(buf, s.share[i], was);
            was = 0;
            if (s.time != null) for (int i = 0; i < s.size; i++) was = step(buf, s.time[i], was);
        }
    }
    private static <T> void strands(FriendlyByteBuf buf, List<Strand<T>> to, int frames, boolean timed, Function<FriendlyByteBuf, T> read) {
        for (int n = buf.readVarInt(); n > 0; n--) {
            T what = read.apply(buf);
            int from = buf.readVarInt(), size = buf.readVarInt();
            if (from < 0 || size < 1 || size > frames - from) throw new IllegalArgumentException("Frames " + from + " and " + size + " more of " + frames);
            float[] share = new float[size], time = timed ? new float[size] : null;
            int was = 0;
            for (int i = 0; i < size; i++) share[i] = (float) ((was += read(buf)) / GRAIN);
            was = 0;
            if (timed) for (int i = 0; i < size; i++) time[i] = (float) ((was += read(buf)) / GRAIN);
            to.add(new Strand<>(what, from, share, time));
        }
    }
    private static void write(FriendlyByteBuf buf, Aim a) {
        buf.writeVarInt(a.of() + 1);
        buf.writeUtf(a.bone());
        buf.writeEnum(a.part());
        buf.writeBoolean(a.side() < 0);
        for (int i = 0; i < 3; i++) buf.writeFloat((float) a.off()[i]);
        for (int i = 0; i < 3; i++) buf.writeFloat((float) a.up()[i]);
    }
    private static Aim aim(FriendlyByteBuf buf) {
        return new Aim(Math.clamp(buf.readVarInt() - 1, -1, 1), buf.readUtf(), buf.readEnum(Aim.Part.class), buf.readBoolean() ? -1 : 1,
                Vec.of(buf.readFloat(), buf.readFloat(), buf.readFloat()), Vec.of(buf.readFloat(), buf.readFloat(), buf.readFloat()));
    }
    private static byte[] deflate(byte[] raw) {
        Deflater by = new Deflater(Deflater.BEST_SPEED + 4);
        try {
            by.setInput(raw);
            by.finish();
            ByteArrayOutputStream out = new ByteArrayOutputStream(raw.length / 4);
            byte[] some = new byte[8192];
            while (!by.finished()) out.write(some, 0, by.deflate(some));
            return out.toByteArray();
        } finally {
            by.end();
        }
    }
    /** Nothing that is sent for a scene is longer than this once it is unpacked, in bytes. */
    private static final int MOST = 4_000_000;
    private static byte[] inflate(byte[] packed) {
        Inflater by = new Inflater();
        try {
            by.setInput(packed);
            ByteArrayOutputStream out = new ByteArrayOutputStream(packed.length * 4);
            byte[] some = new byte[8192];
            while (!by.finished()) {
                int n = by.inflate(some);
                if (n == 0 && !by.finished() || out.size() > MOST) throw new IllegalArgumentException("A scene that does not unpack");
                out.write(some, 0, n);
            }
            return out.toByteArray();
        } catch (DataFormatException e) {
            throw new IllegalArgumentException(e);
        } finally {
            by.end();
        }
    }
}
