package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernCallKey;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernCloth;
import dev.zsskayr.merlins_inferno.entity.creature.ties.TiesPage.Told;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.CallKind;
import dev.zsskayr.merlins_inferno.entity.wyvern.Measure;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernRoster;
import dev.zsskayr.merlins_inferno.network.MountNewsPayload;
import dev.zsskayr.merlins_inferno.network.WyvernCallPayload;
import dev.zsskayr.merlins_inferno.network.WyvernListPayload;
import dev.zsskayr.merlins_inferno.network.WyvernListPayload.Card;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Locale;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.neoforged.neoforge.network.PacketDistributor;

/** The sheet a player's mounts are called from: which of them, how far it is, and whether the land around it stays loaded; and to its sides the orders' own banners, for the one chosen. */
public final class WyvernCallScreen extends Screen {
    private static final int W = Paper.LEFT_FRONT.width, H = Paper.LEFT_FRONT.height;
    private static final int IN = 13, WIDE = 138, ROW_Y = 51, ROW_STEP = 42, ROW_H = 38, ROWS = 4, NAME_X = 58, NAME_ROOM = 76;
    private static final int[] STAY = {10, 226, 144, 42}, GO = {32, 278, 100, 17}, CALL = {13, 278, 67, 17}, SEND = {84, 278, 67, 17}, ALL = {32, 299, 100, 13};
    private static final int PALE = 0xffa8967e, SHADE = 0x96ceb990, HOVER = 0x50ceb990, CREAM = 0xfff3e6c8, RULE = 0xff8f7a64;
    private static final int FEMALE = 0xffb8434f, MALE = 0xff46688c;
    private static final float IN_MS = 320, OUT_MS = 180;

    private final long opened = Util.getMillis();
    private long closing;
    /** As the server last told it; null until it has. */
    private List<Card> all;
    private UUID chosen;
    private int scroll, age;
    /** Where each one's compass points just now, in degrees. */
    private final Map<UUID, Float> turns = new HashMap<>();
    /** The key it was opened with has been let go, and then pressed again. */
    private boolean let, again;
    private String tip;
    /** What there was to tell of them, the newest first, in place of the list; and the first line of it shown. */
    private List<Told> told = List.of();
    private boolean news;
    private int newsFrom;
    private final OrderBoardMotion banners = new OrderBoardMotion();
    /** The banner the mouse was last on. */
    private int over = -1;

    public WyvernCallScreen() { super(Component.literal("Your Mounts")); }

