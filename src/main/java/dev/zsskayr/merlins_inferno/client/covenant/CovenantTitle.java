package dev.zsskayr.merlins_inferno.client.covenant;

import com.mojang.blaze3d.systems.RenderSystem;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.fml.event.lifecycle.FMLClientSetupEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.block.CovenantStoneBlock;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.event.RouteHome.Route;

/**
 * The oath's title, once it is sworn: a strip of paper near the top of the screen whose cover burns away from the middle out,
 * uncovering the Covenant's name, with the route's seal set above it. Then it fades.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class CovenantTitle {
    private static final int STRIP_W = 250, STRIP_H = 46;
    private static final float APPEAR_MS = 1100, HOLD_MS = 3200, FADE_MS = 900;

    private static Route route;
    private static int tier;
    private static boolean deepened;
    private static long shownAt = -1;

    private CovenantTitle() {
    }

    public static void show(Route sworn, int newTier, boolean deeper) {
        route = sworn;
        tier = newTier;
        deepened = deeper;
        shownAt = Util.getMillis();
    }

    @SubscribeEvent
    static void onClientSetup(FMLClientSetupEvent event) {
        CovenantStoneBlock.localPlayer = () -> Minecraft.getInstance().player;
    }

    @SubscribeEvent
    static void onRegisterGuiLayers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.TITLE, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "covenant_title"), CovenantTitle::render);
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        if (shownAt < 0 || route == null) return;
        Minecraft mc = Minecraft.getInstance();
        float weight = Math.max(0.0001F, PaperMotion.weight());
        float age = Util.getMillis() - shownAt;
        float appear = APPEAR_MS * weight, total = appear + HOLD_MS + FADE_MS * weight;
        if (age > total) {
            shownAt = -1;
            return;
        }
        float opacity = PaperMotion.weight() == 0 ? (age > appear + HOLD_MS ? 0 : 1) : PaperMotion.unit((total - age) / (FADE_MS * weight));
        if (opacity <= 0.01F) return;
        int sw = g.guiWidth();
        int x = (sw - STRIP_W) / 2, y = Math.max(40, g.guiHeight() / 6);
        PaperArt a = new PaperArt(g, mc.font, -1, -1, opacity);
        a.panel(x, y, STRIP_W, STRIP_H, Paper.LINE, Paper.SHEET);
        a.centered(Component.translatable("screen.merlins_inferno.covenant.title." + route.id).getString(), sw / 2, y + 8, 20, CovenantScreen.ink(route), false, STRIP_W - 20);
        String sub = Component.translatable("screen.merlins_inferno.covenant.banner." + (deepened ? "deepened" : "sworn"),
                Component.translatable("screen.merlins_inferno.covenant.oath." + tier)).getString();
        a.centered(sub, sw / 2, y + 31, 10, PaperArt.MUTED, true, STRIP_W - 30);
        int frame = PaperMotion.weight() == 0 ? PaperPiece.APPEAR.frames : (int) (age / appear * PaperPiece.APPEAR.frames);
        if (frame < PaperPiece.APPEAR.frames) PaperPiece.APPEAR.draw(g, x - 6, y - 8, STRIP_W + 12, STRIP_H + 16, frame, opacity);
        float sealIn = PaperMotion.unit((age - appear * 0.6F) / 250F);
        if (sealIn > 0) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1, 1, 1, sealIn * opacity);
            int s = 36;
            g.blit(CovenantScreen.seal(route), sw / 2 - s / 2, y - s + 4, s, s, 0, 0, 32, 32, 32, 32);
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }
}
