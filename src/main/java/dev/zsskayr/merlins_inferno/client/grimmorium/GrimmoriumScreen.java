package dev.zsskayr.merlins_inferno.client.grimmorium;

import com.mojang.math.Axis;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.covenant.CovenantRules;
import dev.zsskayr.merlins_inferno.client.covenant.CovenantScreen;
import dev.zsskayr.merlins_inferno.event.RouteHome.Route;
import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import dev.zsskayr.merlins_inferno.client.LoreFragmentScreen;
import dev.zsskayr.merlins_inferno.grimmorium.LoreReading;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.world.item.ItemStack;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.grimmorium.GrimmoriumNetwork;
import dev.zsskayr.merlins_inferno.grimmorium.GrimmoriumSheet;
import java.util.Locale;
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
 * The Grimmorium, held open over the world: one wide sheet in the bestiary's hand, headed across its width and written
 * below in two columns, with bookmarks out of both edges: the chapters most turned to on the left, the rest on the right. The first chapter is the reader's own sheet, written from
 * what the server sent ({@link GrimmoriumSheet}); the book works nothing out for itself.
 */
public final class GrimmoriumScreen extends Screen {
    private static final int PAGE_W = PaperPiece.SHEET.width, PAGE_H = PaperPiece.SHEET.height;
    /** The window the sheet and its bookmarks need at full size; a smaller one shrinks them, a larger one never grows them. */
    private static final float NEED_W = 480, NEED_H = 336;
    /** Written between these columns in each half of the sheet; the right half is the same, moved over by {@link #HALF}. */
    private static final int IN = 13, OUT = 139, HALF = 144, COLUMN = (IN + OUT) / 2;
    /** Where the two columns begin, under the heading that spans the sheet. */
    private static final int BODY = 54;
    /** The sheets rise together, then are squared up; on closing they are gathered into one pile, then dropped. */
    private static final float SHEETS_AT = 120, SHEET_MS = 460, SETTLE_AT = 430, SETTLE_MS = 300, GATHER_MS = 200, FALL_MS = 260;
    private static final float TAGS_AT = 760, TAG_MS = 320, CLOSE_MS = GATHER_MS + FALL_MS,
            TURN_MS = 640, AWAY_MS = TURN_MS / 2, DIM_MS = 300;
    /** The stamp comes down once the sheets have settled, one frame every so often. */
    private static final float STAMP_AT = 900, STAMP_FRAME_MS = 55;
    private static final int CREAM = 0xfff3e6c8;
    private static final int TAB_Y = 80, TAB_STEP = 25, TAB_H = 21;
    /** How many chapters hang from the left edge; the rest hang from the right. */
    private static final int ON_LEFT = 4;
    /** The Lore chapter, and the height of each fragment in its list. */
    private static final int LORE = 5, LORE_STEP = 22;
    /** Asks for a fresh sheet this often, in ticks, while open. */
    private static final int REFRESH_TICKS = 40;
    private static final String[] CHAPTERS = {"Self", "Circles", "Roads", "Bestiary", "Codex", "Lore", "Primer"};
    private static final String[] NUMERALS = {"I", "II", "III", "IV", "V", "VI", "VII"};
    private static final ResourceLocation[] MARKS = new ResourceLocation[CHAPTERS.length];
    static {
        for (int i = 0; i < CHAPTERS.length; i++)
            MARKS[i] = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/grimmorium/marks/" + CHAPTERS[i].toLowerCase() + ".png");
    }
    private static final String[] CIRCLES = {"The First Circle", "The Second Circle", "The Third Circle"};

