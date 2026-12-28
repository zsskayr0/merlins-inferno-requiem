package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;

import dev.zsskayr.merlins_inferno.client.inspection.InspectionCamera;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Trait;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAttack;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeEffort;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeTuning;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernAge;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTack;
import dev.zsskayr.merlins_inferno.entity.wyvern.CallKind;
import dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu;
import dev.zsskayr.merlins_inferno.network.HydeFeedPayload;
import dev.zsskayr.merlins_inferno.network.HydeHuntingPayload;
import dev.zsskayr.merlins_inferno.network.ProfileRequest;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A creature's page in the bestiary, laid over the creature itself: {@link InspectionCamera} frames it in the world and two
 * stacks of paper come in from the sides. Left, who it is, over three pages. Right, its gear and the player's inventory,
 * always there. The world between them turns and zooms the view.
 */
public final class CreatureProfileScreen extends AbstractContainerScreen<CreatureProfileMenu> {
    private static final int LEFT_W = Paper.LEFT_FRONT.width, LEFT_H = Paper.LEFT_FRONT.height,
            RIGHT_W = Paper.RIGHT_FRONT.width, RIGHT_H = Paper.RIGHT_FRONT.height;
    /** The window the sheets need at full size, the creature's share included. */
    private static final float NEED_W = 560, NEED_H = 336;
    /** In a wide window the sheets stand this far apart at most, so the creature is not left alone in the middle. */
    private static final int EDGE = 18, WIDEST = 900;
    /** Written between these columns on the left-hand sheet. */
    private static final int IN = 13, OUT = 151, PALE = 0xffa8967e;
    /** When each thing starts, in milliseconds from opening: the sheets wait for the camera to be on its way. */
    private static final float SHEETS_AT = 220, SHEET_MS = 420, TAGS_AT = 640, TAG_MS = 220,
            CLOSE_MS = 200;
    /** Changing pages: the sheet is drawn out of the window and another comes back. */
    /** A page turn: the two left-hand sheets trade places, the one beneath already written with the page turned to. */
    private static final float TURN_MS = 640, AWAY_MS = TURN_MS / 2, BENEATH = .8F;
    private static final String[] TABS = {"Profile", "Attributes", "Behavior", "Temperament", "Ties", "Lineage"};
    /** Only for one whose temperament is made of scales, and shown before its behaviour. */
    private static final int TEMPERAMENT = 3, TIES = 4, LINEAGE = 5;
    private static final int[] ORDER = {0, 1, TIES, LINEAGE, 2}, WITH_SCALES = {0, 1, TEMPERAMENT, TIES, LINEAGE, 2},
            /* what there is of one that is not the player's */ GUEST = {0, 1, LINEAGE}, GUEST_WITH_SCALES = {0, 1, TEMPERAMENT, LINEAGE};
    /** Written on the bookmarks: the page's own colour. */
    private static final int CREAM = 0xfff3e6c8;
    /** The bookmarks: low on the sheet, clear of the creature's face, and either side of a tear in its edge. */
    private static final int TAB_END = 301, TAB_STEP = 25, TAB_H = 21;

    /** The right-hand sheet's, by what the menu calls them: from the top its load, if it carries one, which it opens on; its gear; and set apart from them the way out to the player's own screen. */
    private static final String[] GEAR = {"Equipment", "Pack", "Inventory"};
    private static final int[] GEAR_Y = {123, 98, 156};
    private static final int INVENTORY = 2;
    private static final ResourceLocation SEAT = mark("seat"), CHEST = mark("chest");
    private static ResourceLocation mark(String name) {
        return ResourceLocation.fromNamespaceAndPath(dev.zsskayr.merlins_inferno.Merlins_inferno.MODID, "textures/gui/creature_profile/" + name + ".png");
    }

    private final float[] gear = new float[GEAR.length];
    /** What the right-hand sheet shows, and how much taller it is for that by now. The player's slots stay where they are; its head rises. */
    private int sheet = CreatureProfileMenu.GEAR;
    private float grown;

    private final MountMotion motion = new MountMotion();
    private final long opened = Util.getMillis();
    private long turned, closing;
    private int from;
    private boolean inspecting;
    /** Size of the sheets, where each one's corner is on the window, and their shared top lines. */
    private float scale, leftX, leftY, rightX, rightY;
    private final float[] tabs = new float[TABS.length];
    private long lastFrame;
    private String tip;
    /** A reading's sources; wins over {@link #tip}. */
    private List<Component> tipLines;
    private final boolean[] equipped = new boolean[2];
    private final long[] equipTime = new long[2];
    /** The page on the sheet, and the one it is to come back with. */
    private int page, next;
    private String editing;
    /** The journeys of one that finds its own way, on the third page; null for every other creature. */
    private CruisePage cruise;
    /** Its page among the others of its owner. */
    private final TiesSheet ties = new TiesSheet();
    /** Its page about where it comes from, and that opened out over the whole window, or null. */
    private final LineageSheet lineage = new LineageSheet();
    private FamilyTree tree;
    private boolean rotating;
    /** Pressed over the creature with food in hand; it is given on release. */
    private boolean feeding;
    private final Map<String, String> readings = new HashMap<>();
    private final Map<String, Long> flashes = new HashMap<>();

    public CreatureProfileScreen(CreatureProfileMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
    }

    @Override protected void init() {
        super.init();
        // 1 keeps items the size of the player's GUI scale; only a window too small for the sheets shrinks them.
        scale = Math.min(1F, Math.min(width / NEED_W, height / NEED_H));
        float edge = Math.max(EDGE * scale, (width - WIDEST * scale) / 2);
        leftX = edge;
        leftY = (height - LEFT_H * scale) / 2;
        rightX = width - edge - RIGHT_W * scale;
        placeRight();
        // The whole window is ours, so recipe viewers find no room to draw over the world.
        leftPos = topPos = 0;
        imageWidth = width;
        imageHeight = height;
        if (menu.creature != null && !inspecting) {
            inspecting = true;
            if (!menu.guest && (menu.creature instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity || menu.creature instanceof HydeEntity || menu.creature instanceof dev.zsskayr.merlins_inferno.entity.courser.CourserEntity)) cruise = new CruisePage(menu.creature);
            InspectionCamera.open(this, menu.creature, weight());
            if (carries()) {
                turnSheet(CreatureProfileMenu.PACK);
                grown = 37 - packTop();
                placeRight();
            }
        }
        InspectionCamera.frame(this, (rightX - leftX - (LEFT_W + 16) * scale) / width);
    }

    /** In the middle of the window at any height; told from where its corner would be at its own. */
    private void placeRight() { rightY = (height - (RIGHT_H - taller()) * scale) / 2; }
    private int taller() { return Math.round(grown); }

