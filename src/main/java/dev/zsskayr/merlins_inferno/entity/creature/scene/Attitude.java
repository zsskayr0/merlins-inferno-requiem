package dev.zsskayr.merlins_inferno.entity.creature.scene;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale;

/** How two that have never met take it: the scene, and which of them begins it, 0 being the one that was there before. */
record Attitude(Scene scene, int first) {
    /** From here on it lets nobody near its owner; below that it would rather hide; and from there on it has to know. */
    static final double FIERCE = 65, SHY = 35, CURIOUS = 60;

    static Attitude of(Temperament a, Temperament b, boolean grown) {
        return a == null || b == null ? new Attitude(Scene.GREET, 0) : of(new double[]{a.now(Scale.AGGRESSION), b.now(Scale.AGGRESSION)}, new double[]{a.now(Scale.COURAGE), b.now(Scale.COURAGE)},
                new double[]{a.now(Scale.CURIOSITY), b.now(Scale.CURIOSITY)}, grown);
    }
    /** {@code grown}: both are. With a young one nobody fights. */
    static Attitude of(double[] aggression, double[] courage, double[] curiosity, boolean grown) {
        boolean one = aggression[0] >= FIERCE, other = aggression[1] >= FIERCE;
        if (one && other && grown) return new Attitude(Scene.DISPUTE, 0);
        if (one || other) return new Attitude(Scene.GUARD, one ? 0 : 1);
        Attitude out = new Attitude(Scene.GREET, 0);
        double most = 0;
        for (int i = 0; i < 2; i++) {
            double shy = (SHY - courage[i]) / SHY, keen = (curiosity[i] - CURIOUS) / (100 - CURIOUS);
            if (Math.max(shy, keen) <= most) continue;
            most = Math.max(shy, keen);
            out = new Attitude(shy > keen ? Scene.HIDE : Scene.CIRCLE, i);
        }
        return out;
    }
}
