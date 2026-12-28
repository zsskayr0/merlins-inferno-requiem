package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import com.google.gson.JsonParser;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye.Part;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.List;
import net.minecraft.util.RandomSource;
import org.junit.jupiter.api.Test;

/** The colours of a wyvern: how they are written, which of two genes shows, and what the wild gives. */
class WyvernCoatTest {
    private static final List<String> OLD = List.of("sand", "gold", "copper", "bone", "burnt_black", "maple", "amber", "scarlet", "chestnut", "umber");

    @Test void aCoatIsReadAsItWasWritten() {
        var random = RandomSource.create(4);
        for (WyvernSpecies species : WyvernSpecies.values()) for (int i = 0; i < 2000; i++) {
            WyvernCoat coat = WyvernWild.roll(species, random), again = WyvernCoat.read(coat.id());
            assertEquals(coat, again);
            assertEquals(coat.look(), again.look());
            assertSame(species, again.species);
            assertTrue(coat.id().length() <= 256 && net.minecraft.resources.ResourceLocation.isValidPath("wyvern_paint/" + coat.look()), coat.id());
            for (Part part : WyvernCoat.parts(species)) {
                assertTrue(coat.shown(part).fits(part) && coat.carried(part).fits(part));
                assertTrue(coat.shown(part).covers(coat.carried(part)), coat.id());
            }
        }
    }
    @Test void theDominantGeneShows() {
        var coat = WyvernCoat.read("solstice.gold-jet.ash.wine.bone.jet.ember_eyes");
        assertSame(WyvernDye.JET, coat.shown(Part.BODY));
        assertSame(WyvernDye.GOLD, coat.carried(Part.BODY));
        for (Part part : Part.values()) for (WyvernDye a : WyvernDye.of(part)) for (WyvernDye b : WyvernDye.of(part)) if (a.rare() && !b.rare()) assertFalse(a.covers(b));
        var gold = coat.with(Part.BODY, WyvernDye.GOLD);
        assertSame(WyvernDye.GOLD, gold.shown(Part.BODY));
        assertSame(WyvernDye.WINE, gold.shown(Part.MEMBRANE));
    }
    @Test void theOnesFromBeforeKeepTheirColours() {
        int[] neon = {0xFFAE19, 0xFF5A00, 0xFFBD24, 0xFFA418, 0xFFB029};
        for (int i = 0; i < 10; i++) {
            WyvernCoat coat = WyvernCoat.read(OLD.get(i));
            assertSame(i < 5 ? WyvernSpecies.SOLSTICE : WyvernSpecies.TEMPEST, coat.species);
            assertEquals(coat.species.id() + "/" + OLD.get(i), coat.old());
            assertEquals("coat.merlins_inferno." + coat.species.id() + "." + OLD.get(i), coat.translationKey());
            assertEquals(coat, WyvernCoat.read(coat.id()));
            if (i >= 5) for (int shift = 0; shift < 24; shift += 8) assertEquals(neon[i - 5] >> shift & 255, coat.neon() >> shift & 255, 1, coat.id());
        }
    }
    @Test void whatIsNoCoatIsRefused() {
        for (String bad : new String[]{"", "pink", "solstice", "solstice.jet", "solstice.jet.jet.jet.jet.jet.jet", "solstice.jet.ash.wine.bone.jet.ember_eyes.jet",
                "tempest.jet.ash.wine.bone.jet.ember_eyes", "solstice.jet-ash-jet.ash.wine.bone.jet.ember_eyes", "ember.jet.ash.wine.bone.jet.ember_eyes", "solstice.gold_eyes.ash.wine.bone.jet.ember_eyes"})
            assertNull(WyvernCoat.read(bad), bad);
        assertEquals("solstice/sand", WyvernCoat.byId("").old());
    }
    @Test void theWildIsAsApproved() {
        var random = RandomSource.create(11);
        for (WyvernSpecies species : WyvernSpecies.values()) {
            int n = 8000, rare = 0, yellow = 0, any = 0;
            for (int i = 0; i < n; i++) {
                WyvernCoat coat = WyvernWild.roll(species, random);
                if (List.of(WyvernDye.SAND, WyvernDye.TAWNY, WyvernDye.OCHRE, WyvernDye.GOLD).contains(coat.shown(Part.BODY))) yellow++;
                if (coat.shown(Part.BODY).rare()) rare++;
                if (WyvernCoat.parts(species).stream().anyMatch(p -> coat.shown(p).rare())) any++;
                for (Part part : WyvernCoat.parts(species)) assertNull(coat.shown(part).old);
            }
            assertEquals(.03, rare / (double) n, .012, species.id());
            assertEquals(.08, yellow / (double) n, .025, species.id());
            assertEquals(.157, any / (double) n, .035, species.id());
        }
    }
    @Test void everyColourHasItsName() throws Exception {
        for (String lang : new String[]{"en_us", "pt_br"}) try (var in = new InputStreamReader(getClass().getResourceAsStream("/assets/merlins_inferno/lang/" + lang + ".json"), StandardCharsets.UTF_8)) {
            var all = JsonParser.parseReader(in).getAsJsonObject();
            for (WyvernDye dye : WyvernDye.values()) assertTrue(all.has(dye.translationKey()), lang + " " + dye.translationKey());
        }
    }

    @Test void theYoungHasOneGeneOfEitherForEachPart() {
        var random = net.minecraft.util.RandomSource.create(21);
        int stray = 0, parts = 0;
        for (WyvernSpecies species : WyvernSpecies.values()) for (int i = 0; i < 400; i++) {
            WyvernCoat a = WyvernWild.roll(species, random), b = WyvernWild.roll(species, random), young = WyvernCoat.young(a, b, random);
            assertEquals(species, young.species);
            assertEquals(young, WyvernCoat.read(young.id()));
            for (var part : WyvernCoat.parts(species)) {
                var one = young.shown(part);
                var other = young.carried(part);
                boolean ab = (one == a.shown(part) || one == a.carried(part)) && (other == b.shown(part) || other == b.carried(part)),
                        ba = (one == b.shown(part) || one == b.carried(part)) && (other == a.shown(part) || other == a.carried(part));
                parts++;
                if (!ab && !ba) stray++;
            }
        }
        assertTrue(stray > 0 && stray < parts * .025, stray + " of " + parts);
    }
}
