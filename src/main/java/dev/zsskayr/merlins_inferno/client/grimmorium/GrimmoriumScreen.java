package dev.zsskayr.merlins_inferno.client.grimmorium;

import com.mojang.math.Axis;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.covenant.CovenantRules;
import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import dev.zsskayr.merlins_inferno.client.LoreFragmentScreen;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry.Chapter;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.EntryRegistry;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.EntryPieces;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Hover;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.IndexPieces;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Paginator;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Pen;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Piece;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Seals;
import dev.zsskayr.merlins_inferno.grimmorium.LoreReading;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.item.ItemStack;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.grimmorium.GrimmoriumNetwork;
import dev.zsskayr.merlins_inferno.grimmorium.GrimmoriumSheet;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The Grimmorium, held open over the world: one wide sheet with bookmarks out of both edges, the first four chapters on
 * the left and the last two on the right. Self is the reader's own sheet, written from what the server sent
 * ({@link GrimmoriumSheet}); Fragments lists what was read; the other chapters are an index of entries
 * ({@link EntryRegistry}) and the entries themselves, page by page. Moving between pages is remembered, as a browser does.
 * Typing a letter opens the search strip.
 */
public final class GrimmoriumScreen extends Screen {
    private static final int PAGE_W = PaperPiece.SHEET.width, PAGE_H = PaperPiece.SHEET.height;
    /** The window the sheet and its bookmarks need at full size; a smaller one shrinks them, a larger one never grows them. */
    private static final float NEED_W = 600, NEED_H = 336;
    /** Written between these columns in each half of the sheet; the right half is the same, moved over by {@link #HALF}. */
    private static final int IN = 13, OUT = 139, HALF = 144, COLUMN = (IN + OUT) / 2;
    /** Where the two columns begin, under the heading that spans the sheet. */
    private static final int BODY = 54;
    /** Where an index's and an entry's own writing begins and must end, and where the page number goes. */
    private static final int INDEX_TOP = 70, ENTRY_TOP = 58, BOTTOM = 288, FOLIO = 298;
    /** The sheets rise together, then are squared up; on closing they are gathered into one pile, then dropped. */
    private static final float SHEETS_AT = 120, SHEET_MS = 460, SETTLE_AT = 430, SETTLE_MS = 300, GATHER_MS = 200, FALL_MS = 260;
    /** A chapter is a full swap of the sheets; an entry, or another page of one, a quicker one. */
    private static final float TAGS_AT = 760, TAG_MS = 320, CLOSE_MS = GATHER_MS + FALL_MS,
            CHAPTER_TURN_MS = 640, PAGE_TURN_MS = 380, DIM_MS = 300;
    /** The stamp comes down once the sheets have settled, one frame every so often. */
    private static final float STAMP_AT = 900, STAMP_FRAME_MS = 55;
    private static final int CREAM = 0xfff3e6c8;
    private static final int TAB_Y = 80, TAB_STEP = 25, TAB_H = 21;
    /** How many chapters hang from the left edge; the rest hang from the right. */
    private static final int ON_LEFT = 4;
    private static final int LORE_STEP = 22;
    /** Asks for a fresh sheet this often, in ticks, while open. */
    private static final int REFRESH_TICKS = 40;
    private static final Chapter[] CHAPTERS = Chapter.values();
    private static final String[] NUMERALS = {"I", "II", "III", "IV", "V", "VI"};
    /** The bookmarks' symbols. The Atlas has none of its own yet: it borrows the Roads'. */
    private static final String[] MARK_FILES = {"self", "primer", "codex", "bestiary", "roads", "lore"};
    private static final ResourceLocation[] MARKS = new ResourceLocation[CHAPTERS.length];
    static {
        for (int i = 0; i < CHAPTERS.length; i++)
            MARKS[i] = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/grimmorium/marks/" + MARK_FILES[i] + ".png");
    }
    private static final String[] ROUTES = {"mundane", "infernal", "angelical"};

    /** Where the book was left open, for the next time it is opened in this session. */
    private static Location remembered = Location.of(Chapter.SELF);

    private GrimmoriumSheet sheet;
    private final boolean stamping;
    private final long opened = Util.getMillis();
    private long turned, closing, lastFrame;
    private float turnMs = CHAPTER_TURN_MS;
    private boolean rustled;
    private int ticks;
    private float scale, leftX, topY;
    private final float[] tabs = new float[CHAPTERS.length];
    private Location here, next, from;
    private final Location.History history = new Location.History();
    /** The side the page turned to is drawn out from: -1 left, 1 right. */
    private int side = -1;
    private String tip;
    private final Hover hover = new Hover();
    /** The fragment under the pointer in the Fragments chapter, opened by a click. */
    private ItemStack reading;
    /** The index filters, shared by every chapter: Circles I to III, then the three roads. */
    private final boolean[] circles = {true, true, true};
    private final Map<String, Boolean> routes = new HashMap<>(Map.of("mundane", true, "infernal", true, "angelical", true));
    /** Whether the index lists only what has been found. */
    private boolean foundOnly;
    /** Which filter the pointer is over: 0-2 a Circle, 3-5 a road, 6 all, 7 found. */
    private int filterOver = -1;
    private String crumbOver;
    private Search search;
    private int resultOver = -1;
    /** Pages already laid out, by what they were laid out from. */
    private final Map<String, Laid> laid = new HashMap<>();
    private final String reader;
    private String markName = "";
    private String markSeen;

    private record Laid(List<Piece> pieces, List<int[]> pages) {}

    /**
     * The bestiary is laid out as the Hyde's profile is: the sheet moves to the left, the creature stands in the middle
     * and the list of creatures comes in on a narrow sheet from the right. Every bookmark then hangs from the sheet's
     * right edge. A window too narrow for all three keeps the book's size and puts the list away at its right edge, to be
     * drawn out over the stage.
     */
    private final BestiaryStage stage = new BestiaryStage();
    private final BestiaryRoster roster = new BestiaryRoster();
    /** The window all three need at full size. */
    private static final float STAGED_W = 740;
    /** How far the book has gone over to the bestiary's layout, 0 to 1. */
    private float shift;
    /** Whether the window is too narrow for the list to stand beside the stage; whether it is drawn out, and how far. */
    private boolean narrow, listOut;
    private float listShown;
    private boolean stageHeld;
    private long lastClick;

    private boolean staged(Location l) {
        // The index stays the plain sheet in the middle; the book goes over only once a creature is opened.
        return l.chapter() == Chapter.BESTIARY && !l.index() && EntryRegistry.get(l.entry()) != null;
    }

    /** Where the sheet's left edge is now: centred, or moved left to leave room for the stage. */
    private float sheetLeft() {
        return Mth.lerp(shift, leftX, 18 * scale);
    }

    /** Where the list's sheet stands: in from the right edge as the book goes over. */
    private float rosterLeft() {
        float in = narrow ? Mth.lerp(listShown, BestiaryRoster.PEEK, BestiaryRoster.WIDTH + 12) : BestiaryRoster.WIDTH + 12;
        return width - in * scale + (1 - shift) * (BestiaryRoster.WIDTH + 40) * scale;
    }

    private float stageLeft() { return sheetLeft() + (PAGE_W + 52) * scale; }

