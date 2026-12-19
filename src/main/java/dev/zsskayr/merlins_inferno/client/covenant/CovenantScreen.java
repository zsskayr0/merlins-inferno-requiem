package dev.zsskayr.merlins_inferno.client.covenant;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.PacketDistributor;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.covenant.CovenantRules;
import dev.zsskayr.merlins_inferno.covenant.CovenantRules.Verdict;
import dev.zsskayr.merlins_inferno.event.RouteHome.Route;
import dev.zsskayr.merlins_inferno.network.CovenantSwearPayload;

/**
 * A Covenant Stone's oath, written on one sheet of the Grimmorium's paper: what it gives, at what tier, and a choice. Nothing
 * is sworn here: "Swear" only asks the server, which checks everything again; when it answers, the stamp sets the route's seal
 * on the sheet, the sheet goes, and the oath's title is shown.
 */
public class CovenantScreen extends Screen {
    private static final int W = PaperPiece.SHEET.width, H = PaperPiece.SHEET.height, CX = W / 2;
    private static final int SEAL_Y = 54, SEAL = 64;
    private static final float OPEN_MS = 260, STAMP_FRAME_MS = 55, LINGER_MS = 420;

    private final BlockPos pos;
    private final Route route;
    private final int circle;
    private final Verdict verdict;
    private final int tier;
    private final long opened = Util.getMillis();
    private float scale, left, top;
    private boolean asked;
    private long stampedAt = -1;
    private int sealTier;
    private int[] yes = new int[4], no = new int[4];

    public CovenantScreen(BlockPos pos, Route route, int circle, Verdict verdict, int tier) {
        super(Component.translatable("screen.merlins_inferno.covenant.title." + route.id));
        this.pos = pos;
        this.route = route;
        this.circle = circle;
        this.verdict = verdict;
        this.tier = tier;
    }

    public Route route() {
        return route;
    }

    /** The server swore the oath: the stamp comes down. */
    public void seal(int tier) {
        if (stampedAt < 0) {
            stampedAt = Util.getMillis();
            sealTier = tier;
        }
    }