    private static float weight() { return MountHudConfig.MOTION.get().floatValue(); }

    @Override public void containerTick() {
        super.containerTick();
        if (!menu.stillValid(minecraft.player) || closing != 0 && Util.getMillis() - closing >= CLOSE_MS) super.onClose();
    }

    @Override public void onClose() {
        InspectionCamera.leave(this);
        if (weight() == 0) super.onClose();
        else if (closing == 0) closing = Util.getMillis();
    }

    @Override public void renderBackground(GuiGraphics g, int x, int y, float dt) {}
    @Override protected void renderBg(GuiGraphics g, float dt, int x, int y) {}
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {}

    // ---- timing

    /** 0 to 1 over a stretch that starts {@code at} milliseconds after opening; all done at once with motion off. */
    private float since(float at, float span) {
        return weight() == 0 ? 1 : MountMotion.unit((Util.getMillis() - opened - at * weight()) / (span * weight()));
    }

    private static float out(float t) { return PaperMotion.out(t); }

    /** How far off its place a sheet still is, 1 being out of the window. */
    private float away(float delay) {
        float leaving = closing == 0 ? 0 : MountMotion.unit((Util.getMillis() - closing) / CLOSE_MS);
        return Math.max(1 - out(since(SHEETS_AT + delay, SHEET_MS)), leaving * leaving);
    }

    /** How far a page turn has gone, 0 to 1, or -1 when none is under way. */
    private float turning() {
        if (turned == 0 || weight() == 0) return -1;
        float t = (Util.getMillis() - turned) / (TURN_MS * weight());
        return t >= 1 ? -1 : Math.max(0, t);
    }

    /**
     * One of the two left-hand sheets, both the same paper: {@code k} is where it lies between on top (0) and beneath
     * (1), which also sets how dark it is; {@code arc} draws it out sideways, in sheet widths. It is written with
     * {@code chapter}, or left bare when that is -1.
     */
    private void leftSheet(GuiGraphics g, float k, float arc, int chapter, ProfileArt a, CreatureMount h, float slide) {
        g.pose().pushPose();
        g.pose().translate(leftX + slide + Mth.lerp(k, 0, -3) * scale + arc * LEFT_W * .34F * scale,
                leftY + Mth.lerp(k, 0, 3) * scale + Math.abs(arc) * 6 * scale, 0);
        g.pose().scale(scale, scale, 1);
        g.pose().translate(LEFT_W / 2F, LEFT_H / 2F, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(Mth.lerp(k, 0, -2.2F) + 2.4F * arc));
        g.pose().translate(-LEFT_W / 2F, -LEFT_H / 2F, 0);
        Paper.LEFT_FRONT.drawLit(g, 0, 0, Mth.lerp(k, 1, BENEATH));
        if (chapter >= 0) {
            int shown = page;
            page = chapter;
            identity(a, h);
            if (page == 0) profile(a, h);
            else if (page == 1) {
                if (h instanceof HydeEntity hyde) attributes(a, hyde);
                else readings(a, h);
            }
            else if (page == TEMPERAMENT) temperament(a, h);
            else if (page == TIES) {
                ties.draw(a, menu.ties());
                if (ties.tip != null) tip = ties.tip;
            }
            else if (page == LINEAGE) {
                lineage.draw(a, menu.lineage(), CallKind.symbol(h.callCoat()));
                if (lineage.tip != null) tip = lineage.tip;
            }
            else behavior(a, h);
            page = shown;
        }
        g.pose().popPose();
    }

    // ---- drawing

    @Override public void render(GuiGraphics g, int x, int y, float dt) {
        if (tree != null && tree.gone()) tree = null;
        int overX = x, overY = y;
        // nothing beneath the tree answers the cursor
        if (tree != null) x = y = -10000;
        CreatureMount h = menu.creature;
        if (h == null || h.isRemoved()) return;
        long now = Util.getMillis();
        float weight = weight();
        motion.update(now, weight, true, h.friendship().ordinal(), h.getHealth(), h.getMaxHealth(),
                h.mountStamina(), h.mountMaxStamina(), h.mountExhausted(), -1, -1);
        tip = null;
        tipLines = null;
        Paper.vignette(g, width, height, InspectionCamera.amount());
        if (InspectionCamera.cut() > 0) g.fill(0, 0, width, height, Math.round(235 * InspectionCamera.cut()) << 24 | 0x06050a);
        view(g, x, y);

        float ms = Math.min(100, now - lastFrame);
        lastFrame = now;
        var left = art(g, leftX, leftY, x, y);
        for (int i = 0; i < TABS.length; i++) {
            int length = page == i ? left.ribbonOpen(TABS[i]) : tab(left) == i ? 44 : 38;
            float shown = out(since(TAGS_AT + 60 * i, TAG_MS)) * (1 - (turning() < 0 ? 0 : (float) Math.sin(Math.PI * turning())));
            tabs[i] = weight == 0 ? length : Mth.lerp(1 - (float) Math.exp(-ms / 55), tabs[i], length * shown);
        }

        if (page != next && (weight == 0 || now - turned >= AWAY_MS * weight)) {
            page = next;
            for (int i = 0; i < TABS.length; i++) tabs[i] = page == i ? left.ribbonOpen(TABS[i]) : 38;
        }
        // The bookmarks lie under both left-hand sheets; they are drawn in while the sheets trade places. Turning a page
        // is a real swap: the sheet beneath, already written with the page turned to, comes out towards the bookmarks
        // and is laid on top, brightening; the one on top goes the other way and settles beneath, dimming.
        float slide = (leftX + (LEFT_W + 100) * scale) * -1;
        g.pose().pushPose();
        g.pose().translate(leftX + slide * away(0), leftY, 0);
        g.pose().scale(scale, scale, 1);
        tabs(left);
        g.pose().popPose();
        float turn = turning();
        if (turn < 0) {
            leftSheet(g, 1, 0, -1, left, h, slide * away(70));
            leftSheet(g, 0, 0, page, left, h, slide * away(0));
        } else {
            float e = turn * turn * (3 - 2 * turn), arc = (float) Math.sin(Math.PI * turn);
            var dead = art(g, leftX, leftY, -1e4, -1e4);
            if (turn < .5F) {
                leftSheet(g, 1 - e, arc, next, dead, h, 0);
                leftSheet(g, e, -arc, from, dead, h, 0);
            } else {
                leftSheet(g, e, -arc, from, dead, h, 0);
                leftSheet(g, 1 - e, arc, next, dead, h, 0);
            }
        }

        if (!menu.guest) {
            grow(ms, weight);
            slide = width - rightX + 130 * scale;
            var right = art(g, rightX, rightY, x, y);
            g.pose().pushPose();
            g.pose().translate(rightX + slide * away(0), rightY, 0);
            g.pose().scale(scale, scale, 1);
            gear(right, ms, weight);
            g.pose().popPose();
            g.pose().pushPose();
            g.pose().translate(rightX + slide * away(70), rightY, 0);
            g.pose().scale(scale, scale, 1);
            Paper.RIGHT_BACK.drawTaller(g, -8, -5, 126, taller());
            g.pose().popPose();
            g.pose().pushPose();
            g.pose().translate(rightX + slide * away(0), rightY, 0);
            g.pose().scale(scale, scale, 1);
            Paper.RIGHT_FRONT.drawTaller(g, 0, 0, 126, taller());
            equipment(right, now, weight);
            super.render(g, (int) Math.floor(right.mx), (int) Math.floor(right.my), dt);
            g.pose().popPose();
        }

        if (tree != null) {
            tree.draw(g, font, width, height, overX, overY, menu.lineage(), h.getDisplayName(), CallKind.symbol(h.callCoat()));
            if (tree.tip != null && closing == 0) {
                g.pose().pushPose();
                g.pose().translate(0, 0, 400);
                g.renderTooltip(font, Component.literal(tree.tip), overX, overY);
                g.pose().popPose();
            }
            return;
        }
        if (closing != 0) return;
        if (hoveredSlot != null && hoveredSlot.hasItem()) renderTooltip(g, x, y);
        else if (tipLines != null && menu.getCarried().isEmpty()) g.renderComponentTooltip(font, tipLines, x, y);
        else if (tip != null && menu.getCarried().isEmpty()) g.renderTooltip(font, Component.literal(tip), x, y);
    }