    /** The stage ends at the list; at its edge when it is put away, and it comes out over the stage. */
    private float stageRight() {
        return narrow ? width - (BestiaryRoster.PEEK + 8) * scale + (1 - shift) * (BestiaryRoster.WIDTH + 40) * scale
                : rosterLeft() - 10 * scale;
    }

    private float rosterTop() { return topY + 10 * scale; }

    /** Whether the pointer is over the list's sheet, as last drawn. */
    private boolean onRoster(double x, double y) {
        return shift > .5F && x >= rosterLeft() && x < rosterLeft() + BestiaryRoster.WIDTH * scale
                && y >= rosterTop() && y < rosterTop() + roster.lastHeight() * scale;
    }

    /** Whether the pointer is over the stage, between the sheet's bookmarks and the list. */
    private boolean onStage(double x, double y) {
        return shift > .5F && x > stageLeft() && x < stageRight() && !onRoster(x, y);
    }

    /** The chapter's creatures by kind, in index order, as far as the reader may open them. */
    private Map<String, List<Entry>> creatureGroups() {
        Map<String, List<Entry>> out = new java.util.LinkedHashMap<>();
        for (var group : EntryRegistry.index(Chapter.BESTIARY).entrySet()) {
            List<Entry> open = new ArrayList<>();
            for (Entry e : group.getValue()) if (openable(e)) open.add(e);
            if (!open.isEmpty()) out.put(group.getKey(), open);
        }
        return out;
    }

    /** The creatures the arrows and dots step through, in the list's order. */
    private List<Entry> creatures() {
        List<Entry> out = new ArrayList<>();
        for (List<Entry> group : creatureGroups().values()) out.addAll(group);
        return out;
    }

    /**
     * Shows another creature. Only the first, taken from the index, is remembered as a step, so Escape goes back to the
     * index whichever creatures were looked through after it.
     */
    private void showCreature(Entry e) {
        if (e != null) go(Location.of(e), next.index());
    }

    private GrimmoriumScreen(GrimmoriumSheet sheet) {
        super(Component.translatable("item.merlins_inferno.grimmorium"));
        this.sheet = sheet;
        this.stamping = sheet.freshCircle() && PaperMotion.weight() > 0;
        var player = Minecraft.getInstance().player;
        reader = player == null ? "" : player.getGameProfile().getName();
        // A new Circle opens the book on the reader's own sheet, where its seal is struck.
        here = next = from = stamping ? Location.of(Chapter.SELF) : valid(remembered);
        // A Loose Page just read opens the book on what it wrote.
        ResourceLocation page = LoosePage.take();
        Entry written = page == null || stamping ? null : EntryRegistry.get(page);
        if (written != null && openable(written)) here = next = from = Location.of(written);
    }

    /** From the server: opens the book, or brings an open one up to date. */
    public static void receive(GrimmoriumSheet sheet, boolean open) {
        var mc = Minecraft.getInstance();
        if (open) mc.setScreen(new GrimmoriumScreen(sheet));
        else if (mc.screen instanceof GrimmoriumScreen book) book.sheet = sheet;
    }

    private static String t(String key, Object... args) { return I18n.get("gui.merlins_inferno.grimmorium." + key, args); }

    /** A place still worth opening at: an entry that was taken away since falls back to its chapter's index. */
    private static Location valid(Location l) {
        if (l.entry() == null) return l;
        Entry e = EntryRegistry.get(l.entry());
        return e != null && openable(e) ? l : Location.of(l.chapter());
    }

    /** An entry the reader may open: shown, listed for them, and not behind a closed Circle. */
    private static boolean openable(Entry e) {
        return EntryRegistry.shown(e) && Known.listed(e) && !Known.sealed(e);
    }

    @Override protected void init() {
        scale = Math.min(1F, Math.min(width / NEED_W, height / NEED_H));
        narrow = width < STAGED_W * scale;
        measure();
    }

    /** The book's place in the window. */
    private void measure() {
        leftX = (width - PAGE_W * scale) / 2;
        topY = (height - PAGE_H * scale) / 2;
    }

    @Override public boolean isPauseScreen() { return false; }

