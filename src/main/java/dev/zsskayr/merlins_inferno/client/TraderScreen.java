package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.menu.TradePlaces.*;

import dev.zsskayr.merlins_inferno.client.inspection.InspectionCamera;
import dev.zsskayr.merlins_inferno.client.paper.DyedRibbon;
import dev.zsskayr.merlins_inferno.client.paper.Ink;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt.Mark;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.entity.DruidEntity;
import dev.zsskayr.merlins_inferno.entity.Trader;
import dev.zsskayr.merlins_inferno.menu.TraderMenu;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Supplier;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSelectTradePacket;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.trading.MerchantOffer;
import net.minecraft.world.item.trading.MerchantOffers;
import net.minecraft.world.phys.Vec3;

/**
 * The trades of the Druid and of the Sacred Priest, in the world itself like the creature profile: the trader stands
 * between his offers and the player's inventory. On a trade he holds out his hand, the price flies to it and the goods
 * from him to the inventory.
 */
public final class TraderScreen extends AbstractContainerScreen<TraderMenu> {
    private static final int INK = ProfileArt.INK, MUTED = ProfileArt.MUTED, PALE = 0xffa8967e, CREAM = 0xfff3e6c8, BODY = 0xffdccba8, RIM = 0xffb4a794, LIT = 0xfff8eed4;
    private static final int GREEN = 0xff3e6234, BLUE = 0xff34548a;
    private static final DyedRibbon GREEN_RIBBON = new DyedRibbon("green", GREEN), BLUE_RIBBON = new DyedRibbon("blue", BLUE);
    /** Milliseconds: when the sheets come in and the ribbons out, and the way out. */
    private static final float SHEETS_AT = 60, SHEET_MS = 280, TAGS_AT = 280, TAG_MS = 160, CLOSE_MS = 200;
    /** Seconds into the held-out hand: the price leaves, lands on it and is put away; the goods leave him and arrive. */
    private static final float PAID = .1F, LANDS = .55F, GONE = 1, GIVEN = 1.2F, HOME = 1.65F;
    private static final int ROWS = 8, ROW = 22, LIST_Y = 68, TAB_Y = 66, TAB_STEP = 25, TAB_H = 21, FOOT = 250;
    private static final int[] CLOSE = {BAG_W - 30, 12, 17, 17}, TAKE = {132, 260, 72, 24};

    /** What the ribbons sort the offers into. */
    private enum Group {
        PLANTS(() -> Items.OAK_SAPLING), GEAR(() -> Items.IRON_SWORD), BOOKS(() -> Items.ENCHANTED_BOOK), SYLVAN(ModItems.SYLVAN_PICKAXE),
        HOLY(ModItems.LYRIUM_REFINED), RELICS(() -> Items.TOTEM_OF_UNDYING);
        final Supplier<? extends net.minecraft.world.item.Item> icon;
        Group(Supplier<? extends net.minecraft.world.item.Item> icon) { this.icon = icon; }

        static Group of(boolean druid, ItemStack goods) {
            if (!druid) return goods.is(Items.TOTEM_OF_UNDYING) || goods.is(Items.BEACON) || goods.is(Items.ENCHANTED_GOLDEN_APPLE) || goods.is(ModItems.SCROLL_OF_SPLITTER.get()) ? RELICS : HOLY;
            if (goods.is(Items.ENCHANTED_BOOK)) return BOOKS;
            if (goods.is(ModItems.MUNDANE_ESSENCE.get()) || BuiltInRegistries.ITEM.getKey(goods.getItem()).getPath().startsWith("sylvan_")) return SYLVAN;
            return goods.isEnchanted() ? GEAR : PLANTS;
        }
        String title() { return word(name().toLowerCase(java.util.Locale.ROOT)); }
    }

    /** A trade on its way: the price to his hand, the goods to their slot. */
    private record Flight(TraderMenu.Deal deal, long from) {
        float at(long now) { return (now - from) / 1000F; }
    }

