package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;

import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.wyvern.HydeTrip;
import dev.zsskayr.merlins_inferno.client.wyvern.MapPlaces;
import dev.zsskayr.merlins_inferno.client.wyvern.TripPlace;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernGoTo;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernTrip;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.wyvern.SavedPlace;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightJourney;
import dev.zsskayr.merlins_inferno.network.WyvernTripPayload;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.function.Predicate;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Royal Cruise, on the Behavior page of a wyvern: how it likes to travel, the places it can be sent to, and the word to go.
 * A Hyde has the same without the first of these: it goes by the ground, and there is nothing to choose about that.
 */
final class CruisePage {
    private static final int IN = 13, OUT = 151, ROW_H = 16, FAR = 146;
    private static final int[] PASTE = {14, 249, 134, 15}, WRITE = {14, 266, 134, 14}, GO = {36, 285, 92, 19};
    private static final int PALE = 0xffa8967e, SHADE = 0x96ceb990, CARD = 0xfff6ebd4, GOLD = 0xffbe8a28, CREAM = 0xfff3e6c8;
    private static final String[] STAR = {"...#...", "...#...", "#######", ".#####.", "..###..", ".##.##.", ".#...#."},
            DOWN = {"#####", ".###.", "..#.."}, PLUS = {"..#..", "..#..", "#####", "..#..", "..#.."}, CROSS = {"#...#", ".#.#.", "..#..", ".#.#.", "#...#"},
            CLIP = {"..###..", "###.###", "#.....#", "#.###.#", "#.....#", "#.###.#", "#.....#", "#######"},
            AIM = {"..###..", ".#...#.", "#..#..#", "#.###.#", "#..#..#", ".#...#.", "..###.."};
    private static final int MENU_ROW = 14, MENU_MOST = 9;
    /** The lists there are, the player's own three and then the maps'; the last one used is kept. */
    private record Shelf(String label, Predicate<TripPlace> holds) {
        static Shelf map(String list) { return new Shelf(list, p -> p.saved() == 0 && p.list().equals(list)); }
    }
    private static final Shelf ALL = new Shelf("All places", p -> true), FAVORITES = new Shelf("Favorites", TripPlace::favorite), SAVED = new Shelf("Saved here", p -> p.saved() != 0);
    private static Shelf shelf = ALL;

    private final CreatureMount mob;
    /** The same one, or null when it is none. */
    private final WyvernEntity flier;
    private final double pace;
    /** The list, further up and longer for one without the choices over it. */
    private final int up, rowY, rowsShown;
    private final int[] dimensionAt, listAt;
    private final Player player = Minecraft.getInstance().player;
    private ResourceKey<Level> dimension;
    private String writing;
    /** What is offered as a name goes as soon as another is written. */
    private boolean offered;
    /** The menu that is open: none, the dimensions or the lists. */
    private int open, scroll, down;
    String tip;
    /** When something was to be pasted that is no place. */
    private long wrong = -10000;
    /** Every place there is, as of this frame. */
    private List<TripPlace> everywhere;

    CruisePage(CreatureMount mob) {
        this.mob = mob;
        flier = mob instanceof WyvernEntity wyvern ? wyvern : null;
        pace = flier != null ? TripPlace.PACE : HydeTrip.PACE;
        up = flier != null ? 0 : 34;
        rowY = 170 - up;
        rowsShown = flier != null ? 5 : 7;
        dimensionAt = new int[]{14, 153 - up, 64, 14};
        listAt = new int[]{80, 153 - up, 72, 14};
        dimension = mob.level().dimension();
        everywhere = everywhere();
    }

    // ---- what there is

