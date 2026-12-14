package dev.zsskayr.merlins_inferno.block.tomb;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.StringTag;
import net.minecraft.nbt.Tag;

/**
 * What is carved on a tomb's plaque. {@code ancient} text is stored in plain Latin letters and drawn with the Gloommire
 * rune font, one rune per letter, so it can be deciphered; common text is drawn as it is. Once a tomb has an epitaph
 * it is sealed: nothing in game changes it again.
 * <p>
 * NBT: {@code Epitaph: {Script: "ancient" | "common", Lines: ["...", "..."]}}.
 */
public record TombEpitaph(boolean ancient, List<String> lines) {
    public static final int MAX_LINES = 4;
    public static final int MAX_LINE_LENGTH = 32;

    public TombEpitaph {
        List<String> clean = new ArrayList<>();
        for (String line : lines) {
            if (clean.size() >= MAX_LINES) {
                break;
            }
            String l = line.strip();
            clean.add(l.length() > MAX_LINE_LENGTH ? l.substring(0, MAX_LINE_LENGTH) : l);
        }
        while (!clean.isEmpty() && clean.get(clean.size() - 1).isEmpty()) {
            clean.remove(clean.size() - 1);
        }
        lines = List.copyOf(clean);
    }

    public boolean isEmpty() {
        return this.lines.isEmpty();
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Script", this.ancient ? "ancient" : "common");
        ListTag list = new ListTag();
        this.lines.forEach(line -> list.add(StringTag.valueOf(line)));
        tag.put("Lines", list);
        return tag;
    }

    public static TombEpitaph load(CompoundTag tag) {
        List<String> lines = new ArrayList<>();
        ListTag list = tag.getList("Lines", Tag.TAG_STRING);
        for (int i = 0; i < list.size(); i++) {
            lines.add(list.getString(i));
        }
        return new TombEpitaph("ancient".equals(tag.getString("Script")), lines);
    }

    /**
     * Turns free text (a book page) into plaque lines: explicit line breaks are kept, long lines are wrapped at word
     * boundaries to {@code maxChars}, and anything past {@code maxLines} is dropped.
     */
    public static List<String> layout(String text, int maxLines, int maxChars) {
        List<String> out = new ArrayList<>();
        for (String para : text.split("\n")) {
            StringBuilder line = new StringBuilder();
            for (String word : para.strip().split("\\s+")) {
                if (word.isEmpty()) {
                    continue;
                }
                while (word.length() > maxChars) { // a single word longer than the plaque is cut
                    if (!line.isEmpty()) {
                        out.add(line.toString());
                        line.setLength(0);
                    }
                    out.add(word.substring(0, maxChars));
                    word = word.substring(maxChars);
                }
                if (!line.isEmpty() && line.length() + 1 + word.length() > maxChars) {
                    out.add(line.toString());
                    line.setLength(0);
                }
                if (!line.isEmpty()) {
                    line.append(' ');
                }
                line.append(word);
            }
            out.add(line.toString());
            if (out.size() >= maxLines) {
                break;
            }
        }
        return out.size() > maxLines ? out.subList(0, maxLines) : out;
    }
}
