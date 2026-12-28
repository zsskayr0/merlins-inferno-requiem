package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.menu.NestMenu;
import dev.zsskayr.merlins_inferno.nest.NestBlock;
import dev.zsskayr.merlins_inferno.nest.NestBlockEntity.Need;
import dev.zsskayr.merlins_inferno.nest.NestContent;
import dev.zsskayr.merlins_inferno.nest.NestPlan;
import dev.zsskayr.merlins_inferno.nest.NestSize;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.state.BlockState;

/**
 * The page of a Nest block. Left, whose nest and how large; in the middle the nest itself, what it still wants going round it;
 * right, a stub with the list of it, or what the player has on them.
 */
public final class NestScreen extends AbstractContainerScreen<NestMenu> {
    private static final int LEFT_W = Paper.LEFT_FRONT.width, TALL = Paper.LEFT_FRONT.height, STUB_W = 194, HEAD = 37, FOOT = 37, LINE = 17;
    private static final float NEED_W = 650, NEED_H = 350;
    private static final int EDGE = 14, WIDEST = 900, PALE = 0xffa8967e, CREAM = 0xfff3e6c8, RESTING = 0xffd6bf9c, BODY = 0xffdccba8, RIM = 0xffb4a794;
    private static final int TAB_H = 21, TAB_STEP = 25, KINDS_Y = 64, PAGES_Y = 42, CARD_Y = 42, CARD_STEP = 86, SLOTS_X = 17, SLOTS_Y = 46;
    private static final int[] CLOSE = {STUB_W - 30, 12, 17, 17}, BUTTON = {STUB_W / 2 - 45, 0, 90, 18};
    private static final String[] PAGES = {"List", "Inventory"};
    private static final WyvernSpecies[] KINDS = WyvernSpecies.values();
    private static final NestSize[] SIZES = NestSize.values();
    private static final ResourceLocation LIST = at("gui/nest/list"), SOUL = at("gui/nest/soul");
    private static ResourceLocation at(String path) { return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/" + path + ".png"); }
    /** Handing over one stack: this and its place in the inventory. */
    private static final int GIVE_SLOT = 10;
    /** While choosing, one design after another is shown, so that none of them is taken for a promise. */
    private static final int DESIGNS = 5, SHOWN_MS = 4200, FADE_MS = 500;
    private static final float ROUND_MS = 42000;

    /** A line of the stub, and what will do for it. */
    private record Line(ItemStack icon, String name, int given, int wanted, boolean available, Predicate<ItemStack> fits) {
        boolean open() { return available && given < wanted; }
    }
    private record Key(WyvernSpecies kind, NestSize size, int seed, int from, int to) {}

    private final long opened = Util.getMillis();
    private long lastFrame;
    private float scale, leftX, stubX, top;
    private WyvernSpecies pick = KINDS[0];
    private NestSize pickSize;
    private boolean bag, turning;
    private final float[] kinds = new float[KINDS.length], pages = new float[PAGES.length];
    private final boolean[] room = new boolean[SIZES.length];
    private int ticks;
    private float yaw = 38, pitch = 30, zoom = 1;
    private List<Line> lines = List.of();
    private String tip;
    private ItemStack pointed = ItemStack.EMPTY;
    private final Map<String, Float> places = new HashMap<>();
    private final Map<Key, NestModel> models = new LinkedHashMap<>(16, .75F, true);

    public NestScreen(NestMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override protected void init() {
        super.init();
        scale = Math.min(1, Math.min(width / NEED_W, height / NEED_H));
        float edge = Math.max(EDGE * scale, (width - WIDEST * scale) / 2);
        leftX = edge;
        stubX = width - edge - STUB_W * scale;
        top = (height - TALL * scale) / 2;
        // the whole window is taken, so recipe viewers keep out of it
        leftPos = topPos = 0;
        imageWidth = width;
        imageHeight = height;
        look();
    }
    @Override public void removed() {
        super.removed();
        models.values().forEach(NestModel::close);
        models.clear();
    }
    @Override public void containerTick() {
        super.containerTick();
        if (++ticks % 20 == 0) look();
    }
    /** Which sizes there is room for: it goes over every block of them, so not in every frame. */
    private void look() { for (NestSize s : SIZES) room[s.ordinal()] = menu.canChoose(kind(), s); }

    // ---- what is shown

    private WyvernSpecies kind() { return menu.kind() == null ? pick : menu.kind(); }
    /** The size on the page: one only looked at, or else the one it is to have. */
    private NestSize size() { return pickSize != null ? pickSize : menu.size() == null ? NestSize.SMALL : menu.size(); }
    /** Something is still to be decided: the first nest, or a larger one. */
    private boolean choosing() { return menu.kind() == null || pickSize != null && pickSize != menu.size(); }
    private boolean finished() { return menu.kind() != null && menu.standing() == menu.size(); }
    private boolean may(NestSize s) { return menu.kind() == null || s == menu.size() || finished() && s.ordinal() > menu.size().ordinal(); }

    private static Component name(NestPlan.Material m) { return Component.translatable("nest.merlins_inferno." + m.id()); }
    private static Predicate<ItemStack> soul(WyvernSpecies kind) { return s -> s.is(ModTags.Items.nest("soul_" + kind.id())); }
    private List<Line> lines() {
        List<Line> all = new ArrayList<>();
        if (!choosing()) {
            for (Need need : menu.needs()) {
                Predicate<ItemStack> fits = need.icon().is(ModItems.DRACONIC_ESSENCE.get()) ? s -> s.is(ModItems.DRACONIC_ESSENCE.get()) : soul(kind());
                for (var m : NestPlan.Material.values()) if (need.name().equals(name(m))) fits = s -> s.is(m.tag());
                all.add(new Line(need.icon(), need.name().getString(), need.given(), need.wanted(), need.available(), fits));
            }
            return all;
        }
        WyvernSpecies kind = kind();
        NestSize size = size();
        ItemStack essence = new ItemStack(ModItems.DRACONIC_ESSENCE.get());
        all.add(new Line(essence, essence.getHoverName().getString(), 0, size.essences - (menu.size() == null ? 0 : menu.size().essences), true, s -> s.is(essence.getItem())));
        if (all.getFirst().wanted <= 0) all.clear();
        if (size.soul) {
            var souls = BuiltInRegistries.ITEM.getTag(ModTags.Items.nest("soul_" + kind.id())).filter(s -> s.size() > 0);
            ItemStack icon = souls.map(s -> new ItemStack(s.get(0))).orElse(ItemStack.EMPTY);
            all.add(new Line(icon, icon.isEmpty() ? Component.translatable("nest.merlins_inferno.soul_" + kind.id()).getString() : icon.getHoverName().getString(), 0, 1, souls.isPresent(), soul(kind)));
        }
        // no design is settled, so the middle of a few; what already stands is used again
        Map<String, Integer> has = new HashMap<>();
        if (menu.kind() != null) for (Need need : menu.needs()) has.put(need.name().getString(), need.given());
        Map<NestPlan.Material, Integer> sum = new java.util.EnumMap<>(NestPlan.Material.class);
        for (int i = 0; i < DESIGNS; i++) NestPlan.of(kind, size, seed(i), 0).wants().forEach((m, n) -> sum.merge(m, n, Integer::sum));
        Map<NestPlan.Material, ItemStack> icons = new java.util.EnumMap<>(NestPlan.Material.class);
        for (int i = 0; i < DESIGNS; i++) for (var cell : NestPlan.of(kind, size, seed(i), 0).cells) icons.computeIfAbsent(cell.material(), m -> new ItemStack(cell.best()));
        sum.forEach((m, n) -> {
            int about = Math.round(n / (float) DESIGNS) - has.getOrDefault(name(m).getString(), 0);
            if (about > 0) all.add(new Line(icons.get(m), name(m).getString(), 0, about < 10 ? about : Math.round(about / 5F) * 5, true, s -> s.is(m.tag())));
        });
        return all;
    }
    /** The designs shown before the lot is drawn; one that stands keeps its own. */
    private int seed(int i) { return menu.kind() == null ? 1 + i : menu.seed(); }
    private boolean fits(ItemStack stack) {
        if (stack.isEmpty()) return false;
        for (Line line : lines) if (line.open() && line.fits.test(stack)) return true;
        return false;
    }

    private NestModel model(WyvernSpecies kind, NestSize size, int seed, int from, int to) {
        return models.computeIfAbsent(new Key(kind, size, seed, from, to), k -> {
            Map<BlockPos, BlockState> all = new LinkedHashMap<>();
            all.put(BlockPos.ZERO, NestContent.NEST.get().defaultBlockState().setValue(NestBlock.KIND, NestBlock.Kind.valueOf(kind.name())));
            all.putAll(NestMenu.design(kind, size, seed));
            return new NestModel(all, from, Math.min(to, all.size()), from > 0);
        });
    }
    private void forget() {
        var old = models.entrySet().iterator();
        while (models.size() > 24 && old.hasNext()) {
            old.next().getValue().close();
            old.remove();
        }
    }

    // ---- drawing

    @Override public void renderBackground(GuiGraphics g, int x, int y, float dt) {
        renderBlurredBackground(dt);
        g.fill(0, 0, width, height, 0xa80c0a0e);
        Paper.vignette(g, width, height, 1);
    }
    @Override protected void renderBg(GuiGraphics g, float dt, int x, int y) {}
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {}

    private float since(float at, float span) { return PaperMotion.out(PaperMotion.since(Util.getMillis(), opened, at, span)); }
    private ProfileArt art(GuiGraphics g, float left, double x, double y, float opacity) { return new ProfileArt(g, font, (x - left) / scale, (y - top) / scale, opacity); }
    private float middle() { return (leftX + LEFT_W * scale + stubX) / 2; }

    @Override public void render(GuiGraphics g, int x, int y, float dt) {
        long now = Util.getMillis();
        float ms = Math.min(100, now - lastFrame), weight = PaperMotion.weight();
        lastFrame = now;
        tip = null;
        pointed = ItemStack.EMPTY;
        lines = lines();
        renderBackground(g, x, y, dt);

        var stage = art(g, middle(), x, y, since(120, 300));
        at(g, middle(), () -> stage(stage, now, weight));

        over(g);
        float away = 1 - since(0, 380);
        var left = art(g, leftX, x, y, 1);
        at(g, leftX - away * (leftX + (LEFT_W + 100) * scale), () -> left(left, ms, weight));
        var right = art(g, stubX, x, y, 1);
        at(g, stubX + away * (width - stubX + 110 * scale), () -> stub(right, ms, weight));
        forget();

        if (!pointed.isEmpty()) g.renderTooltip(font, pointed, x, y);
        else if (tip != null) g.renderTooltip(font, Component.literal(tip), x, y);
    }
    private void at(GuiGraphics g, float x, Runnable what) {
        g.pose().pushPose();
        g.pose().translate(x, top, 0);
        g.pose().scale(scale, scale, 1);
        what.run();
        g.pose().popPose();
    }
    /** What is drawn from here on lies over all there is, however far forward that stood. */
    private static void over(GuiGraphics g) {
        g.flush();
        RenderSystem.clear(256, Minecraft.ON_OSX);
    }
    private void nest(GuiGraphics g, NestModel m, float x, float y, float size, float yaw, float pitch, float red, float green, float blue, float alpha) {
        g.pose().pushPose();
        g.pose().translate(x, y, 600);
        g.pose().scale(size, -size, size);
        g.pose().mulPose(Axis.XP.rotationDegrees(pitch));
        g.pose().mulPose(Axis.YP.rotationDegrees(yaw));
        g.pose().translate(0, -m.height * .42F, 0);
        m.draw(g, red, green, blue, alpha);
        g.pose().popPose();
    }
    private static float fit(NestModel m, float wide, float tall) { return Math.min(wide / (2 * m.reach), tall / (m.height * .87F + m.reach)); }
    private static void item(GuiGraphics g, ItemStack stack, float x, float y, float size) {
        if (stack.isEmpty()) return;
        g.pose().pushPose();
        g.pose().translate(x, y, 0);
        g.pose().scale(size / 16, size / 16, 1);
        g.renderItem(stack, 0, 0);
        g.pose().popPose();
    }

    /** In the measure of the sheets, x from the middle of the free room. */
    private void stage(ProfileArt a, long now, float weight) {
        var g = a.g;
        WyvernSpecies kind = kind();
        NestSize size = size();
        boolean choosing = choosing();
        if (!choosing) ring(a, now, weight, false);
        over(g);
        if (choosing) {
            int turn = weight == 0 || menu.kind() != null ? 0 : (int) ((now - opened) / SHOWN_MS % DESIGNS);
            long in = (now - opened) % SHOWN_MS;
            float shown = weight == 0 || menu.kind() != null ? 1 : Math.min(1, Math.min(in, SHOWN_MS - in) / (float) FADE_MS);
            NestModel m = model(kind, size, seed(turn), 0, Integer.MAX_VALUE);
            nest(g, m, 0, 160, fit(m, 176, 215) * zoom, yaw, pitch, 1, 1, 1, shown * a.opacity);
        } else {
            int all = NestPlan.of(kind, size, menu.seed(), 0).cells.size() + 1, stands = 1 + (int) Math.round(menu.built() * (all - 1));
            NestModel here = model(kind, size, menu.seed(), 0, stands);
            float fit = fit(here, 158, 200) * zoom;
            nest(g, here, 0, 172, fit, yaw, pitch, 1, 1, 1, a.opacity);
            if (stands < all) nest(g, model(kind, size, menu.seed(), stands, all), 0, 172, fit, yaw, pitch, .8F, .9F, 1, .2F * a.opacity);
        }
        over(g);
        if (choosing) {
            if (menu.kind() == null) a.centered("Shape drawn by lot", 0, 288, 12, CREAM, false, 200);
        } else {
            ring(a, now, weight, true);
            if (finished()) a.centered(menu.eggs() + " / " + menu.eggRoom() + (menu.eggRoom() == 1 ? " egg" : " eggs"), 0, 296, 12, CREAM, false, 200);
            else {
                g.fill(-60, 284, 60, 291, a.tint(0xff483a30));
                g.fill(-59, 285, -59 + (int) Math.round(118 * menu.built()), 290, a.tint(0xffc49634));
                a.centered((int) (menu.built() * 100) + "% built", 0, 296, 12, CREAM, false, 200);
            }
        }
        a.centered("Drag to turn  \u00b7  Scroll to zoom", 0, 315, 11, 0xffb9aca2, true, 200);
    }

    /** What it still wants, on slips of paper going round it: the far half first, the near one once the nest is drawn. */
    private void ring(ProfileArt a, long now, float weight, boolean near) {
        var g = a.g;
        for (int i = 1; i < 120; i += 2) {
            double t = i * Math.PI / 60;
            if (Math.sin(t) >= 0 != near) continue;
            int x = (int) Math.round(108 * Math.cos(t)), y = 180 + (int) Math.round(68 * Math.sin(t));
            g.fill(x, y, x + 1, y + 1, a.tint(near ? 0x96f3e6c8 : 0x46f3e6c8));
        }
        List<Line> open = lines.stream().filter(Line::open).toList();
        places.keySet().removeIf(n -> open.stream().noneMatch(l -> l.name.equals(n)));
        float round = weight == 0 ? 0 : now % (long) ROUND_MS / ROUND_MS * Mth.TWO_PI;
        record Slip(Line line, float at) {}
        List<Slip> slips = new ArrayList<>();
        for (int i = 0; i < open.size(); i++) {
            // the others close up when one is done
            float to = i * Mth.TWO_PI / open.size(), from = places.getOrDefault(open.get(i).name, to), is = weight == 0 ? to : near ? from : Mth.lerp(.08F, from, to);
            places.put(open.get(i).name, is);
            float t = is + round + .35F;
            if (Mth.sin(t) >= 0 == near) slips.add(new Slip(open.get(i), t));
        }
        slips.sort(Comparator.comparingDouble(s -> Math.sin(s.at)));
        for (Slip s : slips) {
            float deep = Mth.sin(s.at), icon = 19 + 3 * deep, w = icon + 7, h = icon + 15, x = 108 * Mth.cos(s.at) - w / 2, y = 180 + 68 * deep - h / 2, light = .82F + .18F * deep;
            boolean on = a.mx >= x && a.my >= y && a.mx < x + w && a.my < y + h;
            g.pose().pushPose();
            g.pose().translate(x, y, 0);
            int wide = Math.round(w), tall = Math.round(h);
            g.fill(1, 2, wide + 1, tall + 2, a.tint(0x6e000000));
            int rim = a.tint(on ? RED : lit(0xff78624c, light));
            g.fill(1, 0, wide - 1, tall, rim);
            g.fill(0, 1, wide, tall - 1, rim);
            g.fill(1, 1, wide - 1, tall - 1, a.tint(lit(0xffecddc0, light)));
            item(g, s.line.icon, (wide - icon) / 2, 2, icon);
            a.centered(String.valueOf(s.line.wanted - s.line.given), wide / 2, Math.round(icon) + 3, 11, lit(INK, light), false, wide - 2);
            g.pose().popPose();
            if (on) tip = s.line.name;
        }
    }
    private static int lit(int color, float by) {
        return color & 0xff000000 | Math.round((color >> 16 & 255) * by) << 16 | Math.round((color >> 8 & 255) * by) << 8 | Math.round((color & 255) * by);
    }

    private static void tick(ProfileArt a, int x, int y) {
        String[] rows = {"......#", ".....##", "#...##.", "##.##..", ".###...", "..#...."};
        for (int j = 0; j < rows.length; j++) for (int i = 0; i < 7; i++) if (rows[j].charAt(i) == '#') a.g.fill(x + i, y + j, x + i + 1, y + j + 1, GREEN);
    }
    private float ease(float is, float to, float ms, float weight) { return weight == 0 ? to : Mth.lerp(1 - (float) Math.exp(-ms / 55), is, to); }

    private void left(ProfileArt a, float ms, float weight) {
        var g = a.g;
        WyvernSpecies kind = kind();
        if (menu.kind() == null) {
            int on = kindAt(a);
            for (int i = 0; i < KINDS.length; i++) {
                boolean open = KINDS[i] == kind;
                String name = title(KINDS[i]);
                kinds[i] = ease(kinds[i], open ? a.ribbonOpen(name) : on == i ? 44 : 38, ms, weight);
                int length = Math.round(kinds[i]), y = KINDS_Y + TAB_STEP * i;
                a.ribbon(open, LEFT_W, length, y);
                if (length > 30) a.icon(at("gui/mount_hud/symbol/" + KINDS[i].id()), LEFT_W + length - 29, y + 10, 16, open || on == i ? CREAM : RESTING, 256);
                if (open && length > a.ribbonOpen(name) - 6) a.right(name, LEFT_W + length - 40, y + 6, 11, CREAM, false, 99);
                if (on == i && !open) tip = name;
            }
        }
        Paper.LEFT_FRONT.drawShade(g, 2, 3, .35F);
        Paper.LEFT_FRONT.draw(g, 0, 0, 1);
        a.centered(title(kind) + " Nest", LEFT_W / 2, 15, 17, INK, false, 136);
        a.rule(13, 36, 138, 0xff8f7a64);
        int seed = seed(0), over = cardAt(a);
        float big = 74 / (2 * model(kind, NestSize.LARGE, seed, 0, Integer.MAX_VALUE).reach);
        for (NestSize s : SIZES) {
            int y = CARD_Y + CARD_STEP * s.ordinal();
            boolean chosen = s == size(), done = menu.standing() != null && s.ordinal() <= menu.standing().ordinal(), faint = !chosen && !done && (!may(s) || !room[s.ordinal()]);
            if (chosen || over == s.ordinal() && may(s)) {
                g.fill(12, y, 152, y + 82, chosen ? RED : RIM);
                g.fill(13, y + 1, 151, y + 81, chosen ? BODY : Paper.SHEET);
            }
            g.flush();
            nest(g, model(kind, s, seed, 0, Integer.MAX_VALUE), 53, y + 44, big, 45, 30, 1, 1, 1, faint ? .4F : 1);
            over(g);
            a.text(title(s), 95, y + 13, 14, chosen ? RED : faint ? PALE : INK, false, 56);
            a.text(s.across + " m", 95, y + 28, 11, faint ? PALE : MUTED, true, 40);
            for (int i = 0; i < s.eggs; i++) {
                item(g, new ItemStack(NestContent.EGG_ITEMS.get(kind).get()), 93 + 15 * i, y + 43, 15);
                if (faint) g.fill(93 + 15 * i, y + 43, 108 + 15 * i, y + 58, 300, 0x99ecddc0);
            }
            if (done) tick(a, 141, y + 31);
            if (over == s.ordinal() && may(s) && !room[s.ordinal()]) tip = "Needs more open room";
        }
    }
    private int kindAt(ProfileArt a) {
        if (menu.kind() == null) for (int i = 0; i < KINDS.length; i++) if (a.over(LEFT_W, KINDS_Y + TAB_STEP * i, Math.round(kinds[i]), TAB_H)) return i;
        return -1;
    }
    private int cardAt(ProfileArt a) {
        for (int i = 0; i < SIZES.length; i++) if (a.over(12, CARD_Y + CARD_STEP * i, 140, 82)) return i;
        return -1;
    }

    private int stubTall() { return HEAD + 9 + (bag ? 78 : Math.max(2, lines.size()) * LINE) + 6 + FOOT; }
    private boolean over(ProfileArt a, int[] r, int y) { return a.over(r[0], r[1] + y, r[2], r[3]); }
    private int buttonY() { return stubTall() - 29; }
    /** What its button would do now, or null when that is nothing. */
    private Runnable press() {
        if (choosing()) {
            if (!room[size().ordinal()] || lines.stream().anyMatch(l -> !l.available)) return null;
            return () -> send(NestMenu.button(kind(), size()));
        }
        boolean any = lines.stream().anyMatch(Line::open) && minecraft.player.isCreative();
        for (ItemStack stack : minecraft.player.getInventory().items) any |= fits(stack);
        return any ? () -> send(NestMenu.GIVE_ALL) : null;
    }
    private void send(int button) { minecraft.gameMode.handleInventoryButtonClick(menu.containerId, button); }

    private void stub(ProfileArt a, float ms, float weight) {
        var g = a.g;
        int on = pageAt(a);
        for (int i = 0; i < PAGES.length; i++) {
            boolean open = i == (bag ? 1 : 0);
            pages[i] = ease(pages[i], open ? a.ribbonOpen(PAGES[i]) : on == i ? 44 : 38, ms, weight);
            int length = Math.round(pages[i]), y = PAGES_Y + TAB_STEP * i;
            a.ribbonLeft(open, length, y);
            if (length > 30) a.icon(i == 0 ? LIST : Mark.INVENTORY.plain(), 29 - length, y + 10, 14, open || on == i ? CREAM : RESTING);
            if (open && length > a.ribbonOpen(PAGES[i]) - 6) a.text(PAGES[i], 38 - length, y + 6, 11, CREAM, false, 99);
            if (on == i && !open) tip = PAGES[i];
        }
        int tall = stubTall();
        Paper.stub(g, 2, 3, STUB_W, tall, HEAD, FOOT, true);
        Paper.stub(g, 0, 0, STUB_W, tall, HEAD, FOOT, false);
        a.centered(bag ? "Inventory" : title(size()) + " Nest", STUB_W / 2, 15, 14, INK, false, 120);
        boolean close = over(a, CLOSE, 0);
        a.icon(Mark.CLOSE, STUB_W - 22, 20, 14, close ? INK : MUTED);
        if (close) tip = "Close";
        if (bag) bag(a);
        else list(a);
        boolean live = press() != null, hover = live && over(a, BUTTON, buttonY());
        int x = BUTTON[0], y = buttonY(), w = BUTTON[2];
        g.fill(x, y, x + w, y + 18, live ? 0xff6e1c1a : RIM);
        g.fill(x + 1, y + 1, x + w - 1, y + 17, live ? hover ? 0xffb93830 : RED : 0xffcebea0);
        g.fill(x + 2, y + 2, x + w - 2, y + 3, live ? 0xffc4483e : 0xffdcceb2);
        a.centered(!choosing() ? "Give all" : menu.kind() == null ? "Build" : "Grow", STUB_W / 2, y + 4, 12, live ? CREAM : MUTED, false, w - 6);
    }
    private int pageAt(ProfileArt a) {
        for (int i = 0; i < PAGES.length; i++) if (a.over(-Math.round(pages[i]), PAGES_Y + TAB_STEP * i, Math.round(pages[i]), TAB_H)) return i;
        return -1;
    }

    private void list(ProfileArt a) {
        boolean about = choosing();
        int edge = STUB_W - 13;
        for (int i = 0; i < lines.size(); i++) {
            Line line = lines.get(i);
            int y = HEAD + 9 + LINE * i;
            if (line.icon.isEmpty()) a.icon(SOUL, 21, y + 6, 16, PALE);
            else item(a.g, line.icon, 13, y - 2, 16);
            if (!line.icon.isEmpty() && a.over(13, y - 2, 16, 16)) pointed = line.icon;
            boolean met = !about && line.given >= line.wanted;
            a.text(line.name, 33, y + 2, 11, !line.available ? PALE : met ? MUTED : INK, false, 104);
            if (!line.available) a.right("Not yet", edge, y + 2, 11, RED, true, 50);
            else if (about) a.right((line.wanted < 10 ? "" : "about ") + line.wanted, edge, y + 2, 11, MUTED, line.wanted >= 10, 60);
            else if (met) {
                tick(a, edge - 6, y + 4);
                a.right(String.valueOf(line.wanted), edge - 10, y + 2, 11, GREEN, false, 40);
            } else {
                String of = "/ " + line.wanted;
                a.right(of, edge, y + 2, 11, MUTED, true, 40);
                a.right(String.valueOf(line.given), edge - a.width(of, 11, true) - 3, y + 2, 11, INK, false, 40);
            }
        }
    }

    private static int slotX(int i) { return SLOTS_X + 18 * (i % 9); }
    /** The bar at the hand comes last, a little apart. */
    private static int slotY(int i) { return SLOTS_Y + (i < 9 ? 60 : 18 * (i / 9 - 1)); }
    private int slotAt(ProfileArt a) {
        if (bag) for (int i = 0; i < 36; i++) if (a.over(slotX(i) - 1, slotY(i) - 1, 18, 18)) return i;
        return -1;
    }
    /** What the player has on them: what the nest has a use for is lit, the rest steps back. */
    private void bag(ProfileArt a) {
        var g = a.g;
        int on = slotAt(a);
        for (int i = 0; i < 36; i++) {
            int x = slotX(i), y = slotY(i);
            ItemStack stack = minecraft.player.getInventory().getItem(i);
            boolean wanted = fits(stack);
            g.fill(x - 1, y - 1, x + 17, y + 17, wanted && on == i && !choosing() ? RED : RIM);
            g.fill(x, y, x + 16, y + 16, wanted ? 0xffeee0be : BODY);
            if (stack.isEmpty()) continue;
            g.renderItem(stack, x, y);
            g.renderItemDecorations(font, stack, x, y);
            if (!wanted) g.fill(x, y, x + 16, y + 16, 300, 0xa0dccba8);
            if (on == i) pointed = stack;
        }
    }

    // ---- input

    private void turned(float pitch) { minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, pitch, .7F)); }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != 0) return true;
        var left = art(null, leftX, x, y, 1);
        var stub = art(null, stubX, x, y, 1);
        int kind = kindAt(left), card = cardAt(left), page = pageAt(stub), slot = slotAt(stub);
        if (over(stub, CLOSE, 0)) onClose();
        else if (kind >= 0) {
            if (KINDS[kind] != pick) turned(1);
            pick = KINDS[kind];
            look();
        } else if (page >= 0) {
            if (bag != (page == 1)) turned(1.15F);
            bag = page == 1;
        } else if (over(stub, BUTTON, buttonY())) {
            Runnable press = press();
            if (press != null) {
                turned(.85F);
                press.run();
            }
        } else if (card >= 0) {
            if (may(SIZES[card]) && SIZES[card] != size()) {
                turned(1.1F);
                pickSize = SIZES[card];
            }
        } else if (slot >= 0) {
            if (!choosing() && fits(minecraft.player.getInventory().getItem(slot))) send(GIVE_SLOT + slot);
        } else turning = !left.over(0, 0, LEFT_W, TALL) && !stub.over(0, 0, STUB_W, stubTall());
        return true;
    }
    @Override public boolean mouseReleased(double x, double y, int button) {
        turning = false;
        return true;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (!turning) return true;
        yaw += (float) (dx * 400 / width);
        pitch = Math.clamp(pitch + (float) (dy * 160 / height), 5, 80);
        return true;
    }
    @Override public boolean mouseScrolled(double x, double y, double dx, double dy) {
        zoom = Math.clamp(zoom * (float) Math.pow(1.13, dy), .6F, 2.6F);
        return true;
    }
}