    private List<TripPlace> everywhere() {
        var stars = new HashSet<>(player.getData(ModAttachments.WYVERN_STARS));
        var out = new ArrayList<>(player.getData(ModAttachments.WYVERN_PLACES).stream().map(TripPlace::of).toList());
        for (TripPlace place : MapPlaces.all()) out.add(stars.contains(place.key()) ? place.starred() : place);
        if (flier == null && mob.home() != null) {
            TripPlace home = TripPlace.home(mob.getUUID(), mob.home());
            // it has moved since it was marked
            if (marked(home) && WyvernTrip.bound(mob) == null && WyvernTrip.marked().far(home.x(), home.z()) > 0) WyvernTrip.mark(mob, home);
            out.add(stars.contains(home.key()) ? home.starred() : home);
        }
        TripPlace told = WyvernGoTo.told();
        if (told == null) return out;
        // once it is written down it is that one
        for (TripPlace place : out) if (place.saved() != 0 && place.dimension().equals(told.dimension()) && place.x() == told.x() && place.z() == told.z()) {
            if (marked(told)) WyvernTrip.known(place);
            WyvernGoTo.drop(told);
            return out;
        }
        out.add(told);
        return out;
    }
    private List<TripPlace> shown() { return TripPlace.sorted(everywhere, dimension, shelf.holds, mob.getX(), mob.getZ()); }
    /** The one it is in first, then every other with a place in it. */
    private List<ResourceKey<Level>> dimensions() {
        var out = new ArrayList<ResourceKey<Level>>();
        out.add(mob.level().dimension());
        for (var place : everywhere) if (!out.contains(place.dimension())) out.add(place.dimension());
        return out;
    }
    static String called(ResourceKey<Level> dimension) {
        var id = dimension.location();
        StringBuilder plain = new StringBuilder();
        for (String word : id.getPath().split("[_/]")) if (!word.isEmpty())
            plain.append(plain.isEmpty() ? "" : " ").append(word.substring(0, 1).toUpperCase(Locale.ROOT)).append(word.substring(1));
        return Component.translatableWithFallback("dimension." + id.getNamespace() + "." + id.getPath(), plain.toString()).getString();
    }
    private boolean here() { return dimension.equals(mob.level().dimension()); }
    private boolean may() { return mob.isOwnedBy(player) && mob.mayTravel(); }
    private static boolean marked(TripPlace place) { return WyvernTrip.marked() != null && WyvernTrip.marked().key().equals(place.key()); }
    /** The maps' lists with something in this dimension, by name, after the player's own. */
    private List<Shelf> shelves() {
        var out = new ArrayList<>(List.of(ALL, FAVORITES, SAVED));
        everywhere.stream().filter(p -> p.saved() == 0 && !p.home() && !WyvernGoTo.told(p) && p.dimension().equals(dimension)).map(TripPlace::list).distinct().sorted(String.CASE_INSENSITIVE_ORDER).map(Shelf::map).forEach(out::add);
        return out;
    }
    /** Why it cannot be sent off just now, or null. */
    private String kept() {
        return player.getVehicle() != mob ? "Only from the saddle" : flier != null && mob.level().dimensionType().hasCeiling() ? "No open sky here"
                : WyvernTrip.marked() == null ? "Choose a place" : !WyvernTrip.marked().dimension().equals(mob.level().dimension()) ? "Another dimension" : null;
    }

    // ---- drawing

    private static void fill(ProfileArt a, int x, int y, int w, int h, int color) { a.g.fill(x, y, x + w, y + h, a.tint(color)); }
    private static void bits(ProfileArt a, String[] rows, int x, int y, int color) {
        for (int j = 0; j < rows.length; j++) for (int i = 0; i < rows[j].length(); i++) if (rows[j].charAt(i) != '.') fill(a, x + i, y + j, 1, 1, color);
    }
    private static boolean over(ProfileArt a, int[] r) { return a.over(r[0], r[1], r[2], r[3]); }
    /** Nothing under an open menu answers to the cursor. */
    private boolean on(ProfileArt a, int[] r) { return open == 0 && may() && over(a, r); }