    private GrimmoriumSheet sheet;
    private final boolean stamping;
    private final long opened = Util.getMillis();
    private long turned, closing, lastFrame;
    private boolean rustled;
    private int ticks;
    private float scale, leftX, topY;
    private final float[] tabs = new float[CHAPTERS.length];
    private int page, next, from;
    /** The side the chapter turned to is drawn out from: -1 left, 1 right, by where its bookmark is. */
    private int side = -1;
    private String tip;
    /** The fragment under the pointer in the Lore chapter, opened by a click. */
    private ItemStack reading;
    /** The reader's name and the Mark's, read once. */
    private final String reader;
    private String markName = "";
    private String markSeen;

    private GrimmoriumScreen(GrimmoriumSheet sheet) {
        super(Component.translatable("item.merlins_inferno.grimmorium"));
        this.sheet = sheet;
        this.stamping = sheet.freshCircle() && PaperMotion.weight() > 0;
        var player = Minecraft.getInstance().player;
        reader = player == null ? "" : player.getGameProfile().getName();
    }

    /** From the server: opens the book, or brings an open one up to date. */
    public static void receive(GrimmoriumSheet sheet, boolean open) {
        var mc = Minecraft.getInstance();
        if (open) mc.setScreen(new GrimmoriumScreen(sheet));
        else if (mc.screen instanceof GrimmoriumScreen book) book.sheet = sheet;
    }

    @Override protected void init() {
        scale = Math.min(1F, Math.min(width / NEED_W, height / NEED_H));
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
        if (++ticks % REFRESH_TICKS == 0) PacketDistributor.sendToServer(new GrimmoriumNetwork.Refresh());
    }

