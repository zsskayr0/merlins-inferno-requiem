package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.platform.Lighting;
import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.Locale;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import org.lwjgl.opengl.GL11;

final class ProfileArt {
    static final int INK = 0xffede2d7, MUTED = 0xffb9aca2, GOLD = 0xffefbd6e;
    static final ResourceLocation ROMAN = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fell_rm");
    static final ResourceLocation ITALIC = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fell_it");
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

    void bevel(int x,int y,int w,int h,int surface) {
        panel(x,y,w,h,0xff292327,0xff131217);
        panel(x+1,y+1,w-2,h-2,0xff685b55,surface);
        rule(x+6,y+1,w-12,0x908e7a6b);
        rule(x+7,y+h-3,w-14,0x95060609);
        for(int side:new int[]{0,1}) {
            int edge=side==0?x:x+w-1;
            int dir=side==0?1:-1;
            for(int i=0;i<4;i++){
                int u=edge+dir*(2+i);
                g.fill(u,y+5-i,u+1,y+6-i,tint(0xff998375));
                g.fill(u,y+h-6+i,u+1,y+h-5+i,tint(0xff514642));
            }
        }
    }

    void card(int x,int y,int w,int h) { panel(x,y,w,h,0xff46464e,0x60101016); }

    void text(String s, int x, int y, float size, int color, boolean italic, int max) {
        Component c = Component.literal(s).withStyle(a -> a.withFont(italic ? ITALIC : ROMAN));
        float scale = Math.min(size / 16, max / (float)Math.max(1, font.width(c)));
        int ink = tint(color);
        if ((ink >>> 24) < 5) return;
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(scale,scale,1);
        g.drawString(font,c,0,0,ink,false);
        g.pose().popPose();
    }

    void label(String s,int x,int y,int w) { text(s,x,y,13,INK,false,w); }
    void note(String s,int x,int y,int w) { text(s,x,y,11,MUTED,true,w); }

    void sprite(String path,int x,int y,int size,int res) {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor(1,1,1,opacity);
        g.blit(HydeOrderWheel.texture(path),x,y,size,size,0,0,res,res,res,res);
        RenderSystem.setShaderColor(1,1,1,1);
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

    /** A small pill switch, copper when on. A switch the player may not touch is dimmed. */
    void toggle(int x,int y,boolean on,boolean hover,boolean locked) {
        int rim=locked?0xff3a3940:on?0xffb88462:hover?0xffaf9680:0xff484852;
        int body=locked?0xff131217:on?0xff4a3326:0xff16151a;
        panel(x,y,30,14,rim,body);
        int knob=locked?0xff55525a:on?0xffd6a37c:MUTED;
        int kx=x+(on?18:2);
        panel(kx,y+2,10,10,knob,knob);
        g.fill(kx+3,y+4,kx+7,y+5,tint(0x3cffffff));
    }

    enum Mark {
        PROFILE, ATTRIBUTES, BEHAVIOR, FEMALE, MALE, EDIT, CLOSE, TURN, EXPAND, SADDLE, ARMOR, HEAD, HEART, BOLT, HUNGER, MASK, BUILD, INVENTORY;
        final ResourceLocation texture = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID,
                "textures/gui/creature_profile/" + name().toLowerCase(Locale.ROOT) + ".png");
    }

