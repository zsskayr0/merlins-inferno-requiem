package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;
import static dev.zsskayr.merlins_inferno.entity.creature.editor.BeastSheet.*;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.inspection.InspectionCamera;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.Melanin;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.creature.editor.BeastSheet;
import dev.zsskayr.merlins_inferno.entity.creature.editor.Beasts;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureTraits;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Individuality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Trait;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAge;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCoat;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalCoat;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDye;
import dev.zsskayr.merlins_inferno.entity.courser.CourserCoat;
import dev.zsskayr.merlins_inferno.entity.courser.CourserDye;
import dev.zsskayr.merlins_inferno.entity.courser.CourserEntity;
import dev.zsskayr.merlins_inferno.entity.courser.CourserKind;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalVariant;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernDye.Part;
import dev.zsskayr.merlins_inferno.network.BeastEditPayload;
import dev.zsskayr.merlins_inferno.network.BeastSheetPayload;
import dev.zsskayr.merlins_inferno.network.BeastSheetPayload.Line;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.function.DoubleBinaryOperator;
import java.util.function.DoubleConsumer;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The Beast Editor: the profile's sheets with everything on them open to change, over the creature itself. Left, what
 * is changed, over five pages; right, what it comes to, before and after. A change is shown at once and sent within the
 * tick; what the server makes of it comes back and has the last word.
 */
public final class BeastEditorScreen extends Screen {
    private static final int LEFT_W = Paper.LEFT_FRONT.width, LEFT_H = Paper.LEFT_FRONT.height, RIGHT_W = Paper.RIGHT_FRONT.width, RIGHT_H = Paper.RIGHT_FRONT.height;
    /** As the profile's: the window the sheets need, how far apart they may stand, and when each thing comes in. */
    private static final float NEED_W = 560, NEED_H = 336, SHEETS_AT = 220, SHEET_MS = 420, TAGS_AT = 640, TAG_MS = 220, CLOSE_MS = 200, TURN_MS = 640;
    private static final int EDGE = 18, WIDEST = 900, IN = 13, OUT = 151, WIDE = OUT - IN, TEXT = 33;
    private static final int TAB_Y = 176, TAB_STEP = 25, TAB_H = 21;
    private static final int CREAM = 0xfff3e6c8, PALE = 0xffa8967e, LINE = 0xffb4a794, RULE = 0xff8f7a64, CHOSEN = 0x96ceb990, FEMALE = 0xffb8434f, MALE = 0xff4b7ba0;
    private static final String[] TABS = {"Identity", "Temperament", "Traits", "Condition", "Bond"}, TITLES = {"What it becomes", "What it becomes", "What it becomes", "How it is", "How it stands"};
    private static final Mark[] MARKS = {Mark.PROFILE, Mark.MASK, Mark.BUILD, Mark.HEART, Mark.BEHAVIOR};
    private static final int ROWS = 9;
    private static final ResourceLocation SEAL = HydeOrderWheel.texture("orders/seal"), BANNERS = HydeOrderWheel.texture("orders/banners"),
            ICONS = HydeOrderWheel.texture("orders/icons");

    /** What Copy took, for as long as the game runs. */
    private static BeastSheet copied;
    private static String copiedSpecies = "";

    /** Somewhere that answers the mouse, in window pixels: a click, or a line to drag along, straight across unless {@code along} says how far. */
    private record Spot(double x, double y, double w, double h, Runnable click, DoubleConsumer drag, double from, double span, int part, DoubleBinaryOperator along) {
        boolean over(double mx, double my) { return mx >= x && my >= y && mx < x + w && my < y + h; }
        void drag(double mx, double my) { drag.accept(Mth.clamp(along == null ? (mx - from) / span : along.applyAsDouble(mx, my), 0, 1)); }
    }
    /** One line of the right-hand sheet. {@code sense}: 1 for the better, -1 for the worse, 0 for neither. */
    private record Row(String label, String before, String after, int sense) {
        boolean moved() { return !before.equals(after); }
    }

    private final CreatureMount beast;
    private final String species;
    private final BeastSheetPayload before;
    private BeastSheetPayload told;
    private BeastSheet now;
    private String ownerName;
    /** Changed and not sent yet; changed at all since opening; and the count of what was sent. */
    private int dirty, touched, serial, age;

    private final MountMotion motion = new MountMotion();
    private final long opened = Util.getMillis();
    private long turned, closing, lastFrame;
    private int page, next, from;
    private final float[] tabs = new float[TABS.length];
    private float scale, leftX, leftY, rightX, rightY;
    private boolean inspecting, rotating;
    private final List<Spot> spots = new ArrayList<>();
    private Spot held;
    /** The scale of its temperament last pulled at. */
    private int pulled = -1;
    private String tip;
    /** The part being written by hand, 0 for none, and what is written so far. */
    private int writing;
    private String text = "";
    // where what is being drawn has its corner, and whether it answers
    private float atX, atY;
    private boolean live;

    private BeastEditorScreen(CreatureMount beast, BeastSheetPayload first) {
        super(Component.translatable("item.merlins_inferno.beast_editor"));
        this.beast = beast;
        species = Beasts.species(beast);
        before = told = first;
        now = first.sheet().copy();
        ownerName = first.ownerName();
    }

    @EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
    static final class Opening {
        @SubscribeEvent static void setup(FMLClientSetupEvent event) { event.enqueueWork(() -> BeastSheetPayload.reader = BeastEditorScreen::hear); }
    }

