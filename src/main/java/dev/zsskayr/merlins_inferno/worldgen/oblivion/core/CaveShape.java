package dev.zsskayr.merlins_inferno.worldgen.oblivion.core;

import dev.zsskayr.merlins_inferno.worldgen.evergarden.core.Noise;

/**
 * One piece of a cave network, seen from above: for a point of the (warped) plan it gives a floor, a ceiling and how deep
 * inside the piece the point lies. Pieces that meet at like heights run into each other, see {@link OblivionCaves}.
 */
public abstract class CaveShape {
    /** What a piece says about one point. */
    public static final class Hit {
        /** 0 at the wall, 1 in the middle. */
        public double in;
        public double floor, ceiling;
        /** The ceiling may come close to the surface, or break it. */
        public boolean mouth;
        /** No ceiling at all. */
        public boolean sky;
    }

    /** The walls wander by this share of the radius. */
    static final double RAGGED = 0.32, REACH = 1.0 + RAGGED;

    /** Bounds on the plan, the raggedness of the walls included. */
    double minX, maxX, minZ, maxZ;
    final Noise noise;
    final double salt;

    private CaveShape(Noise noise, double salt) {
        this.noise = noise;
        this.salt = salt;
    }

    /** False when the point is outside. */
    public abstract boolean at(double x, double z, Hit out);

    final void bounds(double x, double z, double r) {
        double edge = r * REACH + 2;
        minX = x - edge;
        maxX = x + edge;
        minZ = z - edge;
        maxZ = z + edge;
    }

    /** How deep inside, given the distance from the middle as a share of the mean radius; 0 or less is rock. */
    final double inside(double x, double z, double d, double wave, int octaves) {
        double ragged = 1.3 * noise.fbm(x / wave + salt, z / wave - salt, octaves);
        return 1.0 - d / (1.0 + RAGGED * Math.max(-1.0, Math.min(1.0, ragged)));
    }

    /** A chamber, or one lobe of a greater one. */
    public static final class Room extends CaveShape {
        public final double x, z, a, b, floor, height;
        final double cos, sin, sink, terrace, gorge, pillars, swell;

        Room(Noise noise, double salt, double x, double z, double a, double b, double turn, double floor, double height, double sink, double terrace,
                double gorge, double pillars) {
            super(noise, salt);
            this.x = x;
            this.z = z;
            this.a = a;
            this.b = b;
            this.cos = Math.cos(turn);
            this.sin = Math.sin(turn);
            this.floor = floor;
            this.height = height;
            this.sink = sink;
            this.terrace = terrace;
            this.gorge = gorge;
            this.pillars = pillars;
            this.swell = b < 22 ? 0 : Math.min(26.0, 0.24 * height);
            bounds(x, z, a);
        }

        public double radius() {
            return Math.sqrt(a * b);
        }

        /** Distance from the centre to the mean wall in a direction. */
        double reach(double dx, double dz) {
            return 1.0 / Math.hypot((dx * cos + dz * sin) / a, (dz * cos - dx * sin) / b);
        }

        @Override
        public boolean at(double px, double pz, Hit out) {
            double dx = px - x, dz = pz - z;
            double d = Math.hypot((dx * cos + dz * sin) / a, (dz * cos - dx * sin) / b);
            if (d >= REACH) {
                return false;
            }
            double s = inside(px, pz, d, Math.min(90.0, 0.8 * b), 3);
            if (s <= 0) {
                return false;
            }
            // a wall that stands up within a few blocks, then a vault that keeps rising toward the middle
            double k = Math.min(1.0, s * b / (0.3 * height + 4.0)), wall = Math.sqrt(1.0 - (1.0 - k) * (1.0 - k));
            double f = floor + Math.min(9.0, 0.16 * height) * (1.0 - k) * (1.0 - k) - sink * Noise.smoothstep(0.05, 0.75, s);
            if (terrace > 0) {
                f += terrace * Noise.smoothstep(0.02, 0.22, noise.fbm(px / 170.0 - salt, pz / 170.0 + salt, 2)) * Noise.smoothstep(0.12, 0.4, s);
            }
            if (gorge > 0) {
                double line = 1.0 - Math.abs(noise.fbm(px / 260.0 + salt * 3, pz / 260.0 + salt, 2));
                f -= gorge * Noise.smoothstep(0.86, 0.97, line) * Noise.smoothstep(0.15, 0.45, s);
            }
            out.in = s;
            out.floor = f;
            out.ceiling = floor + height * (0.58 * wall + 0.42 * Noise.smoothstep(0.0, 0.8, s));
            out.mouth = false;
            out.sky = false;
            return true;
        }
    }