    void draw(ProfileArt a) {
        tip = null;
        everywhere = everywhere();
        // a list left behind in another dimension or another world
        if (shelves().stream().noneMatch(s -> s.label.equals(shelf.label))) shelf = ALL;
        boolean dead = !may();
        a.rule(IN, 94, OUT - IN, 0xff8f7a64);
        a.text(flier != null ? "Royal Cruise" : "Go To", 16, 101, 14, dead ? PALE : INK, false, 110);
        if (flier != null) {
            height(a, dead);
            choices(a, 133, "On arrival", ENDS, WyvernEntity.lands(flier.habits()) ? 1 : 0, dead);
        }
        a.rule(IN, 150 - up, OUT - IN, 0xff8f7a64);

        String where = called(dimension);
        a.text(where, 16, 156 - up, 12, dead ? PALE : on(a, dimensionAt) ? RED : INK, false, 54);
        bits(a, DOWN, 18 + Math.min(54, a.width(where, 12, false)), 161 - up, dead ? PALE : MUTED);
        a.right(shelf.label, 143, 156 - up, 12, dead ? PALE : on(a, listAt) ? RED : INK, false, 60);
        bits(a, DOWN, 146, 161 - up, dead ? PALE : MUTED);

        List<TripPlace> rows = shown();
        scroll = Mth.clamp(scroll, 0, Math.max(0, rows.size() - rowsShown));
        for (int i = 0; i < rowsShown && i + scroll < rows.size(); i++) row(a, rows.get(i + scroll), rowY + i * ROW_H, dead || !here());
        if (rows.isEmpty()) a.lines(shelf == FAVORITES ? "No favorites here yet." : "No places here yet. Save the one where you stand.", 16, rowY + 2, 126, dead ? PALE : MUTED);
        if (rows.size() > rowsShown) {
            int tall = rowsShown * ROW_H - 2, knob = Math.max(12, tall * rowsShown / rows.size());
            fill(a, 150, rowY, 1, tall, 0xffb4a794);
            fill(a, 149, rowY + (tall - knob) * scroll / (rows.size() - rowsShown), 3, knob, MUTED);
        }
        foot(a, dead);
        if (open != 0) menu(a);
    }
    private static final String[] ENDS = {"Circle", "Land"};
    /** Where each of a line's choices is written: they end at the right edge. */
    private static int[] places(ProfileArt a, String[] names) {
        int[] at = new int[names.length];
        for (int i = names.length - 1, x = OUT; i >= 0; i--, x -= 8) at[i] = x -= a.width(names[i], 11, false);
        return at;
    }
    private void choices(ProfileArt a, int y, String label, String[] names, int picked, boolean dead) {
        a.text(label, 16, y + 1, 11, dead ? PALE : MUTED, true, 50);
        int[] at = places(a, names);
        int under = dead ? -1 : hit(a, y, names);
        for (int i = 0; i < names.length; i++) {
            boolean lit = i == picked && !dead;
            a.text(names[i], at[i], y + 1, 11, dead ? PALE : lit ? RED : i == under ? INK : MUTED, false, 60);
            if (lit) fill(a, at[i], y + 11, a.width(names[i], 11, false), 1, RED);
        }
        if (under < 0) return;
        tip = under == 0 ? "Circles the place and waits for you" : "Lands there if there is room";
    }

    // ---- how high: a slide, from the treetops to over the clouds

    private static final int SLIDE = 52, SLIDE_W = 66, SLIDE_Y = 124;
    private static final int[] HEIGHT = {SLIDE - 4, 116, SLIDE_W + 8, 15};
    private static final String[] CLOUD = {"..##...", ".#####.", "#######"};
    /** The height being asked for and not yet known to the wyvern, or -1. */
    private int wanted = -1;
    private long asked;
    private boolean sliding;

