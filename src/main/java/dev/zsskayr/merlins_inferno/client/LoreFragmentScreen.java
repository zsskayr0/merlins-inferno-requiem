package dev.zsskayr.merlins_inferno.client;

import static dev.zsskayr.merlins_inferno.client.paper.PaperArt.*;

import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/**
 * An Infernal Lore Fragment, read on the Grimmorium's paper: one sheet over the darkened world, as tall as its passage
 * needs, the fragment's name on top and the passage quoted below. Nothing to press; Esc puts it away, back into the
 * Grimmorium when it was opened from there.
 */
public class LoreFragmentScreen extends Screen {
    private static final int PAGE_W = PaperPiece.SHEET.width, PAGE_H = PaperPiece.SHEET.height;
    /** The window the sheet needs at full size; a smaller one shrinks it, a larger one never grows it. */
    private static final float NEED_W = PAGE_W + 40;
    /** Under the heading the passage begins here, and this much paper is left below its closing rule. */
    private static final int TEXT_TOP = 60, FOOT = 34;
    /** Written between these columns. */
    private static final int IN = 22, OUT = PAGE_W - 22;
    /** The passage's size and the distance between its lines. */
    private static final float BODY = 12;
    private static final int LEADING = 14;
    private static final float DIM_MS = 300, SHEET_AT = 80, SHEET_MS = 420, INK_AT = 380, INK_MS = 500, CLOSE_MS = 200;

    private final String passage;
    /** Where Esc goes back to, or null for the world. */
    private final Screen back;
    private int pageH = PAGE_H;
    private final long opened = Util.getMillis();
    private long closing;
    private float scale, leftX, topY;
    private List<FormattedCharSequence> lines = List.of();

    private LoreFragmentScreen(Component title, Component passage, Screen back) {
        super(title);
        this.passage = "\u201c" + passage.getString() + "\u201d";
        this.back = back;
    }

    public static void open(ItemStack stack) { open(stack, null); }

    /** Opens a fragment over another screen, which Esc returns to. */
    public static void open(ItemStack stack, Screen back) {
        Minecraft.getInstance().setScreen(new LoreFragmentScreen(
                stack.getHoverName(), Component.translatable(stack.getDescriptionId() + ".text"), back));
    }

    @Override protected void init() {
        lines = font.split(Component.literal(passage).withStyle(s -> s.withFont(ITALIC)), Math.round((OUT - IN) * 16 / BODY));
        pageH = TEXT_TOP + lines.size() * LEADING + FOOT;
        scale = Math.min(1F, Math.min(width / NEED_W, height / (pageH + 16F)));
        leftX = (width - PAGE_W * scale) / 2;
        topY = (height - pageH * scale) / 2;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        if (closing != 0 && Util.getMillis() - closing >= CLOSE_MS) leave();
    }

    private void leave() {
        if (back != null) minecraft.setScreen(back);
        else super.onClose();
    }

    @Override public void onClose() {
        if (PaperMotion.weight() == 0) leave();
        else if (closing == 0) closing = Util.getMillis();
    }

    private float since(float at, float span) { return PaperMotion.since(Util.getMillis(), opened, at, span); }

    private float leaving() { return closing == 0 ? 0 : PaperMotion.unit((Util.getMillis() - closing) / CLOSE_MS); }

    @Override public void renderBackground(GuiGraphics g, int x, int y, float dt) {}

    @Override public void render(GuiGraphics g, int x, int y, float dt) {
        float leave = leaving();
        Paper.vignette(g, width, height, closing != 0 ? 1 - leave : since(0, DIM_MS));

        // The sheet rises into place, the darker one under it a moment behind; both drop away on closing.
        float rise = height - topY + 20;
        float sheet = Math.max(1 - PaperMotion.out(since(SHEET_AT, SHEET_MS)), leave * leave);
        float under = Math.max(1 - PaperMotion.out(since(SHEET_AT + 60, SHEET_MS)), leave * leave);
        g.pose().pushPose();
        g.pose().translate(leftX, topY + rise * under, 0);
        g.pose().scale(scale, scale, 1);
        // The sheet under it is the same paper, darker and turned a little about its middle.
        g.pose().translate(PAGE_W / 2F - 6, pageH / 2F - 2, 0);
        g.pose().mulPose(com.mojang.math.Axis.ZP.rotationDegrees(-2.2F));
        g.pose().translate(-PAGE_W / 2F, -pageH / 2F, 0);
        PaperPiece.SHEET.drawTall(g, 0, 0, pageH, .8F, 1);
        g.pose().popPose();

        g.pose().pushPose();
        g.pose().translate(leftX, topY + rise * sheet, 0);
        g.pose().scale(scale, scale, 1);
        PaperPiece.SHEET.drawTall(g, 0, 0, pageH, 1);
        var a = new PaperArt(g, font, 0, 0, PaperMotion.out(since(INK_AT, INK_MS)));
        page(a);
        g.pose().popPose();
    }

    private void page(PaperArt a) {
        int center = PAGE_W / 2;
        a.centered(title.getString(), center, 16, 17, RED, false, OUT - IN);
        a.centered(Component.translatable("item.merlins_inferno.lore_fragment.subtitle").getString(), center, 33, 11, MUTED, true, OUT - IN);
        a.rule(IN, 47, OUT - IN, 0xff8f7a64);
        int ink = a.tint(INK);
        if ((ink >>> 24) < 5) return;
        int top = TEXT_TOP, height = lines.size() * LEADING;
        a.g.pose().pushPose();
        a.g.pose().translate(IN, top + BODY * SINK, 0);
        a.g.pose().scale(BODY / 16, BODY / 16, 1);
        for (int i = 0; i < lines.size(); i++) a.g.drawString(font, lines.get(i), 0, Math.round(i * LEADING * 16 / BODY), ink, false);
        a.g.pose().popPose();
        a.rule(center - 30, top + height + 6, 60, 0xff8f7a64);
    }
}