    public static ResourceLocation seal(Route route) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/covenant/emblem_" + route.id + "_seal.png");
    }

    /** The ink the route's own name is written in. */
    public static int ink(Route route) {
        return switch (route) {
            case INFERNAL -> 0xff8a2a22;
            case MUNDANE -> 0xff4d5f34;
            case ANGELICAL -> 0xff36598f;
        };
    }

    @Override
    protected void init() {
        scale = Math.min(1F, Math.min(width / (W + 24F), height / (H + 24F)));
        left = (width - W * scale) / 2;
        top = (height - H * scale) / 2;
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void renderBackground(GuiGraphics g, int x, int y, float dt) {}

    private int stampFrame() {
        return stampedAt < 0 ? -1 : (int) ((Util.getMillis() - stampedAt) / STAMP_FRAME_MS);
    }

    @Override
    public void tick() {
        if (stampedAt >= 0 && stampFrame() >= PaperPiece.STAMP.frames && Util.getMillis() - stampedAt > PaperPiece.STAMP.frames * STAMP_FRAME_MS + LINGER_MS * PaperMotion.weight()) {
            onClose();
            CovenantTitle.show(route, sealTier, verdict == Verdict.REAPPLY);
        }
    }

    private static String t(String key, Object... args) {
        return Component.translatable("screen.merlins_inferno.covenant." + key, args).getString();
    }

    private static String routeName(Route route) {
        return t("route." + route.id);
    }

    private static String percent(int tier) {
        return Math.round(CovenantRules.strength(tier) * 100) + "%";
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        float shown = PaperMotion.out(PaperMotion.since(Util.getMillis(), opened, 0, OPEN_MS));
        Paper.vignette(g, width, height, shown);
        g.pose().pushPose();
        g.pose().translate(left, top + (1 - shown) * 24, 0);
        g.pose().scale(scale, scale, 1);
        PaperPiece.SHEET.draw(g, 0, 0, 0, shown);
        PaperArt a = new PaperArt(g, font, (mouseX - left) / scale, (mouseY - top) / scale, shown);
        sheet(a);
        g.pose().popPose();
    }

    private void sheet(PaperArt a) {
        int frame = stampFrame();
        boolean set = frame >= PaperPiece.STAMP_STRIKE;
        float sealAlpha = set ? 1 : (verdict == Verdict.ALREADY || verdict == Verdict.REAPPLY ? 0.55F : 0.22F);
        drawSeal(a, sealAlpha * a.opacity);
        if (frame >= 0 && frame < PaperPiece.STAMP.frames) PaperPiece.STAMP.draw(a.g, CX - 62, SEAL_Y - 30 - 18, frame, a.opacity);

        a.centered(t("title." + route.id), CX, 92, 22, ink(route), false, W - 40);
        a.centered(t("circle." + circle), CX, 118, 12, PaperArt.MUTED, true, W - 60);
        a.rule(CX - 70, 136, 140, PaperArt.MUTED);
        a.centered(t("motto." + route.id), CX, 144, 11, PaperArt.MUTED, true, W - 50);

        int shownTier = Math.max(tier, CovenantRules.TIER_II);
        Route[] others = java.util.Arrays.stream(Route.values()).filter(r -> r != route).toArray(Route[]::new);
        a.right("+" + percent(shownTier), 84, 170, 13, PaperArt.RED, false, 40);
        a.text(t("against", routeName(others[0]), routeName(others[1])), 92, 171, 12, PaperArt.INK, false, W - 92 - 30);
        a.right("-" + percent(shownTier), 84, 190, 13, PaperArt.RED, false, 40);
        a.text(t("from", routeName(route)), 92, 191, 12, PaperArt.INK, false, W - 92 - 30);
        a.centered(shownTier >= CovenantRules.TIER_III ? t("deepest") : t("deepens", percent(CovenantRules.TIER_III)), CX, 212, 10, PaperArt.MUTED, true, W - 60);

        a.centered(t("oath." + shownTier), CX, 230, 24, PaperArt.RED, false, W - 60);
        a.centered(t("warning"), CX, 264, 9, PaperArt.RED, true, W - 50);
        if (verdict == Verdict.BOUND) a.centered(t("bound"), CX, 278, 10, PaperArt.RED, true, W - 60);
        if (verdict == Verdict.ALREADY) a.centered(t("already"), CX, 278, 10, PaperArt.MUTED, true, W - 60);

        boolean open = verdict.grants() && !asked && stampedAt < 0;
        yes = button(a, verdict == Verdict.REAPPLY ? t("deepen") : t("swear"), 96, 292, open, true);
        no = button(a, t("leave"), 200, 292, stampedAt < 0, false);
    }

    /** A written choice: red when it would swear, ink otherwise, faded when it can't be taken; red corners on hover. Returns its box. */
    private static int[] button(PaperArt a, String label, int cx, int y, boolean enabled, boolean oath) {
        float size = 14;
        int w = a.width(label, size, false), h = 16;
        int x = cx - w / 2;
        boolean hover = enabled && a.over(x - 6, y - 4, w + 12, h + 6);
        int color = !enabled ? 0x9975604d : oath || hover ? PaperArt.RED : PaperArt.INK;
        a.text(label, x, y, size, color, false, W);
        if (hover) PaperPiece.highlight(a.g, x - 8, y - 6, w + 16, h + 10, a.opacity);
        return new int[] {x - 6, y - 4, w + 12, h + 6};
    }

    private void drawSeal(PaperArt a, float alpha) {
        if (alpha <= 0.01F) return;
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(1, 1, 1, alpha);
        a.g.blit(seal(route), CX - SEAL / 2, SEAL_Y - SEAL / 2, SEAL, SEAL, 0, 0, 32, 32, 32, 32);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    private boolean inside(int[] box, double mx, double my) {
        return mx >= box[0] && my >= box[1] && mx < box[0] + box[2] && my < box[1] + box[3];
    }

    @Override
    public boolean mouseClicked(double mouseX, double mouseY, int button) {
        if (button != 0 || stampedAt >= 0) return super.mouseClicked(mouseX, mouseY, button);
        double mx = (mouseX - left) / scale, my = (mouseY - top) / scale;
        if (verdict.grants() && !asked && inside(yes, mx, my)) {
            asked = true;
            PacketDistributor.sendToServer(new CovenantSwearPayload(pos));
            return true;
        }
        if (inside(no, mx, my)) {
            onClose();
            return true;
        }
        return super.mouseClicked(mouseX, mouseY, button);
    }
}