    private ProfileArt art(GuiGraphics g, float left, float top, double x, double y) {
        return new ProfileArt(g, font, (x - left) / scale, (y - top) / scale, 1);
    }

    /** The view's two buttons, on the world itself. */
    private void view(GuiGraphics g, int x, int y) {
        float shown = closing == 0 ? since(TAGS_AT, 300) : 0;
        if (shown <= 0) return;
        var a = new ProfileArt(g, font, (x - width / 2F) / scale, (y - height) / scale, shown);
        g.pose().pushPose();
        g.pose().translate(width / 2F, height, 0);
        g.pose().scale(scale, scale, 1);
        a.centered("Drag to turn  \u00b7  Scroll to zoom", 0, -21, 11, 0xffd9cfc0, true, 150);
        a.icon(Mark.TURN, -84, -17, 14, over(a, RESET) ? 0xffffffff : 0xffb9aca2);
        a.icon(Mark.EXPAND, 84, -17, 14, over(a, CLOSER) ? 0xffffffff : 0xffb9aca2);
        if (over(a, RESET)) tip = "Reset view";
        if (over(a, CLOSER)) tip = "Toggle zoom";
        if (menu.guest) {
            a.icon(Mark.CLOSE, 108, -17, 14, over(a, LEAVE) ? 0xffffffff : 0xffb9aca2);
            if (over(a, LEAVE)) tip = "Close";
        }
        g.pose().popPose();
    }

    /** Places on a sheet that can be clicked: x, y, width, height. */
    private static final int[] RESET = {-94, -27, 20, 20}, CLOSER = {74, -27, 20, 20}, LEAVE = {98, -27, 20, 20}, NAME = {27, 12, 110, 18}, AGE = {27, 30, 110, 12},
            CLOSE = {146, 11, 17, 17}, HUNT = {10, 49, 144, 42},
            CLOSE_HUNT = {10, 46, 144, 23}, ESCAPE = {10, 69, 144, 23};

    private static boolean over(ProfileArt a, int[] r) { return a.over(r[0], r[1], r[2], r[3]); }

    private int[] order() {
        boolean scales = menu.creature.individuality().temperament() != null;
        return menu.guest ? scales ? GUEST_WITH_SCALES : GUEST : scales ? WITH_SCALES : ORDER;
    }
    private static int tabY(int[] order, int place) { return TAB_END - (order.length - place) * TAB_STEP; }

    private void tabs(ProfileArt a) {
        int hovered = tab(a);
        int[] order = order();
        for (int place = 0; place < order.length; place++) {
            int i = order[place];
            boolean active = page == i;
            int length = Math.round(tabs[i]), y = tabY(order, place);
            a.ribbon(active, LEFT_W, length, y);
            // The page's shadow where the ribbon comes out from under it.
            if (length > 4) {
                a.g.fill(LEFT_W - 4, y + 1, LEFT_W + 1, y + TAB_H - 1, 0x40000000);
                a.g.fill(LEFT_W + 1, y + 1, LEFT_W + 3, y + TAB_H - 1, 0x1c000000);
            }
            int color = active || hovered == i ? CREAM : 0xffd6bf9c;
            // The plain marks, not the coloured ones: they are tinted to the ribbon.
            if (length > 30) a.icon(switch (i) {
                case 0 -> Mark.PROFILE.plain();
                case 1 -> Mark.ATTRIBUTES.plain();
                case TEMPERAMENT -> Mark.MASK.plain();
                case TIES -> TiesSheet.MARK;
                case LINEAGE -> LineageSheet.MARK;
                default -> Mark.BEHAVIOR.plain();
            }, LEFT_W + length - 29, y + 10, i == TEMPERAMENT ? 12 : 14, color);
            if (active && length > a.ribbonOpen(TABS[i]) - 6) a.right(TABS[i], LEFT_W + length - 38, y + 6, 11, CREAM, false, 99);
            if (hovered == i && !active) tip = TABS[i];
        }
    }

    /** The tag under the cursor, or -1. */
    private int tab(ProfileArt a) {
        int[] order = order();
        for (int place = 0; place < order.length; place++)
            if (a.over(LEFT_W, tabY(order, place), Math.round(tabs[order[place]]), TAB_H)) return order[place];
        return -1;
    }

    // ---- the head of every page, between the sheet's flourishes

