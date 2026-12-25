package dev.zsskayr.merlins_inferno.client.wyvern;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * A place somebody wrote down, read back out of the words: bare coordinates, a line of {@code /locate}, what F3 and C copies, and
 * the waypoints that Xaero's Minimap and JourneyMap share in the chat. {@code name} and {@code dimension} are empty when the words
 * do not say; a dimension is as its writer spelled it, for {@link #in}.
 */
record WrittenPlace(String name, String dimension, int x, int z) {
    private static final int EDGE = 30_000_000;
    private static final String NUMBER = "(-?\\d{1,8})(?:\\.\\d+)?", BETWEEN = "[\\s,;/]+", END = "(?!\\.?\\d|\\w)";
    private static final Pattern THREE = Pattern.compile("(?<![\\w.~/-])" + NUMBER + BETWEEN + "(?:~-?\\d*|-?\\d{1,5})(?:\\.\\d+)?" + BETWEEN + NUMBER + END),
            TWO = Pattern.compile("[\\[(]?\\s*" + NUMBER + BETWEEN + NUMBER + "\\s*[\\])]?"),
            XAERO = Pattern.compile("xaero[-_]waypoint(_add)?:(.*)"),
            X = Pattern.compile("(?i)\\bx\\s*[:=]\\s*" + NUMBER), Z = Pattern.compile("(?i)\\bz\\s*[:=]\\s*" + NUMBER),
            NAME = Pattern.compile("(?i)\\bname\\s*:\\s*(?:\"([^\"]*)\"|'([^']*)'|([^,\\]]+))"), DIMENSION = Pattern.compile("(?i)\\bdim\\s*:\\s*[\"']?([\\w.:/-]+)"),
            INSIDE = Pattern.compile("execute in (\\S+) run"), THING = Pattern.compile("(?<![\\w:.-])[a-z][a-z0-9_.-]*:([a-z0-9_./-]+)");

    /** The place these words are about, or null. */
    static WrittenPlace read(String words) {
        if (words == null || words.length() > 1000) return null;
        String text = words.replaceAll("\u00a7.", "").strip();
        Matcher m = XAERO.matcher(text);
        if (m.find()) return xaero(m.group(2).split(":"), m.group(1) == null && text.contains("xaero-waypoint:"));
        Matcher x = X.matcher(text), z = Z.matcher(text);
        if (x.find() && z.find()) {
            Matcher name = NAME.matcher(text), in = DIMENSION.matcher(text);
            String called = "";
            if (name.find()) for (int i = 1; i <= 3; i++) if (name.group(i) != null) called = name.group(i);
            return at(called, in.find() ? in.group(1) : "", x.group(1), z.group(1));
        }
        m = THREE.matcher(text);
        if (m.find()) {
            Matcher in = INSIDE.matcher(text);
            if (in.find()) return at("", in.group(1), m.group(1), m.group(2));
            Matcher thing = THING.matcher(text.substring(0, m.start()));
            return at(thing.find() ? titled(thing.group(1).substring(thing.group(1).lastIndexOf('/') + 1)) : "", "", m.group(1), m.group(2));
        }
        // two numbers are only a place when there is nothing else
        m = TWO.matcher(text);
        return m.matches() ? at("", "", m.group(1), m.group(2)) : null;
    }
    /** name:letters:x:y:z:colour:turned:yaw:where; shared, its dashes and underscores are written as something else. */
    private static WrittenPlace xaero(String[] part, boolean shared) {
        if (part.length < 5) return null;
        String name = part[0], in = part.length > 8 ? part[8].strip().split("\\s")[0] : "";
        if (shared) name = name.replace("^ast^", "*").replace("-", "_").replace("^min^", "-");
        in = in.replace("^min^", "-").replaceFirst("^Internal[-_]?", "").replaceFirst("[-_]waypoints$", "").replaceFirst("^dim%", "").replace('$', ':');
        in = switch (in) { case "0" -> "overworld"; case "-1" -> "the_nether"; case "1" -> "the_end"; case "External" -> ""; default -> in; };
        return at(name.replace("^col^", ":"), in, part[2], part[4]);
    }
    private static WrittenPlace at(String name, String dimension, String x, String z) {
        try {
            int a = Integer.parseInt(x.strip()), b = Integer.parseInt(z.strip());
            return Math.abs(a) > EDGE || Math.abs(b) > EDGE ? null : new WrittenPlace(name.strip(), dimension, a, b);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /** Whether that is the dimension it was written for; Xaero's leaves out which of - and _ it was. */
    boolean in(String id) {
        String said = dimension.contains(":") ? dimension : "minecraft:" + dimension;
        return said.replace('-', '_').equalsIgnoreCase(id.replace('-', '_'));
    }
    String called() { return name.isEmpty() ? x + ", " + z : name; }

    /** {@code circe_house} as it is written on a page. */
    static String titled(String path) {
        StringBuilder out = new StringBuilder();
        for (String word : path.split("[_/]")) if (!word.isEmpty())
            out.append(out.isEmpty() ? "" : " ").append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
        return out.toString();
    }
}