    /** A gallery, throat or way in: a winding line whose width, height and floor change along it. */
    public static final class Passage extends CaveShape {
        public final double[] x, z, floor, height, radius;
        /** Points before this one may come near the surface or break it; 0 for an inner gallery. */
        public final int mouth;
        /** Points before this one have no roof at all, a ravine cut down from the ground; 0 for a way under rock. */
        public final int open;
        /** The ground over each point of a ravine: its sides lean back to it. Null without one. */
        final double[] ground;

        Passage(Noise noise, double salt, double[] x, double[] z, double[] floor, double[] height, double[] radius, int mouth) {
            this(noise, salt, x, z, floor, height, radius, mouth, 0, null);
        }

        /** A ravine as far as point {@code open}, and a way under rock from there on. */
        Passage(Noise noise, double salt, double[] x, double[] z, double[] floor, double[] height, double[] radius, int mouth, int open, double[] ground) {
            super(noise, salt);
            this.open = open;
            this.ground = ground;
            this.x = x;
            this.z = z;
            this.floor = floor;
            this.height = height;
            this.radius = radius;
            this.mouth = mouth;
            double x0 = Double.MAX_VALUE, z0 = Double.MAX_VALUE, x1 = -Double.MAX_VALUE, z1 = -Double.MAX_VALUE;
            for (int i = 0; i < x.length; i++) {
                bounds(x[i], z[i], radius[i]);
                x0 = Math.min(x0, minX);
                x1 = Math.max(x1, maxX);
                z0 = Math.min(z0, minZ);
                z1 = Math.max(z1, maxZ);
            }
            minX = x0;
            maxX = x1;
            minZ = z0;
            maxZ = z1;
        }

        @Override
        public boolean at(double px, double pz, Hit out) {
            double best = Double.MAX_VALUE, bestT = 0;
            int bestI = 0;
            for (int i = 0; i + 1 < x.length; i++) {
                double ex = x[i + 1] - x[i], ez = z[i + 1] - z[i], dx = px - x[i], dz = pz - z[i];
                double t = Math.max(0.0, Math.min(1.0, (dx * ex + dz * ez) / (ex * ex + ez * ez)));
                double d = Math.hypot(dx - t * ex, dz - t * ez) / Noise.lerp(radius[i], radius[i + 1], t);
                if (d < best) {
                    best = d;
                    bestT = t;
                    bestI = i;
                }
            }
            if (best >= REACH) {
                return false;
            }
            double s = inside(px, pz, best, 34.0, 2);
            if (s <= 0) {
                return false;
            }
            double f = Noise.lerp(floor[bestI], floor[bestI + 1], bestT), h = Noise.lerp(height[bestI], height[bestI + 1], bestT);
            double k = Math.min(1.0, s * 1.7);
            if (bestI + bestT < open) {
                // a gash: sheer below, its lips leaning back to the ground
                double lip = Math.max(0.0, Noise.lerp(ground[bestI], ground[bestI + 1], bestT) - f);
                out.in = s;
                out.floor = f + 0.8 * lip * (1.0 - k) * (1.0 - k) * (1.0 - k);
                out.ceiling = OblivionWorld.WORLD_TOP;
                out.mouth = true;
                out.sky = true;
                return true;
            }
            out.in = s;
            out.floor = f + 0.12 * h * (1.0 - k) * (1.0 - k);
            out.ceiling = f + h * Math.sqrt(1.0 - (1.0 - k) * (1.0 - k));
            out.mouth = bestI + bestT < mouth;
            out.sky = false;
            return true;
        }
    }

    /** A place where the roof of a chamber has fallen in, or a narrow pit: open from the floor to the sky. */
    public static final class Shaft extends CaveShape {
        public final double x, z, radius, floor;
        final double mound;

        Shaft(Noise noise, double salt, double x, double z, double radius, double floor, double mound) {
            super(noise, salt);
            this.x = x;
            this.z = z;
            this.radius = radius;
            this.floor = floor;
            this.mound = mound;
            bounds(x, z, radius);
        }

        @Override
        public boolean at(double px, double pz, Hit out) {
            double d = Math.hypot(px - x, pz - z) / radius;
            if (d >= REACH) {
                return false;
            }
            double s = inside(px, pz, d, Math.max(9.0, 0.9 * radius), 2);
            if (s <= 0) {
                return false;
            }
            out.in = s;
            out.floor = floor + mound * Noise.smoothstep(0.0, 0.9, s);
            out.ceiling = OblivionWorld.WORLD_TOP;
            out.mouth = true;
            out.sky = true;
            return true;
        }
    }
}