    void icon(Mark mark, int cx, int cy, int size, int color) {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f,
                (color & 255) / 255f, opacity);
        g.blit(mark.texture,cx-size/2,cy-size/2,size,size,0,0,16,16,16,16);
        RenderSystem.setShaderColor(1,1,1,1);
    }

    /** A trait's own mark, drawn like the others: white with a dark rim, tinted. */
    void trait(String id, int cx, int cy, int size, int color) {
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor((color >> 16 & 255) / 255f, (color >> 8 & 255) / 255f,
                (color & 255) / 255f, opacity);
        g.blit(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/creature_profile/traits/" + id + ".png"),
                cx-size/2,cy-size/2,size,size,0,0,16,16,16,16);
        RenderSystem.setShaderColor(1,1,1,1);
    }

    void rule(int x,int y,int width,int color) {
        for(int i=0;i<12;i++){
            float opacity=1-Math.abs(i-5.5f)/6;
            g.fill(x+width*i/12,y,x+width*(i+1)/12,y+1,tint((Math.round((color>>>24)*opacity)<<24)|(color&0xffffff)));
        }
    }

    void frame(int left,int width,int top,int height) {
        bevel(left,top,width,height-top,0xff151418);
        rule(left+12,top+1,width-24,0xffb0987e);
        rule(left+12,height-2,width-24,0xff766354);
        for(int sx:new int[]{-1,1}) for(int sy:new int[]{-1,1}) {
            int x=sx==1?left:left+width-1, y=sy==1?top:height-1;
            for(int i=0;i<13;i++) {
                int u=x+sx*(3+i), v=y+sy*(15-i);
                int c=tint(i<3||i>9?0xff564944:0xff977e68);
                g.fill(u,v,u+1,v+1,c);
                g.fill(u,v+sy,u+1,v+sy+1,tint(0xff382f2e));
            }
        }
    }

    void bookmark(int top,int length,boolean active,boolean hover) {
        int edge=tint(active?GOLD:hover?0xffaf9680:0xff695957);
        for(int row=0;row<30;row++){
            int notch=(14-Math.abs(14-row))/2;
            int start=16-length+notch;
            int y=top+row;
            int body=active?0xff51382a:hover?0xff342d2c:0xff262329;
            g.fill(start,y,16,y+1,edge);
            if(row==0||row==29)continue;
            g.fill(start+1,y,16,y+1,tint(body));
            g.fill(start+2,y,start+3,y+1,tint(active?0xff8a623d:0xff453a39));
            g.fill(11,y,15,y+1,tint(0x590e090a));
        }
    }

    /** The creature turns about its middle, which stays put while zooming. */
    void model(LivingEntity mob,float yaw,float degrees,float zoom,boolean basalt) {
        float half = mob.getBbHeight() / 2, centre = 142 - 37 * half;
        shadow(centre + 37 * zoom * half + 3, zoom, 1 - Math.abs(degrees) / 90);
        var pose = g.pose().last().pose();
        Vector3f min=pose.transformPosition(new Vector3f(28,30,0));
        Vector3f max=pose.transformPosition(new Vector3f(226,167,0));
        g.enableScissor((int)min.x,(int)min.y,(int)max.x,(int)max.y);
        float body = mob.yBodyRot, head = mob.yHeadRot, prev = mob.yHeadRotO;
        float oldBody = mob.yBodyRotO;
        float pitch = mob.getXRot(), oldPitch = mob.xRotO;
        try {
            mob.yBodyRotO = mob.yBodyRot = mob.yHeadRot = mob.yHeadRotO = 180 + yaw;
            mob.setXRot(0);
            mob.xRotO = 0;
            Quaternionf tilt = new Quaternionf().rotationX(degrees * ((float)Math.PI / 180));
            Quaternionf turn = new Quaternionf().rotationZ((float)Math.PI).mul(tilt);
            Vector3f pivot = turn.transform(new Vector3f(0,half,0)).negate();
            g.flush();
            if (basalt) RenderSystem.setShaderColor(1.54f,1.49f,1.5f,1);
            draw(g,126,centre,37*zoom,pivot,turn,tilt,mob);
        } finally {
            RenderSystem.setShaderColor(1,1,1,1);
            mob.yBodyRotO = oldBody;
            mob.yBodyRot = body;
            mob.yHeadRot = head;
            mob.yHeadRotO = prev;
            mob.setXRot(pitch);
            mob.xRotO = oldPitch;
            g.disableScissor();
            // A close-up reaches far towards the viewer; what is drawn next still belongs on top.
            RenderSystem.clear(GL11.GL_DEPTH_BUFFER_BIT, Minecraft.ON_OSX);
        }
    }

    /**
     * Vanilla's inventory entity, except for the partial tick: vanilla passes 1, ahead of the world's render.
     * GeckoLib shares one clock between both, so the creature in the world would see time run backwards on
     * every frame and keep restarting its clip.
     */
    private static void draw(GuiGraphics g,float x,float y,float scale,Vector3f offset,Quaternionf turn,
                             Quaternionf camera,LivingEntity mob) {
        Minecraft mc = Minecraft.getInstance();
        float partial = mc.getTimer().getGameTimeDeltaPartialTick(!mob.level().tickRateManager().isEntityFrozen(mob));
        g.pose().pushPose();
        g.pose().translate(x,y,50);
        g.pose().scale(scale,scale,-scale);
        g.pose().translate(offset.x,offset.y,offset.z);
        g.pose().mulPose(turn);
        Lighting.setupForEntityInInventory();
        var dispatcher = mc.getEntityRenderDispatcher();
        dispatcher.overrideCameraOrientation(camera.conjugate(new Quaternionf()).rotateY((float)Math.PI));
        dispatcher.setRenderShadow(false);
        RenderSystem.runAsFancy(() -> dispatcher.render(mob,0,0,0,0,partial,g.pose(),g.bufferSource(),
                LightTexture.FULL_BRIGHT));
        g.flush();
        dispatcher.setRenderShadow(true);
        g.pose().popPose();
        Lighting.setupFor3DItems();
    }

    private void shadow(float floor,float zoom,float strength) {
        int colour = tint((Math.round(0x89 * strength) << 24) | 0x060509);
        for(int row=-6;row<=6;row++){
            int y = Math.round(floor) + row, r = Math.min(99, Math.round((54-row*row) * zoom));
            if (y >= 30 && y < 167 && (colour >>> 24) != 0) g.fill(127-r,y,127+r,y+1,colour);
        }
    }
}
