package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;

import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.menu.EggMenu;
import dev.zsskayr.merlins_inferno.nest.EggPage;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.player.Inventory;

/** An egg in its Nest, looked at from near by ({@link EggView}), with one paper at the side: how far it has come, what keeps it, whose it is and of whom. */
public final class EggScreen extends AbstractContainerScreen<EggMenu> {
    static final int W = 164, IN = 13, OUT = 151;
    /** Where its paper lies, as the mounts' does. */
    private static final int EDGE = 18, WIDEST = 900, NEED_W = 420, NEED_H = 230;
    private static final float SHEET_AT = 220, SHEET_MS = 420, CLOSE_MS = 200;
    private static final int THIN = 0xff96846c, MIDDLE = W / 2, ROOM = OUT - IN;
    /** Of the window's height, what a block may take at most and at least; and of a nest, how far it reaches to a side. */
    private static final double SHARE = .39, SMALLEST = .22, REACH = .95;

    private final long opened = Util.getMillis();
    private long closing;
    private float scale = 1, left;

    public EggScreen(EggMenu menu, Inventory inventory, Component title) { super(menu, inventory, title); }

    @Override protected void init() {
        super.init();
        scale = Math.min(1F, Math.min(width / (float) NEED_W, height / (float) NEED_H));
        left = Math.max(EDGE * scale, (width - WIDEST * scale) / 2);
        // the whole window is ours, so recipe viewers find no room to draw over the world
        leftPos = topPos = 0;
        imageWidth = width;
        imageHeight = height;
        if (menu.egg() == null) return;
        if (opened + 1000 > Util.getMillis()) minecraft.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1, .7F));
        EggView.open(this, menu.egg().middle());
    }
    /** How much of the window's height a block at the egg takes: the nest stays clear of the paper, the egg being in the middle. */
    double share() { return share(width, height, left + W * scale); }
    static double share(double width, double height, double paper) { return Math.max(SMALLEST, Math.min(SHARE, (width / 2 - paper - 8) / REACH / height)); }
    boolean closes() { return closing != 0; }

    @Override public void containerTick() {
        super.containerTick();
        if (closing != 0 && Util.getMillis() - closing >= CLOSE_MS * PaperMotion.weight()) super.onClose();
    }
    @Override public void onClose() {
        if (PaperMotion.weight() == 0) super.onClose();
        else if (closing == 0) closing = Util.getMillis();
    }
    /** Anywhere beside the paper leaves it. */
    @Override public boolean mouseClicked(double x, double y, int button) {
        double u = (x - left) / scale, v = (y - top()) / scale;
        if (u < 0 || v < 0 || u >= W || v >= tall(menu.page())) onClose();
        return true;
    }
    @Override public boolean mouseReleased(double x, double y, int button) { return true; }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) { return true; }

    private static boolean says(EggPage page) { return page.state() != EggPage.State.WARMS; }
    private static boolean known(EggPage page) { return page.parents().stream().anyMatch(java.util.Optional::isPresent); }
    static int tall(EggPage page) { return 193 + (says(page) ? 15 : 0) - (known(page) ? 0 : 16); }
    private float top() { return (height - tall(menu.page()) * scale) / 2; }
    private static String word(String key, Object... with) { return Component.translatable("gui.merlins_inferno.egg." + key, with).getString(); }

    @Override public void renderBackground(GuiGraphics g, int x, int y, float dt) {}
    @Override protected void renderBg(GuiGraphics g, float dt, int x, int y) {}
    @Override protected void renderLabels(GuiGraphics g, int x, int y) {}
    @Override public void render(GuiGraphics g, int x, int y, float dt) {
        Paper.vignette(g, width, height, EggView.amount());
        EggPage page = menu.page();
        long now = Util.getMillis();
        float goes = closing == 0 ? 0 : PaperMotion.since(now, closing, 0, CLOSE_MS), away = Math.max(1 - PaperMotion.out(PaperMotion.since(now, opened, SHEET_AT, SHEET_MS)), goes * goes);
        if (away >= 1) return;
        float at = left - away * (left + (W + 8) * scale), top = top();
        g.pose().pushPose();
        g.pose().translate(at, top, 0);
        g.pose().scale(scale, scale, 1);
        int tall = tall(page);
        Paper.sheet(g, 2, 3, W, tall, true);
        Paper.sheet(g, 0, 0, W, tall, false);
        String tip = write(new ProfileArt(g, font, (x - at) / scale, (y - top) / scale, 1), page);
        g.pose().popPose();
        if (tip != null && closing == 0) g.renderTooltip(font, Component.literal(tip), x, y);
    }

    /** Gives back what the cursor is on, if there is more to say of it. */
    private String write(ProfileArt a, EggPage page) {
        var egg = menu.egg();
        a.centered(title.getString(), MIDDLE, 15, 17, INK, false, 112);
        if (egg != null) a.centered(Component.translatable(egg.data().colours(egg.species()).translationKey()).getString(), MIDDLE, 32, 11, MUTED, true, 110);
        a.rule(IN, 45, ROOM, 0xff8f7a64);

        boolean warms = page.state() == EggPage.State.WARMS;
        int tone = page.state().stalled() ? RED : GREEN;
        String day = word("day", page.day());
        a.text(warms ? day : word(page.state().stalled() ? "stalled" : "ready"), IN, 54, 13, warms ? INK : tone, false, 99);
        a.right(warms ? word("left", page.minutes()) : day, OUT, 54, 13, warms ? INK : MUTED, false, 99);
        days(a, IN, 74, ROOM, page.days(), tone);
        int y = 83;
        if (says(page)) {
            a.text(word("state." + page.state().name().toLowerCase(java.util.Locale.ROOT)), IN, y, 11, tone, true, ROOM);
            y += 15;
        }
        LineageSheet.heading(a, word("parents"), y + 5);
        y += 20;
        String tip = null;
        if (known(page)) for (var parent : page.parents()) {
            String more = LineageSheet.one(a, parent.orElse(null), IN, y, OUT);
            if (more != null) tip = more;
            y += 16;
        } else {
            a.text(LineageSheet.word("unknown"), IN, y, 13, LineageSheet.PALE, false, ROOM);
            y += 16;
        }
        LineageSheet.heading(a, word("keeper"), y + 5);
        String keeper = page.mine() ? word("you") : page.keeper().isEmpty() ? word("nobody") : page.keeper();
        a.text(LineageSheet.cut(a, keeper, 13, ROOM), IN, y + 20, 13, page.mine() || !page.keeper().isEmpty() ? INK : LineageSheet.PALE, false, ROOM);
        return tip;
    }
    /** A line of three days, and how much of it is behind the egg. */
    private static void days(ProfileArt a, int x, int y, int w, float days, int color) {
        a.g.fill(x, y, x + w, y + 1, a.tint(THIN));
        a.g.fill(x, y - 1, x + Math.round(w * PaperMotion.unit(days / 3)), y + 2, a.tint(color));
        for (int i = 0; i < 4; i++) {
            int at = x + Math.round((w - 1) * i / 3F);
            a.g.fill(at, y - 3, at + 1, y + 4, a.tint(days >= i - .001 ? color : THIN));
        }
    }
}
