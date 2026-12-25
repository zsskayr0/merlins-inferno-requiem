package dev.zsskayr.merlins_inferno.gametest;

import dev.zsskayr.merlins_inferno.entity.krandal.KrandalAge;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import net.minecraft.gametest.framework.GameTest;
import net.minecraft.gametest.framework.GameTestHelper;
import net.minecraft.nbt.CompoundTag;
import net.neoforged.neoforge.gametest.GameTestHolder;
import net.neoforged.neoforge.gametest.PrefixGameTestTemplate;

/** The body a client draws is that of the age it was told: it has to be the age the size is of, from the first tick. */
@GameTestHolder("merlins_inferno")
@PrefixGameTestTemplate(false)
public final class KrandalAgeGameTests {
    private static void told(GameTestHelper h, KrandalEntity krandal, String when) {
        double days = krandal.ageDays(), size = krandal.getScale(), of = KrandalAge.scale(Math.round(days * KrandalAge.DAY), krandal.female());
        h.assertTrue(Math.abs(krandal.toldDays() - days) <= .011, when + ": told " + krandal.toldDays() + " days, is " + days);
        h.assertTrue(Math.abs(size - of) < 1e-3, when + ": size " + size + ", at its age " + of);
    }

    @GameTest(template = "bench_empty")
    public static void clientsAreToldItsAgeWithItsSize(GameTestHelper h) {
        for (int i = 0; i < 20; i++) {
            KrandalEntity met = ModEntityTypes.KRANDAL.get().create(h.getLevel());
            h.assertTrue(met != null && !KrandalAge.tadpole(met.toldDays()), "met as a tadpole");
            told(h, met, "met");
            CompoundTag saved = met.saveWithoutId(new CompoundTag());
            for (double day : new double[]{0, 5, 40, 700}) {
                saved.putLong("KrandalLived", Math.round(day * KrandalAge.DAY));
                KrandalEntity back = ModEntityTypes.KRANDAL.get().create(h.getLevel());
                back.load(saved);
                h.assertTrue(Math.abs(back.ageDays() - day) < 1e-6, "read back at " + back.ageDays() + " days, saved at " + day);
                told(h, back, "read back at " + day + " days");
            }
        }
        h.succeed();
    }
}