    /** A sound of the sheets being handled, as a book's page is turned, a little lower when they are put away. */
    private static void rustle(float pitch) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, pitch, 0.9F));
    }

    @Override public void tick() {
        if (!rustled) {
            rustled = true;
            rustle(1.0F);
        }
        if (closing != 0 && Util.getMillis() - closing >= CLOSE_MS) {
            super.onClose();
            return;
        }
        stage.tick();
        if (++ticks % REFRESH_TICKS == 0) PacketDistributor.sendToServer(new GrimmoriumNetwork.Refresh());
    }

    @Override public void onClose() {
        remembered = next;
        if (closing == 0) rustle(0.8F);
        if (PaperMotion.weight() == 0) super.onClose();
        else if (closing == 0) closing = Util.getMillis();
    }

    // ---- timing, as the bestiary keeps it

    private float since(float at, float span) { return PaperMotion.since(Util.getMillis(), opened, at, span); }

    /** How far the closing sheets have been gathered together, 0 to 1. */
    private float gathered() {
        return closing == 0 ? 0 : PaperMotion.out(PaperMotion.unit((Util.getMillis() - closing) / GATHER_MS));
    }

    /** How far the gathered pile has dropped out of sight, 0 to 1. */
    private float fallen() {
        if (closing == 0) return 0;
        float t = PaperMotion.unit((Util.getMillis() - closing - GATHER_MS) / FALL_MS);
        return t * t;
    }

    /** Places a sheet: moved by (dx, dy) on screen and turned by {@code degrees} about its middle. */
    private void place(GuiGraphics g, float dx, float dy, float degrees) {
        g.pose().translate(sheetLeft() + dx, topY + dy, 0);
        g.pose().scale(scale, scale, 1);
        g.pose().translate(PAGE_W / 2F, PAGE_H / 2F, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(degrees));
        g.pose().translate(-PAGE_W / 2F, -PAGE_H / 2F, 0);
    }

    /** How much darker the sheet beneath is, in place of a darker paper. */
    private static final float BENEATH = .8F;

    /**
     * Draws one of the two sheets, both the same paper: {@code k} is where it lies between on top (0) and beneath (1),
     * which also sets how dark it is; {@code arc} draws it out sideways, in sheet widths, turned by {@code degrees}.
     * It is written with what is at {@code at}, or left bare when that is null.
     */
    private void sheet(GuiGraphics g, float k, float arc, float degrees, Location at, PaperArt a, float askew, float gather, float lift) {
        float dx = Mth.lerp(k, 11 * askew, -14 * askew + 6 * gather - 4), dy = Mth.lerp(k, 9 * askew, 3 * gather + 3);
        float turn = Mth.lerp(k, 2.4F * askew + 0.8F * gather, -3.2F * askew - 1.4F * gather - 2.2F);
        g.pose().pushPose();
        place(g, dx * scale + arc * PAGE_W * .34F * scale, lift + dy * scale + Math.abs(arc) * 6 * scale, turn + degrees);
        PaperPiece.SHEET.drawTall(g, 0, 0, PAGE_H, Mth.lerp(k, 1, BENEATH), 1);
        if (at != null) write(a, at);
        g.pose().popPose();
    }

    private void write(PaperArt a, Location at) {
        switch (at.chapter()) {
            case SELF -> self(a);
            case FRAGMENTS -> fragments(a);
            default -> {
                if (at.index()) index(a, at);
                else entry(a, at);
            }
        }
    }

    /** How far a page turn has gone, 0 to 1, or -1 when none is under way. */
    private float turning() {
        float weight = PaperMotion.weight();
        if (turned == 0 || weight == 0) return -1;
        float t = (Util.getMillis() - turned) / (turnMs * weight);
        return t >= 1 ? -1 : Math.max(0, t);
    }

    // ---- drawing

    @Override public void renderBackground(GuiGraphics g, int x, int y, float dt) {}

    @Override public void render(GuiGraphics g, int x, int y, float dt) {
        long now = Util.getMillis();
        float weight = PaperMotion.weight();
        tip = null;
        hover.clear();
        filterOver = -1;
        crumbOver = null;
        dim(g);

        float ms = Math.min(100, now - lastFrame);
        lastFrame = now;
        float wanted = staged(here) ? 1 : 0;
        shift = weight == 0 ? wanted : Mth.lerp(1 - (float) Math.exp(-ms / 90), shift, wanted);
        if (Math.abs(shift - wanted) < .002F) shift = wanted;
        if (!staged(here) || !narrow) listOut = false;
        float out = listOut ? 1 : 0;
        listShown = weight == 0 ? out : Mth.lerp(1 - (float) Math.exp(-ms / 70), listShown, out);
        if (Math.abs(listShown - out) < .002F) listShown = out;
        measure();
        Map<String, List<Entry>> groups = null;
        if (shift > .02F) {
            groups = creatureGroups();
            Entry shown = staged(here) && !here.index() ? EntryRegistry.get(here.entry()) : null;
            if (staged(here)) stage.show(shown);
            float alpha = PaperMotion.unit((shift - .4F) / .6F) * (1 - gathered());
            boolean covered = onRoster(x, y);
            if (alpha > 0 && closing == 0) stage.draw(g, font, stageLeft(), stageRight(), topY + 4 * scale,
                    topY + PAGE_H * scale, scale, creatures(), covered ? -1e4 : x, covered ? -1e4 : y, alpha, narrow);
        }
        var left = art(g, sheetLeft(), x, y);
        int chapter = here.chapter().ordinal();
        for (int i = 0; i < tabs.length; i++) {
            int length = chapter == i ? 84 : tab(left) == i ? 44 : 38;
            boolean chapterTurn = turning() >= 0 && from.chapter() != next.chapter();
            float shown = PaperMotion.out(since(TAGS_AT + 60 * (onLeft(i) ? i : i - ON_LEFT), TAG_MS)) * (1 - gathered())
                    * (1 - (chapterTurn ? (float) Math.sin(Math.PI * turning()) : 0));
            tabs[i] = weight == 0 ? length : Mth.lerp(1 - (float) Math.exp(-ms / 55), tabs[i], length * shown);
        }
        if (!here.equals(next) && (weight == 0 || now - turned >= turnMs / 2 * weight)) {
            boolean newChapter = here.chapter() != next.chapter();
            here = next;
            if (newChapter) for (int i = 0; i < tabs.length; i++) tabs[i] = here.chapter().ordinal() == i ? 84 : 38;
        }

        // Both sheets rise together from below, a little askew, and are squared up as by a hand once they are in place.
        // On closing they are pushed together into one pile, which then drops away. Turning to another page draws
        // the two apart, the written one to its side and the one beneath to the other, and puts them back the other
        // way round: the sheet that was beneath comes up on top with the new page on it.
        float rise = weight == 0 ? 1 : PaperMotion.out(since(SHEETS_AT, SHEET_MS));
        float askew = weight == 0 ? 0 : 1 - PaperMotion.out(since(SETTLE_AT, SETTLE_MS));
        float gather = gathered(), below = height - topY + 24 * scale;
        float lift = below * (1 - rise) + below * fallen();
        g.pose().pushPose();
        place(g, 11 * askew * scale, lift + 9 * askew * scale, 2.4F * askew + 0.8F * gather);
        tabs(left);
        g.pose().popPose();
        reading = null;
        float turn = turning();
        if (turn < 0) {
            sheet(g, 1, 0, 0, null, null, askew, gather, lift);
            sheet(g, 0, 0, 0, here, search == null ? left : art(g, sheetLeft(), -1e4, -1e4), askew, gather, lift);
        } else {
            float e = turn * turn * (3 - 2 * turn), arc = (float) Math.sin(Math.PI * turn) * (turnMs < CHAPTER_TURN_MS ? .6F : 1);
            var dead = art(g, sheetLeft(), -1e4, -1e4);
            if (turn < .5F) {
                sheet(g, 1 - e, side * arc, side * 2.4F * arc, next, dead, askew, gather, lift);
                sheet(g, e, -side * arc, -side * 2.4F * arc, from, dead, askew, gather, lift);
            } else {
                sheet(g, e, -side * arc, -side * 2.4F * arc, from, dead, askew, gather, lift);
                sheet(g, 1 - e, side * arc, side * 2.4F * arc, next, dead, askew, gather, lift);
            }
        }
        if (groups != null) {
            int tall = BestiaryRoster.height(groups, PAGE_H - 20);
            roster.draw(g, font, rosterLeft(), rosterTop() + lift, scale, tall, groups,
                    staged(here) && !here.index() ? EntryRegistry.get(here.entry()) : null, x, y, 1 - gathered(), narrow ? listShown : -1);
            if (roster.over != null && closing == 0) tip = BestiaryRoster.name(roster.over);
            else if (narrow && !listOut && closing == 0 && onRoster(x, y)) tip = t("chapter.bestiary");
        } else roster.over = null;
        if (search != null) {
            g.pose().pushPose();
            place(g, 0, lift, 0);
            searchStrip(left);
            g.pose().popPose();
        }

        if (closing != 0) return;
        if (!hover.stack.isEmpty()) g.renderTooltip(font, hover.stack, x, y);
        else if (tip != null) g.renderTooltip(font, Component.literal(tip), x, y);
        else if (hover.tip != null) g.renderTooltip(font, Component.literal(hover.tip), x, y);
    }

    /** The world stays behind the sheet, only darkened towards the edges, as the bestiary does it. */
    private void dim(GuiGraphics g) {
        float shown = closing != 0 ? 1 - PaperMotion.unit((Util.getMillis() - closing) / CLOSE_MS) : since(0, DIM_MS);
        Paper.vignette(g, width, height, shown);
    }

    private PaperArt art(GuiGraphics g, float left, double x, double y) {
        return new PaperArt(g, font, (x - left) / scale, (y - topY) / scale, 1);
    }

    // ---- bookmarks, as in the bestiary, a symbol for each chapter

    private boolean onLeft(int i) { return shift < .5F && i < ON_LEFT; }

    private int tabY(int i) { return TAB_Y + (onLeft(i) || shift >= .5F ? i : i - ON_LEFT) * TAB_STEP; }

    private void tabs(PaperArt a) {
        int hovered = tab(a);
        for (int i = 0; i < CHAPTERS.length; i++) {
            boolean active = here.chapter().ordinal() == i, left = onLeft(i);
            int length = Math.round(tabs[i]), y = tabY(i);
            // A left-hand bookmark is the right-hand one turned over at the sheet's left edge.
            a.g.pose().pushPose();
            if (left) {
                a.g.pose().scale(-1, 1, 1);
                RenderSystem.disableCull();
            } else a.g.pose().translate(PAGE_W, 0, 0);
            int at = length - Paper.BOOKMARK.width;
            (active ? Paper.BOOKMARK_OPEN : Paper.BOOKMARK).draw(a.g, at, y, Math.max(0, -6 - at), Paper.BOOKMARK.width, 1);
            if (length > 4) {
                a.g.fill(-4, y + 1, 1, y + TAB_H - 1, 0x40000000);
                a.g.fill(1, y + 1, 3, y + TAB_H - 1, 0x1c000000);
            }
            if (left) {
                a.g.flush();
                RenderSystem.enableCull();
            }
            a.g.pose().popPose();
            int color = active || hovered == i ? CREAM : 0xffd6bf9c;
            int mark = left ? 29 - length : PAGE_W + length - 29;
            String name = t("chapter." + CHAPTERS[i].id());
            if (length > 30) a.icon(MARKS[i], mark, y + TAB_H / 2, 16, color);
            if (length > 30 && !active && Unread.unread(CHAPTERS[i])) a.g.fill(mark + 6, y + 3, mark + 9, y + 6, a.tint(0xffd0443c));
            if (active && length > 78) {
                if (left) a.text(name, 44 - length, y + 6, 11, CREAM, false, 40);
                else a.right(name, PAGE_W + length - 44, y + 6, 11, CREAM, false, 40);
            }
            if (hovered == i && !active) tip = name;
        }
    }

    private int tab(PaperArt a) {
        for (int i = 0; i < CHAPTERS.length; i++) {
            int length = Math.round(tabs[i]);
            if (a.over(onLeft(i) ? -length : PAGE_W, tabY(i), length, TAB_H)) return i;
        }
        return -1;
    }

    // ---- I. Self: the heading across the sheet, the reader on the left, the ledger on the right

    private void self(PaperArt a) {
        int circle = Mth.clamp(sheet.circle(), 1, 3);
        a.centered(t("circle." + circle), PAGE_W / 2, 14, 17, RED, false, 200);
        a.centered(reader, PAGE_W / 2, 31, 11, MUTED, true, 160);
        a.rule(IN, 44, PAGE_W - 2 * IN, 0xff8f7a64);
        divider(a);
        int y = covenant(a, BODY);
        mark(a, y);
        seal(a, COLUMN, 268, circle);
        a.g.pose().pushPose();
        a.g.pose().translate(HALF, 0, 0);
        ledger(new PaperArt(a.g, font, a.mx - HALF, a.my, a.opacity));
        a.g.pose().popPose();
    }

    /** A faint vertical rule between the columns, strongest in its middle. */
    private static void divider(PaperArt a) {
        int x = PAGE_W / 2, top = BODY - 2, length = PAGE_H - 22 - top;
        for (int i = 0; i < 12; i++) {
            float strength = 1 - Math.abs(i - 5.5F) / 6;
            a.g.fill(x, top + length * i / 12, x + 1, top + length * (i + 1) / 12, a.tint(Math.round(0x8f * strength) << 24 | 0x8f7a64));
        }
    }

    /** The oath: not yet possible, unsworn, or its road and what it gives. */
    private int covenant(PaperArt a, int y) {
        if (sheet.circle() < 2) {
            a.text(t("covenant"), IN, y, 13, MUTED, false, 100);
            y += 15;
            return y + 10 * a.lines(t("covenant.sealed"), IN, y, OUT - IN, MUTED) + 9;
        }
        if (!sheet.sworn()) {
            a.icon(Seals.emblem("none"), IN + 7, y + 6, 16, MUTED);
            a.text(t("covenant.unsworn"), IN + 18, y, 13, INK, false, 82);
            a.right(t("covenant"), OUT, y + 3, 10, MUTED, true, 48);
            y += 15;
            return y + 10 * a.lines(t("covenant.stones"), IN, y, OUT - IN, MUTED) + 9;
        }
        String id = sheet.covenant();
        String road = t("road." + id);
        int share = Math.round(sheet.strength() * 100);
        // Each road writes in its own ink, the one its oath was sworn in.
        int ink = Seals.ink(id);
        Seals.emblem(a, id, IN + 7, y + 6, 17);
        a.text(road, IN + 18, y, 13, ink, false, OUT - IN - 18);
        y += 16;
        int top = y;
        a.text("+" + share + "%", IN, y, 11, GREEN, false, 28);
        y += 10 * a.lines(t("covenant.against", t("covenant.others." + id)), IN + 29, y + 1, OUT - IN - 29, MUTED) + 3;
        a.text("\u2212" + share + "%", IN, y, 11, GREEN, false, 28);
        y += 10 * a.lines(t("covenant.from", t("road.short." + id)), IN + 29, y + 1, OUT - IN - 29, MUTED) + 4;
        if (sheet.strength() >= CovenantRules.STRENGTH_III - 1e-4F) {
            a.text(t("covenant.deepened"), IN, y, 10, INK, true, OUT - IN);
            y += 12;
        }
        if (a.over(IN, top - 16, OUT - IN, y - top + 16)) tip = t("covenant.forsake");
        return y + 6;
    }

    /** The Mark borne and its own measure; nothing at all when there is none. Sanctified follows it. */
    private int mark(PaperArt a, int y) {
        boolean marked = !sheet.mark().isEmpty();
        if (!marked && sheet.sanctified() == 0) return y;
        a.rule(IN, y, OUT - IN, 0xff8f7a64);
        y += 8;
        if (marked) {
            if (!sheet.mark().equals(markSeen)) {
                markSeen = sheet.mark();
                var key = ResourceLocation.tryParse(markSeen);
                markName = key == null ? markSeen : BuiltInRegistries.ITEM.get(key).getDescription().getString();
            }
            a.text(markName, IN, y, 13, INK, false, OUT - IN - 32);
            a.right(t("mark"), OUT, y + 3, 10, MUTED, true, 30);
            y += 16;
            if (sheet.markMax() > 1) {
                a.text(t("mark.fervor"), IN, y, 11, MUTED, true, 50);
                diamonds(a, OUT - 13 * sheet.markMax() + 5, y + 5, sheet.markLevel(), sheet.markMax());
                y += 15;
            } else if (sheet.markMax() == 1) {
                int wait = sheet.markWait() / 20;
                String state = sheet.markLevel() > 0 ? t("mark.may_refuse") : wait > 0
                        ? t("mark.refuses_in", String.format(java.util.Locale.ROOT, "%d:%02d", wait / 60, wait % 60))
                        : t("mark.will_not_refuse");
                a.text(state, IN, y, 10, sheet.markLevel() > 0 ? INK : MUTED, true, OUT - IN);
                y += 14;
            }
        }
        if (sheet.sanctified() > 0) {
            a.text(t("sanctified"), IN, y, 13, INK, false, 80);
            diamonds(a, OUT - 13 * 5 + 5, y + 6, sheet.sanctified(), 5);
            y += 17;
        }
        return y + 4;
    }

    /** Small lozenges in a row, red as far as {@code lit}, as the bestiary marks a bond. */
    private static void diamonds(PaperArt a, int x0, int cy, int lit, int count) {
        for (int i = 0; i < count; i++) {
            boolean on = i < lit;
            int x = x0 + 13 * i;
            for (int d = -4; d <= 4; d++) {
                int w = 4 - Math.abs(d);
                a.g.fill(x - w, cy + d, x + w + 1, cy + d + 1, a.tint(on ? 0xff7c1f1c : 0xff9c8a76));
                if (w > 0) a.g.fill(x - w + 1, cy + d, x + w, cy + d + 1, a.tint(on ? d < 0 ? 0xffd0443c : 0xffb0332e : 0xffdccba8));
            }
        }
    }

    /**
     * The Circle's seal, pressed in red. On the first opening after the Circle rose, the stamp comes down and leaves it
     * there; otherwise it is simply on the page.
     */
    private void seal(PaperArt a, int cx, int cy, int circle) {
        int frame = stamping ? (int) ((Util.getMillis() - opened - STAMP_AT) / STAMP_FRAME_MS) : PaperPiece.STAMP.frames;
        if (frame >= PaperPiece.STAMP_STRIKE) {
            // A fresh impression is darker for a moment.
            float wet = stamping ? 1 - PaperMotion.unit((frame - PaperPiece.STAMP_STRIKE) / 10F) : 0;
            int ink = FastColor.ARGB32.lerp(wet * .7F, RED, 0xff6e1512);
            CircleSeal.draw(a, cx, cy, circle, ink);
        }
        if (stamping && frame >= 0 && frame < PaperPiece.STAMP.frames) {
            // The stamp's face is high on the right of its frame.
            PaperPiece.STAMP.draw(a.g, cx - 62, cy - 30, frame, 1);
        }
        if (a.over(cx - 22, cy - 22, 44, 44)) tip = t("circle." + circle);
    }

    // ---- I. Self: the right-hand sheet, the ledger of sins

    private static final int TALLY_W = 17, TALLY_H = 15, TALLY_ROWS = 9;

    private void ledger(PaperArt a) {
        int center = COLUMN;
        if (sheet.circle() < 2) {
            a.text(t("ledger"), IN, BODY, 13, MUTED, false, 100);
            a.lines(t("ledger.sealed"), IN, BODY + 15, OUT - IN, MUTED);
            return;
        }
        a.text(t("ledger"), IN, BODY, 13, INK, false, 100);
        int y = BODY + 17;
        if (sheet.watched()) {
            a.text(t("ledger.watched"), IN, y, 11, RED, true, OUT - IN);
            y += 15;
        }
        int sins = sheet.sins();
        if (sins == 0) a.lines(t("ledger.empty"), IN, y, OUT - IN, MUTED);
        else {
            int perRow = (OUT - IN) / TALLY_W, fit = perRow * TALLY_ROWS * 5, shown = Math.min(sins, fit);
            for (int i = 0; i < shown; i += 5) {
                int group = i / 5, gx = IN + 2 + group % perRow * TALLY_W, gy = y + group / perRow * TALLY_H;
                tally(a, gx, gy, Math.min(5, shown - i), group);
            }
            int rows = (shown / 5 + (shown % 5 > 0 ? 1 : 0) + perRow - 1) / perRow;
            if (a.over(IN, y, OUT - IN, rows * TALLY_H)) tip = sins == 1 ? t("ledger.sin") : t("ledger.sins", sins);
            y += rows * TALLY_H;
            if (sins > fit) {
                a.centered(t("ledger.more"), center, y + 2, 10, MUTED, true, OUT - IN);
                y += 12;
            }
        }
        angels(a, Math.max(y + 10, 226));
    }

    /** One group of strokes, the fifth across the other four, a little uneven as a hand makes them. */
    private static void tally(PaperArt a, int x, int y, int strokes, int seed) {
        int ink = a.tint(INK);
        for (int i = 0; i < Math.min(4, strokes); i++) {
            int lean = (seed * 7 + i * 3) % 3 == 0 ? 1 : 0, top = y + ((seed + i) % 2);
            a.g.fill(x + i * 3, top, x + i * 3 + 1, top + 6, ink);
            a.g.fill(x + i * 3 + lean, top + 6, x + i * 3 + lean + 1, top + 11, ink);
        }
        if (strokes == 5) for (int k = 0; k < 14; k++) a.g.fill(x - 2 + k, y + 9 - k * 8 / 14, x - 1 + k, y + 10 - k * 8 / 14, ink);
    }

    /** The named angels, once each has come down; a fallen one is struck through. */
    private void angels(PaperArt a, int y) {
        String[] names = {I18n.get("entity.merlins_inferno.gevriel"), I18n.get("entity.merlins_inferno.mikhael")};
        boolean any = false;
        for (int i = 0; i < names.length; i++) {
            if (!sheet.hasDescended(i)) continue;
            if (!any) {
                a.rule(IN, y - 6, OUT - IN, 0xff8f7a64);
                any = true;
            }
            boolean fallen = sheet.hasFallen(i);
            a.text(names[i], IN, y, 11, fallen ? MUTED : RED, !fallen, OUT - IN - 4);
            if (fallen) a.g.fill(IN - 1, y + 4, IN + a.width(names[i], 11, false) + 1, y + 5, a.tint(0xcc38271f));
            else if (sheet.stage() == i) a.right(t("angel.hunts"), OUT, y + 13, 9, MUTED, true, 40);
            y += 22;
        }
    }

    // ---- the head of a chapter's index, and of the pages with nothing yet

    private void chapterHead(PaperArt a, Chapter chapter) {
        int center = PAGE_W / 2;
        a.centered(t("chapter." + chapter.id()), center, 14, 17, INK, false, 200);
        a.centered(t("chapter_number", NUMERALS[chapter.ordinal()]), center, 31, 11, MUTED, true, 160);
        a.rule(IN, 44, PAGE_W - 2 * IN, 0xff8f7a64);
    }

    // ---- VI. Fragments: the fragments read so far, in the order read; one opens over the book

    private void fragments(PaperArt a) {
        int center = PAGE_W / 2;
        chapterHead(a, Chapter.FRAGMENTS);
        var player = Minecraft.getInstance().player;
        var read = player == null ? List.<String>of() : LoreReading.read(player);
        if (read.isEmpty()) {
            a.centered(t("fragments.none"), center, 150, 11, MUTED, true, 200);
            return;
        }
        a.text(t("fragments"), IN, BODY, 13, INK, false, 100);
        a.right(read.size() == 1 ? t("fragments.read_one") : t("fragments.read", read.size()), PAGE_W - IN, BODY + 3, 10, MUTED, true, 60);
        int rows = (PAGE_H - 30 - (BODY + 22)) / LORE_STEP;
        for (int i = 0; i < read.size() && i < 2 * rows; i++) {
            var key = ResourceLocation.tryParse(read.get(i));
            if (key == null || !BuiltInRegistries.ITEM.containsKey(key)) continue;
            var stack = new ItemStack(BuiltInRegistries.ITEM.get(key));
            int x = IN + (i / rows) * HALF, y = BODY + 22 + (i % rows) * LORE_STEP;
            boolean over = a.over(x, y - 2, OUT - IN, LORE_STEP - 2);
            if (over) reading = stack;
            a.g.renderItem(stack, x, y - 1);
            a.text(stack.getHoverName().getString(), x + 21, y + 2, 12, over ? RED : INK, false, OUT - IN - 21);
        }
    }

    // ---- II-V. A chapter's index: filters, then its entries by category

    /**
     * The drawn pages that open a chapter's index: the Trail's, one per Circle, in the Teachings; the sketch of the
     * world's floors in the Atlas.
     */
    private static int trailPages(Chapter chapter) {
        return switch (chapter) {
            case TEACHINGS -> EntryRegistry.trail().circles().size();
            case ATLAS -> EntryRegistry.cosmology().floors().isEmpty() ? 0 : 1;
            default -> 0;
        };
    }

    private void index(PaperArt a, Location at) {
        Map<String, List<Entry>> groups = EntryRegistry.index(at.chapter());
        int trail = trailPages(at.chapter());
        Laid layout = groups.isEmpty() ? null : laid.computeIfAbsent(key("index/" + at.chapter() + "/" + filterKey()),
                k -> lay(IndexPieces.of(groups, IndexPieces.filter(circles, routes, foundOnly)), BOTTOM - INDEX_TOP));
        int total = trail + (layout == null ? 0 : layout.pages.size());
        if (at.page() < trail) {
            if (at.chapter() == Chapter.ATLAS) CosmologyPage.draw(a, PAGE_W, hover);
            else TrailPage.draw(a, PAGE_W, EntryRegistry.trail().circles().get(at.page()), hover);
            folio(a, at.page(), total);
            return;
        }
        chapterHead(a, at.chapter());
        if (layout == null) {
            a.centered(t("unwritten"), PAGE_W / 2, 150, 11, MUTED, true, 200);
            return;
        }
        filters(a);
        if (layout.pieces.isEmpty()) a.centered(t("index.none"), PAGE_W / 2, 150, 11, MUTED, true, 200);
        else pieces(a, layout, at.page() - trail, INDEX_TOP, trail, total);
    }

    /** The filter row: a small seal for each Circle and an emblem for each road, each in its ink when chosen. */
    private void filters(PaperArt a) {
        int y = 50;
        a.text(t("index.circle"), IN, y + 1, 9, MUTED, true, 40);
        int x = IN + a.width(t("index.circle"), 9, true) + 15;
        for (int i = 0; i < 3; i++) {
            boolean over = a.over(x + i * 20 - 9, y - 3, 19, 19);
            if (over) filterOver = i;
            CircleSeal.small(a, x + i * 20, y + 6, i + 1, circles[i] ? over ? 0xff6e1512 : RED : over ? MUTED : 0xffb4a794);
        }
        x += 66;
        a.text(t("index.road"), x, y + 1, 9, MUTED, true, 40);
        x += a.width(t("index.road"), 9, true) + 14;
        for (int i = 0; i < ROUTES.length; i++) {
            boolean on = routes.get(ROUTES[i]), over = a.over(x + i * 18 - 8, y - 2, 17, 17);
            if (over) {
                filterOver = 3 + i;
                tip = t("road." + ROUTES[i]);
            }
            Seals.emblem(a, ROUTES[i], x + i * 18, y + 6, 12, on ? Seals.ink(ROUTES[i]) : over ? MUTED : 0xffb4a794);
        }
        // "all · found", the chosen one in ink.
        String all = t("index.all"), dot = " \u00b7 ", found = t("index.found");
        int right = PAGE_W - IN, fw = a.width(found, 9, true), dw = a.width(dot, 9, true), aw = a.width(all, 9, true);
        boolean overFound = a.over(right - fw, y - 1, fw, 11), overAll = a.over(right - fw - dw - aw, y - 1, aw, 11);
        if (overAll) filterOver = 6;
        if (overFound) filterOver = 7;
        a.text(found, right - fw, y + 1, 9, foundOnly ? INK : overFound ? RED : MUTED, true, 60);
        a.text(dot, right - fw - dw, y + 1, 9, MUTED, true, 20);
        a.text(all, right - fw - dw - aw, y + 1, 9, !foundOnly ? INK : overAll ? RED : MUTED, true, 60);
    }

    private String filterKey() {
        StringBuilder s = new StringBuilder();
        for (boolean c : circles) s.append(c ? '1' : '0');
        for (String r : ROUTES) s.append(routes.get(r) ? '1' : '0');
        s.append(foundOnly ? 'f' : 'a');
        return s.toString();
    }

    // ---- an entry: its head, then its pieces, page by page

    private void entry(PaperArt a, Location at) {
        Entry e = EntryRegistry.get(at.entry());
        if (e == null) {
            index(a, Location.of(at.chapter()));
            return;
        }
        // The trail back up: the chapter (which opens its index) and the category.
        boolean known = Known.found(e);
        String chapter = t("chapter." + e.chapter().id());
        // With no slip over the creature, its class is written after its kind.
        String cls = narrow && known && e.chapter() == Chapter.BESTIARY
                ? BestiaryStage.classOf(dev.zsskayr.merlins_inferno.client.grimmorium.layout.CreaturePieces.creature(e)) : "";
        int x = 45, w = a.width(chapter, 9, true);
        boolean over = a.over(x, 10, w, 11);
        if (over) crumbOver = "chapter";
        a.text(chapter, x, 13, 9, over ? RED : MUTED, true, 120);
        a.text(" \u203a " + (Known.recovered(e) ? t("recovered") : t("category." + e.category()))
                + (cls.isEmpty() ? "" : " \u00b7 " + t("bestiary.class." + cls)), x + w, 13, 9, MUTED, true, 160);
        if (!known) {
            unknown(a, e, x);
            return;
        }
        a.text(I18n.get(e.titleKey()), x, 22, 17, INK, false, 190);
        BuiltInRegistries.ITEM.getOptional(e.icon()).ifPresent(item -> {
            a.g.pose().pushPose();
            a.g.pose().translate(16, 21, 0);
            a.g.pose().scale(1.5F, 1.5F, 1);
            a.g.renderItem(new ItemStack(item), 0, 0);
            a.g.pose().popPose();
            if (a.over(16, 21, 24, 24)) hover.stack = new ItemStack(item);
        });
        if (e.circle() > 0) {
            CircleSeal.small(a, 270, 32, e.circle(), RED);
            if (a.over(261, 23, 19, 19)) tip = t("circle." + e.circle());
        }
        if (!e.route().isEmpty()) {
            Seals.emblem(a, e.route(), 250, 32, 12);
            if (a.over(243, 25, 15, 15)) tip = t("road." + e.route());
        }
        Pen.rule(a, IN, 50, PAGE_W - 2 * IN);
        Laid layout = laid.computeIfAbsent(key("entry/" + e.id()), k -> lay(EntryPieces.of(e, a), BOTTOM - ENTRY_TOP));
        pieces(a, layout, at.page(), ENTRY_TOP, 0, layout.pages.size());
    }

    /** A page not yet found: the shape of its icon in pencil, no name, and a hint if one is written. */
    private void unknown(PaperArt a, Entry e, int x) {
        a.text(t("unknown.title"), x, 22, 17, Pen.PENCIL, true, 190);
        BuiltInRegistries.ITEM.getOptional(e.icon()).ifPresent(item -> {
            a.g.pose().pushPose();
            a.g.pose().translate(16, 21, 0);
            a.g.pose().scale(1.5F, 1.5F, 1);
            a.g.flush();
            RenderSystem.setShaderColor(0, 0, 0, .37F * a.opacity);
            a.g.renderItem(new ItemStack(item), 0, 0);
            a.g.flush();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            a.g.pose().popPose();
        });
        Pen.rule(a, IN, 50, PAGE_W - 2 * IN);
        String hint = e.key("hint");
        int lines = a.lines(I18n.exists(hint) ? I18n.get(hint) : t("unknown.text"), IN, ENTRY_TOP + 4, PAGE_W - 2 * IN, Pen.PENCIL);
        if (e.chapter() != Chapter.BESTIARY) return;
        // A creature not yet seen: a warning, graver for what fights as a boss, and the fields left blank.
        int y = ENTRY_TOP + 4 + lines * 10 + 10;
        boolean boss = !e.category().equals("creatures");
        String beware = I18n.exists(e.key("beware")) ? I18n.get(e.key("beware")) : t(boss ? "bestiary.beware.boss" : "bestiary.beware");
        a.g.fill(IN, y, IN + 1, y + 21, a.tint(RED));
        a.text(t("bestiary.beware.title"), IN + 7, y, 10, RED, true, 200);
        a.text(beware, IN + 7, y + 11, 10, INK, true, PAGE_W - 2 * IN - 8);
        y += 34;
        for (String field : new String[] {"nature", "habitat", "rewards"}) {
            a.text(t("bestiary." + field), IN, y, 12, Pen.PENCIL, false, 100);
            a.text(t("bestiary.unknown"), IN + 110, y + 2, 10, Pen.PENCIL, true, 120);
            y += 16;
        }
    }

    /** Laid-out pages are kept until the language or the entries change. */
    private String key(String what) {
        return what + "@" + Minecraft.getInstance().options.languageCode + "#" + EntryRegistry.generation() + "~" + Known.generation();
    }

    private static Laid lay(List<Piece> pieces, int height) {
        List<Paginator.Size> sizes = new ArrayList<>();
        for (Piece p : pieces) sizes.add(new Paginator.Size(p.height(), p.keepWithNext(), p.breakBefore()));
        return new Laid(pieces, Paginator.paginate(sizes, height));
    }

    /** One page of laid-out pieces; its folio counts {@code before} pages ahead of them, out of {@code total}. */
    private void pieces(PaperArt a, Laid layout, int page, int top, int before, int total) {
        page = Mth.clamp(page, 0, layout.pages.size() - 1);
        int[] range = layout.pages.get(page);
        int y = top;
        for (int i = range[0]; i < range[1]; i++) {
            Piece p = layout.pieces.get(i);
            p.draw(a, IN, y, hover);
            y += p.height();
        }
        folio(a, before + page, total);
    }

    /** "ii / iv", at the foot of the sheet. */
    private void folio(PaperArt a, int page, int pages) {
        a.centered(roman(page + 1).toLowerCase(java.util.Locale.ROOT) + " / " + roman(pages).toLowerCase(java.util.Locale.ROOT),
                PAGE_W / 2, FOLIO, 9, MUTED, true, 80);
    }

    private static String roman(int n) {
        String[] r = {"M", "CM", "D", "CD", "C", "XC", "L", "XL", "X", "IX", "V", "IV", "I"};
        int[] v = {1000, 900, 500, 400, 100, 90, 50, 40, 10, 9, 5, 4, 1};
        StringBuilder s = new StringBuilder();
        for (int i = 0; i < v.length; i++) while (n >= v[i]) {
            s.append(r[i]);
            n -= v[i];
        }
        return s.toString();
    }

    /** How many pages what is at {@code at} runs to, once it has been drawn. */
    private int pages(Location at) {
        String key = at.index() ? key("index/" + at.chapter() + "/" + filterKey()) : key("entry/" + at.entry());
        Laid layout = laid.get(key);
        int trail = at.index() ? trailPages(at.chapter()) : 0;
        return layout == null ? Math.max(1, trail) : trail + layout.pages.size();
    }

    /** The page of the open entry a lesson's step begins on. */
    private int stepPage(int step) {
        Laid layout = laid.get(key("entry/" + next.entry()));
        if (layout == null) return -1;
        for (int page = 0; page < layout.pages.size(); page++) {
            int[] range = layout.pages.get(page);
            for (int i = range[0]; i < range[1]; i++)
                if (layout.pieces.get(i) instanceof dev.zsskayr.merlins_inferno.client.grimmorium.layout.LessonPieces.Step s && s.index == step)
                    return page;
        }
        return -1;
    }

    // ---- the search strip: a banner cut low over the sheet's head, the finds on a plate beneath

    private void searchStrip(PaperArt a) {
        resultOver = -1;
        int x = (PAGE_W - PaperPiece.BANNER.width) / 2, y = 14;
        PaperPiece.BANNER.drawTall(a.g, x, y, 44, 1);
        a.text(t("search"), x + 28, y + 15, 9, MUTED, true, 60);
        String q = search.query();
        a.text(q, x + 64, y + 12, 14, INK, false, 170);
        int w = Math.min(170, a.width(q, 14, false));
        if ((Util.getMillis() / 500) % 2 == 0) a.g.fill(x + 64 + w + 1, y + 13, x + 65 + w + 1, y + 27, a.tint(INK));
        a.right(t("search.close"), x + PaperPiece.BANNER.width - 28, y + 15, 9, MUTED, true, 80);
        List<Entry> found = search.found();
        if (q.isBlank()) return;
        int rows = Math.max(1, found.size()), h = 32 + rows * 20;
        int py = y + 40;
        PaperPiece.PLATE.drawTall(a.g, (PAGE_W - PaperPiece.PLATE.width) / 2, py, h, 1);
        if (found.isEmpty()) {
            a.centered(t("search.none"), PAGE_W / 2, py + 18, 10, MUTED, true, 240);
            return;
        }
        Chapter last = null;
        for (int i = 0; i < found.size(); i++) {
            Entry e = found.get(i);
            int ry = py + 16 + i * 20;
            if (a.over(30, ry - 3, PAGE_W - 60, 19)) resultOver = i;
            boolean chosen = i == search.chosen();
            if (chosen) PaperPiece.highlight(a.g, 26, ry - 4, PAGE_W - 52, 20, 1);
            BuiltInRegistries.ITEM.getOptional(e.icon()).ifPresent(item -> a.g.renderItem(new ItemStack(item), 32, ry - 2));
            a.text(I18n.get(e.titleKey()), 54, ry + 1, 12, chosen ? RED : INK, false, 150);
            if (e.chapter() != last) a.right(t("chapter." + e.chapter().id()), PAGE_W - 32, ry + 3, 9, MUTED, true, 70);
            last = e.chapter();
        }
    }

    // ---- moving about

    /** Opens a place, remembering where the book was; a chapter is a full swap of the sheets, the rest a quick one. */
    private void go(Location to, boolean remember) {
        to = valid(to);
        if (to.equals(next)) return;
        if (to.entry() != null) {
            Entry e = EntryRegistry.get(to.entry());
            if (e != null && Known.found(e)) Unread.open(e.id());
        }
        if (remember) history.left(next);
        if (here.equals(next) && turning() < 0) {
            turned = Util.getMillis();
            from = here;
            boolean chapter = to.chapter() != here.chapter();
            turnMs = chapter ? CHAPTER_TURN_MS : PAGE_TURN_MS;
            side = chapter ? onLeft(to.chapter().ordinal()) ? -1 : 1 : to.page() < here.page() && to.entry() == here.entry() ? -1 : 1;
            rustle(chapter ? 1.1F : 1.25F);
        }
        next = to;
    }

    private void chapter(int i) {
        if (i < 0 || i >= CHAPTERS.length) return;
        go(Location.of(CHAPTERS[i]), true);
    }

    private void open(ResourceLocation id) {
        Entry e = EntryRegistry.get(id);
        if (e != null && openable(e)) go(Location.of(e), true);
    }

    /** Another page of the same entry or index, which is not remembered as a step. */
    private void turnPage(int by) {
        if (next.chapter() == Chapter.SELF || next.chapter() == Chapter.FRAGMENTS) return;
        int to = next.page() + by;
        if (to < 0 || to >= pages(next)) return;
        go(next.page(to), false);
    }

    private void back() {
        Location to = history.back(next);
        if (to != null) go(to, false);
    }

    /**
     * Escape steps back before it closes the book: a later page of an index goes to its first, an entry to where it was
     * opened from, or to its chapter's index when nothing is remembered. Only a chapter's first page, the reader's own
     * sheet and the Fragments let the book close. False when there is nowhere to go back to.
     */
    private boolean up() {
        if (next.chapter() == Chapter.SELF || next.chapter() == Chapter.FRAGMENTS) return false;
        if (next.index()) {
            if (next.page() == 0) return false;
            go(next.page(0), false);
            return true;
        }
        Location to = history.back(next);
        go(to != null ? to : Location.of(next.chapter()), false);
        return true;
    }

    private void forward() {
        Location to = history.forward(next);
        if (to != null) go(to, false);
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (closing != 0) return true;
        if (button == GLFW.GLFW_MOUSE_BUTTON_4) {
            back();
            return true;
        }
        if (button == GLFW.GLFW_MOUSE_BUTTON_5) {
            forward();
            return true;
        }
        if (button != 0) return super.mouseClicked(x, y, button);
        if (search != null) {
            if (resultOver >= 0) {
                search.choose(resultOver);
                openChoice();
            } else search = null;
            return true;
        }
        if (reading != null && here.chapter() == Chapter.FRAGMENTS) {
            LoreFragmentScreen.open(reading, this);
            return true;
        }
        int tab = tab(art(null, sheetLeft(), x, y));
        if (tab >= 0) {
            chapter(tab);
            return true;
        }
        if (shift > .5F && staged(here)) {
            List<Entry> all = creatures();
            boolean onList = onRoster(x, y);
            if (narrow && !listOut && onList) {
                listOut = true;
                rustle(1.4F);
                return true;
            }
            if (roster.over != null) {
                showCreature(roster.over);
                listOut = false;
                rustle(1.4F);
                return true;
            }
            if (listOut) {
                // The list's own mark puts it back, and so does anything done outside it.
                double lx = (x - rosterLeft()) / scale, ly = (y - rosterTop()) / scale;
                if (!onList || lx >= 9 && lx < 29 && ly >= 20 && ly < 40) {
                    listOut = false;
                    rustle(1.25F);
                }
                if (onList) return true;
            }
            int arrow = stage.arrowAt(x, y), dot = stage.dotAt(x, y);
            if (arrow != 0 && !all.isEmpty()) {
                int at = here.index() ? (arrow > 0 ? -1 : 0) : all.indexOf(EntryRegistry.get(here.entry()));
                showCreature(all.get(Math.floorMod(at + arrow, all.size())));
                return true;
            }
            if (dot >= 0 && dot < all.size()) {
                showCreature(all.get(dot));
                return true;
            }
            if (onStage(x, y) && !here.index()) {
                long now = Util.getMillis();
                if (now - lastClick < 300) stage.reset();
                lastClick = now;
                stageHeld = true;
                return true;
            }
        }
        if (filterOver >= 0) {
            if (filterOver < 3) circles[filterOver] = !circles[filterOver];
            else if (filterOver < 6) routes.merge(ROUTES[filterOver - 3], true, (a, b) -> !a);
            else foundOnly = filterOver == 7;
            go(next.page(0), false);
            rustle(1.4F);
            return true;
        }
        if ("chapter".equals(crumbOver)) {
            chapter(here.chapter().ordinal());
            return true;
        }
        if (hover.widget != null && hover.widget.click()) {
            held = hover.widget;
            return true;
        }
        if (hover.step >= 0 && !next.index()) {
            int page = stepPage(hover.step);
            if (page >= 0) go(next.page(page), false);
            return true;
        }
        if (hover.link != null) {
            open(hover.link);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    /** What on the page took the last click, and so takes the drag that follows it. */
    private Hover.Widget held;

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (stageHeld && button == 0) {
            stage.turn(dx, dy);
            return true;
        }
        if (held != null && button == 0) {
            held.drag(dx / scale, dy / scale);
            return true;
        }
        return super.mouseDragged(x, y, button, dx, dy);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (button == 0) {
            held = null;
            stageHeld = false;
        }
        return super.mouseReleased(x, y, button);
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (search == null && onStage(x, y) && staged(here) && !here.index()) {
            stage.zoom(dy);
            return true;
        }
        if (search == null && hover.widget != null && hover.widget.scroll(dy)) return true;
        if (search != null) search.move(dy > 0 ? -1 : 1);
        else if (dy != 0) turnPage(dy > 0 ? -1 : 1);
        return true;
    }

    @Override public boolean charTyped(char c, int mods) {
        if (closing != 0) return false;
        if (search != null) {
            if (c >= ' ' && c != 127) search.type(c);
            return true;
        }
        if (Character.isLetter(c)) {
            search = new Search();
            search.type(c);
            return true;
        }
        return super.charTyped(c, mods);
    }

    private void openChoice() {
        Entry e = search.choice();
        search = null;
        if (e != null) open(e.id());
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (search != null) {
            switch (key) {
                case GLFW.GLFW_KEY_ESCAPE -> search = null;
                case GLFW.GLFW_KEY_BACKSPACE -> {
                    if (search.query().isEmpty()) search = null;
                    else search.erase();
                }
                case GLFW.GLFW_KEY_ENTER, GLFW.GLFW_KEY_KP_ENTER -> openChoice();
                case GLFW.GLFW_KEY_DOWN -> search.move(1);
                case GLFW.GLFW_KEY_UP -> search.move(-1);
                default -> {}
            }
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && closing == 0 && listOut) {
            listOut = false;
            rustle(1.25F);
            return true;
        }
        if (key == GLFW.GLFW_KEY_ESCAPE && closing == 0 && up()) return true;
        boolean paged = !next.index() || pages(next) > 1;
        if (key >= GLFW.GLFW_KEY_1 && key < GLFW.GLFW_KEY_1 + CHAPTERS.length) chapter(key - GLFW.GLFW_KEY_1);
        else if (key == GLFW.GLFW_KEY_BACKSPACE) back();
        else if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_PAGE_DOWN) {
            if (paged && next.chapter().written()) turnPage(1);
            else chapter(next.chapter().ordinal() + 1);
        } else if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_PAGE_UP) {
            if (paged && next.chapter().written() && next.page() > 0) turnPage(-1);
            else if (!next.index()) back();
            else chapter(next.chapter().ordinal() - 1);
        } else if (key == GLFW.GLFW_KEY_DOWN) chapter(next.chapter().ordinal() + 1);
        else if (key == GLFW.GLFW_KEY_UP) chapter(next.chapter().ordinal() - 1);
        else return super.keyPressed(key, scan, mods);
        return true;
    }
}