    private void identity(ProfileArt a, CreatureMount h) {
        boolean female = menu.sex().equals("Female"), wild = menu.guest && !h.owned(), hover = over(a, NAME);
        String kind = h.getType().getDescription().getString(), line = h.getType().getDescriptionId() + ".short";
        line = net.minecraft.locale.Language.getInstance().has(line) ? Component.translatable(line).getString() : kind;
        // Of a wild one the name is its species, and the line under it says the rest.
        String species = line.equals(kind) ? kind : kind.replace(line, "").strip();
        String name = editing != null ? editing + "|" : h.hasCustomName() ? h.getCustomName().getString()
                : wild ? species : kind;
        int center = LEFT_W / 2, room = 86;
        // Long names shrink a little and are then cut short; what is being typed shows its end.
        String full = name;
        while (a.width(name, 11, false) > room && name.length() > 2)
            name = editing != null ? name.substring(1) : name.substring(0, name.length() - 2).stripTrailing() + "\u2026";
        int natural = a.width(name, 17, false), wide = Math.min(room, natural), left = center - (wide + (menu.guest ? 12 : 24)) / 2;
        a.icon(female ? Mark.FEMALE : Mark.MALE, left + 5, 20, 12, female ? 0xffb8434f : 0xff4b7ba0);
        // A shrunken name stays level with its marks.
        a.text(name, left + 13, 14 + Math.round(9 * (1 - wide / (float) Math.max(1, natural))), 17, editing == null ? INK : RED, false, room);
        if (menu.guest) {
            if (hover && !name.equals(full)) tip = full;
        } else a.icon(Mark.EDIT, left + 19 + wide, 20, 9, hover ? INK : MUTED);
        if (hover && !menu.guest) tip = editing == null ? name.equals(full) ? "Rename" : full : "Enter to save \u00b7 Esc to cancel";
        String age = Component.translatable(h.ageStageKey()).getString();
        if (wild) a.centered(LineageSheet.word("wild_one", h.coatName().getString() + " " + line, age), center, 30, 11, MUTED, true, 110);
        else a.centered(h.coatName().getString() + " " + h.getType().getDescription().getString() + " \u00b7 "
                + age, center, 30, 11, MUTED, true, 110);
        a.rule(IN, 43, OUT - IN, 0xff8f7a64);
        if (over(a, AGE)) {
            int days = (int) Math.floor(h.ageDays()), grown = (int) Math.floor(h.growthProgress() * 100);
            tip = days + (days == 1 ? " day old" : " days old") + " \u00b7 " + (grown >= 100 ? "fully grown" : grown + "% grown");
        }
    }

    // ---- first page

    /** Where the writing starts, right of the marks. */
    private static final int TEXT = 33;

    private void profile(ProfileArt a, CreatureMount h) {
        String personality = h.individuality().shown().translationKey();
        String manner = Component.translatable(personality + ".desc").getString().replace('\n', ' ');
        // The page at its tightest, from the first line down. What the sheet has left over is let in as air: first where
        // lines crowd each other, then around the rules.
        int held = 124 + 10 * a.count(manner, OUT - TEXT) - 5;
        for (Trait t : h.individuality().traits()) {
            held += 19;
            for (Component stat : traitStats(h, t)) held += 10 * a.count(stat.getString(), OUT - TEXT);
        }
        float spare = LEFT_H - 18 - 48 - held, air = Mth.clamp(spare / 21, 0, 1), ease = Mth.clamp((spare - 21) / 12, 0, 1);
        int y = 48 + Math.round(3 * ease), step = 25 + Math.round(4 * air);
        resource(a, Mark.HEART, "Health", (int) Math.ceil(h.getHealth()), (int) h.getMaxHealth(), y);
        resource(a, Mark.BOLT, "Stamina", h.mountStamina(), h.mountMaxStamina(), y + step);
        resource(a, Mark.HUNGER, "Hunger", h.hungerShown(), 100, y + 2 * step);
        bar(a, y + 13, () -> a.meter(motion.health, 0, 0));
        bar(a, y + step + 13, () -> a.meter(motion.stamina, 0, 0));
        bar(a, y + 2 * step + 13, () -> a.gauge(h.hungerShown() / 100F, 0, 0));
        y += 3 * step;
        a.rule(IN, y, OUT - IN, 0xff8f7a64);
        y += 8 + Math.round(3 * ease);
        boolean scales = h.individuality().temperament() != null;
        temper[1] = y - 3;
        temper[3] = 16 + 10 * a.count(manner, OUT - TEXT) + 3;
        if (scales && over(a, temper)) {
            a.g.fill(IN, temper[1], OUT, temper[1] + temper[3], a.tint(0x40ceb990));
            tip = "Right-click for its temperament";
        }
        TemperPage.word(a, chart(h), h.individuality(), 21, y + 9, 16);
        a.text(Component.translatable(personality).getString(), TEXT, y, 14, INK, false, 70);
        a.right("Temperament", OUT, y + 3, 10, MUTED, true, 48);
        y += 14 + 10 * a.lines(manner, TEXT, y + 14, OUT - TEXT, MUTED) + 2 + Math.round(5 * air);
        if (!menu.guest) bond(a, h, y);
        y += (menu.guest ? 0 : 17) + Math.round(2 * ease);
        a.rule(IN, y, OUT - IN, 0xff8f7a64);
        traits(a, h, y + 8 + Math.round(3 * ease), 5 + Math.round(4 * air) + Math.round(ease));
    }

    /** Where the first page tells its temperament: x, y, width, height. */
    private final int[] temper = {IN, 0, OUT - IN, 0};

    private static TemperChart chart(CreatureMount h) { return TemperChart.of(dev.zsskayr.merlins_inferno.entity.creature.editor.Beasts.species(h)); }
    /** The scales behind the word: how they are now, and how they were at birth. */
    private void temperament(ProfileArt a, CreatureMount h) {
        var its = h.individuality();
        if (its.temperament() == null) return;
        int lit = TemperPage.over(a, chart(h));
        TemperPage.draw(a, chart(h), its, true, false, lit, false);
        if (lit >= 0) tip = TemperPage.name(dev.zsskayr.merlins_inferno.entity.creature.individuality.Temperament.Scale.values()[lit])
                + " " + TemperPage.now(its.temperament())[lit] + " \u00b7 " + TemperPage.birth(its.temperament())[lit] + " at birth";
    }

    private void resource(ProfileArt a, Mark mark, String name, int value, int max, int y) {
        a.icon(mark, 21, y + 11, 16, INK);
        a.text(name, TEXT, y, 13, INK, false, 70);
        String limit = "/ " + max;
        int edge = OUT - a.width(limit, 11, true);
        a.right(limit, OUT, y + 1, 11, MUTED, true, 40);
        a.right("" + value, edge - 3, y, 13, INK, false, 40);
    }

    private static void bar(ProfileArt a, int y, Runnable meter) {
        a.g.pose().pushPose();
        a.g.pose().translate(TEXT, y, 0);
        a.g.pose().scale(.915F, .74F, 1);
        meter.run();
        a.g.pose().popPose();
    }

    private void bond(ProfileArt a, CreatureMount h, int top) {
        a.text(title(h.friendship()), IN, top, 13, RED, false, 50);
        BondGraph.draw(a, top, h.friendship().ordinal(), menu.bondLine(), OUT);
        if (a.over(IN, top - 1, OUT - IN, 16)) tip = h.friendship().ordinal() == 4 ? "Bonded" : "Next: " + title(dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship.values()[h.friendship().ordinal() + 1]);
    }