    private final boolean druid;
    private final int accent;
    private final DyedRibbon ribbon;
    private final long opened = Util.getMillis();
    private final List<Flight> flights = new ArrayList<>();
    private final float[] tabs = new float[Group.values().length];
    /** The offers as they last came, their groups that hold any, and the places in the whole list of those on the page. */
    private MerchantOffers offers;
    private final List<Group> groups = new ArrayList<>();
    private final List<Integer> rows = new ArrayList<>();
    private Group page;
    private MerchantOffer chosen;
    private int first, apart;
    private float fit = 1, left, top;
    private long closing, lastFrame;
    private boolean inspecting, rotating;
    private ItemStack tip = ItemStack.EMPTY;
    private String tipWord;

    public TraderScreen(TraderMenu menu, Inventory inventory, Component title) {
        super(menu, inventory, title);
        druid = menu.trader instanceof DruidEntity;
        accent = druid ? GREEN : BLUE;
        ribbon = druid ? GREEN_RIBBON : BLUE_RIBBON;
    }

    private static String word(String key) { return Component.translatable("gui.merlins_inferno.trade." + key).getString(); }

    @Override protected void init() {
        super.init();
        fit = Math.min(1, Math.min(width / (WIDTH + 20F), height / (HEIGHT + 20F)));
        int span = Mth.clamp(Mth.floor(width / fit) - 20, WIDTH, WIDEST);
        apart = span - WIDTH;
        left = (width - span * fit) / 2;
        top = (height - HEIGHT * fit) / 2;
        // the whole window is ours, so recipe viewers find no room to draw over the world
        leftPos = topPos = 0;
        imageWidth = width;
        imageHeight = height;
        if (!inspecting && menu.trader instanceof LivingEntity him) {
            inspecting = true;
            // he faces his offers, on the left
            InspectionCamera.open(this, him, PaperMotion.weight(), -1);
        }
        InspectionCamera.frame(this, (BAG_X + apart - OFFERS_W - 16) * fit / width);
    }

    @Override protected void containerTick() {
        super.containerTick();
        if (closing != 0 ? Util.getMillis() - closing >= CLOSE_MS : !(menu.trader instanceof LivingEntity him) || him.isRemoved() || !him.isAlive()) super.onClose();
    }
    @Override public void onClose() {
        InspectionCamera.leave(this);
        if (PaperMotion.weight() == 0) super.onClose();
        else if (closing == 0) closing = Util.getMillis();
    }

    // ---- the offers

