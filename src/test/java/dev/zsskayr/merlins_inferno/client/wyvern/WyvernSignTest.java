package dev.zsskayr.merlins_inferno.client.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.manners.Sign;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Locale;
import java.util.Objects;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

class WyvernSignTest {
    private static WyvernModel model(WyvernSpecies kind) throws Exception {
        try (var in = new InputStreamReader(Objects.requireNonNull(WyvernSignTest.class.getResourceAsStream("/assets/merlins_inferno/wyvern/" + kind.id() + "_male.json")), StandardCharsets.UTF_8)) {
            return new WyvernModel(in);
        }
    }
    private static double yaw(double[] f) { return Math.atan2(-f[0], -f[2]); }
    private static double pitch(double[] f) { return Math.asin(Vec.clamp(f[1], -1, 1)); }

    /** Told to look somewhere, that is where the muzzle ends up: to a side, up, down, and back at its rider. */
    @ParameterizedTest @EnumSource(WyvernSpecies.class)
    void theHeadGoesWhereItPoints(WyvernSpecies kind) throws Exception {
        WyvernModel m = model(kind);
        double worst = 0;
        for (String clip : new String[]{"idle", "walk"}) for (double[] to : new double[][]{{0, 0}, {1.5, 0}, {-1.5, .3}, {.7, .8}, {-.7, -.9}, {2.45, .12}, {-2.45, .12}}) {
            double[][] L = m.clip(clip, .3).clone();
            WyvernAnimator.point(m, L, to[0], to[1], 1, 0, 0);
            double[] f = m.blown(L);
            double off = Math.hypot(Vec.wrap(yaw(f) - to[0]) * Math.cos(to[1]), pitch(f) - to[1]);
            worst = Math.max(worst, off);
        }
        System.out.printf(Locale.ROOT, "%s looks within %.1f degrees of what it means%n", kind, Math.toDegrees(worst));
        assertTrue(worst < .1, kind + " " + worst);
    }
    /** Nothing but its neck and its head moves with a sign, and at the end it is as it was. */
    @ParameterizedTest @EnumSource(WyvernSpecies.class)
    void onlyTheNeckSpeaks(WyvernSpecies kind) throws Exception {
        WyvernModel m = model(kind);
        double[][] still = m.clip("idle", .3);
        for (Sign sign : Sign.values()) for (double t : new double[]{0, .6, 1.2, sign.seconds}) {
            double[][] L = still.clone();
            Sign.Pose p = sign.at(t);
            WyvernAnimator.point(m, L, 1, .1 + p.pitch(), p.toward(), p.roll(), p.jaw());
            int moved = 0;
            for (int b = 0; b < L.length; b++) if (L[b] != still[b] && !java.util.Arrays.equals(L[b], still[b])) moved++;
            assertTrue(moved <= 7, sign + " moves " + moved);
            if (p.equals(Sign.NONE)) assertEquals(0, moved);
        }
    }
}