    /** Each trait with its mark and what it changes written under its name. */
    private void traits(ProfileArt a, CreatureMount h, int y, int gap) {
        for (Trait t : h.individuality().traits()) {
            a.trait(t.id(), 21, y + 9, 16);
            a.text(Component.translatable(t.translationKey()).getString(), TEXT, y, 14, t.negative() ? MUTED : INK, false, OUT - TEXT);
            y += 14;
            for (Component stat : traitStats(h, t))
                y += 10 * a.lines(stat.getString(), TEXT, y, OUT - TEXT, stat.getStyle().getColor().getValue() | 0xff000000);
            y += gap;
        }
    }

    private static List<Component> traitStats(CreatureMount h, Trait t){
        var lines=new ArrayList<Component>();
        t.effects().forEach((stat,amount)->{
            String value=stat.flat?signed(amount):signed(amount*100)+"%";
            lines.add(Component.literal(value+" ").append(Component.translatable(h.statKey(stat)))
                    .withStyle(st->st.withColor((stat.favourable(amount)?GREEN:RED)&0xffffff)));
        });
        return lines;
    }

    private static String signed(double n){ return (n>0?"+":n<0?"\u2212":"")+number(Math.abs(n)); }

    // ---- second page

    /**
     * One reading: the species' base, what the traits make of it, and the value in play. Anything between the traits'
     * value and the final one (armor, age, the bond, effects) is shown as "other", so every modifier has a source.
     */
    private record Reading(String label,CreatureStat stat,double base,double traited,double total,
                           java.util.function.DoubleFunction<String> format){}

    private static Reading reading(String label,CreatureStat stat,HydeTuning tuning,double base,double total,
                                   java.util.function.DoubleFunction<String> format){
        return new Reading(label,stat,base,stat==null?base:tuning.sheet().apply(stat,base),total,format);
    }

    private void attributes(ProfileArt a, HydeEntity h) {
        var t = h.tuning();
        var health=h.getAttribute(Attributes.MAX_HEALTH);
        var toughness=h.getAttribute(Attributes.ARMOR_TOUGHNESS);
        var knockback=h.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        var bite=h.getAttribute(Attributes.ATTACK_DAMAGE);
        double charge=HydeAttack.MAX_DAMAGE*t.strength()*(h.friendship().ordinal()==4?1.5:1);
        double rest=10*20/10d; // tenths a tick at rest, in stamina a second
        Reading[] left={
                reading("Maximum health",CreatureStat.MAX_HEALTH,t,health.getBaseValue(),h.getMaxHealth(),CreatureProfileScreen::number),
                reading("Healing",CreatureStat.HEALING,t,100,100*t.healing(),n->number(n)+"%"),
                reading("Armor",null,t,h.getAttribute(Attributes.ARMOR).getBaseValue(),h.getArmorValue(),CreatureProfileScreen::number),
                reading("Toughness",CreatureStat.ARMOR_TOUGHNESS,t,toughness.getBaseValue(),toughness.getValue(),CreatureProfileScreen::number),
                reading("Knockback resistance",CreatureStat.KNOCKBACK_RESISTANCE,t,100*knockback.getBaseValue(),100*knockback.getValue(),n->number(n)+"%"),
                reading("Bite damage",CreatureStat.ATTACK_DAMAGE,t,bite.getBaseValue(),bite.getValue(),CreatureProfileScreen::number),
                reading("Charge damage",CreatureStat.ATTACK_DAMAGE,t,HydeAttack.MAX_DAMAGE,charge,n->"up to "+number(n)),
                reading("Maximum stamina",CreatureStat.MAX_STAMINA,t,HydeEffort.CAPACITY/10d,h.mountMaxStamina(),CreatureProfileScreen::number),
                reading("Recovery at rest",CreatureStat.STAMINA_RECOVERY,t,rest,rest*t.recovery(),n->number(n)+"/s")};
        double sprintCost=HydeEffort.SPRINT*20/10d,climbCost=HydeEffort.CLIMB*20/10d, burn=HydeEffort.CHARGE_BURN*20/10d;
        Reading[] right={
                reading("Sprint speed",CreatureStat.SPRINT_SPEED,t,HydeTuning.BASE_SPRINT*20,t.sprintSpeed()*20,n->number(n)+" blocks/s"),
                reading("Acceleration",CreatureStat.ACCELERATION,t,100,100*t.handling().acceleration(),n->number(n)+"%"),
                reading("Turning",CreatureStat.TURN_CONTROL,t,100,100*t.handling().turn(),n->number(n)+"%"),
                reading("Momentum",CreatureStat.MOMENTUM_RETENTION,t,100,100*t.handling().retention(),n->number(n)+"%"),
                reading("Grip on poor ground",CreatureStat.GRIP,t,100,100*t.multiplier(CreatureStat.GRIP),n->number(n)+"%"),
                reading("Jump height",CreatureStat.JUMP_POWER,t,Jump.MAX_HEIGHT,Jump.MAX_HEIGHT*t.jumpPower(),
                        n->number(n*Jump.MIN_HEIGHT/Jump.MAX_HEIGHT)+" \u2013 "+number(n)+" blocks"),
                reading("Sprint and jumps",CreatureStat.LOCOMOTION_COST,t,sprintCost,sprintCost*t.locomotion(),n->number(n)+" stamina/s"),
                reading("Climbing",CreatureStat.CLIMB_COST,t,climbCost,climbCost*t.climb(),n->number(n)+" stamina/s"),
                reading("Charge",CreatureStat.CHARGE_COST,t,HydeTuning.BASE_CHARGE_COST/10d,t.chargeCost()/10d,
                        n->number(n)+" + "+number(n/(HydeTuning.BASE_CHARGE_COST/10d)*burn)+"/s")};
        a.text("Condition", IN, 51, 13, RED, false, 150);
        grown(a, h);
        for (int i = 0; i < left.length; i++) stat(a, 65 + i * 11, h, left[i]);
        a.text("Movement", IN, 173, 13, RED, false, 150);
        for (int i = 0; i < right.length; i++) stat(a, 187 + i * 11, h, right[i]);
        a.centered("On ordinary ground, without roads.", LEFT_W / 2, 294, 9, MUTED, true, 120);
    }

    /** How old it is and how long, in plain figures, at the head of the page. */
    private static void grown(ProfileArt a, CreatureMount h) {
        int days = (int) Math.floor(h.ageDays());
        a.right(days + (days == 1 ? " day" : " days") + String.format(java.util.Locale.ROOT, " \u00b7 %.1f blocks long", h.bodyLength()),
                OUT, 54, 10, MUTED, true, 100);
    }

