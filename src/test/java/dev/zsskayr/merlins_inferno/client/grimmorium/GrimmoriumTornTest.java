package dev.zsskayr.merlins_inferno.client.grimmorium;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.HashSet;
import java.util.Set;
import org.junit.jupiter.api.Test;

/** Torn Notes: how much each note brings back, and the fixed hands the lost words are left in. */
class GrimmoriumTornTest {
    @Test
    void notesBringBackAShareEachAndTheLastMakesItWhole() {
        for (int units = 1; units <= 12; units++) {
            int before = 0;
            for (int note = 1; note <= TornPage.NOTES; note++) {
                int back = TornPage.back(units, note);
                assertTrue(back >= before && back <= units, units + " blocks, note " + note);
                assertTrue(back > before || before == units, "each note brings something back while anything is lost");
                before = back;
            }
            assertEquals(units, before, "the last note makes the page whole");
            assertEquals(0, TornPage.back(units, 0));
        }
    }

    @Test
    void eachHandIsAFixedCipherOfTheLetters() {
        for (LostScript hand : LostScript.values()) {
            String alphabet = hand.write("abcdefghijklmnopqrstuvwxyz");
            Set<Integer> letters = new HashSet<>();
            alphabet.codePoints().forEach(letters::add);
            assertEquals(26, letters.size(), hand + " writes every letter its own way");
            assertEquals(alphabet, hand.write("ABCDEFGHIJKLMNOPQRSTUVWXYZ"), hand + " has no case");
            assertEquals(hand.write("e"), hand.write("é"), hand + " drops accents");
            assertEquals(hand.write("a") + ", 12.", hand.write("a, 12."), hand + " keeps stops and digits");
            assertNotEquals("a", hand.write("a"));
        }
        assertEquals(LostScript.GOTHIC, LostScript.of("infernal"));
        assertEquals(LostScript.HEBREW, LostScript.of("angelical"));
        assertEquals(LostScript.RUNIC, LostScript.of("mundane"));
        assertEquals(LostScript.RUNIC, LostScript.of(""));
    }
}
