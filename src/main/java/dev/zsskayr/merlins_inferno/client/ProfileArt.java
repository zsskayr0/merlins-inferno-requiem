package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.resources.ResourceLocation;

/** The shared paper hand ({@link PaperArt}) with the bestiary's own pieces: orders, meters and traits. */
final class ProfileArt extends PaperArt {
    ProfileArt(GuiGraphics g, Font font, double mx, double my, float opacity) {
        super(g, font, mx, my, opacity);
    }

    void command(int i,int x,int y,int size,int color) {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor((color>>16&255)/255f,(color>>8&255)/255f,(color&255)/255f,opacity);
        g.blit(HydeOrderWheel.texture("orders/icons"),x,y,size,size,24*i+4,3,16,16,96,24);
        RenderSystem.setShaderColor(1,1,1,1);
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

    /** A trait's own mark, in its full colours. */
    void trait(String id, int cx, int cy, int size) {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1, 1, 1, opacity);
        g.blit(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/creature_profile/raven/traits/" + id + ".png"),
                cx-size/2,cy-size/2,size,size,0,0,16,16,16,16);
        RenderSystem.setShaderColor(1,1,1,1);
    }
}