    @Override public void onClose() {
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
        g.pose().translate(leftX + dx, topY + dy, 0);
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
     * It is written with {@code chapter}, or left bare when that is -1.
     */
    private void sheet(GuiGraphics g, float k, float arc, float degrees, int chapter, PaperArt a, float askew, float gather, float lift) {
        float dx = Mth.lerp(k, 11 * askew, -14 * askew + 6 * gather - 4), dy = Mth.lerp(k, 9 * askew, 3 * gather + 3);
        float turn = Mth.lerp(k, 2.4F * askew + 0.8F * gather, -3.2F * askew - 1.4F * gather - 2.2F);
        g.pose().pushPose();
        place(g, dx * scale + arc * PAGE_W * .34F * scale, lift + dy * scale + Math.abs(arc) * 6 * scale, turn + degrees);
        PaperPiece.SHEET.drawTall(g, 0, 0, PAGE_H, Mth.lerp(k, 1, BENEATH), 1);
        if (chapter >= 0) {
            int shown = page;
            page = chapter;
            if (page == 0) self(a);
            else if (page == LORE) lore(a);
            else chapter(a);
            page = shown;
        }
        g.pose().popPose();
    }

    /** How far a page turn has gone, 0 to 1, or -1 when none is under way. */
    private float turning() {
        float weight = PaperMotion.weight();
        if (turned == 0 || weight == 0) return -1;
        float t = (Util.getMillis() - turned) / (TURN_MS * weight);
        return t >= 1 ? -1 : Math.max(0, t);
    }

    // ---- drawing

    @Override public void renderBackground(GuiGraphics g, int x, int y, float dt) {}

    @Override public void render(GuiGraphics g, int x, int y, float dt) {
        long now = Util.getMillis();
        float weight = PaperMotion.weight();
        tip = null;
        dim(g);

        float ms = Math.min(100, now - lastFrame);
        lastFrame = now;
        var left = art(g, leftX, x, y);
        for (int i = 0; i < tabs.length; i++) {
            int length = page == i ? 84 : tab(left) == i ? 44 : 38;
            float shown = PaperMotion.out(since(TAGS_AT + 60 * (onLeft(i) ? i : i - ON_LEFT), TAG_MS)) * (1 - gathered())
                    * (1 - (turning() < 0 ? 0 : (float) Math.sin(Math.PI * turning())));
            tabs[i] = weight == 0 ? length : Mth.lerp(1 - (float) Math.exp(-ms / 55), tabs[i], length * shown);
        }
        if (page != next && (weight == 0 || now - turned >= AWAY_MS * weight)) {
            page = next;
            for (int i = 0; i < tabs.length; i++) tabs[i] = page == i ? 84 : 38;
        }

        // Both sheets rise together from below, a little askew, and are squared up as by a hand once they are in place.
        // On closing they are pushed together into one pile, which then drops away. Turning to another chapter draws
        // the two apart, the written one to the right and the one beneath to the left, and puts them back the other
        // way round: the sheet that was beneath comes up on top with the new chapter on it.
        float rise = weight == 0 ? 1 : PaperMotion.out(since(SHEETS_AT, SHEET_MS));
        float askew = weight == 0 ? 0 : 1 - PaperMotion.out(since(SETTLE_AT, SETTLE_MS));
        float gather = gathered(), below = height - topY + 24 * scale;
        float lift = below * (1 - rise) + below * fallen();
        // The bookmarks lie under both sheets, out from the pile once it has settled; they are drawn in while the sheets
        // trade places and come out again when they are put back.
        g.pose().pushPose();
        place(g, 11 * askew * scale, lift + 9 * askew * scale, 2.4F * askew + 0.8F * gather);
        tabs(left);
        g.pose().popPose();
        reading = null;
        float turn = turning();
        if (turn < 0) {
            sheet(g, 1, 0, 0, -1, null, askew, gather, lift);
            sheet(g, 0, 0, 0, page, left, askew, gather, lift);
        } else {
            // A real swap: the sheet beneath, already written with the chapter turned to, is drawn out on its bookmark's
            // side and laid on top, brightening as it comes; the one on top goes out the other way and settles beneath.
            float e = turn * turn * (3 - 2 * turn), arc = (float) Math.sin(Math.PI * turn);
            var dead = art(g, leftX, -1e4, -1e4);
            if (turn < .5F) {
                sheet(g, 1 - e, side * arc, side * 2.4F * arc, next, dead, askew, gather, lift);
                sheet(g, e, -side * arc, -side * 2.4F * arc, from, dead, askew, gather, lift);
            } else {
                sheet(g, e, -side * arc, -side * 2.4F * arc, from, dead, askew, gather, lift);
                sheet(g, 1 - e, side * arc, side * 2.4F * arc, next, dead, askew, gather, lift);
            }
        }

        if (closing == 0 && tip != null) g.renderTooltip(font, Component.literal(tip), x, y);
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

    private static boolean onLeft(int i) { return i < ON_LEFT; }

    private static int tabY(int i) { return TAB_Y + (onLeft(i) ? i : i - ON_LEFT) * TAB_STEP; }

    private void tabs(PaperArt a) {
        int hovered = tab(a);
        for (int i = 0; i < CHAPTERS.length; i++) {
            boolean active = page == i, left = onLeft(i);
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
            if (length > 30) a.icon(MARKS[i], mark, y + TAB_H / 2, 16, color);
            if (active && length > 78) {
                if (left) a.text(CHAPTERS[i], 44 - length, y + 6, 11, CREAM, false, 40);
                else a.right(CHAPTERS[i], PAGE_W + length - 44, y + 6, 11, CREAM, false, 40);
            }
            if (hovered == i && !active) tip = CHAPTERS[i];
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
        a.centered(CIRCLES[circle - 1], PAGE_W / 2, 14, 17, RED, false, 200);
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
            a.text("Covenant", IN, y, 13, MUTED, false, 100);
            y += 15;
            return y + 10 * a.lines("No oath can be sworn before the Second Circle.", IN, y, OUT - IN, MUTED) + 9;
        }
        if (!sheet.sworn()) {
            a.icon(emblem("none"), IN + 7, y + 6, 16, MUTED);
            a.text("Unsworn", IN + 18, y, 13, INK, false, 82);
            a.right("Covenant", OUT, y + 3, 10, MUTED, true, 48);
            y += 15;
            return y + 10 * a.lines("Covenant Stones keep the three oaths. One may be sworn.", IN, y, OUT - IN, MUTED) + 9;
        }
        String road = road(sheet.covenant());
        int share = Math.round(sheet.strength() * 100);
        // Each road writes in its own ink, the one its oath was sworn in.
        int ink = ink(sheet.covenant());
        a.icon(emblem(sheet.covenant()), IN + 7, y + 6, 16, ink);
        a.text(road, IN + 18, y, 13, ink, false, OUT - IN - 18);
        y += 16;
        String others = switch (sheet.covenant()) {
            case "infernal" -> "Mundane and Angelic";
            case "mundane" -> "Infernal and Angelic";
            default -> "Infernal and Mundane";
        };
        int top = y;
        a.text("+" + share + "%", IN, y, 11, GREEN, false, 28);
        y += 10 * a.lines("against the " + others + " roads", IN + 29, y + 1, OUT - IN - 29, MUTED) + 3;
        a.text("\u2212" + share + "%", IN, y, 11, GREEN, false, 28);
        y += 10 * a.lines("from the " + road.replace("The ", ""), IN + 29, y + 1, OUT - IN - 29, MUTED) + 4;
        if (sheet.strength() >= CovenantRules.STRENGTH_III - 1e-4F) {
            a.text("The oath has deepened.", IN, y, 10, INK, true, OUT - IN);
            y += 12;
        }
        if (a.over(IN, top - 16, OUT - IN, y - top + 16)) tip = "A Scroll of Forsaken Oath breaks it";
        return y + 6;
    }

    /** The Covenant session's 16px silhouette for a road, or for none; drawn tinted. */
    private static ResourceLocation emblem(String id) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/covenant/emblem_" + id + ".png");
    }

    private static int ink(String id) {
        for (var route : Route.values()) if (route.id.equals(id)) return CovenantScreen.ink(route);
        return RED;
    }

    private static String road(String id) {
        return switch (id) {
            case "infernal" -> "The Infernal Road";
            case "mundane" -> "The Mundane Road";
            default -> "The Angelic Road";
        };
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
            a.right("Mark", OUT, y + 3, 10, MUTED, true, 30);
            y += 16;
            if (sheet.markMax() > 1) {
                a.text("Fervor", IN, y, 11, MUTED, true, 50);
                diamonds(a, OUT - 13 * sheet.markMax() + 5, y + 5, sheet.markLevel(), sheet.markMax());
                y += 15;
            } else if (sheet.markMax() == 1) {
                int wait = sheet.markWait() / 20;
                String state = sheet.markLevel() > 0 ? "Death may be refused" : wait > 0
                        ? String.format(Locale.ROOT, "Refuses death again in %d:%02d", wait / 60, wait % 60) : "Death will not be refused";
                a.text(state, IN, y, 10, sheet.markLevel() > 0 ? INK : MUTED, true, OUT - IN);
                y += 14;
            }
        }
        if (sheet.sanctified() > 0) {
            a.text("Sanctified", IN, y, 13, INK, false, 80);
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
        if (a.over(cx - 22, cy - 22, 44, 44)) tip = CIRCLES[circle - 1];
    }

    // ---- I. Self: the right-hand sheet, the ledger of sins

    private static final int TALLY_W = 17, TALLY_H = 15, TALLY_ROWS = 9;

    private void ledger(PaperArt a) {
        int center = COLUMN;
        if (sheet.circle() < 2) {
            a.text("Ledger", IN, BODY, 13, MUTED, false, 100);
            a.lines("These pages are still sealed.", IN, BODY + 15, OUT - IN, MUTED);
            return;
        }
        a.text("Ledger", IN, BODY, 13, INK, false, 100);
        int y = BODY + 17;
        if (sheet.watched()) {
            a.text("Heaven has taken notice.", IN, y, 11, RED, true, OUT - IN);
            y += 15;
        }
        int sins = sheet.sins();
        if (sins == 0) a.lines("Nothing is written here yet.", IN, y, OUT - IN, MUTED);
        else {
            int perRow = (OUT - IN) / TALLY_W, fit = perRow * TALLY_ROWS * 5, shown = Math.min(sins, fit);
            for (int i = 0; i < shown; i += 5) {
                int group = i / 5, gx = IN + 2 + group % perRow * TALLY_W, gy = y + group / perRow * TALLY_H;
                tally(a, gx, gy, Math.min(5, shown - i), group);
            }
            int rows = (shown / 5 + (shown % 5 > 0 ? 1 : 0) + perRow - 1) / perRow;
            if (a.over(IN, y, OUT - IN, rows * TALLY_H)) tip = sins + (sins == 1 ? " sin" : " sins");
            y += rows * TALLY_H;
            if (sins > fit) {
                a.centered("\u2026and more than the page holds.", center, y + 2, 10, MUTED, true, OUT - IN);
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
        String[] names = {"Gevri'el, the Messenger", "M\u00eekha'el, the Unanswered"};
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
            else if (sheet.stage() == i) a.right("hunts", OUT, y + 13, 9, MUTED, true, 40);
            y += 22;
        }
    }

    // ---- the chapters still to be bound

    // ---- VI. Lore: the fragments read so far, in the order read; one opens over the book

    private void lore(PaperArt a) {
        int center = PAGE_W / 2;
        a.centered(CHAPTERS[LORE], center, 14, 17, INK, false, 200);
        a.centered("Chapter " + NUMERALS[LORE], center, 31, 11, MUTED, true, 160);
        a.rule(IN, 44, PAGE_W - 2 * IN, 0xff8f7a64);
        var player = Minecraft.getInstance().player;
        var read = player == null ? java.util.List.<String>of() : LoreReading.read(player);
        if (read.isEmpty()) {
            a.centered("No fragment has been read.", center, 150, 11, MUTED, true, 200);
            return;
        }
        a.text("Fragments", IN, BODY, 13, INK, false, 100);
        a.right(read.size() == 1 ? "1 read" : read.size() + " read", PAGE_W - IN, BODY + 3, 10, MUTED, true, 60);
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

    private void chapter(PaperArt a) {
        int center = PAGE_W / 2;
        a.centered(CHAPTERS[page], center, 14, 17, INK, false, 200);
        a.centered("Chapter " + NUMERALS[page], center, 31, 11, MUTED, true, 160);
        a.rule(IN, 44, PAGE_W - 2 * IN, 0xff8f7a64);
        a.centered("These pages are not yet written.", center, 150, 11, MUTED, true, 200);
    }

    // ---- input

    private void navigate(int chapter) {
        if (chapter == next || chapter < 0 || chapter >= CHAPTERS.length) return;
        if (page == next && turning() < 0) {
            turned = Util.getMillis();
            from = page;
            side = onLeft(chapter) ? -1 : 1;
            rustle(1.1F);
        }
        next = chapter;
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (closing != 0) return true;
        if (reading != null && button == 0 && page == LORE) {
            LoreFragmentScreen.open(reading, this);
            return true;
        }
        int tab = tab(art(null, leftX, x, y));
        if (tab >= 0 && button == 0) {
            navigate(tab);
            return true;
        }
        return super.mouseClicked(x, y, button);
    }

    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (key >= GLFW.GLFW_KEY_1 && key < GLFW.GLFW_KEY_1 + CHAPTERS.length) navigate(key - GLFW.GLFW_KEY_1);
        else if (key == GLFW.GLFW_KEY_RIGHT || key == GLFW.GLFW_KEY_DOWN) navigate(next + 1);
        else if (key == GLFW.GLFW_KEY_LEFT || key == GLFW.GLFW_KEY_UP) navigate(next - 1);
        else return super.keyPressed(key, scan, mods);
        return true;
    }
}