    private static void hear(BeastSheetPayload told) {
        var mc = Minecraft.getInstance();
        if (mc.screen instanceof BeastEditorScreen open && open.beast.getId() == told.entityId() && told.serial() >= 0) open.told(told);
        else if (told.serial() < 0 && mc.screen == null && mc.level != null && mc.level.getEntity(told.entityId()) instanceof CreatureMount beast) {
            mc.setScreen(new BeastEditorScreen(beast, told));
            sound(1.1F, .8F);
        }
    }
    private void told(BeastSheetPayload news) {
        if (news.serial() < serial) return; // from before the last change
        told = news;
        BeastSheet fresh = news.sheet().copy();
        // What is under the hand right now stays under it.
        int mine = dirty | (held == null ? 0 : held.part);
        fresh.take(now, mine);
        now = fresh;
        if ((mine & OWNER) == 0) ownerName = news.ownerName();
    }
    private void send(int parts) {
        PacketDistributor.sendToServer(new BeastEditPayload(beast.getUUID(), ++serial, parts, now.copy()));
        dirty = 0;
    }
    private void change(int parts) {
        dirty |= parts;
        touched |= parts;
    }
    private static void sound(float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, pitch, volume));
    }

    @Override public boolean isPauseScreen() { return false; }
    @Override protected void init() {
        scale = Math.min(1F, Math.min(width / NEED_W, height / NEED_H));
        float edge = Math.max(EDGE * scale, (width - WIDEST * scale) / 2);
        leftX = edge;
        leftY = (height - LEFT_H * scale) / 2;
        rightX = width - edge - RIGHT_W * scale;
        rightY = (height - RIGHT_H * scale) / 2;
        if (!inspecting) {
            inspecting = true;
            InspectionCamera.open(this, beast, weight());
        }
        InspectionCamera.frame(this, (rightX - leftX - (LEFT_W + 16) * scale) / width);
    }
    private static float weight() { return MountHudConfig.MOTION.get().floatValue(); }

    @Override public void tick() {
        if (closing != 0) {
            if (Util.getMillis() - closing >= CLOSE_MS) super.onClose();
            return;
        }
        if (beast.isRemoved() || !beast.isAlive() || !minecraft.player.isCreative() || !minecraft.player.isHolding(ModItems.BEAST_EDITOR.get())) {
            onClose();
            return;
        }
        if (dirty != 0) send(dirty);
        else if (++age % 10 == 0) send(0);
    }
    @Override public void onClose() {
        if (closing != 0) return;
        write(0);
        if (dirty != 0) send(dirty);
        InspectionCamera.leave(this);
        if (weight() == 0) super.onClose();
        else closing = Util.getMillis();
    }

    // ---- the whole of it

    private float since(float at, float span) {
        return weight() == 0 ? 1 : MountMotion.unit((Util.getMillis() - opened - at * weight()) / (span * weight()));
    }
    private float away(float delay) {
        float leaving = closing == 0 ? 0 : MountMotion.unit((Util.getMillis() - closing) / CLOSE_MS);
        return Math.max(1 - PaperMotion.out(since(SHEETS_AT + delay, SHEET_MS)), leaving * leaving);
    }
    private float turning() {
        if (turned == 0 || weight() == 0) return -1;
        float t = (Util.getMillis() - turned) / (TURN_MS * weight());
        return t >= 1 ? -1 : Math.max(0, t);
    }

    @Override public void renderBackground(GuiGraphics g, int x, int y, float dt) {}
    @Override public void render(GuiGraphics g, int x, int y, float dt) {
        long time = Util.getMillis();
        float ms = Math.min(100, time - lastFrame), weight = weight();
        lastFrame = time;
        motion.update(time, weight, true, now.bond, now.health * told.maxHealth(), told.maxHealth(), Math.round(now.stamina * told.maxStamina()), told.maxStamina(), false, -1, -1);
        spots.clear();
        tip = null;
        Paper.vignette(g, width, height, InspectionCamera.amount());
        if (InspectionCamera.cut() > 0) g.fill(0, 0, width, height, Math.round(235 * InspectionCamera.cut()) << 24 | 0x06050a);
        boolean ready = closing == 0 && since(SHEETS_AT, SHEET_MS) >= 1;
        view(g, x, y, ready);

        if (page != next && (weight == 0 || time - turned >= TURN_MS / 2 * weight)) page = next;
        float turn = turning(), slide = -(leftX + (LEFT_W + 100) * scale);
        at(leftX, leftY, ready && turn < 0);
        var left = art(g, x, y);
        g.pose().pushPose();
        g.pose().translate(leftX + slide * away(0), leftY, 0);
        g.pose().scale(scale, scale, 1);
        tabs(left, ms, turn);
        g.pose().popPose();
        if (turn < 0) {
            leftSheet(g, 1, 0, -1, left, slide * away(70));
            leftSheet(g, 0, 0, page, left, slide * away(0));
        } else {
            // The two sheets trade places, as the profile's do.
            float e = turn * turn * (3 - 2 * turn), arc = Mth.sin(Mth.PI * turn);
            var dead = art(g, -1e4, -1e4);
            boolean under = turn < .5F;
            if (under) leftSheet(g, 1 - e, arc, next, dead, 0);
            leftSheet(g, e, -arc, from, dead, 0);
            if (!under) leftSheet(g, 1 - e, arc, next, dead, 0);
        }

        slide = width - rightX + 30 * scale;
        g.pose().pushPose();
        g.pose().translate(rightX + slide * away(70), rightY, 0);
        g.pose().scale(scale, scale, 1);
        Paper.RIGHT_BACK.draw(g, -8, -5, 1);
        g.pose().popPose();
        at(rightX, rightY, ready);
        g.pose().pushPose();
        g.pose().translate(rightX + slide * away(0), rightY, 0);
        g.pose().scale(scale, scale, 1);
        Paper.RIGHT_FRONT.draw(g, 0, 0, 1);
        results(art(g, x, y));
        g.pose().popPose();
        if (tip != null && held == null && !rotating) g.renderTooltip(font, Component.literal(tip), x, y);
    }

    private void at(float x, float y, boolean answers) {
        atX = x;
        atY = y;
        live = answers;
    }
    private ProfileArt art(GuiGraphics g, double x, double y) { return new ProfileArt(g, font, (x - atX) / scale, (y - atY) / scale, 1); }

    /** A place to click on the sheet being drawn. True while the mouse is on it. */
    private boolean spot(ProfileArt a, int x, int y, int w, int h, String says, Runnable click) {
        if (!live) return false;
        if (click != null) spots.add(new Spot(atX + x * scale, atY + y * scale, w * scale, h * scale, click, null, 0, 1, 0, null));
        boolean over = held == null && a.over(x, y, w, h);
        if (over && says != null) tip = says;
        return over && click != null;
    }
    /** A line to drag along, from {@code x} on for {@code w}. */
    private void line(int x, float w, int y, int h, int part, DoubleConsumer drag) {
        if (live) spots.add(new Spot(atX + (x - 6) * scale, atY + y * scale, (w + 12) * scale, h * scale, null, drag, atX + x * scale, w * scale, part, null));
    }

    private void view(GuiGraphics g, int x, int y, boolean ready) {
        float shown = closing == 0 ? since(TAGS_AT, 300) : 0;
        if (shown <= 0) return;
        at(width / 2F, height, ready);
        var a = new ProfileArt(g, font, (x - atX) / scale, (y - atY) / scale, shown);
        g.pose().pushPose();
        g.pose().translate(atX, atY, 0);
        g.pose().scale(scale, scale, 1);
        a.centered("Drag to turn  \u00b7  Scroll to zoom", 0, -21, 11, 0xffd9cfc0, true, 150);
        a.icon(Mark.TURN, -84, -17, 14, spot(a, -94, -27, 20, 20, "Reset view", InspectionCamera::reset) ? 0xffffffff : 0xffb9aca2);
        a.icon(Mark.EXPAND, 84, -17, 14, spot(a, 74, -27, 20, 20, "Toggle zoom", InspectionCamera::toggleCloseUp) ? 0xffffffff : 0xffb9aca2);
        g.pose().popPose();
    }

    private void tabs(ProfileArt a, float ms, float turn) {
        for (int i = 0; i < TABS.length; i++) {
            int tab = i, y = TAB_Y + i * TAB_STEP;
            boolean active = page == i, hover = spot(a, LEFT_W, y, Math.round(tabs[i]), TAB_H, active ? null : TABS[i], () -> turn(tab));
            float want = active ? a.ribbonOpen(TABS[i]) : hover ? 44 : 38;
            want *= PaperMotion.out(since(TAGS_AT + 60 * i, TAG_MS)) * (turn < 0 ? 1 : 1 - Mth.sin(Mth.PI * turn));
            tabs[i] = weight() == 0 ? want : Mth.lerp(1 - (float) Math.exp(-ms / 55), tabs[i], want);
            int length = Math.round(tabs[i]);
            a.ribbon(active, LEFT_W, length, y);
            if (length > 4) {
                a.g.fill(LEFT_W - 4, y + 1, LEFT_W + 1, y + TAB_H - 1, 0x40000000);
                a.g.fill(LEFT_W + 1, y + 1, LEFT_W + 3, y + TAB_H - 1, 0x1c000000);
            }
            // The plain marks, not the coloured ones: they are tinted to the ribbon.
            if (length > 30) a.icon(MARKS[i].plain(), LEFT_W + length - 29, y + 10, MARKS[i] == Mark.MASK ? 12 : 14, active || hover ? CREAM : 0xffd6bf9c);
            if (active && length > a.ribbonOpen(TABS[i]) - 6) a.right(TABS[i], LEFT_W + length - 38, y + 6, 11, CREAM, false, 99);
        }
    }
    private void turn(int tab) {
        if (tab == next) return;
        turned = Util.getMillis();
        from = page;
        next = tab;
        sound(1.1F, .7F);
    }

    private void leftSheet(GuiGraphics g, float k, float arc, int chapter, ProfileArt a, float slide) {
        g.pose().pushPose();
        g.pose().translate(leftX + slide + Mth.lerp(k, 0, -3) * scale + arc * LEFT_W * .34F * scale, leftY + Mth.lerp(k, 0, 3) * scale + Math.abs(arc) * 6 * scale, 0);
        g.pose().scale(scale, scale, 1);
        g.pose().translate(LEFT_W / 2F, LEFT_H / 2F, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(Mth.lerp(k, 0, -2.2F) + 2.4F * arc));
        g.pose().translate(-LEFT_W / 2F, -LEFT_H / 2F, 0);
        Paper.LEFT_FRONT.drawLit(g, 0, 0, Mth.lerp(k, 1, .8F));
        if (chapter >= 0) {
            heading(a);
            switch (chapter) {
                case 0 -> identity(a);
                case 1 -> temperament(a);
                case 2 -> traits(a);
                case 3 -> condition(a);
                default -> bond(a);
            }
        }
        g.pose().popPose();
    }

    // ---- what the pages are made of

    private void heading(ProfileArt a) {
        boolean busy = writing == NAME, hover = spot(a, 27, 12, 110, 18, busy ? "Enter to save \u00b7 Esc to cancel" : "Rename", () -> write(NAME));
        String name = busy ? text + "|" : now.name.isEmpty() ? beast.getType().getDescription().getString() : now.name;
        int room = 86, center = LEFT_W / 2;
        while (a.width(name, 11, false) > room && name.length() > 2)
            name = busy ? name.substring(1) : name.substring(0, name.length() - 2).stripTrailing() + "\u2026";
        int natural = a.width(name, 17, false), wide = Math.min(room, natural), left = center - (wide + 24) / 2;
        a.icon(now.female ? Mark.FEMALE : Mark.MALE, left + 5, 20, 12, now.female ? FEMALE : MALE);
        a.text(name, left + 13, 14 + Math.round(9 * (1 - wide / (float) Math.max(1, natural))), 17, busy ? RED : INK, false, room);
        a.icon(Mark.EDIT, left + 19 + wide, 20, 9, hover ? INK : MUTED);
        a.centered(word(coat()) + " " + beast.getType().getDescription().getString() + " \u00b7 " + stageName(), center, 30, 11, MUTED, true, 112);
        a.rule(IN, 43, WIDE, RULE);
    }
    /** What its coat is called. */
    private String coat() { return Beasts.coatKey(beast, now.dyes); }
    private String stageName() {
        var all = Beasts.stages(beast);
        return word(all.isEmpty() ? beast.ageStageKey() : all.get(stage()).nameKey());
    }
    private int stage() {
        var all = Beasts.stages(beast);
        int at = 0;
        for (int i = 0; i < all.size(); i++) if (now.age >= all.get(i).fromDay() * Beasts.DAY) at = i;
        return at;
    }
    private static String word(String key) { return Component.translatable(key).getString(); }
    private static String count(long n, String one) { return n + " " + one + (n == 1 ? "" : "s"); }

    private void head(ProfileArt a, String word, int y, String value) {
        a.text(word, IN, y, 13, INK, false, 80);
        if (value != null) a.right(value, OUT, y + 1, 12, RED, false, 80);
    }

    /** {@code why}: what keeps it from being pressed, or null. */
    private void button(ProfileArt a, String word, int x, int y, int w, boolean on, Mark mark, int ink, String why, String says, Runnable click) {
        boolean off = why != null, hover = spot(a, x, y, w, 17, off ? why : says, off ? null : click);
        int rim = on ? RED : off ? LINE : hover ? INK : MUTED, body = on ? RED : hover ? 0xfff3e6c8 : 0xffeadbbd;
        a.g.fill(x + 1, y, x + w - 1, y + 17, rim);
        a.g.fill(x, y + 1, x + w, y + 16, rim);
        a.g.fill(x + 1, y + 1, x + w - 1, y + 16, body);
        a.centered(word, x + w / 2 + (mark == null ? 0 : 5), y + 2, 12, on ? CREAM : off ? PALE : INK, false, w - (mark == null ? 8 : 18));
        if (mark != null) a.icon(mark, x + 8, y + 8, 10, on ? CREAM : ink);
    }

    private static void diamond(ProfileArt a, int x, int y, boolean lit) {
        for (int d = -4; d <= 4; d++) {
            int k = 4 - Math.abs(d);
            a.g.fill(x - k, y + d, x + k + 1, y + d + 1, lit ? 0xff7c1f1c : 0xff9c8a76);
            if (k > 0) a.g.fill(x - k + 1, y + d, x + k, y + d + 1, lit ? d < 0 ? 0xffd0443c : 0xffb0332e : 0xffdccba8);
        }
    }

    /** A ruled line with its notches. A hollow mark stays where it was when the editor was opened. */
    private void slider(ProfileArt a, int y, double at, double was, double[] notches, int part, DoubleConsumer drag) {
        int x = IN + 3, w = WIDE - 6;
        a.g.fill(x, y, x + w, y + 1, RULE);
        for (double notch : notches) a.g.fill(x + (int) (notch * w), y - 3, x + (int) (notch * w) + 1, y + 4, RULE);
        int px = x + (int) Math.round(at * w), old = x + (int) Math.round(was * w);
        a.g.fill(x, y - 1, px, y + 2, RED);
        if (old != px) diamond(a, old, y, false);
        diamond(a, px, y, true);
        line(x, w, y - 7, 15, part, drag);
    }

    private void option(ProfileArt a, String title, String about, int y, boolean on, String why, Runnable flip) {
        a.text(title, IN, y, 13, why == null ? INK : MUTED, false, 106);
        a.lines(about, IN, y + 14, 106, MUTED);
        a.toggle(125, y + 1, on, spot(a, IN, y - 2, WIDE, 27, why, why == null ? flip : null), why != null);
    }

    // ---- first page

    private void identity(ProfileArt a) {
        head(a, "Coat", 50, null);
        pigments(a);
        int down = 26;
        if (beast instanceof HydeEntity) hydeDyes(a);
        else if (beast instanceof KrandalEntity) krandalDyes(a);
        else if (beast instanceof CourserEntity) courserDyes(a);
        else dyes(a);
        a.rule(IN, 124 + down, WIDE, RULE);
        a.text("Sex", IN, 134 + down, 13, INK, false, 40);
        button(a, "Female", 54, 132 + down, 54, now.female, Mark.FEMALE, FEMALE, null, null, () -> sex(true));
        button(a, "Male", 111, 132 + down, 40, !now.female, Mark.MALE, MALE, null, null, () -> sex(false));
        a.rule(IN, 159 + down, WIDE, RULE);
        var stages = Beasts.stages(beast);
        long days = now.age / Beasts.DAY;
        head(a, "Age", 169 + down, writing == AGE ? text + "|" : count(days, "day"));
        spot(a, 90, 168 + down, 61, 15, writing == AGE ? "Enter to save \u00b7 Esc to cancel" : "Write it", () -> write(AGE));
        // The young stages are short: they get more of the line than their days would.
        double most = Beasts.grownDay(beast);
        slider(a, 196 + down, ruler(now.age, most), ruler(before.sheet().age, most), stages.stream().mapToDouble(s -> ruler(s.fromDay() * Beasts.DAY, most)).toArray(), AGE, v -> {
            now.age = Math.round(v * v * most) * Beasts.DAY;
            change(AGE);
        });
        int rows = (stages.size() + 2) / 3, step = rows > 2 ? 16 : 18, under = 218 + down + rows * step - (rows > 2 ? 3 : 0);
        for (int i = 0; i < stages.size(); i++) {
            int sx = IN + i % 3 * 46 + 1, sy = 211 + down + i / 3 * step;
            long day = stages.get(i).fromDay();
            boolean on = stage() == i, hover = spot(a, sx, sy, 44, 15, "From " + count(day, "day"), () -> {
                now.age = day * Beasts.DAY;
                change(AGE);
            });
            if (on || hover) a.g.fill(sx, sy, sx + 44, sy + 15, on ? CHOSEN : 0x40ceb990);
            a.centered(word(stages.get(i).nameKey()), sx + 22, sy + 2, 10.5F, on ? RED : hover ? INK : MUTED, false, 42);
        }
        a.rule(IN, under, WIDE, RULE);
        a.centered("Click a number to write it.", LEFT_W / 2, under + 9, 10, MUTED, true, WIDE);
    }
    /** Its own colours, or none, or only black: the colours stay under either, and can be changed there for its young. */
    private void pigments(ProfileArt a) {
        Pigment is = pigment();
        Melanin[] all = {Melanin.NONE, Melanin.ALBINO, Melanin.MELANISTIC};
        int x = OUT + 1;
        for (int i = all.length - 1; i >= 0; i--) {
            Melanin to = all[i];
            String name = i == 0 ? "Own" : word(to.shown().translationKey());
            int w = a.width(name, 10, false) + 5;
            x -= w + 1;
            boolean on = is == to.shown(), hover = spot(a, x, 48, w, 15, i == 0 ? "Its own colours" : i == 1 ? "White, whatever its colours" : "Black, whatever its colours", () -> {
                if (pigment() == to.shown()) return;
                now.dyes = beast instanceof HydeEntity ? HydeCoat.byId(now.dyes).with(to).id() : beast instanceof KrandalEntity ? KrandalCoat.byId(now.dyes).with(to).id()
                        : beast instanceof CourserEntity ? CourserCoat.byId(now.dyes).with(to).id()
                        : WyvernCoat.byId(now.dyes).with(to).id();
                change(COAT);
            });
            int rim = on ? RED : hover ? INK : MUTED;
            a.g.fill(x + 1, 48, x + w - 1, 63, rim);
            a.g.fill(x, 49, x + w, 62, rim);
            a.g.fill(x + 1, 49, x + w - 1, 62, on ? RED : hover ? 0xfff3e6c8 : 0xffeadbbd);
            a.centered(name, x + w / 2, 50, 10, on ? CREAM : INK, false, w);
        }
    }
    private Pigment pigment() {
        return beast instanceof HydeEntity ? HydeCoat.byId(now.dyes).pigment() : beast instanceof KrandalEntity ? KrandalCoat.byId(now.dyes).pigment() : beast instanceof CourserEntity ? CourserCoat.byId(now.dyes).pigment() : WyvernCoat.byId(now.dyes).pigment();
    }
    /** The part being dyed, and its colour: one that cannot be seen on it is told to be hidden. */
    private void dyed(ProfileArt a, String part, String colour, boolean hides) {
        a.text(part, IN, 91, 11, MUTED, true, 76);
        a.right(hides && pigment() != Pigment.OWN ? "Hidden: " + colour : colour, OUT, 91, 11, RED, false, WIDE - 4 - Math.min(76, a.width(part, 11, true)));
    }
    /** The part of a wyvern being dyed. */
    private Part part = Part.BODY;
    /** A dab of colour for each part of it, and under them the table for the one that is picked. */
    private void dyes(ProfileArt a) {
        var coat = WyvernCoat.byId(now.dyes);
        var parts = WyvernCoat.parts(coat.species);
        int step = parts.size() > 6 ? 20 : 23, x = IN + (WIDE - (parts.size() - 1) * step - 17) / 2;
        for (Part one : parts) {
            var dye = coat.shown(one);
            var under = coat.carried(one);
            boolean on = one == part, hover = spot(a, x, 67, 17, 17, PARTS[one.ordinal()] + " \u00b7 " + word(dye.translationKey()) + (under == dye ? "" : ", carries " + word(under.translationKey())), () -> part = one);
            dab(a, x, 67, 17, dye.colour(one), on ? RED : hover ? INK : MUTED, on);
            x += step;
        }
        dyed(a, PARTS[part.ordinal()], word(coat.shown(part).translationKey()), true);
        var table = WyvernDye.of(part);
        for (int i = 0; i < table.size(); i++) {
            var dye = table.get(i);
            int dx = IN + 4 + i % 11 * 12, dy = 106 + i / 11 * 13;
            boolean on = coat.shown(part) == dye, hover = spot(a, dx, dy, 11, 12, word(dye.translationKey()) + (dye.rare() ? " \u00b7 rare" : ""), () -> {
                now.dyes = coat.with(part, dye).id();
                change(COAT);
            });
            dab(a, dx, dy, 10, dye.colour(part), on ? RED : hover ? INK : 0xffb9a688, on);
        }
    }
    /** The part of a Hyde or a Krandal being dyed: its coat or its hide first. */
    private int dyed;
    private static final String[] HYDE_PARTS = {"Coat", "Belly", "Muzzle", "Paws and skin", "Tone"},
            KRANDAL_PARTS = {"Hide", "Bands", "Flecks", "Plates and tail fin", "Belly", "Webs and gills", "Claws", "Eyes", "Markings"};
    private void hydeDyes(ProfileArt a) {
        var coat = HydeCoat.byId(now.dyes);
        var parts = HydePhenotype.Part.values();
        int n = HYDE_PARTS.length, tone = n - 1, x = IN + (WIDE - (n - 1) * 23 - 17) / 2;
        String[] shows = new String[n];
        for (int i = 0; i < n; i++) {
            String under = "";
            int colour = coat.coat.tone(i == tone ? 3 : 2);
            if (i == 0) {
                shows[i] = word(coat.coat.translationKey());
                if (coat.carried != coat.coat) under = word(coat.carried.translationKey());
            } else if (i == tone) shows[i] = coat.shade == 0 ? "As its kind" : Math.abs(coat.shade) + "% " + (coat.shade > 0 ? "lighter" : "darker");
            else {
                var part = parts[i - 1];
                shows[i] = coat.tone(part).name();
                colour = coat.tone(part).rgb();
                if (coat.carried(part) != coat.shown(part)) under = coat.coat.of(part).get(coat.carried(part)).name();
            }
            pick(a, i, x + i * 23, 17, HYDE_PARTS[i] + " \u00b7 " + shows[i] + (under.isEmpty() ? "" : ", carries " + under), colour);
            if (i == tone) a.g.fill(x + i * 23 + 1, 76, x + i * 23 + 16, 83, 0xff000000 | coat.coat.tone(1));
        }
        dyed(a, HYDE_PARTS[dyed], shows[dyed], dyed != tone);
        if (dyed == 0) for (var one : HydePhenotype.values())
            choose(a, IN + 4 + one.ordinal() % 6 * 23, 106 + one.ordinal() / 6 * 21, 16, word(one.translationKey()), one.tone(2), coat.coat == one, () -> coat.with(one).id());
        else if (dyed == tone) slider(a, 120, (coat.shade + 100) / 200.0, (HydeCoat.byId(before.sheet().dyes).shade + 100) / 200.0, new double[]{0, .5, 1}, COAT, v -> {
            now.dyes = coat.with((int) Math.round(v * 40) * 5 - 100).id();
            change(COAT);
        });
        else for (int i = 0; i < 3; i++) {
            var part = parts[dyed - 1];
            var its = coat.coat.of(part).get(i);
            int role = i;
            choose(a, IN + WIDE / 2 - 41 + i * 33, 111, 16, its.name(), its.rgb(), coat.shown(part) == i, () -> coat.with(part, role).id());
        }
    }
    private void krandalDyes(ProfileArt a) {
        var coat = KrandalCoat.byId(now.dyes);
        var parts = KrandalDye.Part.values();
        int n = KRANDAL_PARTS.length, x = IN + (WIDE - (n - 1) * 15 - 13) / 2;
        String[] shows = new String[n];
        for (int i = 0; i < n; i++) {
            boolean marks = i == parts.length;
            var part = marks ? KrandalDye.Part.HIDE : parts[i];
            KrandalDye dye = coat.shown(part), under = coat.carried(part);
            shows[i] = marks ? markings(coat.markings) : word(dye.translationKey());
            String carries = marks ? coat.carriedMarkings == coat.markings ? "" : markings(coat.carriedMarkings) : under == dye ? "" : word(under.translationKey());
            pick(a, i, x + i * 15, 13, KRANDAL_PARTS[i] + " \u00b7 " + shows[i] + (carries.isEmpty() ? "" : ", carries " + carries), dye.colour(part));
            if (marks) for (int band = 2; band < 12; band += 4) a.g.fill(x + i * 15 + 1, 67 + band, x + i * 15 + 12, 69 + band, 0xff000000 | coat.shown(KrandalDye.Part.BANDS).colour(KrandalDye.Part.BANDS));
        }
        dyed(a, KRANDAL_PARTS[dyed], shows[dyed], dyed != parts.length);
        if (dyed == parts.length) {
            int left = IN + 4;
            for (var its : new KrandalVariant[]{KrandalVariant.MIRE, KrandalVariant.TERRACOTTA}) {
                button(a, markings(its), left, 112, 62, coat.markings == its, null, 0, null, null, () -> {
                    now.dyes = coat.with(its).id();
                    change(COAT);
                });
                left += 68;
            }
            return;
        }
        var part = parts[dyed];
        var table = new ArrayList<>(KrandalDye.of(part));
        for (var first : KrandalVariant.values()) table.add(KrandalDye.of(first));
        for (int i = 0; i < table.size(); i++) {
            var dye = table.get(i);
            choose(a, IN + 4 + i % 12 * 11, 106 + i / 12 * 13, 10, word(dye.translationKey()) + (dye.rare() ? " \u00b7 rare" : ""), dye.colour(part), coat.shown(part) == dye, () -> coat.with(part, dye).id());
        }
    }
    private static final String[] COURSER_PARTS = {"Coat", "Belly", "Feathers and claws", "Horns", "Eyes", "Breed"};
    private void courserDyes(ProfileArt a) {
        var coat = CourserCoat.byId(now.dyes);
        var parts = CourserDye.Part.values();
        int n = COURSER_PARTS.length, breed = n - 1, x = IN + (WIDE - (n - 1) * 23 - 17) / 2;
        String[] shows = new String[n];
        for (int i = 0; i < n; i++) {
            String under = "";
            if (i == breed) {
                shows[i] = word(coat.breed.breedKey());
                if (coat.carriedBreed != coat.breed) under = word(coat.carriedBreed.breedKey());
            } else {
                shows[i] = word(coat.shown(parts[i]).translationKey());
                if (coat.carried(parts[i]) != coat.shown(parts[i])) under = word(coat.carried(parts[i]).translationKey());
            }
            pick(a, i, x + i * 23, 17, COURSER_PARTS[i] + " \u00b7 " + shows[i] + (under.isEmpty() ? "" : ", carries " + under), i == breed ? coat.breed.colour(CourserDye.Part.COAT) : coat.shown(parts[i]).colour(parts[i]));
            if (i == breed) a.g.fill(x + i * 23 + 1, 76, x + i * 23 + 16, 83, 0xff000000 | coat.breed.colour(CourserDye.Part.FEATHERS));
        }
        dyed(a, COURSER_PARTS[dyed], shows[dyed], dyed != breed);
        if (dyed == breed) {
            for (var one : CourserKind.values()) choose(a, IN + WIDE / 2 - 41 + one.ordinal() * 22, 111, 16, word(one.breedKey()), one.colour(CourserDye.Part.COAT), coat.breed == one, () -> coat.with(one).id());
            return;
        }
        var part = parts[dyed];
        var table = new ArrayList<>(CourserDye.of(part));
        for (var first : CourserKind.values()) table.add(CourserDye.of(first));
        for (int i = 0; i < table.size(); i++) {
            var dye = table.get(i);
            choose(a, IN + 4 + i % 12 * 11, 106 + i / 12 * 13, 10, word(dye.translationKey()) + (dye.rare() ? " \u00b7 rare" : ""), dye.colour(part), coat.shown(part) == dye, () -> coat.with(part, dye).id());
        }
    }
    private static String markings(KrandalVariant its) { return its == KrandalVariant.MIRE ? "Banded" : "Layered"; }
    /** One of the parts that can be dyed, and one of the colours for it. */
    private void pick(ProfileArt a, int i, int x, int size, String says, int colour) {
        boolean on = dyed == i, hover = spot(a, x, 67, size, size, says, () -> dyed = i);
        dab(a, x, 67, size, colour, on ? RED : hover ? INK : MUTED, on);
    }
    private void choose(ProfileArt a, int x, int y, int size, String says, int colour, boolean on, Supplier<String> dyes) {
        boolean hover = spot(a, x, y, size, size, says, () -> {
            now.dyes = dyes.get();
            change(COAT);
        });
        dab(a, x, y, size, colour, on ? RED : hover ? INK : 0xffb9a688, on);
    }
    private static final String[] PARTS = {"Body", "Belly and legs", "Membranes", "Horns and claws", "Marks", "Tail stain", "Eyes"};
    private static void dab(ProfileArt a, int x, int y, int size, int colour, int rim, boolean thick) {
        if (thick) a.g.fill(x - 1, y - 1, x + size + 1, y + size + 1, rim);
        a.g.fill(x, y, x + size, y + size, rim);
        a.g.fill(x + 1, y + 1, x + size - 1, y + size - 1, 0xff000000 | colour);
    }
    private static double ruler(long ticks, double most) { return Math.sqrt(Mth.clamp(ticks / (double) Beasts.DAY / most, 0, 1)); }
    private void sex(boolean female) {
        now.female = female;
        change(SEX);
        if (!female && now.litter > 0) {
            now.litter = 0;
            change(LITTER);
        }
    }

    // ---- second page

    /** The scales, by the fingertips or by their lines; for a creature without them, the word itself. */
    private void temperament(ProfileArt a) {
        Individuality is = Individuality.decode(now.nature, species);
        if (is == null) return;
        if (is.temperament() != null) {
            boolean pulls = held != null && held.part == NATURE;
            TemperChart chart = TemperChart.of(species);
            TemperPage.draw(a, chart, is, false, true, pulls ? pulled : live && held == null ? TemperPage.over(a, chart) : -1, pulls);
            int[] scales = TemperPage.now(is.temperament());
            for (int i = 0; i < scales.length; i++) {
                int scale = i;
                line(TemperPage.BAR, TemperPage.LONG, TemperPage.LINES + TemperPage.STEP * i, 14, NATURE, v -> pull(scale, v * 100));
                double[] tip = chart.tip(i, scales[i]);
                finger(chart, scale, tip[0], tip[1]);
            }
            return;
        }
        head(a, "Temperament", 49, null);
        for (Personality p : Personality.values()) {
            int i = p.ordinal(), x = i < 3 ? IN + i * 47 : IN + 23 + (i - 3) * 48, y = 65 + i / 3 * 17;
            boolean on = is.personality() == p, hover = spot(a, x, y, 44, 15, null, () -> nature(is.with(p)));
            if (on || hover) a.g.fill(x, y, x + 44, y + 15, on ? CHOSEN : 0x40ceb990);
            a.centered(word(p.translationKey()), x + 22, y + 2, 12, on ? RED : hover ? INK : MUTED, false, 41);
        }
        a.lines(word(is.personality().translationKey() + ".desc").replace('\n', ' '), IN, 100, WIDE, MUTED);
    }
    /** The end of one of the wing's fingers, or of a claw or a tooth, pulled along it. */
    private void finger(TemperChart chart, int scale, double x, double y) {
        if (!live) return;
        spots.add(new Spot(atX + (x - 5) * scale(), atY + (y - 5) * scale(), 11 * scale(), 11 * scale(), null, v -> pull(scale, v * 100), 0, 1, NATURE,
                (mx, my) -> chart.value(scale, (mx - atX) / scale(), (my - atY) / scale()) / 100));
    }
    private float scale() { return scale; }
    private void pull(int scale, double value) {
        pulled = scale;
        Individuality is = Individuality.decode(now.nature, species);
        if (is != null && is.temperament() != null) nature(TemperPage.with(is, scale, value));
    }

    // ---- third page

    private void traits(ProfileArt a) {
        Individuality is = Individuality.decode(now.nature, species);
        if (is == null) return;
        head(a, "Traits", 49, is.traits().size() + " of " + CreatureTraits.MAX);
        int y = traits(a, is, "Strengths", false, 66);
        y = traits(a, is, "Flaws", true, y + 7);
        a.rule(IN, y + 5, WIDE, RULE);
        y += 9;
        for (Trait t : is.traits()) {
            a.text(word(t.translationKey()), IN, y, 13, t.negative() ? MUTED : INK, false, 52);
            int line = y + 1;
            for (var e : t.effects().entrySet()) {
                double v = e.getKey().flat ? e.getValue() : e.getValue() * 100;
                a.right((v > 0 ? "+" : "\u2212") + number(Math.abs(v)) + (e.getKey().flat ? " " : "% ") + word(beast.statKey(e.getKey())), OUT, line, 10,
                        e.getKey().favourable(e.getValue()) ? GREEN : RED, true, 84);
                line += 10;
            }
            y = Math.max(y + 14, line) + 1;
        }
    }
    /** Two columns, every trait with its name; returns where they end. */
    private int traits(ProfileArt a, Individuality is, String title, boolean flaws, int y) {
        a.text(title, IN, y, 11, MUTED, true, WIDE);
        int i = 0;
        for (Trait t : CreatureTraits.forSpecies(species)) {
            if (t.negative() != flaws) continue;
            int x = IN + 70 * (i % 2), top = y + 13 + 18 * (i++ / 2);
            boolean on = is.has(t), barred = !on && is.traits().stream().anyMatch(o -> CreatureTraits.conflicts(o, t)), full = !on && is.traits().size() >= CreatureTraits.MAX,
                    last = on && is.traits().size() <= CreatureTraits.MIN;
            String why = barred ? "Goes against another of its traits" : full ? "Two at most: take one off first" : last ? "It keeps at least one" : null;
            boolean hover = spot(a, x, top, 68, 17, why, why != null ? null : () -> {
                var traits = new ArrayList<>(is.traits());
                if (!traits.remove(t)) traits.add(t);
                nature(is.with(traits));
            });
            if (on || hover) a.g.fill(x, top, x + 68, top + 17, on ? CHOSEN : 0x40ceb990);
            float seen = barred ? .28F : on || hover ? 1 : full ? .55F : .85F;
            var hand = new ProfileArt(a.g, font, 0, 0, seen);
            hand.trait(t.id(), x + 9, top + 9, 16);
            hand.text(word(t.translationKey()), x + 20, top + 4, 12, INK, false, 46);
        }
        return y + 13 + 18 * ((i + 1) / 2);
    }
    private void nature(Individuality next) {
        now.nature = next.encode();
        change(NATURE);
    }

    // ---- fourth page

    private void condition(ProfileArt a) {
        meter(a, Mark.HEART, "Health", HEALTH, now.health, told.maxHealth(), 49, () -> a.meter(motion.health, 0, 0));
        meter(a, Mark.BOLT, "Stamina", STAMINA, now.stamina, told.maxStamina(), 81, () -> a.meter(motion.stamina, 0, 0));
        meter(a, Mark.HUNGER, "Hunger", HUNGER, now.hunger / 100, 100, 113, () -> a.gauge(now.hunger / 100, 0, 0));
        button(a, "Fill everything", TEXT, 147, OUT - TEXT, false, null, 0, null, null, () -> {
            now.health = now.stamina = 1;
            now.hunger = 100;
            change(HEALTH | STAMINA | HUNGER);
        });
        a.rule(IN, 172, WIDE, RULE);
        option(a, "Cannot be hurt", "Only by a player in Creative.", 180, now.shielded, null, () -> {
            now.shielded = !now.shielded;
            change(SHIELD);
        });
        if (now.litter >= 0) litter(a);
        else if (now.rounds >= 0) rounds(a);
    }
    private void meter(ProfileArt a, Mark mark, String name, int part, float share, float most, int y, Runnable draw) {
        a.icon(mark, 21, y + 11, 16, INK);
        a.text(name, TEXT, y, 13, INK, false, 60);
        String limit = "/ " + Math.round(most);
        int edge = OUT - a.width(limit, 11, true) - 3;
        a.right(limit, OUT, y + 1, 11, MUTED, true, 40);
        boolean busy = writing == part, hover = spot(a, edge - 30, y - 1, OUT - edge + 30, 14, busy ? "Enter to save \u00b7 Esc to cancel" : "Write it", () -> write(part));
        a.right(busy ? text + "|" : "" + (int) Math.ceil(share * most - .001F), edge, y, 13, busy || hover ? RED : INK, false, 40);
        a.g.pose().pushPose();
        a.g.pose().translate(TEXT, y + 14, 0);
        a.g.pose().scale(.915F, .74F, 1);
        draw.run();
        a.g.pose().popPose();
        // The meter's own fill starts 3 texels in and is 80 long, at one and a half times its size.
        int x = Math.round(TEXT + 3 * 1.5F * .915F), px = Math.round(x + 80 * 1.5F * .915F * Mth.clamp(share, 0, 1));
        a.g.fill(px - 2, y + 12, px + 3, y + 25, 0xff7c1f1c);
        a.g.fill(px - 1, y + 13, px + 2, y + 24, 0xfff6ecd6);
        line(x, 80 * 1.5F * .915F, y + 13, 13, part, v -> set(part, (float) v));
    }
    /** One of the three, as a share. Nothing here kills it. */
    private void set(int part, float share) {
        if (part == HEALTH) now.health = Math.max(1 / Math.max(1, told.maxHealth()), share);
        else if (part == STAMINA) now.stamina = share;
        else now.hunger = share * 100;
        change(part);
    }
    private void litter(ProfileArt a) {
        String why = !now.female ? "Only a female" : now.age < HydeAge.Stage.YOUNG_ADULT.fromTicks() ? "From Young Adult" : now.owner == null ? "Only a tamed one" : null;
        a.rule(IN, 215, WIDE, RULE);
        option(a, "Expecting", now.litter > 0 ? "Born in " + time(now.litter) : "No cub on its way.", 223, now.litter > 0, why, () -> {
            now.litter = now.litter > 0 ? 0 : told.litterMost();
            change(LITTER);
        });
        if (why != null || now.litter <= 0) return;
        double most = Math.max(1, told.litterMost());
        slider(a, 259, Mth.clamp(now.litter / most, 0, 1), Mth.clamp((before.sheet().litter > 0 ? before.sheet().litter : now.litter) / most, 0, 1),
                new double[]{0, .25, .5, .75, 1}, LITTER, v -> {
                    now.litter = Math.max(20, (int) Math.round(v * most));
                    change(LITTER);
                });
    }
    private void rounds(ProfileArt a) {
        a.rule(IN, 215, WIDE, RULE);
        boolean tame = now.owner != null;
        head(a, "Taming", 223, tame ? "Tamed" : null);
        if (tame) return;
        for (int i = 0; i < 3; i++) {
            int won = i;
            button(a, i == 0 ? "Not begun" : count(i, "round"), IN + (i == 0 ? 0 : 52 + (i - 1) * 44), 240, i == 0 ? 50 : 42, now.rounds == i, null, 0, null, null, () -> {
                now.rounds = won;
                change(ROUNDS);
            });
        }
        a.lines("Won by you. Fight on within 60 s or it forgets.", IN, 262, WIDE, MUTED);
    }
    private static String time(int ticks) {
        int s = Math.max(1, Math.round(ticks / 20F));
        return s < 60 ? s + " s" : Math.round(s / 60F) + " min";
    }

    // ---- fifth page

    private void bond(ProfileArt a) {
        UUID me = minecraft.player.getUUID();
        boolean tame = now.owner != null, mine = me.equals(now.owner);
        head(a, "Owner", 49, null);
        button(a, "Wild", IN, 66, 36, !tame, null, 0, null, null, () -> own(null, ""));
        button(a, "You", IN + 38, 66, 36, mine, null, 0, null, null, () -> own(me, minecraft.player.getGameProfile().getName()));
        var others = minecraft.getConnection().getOnlinePlayers().stream().map(p -> p.getProfile()).filter(p -> !p.getId().equals(me)).toList();
        boolean theirs = tame && !mine;
        button(a, theirs ? ownerName : "Another player", IN + 76, 66, 62, theirs, null, 0, others.isEmpty() ? theirs ? ownerName : "Nobody else is here" : null,
                "Click for the next player", () -> {
                    int at = -1;
                    for (int i = 0; i < others.size(); i++) if (others.get(i).getId().equals(now.owner)) at = i;
                    var next = others.get((at + 1) % others.size());
                    own(next.getId(), next.getName());
                });
        a.rule(IN, 91, WIDE, RULE);
        head(a, "Friendship", 97, tame ? title(Friendship.values()[now.bond]) : null);
        // a plain bar, filled up to the stage it is at; pressed or dragged anywhere along it
        spot(a, IN, 114, WIDE, 15, tame ? null : "Only a tamed one", null);
        a.g.fill(IN, 118, OUT, 125, MUTED);
        a.g.fill(IN + 1, 117, OUT - 1, 126, MUTED);
        a.g.fill(IN + 1, 118, OUT - 1, 125, 0xffdccba8);
        if (tame) a.g.fill(IN + 1, 118, IN + 1 + Math.round((WIDE - 2) * (now.bond + 1) / 5F), 125, RED);
        for (int i = 1; i < 5; i++) {
            int x = IN + 1 + Math.round((WIDE - 2) * i / 5F);
            a.g.fill(x, 118, x + 1, 125, tame && i <= now.bond ? 0xffecddc0 : LINE);
        }
        if (tame) line(IN, WIDE, 114, 15, BOND, v -> {
            int stage = Mth.clamp((int) (v * 5), 0, 4);
            if (stage == now.bond) return;
            now.bond = stage;
            change(BOND);
            if (!Order.values()[now.order].available(Friendship.values()[stage])) now.order = Order.STAY.ordinal();
        });
        a.rule(IN, 136, WIDE, RULE);
        head(a, "Order", 142, tame ? word("gui.merlins_inferno.orders." + Order.values()[now.order].name().toLowerCase(Locale.ROOT)) : null);
        for (int i = 0; i < HydeOrderWheel.SECTORS.length; i++) {
            Order order = HydeOrderWheel.SECTORS[i];
            int x = IN + i * 35;
            boolean on = tame && now.order == order.ordinal(), open = tame && order.available(Friendship.values()[now.bond]);
            boolean hover = spot(a, x, 160, 33, 62, !tame ? "Only a tamed one" : open ? word("gui.merlins_inferno.orders." + order.name().toLowerCase(Locale.ROOT)) : "From Friends",
                    !open ? null : () -> {
                        now.order = order.ordinal();
                        change(ORDER);
                    });
            float seen = open ? 1 : .5F, ink = on || hover ? 1 : .58F;
            RenderSystem.enableBlend();
            RenderSystem.setShaderColor(1, 1, 1, seen);
            a.g.blit(BANNERS, x, 160, 33, 62, 55 * i, on || hover ? 0 : 104, 55, 104, 220, 208);
            RenderSystem.setShaderColor(ink, ink, ink, seen);
            a.g.blit(ICONS, x + 5, 173, 24, 24, 24 * i, 0, 24, 24, 96, 24);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            if (on) a.g.blit(SEAL, x + 10, 198, 0, 0, 12, 13, 12, 13);
        }
        a.rule(IN, 226, WIDE, RULE);
        if (!beast.grazes()) option(a, "Allow Hunting", "Looks for its own prey when hungry.", 231, now.hunting, null, () -> {
            now.hunting = !now.hunting;
            change(HUNTING);
        });
        if (flies()) option(a, "Stay active", "Keeps its chunks loaded.", 264, now.stays, !mine ? "Only one of yours" : now.bond < 4 ? "From Bonded" : null, () -> {
            now.stays = !now.stays;
            change(STAYS);
        });
    }
    private boolean flies() { return beast instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity; }
    private void own(UUID owner, String name) {
        if (java.util.Objects.equals(owner, now.owner)) return;
        // One that only changes hands keeps its friendship; the rest starts over.
        if (owner == null || now.owner == null) now.bond = 0;
        now.owner = owner;
        now.order = Order.STAY.ordinal();
        now.stays = false;
        ownerName = name;
        change(OWNER);
    }

    // ---- the right-hand sheet

    private void results(ProfileArt a) {
        a.right(TITLES[page], 142, 14, 14, INK, false, 90);
        a.icon(Mark.CLOSE, 160, 19, 14, spot(a, 150, 10, 20, 19, "Close", this::onClose) ? INK : MUTED);
        a.rule(12, 32, 154, RULE);
        int y = 37;
        for (Row row : rows()) {
            boolean moved = row.moved();
            int ink = !moved || row.sense == 0 ? INK : row.sense > 0 ? GREEN : RED, wide = Math.min(70, a.width(row.after, 10.5F, false)), x = 165 - wide - 10;
            a.right(row.after, 165, y, 10.5F, ink, false, 70);
            int room = 165 - 13 - wide - 4;
            if (moved) {
                a.g.fill(x, y + 7, x + 6, y + 8, PALE);
                a.g.fill(x + 4, y + 6, x + 5, y + 9, PALE);
                // The unit is told once, after it.
                String old = row.before.contains(" ") && row.after.contains(" ") && Character.isDigit(row.before.charAt(0)) ? row.before.substring(0, row.before.indexOf(' ')) : row.before;
                int w = Math.min(45, a.width(old, 10.5F, true));
                a.right(old, x - 4, y, 10.5F, PALE, true, 45);
                room = x - 4 - w - 13 - 4;
            }
            a.text(row.label, 13, y, 10.5F, moved ? INK : MUTED, false, Math.max(20, room));
            y += 12;
        }
        a.rule(12, 148, 154, RULE);
        button(a, "Undo all", 13, 153, 74, false, null, 0, touched == 0 ? "Nothing changed" : null, "As it was when you opened this", this::undo);
        button(a, "Randomize", 91, 153, 74, false, null, 0, null, "Coat, sex, age and nature", this::randomize);
        button(a, "Copy", 13, 172, 74, false, null, 0, null, "To paste on another creature", () -> {
            copied = now.copy();
            copiedSpecies = species;
        });
        button(a, "Paste", 91, 172, 74, false, null, 0, copied == null ? "Nothing copied" : null,
                species.equals(copiedSpecies) ? "All but its name and owner" : "What both species share", this::paste);
    }

    private void undo() {
        int parts = touched;
        // What hangs on what is put back goes back with it.
        if ((parts & OWNER) != 0) parts |= BOND | ORDER | HUNTING | STAYS | ROUNDS | LITTER;
        if ((parts & BOND) != 0) parts |= ORDER | STAYS;
        if ((parts & SEX) != 0) parts |= LITTER;
        now.take(before.sheet(), parts);
        if ((parts & OWNER) != 0) ownerName = before.ownerName();
        send(parts);
        touched = 0;
    }
    private void randomize() {
        if (dirty != 0) send(dirty);
        send(RANDOM);
        touched |= COAT | SEX | AGE | NATURE;
    }
    private void paste() {
        int parts = SEX | NATURE | HEALTH | STAMINA | HUNGER | SHIELD | HUNTING;
        if (species.equals(copiedSpecies)) parts |= COAT | AGE;
        if (now.owner != null && copied.owner != null) parts |= BOND | ORDER;
        BeastSheet from = copied.copy();
        // Traits this species cannot have are left out, and with none left its own stay.
        Individuality nature = Individuality.decode(from.nature, species);
        if (nature == null || nature.traits().isEmpty()) parts &= ~NATURE;
        else from.nature = nature.encode();
        now.take(from, parts);
        change(parts);
    }

    private List<Row> rows() {
        if (page == 3) return conditionRows();
        if (page == 4) return bondRows();
        List<Row> all = new ArrayList<>();
        for (Line line : told.lines()) {
            Line old = before.lines().stream().filter(l -> l.label().equals(line.label())).findFirst().orElse(line);
            all.add(new Row(line.label(), shown(old), shown(line), (int) Math.signum(line.value() - old.value()) * line.better()));
        }
        return fit(all, ROWS);
    }
    /** The first so many, but never without one that has changed while another shown has not. */
    static <T> List<T> fit(List<T> all, int most, java.util.function.Predicate<T> moved) {
        List<T> shown = new ArrayList<>(all.subList(0, Math.min(most, all.size())));
        for (int i = most; i < all.size(); i++) {
            if (!moved.test(all.get(i))) continue;
            int spare = shown.size() - 1;
            while (spare >= 0 && moved.test(shown.get(spare))) spare--;
            if (spare < 0) break;
            shown.remove(spare);
            shown.add(all.get(i));
        }
        return shown;
    }
    private static List<Row> fit(List<Row> all, int most) { return fit(all, most, Row::moved); }
    private static String shown(Line line) {
        return line.pattern().equals("yes") ? yes(line.value() > 0) : String.format(Locale.ROOT, line.pattern(), number(line.value()));
    }
    private static String yes(boolean is) { return is ? "Yes" : "No"; }
    private static String number(double n) { return String.format(Locale.ROOT, "%.1f", n).replaceFirst("[.]0$", ""); }

    private static Row row(String label, double before, double after) {
        return new Row(label, "" + Math.round(before), "" + Math.round(after), (int) Math.signum(after - before));
    }
    private static Row row(String label, boolean before, boolean after, int sense) { return new Row(label, yes(before), yes(after), after ? sense : -sense); }
    private List<Row> conditionRows() {
        BeastSheet was = before.sheet();
        List<Row> all = new ArrayList<>();
        all.add(row("Health", was.health * before.maxHealth(), now.health * told.maxHealth()));
        all.add(row("Stamina", was.stamina * before.maxStamina(), now.stamina * told.maxStamina()));
        all.add(row("Hunger", was.hunger, now.hunger));
        all.add(row("Can be hurt", !was.shielded, !now.shielded, -1));
        if (now.litter >= 0) {
            all.add(row("Expecting", was.litter > 0, now.litter > 0, 0));
            all.add(new Row("Born in", was.litter > 0 ? time(was.litter) : "\u2013", now.litter > 0 ? time(now.litter) : "\u2013", 0));
        }
        if (now.rounds >= 0 && now.owner == null) all.add(row("Rounds won", was.rounds, now.rounds));
        return all;
    }
    private List<Row> bondRows() {
        BeastSheet was = before.sheet();
        UUID me = minecraft.player.getUUID();
        List<Row> all = new ArrayList<>();
        all.add(new Row("Owner", owner(was, before.ownerName()), owner(now, ownerName), 0));
        all.add(new Row("Friendship", was.owner == null ? "None" : title(Friendship.values()[was.bond]), now.owner == null ? "None" : title(Friendship.values()[now.bond]),
                Integer.compare(now.owner == null ? -1 : now.bond, was.owner == null ? -1 : was.bond)));
        all.add(row("Yours to ride", me.equals(was.owner), me.equals(now.owner), 1));
        if (flies()) {
            all.add(row("Comes when called", me.equals(was.owner) && was.bond >= 2, me.equals(now.owner) && now.bond >= 2, 1));
            all.add(row("Can stay active", me.equals(was.owner) && was.bond >= 4, me.equals(now.owner) && now.bond >= 4, 1));
        }
        all.add(new Row("Order", order(was), order(now), 0));
        all.add(row("Hunts for itself", was.hunting, now.hunting, 0));
        return all;
    }
    private String owner(BeastSheet s, String name) { return s.owner == null ? "None" : s.owner.equals(minecraft.player.getUUID()) ? "You" : name; }
    private static String order(BeastSheet s) { return s.owner == null ? "None" : title(Order.values()[s.order]); }

    // ---- the hand

    /** Starts writing a part, once what was being written before is kept. 0 only ends it. */
    private void write(int part) {
        if (writing == part && part != 0) return;
        if (writing != 0) keep();
        writing = part;
        text = part == NAME ? now.name : "";
    }
    private void keep() {
        int part = writing;
        writing = 0;
        if (part == NAME) {
            String name = properName(text);
            if (name == null || name.equals(now.name)) return;
            now.name = name;
            change(NAME);
            return;
        }
        if (text.isEmpty()) return;
        long number = Long.parseLong(text);
        if (part == AGE) {
            now.age = Math.min(number, Beasts.grownDay(beast)) * Beasts.DAY;
            change(AGE);
        } else set(part, Mth.clamp(number / (part == HEALTH ? told.maxHealth() : part == STAMINA ? told.maxStamina() : 100F), 0, 1));
    }

    private boolean onSheet(double x, double y) {
        double u = (x - leftX) / scale, v = (y - leftY) / scale, w = (x - rightX) / scale, z = (y - rightY) / scale;
        return u >= 0 && u < LEFT_W && v >= 0 && v < LEFT_H || w >= 0 && w < RIGHT_W && z >= 0 && z < RIGHT_H;
    }
    @Override public boolean mouseClicked(double x, double y, int button) {
        if (closing != 0) return true;
        Spot hit = null;
        for (Spot s : spots) if (s.over(x, y)) hit = s;
        if (button == 0 && hit != null) {
            int was = writing;
            if (hit.drag != null) {
                write(0);
                held = hit;
                hit.drag(x, y);
            } else {
                hit.click.run();
                if (was != 0 && writing == was) write(0);
                if (page == next) sound(1.6F, .35F);
            }
            return true;
        }
        write(0);
        if (!onSheet(x, y)) rotating = true;
        return true;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (held != null) held.drag(x, y);
        else if (rotating) InspectionCamera.orbit((float) (dx * 400 / width), (float) (dy * 160 / height));
        return true;
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        held = null;
        if (rotating) InspectionCamera.settle();
        rotating = false;
        return true;
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        if (!onSheet(x, y)) InspectionCamera.zoom((float) Math.pow(1.13, dy));
        return true;
    }
    @Override public boolean charTyped(char c, int modifiers) {
        if (writing == NAME && text.length() < NAME_LENGTH && writable(c)) text += c;
        else if (writing != 0 && writing != NAME && text.length() < 4 && c >= '0' && c <= '9') text += c;
        return writing != 0;
    }
    @Override public boolean keyPressed(int key, int scan, int mods) {
        if (writing != 0) {
            if (key == 256) writing = 0;
            else if (key == 259 && !text.isEmpty()) text = text.substring(0, text.offsetByCodePoints(text.length(), -1));
            else if (key == 257 || key == 335) write(0);
            return true;
        }
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, mods);
    }
}