    /** They come anew after every trade: the page and the choice are kept. */
    private void sort() {
        MerchantOffers now = menu.getOffers();
        if (now == offers || now == null) return;
        offers = now;
        groups.clear();
        for (Group group : Group.values()) if (offers.stream().anyMatch(o -> Group.of(druid, o.getResult()) == group)) groups.add(group);
        if (page == null || !groups.contains(page)) page = groups.isEmpty() ? null : groups.getFirst();
        fill();
        if (chosen == null) return;
        MerchantOffer was = chosen;
        chosen = null;
        for (int i = 0; i < offers.size() && chosen == null; i++) if (same(was, offers.get(i))) {
            chosen = offers.get(i);
            menu.setSelectionHint(i);
        }
    }
    private static boolean same(MerchantOffer a, MerchantOffer b) {
        return ItemStack.matches(a.getResult(), b.getResult()) && ItemStack.isSameItem(a.getBaseCostA(), b.getBaseCostA()) && a.getBaseCostA().getCount() == b.getBaseCostA().getCount();
    }
    private void fill() {
        rows.clear();
        for (int i = 0; i < offers.size(); i++) if (Group.of(druid, offers.get(i).getResult()) == page) rows.add(i);
        first = Mth.clamp(first, 0, Math.max(0, rows.size() - ROWS));
    }
    private void turn(Group to) {
        if (to == page) return;
        page = to;
        first = 0;
        fill();
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.05F, .7F));
    }
    /** Lays the price of it out, from what the player has. */
    private void choose(int index) {
        chosen = offers.get(index);
        menu.setSelectionHint(index);
        menu.tryMoveItems(index);
        minecraft.getConnection().send(new ServerboundSelectTradePacket(index));
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.4F, .35F));
    }

    /** A book goes by what is written in it, and a thing of one enchantment by both. */
    private static String name(ItemStack stack) {
        var written = EnchantmentHelper.getEnchantmentsForCrafting(stack);
        String own = stack.getHoverName().getString();
        if (written.size() != 1) return own;
        var one = written.entrySet().iterator().next();
        String enchantment = Enchantment.getFullname(one.getKey(), one.getIntValue()).getString();
        return stack.is(Items.ENCHANTED_BOOK) ? enchantment : enchantment + " " + own;
    }

    // ---- drawing

    /** How far off its place a sheet still is, 1 being out of the window. */
    private float away() {
        float leaving = closing == 0 ? 0 : PaperMotion.unit((Util.getMillis() - closing) / CLOSE_MS);
        return Math.max(1 - PaperMotion.out(PaperMotion.since(Util.getMillis(), opened, SHEETS_AT, SHEET_MS)), leaving * leaving);
    }
    private double canvasX(double x) { return (x - left) / fit; }
    private double canvasY(double y) { return (y - top) / fit; }

    @Override public void renderBackground(GuiGraphics g, int x, int y, float partial) {}
    @Override protected void renderBg(GuiGraphics g, float partial, int x, int y) {}
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {}
    @Override protected void renderSlotHighlight(GuiGraphics g, Slot slot, int x, int y, float partial) {}

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partial) {
        if (!(menu.trader instanceof LivingEntity him)) return;
        long now = Util.getMillis();
        float ms = Math.min(100, now - lastFrame), weight = PaperMotion.weight(), away = away();
        lastFrame = now;
        sort();
        var deal = menu.takeDeal();
        if (deal != null && weight > 0) flights.add(new Flight(deal, now));
        flights.removeIf(f -> f.at(now) > HOME + .3F);
        tip = ItemStack.EMPTY;
        tipWord = null;

        Paper.vignette(g, width, height, InspectionCamera.amount());
        if (InspectionCamera.cut() > 0) g.fill(0, 0, width, height, Math.round(235 * InspectionCamera.cut()) << 24 | 0x06050a);
        int mx = Mth.floor(canvasX(mouseX)), my = Mth.floor(canvasY(mouseY));
        float out = left / fit + OFFERS_W + 90;
        g.pose().pushPose();
        g.pose().translate(left, top, 0);
        g.pose().scale(fit, fit, 1);

        g.pose().pushPose();
        g.pose().translate(-out * away, 0, 0);
        var a = new ProfileArt(g, font, mx, my, 1);
        Paper.sheet(g, 3, 4, OFFERS_W, HEIGHT, true);
        tabs(a, now, ms);
        Paper.sheet(g, 0, 0, OFFERS_W, HEIGHT, false);
        offers(a, him);
        g.pose().popPose();

        g.pose().pushPose();
        g.pose().translate(BAG_X + apart + (left / fit + BAG_W + 10) * away, BAG_Y, 0);
        bag(new ProfileArt(g, font, mx - BAG_X - apart, my - BAG_Y, 1));
        g.pose().popPose();

        if (closing == 0) {
            var world = new ProfileArt(g, font, mx, my, PaperMotion.since(now, opened, TAGS_AT, 300));
            world.centered(word("view"), (OFFERS_W + BAG_X + apart) / 2, HEIGHT - 9, 11, 0xffd9cfc0, true, 170);
        }
        // the slots are the game's own to draw, once their sheets lie still
        if (away <= .001F) {
            super.render(g, mx, my, partial);
            for (Flight flight : flights) fly(g, flight, flight.at(now), him, partial);
        } else hoveredSlot = null;
        g.pose().popPose();

        if (closing != 0 || !menu.getCarried().isEmpty()) return;
        if (hoveredSlot != null && hoveredSlot.hasItem()) renderTooltip(g, mouseX, mouseY);
        else if (!tip.isEmpty()) g.renderTooltip(font, tip, mouseX, mouseY);
        else if (tipWord != null) g.renderTooltip(font, Component.literal(tipWord), mouseX, mouseY);
    }

    private void tabs(ProfileArt a, long now, float ms) {
        for (int i = 0; i < groups.size(); i++) {
            Group group = groups.get(i);
            int y = TAB_Y + TAB_STEP * i, at = group.ordinal();
            boolean open = group == page, over = tab(a.mx, a.my) == group;
            float to = (open ? a.ribbonOpen(group.title()) : over ? 44 : 38) * PaperMotion.out(PaperMotion.since(now, opened, TAGS_AT + 40 * i, TAG_MS));
            tabs[at] = PaperMotion.weight() == 0 ? to : Mth.lerp(1 - (float) Math.exp(-ms / 45), tabs[at], to);
            int length = Math.round(tabs[at]);
            if (length < 4) continue;
            ribbon.draw(a.g, open, OFFERS_W, length, y);
            // the sheet's shadow where the ribbon comes out from under it
            a.g.fill(OFFERS_W - 4, y + 1, OFFERS_W + 1, y + TAB_H - 1, 0x40000000);
            a.g.fill(OFFERS_W + 1, y + 1, OFFERS_W + 3, y + TAB_H - 1, 0x1c000000);
            if (length >= 36) a.g.renderItem(new ItemStack(group.icon.get()), OFFERS_W + length - 36, y + 2);
            if (open && length > a.ribbonOpen(group.title()) - 6) a.right(group.title(), OFFERS_W + length - 39, y + 6, 11, CREAM, false, 99);
            if (over && !open) tipWord = group.title();
        }
    }
    private Group tab(double x, double y) {
        for (int i = 0; i < groups.size(); i++) {
            double v = y - TAB_Y - TAB_STEP * i;
            if (v >= 0 && v < TAB_H && x >= OFFERS_W && x < OFFERS_W + tabs[groups.get(i).ordinal()]) return groups.get(i);
        }
        return null;
    }

    private void offers(ProfileArt a, LivingEntity him) {
        var g = a.g;
        int middle = OFFERS_W / 2, level = menu.getTraderLevel(), most = menu.trader.topLevel(), hearts = middle - (most * 13 - 3) / 2;
        a.centered(him.getDisplayName().getString(), middle, 15, 17, INK, false, 160);
        a.centered(menu.trader.progress(level, menu.getTraderXp()).getString(), middle, 33, 11, MUTED, true, 170);
        for (int i = 0; i < most; i++) {
            if (i < level) a.icon(Mark.HEART.texture, hearts + 13 * i + 5, 53, 12, 0xffffffff);
            else a.icon(Mark.HEART.plain(), hearts + 13 * i + 5, 53, 12, 0x78968670);
        }
        a.rule(13, 62, OFFERS_W - 26, 0xff8f7a64);
        int hovered = row(a.mx, a.my);
        for (int i = 0; i < ROWS && first + i < rows.size(); i++) {
            MerchantOffer offer = offers.get(rows.get(first + i));
            int y = LIST_Y + ROW * i;
            boolean out = offer.isOutOfStock();
            if (offer == chosen || hovered == i) g.fill(11, y - 1, OFFERS_W - 11, y + 20, offer == chosen ? LIT : 0x60f8eed4);
            if (offer == chosen) g.fill(11, y - 1, 13, y + 20, accent);
            goods(a, offer.getCostA(), 18, y + 1, out);
            if (!offer.getCostB().isEmpty()) goods(a, offer.getCostB(), 36, y + 1, out);
            arrow(g, 57, y + 9, out ? PALE : accent);
            goods(a, offer.getResult(), 67, y + 1, out);
            String left = out ? word("tomorrow") : String.valueOf(offer.getMaxUses() - offer.getUses());
            int room = OFFERS_W - 15 - 88 - a.width(left, 10, true) - 5;
            a.text(name(offer.getResult()), 88, y + 6, 12, out ? PALE : INK, false, room);
            a.right(left, OFFERS_W - 15, y + 7, 10, out ? PALE : MUTED, true, 60);
            if (hovered == i) tip = a.mx < 35 ? offer.getCostA() : a.mx < 55 ? offer.getCostB() : offer.getResult();
        }
        if (rows.size() > ROWS) {
            int tall = ROWS * ROW - 4, bar = tall * ROWS / rows.size();
            g.fill(OFFERS_W - 12, LIST_Y, OFFERS_W - 11, LIST_Y + tall, 0x60b4a794);
            int y = LIST_Y + (tall - bar) * first / (rows.size() - ROWS);
            g.fill(OFFERS_W - 13, y, OFFERS_W - 10, y + bar, RIM);
        }

        a.rule(13, FOOT, OFFERS_W - 26, 0xff8f7a64);
        Slot result = menu.getSlot(TraderMenu.RESULT);
        boolean ready = result.hasItem();
        for (int i = 0; i < 2; i++) {
            Slot slot = menu.getSlot(i);
            well(g, slot.x, slot.y, slot == hoveredSlot, ready && slot.hasItem() ? LIT : BODY);
            if (chosen != null && !slot.hasItem()) ghost(a, i == 0 ? chosen.getCostA() : chosen.getCostB(), slot.x, slot.y, BODY);
        }
        arrow(g, 85, DEAL_Y + 8, accent);
        g.fill(result.x - 4, result.y - 4, result.x + 20, result.y + 20, accent);
        g.fill(result.x - 3, result.y - 3, result.x + 19, result.y + 19, LIT);
        if (chosen != null && !ready) ghost(a, chosen.getResult(), result.x, result.y, LIT);
        boolean over = ready && a.over(TAKE[0], TAKE[1], TAKE[2], TAKE[3]);
        a.text(word("take"), 136, DEAL_Y + 1, 12, !ready ? PALE : over ? INK : accent, false, 66);
        a.text(word("all"), 136, DEAL_Y + 12, 10, MUTED, true, 66);
    }

    private static void arrow(GuiGraphics g, int x, int y, int color) {
        g.fill(x, y, x + 7, y + 1, color);
        g.fill(x + 5, y - 1, x + 6, y + 2, color);
        g.fill(x + 4, y - 2, x + 5, y + 3, color);
    }
    private static void well(GuiGraphics g, int x, int y, boolean over, int body) {
        g.fill(x - 1, y - 1, x + 17, y + 17, over ? ProfileArt.RED : RIM);
        g.fill(x, y, x + 16, y + 16, body);
    }
    private void goods(ProfileArt a, ItemStack stack, int x, int y, boolean out) {
        a.g.renderItem(stack, x, y);
        if (out) a.g.fill(x, y, x + 16, y + 16, 300, 0xa8ecddc0);
        else a.g.renderItemDecorations(font, stack, x, y);
    }
    /** What is wanted here and is not here yet. */
    private void ghost(ProfileArt a, ItemStack stack, int x, int y, int under) {
        if (stack.isEmpty()) return;
        a.g.renderItem(stack, x, y);
        a.g.fill(x, y, x + 16, y + 16, 300, under & 0xffffff | 0xb0000000);
        if (a.over(x - 1, y - 1, 18, 18)) tip = stack;
    }
    /** The offer under the cursor, counted from the first one shown, or -1. */
    private int row(double x, double y) {
        int i = Mth.floor((y - LIST_Y + 1) / ROW);
        return x >= 11 && x < OFFERS_W - 11 && i >= 0 && i < ROWS && first + i < rows.size() ? i : -1;
    }

    private void bag(ProfileArt a) {
        Paper.sheet(a.g, 3, 4, BAG_W, BAG_H, true);
        Paper.sheet(a.g, 0, 0, BAG_W, BAG_H, false);
        a.centered(playerInventoryTitle.getString(), BAG_W / 2, 15, 14, INK, false, 120);
        a.icon(Mark.CLOSE, BAG_W - 22, 20, 14, a.over(CLOSE[0], CLOSE[1], CLOSE[2], CLOSE[3]) ? INK : MUTED);
        for (int i = TraderMenu.PACK; i < menu.slots.size(); i++) {
            Slot slot = menu.getSlot(i);
            well(a.g, slot.x - BAG_X, slot.y - BAG_Y, slot == hoveredSlot, BODY);
        }
    }

    // ---- a trade

    /** His hand held out, or where the goods leave him, on the sheets' canvas: told from the clip itself (docs trade_ui/give). */
    private float[] hand(LivingEntity him, float partial, boolean leaving) {
        float body = Mth.rotLerp(partial, him.yBodyRotO, him.yBodyRot), size = (druid ? .9375F : 1) * him.getScale();
        Vec3 ahead = Vec3.directionFromRotation(0, body), across = Vec3.directionFromRotation(0, body - 90);
        Vec3 at = him.getPosition(partial).add(ahead.scale((leaving ? .43 : .6) * size)).add(across.scale(leaving ? .27 * size : 0)).add(0, (leaving ? 1.53 : 1.45) * size, 0);
        double[] seen = InspectionCamera.window(at);
        if (seen == null) return new float[]{(OFFERS_W + BAG_X + apart) / 2F, HEIGHT / 2F};
        return new float[]{(float) canvasX((seen[0] + 1) * width / 2), (float) canvasY((1 - seen[1]) * height / 2)};
    }

    private void fly(GuiGraphics g, Flight flight, float t, LivingEntity him, float partial) {
        var deal = flight.deal;
        if (t >= PAID && t < GONE) {
            float[] hand = hand(him, partial, false);
            float shrink = 1 - PandoraOpening.part(t, GONE - .15F, GONE);
            for (int i = 0; i < 2; i++) {
                ItemStack price = i == 0 ? deal.first() : deal.second();
                if (!price.isEmpty()) swarm(g, price, (i == 0 ? FIRST_X : SECOND_X) + 8, DEAL_Y + 8, hand[0] + (deal.second().isEmpty() ? 0 : i * 10 - 5), hand[1] - 5, (t - PAID) / (LANDS - PAID), 26, shrink);
            }
            g.flush();
            if (t > LANDS) new Ink(g, 1).glow(hand[0], hand[1] - 4, 17, 17, light(.45F * (1 - (t - LANDS) / (GONE - LANDS))));
        }
        if (t < GIVEN || deal.slot() < 0) return;
        Slot slot = menu.getSlot(deal.slot());
        float x = slot.x + apart + 8, y = slot.y + 8;
        if (t < HOME) {
            float[] from = hand(him, partial, true);
            swarm(g, deal.goods(), from[0], from[1], x, y, (t - GIVEN) / (HOME - GIVEN), 34, Math.min(1, (t - GIVEN) / .08F));
        } else {
            g.flush();
            new Ink(g, 1).glow(x, y, 15, 15, light(.5F * (1 - (t - HOME) / .3F)));
        }
    }
    private int light(float alpha) { return Math.round(255 * Mth.clamp(alpha, 0, 1)) << 24 | (druid ? 0xbee68c : 0xffe08c); }

    /** A few of it one behind the other along a bow, the first of them the largest. */
    private static void swarm(GuiGraphics g, ItemStack stack, float x0, float y0, float x1, float y1, float t, float bow, float size) {
        int many = stack.getCount() > 1 ? 3 : 1;
        for (int i = many - 1; i >= 0; i--) {
            float k = PandoraOpening.ease(Mth.clamp(t - .13F * i, 0, 1));
            // those behind join the first where it lands
            if (i > 0 && (k >= 1 || k <= 0)) continue;
            float s = size * (1 - .2F * i);
            if (s <= .02F) continue;
            g.pose().pushPose();
            g.pose().translate(Mth.lerp(k, x0, x1), Mth.lerp(k, y0, y1) - bow * 4 * k * (1 - k), 320);
            g.pose().scale(s, s, 1);
            g.renderItem(stack, -8, -8);
            g.pose().popPose();
        }
    }

    /** The inventory's slots are drawn where its sheet is; what is still on its way to an empty one is not there yet. */
    @Override protected void renderSlot(GuiGraphics g, Slot slot) {
        if (slot.index < TraderMenu.PACK) {
            super.renderSlot(g, slot);
            return;
        }
        long now = Util.getMillis();
        if (slot != hoveredSlot) for (Flight f : flights) if (f.deal.bare() && f.deal.slot() == slot.index && f.at(now) < HOME) return;
        g.pose().pushPose();
        g.pose().translate(apart, 0, 0);
        super.renderSlot(g, slot);
        g.pose().popPose();
    }

    // ---- input

    @Override protected boolean isHovering(int x, int y, int w, int h, double mx, double my) {
        return super.isHovering(x, y, w, h, x >= BAG_X ? mx - apart : mx, my);
    }
    /** Told in canvas measure, like everything the container is told. */
    @Override protected boolean hasClickedOutside(double x, double y, int guiLeft, int guiTop, int button) { return !onSheet(x, y); }
    private boolean onSheet(double x, double y) {
        double u = x - BAG_X - apart, v = y - BAG_Y;
        return x >= 0 && x < OFFERS_W && y >= 0 && y < HEIGHT || u >= 0 && u < BAG_W && v >= 0 && v < BAG_H || tab(x, y) != null;
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (closing != 0 || away() > .001F) return true;
        double cx = canvasX(x), cy = canvasY(y);
        if (!menu.getCarried().isEmpty()) return super.mouseClicked(cx, cy, button);
        var bag = new ProfileArt(null, font, cx - BAG_X - apart, cy - BAG_Y, 1);
        Group tab = tab(cx, cy);
        int row = row(cx, cy);
        if (bag.over(CLOSE[0], CLOSE[1], CLOSE[2], CLOSE[3])) onClose();
        else if (tab != null) turn(tab);
        else if (row >= 0) {
            if (!offers.get(rows.get(first + row)).isOutOfStock()) choose(rows.get(first + row));
        } else if (cx >= TAKE[0] && cx < TAKE[0] + TAKE[2] && cy >= TAKE[1] && cy < TAKE[1] + TAKE[3])
            slotClicked(menu.getSlot(TraderMenu.RESULT), TraderMenu.RESULT, 0, hasShiftDown() ? ClickType.QUICK_MOVE : ClickType.PICKUP);
        else if (!onSheet(cx, cy)) {
            rotating = button == 0 || button == 1;
            return true;
        } else return super.mouseClicked(cx, cy, button);
        return true;
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        if (!rotating) return super.mouseReleased(canvasX(x), canvasY(y), button);
        rotating = false;
        InspectionCamera.settle();
        return true;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!rotating) return super.mouseDragged(canvasX(x), canvasY(y), button, dx / fit, dy / fit);
        InspectionCamera.orbit((float) (dx * 400 / width), (float) (dy * 160 / height));
        return true;
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        double cx = canvasX(x), cy = canvasY(y);
        if (!onSheet(cx, cy)) InspectionCamera.zoom((float) Math.pow(1.13, dy));
        else if (cx < OFFERS_W) first = Mth.clamp(first - (int) Math.signum(dy), 0, Math.max(0, rows.size() - ROWS));
        return true;
    }
}
