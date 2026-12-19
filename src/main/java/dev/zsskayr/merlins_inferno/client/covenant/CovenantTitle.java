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
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.event.RouteHome.Route;

/**
 * The oath's title, once it is sworn: a torn plate of the Grimmorium's paper drops in near the top of the screen, the
 * route's seal is stamped at its head, and the Covenant's name shows through beneath as its cover burns away. Then it
 * fades. The Circle's title (client.grimmorium.CircleTitle) is the same paper, made lower.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class CovenantTitle {
    private static final int W = PaperPiece.PLATE.width, H = PaperPiece.PLATE.height;
    /** The seal's centre at the plate's head, and the size it is printed at. */
    private static final int SEAL_Y = 40, SEAL = 36;
    private static final float DROP_MS = 650, APPEAR_AT = 250, APPEAR_MS = 1000, STAMP_AT = 900, STAMP_FRAME_MS = 55,
            HOLD_MS = 4200, FADE_MS = 900;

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
        float weight = PaperMotion.weight(), still = Math.max(.0001F, weight);
        float age = Util.getMillis() - shownAt, total = HOLD_MS + FADE_MS * still;
        if (age > total) {
            shownAt = -1;
            return;
        }
        float opacity = weight == 0 ? (age > HOLD_MS ? 0 : 1) : PaperMotion.unit((total - age) / (FADE_MS * still));
        if (opacity <= .01F) return;
        float drop = weight == 0 ? 1 : PaperMotion.out(PaperMotion.unit(age / (DROP_MS * still)));
        int sw = g.guiWidth(), x = (sw - W) / 2, y = Math.max(12, g.guiHeight() / 10), cx = W / 2;
        g.pose().pushPose();
        g.pose().translate(x, y - (1 - drop) * (y + H + 10), 0);
        PaperPiece.PLATE_BACK.draw(g, -2, -3, 0, opacity);
        PaperPiece.PLATE.draw(g, 0, 0, 0, opacity);
        PaperArt a = new PaperArt(g, mc.font, -1, -1, opacity);
        a.centered(Component.translatable("screen.merlins_inferno.covenant.title." + route.id).getString(), cx, 68, 20, CovenantScreen.ink(route), false, W - 40);
        String sub = Component.translatable("screen.merlins_inferno.covenant.banner." + (deepened ? "deepened" : "sworn"),
                Component.translatable("screen.merlins_inferno.covenant.oath." + tier)).getString();
        a.centered(sub, cx, 89, 10, PaperArt.MUTED, true, W - 50);
        // The writing shows through as a cover of the same paper burns off it.
        int cover = weight == 0 ? PaperPiece.APPEAR.frames : (int) ((age - APPEAR_AT * still) / (APPEAR_MS * still) * PaperPiece.APPEAR.frames);
        if (cover < PaperPiece.APPEAR.frames) PaperPiece.APPEAR.draw(g, 14, 62, W - 28, 44, Math.max(0, cover), opacity);
        // The route's seal is stamped at the head, the stamp coming down and lifting away.
        int frame = weight == 0 ? PaperPiece.STAMP.frames : (int) ((age - STAMP_AT * still) / (STAMP_FRAME_MS * still));
        if (frame >= PaperPiece.STAMP_STRIKE || !PaperPiece.STAMP.present() && frame >= 0) {
            RenderSystem.enableBlend();
            RenderSystem.defaultBlendFunc();
            RenderSystem.setShaderColor(1, 1, 1, opacity);
            g.blit(CovenantScreen.seal(route), cx - SEAL / 2, SEAL_Y - SEAL / 2, SEAL, SEAL, 0, 0, 32, 32, 32, 32);
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
        if (frame >= 0 && frame < PaperPiece.STAMP.frames) PaperPiece.STAMP.draw(g, cx - 62, SEAL_Y - 30, frame, opacity);
        g.pose().popPose();
    }
}
