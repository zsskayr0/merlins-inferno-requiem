package dev.zsskayr.merlins_inferno.entity.creature;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCoat;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalCoat;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalWild;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernWild;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.function.Function;
import java.util.function.Supplier;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

class MelaninTest {
    private static final Melanin CARRIES = new Melanin(1, 0);

    @Test void bothGenesShowAndWhiteHidesBlack() {
        assertSame(Pigment.OWN, Melanin.NONE.shown());
        assertSame(Pigment.OWN, new Melanin(1, 1).shown());
        assertSame(Pigment.ALBINO, new Melanin(2, 1).shown());
        assertSame(Pigment.MELANISTIC, new Melanin(1, 2).shown());
        assertSame(Pigment.ALBINO, new Melanin(2, 2).shown());
    }
    @Test void itIsWrittenAfterTheCoat() {
        for (int white = 0; white < 3; white++) for (int black = 0; black < 3; black++) {
            Melanin one = new Melanin(white, black);
            assertEquals(one, Melanin.after("jet" + one.text()));
            assertEquals("jet", Melanin.before("jet" + one.text()));
        }
        assertEquals("", Melanin.NONE.text());
        assertEquals("+am", new Melanin(1, 1).text());
        for (String bad : new String[]{"jet+", "jet+b", "jet+ma", "jet+aaa", "jet+a+a", "+a m"}) assertNull(Melanin.after(bad), bad);
    }
    @Test void theWildIsAsApproved() {
        var random = RandomSource.create(5);
        int n = 2_000_000, carries = 0, white = 0, black = 0;
        for (int i = 0; i < n; i++) {
            Melanin one = Melanin.wild(random);
            if (one.white() == 1) carries++;
            if (one.shown() == Pigment.ALBINO) white++;
            if (one.shown() == Pigment.MELANISTIC) black++;
        }
        assertEquals(.058, carries / (double) n, .001);
        assertEquals(1111, n / (double) white, 90);
        assertEquals(1111, n / (double) black, 90);
    }
    @Test void oneInFourOfTwoThatCarryIt() {
        var random = RandomSource.create(6);
        int n = 40_000, white = 0, carries = 0;
        for (int i = 0; i < n; i++) {
            Melanin young = Melanin.young(CARRIES, CARRIES, random);
            if (young.shown() == Pigment.ALBINO) white++;
            if (young.white() == 1) carries++;
            assertEquals(Melanin.ALBINO, Melanin.young(Melanin.ALBINO, Melanin.ALBINO, random));
            assertEquals(CARRIES, Melanin.young(Melanin.ALBINO, Melanin.NONE, random));
        }
        assertEquals(.25, white / (double) n, .01);
        assertEquals(.5, carries / (double) n, .01);
    }

    /** Of every species: written and read, kept when a colour changes, passed on, and there in the wild. */
    @Test void everyCoatHasIt() {
        var random = RandomSource.create(7);
        int[] even = new int[HydePhenotype.values().length];
        Arrays.fill(even, 1);
        for (WyvernSpecies kind : WyvernSpecies.values())
            coat(() -> WyvernWild.roll(kind, random), WyvernCoat::with, WyvernCoat::read, WyvernCoat::id, WyvernCoat::look, c -> c.melanin, WyvernCoat::translationKey, (a, b) -> WyvernCoat.young(a, b, random));
        coat(() -> HydeCoat.wild(even, random), HydeCoat::with, HydeCoat::byId, HydeCoat::id, HydeCoat::look, c -> c.melanin, HydeCoat::translationKey, (a, b) -> HydeCoat.young(a, b, random));
        coat(() -> KrandalWild.roll(random), KrandalCoat::with, KrandalCoat::byId, KrandalCoat::id, KrandalCoat::look, c -> c.melanin, KrandalCoat::translationKey, (a, b) -> KrandalCoat.young(a, b, random));
        assertEquals("basalt+aa", HydeCoat.byId("basalt+aa").id());
        assertEquals(new Melanin(1, 0), HydeCoat.byId("umber-dun.01.2.1.-35+a").with(HydePhenotype.SLATE).with(20).melanin);
        assertEquals("blight+mm", KrandalCoat.byId("blight+mm").id());
        assertEquals("basalt", HydeCoat.byId("basalt+x").id());
        assertNull(WyvernCoat.read("sand+x"));
    }
    private interface With<C> { C with(C coat, Melanin melanin); }
    private static <C> void coat(Supplier<C> wild, With<C> with, Function<String, C> read, Function<C, String> id, Function<C, String> look,
                                 Function<C, Melanin> has, Function<C, String> name, java.util.function.BinaryOperator<C> young) {
        int carry = 0, n = 6000;
        for (int i = 0; i < n; i++) {
            C own = wild.get(), plain = with.with(own, Melanin.NONE), white = with.with(own, new Melanin(2, 1)), black = with.with(own, Melanin.MELANISTIC);
            if (has.apply(own).white() == 1) carry++;
            assertFalse(id.apply(plain).contains("+"));
            for (C one : java.util.List.of(own, white, black)) {
                assertEquals(one, read.apply(id.apply(one)));
                assertEquals(has.apply(one), has.apply(read.apply(id.apply(one))));
                assertTrue(id.apply(one).length() <= 256 && net.minecraft.resources.ResourceLocation.isValidPath(look.apply(one)), look.apply(one));
            }
            assertEquals(look.apply(plain), look.apply(with.with(own, new Melanin(1, 1))), "one that only carries it looks as it would");
            assertEquals(look.apply(plain) + ".albino", look.apply(white));
            assertEquals(look.apply(plain) + ".melanistic", look.apply(black));
            assertEquals("pigment.merlins_inferno.albino", name.apply(white));
            assertEquals("pigment.merlins_inferno.melanistic", name.apply(black));
            assertEquals(1, has.apply(young.apply(black, plain)).black());
            assertEquals(2, has.apply(young.apply(white, white)).white());
        }
        assertEquals(.058, carry / (double) n, .015);
    }
    @Test void bothHaveTheirNames() throws Exception {
        for (String lang : new String[]{"en_us", "pt_br"}) try (var in = new InputStreamReader(getClass().getResourceAsStream("/assets/merlins_inferno/lang/" + lang + ".json"), StandardCharsets.UTF_8)) {
            var all = JsonParser.parseReader(in).getAsJsonObject();
            for (Pigment one : Pigment.values()) assertEquals(one != Pigment.OWN, all.has(one.translationKey()), lang + " " + one);
        }
    }
    /** Its storm is lit by its eyes. */
    @Test void anAlbinosEyesAreRed() {
        for (WyvernSpecies kind : WyvernSpecies.values()) {
            WyvernCoat coat = WyvernCoat.of(kind), white = coat.with(Melanin.ALBINO);
            int eyes = white.eyes(), neon = white.neon();
            assertTrue((eyes >> 16 & 255) > 2 * (eyes >> 8 & 255) && (neon >> 16 & 255) == 255 && (neon >> 8 & 255) < 60, kind + " " + Integer.toHexString(neon));
            assertEquals(coat.eyes(), coat.with(Melanin.MELANISTIC).eyes());
            assertEquals(coat.neon(), coat.with(CARRIES).neon());
        }
    }
}