    private int height() { return wanted >= 0 ? wanted : WyvernEntity.height(flier.habits()); }
    /** The lower heights, where a few blocks matter, have more of the line than those in the open sky. */
    private static final double BEND = 1.6;
    private static final int RANGE = FlightJourney.HIGHEST - FlightJourney.LOWEST;
    private static int at(int height) { return SLIDE + (int) Math.round(Math.pow((height - FlightJourney.LOWEST) / (double) RANGE, 1 / BEND) * (SLIDE_W - 1)); }
    private static double from(double x) { return FlightJourney.LOWEST + RANGE * Math.pow(Mth.clamp((x - SLIDE - .5) / (SLIDE_W - 1), 0, 1), BEND); }
    /** How far over the sea this sky has its clouds, or -1 where it has none a wyvern could be sent to. */
    private int clouds() {
        if (!(mob.level() instanceof ClientLevel level) || Float.isNaN(level.effects().getCloudHeight())) return -1;
        int over = Math.round(level.effects().getCloudHeight()) - level.getSeaLevel();
        return over > FlightJourney.LOWEST && over < FlightJourney.HIGHEST ? over : -1;
    }
    private void height(ProfileArt a, boolean dead) {
        if (sliding) want((float) from(a.mx));
        else if (wanted >= 0 && (wanted == WyvernEntity.height(flier.habits()) || Util.getMillis() - asked > 1000)) wanted = -1;
        int height = height(), knob = at(height), clouds = clouds();
        boolean lit = sliding || on(a, HEIGHT);
        a.text("Height", 16, 119, 11, dead ? PALE : MUTED, true, 34);
        if (clouds > 0) bits(a, CLOUD, at(clouds) - 3, 117, dead ? 0xffcdbfa4 : height >= clouds ? MUTED : PALE);
        fill(a, SLIDE, SLIDE_Y, SLIDE_W, 1, 0xffb4a794);
        if (!dead) fill(a, SLIDE, SLIDE_Y, knob - SLIDE, 1, RED);
        fill(a, knob - 1, SLIDE_Y - 3, 3, 7, dead ? PALE : lit ? 0xffbb3a34 : RED);
        if (!dead) fill(a, knob, SLIDE_Y - 2, 1, 5, CREAM);
        a.right(height + " m", OUT, 119, 11, dead ? PALE : RED, false, 28);
        if (lit) tip = "Above the ground";
    }
    private void want(float height) { wanted = Mth.clamp(Math.round(height / FlightJourney.STEP) * FlightJourney.STEP, FlightJourney.LOWEST, FlightJourney.HIGHEST); }
    private void ask() {
        asked = Util.getMillis();
        PacketDistributor.sendToServer(WyvernTripPayload.habits(flier, WyvernEntity.habits(height(), WyvernEntity.lands(flier.habits()))));
    }
    /** The button is up. */
    void release() {
        if (sliding) ask();
        sliding = false;
    }
    private int hit(ProfileArt a, int y, String[] names) {
        int[] at = places(a, names);
        for (int i = 0; i < names.length; i++) if (open == 0 && a.over(at[i] - 3, y - 2, a.width(names[i], 11, false) + 6, 14)) return i;
        return -1;
    }

    private static final int STAR_X = 120, CROSS_X = 137;
    private static boolean drops(TripPlace place) { return place.saved() != 0 || WyvernGoTo.told(place); }
    private void row(ProfileArt a, TripPlace place, int y, boolean dead) {
        boolean picked = marked(place), hover = open == 0 && may() && a.over(IN, y - 1, 135, ROW_H);
        if ((picked || hover) && may()) fill(a, IN, y, 135, 15, picked ? SHADE : SHADE & 0xffffff | 0x50000000);
        int tile = dead ? 0xffbeae94 : place.color();
        fill(a, 16, y + 1, 11, 13, tile);
        fill(a, 15, y + 2, 13, 11, tile);
        if (WyvernGoTo.told(place)) bits(a, AIM, 18, y + 4, CREAM);
        else a.centered(place.letter(), 22, y + 4, 11, place.light() && !dead ? INK : CREAM, false, 11);
        int room = place.favorite() ? 48 : 60;
        a.text(place.name(), 32, y + 4, 11.5F, dead ? PALE : picked ? RED : INK, false, room);
        if (hover) {
            boolean star = a.over(STAR_X - 4, y - 1, 15, ROW_H), cross = drops(place) && a.over(CROSS_X - 4, y - 1, 14, ROW_H);
            bits(a, STAR, STAR_X, y + 4, place.favorite() ? GOLD : star ? INK : PALE);
            if (drops(place)) bits(a, CROSS, CROSS_X, y + 5, cross ? RED : MUTED);
            tip = star ? place.favorite() ? "Not a favorite" : !WyvernGoTo.told(place) ? "Favorite" : full() ? "The list is full" : "Keep this place" : cross ? "Forget this place" : a.width(place.name(), 11.5F, false) > room ? place.name() : picked && WyvernTrip.bound(mob) == null ? "Click again to take the mark off" : null;
            return;
        }
        if (place.favorite()) bits(a, STAR, 35 + Math.min(room, a.width(place.name(), 11.5F, false)), y + 4, dead ? PALE : GOLD);
        if (here()) {
            double far = place.far(mob.getX(), mob.getZ());
            a.right(TripPlace.told(far, far / pace), FAR, y + 4, 10, dead ? PALE : MUTED, true, 50);
        }
    }

