package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;
import java.util.function.ToIntFunction;

/**
 * Breaks text into lines by words, each line as wide as {@code widthOf} its index allows (the first lines beside the red
 * capital are narrower). A word wider than a whole line stands alone on it. A line break in the text starts a new line.
 */
public final class TextWrap {
    private TextWrap() {}

    public static List<String> wrap(String text, IntUnaryOperator widthOf, ToIntFunction<String> measure) {
        List<String> lines = new ArrayList<>();
        for (String paragraph : text.split("\n", -1)) {
            StringBuilder line = new StringBuilder();
            for (String word : paragraph.trim().split("\\s+")) {
                if (word.isEmpty()) continue;
                String tried = line.isEmpty() ? word : line + " " + word;
                if (line.isEmpty() || measure.applyAsInt(tried) <= widthOf.applyAsInt(lines.size())) {
                    line.setLength(0);
                    line.append(tried);
                } else {
                    lines.add(line.toString());
                    line.setLength(0);
                    line.append(word);
                }
            }
            lines.add(line.toString());
        }
        return lines;
    }
}