    /** The same page for a species that states its own readings (CreatureMount#readings). */
    private void readings(ProfileArt a, CreatureMount h) {
        a.text("Condition", IN, 51, 13, RED, false, 150);
        grown(a, h);
        int y = 65;
        for (var r : h.readings(false)) {
            stat(a, y, h, reading(r, h));
            y += 11;
        }
        a.text("Movement", IN, 173, 13, RED, false, 150);
        y = 187;
        for (var r : h.readings(true)) {
            stat(a, y, h, reading(r, h));
            y += 11;
        }
    }

    private static Reading reading(dev.zsskayr.merlins_inferno.entity.creature.ProfileReading r, CreatureMount h) {
        return new Reading(r.label(), r.stat(), r.base(), r.stat() == null ? r.base() : h.traitSheet().apply(r.stat(), r.base()),
                r.total(), n -> String.format(java.util.Locale.ROOT, r.pattern(), number(n)));
    }

    /** Base, each trait, anything else, and the result: the order they are applied in. */
    private static List<Component> breakdown(CreatureMount h, Reading r) {
        var parts = new ArrayList<Component>();
        parts.add(Component.literal(r.label));
        parts.add(source("Base", r.format.apply(r.base)));
        if (r.stat != null) for (var c : h.traitSheet().contributions(r.stat))
            parts.add(source(Component.translatable(c.trait().translationKey()).getString(),
                    r.stat.flat ? signed(c.amount()) : signed(c.amount() * 100) + "%"));
        double other = r.total - r.traited;
        if (Math.abs(other) > .05) parts.add(source("Other", signed(other)));
        parts.add(source("Final", r.format.apply(r.total)));
        return parts;
    }

    private static Component source(String name, String value) {
        return Component.literal(name + "  " + value).withStyle(net.minecraft.ChatFormatting.GRAY);
    }

    private static String number(double n) { return String.format(java.util.Locale.ROOT,"%.1f",n).replaceFirst("[.]0$",""); }

    /** Green where the traits help, red where they hinder. Hovered, a reading lists where it comes from. */
    private void stat(ProfileArt a, int y, CreatureMount h, Reading r) {
        boolean hover = a.over(IN, y, OUT - IN, 11);
        if (hover) {
            a.g.fill(IN - 3, y, OUT + 3, y + 11, a.tint(0x22a32a25));
            tipLines = breakdown(h, r);
        }
        a.text(r.label, IN, y, 10.5F, hover ? INK : MUTED, false, 96);
        String value = r.format.apply(r.total);
        String previous = readings.put(r.label, value);
        long now = Util.getMillis();
        if (previous != null && !previous.equals(value)) flashes.put(r.label, now);
        float t = MountMotion.unit((now - flashes.getOrDefault(r.label, now - 500)) / 450F);
        int rest = INK;
        if (r.stat != null && h.traitSheet().modifies(r.stat)) rest = r.stat.favourable(r.traited - r.base) ? GREEN : RED;
        a.right(value, OUT, y, 10.5F, FastColor.ARGB32.lerp((1 - t) * weight(), rest, 0xffd0443c), false, 66);
    }

    // ---- third page

    private void behavior(ProfileArt a, CreatureMount h) {
        boolean locked = !h.isOwnedBy(minecraft.player), hover = !locked && over(a, hunt());
        if (cruise != null) {
            boolean far = !h.mayEscape(), dead = locked || far;
            if (h.grazes()) {
                a.text("Grazes", IN + 3, 48, 13, INK, false, 140);
                a.text("Eats grass when hungry.", IN + 3, 60, 9.5F, MUTED, true, 140);
            } else {
                a.text("Allow Hunting", IN + 3, 48, 13, locked ? MUTED : INK, false, 104);
                a.text("Hunts nearby prey when hungry.", IN + 3, 60, 9.5F, MUTED, true, 104);
                a.toggle(OUT - 28, 50, h.huntingAllowed(), hover, locked);
            }
            a.text("Quick Escape", IN + 3, 71, 13, dead ? PALE : INK, false, 104);
            a.text(far ? "Requires Loyal" : "Carries you off when badly hurt.", IN + 3, 83, 9.5F, dead ? PALE : MUTED, true, 104);
            a.toggle(OUT - 28, 73, h.escapes(), !dead && over(a, ESCAPE), dead);
            cruise.draw(a);
            if (cruise.tip != null) tip = cruise.tip;
            return;
        }
        a.text("Allow Hunting", IN + 3, 54, 14, locked ? MUTED : INK, false, 110);
        a.lines("Allows this creature to hunt nearby prey when hungry.", IN + 3, 69, 100, MUTED);
        a.toggle(OUT - 28, 56, h.huntingAllowed(), hover, locked);
    }
    private int[] hunt() { return cruise != null ? CLOSE_HUNT : HUNT; }

    // ---- the right-hand sheet

    /** It carries a load, and the menu has the slots of it. */
    private boolean carries() { return menu.packRows() > 0 && menu.creature.opensLoad(); }
    private int packTop() { return CreatureProfileMenu.loadTop(menu.packRows()); }

    private void turnSheet(int to) {
        if (sheet == to) return;
        sheet = to;
        minecraft.gameMode.handleInventoryButtonClick(menu.containerId, to);
    }
    /** What lies on the sheet is there only while the sheet has the size for it. */
    private void grow(float ms, float weight) {
        if (sheet == CreatureProfileMenu.PACK && !carries()) turnSheet(CreatureProfileMenu.GEAR);
        float want = sheet == CreatureProfileMenu.PACK ? 37 - packTop() : 0;
        grown = weight == 0 || Math.abs(want - grown) < .5F ? want : Mth.lerp(1 - (float) Math.exp(-ms / 45), grown, want);
        placeRight();
        menu.show(sheet != CreatureProfileMenu.PACK ? sheet : grown == want ? CreatureProfileMenu.PACK : CreatureProfileMenu.NOTHING);
    }