    private boolean full() { return player.getData(ModAttachments.WYVERN_PLACES).size() >= SavedPlace.MOST; }
    /** Sends the coordinates the player copied to the top of the list, already chosen. */
    void paste() {
        if (!may()) return;
        TripPlace place = WyvernGoTo.paste();
        wrong = place == null ? Util.getMillis() : -10000;
        if (place == null) return;
        open = scroll = 0;
        dimension = place.dimension();
        shelf = ALL;
        if (WyvernTrip.bound(mob) == null) WyvernTrip.mark(mob, place);
    }
    private void foot(ProfileArt a, boolean dead) {
        boolean no = Util.getMillis() - wrong < 2000;
        int ink = dead ? PALE : no || on(a, PASTE) ? RED : MUTED;
        bits(a, CLIP, 18, 251, ink);
        a.text(no ? "No coordinates copied" : "Paste coordinates", 32, 251, 11, ink, true, 114);
        boolean full = full();
        if (writing != null) {
            String end = writing + "|";
            while (a.width(end, 11, false) > 112 && end.length() > 2) end = end.substring(end.offsetByCodePoints(0, 1));
            a.text(end, 32, 269, 11, offered ? MUTED : RED, false, 114);
            fill(a, 32, 279, 114, 1, RED);
            tip = "Enter to save \u00b7 Esc to cancel";
        } else {
            boolean lit = on(a, WRITE) && !full;
            a.text("Save this place", 32, 269, 11, dead || full ? PALE : lit ? RED : MUTED, true, 114);
            if (on(a, WRITE) && full) tip = "The list is full";
        }
        bits(a, PLUS, 19, 271, dead || full ? PALE : writing != null ? RED : MUTED);

        boolean bound = WyvernTrip.bound(mob) != null, hover = on(a, GO);
        String why = bound || dead ? null : kept();
        if (dead) button(a, "Requires Friends", MUTED, Paper.SHEET, MUTED);
        else if (bound) button(a, "Cancel", RED, hover ? 0xffe6c9b0 : Paper.SHEET, RED);
        else if (why != null) button(a, "Set out", PALE, Paper.SHEET, PALE);
        else button(a, "Set out", RED, hover ? 0xffbb3a34 : RED, CREAM);
        if (hover) tip = why != null ? why : bound ? null : "To " + WyvernTrip.marked().name();
    }
    private static void button(ProfileArt a, String word, int rim, int body, int ink) {
        int x = GO[0], y = GO[1] + 1, w = GO[2];
        fill(a, x + 1, y, w - 2, 17, rim);
        fill(a, x, y + 1, w, 15, rim);
        fill(a, x + 1, y + 1, w - 2, 15, body);
        a.centered(word, x + w / 2, y + 4, 12, ink, false, w - 6);
    }

    // ---- the two menus

