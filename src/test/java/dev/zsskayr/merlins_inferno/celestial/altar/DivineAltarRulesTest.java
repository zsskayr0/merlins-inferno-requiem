package dev.zsskayr.merlins_inferno.celestial.altar;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Optional;

import org.junit.jupiter.api.Test;

import dev.zsskayr.merlins_inferno.celestial.AngelOrigin;
import dev.zsskayr.merlins_inferno.celestial.altar.DivineAltarRules.Angel;
import dev.zsskayr.merlins_inferno.celestial.altar.DivineAltarRules.Outcome;
import dev.zsskayr.merlins_inferno.celestial.altar.DivineAltarRules.Refusal;
import dev.zsskayr.merlins_inferno.celestial.altar.DivineAltarSettings.Offering;

class DivineAltarRulesTest {
    private static final DivineAltarSettings S = DivineAltarSettings.DEFAULTS;

    private static Refusal check(Angel angel, boolean gevriel, boolean mikhael) {
        return DivineAltarRules.check(angel, gevriel, mikhael, false, 100, 0, true, true);
    }

    @Test
    void aHaloOnlyCallsAnAngelThePursuitAlreadyDefeated() {
        assertEquals(Refusal.NOT_YET_DEFEATED, check(Angel.GEVRIEL, false, false));
        assertEquals(Refusal.NONE, check(Angel.GEVRIEL, true, false));
        // the Unanswered needs the pursuit done, not just the Messenger fallen: the two Mikha'el never coexist
        assertEquals(Refusal.NOT_YET_DEFEATED, check(Angel.MIKHAEL, true, false));
        assertEquals(Refusal.NONE, check(Angel.MIKHAEL, true, true));
    }

    @Test
    void refusalsComeInOrderAndConsumeNothing() {
        assertEquals(Refusal.BUSY, DivineAltarRules.check(Angel.MIKHAEL, true, true, true, 100, 500, false, false));
        assertEquals(Refusal.COOLDOWN, DivineAltarRules.check(Angel.MIKHAEL, true, true, false, 100, 500, false, false));
        assertEquals(Refusal.NO_OFFERING, DivineAltarRules.check(Angel.MIKHAEL, true, true, false, 500, 500, false, false));
        assertEquals(Refusal.NO_ROOM, DivineAltarRules.check(Angel.MIKHAEL, true, true, false, 500, 500, true, false));
        assertEquals(Refusal.NONE, DivineAltarRules.check(Angel.MIKHAEL, true, true, false, 500, 500, true, true));
    }

    @Test
    void onlyAPlayersVictoryKeepsTheOffering() {
        assertEquals(Outcome.VICTORY, DivineAltarRules.outcome(true, true));
        assertEquals(Outcome.FAILURE, DivineAltarRules.outcome(true, false)); // died with no player's hand in it (void, lava)
        assertEquals(Outcome.FAILURE, DivineAltarRules.outcome(false, false)); // ascended, lost, abandoned
        assertFalse(DivineAltarRules.returnsOffering(Outcome.VICTORY));
        assertTrue(DivineAltarRules.returnsOffering(Outcome.FAILURE));
        assertEquals(24000, DivineAltarRules.cooldownAfter(Outcome.VICTORY, S));
        assertEquals(1200, DivineAltarRules.cooldownAfter(Outcome.FAILURE, S));
    }

    @Test
    void anEncounterFailsWhenAbandonedOrWhenEveryoneFell() {
        assertFalse(DivineAltarRules.abandoned(1000, 1000 + S.abandonTicks() - 1, S));
        assertTrue(DivineAltarRules.abandoned(1000, 1000 + S.abandonTicks(), S));
        assertTrue(DivineAltarRules.allFallen(2, 2));
        assertFalse(DivineAltarRules.allFallen(2, 1));
        assertFalse(DivineAltarRules.allFallen(0, 0)); // all offline: left to the abandonment clock
    }

    @Test
    void offeringsAreReadFromTheConfig() {
        assertEquals(Optional.of(Offering.NONE), Offering.parse(""));
        assertEquals(Optional.of(new Offering("minecraft:diamond", 1)), Offering.parse("minecraft:diamond"));
        assertEquals(Optional.of(new Offering("merlins_inferno:lyrium_refined", 4)), Offering.parse(" merlins_inferno:lyrium_refined*4 "));
        assertTrue(Offering.parse("diamond").isEmpty());
        assertTrue(Offering.parse("minecraft:diamond*0").isEmpty());
        assertTrue(Offering.parse("minecraft:diamond*x").isEmpty());
        assertTrue(S.gevrielOffering().isNone() && S.mikhaelOffering().isNone()); // still open: nothing asked by default
    }

    @Test
    void settingsStayUsable() {
        DivineAltarSettings odd = new DivineAltarSettings(null, null, -5, -5, 1, 0, 8, 0);
        assertEquals(9, odd.clearWidth());
        assertEquals(2, odd.clearHeight());
        assertEquals(8, odd.leashRadius());
        assertEquals(0, odd.defeatCooldownTicks());
        assertTrue(odd.offering(Angel.GEVRIEL).isNone());
    }

    @Test
    void altarAngelsAreNeverReadBackAsSuch() {
        assertEquals(AngelOrigin.ALTAR, AngelOrigin.byId("altar"));
        assertEquals(AngelOrigin.PERSECUTION, AngelOrigin.byId(""));
        assertEquals(AngelOrigin.PERSECUTION, AngelOrigin.byId("nonsense"));
    }

    private static String table(String path) throws IOException {
        return Files.readString(Path.of("src/main/resources/data/merlins_inferno/loot_table", path));
    }

    @Test
    void altarAngelsNeverDropProgressionItems() throws IOException {
        for (String angel : new String[] {"gevriel", "mikhael"}) {
            String loot = table("entities/" + angel + "_altar.json");
            for (String item : new String[] {"halo_of_the_messenger", "halo_of_the_unanswered", "broken_trumpet", "celestial_key_fragment"}) {
                assertFalse(loot.contains(item), angel + "_altar must not drop " + item);
            }
            assertTrue(table("chests/boss/" + angel + "_altar.json").contains("merlins_inferno:entities/" + angel + "_altar"));
        }
        String mikhael = table("entities/mikhael_altar.json");
        assertTrue(mikhael.contains("mark_of_the_prophet") && mikhael.contains("prophet_mark_altar"));
        assertFalse(mikhael.contains("prophet_mark_pursuit"));
        // the pursuit's own tables keep their progression drops
        String pursuit = table("entities/mikhael.json");
        assertTrue(pursuit.contains("broken_trumpet") && pursuit.contains("celestial_key_fragment") && pursuit.contains("halo_of_the_unanswered"));
    }
}