    /** The ribbon of the right-hand sheet under the cursor, or -1. */
    private int gear(ProfileArt a) {
        if (menu.guest) return -1;
        for (int i = 0; i < GEAR.length; i++) {
            int length = Math.round(gear[i]);
            if ((i != CreatureProfileMenu.PACK || carries()) && a.over(-length, GEAR_Y[i], length, TAB_H)) return i;
        }
        return -1;
    }
    private void gear(ProfileArt a, float ms, float weight) {
        int hovered = gear(a);
        for (int i = 0; i < GEAR.length; i++) {
            if (i == CreatureProfileMenu.PACK && !carries()) {
                gear[i] = 0;
                continue;
            }
            boolean active = i == sheet;
            float want = (active ? a.ribbonOpen(GEAR[i]) : hovered == i ? 44 : 38) * out(since(TAGS_AT + 60 * i, TAG_MS));
            gear[i] = weight == 0 ? want : Mth.lerp(1 - (float) Math.exp(-ms / 55), gear[i], want);
            int length = Math.round(gear[i]), y = GEAR_Y[i];
            a.ribbonLeft(active, length, y);
            if (length > 4) {
                a.g.fill(-1, y + 1, 4, y + TAB_H - 1, 0x40000000);
                a.g.fill(-3, y + 1, -1, y + TAB_H - 1, 0x1c000000);
            }
            if (length > 30) a.icon(i == CreatureProfileMenu.GEAR ? SEAT : i == CreatureProfileMenu.PACK ? CHEST : Mark.INVENTORY.plain(),
                    29 - length, y + 10, 14, active || hovered == i ? CREAM : 0xffd6bf9c);
            if (active && length > a.ribbonOpen(GEAR[i]) - 6) a.text(GEAR[i], 38 - length, y + 6, 11, CREAM, false, 99);
            if (hovered == i && !active) tip = GEAR[i];
        }
    }

    private int[] close() { return new int[]{CLOSE[0], CLOSE[1] - taller(), CLOSE[2], CLOSE[3]}; }

    /** The rows an age to come will bring, only outlined. */
    private void later(ProfileArt a) {
        if (!(menu.creature instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity wyvern)) return;
        int before = 0, now = WyvernTack.rows(wyvern.kind(), wyvern.ageDays());
        for (var age : new WyvernAge.Stage[]{WyvernAge.Stage.ADULT, WyvernAge.Stage.MATURE, WyvernAge.Stage.OLD}) {
            int rows = Math.min(menu.packRows(), WyvernTack.rows(wyvern.kind(), age.fromDay));
            if (before >= now && rows > before) {
                int y = packTop() + 18 * before, tall = 18 * (rows - before) - 2;
                for (int i = 0; i < 160; i += 4) {
                    a.g.fill(8 + i, y, 10 + i, y + 1, PALE);
                    a.g.fill(8 + i, y + tall - 1, 10 + i, y + tall, PALE);
                }
                for (int i = 0; i < tall; i += 4) {
                    a.g.fill(8, y + i, 9, y + Math.min(tall, i + 2), PALE);
                    a.g.fill(167, y + i, 168, y + Math.min(tall, i + 2), PALE);
                }
                a.centered("From " + Component.translatable(age.translationKey()).getString(), 88, y + tall / 2 - 4, 10, PALE, true, 150);
            }
            before = Math.max(before, rows);
        }
    }

    private void equipment(ProfileArt a, long now, float weight) {
        a.right(GEAR[sheet], 143, 15 - taller(), 14, INK, false, 84);
        boolean close = over(a, close());
        a.icon(Mark.CLOSE, 154, 19 - taller(), 14, close ? INK : MUTED);
        if (close) tip = "Close";
        if (menu.shown() == CreatureProfileMenu.PACK) later(a);
        for (var slot : menu.slots) {
            if (!slot.isActive()) continue;
            int x = slot.x, y = slot.y;
            boolean hover = a.over(x - 1, y - 1, 18, 18);
            if (slot.index >= 2) {
                a.g.fill(x - 1, y - 1, x + 17, y + 17, a.tint(0xffb4a794));
                a.g.fill(x, y, x + 16, y + 16, a.tint(0xffdccba8));
                continue;
            }
            boolean worn = slot.hasItem(), saddle = slot.index == CreatureProfileMenu.SADDLE_SLOT;
            if (worn != equipped[slot.index]) {
                equipped[slot.index] = worn;
                equipTime[slot.index] = now;
            }
            boolean flash = weight > 0 && now - equipTime[slot.index] < 200;
            a.panel(x - 4, y - 4, 24, 24, flash || worn ? RED : hover ? INK : MUTED, flash ? 0xffe3a79b : 0xffdccba8);
            if (!worn) a.icon(saddle || !(menu.creature instanceof HydeEntity) ? Mark.SADDLE : Mark.ARMOR, x + 8, y + 8, 16, hover ? INK : MUTED);
            int youth = saddle ? menu.youthSeconds() : menu.armorYouthSeconds();
            boolean hyde = menu.creature instanceof HydeEntity, wyvern = menu.creature instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
            boolean courser = menu.creature instanceof dev.zsskayr.merlins_inferno.entity.courser.CourserEntity;
            String from = courser ? "From Young Adult" : wyvern ? "From Adult" : saddle ? "From Teen" : "From Young Adult";
            a.text(saddle ? "Saddle" : hyde ? "Armor" : wyvern || courser ? "Load" : "Second seat or pack", x + 28, y - 3, 13, INK, false, 114);
            a.note(worn ? slot.getItem().getHoverName().getString() : youth > 0 ? from : "None",
                    x + 28, y + 10, 114);
            if (!worn && hover) tip = youth > 0 ? from : wyvern || courser ? saddle ? "Monster Saddle or Great Monster Saddle" : menu.creature.hasSaddle() ? "Chest" : "Needs a saddle"
                    : saddle ? "Monster Saddle" : hyde ? "Hyde armor" : "Monster Saddle or Chest";
            if (worn && hover && !saddle && menu.creature.opensLoad()) tip = "Right-click to open";
        }
        a.rule(10, 93, RIGHT_W - 20, 0xff8f7a64);
        a.text("Inventory", 9, 95, 13, INK, false, 100);
    }

    // ---- input

    /** Swaps screens directly, so the cursor stays where it is. */
    private void openInventory() {
        var player=minecraft.player;
        player.connection.send(new ServerboundContainerClosePacket(menu.containerId));
        player.containerMenu=player.inventoryMenu;
        minecraft.setScreen(new InventoryScreen(player));
    }

    private void navigate(int tab) {
        if (!menu.getCarried().isEmpty() || tab == next) return;
        // Already on its way out, it simply comes back with the newer choice; on its way in, it turns round where it is.
        if (page == next && turning() < 0) {
            turned = Util.getMillis();
            from = page;
        }
        next = tab;
    }

    /** On paper, or on anything else that answers a click. */
    private boolean onSheet(double x, double y) {
        var world = new ProfileArt(null, font, (x - width / 2F) / scale, (y - height) / scale, 1);
        if (tab(art(null, leftX, leftY, x, y)) >= 0 || gear(art(null, rightX, rightY, x, y)) >= 0 || over(world, RESET) || over(world, CLOSER) || menu.guest && over(world, LEAVE)) return true;
        double u = (x - leftX) / scale, v = (y - leftY) / scale, w = (x - rightX) / scale, z = (y - rightY) / scale;
        return u >= 0 && u < LEFT_W && v >= 0 && v < LEFT_H || !menu.guest && w >= 0 && w < RIGHT_W && z >= -taller() && z < RIGHT_H;
    }