    /** The key was held long enough. */
    public static void open(net.minecraft.client.Minecraft mc) {
        var screen = new WyvernCallScreen();
        WyvernListPayload.reader = screen::told;
        mc.setScreen(screen);
        MountNewsPayload.reader = lines -> screen.told = lines;
        ask(WyvernCallPayload.LIST, null);
        PacketDistributor.sendToServer(MountNewsPayload.ask());
        sound(SoundEvents.BOOK_PAGE_TURN, 1.1F, .8F);
    }
    private static void ask(byte act, UUID which) { PacketDistributor.sendToServer(new WyvernCallPayload(act, Optional.ofNullable(which))); }
    private static void sound(SoundEvent sound, float pitch, float volume) {
        net.minecraft.client.Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    private void told(List<Card> cards) {
        all = cards;
        if (card() != null || cards.isEmpty()) return;
        chosen = cards.stream().filter(this::here).findFirst().orElse(cards.getFirst()).id();
    }
    private Card card() { return all == null ? null : all.stream().filter(c -> c.id().equals(chosen)).findFirst().orElse(null); }
    private boolean here(Card card) { return minecraft != null && minecraft.level != null && card.dimension().equals(minecraft.level.dimension()); }
    private double far(Card card) { return Math.hypot(card.x() - minecraft.player.getX(), card.z() - minecraft.player.getZ()); }
    private boolean ridden(Card card) { return minecraft.player.getVehicle() != null && minecraft.player.getVehicle().getUUID().equals(card.id()); }
    /** Why this one cannot be called just now, or null. */
    private String kept(Card card) {
        return ridden(card) ? "You are riding it" : !here(card) ? "Another dimension" : CallKind.of(card.coat()).flies() && minecraft.level.dimensionType().hasCeiling() ? "No open sky here" : !card.hears() ? "Too far to hear you" : null;
    }
    /** It can be told to go home, and is not on its way there. */
    private boolean sends(Card card) { return !card.called() && !ridden(card) && here(card) && card.hears(); }
    /** More than the one chosen would go. */
    private boolean several() { return all.stream().filter(c -> c.order() == Order.FOLLOW && sends(c)).count() > 1; }
    private boolean full() { return all.stream().filter(Card::keeps).count() >= WyvernRoster.KEPT_MOST; }

    @Override public boolean isPauseScreen() { return false; }
    @Override public void tick() {
        if (closing != 0 && Util.getMillis() - closing >= OUT_MS || minecraft.player == null || !minecraft.player.isAlive()) super.onClose();
        else if (++age % 20 == 0) ask(WyvernCallPayload.LIST, null); // they move, and the one called is on its way
    }
    @Override public void onClose() {
        if (PaperMotion.weight() == 0) super.onClose();
        else if (closing == 0) {
            closing = Util.getMillis();
            banners.close();
        }
    }
    @Override public void removed() {
        WyvernListPayload.reader = cards -> {};
        MountNewsPayload.reader = lines -> {};
    }
    @Override public void renderBackground(GuiGraphics g, int x, int y, float dt) {}

    // ---- drawing

    private float scale() { return Math.min(1F, Math.min(width / (float) MountHudLayout.ASIDE_WIDE, height / (H + 16F))); }
    private ProfileArt art(GuiGraphics g, double x, double y) {
        float s = scale();
        return new ProfileArt(g, font, (x - (width - W * s) / 2) / s, (y - (height - H * s) / 2) / s, 1);
    }

    @Override public void render(GuiGraphics g, int x, int y, float dt) {
        long now = Util.getMillis();
        float s = scale(), leaving = closing == 0 ? 0 : PaperMotion.unit((now - closing) / OUT_MS);
        float away = Math.max(1 - PaperMotion.out(PaperMotion.since(now, opened, 0, IN_MS)), leaving * leaving);
        tip = null;
        Paper.vignette(g, width, height, 1 - away);
        var a = art(g, x, y);
        g.pose().pushPose();
        g.pose().translate((width - W * s) / 2, (height - H * s) / 2 + away * height, 0);
        g.pose().scale(s, s, 1);
        Paper.LEFT_FRONT.draw(g, 0, 0, 1);
        sheet(a);
        g.pose().popPose();
        Card card = card();
        if (card != null && !news) orders(g, card, x, y, now);
        if (tip != null && closing == 0) g.renderTooltip(font, Component.literal(tip), x, y);
    }

    private static boolean over(ProfileArt a, int[] r) { return a.over(r[0], r[1], r[2], r[3]); }
    private static void fill(ProfileArt a, int x, int y, int w, int h, int color) { a.g.fill(x, y, x + w, y + h, a.tint(color)); }

    private void sheet(ProfileArt a) {
        a.centered("Your Mounts", W / 2, 16, 17, INK, false, 110);
        int on = word(a);
        for (int i = 0; i < 2; i++) a.centered(WORDS[i], WORD_X[i], 31, 11, news == (i == 1) ? RED : on == i ? INK : PALE, false, 50);
        a.rule(IN, 43, WIDE, RULE);
        if (news) {
            news(a);
            return;
        }
        if (all == null) return;
        if (all.isEmpty()) {
            a.lines("None yet. A mount answers once you are Friends.", 16, ROW_Y + 4, 130, MUTED);
            return;
        }
        scroll = Mth.clamp(scroll, 0, Math.max(0, all.size() - ROWS));
        for (int i = 0; i < ROWS && i + scroll < all.size(); i++) row(a, all.get(i + scroll), ROW_Y + i * ROW_STEP);
        if (all.size() > ROWS) {
            int tall = ROWS * ROW_STEP - 4, knob = Math.max(12, tall * ROWS / all.size());
            fill(a, 152, ROW_Y, 1, tall, Paper.LINE);
            fill(a, 151, ROW_Y + (tall - knob) * scroll / (all.size() - ROWS), 3, knob, MUTED);
        }
        a.rule(IN, 222, WIDE, RULE);
        Card card = card();
        if (card != null) foot(a, card);
    }

    private static final String[] WORDS = {"Mounts", "News"};
    private static final int[] WORD_X = {W / 2 - 22, W / 2 + 24};
    private static final int NEWS_Y = 52, NEWS_FOOT = 303;
    private static int word(ProfileArt a) {
        for (int i = 0; i < 2; i++) if (a.over(WORD_X[i] - 20, 28, 40, 14)) return i;
        return -1;
    }
    /** How many of its lines, from this one on, there is room for. */
    private int newsRoom(ProfileArt a, int first) {
        int y = NEWS_Y, n = 0, day = -1;
        for (var one : told.subList(first, told.size())) {
            y += (one.day() == day ? 0 : 11) + 10 * a.count(one.sentence().getString(), WIDE - 4);
            if (y > NEWS_FOOT) break;
            y += 2;
            day = one.day();
            n++;
        }
        return n;
    }
    private void news(ProfileArt a) {
        if (told.isEmpty()) {
            a.lines("Nothing yet.", 16, NEWS_Y, 130, MUTED);
            return;
        }
        int most = 0;
        while (most < told.size() - 1 && most + newsRoom(a, most) < told.size()) most++;
        newsFrom = Mth.clamp(newsFrom, 0, most);
        int shown = newsRoom(a, newsFrom);
        TiesSheet.told(a, told.subList(newsFrom, newsFrom + shown), NEWS_Y);
        if (most == 0) return;
        int tall = NEWS_FOOT - NEWS_Y, knob = Math.max(14, tall * shown / (most + shown));
        fill(a, 153, NEWS_Y, 1, tall, Paper.LINE);
        fill(a, 152, NEWS_Y + (tall - knob) * newsFrom / most, 3, knob, MUTED);
    }

    private void row(ProfileArt a, Card card, int y) {
        boolean picked = card.id().equals(chosen), here = here(card), lit = here && card.hears(), hover = a.over(IN, y, WIDE, ROW_H);
        if (picked || hover) fill(a, IN, y, WIDE, ROW_H, picked ? SHADE : HOVER);
        compass(a.g, card, 34, y + 19);
        String name = card.name().isEmpty() ? Component.translatable(CallKind.nameKey(card.coat())).getString() : card.name();
        int natural = a.width(name, 14, false), wide = Math.min(NAME_ROOM, natural);
        a.text(name, NAME_X, y + 7 + Math.round(6 * (1 - wide / (float) Math.max(1, natural))), 14, !lit ? PALE : picked ? RED : INK, false, NAME_ROOM);
        a.icon(card.female() ? Mark.FEMALE : Mark.MALE, NAME_X + wide + 7, y + 12, 9, !lit ? PALE : card.female() ? FEMALE : MALE);
        double far = far(card), pace = CallKind.of(card.coat()).pace;
        String line = !here ? "In " + placed(CruisePage.called(card.dimension())) : ridden(card) ? "With you"
                : card.leaves() ? "Going home" : card.called() ? "On its way \u00b7 " + Measure.time(far / pace) : Measure.told(far, far / pace);
        a.text(line, NAME_X, y + 23, 11, !lit ? PALE : card.called() ? RED : MUTED, true, 90);
    }
    private static String placed(String dimension) {
        return dimension.startsWith("The ") ? "the " + dimension.substring(4) : dimension.equals("Overworld") || dimension.equals("Evergarden") ? "the " + dimension : dimension;
    }
    /** Its mark on a disc of its coat's colour, turned to where it is, or upright with a point on the rim that is: straight ahead of the player is up. Grey for one in another dimension. */
    private void compass(GuiGraphics g, Card card, int x, int y) {
        String coat = card.coat();
        boolean here = here(card), flies = CallKind.of(coat).flies(), points = here && far(card) > 3 && !ridden(card);
        int size = WyvernCloth.COMPASS;
        float to = points
                ? CallNotice.turn(card.x() - minecraft.player.getX(), card.z() - minecraft.player.getZ(), minecraft.player.getYRot()) : -90;
        // told once a second, it swings over
        float turn = turns.merge(card.id(), to, (was, now) -> was + Mth.wrapDegrees(now - was) * .15F);
        ResourceLocation disc = WyvernCloth.compass(coat, here), mark = flies ? SpeedGauge.flying(WyvernCoat.byId(coat).species, false) : MountHud.symbol(coat);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(0, 0, 0, .27F);
        g.blit(disc, x - size / 2 + 1, y - size / 2 + 2, 0, 0, size, size, size, size);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        g.blit(disc, x - size / 2, y - size / 2, 0, 0, size, size, size, size);
        if (!flies) {
            MountHud.tinted(WyvernCloth.mark(coat), 1, 1);
            mark(g, mark, x + .5F, y + .5F, 0, 27);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            if (points) mark(g, WyvernCloth.pointer(), x + .5F, y + .5F, turn, WyvernCloth.POINTER);
            return;
        }
        int c = WyvernCloth.main(coat), own = WyvernCloth.mark(coat);
        // a brown mark on white needs no dark rim
        if (own == 0xffffff) RenderSystem.setShaderColor((c >> 16) / 255F * .3F, (c >> 8 & 255) / 255F * .3F, (c & 255) / 255F * .3F, 1);
        else MountHud.tinted(c, 1, 1);
        for (int i = 0; i < 8; i++) mark(g, mark, x + .5F + .85F * Mth.cos(i * Mth.PI / 4), y + .5F + .85F * Mth.sin(i * Mth.PI / 4), turn, 30);
        if (own != 0xffffff) MountHud.tinted(own, here ? 1 : 1.3F, 1);
        else if (here) RenderSystem.setShaderColor(.98F, .965F, .933F, 1);
        else RenderSystem.setShaderColor(.886F, .84F, .753F, 1);
        mark(g, mark, x + .5F, y + .5F, turn, 30);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
    private static void mark(GuiGraphics g, ResourceLocation mark, float x, float y, float turn, int size) {
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(turn));
        if (size % 2 != 0) g.pose().translate(-.5F, -.5F, 0);
        g.blit(mark, -(size / 2), -(size / 2), 0, 0, size, size, size, size);
        g.pose().popPose();
    }

    private void foot(ProfileArt a, Card card) {
        boolean locked = !card.stays() || !card.keeps() && full(), hover = over(a, STAY);
        a.text("Stay active", 16, 231, 14, locked ? PALE : INK, false, 100);
        a.lines("Keeps its chunks loaded, up to 2 km away from you.", 16, 246, 104, locked ? PALE : MUTED);
        a.toggle(123, 232, card.keeps(), hover && !locked, locked);
        if (hover && locked) tip = card.stays() ? WyvernRoster.KEPT_MOST + " already stay active" : "Needs to be Bonded";

        String why = card.called() ? null : kept(card);
        if (several()) a.centered("Send all home", W / 2, ALL[1], 12, over(a, ALL) ? RED : MUTED, true, ALL[2]);
        if (sends(card)) {
            if (why == null) button(a, "Call", CALL, RED, over(a, CALL) ? 0xffbb3a34 : RED, CREAM);
            else button(a, why, CALL, MUTED, Paper.SHEET, MUTED);
            if (card.leaves()) button(a, "Going home", SEND, MUTED, Paper.SHEET, MUTED);
            else if (!card.homed()) button(a, "No home yet", SEND, MUTED, Paper.SHEET, MUTED);
            else button(a, "Send Home", SEND, RED, over(a, SEND) ? 0xffe6c9b0 : Paper.SHEET, RED);
            return;
        }
        if (card.called()) button(a, "Cancel", GO, RED, over(a, GO) ? 0xffe6c9b0 : Paper.SHEET, RED);
        else button(a, why == null ? "Call" : why, GO, MUTED, Paper.SHEET, MUTED);
    }
    private static void button(ProfileArt a, String word, int[] at, int rim, int body, int ink) {
        int x = at[0], y = at[1], w = at[2];
        fill(a, x + 1, y, w - 2, 17, rim);
        fill(a, x, y + 1, w, 15, rim);
        fill(a, x + 1, y + 1, w - 2, 15, body);
        a.centered(word, x + w / 2, y + 4, 12, ink, false, w - 6);
    }

    // ---- the orders

    private int banner(double x, double y) {
        float s = scale();
        return MountHudLayout.aside((x - width / 2.0) / s, (y - (height - H * s) / 2) / s);
    }
    /** As on the orders' own board, with the sheet for its page. One in another dimension hears none of them, nor does one too far away for its trust. */
    private void orders(GuiGraphics g, Card card, int x, int y, long now) {
        boolean deaf = !here(card) || !card.hears();
        int selected = closing == 0 ? banner(x, y) : -1, current = -1;
        for (int i = 0; i < HydeOrderWheel.SECTORS.length; i++) if (HydeOrderWheel.SECTORS[i] == card.order()) current = i;
        banners.update(now, PaperMotion.weight(), selected, deaf, current);
        if (selected != over && closing == 0) {
            over = selected;
            if (selected >= 0) sound(SoundEvents.BOOK_PAGE_TURN, deaf ? 1.2F : 1.55F + .07F * selected, deaf ? .25F : .4F);
        }
        float s = scale();
        g.pose().pushPose();
        g.pose().translate(width / 2F, (height - H * s) / 2, 0);
        g.pose().scale(s, s, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        for (int i = 0; i < HydeOrderWheel.SECTORS.length; i++) if (i != selected) banner(g, i, current, deaf);
        if (selected >= 0) banner(g, selected, current, deaf);
        for (int i = 0; i < HydeOrderWheel.SECTORS.length; i++) {
            float shown = banners.heat(i) * banners.dropped(i == 0 || i == 2);
            if (shown < .02F) continue;
            var a = new ProfileArt(g, font, 0, 0, shown);
            Order order = HydeOrderWheel.SECTORS[i];
            String name = Component.translatable("gui.merlins_inferno.orders." + order.name().toLowerCase(Locale.ROOT)).getString();
            int middle = MountHudLayout.ASIDE[i] + HydeOrderWheel.BANNER_W / 2, low = MountHudLayout.ASIDE_TOP + HydeOrderWheel.BANNER_H + 12;
            a.centered(name, middle + 1, low + 1, 17, 0xff14100e, false, 58);
            a.centered(name, middle, low, 17, HydeOrderWheel.accent(order), false, 58);
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        g.pose().popPose();
    }
    private void banner(GuiGraphics g, int i, int current, boolean deaf) {
        HydeOrderWheel.banner(g, banners, i, MountHudLayout.ASIDE[i], MountHudLayout.ASIDE_TOP, i == current, deaf);
    }

    // ---- answering

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != 0 || closing != 0) return super.mouseClicked(x, y, button);
        var a = art(null, x, y);
        int word = word(a);
        if (word >= 0 && news != (word == 1)) {
            news = word == 1;
            newsFrom = 0;
            sound(SoundEvents.BOOK_PAGE_TURN, 1.15F, .7F);
        }
        if (word >= 0 || news || all == null) return true;
        for (int i = 0; i < ROWS && i + scroll < all.size(); i++) if (a.over(IN, ROW_Y + i * ROW_STEP, WIDE, ROW_H)) {
            chosen = all.get(i + scroll).id();
            sound(SoundEvents.BOOK_PAGE_TURN, 1.55F, .4F);
            return true;
        }
        Card card = card();
        if (card == null) return true;
        int order = banner(x, y);
        if (order >= 0) {
            if (!here(card) || !card.hears()) return true;
            Order given = HydeOrderWheel.SECTORS[order];
            ask(WyvernCallPayload.order(given), card.id());
            // the seal comes down on it at once
            all = all.stream().map(c -> c.id().equals(card.id()) ? c.with(given) : c).toList();
            sound(SoundEvents.BOOK_PUT, 1.15F, .9F);
            onClose();
            return true;
        }
        if (over(a, STAY) && card.stays() && (card.keeps() || !full())) {
            ask(card.keeps() ? WyvernCallPayload.LET : WyvernCallPayload.KEEP, card.id());
            sound(SoundEvents.BOOK_PAGE_TURN, 1.3F, .5F);
        } else if (over(a, ALL) && several()) {
            ask(WyvernCallPayload.HOME, null);
            sound(SoundEvents.BOOK_PUT, 1.15F, .9F);
            onClose();
        } else if (over(a, SEND) && sends(card)) {
            if (card.leaves() || !card.homed()) return true;
            ask(WyvernCallPayload.HOME, card.id());
            sound(SoundEvents.BOOK_PUT, 1.15F, .9F);
        } else if (over(a, GO) && card.called()) {
            ask(WyvernCallPayload.CANCEL, card.id());
            sound(SoundEvents.BOOK_PAGE_TURN, .9F, .5F);
        } else if (over(a, CALL) && sends(card) && kept(card) == null) {
            ask(WyvernCallPayload.CALL, card.id());
            sound(SoundEvents.BOOK_PUT, 1.15F, .9F);
            onClose();
        }
        return true;
    }
    @Override public boolean mouseScrolled(double x, double y, double across, double by) {
        if (news) newsFrom -= (int) Math.signum(by);
        else scroll -= (int) Math.signum(by);
        return true;
    }
    /** The key that opened it closes it, once it has been let go: the game repeats a key that is held. */
    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        if (WyvernCallKey.CALL.matches(key, scan)) {
            again = let;
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }
    @Override public boolean keyReleased(int key, int scan, int modifiers) {
        if (!WyvernCallKey.CALL.matches(key, scan)) return super.keyReleased(key, scan, modifiers);
        if (again) onClose();
        let = true;
        return true;
    }
}
