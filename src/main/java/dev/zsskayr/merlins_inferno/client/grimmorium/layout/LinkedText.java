package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntUnaryOperator;
import java.util.function.ToIntFunction;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Text with links written into it, {@code [the Flesh Golem](bestiary:flesh_golem)}: split into words, each knowing the
 * link it belongs to (or none), and broken into lines as plain text would be.
 */
public final class LinkedText {
    private static final Pattern LINK = Pattern.compile("\\[([^\\]]+)]\\(([^)\\s]+)\\)");

    private LinkedText() {}

    /** A word, and the link it is part of, or null. A null word is a line break. */
    public record Word(String text, String link) {}

    public static List<Word> parse(String text) {
        List<Word> out = new ArrayList<>();
        Matcher m = LINK.matcher(text);
        int at = 0;
        while (m.find()) {
            plain(text.substring(at, m.start()), out);
            for (String w : m.group(1).trim().split("\\s+")) if (!w.isEmpty()) out.add(new Word(w, m.group(2)));
            at = m.end();
        }
        plain(text.substring(at), out);
        return out;
    }

    private static void plain(String s, List<Word> out) {
        String[] paragraphs = s.split("\n", -1);
        for (int p = 0; p < paragraphs.length; p++) {
            if (p > 0) out.add(new Word(null, null));
            for (String w : paragraphs[p].trim().split("\\s+")) if (!w.isEmpty()) out.add(new Word(w, null));
        }
    }

    /** The text with its links taken out, as it reads. */
    public static String plainText(String text) { return LINK.matcher(text).replaceAll("$1"); }

    /** Punctuation after a link is written against it, with no space, and never starts a line. */
    public static boolean glued(String word) {
        return !word.isEmpty() && ",.;:!?)\u2019'".indexOf(word.charAt(0)) >= 0;
    }

    /**
     * The words in lines, each line as wide as {@code widthOf} its index allows. A word wider than a whole line stands
     * alone on it; punctuation stuck to a link (its closing comma) stays with it.
     */
    public static List<List<Word>> lines(List<Word> words, IntUnaryOperator widthOf, ToIntFunction<String> measure) {
        List<List<Word>> lines = new ArrayList<>();
        List<Word> line = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        for (Word w : words) {
            if (w.text() == null) {
                lines.add(line);
                line = new ArrayList<>();
                text.setLength(0);
                continue;
            }
            String tried = text.isEmpty() ? w.text() : text + (glued(w.text()) ? "" : " ") + w.text();
            if (!line.isEmpty() && !glued(w.text()) && measure.applyAsInt(tried) > widthOf.applyAsInt(lines.size())) {
                lines.add(line);
                line = new ArrayList<>();
                text.setLength(0);
                tried = w.text();
            }
            line.add(w);
            text.setLength(0);
            text.append(tried);
        }
        lines.add(line);
        return lines;
    }
}
