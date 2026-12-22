package dev.zsskayr.merlins_inferno.client.grimmorium;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import net.minecraft.resources.ResourceLocation;

/**
 * The hands a Torn Note's lost words are left in: runes for the mundane route, the Gothic alphabet for the infernal, Hebrew
 * for the angelical. The words are the entry's own, each Latin letter written as the letter of that alphabet nearest to it,
 * always the same one, so a patient reader can still make them out. Digits and stops stay as they are.
 */
public enum LostScript {
    RUNIC("lost_runic", new int[] {
            0x16A8, 0x16D2, 0x16B2, 0x16DE, 0x16D6, 0x16A0, 0x16B7, 0x16BA, 0x16C1, 0x16C3, 0x16B4, 0x16DA, 0x16D7,
            0x16BE, 0x16DF, 0x16C8, 0x16E9, 0x16B1, 0x16CA, 0x16CF, 0x16A2, 0x16A1, 0x16B9, 0x16C9, 0x16A4, 0x16CE}),
    GOTHIC("lost_gothic", new int[] {
            0x10330, 0x10331, 0x10348, 0x10333, 0x10334, 0x10346, 0x10332, 0x10337, 0x10339, 0x1033E, 0x1033A, 0x1033B, 0x1033C,
            0x1033D, 0x10349, 0x10340, 0x10335, 0x10342, 0x10343, 0x10344, 0x1033F, 0x10341, 0x10345, 0x10347, 0x10338, 0x10336}),
    HEBREW("lost_hebrew", new int[] {
            0x05D0, 0x05D1, 0x05DB, 0x05D3, 0x05D4, 0x05E3, 0x05D2, 0x05D7, 0x05D9, 0x05D8, 0x05E7, 0x05DC, 0x05DE,
            0x05E0, 0x05E2, 0x05E4, 0x05E5, 0x05E8, 0x05E1, 0x05EA, 0x05D5, 0x05DD, 0x05E9, 0x05DF, 0x05E6, 0x05D6});

    public final ResourceLocation font;
    /** The letter written for each of a to z. */
    private final int[] letters;

    LostScript(String font, int[] letters) {
        this.font = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, font);
        this.letters = letters;
    }

    /** The hand of an entry's route; an entry of no route is in runes. */
    public static LostScript of(String route) {
        return switch (route) {
            case "infernal" -> GOTHIC;
            case "angelical" -> HEBREW;
            default -> RUNIC;
        };
    }

    /** The text in this hand: letters swapped, accents dropped, everything else kept. */
    public String write(String text) {
        String plain = java.text.Normalizer.normalize(text, java.text.Normalizer.Form.NFD);
        StringBuilder out = new StringBuilder(plain.length());
        plain.codePoints().forEach(c -> {
            if (Character.getType(c) == Character.NON_SPACING_MARK) return;
            int lower = Character.toLowerCase(c);
            if (lower >= 'a' && lower <= 'z') out.appendCodePoint(letters[lower - 'a']);
            else out.appendCodePoint(c);
        });
        return out.toString();
    }
}