    private record Line(String text, String count, boolean picked) {}
    /** Those in sight, from {@code down} on. */
    private List<Line> lines() {
        var out = new ArrayList<Line>();
        if (open == 1) for (var d : dimensions()) out.add(new Line(called(d), "" + everywhere.stream().filter(p -> p.dimension().equals(d)).count(), d.equals(dimension)));
        else for (Shelf s : shelves())
            out.add(new Line(s.label, "" + everywhere.stream().filter(p -> p.dimension().equals(dimension) && s.holds.test(p)).count(), s.label.equals(shelf.label)));
        down = Mth.clamp(down, 0, Math.max(0, out.size() - MENU_MOST));
        return out.subList(down, Math.min(out.size(), down + MENU_MOST));
    }
    private int menuX() { return open == 1 ? 14 : 68; }
    private int under(ProfileArt a, int lines) {
        for (int i = 0; i < lines; i++) if (a.over(menuX(), 172 - up + i * MENU_ROW, 84, MENU_ROW)) return i;
        return -1;
    }
    private void menu(ProfileArt a) {
        var lines = lines();
        int x = menuX(), y = 168 - up, h = 8 + lines.size() * MENU_ROW, under = under(a, lines.size());
        a.g.pose().pushPose();
        a.g.pose().translate(0, 0, 20);
        fill(a, x + 2, y + 3, 84, h, 0x50000000);
        fill(a, x + 1, y, 82, h, 0xffb4a794);
        fill(a, x, y + 1, 84, h - 2, 0xffb4a794);
        fill(a, x + 1, y + 1, 82, h - 2, CARD);
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            a.text(line.text, x + 6, y + 6 + i * MENU_ROW, 12, line.picked || i == under ? RED : INK, false, 60);
            a.right(line.count, x + 78, y + 7 + i * MENU_ROW, 10, MUTED, true, 16);
        }
        int whole = open == 1 ? dimensions().size() : shelves().size();
        if (whole > MENU_MOST) {
            int tall = h - 6, knob = Math.max(12, tall * MENU_MOST / whole);
            fill(a, x + 81, y + 3 + (tall - knob) * down / (whole - MENU_MOST), 2, knob, MUTED);
        }
        a.g.pose().popPose();
        tip = null;
    }

    // ---- answering

    /** Whether it was just sent off, which closes the page. */
    boolean click(ProfileArt a) {
        if (!may()) return false;
        everywhere = everywhere();
        if (open != 0) {
            int under = under(a, lines().size());
            if (under >= 0) {
                if (open == 1) dimension = dimensions().get(down + under);
                else shelf = shelves().get(down + under);
                scroll = 0;
            }
            open = 0;
            return false;
        }
        if (over(a, WRITE)) {
            if (writing == null && !full()) {
                writing = SavedPlace.clean(Component.translatable(mob.level().getBiome(player.blockPosition()).unwrapKey()
                        .map(key -> key.location().toLanguageKey("biome")).orElse("")).getString());
                offered = true;
            }
            return false;
        }
        writing = null;
        down = 0;
        if (over(a, PASTE)) {
            paste();
            return false;
        }
        if (flier != null && over(a, HEIGHT)) {
            sliding = true;
            return false;
        }
        int end = flier == null ? -1 : hit(a, 133, ENDS);
        if (end >= 0) PacketDistributor.sendToServer(WyvernTripPayload.habits(flier, WyvernEntity.habits(height(), end == 1)));
        if (over(a, dimensionAt)) open = 1;
        else if (over(a, listAt)) open = 2;
        var rows = shown();
        for (int i = 0; i < rowsShown && i + scroll < rows.size(); i++) {
            int y = rowY + i * ROW_H;
            if (!a.over(IN, y - 1, 135, ROW_H)) continue;
            TripPlace place = rows.get(i + scroll);
            if (a.over(STAR_X - 4, y - 1, 15, ROW_H) && WyvernGoTo.told(place)) {
                if (!full()) PacketDistributor.sendToServer(WyvernTripPayload.keep(place.dimension(), Mth.floor(place.x()), Mth.floor(place.z()), place.name()));
            } else if (a.over(STAR_X - 4, y - 1, 15, ROW_H)) PacketDistributor.sendToServer(place.saved() == 0 ? WyvernTripPayload.star(place.key()) : WyvernTripPayload.favor(place.saved()));
            else if (drops(place) && a.over(CROSS_X - 4, y - 1, 14, ROW_H)) {
                if (WyvernGoTo.told(place)) WyvernGoTo.drop(place);
                else PacketDistributor.sendToServer(WyvernTripPayload.forget(place.saved()));
                if (marked(place) && WyvernTrip.bound(mob) == null) WyvernTrip.mark(mob, null);
            } else if (WyvernTrip.bound(mob) == null) WyvernTrip.mark(mob, marked(place) ? null : place);
        }
        if (!over(a, GO)) return false;
        if (WyvernTrip.bound(mob) != null) {
            WyvernTrip.cancel();
            return false;
        }
        if (kept() != null) return false;
        WyvernTrip.start(mob, WyvernTrip.marked());
        return true;
    }
    void scroll(ProfileArt a, double by) {
        if (flier != null && on(a, HEIGHT)) {
            want(height() + (float) Math.signum(by) * FlightJourney.STEP);
            ask();
            return;
        }
        if (open == 0) scroll -= (int) Math.signum(by);
        else down -= (int) Math.signum(by);
    }

    boolean writing() { return writing != null; }
    void stopWriting() { writing = null; }
    void typed(char c) {
        if (Character.isISOControl(c) || c == 167 || Character.getType(c) == Character.FORMAT) return;
        if (offered) writing = "";
        offered = false;
        if (writing.codePointCount(0, writing.length()) < SavedPlace.LONGEST) writing += c;
    }
    void pressed(int key) {
        if (key == 256) writing = null;
        else if (key == 259) {
            writing = offered || writing.isEmpty() ? "" : writing.substring(0, writing.offsetByCodePoints(writing.length(), -1));
            offered = false;
        } else if (key == 257 || key == 335) {
            if (!SavedPlace.clean(writing).isEmpty()) {
                PacketDistributor.sendToServer(WyvernTripPayload.save(writing));
                dimension = mob.level().dimension();
                if (shelf != SAVED) shelf = ALL;
            }
            writing = null;
        }
    }
}