    /** Its owner holds something it eats over the creature itself. */
    private boolean offering(double x, double y) {
        return menu.creature.foodValue(menu.getCarried()) > 0 && menu.creature.isOwnedBy(minecraft.player) && !onSheet(x, y)
                && InspectionCamera.over(2 * x / width - 1, 1 - 2 * y / height);
    }

    /** Told in the right-hand sheet's own measure, like everything the container is told. */
    @Override protected boolean hasClickedOutside(double x, double y, int left, int top, int button) {
        return !onSheet(x * scale + rightX, y * scale + rightY);
    }

    private double slotX(double x) { return (x - rightX) / scale; }
    private double slotY(double y) { return (y - rightY) / scale; }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (closing != 0) return true;
        if (tree != null) {
            if (button == 0) tree.click(width, height, x, y);
            return true;
        }
        if (!menu.getCarried().isEmpty()) {
            // Food let go over the creature is for it, not for the ground.
            if (button != 0 || !offering(x, y)) return super.mouseClicked(slotX(x), slotY(y), button);
            feeding = true;
            return true;
        }
        var left = art(null, leftX, leftY, x, y);
        var right = art(null, rightX, rightY, x, y);
        var world = new ProfileArt(null, font, (x - width / 2F) / scale, (y - height) / scale, 1);
        if (menu.guest ? over(world, LEAVE) : over(right, close())) {
            onClose();
            return true;
        }
        int ribbon = gear(right);
        if (ribbon >= 0) {
            if (button == 0 && ribbon == INVENTORY) openInventory();
            else if (button == 0) turnSheet(ribbon);
            return true;
        }
        var chest = menu.guest ? null : menu.getSlot(CreatureProfileMenu.ARMOR_SLOT);
        if (button == 1 && chest != null && sheet == CreatureProfileMenu.GEAR && carries() && right.over(chest.x - 1, chest.y - 1, 18, 18)) {
            turnSheet(CreatureProfileMenu.PACK);
            return true;
        }
        if (button == 0 && !menu.guest && over(left, NAME)) {
            editing = menu.creature.hasCustomName() ? menu.creature.getCustomName().getString() : "";
            return true;
        }
        editing = null;
        int tab = tab(left);
        if (tab >= 0) {
            if (cruise != null) cruise.stopWriting();
            navigate(tab);
            return true;
        }
        if (over(world, RESET) || over(world, CLOSER)) {
            if (over(world, RESET)) InspectionCamera.reset();
            else InspectionCamera.toggleCloseUp();
            return true;
        }
        if (!onSheet(x, y)) {
            rotating = true;
            return true;
        }
        if (page == 0 && button == 1 && turning() < 0 && over(left, temper) && menu.creature.individuality().temperament() != null) {
            navigate(TEMPERAMENT);
            return true;
        }
        if (page == TIES && button == 0 && turning() < 0 && ties.click(left, menu.ties())) return true;
        if (page == LINEAGE && button == 0 && turning() < 0) {
            var does = lineage.click(left, menu.lineage());
            if (does == LineageSheet.Click.OPENS) tree = new FamilyTree();
            if (does != LineageSheet.Click.NONE) return true;
        }
        if (page == 2 && button == 0 && turning() < 0 && over(left, hunt()) && !menu.creature.grazes() && menu.creature.isOwnedBy(minecraft.player))
            PacketDistributor.sendToServer(new HydeHuntingPayload(menu.creature.getId(), !menu.creature.huntingAllowed()));
        else if (page == 2 && button == 0 && turning() < 0 && over(left, ESCAPE)
                && menu.creature.mayEscape() && menu.creature.isOwnedBy(minecraft.player))
            PacketDistributor.sendToServer(new dev.zsskayr.merlins_inferno.network.WyvernEscapePayload(menu.creature.getId(), !menu.creature.escapes()));
        else if (page == 2 && button == 0 && turning() < 0 && cruise != null && cruise.click(left)) {
            onClose();
            return true;
        }
        return super.mouseClicked(slotX(x), slotY(y), button);
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (cruise != null) cruise.release();
        if (tree != null) {
            tree.release();
            return true;
        }
        if (feeding) {
            feeding = false;
            if (offering(x, y)) PacketDistributor.sendToServer(new HydeFeedPayload(menu.creature.getId()));
            return true;
        }
        if (rotating) {
            rotating = false;
            InspectionCamera.settle();
            return true;
        }
        return super.mouseReleased(slotX(x), slotY(y), button);
    }

    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (tree != null) {
            tree.drag(width, height, dx);
            return true;
        }
        if (!rotating) return super.mouseDragged(slotX(x), slotY(y), button, dx / scale, dy / scale);
        // A drag across the free space is half a turn, whatever the window.
        InspectionCamera.orbit((float) (dx * 400 / width), (float) (dy * 160 / height));
        return true;
    }

    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (tree != null) tree.scroll(width, height, x, y, dy == 0 ? dx : dy);
        else if (!onSheet(x, y)) InspectionCamera.zoom((float) Math.pow(1.13, dy));
        else if (page == 2 && cruise != null && x < width / 2F) cruise.scroll(art(null, leftX, leftY, x, y), dy);
        else if (page == TIES && x < width / 2F) ties.scroll(art(null, leftX, leftY, x, y), menu.ties(), dy);
        else if (page == LINEAGE && x < width / 2F) lineage.scroll(menu.lineage(), dy);
        return true;
    }

    @Override public boolean charTyped(char c,int modifiers) {
        if (cruise != null && cruise.writing()) {
            cruise.typed(c);
            return true;
        }
        if(editing==null)return false;
        if(editing.length()<32 && !Character.isISOControl(c) && c!=167 && Character.getType(c)!=Character.FORMAT) editing+=c;
        return true;
    }

    @Override public boolean keyPressed(int key,int scan,int mods) {
        if (tree != null) {
            if (key == 256 || minecraft.options.keyInventory.matches(key, scan)) tree.close();
            return true;
        }
        if (cruise != null && cruise.writing()) {
            cruise.pressed(key);
            return true;
        }
        if(editing==null) {
            if (page == 2 && cruise != null && isPaste(key)) {
                cruise.paste();
                return true;
            }
            return super.keyPressed(key,scan,mods);
        }
        if(key==256) editing=null;
        else if(key==259 && !editing.isEmpty()) editing=editing.substring(0,editing.offsetByCodePoints(editing.length(),-1));
        else if(key==257||key==335){
            if(!editing.isBlank()&&editing.length()<=32)
                PacketDistributor.sendToServer(new ProfileRequest(menu.creature.getUUID(),menu.containerId,editing));
            editing=null;
        }
        return true;
    }
}
