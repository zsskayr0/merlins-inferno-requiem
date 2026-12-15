package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.Locale;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.LivingEntity;
import org.joml.Quaternionf;
import org.joml.Vector3f;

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

    private static final int[][] GLYPHS = {
        {0x1ce,0x1ce,0x1ce,0,0,0x1ce,0x1ce,0x1ce},
        {0x030,0x030,0x036,0x036,0x1b6,0x1b6,0x1b6,0,0x1ff},
        {0x0c6,0x1ef,0x1ff,0x0fe,0x0fe,0x07c,0x0fe,0x0ee,0x082},
        {0x040,0x1ff,0x040,0x004,0x1ff,0x004,0x020,0x1ff,0x020},
        {0x006,0x00b,0x017,0x02e,0x05c,0x0b8,0x170,0x120,0x1c0}
    };

    void glyph(int i,int x,int y,int color) {
        int[] rows = GLYPHS[i];
        for (int row=0;row<rows.length;row++)
            for (int col=0;col<9;col++)
                if ((rows[row] & 256>>col)!=0) g.fill(x+col,y+row,x+col+1,y+row+1,tint(color));
    }

    // Hand-set pixels, from shadow to edge light.
    enum Mark {
        FEMALE(0x74343a,0xd35965,0xf18a8c,
            "..33333..",".32...22.","32.....22","32.....22","22.....22",".22...22.","..22222..","....2....","....2....",".2222222.","....2....","....2...."),
        MALE(0x34465b,0x77abce,0xa5d6ee,
            "......33333","........232",".......22.2","......22..2","..33332...2",".32..22....","32....22...","22....22...","22....22...",".22..22....","..2222....."),
        HEAD(0x6a5951,0xb09b89,0xdfcaba,
            "...3...3.......","...33..33......","...323.232.....","...322322332...","..3222221222...",".322222221223..","..3222222222223",".32222221112222","322222211..111.",".222222223322..","222222221111...",".12222221......","..12222221.....","...11222222....","......11111...."),
        HEART(0x832e36,0xcd494d,0xf89686,
            "..111...111..",".12221.12221.","1233221222221","1322222222221",
            "1222222222221","1122222222211",".11222222211.","..112222211..",
            "...1122211...","....11211....",".....111.....","......1......"),
        BOLT(0x95622f,0xeab455,0xffdf92,
            ".....33333.","....33221..","....3221...","...3321....","...3223333.",
            "..3322221..","..111321...","....321....","...321.....","...31......","..31.......","..1........"),
        MASK(0x746d67,0xbdb3a0,0xf0e4ce,
            ".3...........3.",".32.........23.",".322...3...223.",".3232223222323.",
            "..23223332232..",".2233223223322.","123..23232..321",".12...232...21.",
            "..122..3..221..",".1222323232221.","..11.23232.11..","...1.23332.1...",
            ".....2...2.....","......212......",".......1......."),
        PAW(0x786b5d,0xb9aa94,0xeee0c6,
            "....3...3....","...332.332...","...232.232...",".3.121.121.3.",
            "332.......332","232..333..232","121.33223.121","...3322222...","..322222222..",
            ".32222222222.",".22222122222.",".1211...1121."),
        SADDLE(0x534f50,0x868384,0xb5afab,
            "..33.....33..",".32233333223.","3222222222223","2112222221112","1.12222221..1",
            "...1222221...","...1211121...","...12..121...","...12..121...","...11..111..."),
        TURN(0x726e68,0xaaa69d,0xe1d9c7,
            "..33.....33..",".3.........3.","3...........3","2...........2",
            ".2....3....2.","..222233222..","......33.....","......3......"),
        EXPAND(0x736e68,0xaaa69d,0xe1d9c7,
            "333...333","32.....23","3.2...2.3",".........",".........",".........","3.2...2.3","32.....23","333...333"),
        UP(0x736e68,0xaaa69d,0xe1d9c7,
            "....3....","...333...","..33233..",".33.2.33.","3...2...3","....2....","....2....","....2....","...222...");
        final int[] palette;
        final String[] pixels;
        Mark(int dark,int mid,int light,String... pixels) {
            palette=new int[]{dark,mid,light};
            this.pixels=pixels;
        }
    }

    void mark(Mark m,int x,int y,float size) {
        g.pose().pushPose();
        g.pose().translate(x,y,0);
        g.pose().scale(size,size,1);
        for(int i=0;i<m.pixels.length;i++) for(int j=0;j<m.pixels[i].length();j++){
            char c=m.pixels[i].charAt(j);
            if(c!='.') g.fill(j,i,j+1,i+1,tint(0xff000000|m.palette[c-'1']));
        }
        g.pose().popPose();
    }

    void rule(int x,int y,int width,int color) {
        for(int i=0;i<12;i++){
            float opacity=1-Math.abs(i-5.5f)/6;
            g.fill(x+width*i/12,y,x+width*(i+1)/12,y+1,tint((Math.round((color>>>24)*opacity)<<24)|(color&0xffffff)));
        }
    }

    void model(LivingEntity mob,float yaw,float zoom) {
        var pose = g.pose().last().pose();
        Vector3f min=pose.transformPosition(new Vector3f(32,30,0));
        Vector3f max=pose.transformPosition(new Vector3f(222,167,0));
        g.enableScissor((int)min.x,(int)min.y,(int)max.x,(int)max.y);
        float body = mob.yBodyRot, head = mob.yHeadRot, prev = mob.yHeadRotO;
        float oldBody = mob.yBodyRotO;
        float pitch = mob.getXRot(), oldPitch = mob.xRotO;
        try {
            mob.yBodyRotO = mob.yBodyRot = mob.yHeadRot = mob.yHeadRotO = 180 + yaw;
            mob.setXRot(0);
            mob.xRotO = 0;
            Quaternionf tilt = new Quaternionf().rotationX(.12f);
            InventoryScreen.renderEntityInInventory(g,107,146,35*zoom,new Vector3f(),
                    new Quaternionf().rotationZ((float)Math.PI).mul(tilt),tilt,mob);
        } finally {
            mob.yBodyRotO = oldBody;
            mob.yBodyRot = body;
            mob.yHeadRot = head;
            mob.yHeadRotO = prev;
            mob.setXRot(pitch);
            mob.xRotO = oldPitch;
            g.disableScissor();
        }
    }
}
