package dev.zsskayr.merlins_inferno.client.scene;

import dev.zsskayr.merlins_inferno.entity.creature.scene.*;

/** How much room each scene takes by itself. */
final class LavaRoom {
    public static void main(String... args) {
        for (String it : args) {
            Scene scene = Scene.valueOf(it.split(" ")[0]);
            String[] p = it.split(" ")[1].split("\\+");
            var cast = Pools.cast(DuetTrial.Who.of(p[0]).figure(), DuetTrial.Who.of(p[1]).figure(), 58, 10, 0, 1);
            for (int less = 0; less < 3; less++) {
            Take take = Pools.alone(scene, cast, less);
            double[] s = Pools.size(take, cast);
            System.out.printf("%-34s %.0f s, %.0f by %.0f m, %.1f m down, %.1f m up, lengths %.1f and %.1f m%n", it + " " + less, take.frames / 20.0, s[0], s[1], s[2], s[3], cast.a().length, cast.b().length);
            if (Boolean.getBoolean("track")) for (int f = 0; f < take.frames; f += 10) System.out.printf("%.1f: %.1f %.1f h%.2f | %.1f %.1f h%.2f%n", f / 20.0, take.number(0, 0, f), take.number(0, 2, f), take.number(0, 3, f), take.number(1, 0, f), take.number(1, 2, f), take.number(1, 3, f));
            }
        }
    }
}
