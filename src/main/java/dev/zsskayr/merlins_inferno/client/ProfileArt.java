package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;

final class ProfileArt {
    /** Written on paper: brown ink, its faded form, and the rubricator's red for what is chosen or stands out. */
    static final int INK = 0xff38271f, MUTED = 0xff75604d, RED = 0xffa32a25, GREEN = 0xff3f6b3a;
    static final ResourceLocation ROMAN = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fell_rm");
    static final ResourceLocation ITALIC = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fell_it");
    /** The face stands high in its line; let down this share of its size, a text's y is the top of its capitals. */
    private static final float SINK = .16F;
    final GuiGraphics g;
    final Font font;
    final double mx, my;
    final float opacity;

    ProfileArt(GuiGraphics g, Font font, double mx, double my, float opacity) {
        this.g = g;
        this.font = font;
        this.mx = mx;
        this.my = my;
        this.opacity = opacity;
    }

    static String title(Enum<?> e) {
        return e.name().substring(0, 1) + e.name().substring(1).toLowerCase(Locale.ROOT);
    }

    int tint(int color) { return (color & 0xffffff) | Math.round((color >>> 24) * opacity) << 24; }

    boolean over(int x, int y, int w, int h) { return mx >= x && my >= y && mx < x+w && my < y+h; }

    void panel(int x, int y, int w, int h, int rim, int body) {
        int r = Math.min(8, h / 3);
        int edge = tint(rim), bg = tint(body);
        for (int i = 0; i < r; i++) {
            int a = inset(r, i), b = i == 0 ? w / 2 : 1 + inset(r - 1, i - 1);
            for (int row = y+i; row <= y+h-1-i; row += h-1-2*i) {
                if (i == 0) g.fill(x+a,row,x+w-a,row+1,edge);
                else {
                    g.fill(x+a,row,x+b,row+1,edge);
                    g.fill(x+b,row,x+w-b,row+1,bg);
                    g.fill(x+w-b,row,x+w-a,row+1,edge);
                }
            }
        }
        g.fill(x,y+r,x+1,y+h-r,edge);
        g.fill(x+1,y+r,x+w-1,y+h-r,bg);
        g.fill(x+w-1,y+r,x+w,y+h-r,edge);
    }

    private static int inset(int r, int i) {
        double d = r-i-.5;
        return Math.round((float)(r-Math.sqrt(r*r-d*d)));
    }

    void text(String s, int x, int y, float size, int color, boolean italic, int max) {
        Component c = Component.literal(s).withStyle(a -> a.withFont(italic ? ITALIC : ROMAN));
        float scale = Math.min(size / 16, max / (float)Math.max(1, font.width(c)));
        int ink = tint(color);
        if ((ink >>> 24) < 5) return;
        g.pose().pushPose();
        g.pose().translate(x,y+size*SINK,0);
        g.pose().scale(scale,scale,1);
        g.drawString(font,c,0,0,ink,false);
        g.pose().popPose();
    }

    void note(String s,int x,int y,int w) { text(s,x,y,10,MUTED,true,w); }

    int width(String s, float size, boolean italic) {
        return Math.round(font.width(Component.literal(s).withStyle(a -> a.withFont(italic ? ITALIC : ROMAN))) * size / 16);
    }

    void right(String s, int edge, int y, float size, int color, boolean italic, int max) {
        text(s, edge - Math.min(max, width(s, size, italic)), y, size, color, italic, max);
    }

    void centered(String s, int center, int y, float size, int color, boolean italic, int max) {
        text(s, center - Math.min(max, width(s, size, italic)) / 2, y, size, color, italic, max);
    }

    /** How many lines {@link #lines} would take. */
    int count(String s, int w) {
        return font.split(Component.literal(s).withStyle(a -> a.withFont(ITALIC)), Math.round(w * 1.6F)).size();
    }

    /** Small italics over as many lines as they need; returns how many. */
    int lines(String s, int x, int y, int w, int color) {
        var lines = font.split(Component.literal(s).withStyle(a -> a.withFont(ITALIC)), Math.round(w * 1.6F));
        int ink = tint(color);
        if ((ink >>> 24) < 5) return lines.size();
        g.pose().pushPose();
        g.pose().translate(x, y + 10 * SINK, 0);
        g.pose().scale(.625F, .625F, 1);
        for (int i = 0; i < lines.size(); i++) g.drawString(font, lines.get(i), 0, i * 16, ink, false);
        g.pose().popPose();
        return lines.size();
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

    /** A small pill switch, red when on. A switch the player may not touch is faded. */
    void toggle(int x,int y,boolean on,boolean hover,boolean locked) {
        int rim=locked?0xffb4a794:on||hover?RED:MUTED;
        panel(x,y,26,12,rim,on&&!locked?0xffb5453c:0xffdccba8);
        int knob=locked?0xffb4a794:on?0xfff6ecd6:MUTED;
        int kx=x+(on?16:2);
        panel(kx,y+2,8,8,knob,knob);
    }

    enum Mark {
        PROFILE, ATTRIBUTES, BEHAVIOR, FEMALE, MALE, EDIT(true), CLOSE(true), TURN, EXPAND, SADDLE,
        ARMOR, HEAD, HEART(true), BOLT(true), HUNGER(true), MASK(true), BUILD, INVENTORY(true);
        /** Full-colour art from Raven Fantasy Icons, drawn as it is instead of tinted. */
        final boolean coloured;
        final ResourceLocation texture;
        Mark() { this(false); }
        Mark(boolean coloured) {
            this.coloured = coloured;
            texture = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/creature_profile/"
                    + (coloured ? "raven/" : "") + name().toLowerCase(Locale.ROOT) + ".png");
        }
    }

    void icon(Mark mark, int cx, int cy, int size, int color) {
        // Colour art only keeps the resting/hover difference: resting is a little darker.
        if (mark.coloured) color = color == MUTED ? 0xffc8c8c8 : 0xffffffff;
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f,
                (color & 255) / 255f, opacity);
        g.blit(mark.texture,cx-size/2,cy-size/2,size,size,0,0,16,16,16,16);
        RenderSystem.setShaderColor(1,1,1,1);
    }

    /** A trait's own mark, in its full colours. */
    void trait(String id, int cx, int cy, int size) {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1, 1, 1, opacity);
        g.blit(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/creature_profile/raven/traits/" + id + ".png"),
                cx-size/2,cy-size/2,size,size,0,0,16,16,16,16);
        RenderSystem.setShaderColor(1,1,1,1);
    }

    void rule(int x,int y,int width,int color) {
        for(int i=0;i<12;i++){
            float opacity=1-Math.abs(i-5.5f)/6;
            g.fill(x+width*i/12,y,x+width*(i+1)/12,y+1,tint((Math.round((color>>>24)*opacity)<<24)|(color&0xffffff)));
        }
    }
}
