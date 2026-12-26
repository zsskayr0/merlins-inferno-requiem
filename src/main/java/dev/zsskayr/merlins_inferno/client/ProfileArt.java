package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** The shared paper hand ({@link PaperArt}) with the bestiary's own pieces: meters and traits. */
final class ProfileArt extends PaperArt {
    ProfileArt(GuiGraphics g, Font font, double mx, double my, float opacity) {
        super(g, font, mx, my, opacity);
    }

    void meter(MountMotion.Meter m, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(1.5f,1.5f,1);
        g.pose().translate(-80,0,0);
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1,1,1,opacity);
        g.blit(HydeOrderWheel.texture("compass/socket"),80,0,0,0,86,8,86,8);
        MountHud.meter(g,m,2,opacity,MountHudConfig.MOTION.get().floatValue());
        g.pose().popPose();
    }

    private static final ResourceLocation HUNGER_BAR = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID,
            "textures/gui/creature_profile/hunger_bar.png");

    /** The hunger gauge: the same socket and islands as the meters, without their motion. */
    void gauge(float fill, int x, int y) {
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(1.5f,1.5f,1);
        g.pose().translate(-80,0,0);
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1,1,1,opacity);
        g.blit(HydeOrderWheel.texture("compass/socket"),80,0,0,0,86,8,86,8);
        int width=Math.round(Math.clamp(fill,0f,1f)*80);
        if(width>0)g.blit(HUNGER_BAR,83,2,0,0,width,4,80,4);
        RenderSystem.setShaderColor(1,1,1,1);
        g.pose().popPose();
    }

    /** How far a page's ribbon hangs out when open: at least so far, and more for a longer name, all of them in one size. */
    int ribbonOpen(String name) { return Math.max(84, width(name, 11, false) + 41); }
    /** A ribbon coming {@code length} out from under a sheet's edge; its plain side runs on when that is longer than the piece. */
    void ribbon(boolean open, int edge, int length, int y) {
        Paper piece = open ? Paper.BOOKMARK_OPEN : Paper.BOOKMARK;
        int under = edge - 6, at = edge + length - piece.width;
        if (at > under) piece.draw(g, under, y, 0, at - under, 1);
        piece.draw(g, at, y, Math.max(0, under - at), piece.width, 1);
    }

    /** The same out of a sheet's left edge, at x 0, pointing the other way. */
    void ribbonLeft(boolean open, int length, int y) {
        if (length <= 0) return;
        Paper piece = open ? Paper.BOOKMARK_OPEN : Paper.BOOKMARK;
        int w = Math.min(piece.width, length + 6);
        piece.drawMirrored(g, -length, y, 0, w);
        piece.drawMirrored(g, w - length, y, piece.width - (length + 6 - w), length + 6 - w);
    }

    /** A trait's own mark. */
    void trait(String id, int cx, int cy, int size) {
        icon(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/creature_profile/raven/traits/" + id + ".png"), cx, cy, size, 0xffffffff, 96);
    }
}
