package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;
import dev.zsskayr.merlins_inferno.network.HydeOrderPayload;
import dev.zsskayr.merlins_inferno.network.ProfileRequest;
import net.neoforged.neoforge.network.PacketDistributor;
import net.minecraft.world.entity.ai.attributes.Attributes;
import static dev.zsskayr.merlins_inferno.client.ProfileArt.*;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.menu.CreatureProfileMenu;
import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class CreatureProfileScreen extends AbstractContainerScreen<CreatureProfileMenu> {
    private static final int W = 400, H = 272;
    private final MountMotion motion = new MountMotion();
    private final long opened = Util.getMillis();
    private long changed, closing;
    private float scale, yaw = 39, zoom = 1, targetYaw=39, targetZoom=1;
    private String tip;
    private int editRight;
    private long lastFrame;
    private final boolean[] equipped=new boolean[2];
    private int page;
    private String editing;
    private boolean rotating;
    private final long[] equipTime=new long[2];
    private final java.util.Map<String,String> readings = new java.util.HashMap<>();
    private final java.util.Map<String,Long> flashes = new java.util.HashMap<>();
    private static final String[] TABS = {"Profile","Attributes","Behavior"};

    public CreatureProfileScreen(CreatureProfileMenu menu, Inventory inv, Component title) {
        super(menu, inv, title);
        imageWidth = W;
        imageHeight = H;
    }

    @Override protected void init() {
        super.init();
        scale = Math.min(1.25f,Math.min(width / (W+64f),height / (H+54f)));
        leftPos = topPos = 0;
    }

    private double local(double x,int extent,int panel) { return (x-extent*.5)/scale+panel*.5; }

    @Override public void containerTick() {
        super.containerTick();
        if (!menu.stillValid(minecraft.player) || closing != 0 && Util.getMillis()-closing >= 120) super.onClose();
    }

    @Override public void onClose() {
        if (MountHudConfig.MOTION.get() == 0) super.onClose();
        else if (closing == 0) closing = Util.getMillis();
    }

    @Override public void renderBackground(GuiGraphics g,int x,int y,float dt) {}
    @Override protected void renderBg(GuiGraphics g,float dt,int x,int y) {}
    @Override protected void renderLabels(GuiGraphics g,int x,int y) {}

    @Override public void render(GuiGraphics g,int x,int y,float dt) {
        HydeEntity h = menu.creature;
        if (h == null || h.isRemoved()) return;
        long now = Util.getMillis();
        float weight = MountHudConfig.MOTION.get().floatValue();
        float alpha = 1 - weight * (1 - MountMotion.unit(closing == 0 ? (now-opened)/180f : 1-(now-closing)/120f));
        motion.update(now,weight,true,h.friendship().ordinal(),h.getHealth(),h.getMaxHealth(),
                h.mountStamina(),h.mountMaxStamina(),h.mountExhausted(),-1,-1);
        var a = new ProfileArt(g,font,local(x,width,W),local(y,height,H),alpha);
        g.fill(0,0,width,height,a.tint(0x5505080e));
        g.pose().pushPose();
        g.pose().translate((width-W*scale)/2,(height-H*scale)/2,0);
        g.pose().scale(scale,scale,1);
        tip=null;
        a.panel(0,0,W,H,0xff201d21,0xf4111014);
        a.rule(5,1,W-10,0xff968276);
        a.rule(5,H-2,W-10,0xff685950);
        header(a,h);
        float enter=1-weight*(1-MountMotion.unit((now-changed)/150f));
        var body=new ProfileArt(g,font,a.mx,a.my,alpha*enter);
        if(page==0)profile(body,h,now,weight);
        else {
            g.pose().pushPose();
            g.pose().translate(24,22,0);
            g.pose().scale(.76f,.84f,1);
            var secondary=new ProfileArt(g,font,(a.mx-24)/.76,(a.my-22)/.84,alpha*enter);
            if(page==1) attributes(secondary,h);
            else behavior(secondary,h);
            g.pose().popPose();
        }
        for(int i=0;i<TABS.length;i++){
            int top=53+i*28;
            boolean active=page==i, hover=a.over(0,top,27,28);
            int shade=active?GOLD:hover?INK:MUTED;
            a.panel(0,top,27,28,active?GOLD:hover?MUTED:0xff493e39,active?0xff39291a:0xff1b191b);
            if(active) {
                a.rule(1,top+1,25,0xffffd387);
                a.rule(1,top+26,25,0xffcd8a37);
            }
            float k=(active?1.52f:1.36f)*(active?.9f+.1f*enter:1);
            g.pose().pushPose();
            g.pose().translate(13.5f-4.5f*k,top+14-4.5f*k,0);
            g.pose().scale(k,k,1);
            if(i==0)a.mark(Mark.PAW,0,0,.72f);
            else a.glyph(i==1?1:3,0,0,shade);
            g.pose().popPose();
            if(hover)tip=TABS[i];
        }
        if(page==0)super.render(g,(int)Math.floor(a.mx),(int)Math.floor(a.my),dt);
        g.pose().popPose();
        if(page==0 && hoveredSlot!=null && hoveredSlot.hasItem())renderTooltip(g,x,y);
        else if(tip!=null && menu.getCarried().isEmpty())
            g.renderTooltip(font,Component.literal(tip),x,y);
    }

    private void header(ProfileArt a,HydeEntity h) {
        a.mark(menu.sex().equals("Female")?Mark.FEMALE:Mark.MALE,41,9,1.05f);
        String name=editing!=null?editing+"|":h.hasCustomName()?h.getCustomName().getString():h.getType().getDescription().getString();
        a.text(name,58,8,21,editing==null?INK:GOLD,false,257);
        int pen=64+Math.min(257,font.width(Component.literal(name).withStyle(st->st.withFont(ROMAN)))*21/16);
        editRight=pen+12;
        boolean hover=a.over(56,4,editRight-56,22);
        a.glyph(4,pen,12,hover?GOLD:MUTED);
        if(hover)tip=editing==null?"Rename":"Enter to save · Esc to cancel";
        a.panel(378,5,17,17,0xff685951,0xff171519);
        int color=a.tint(a.over(378,5,17,17)?GOLD:MUTED);
        for(int i=-4;i<=4;i++){
            a.g.fill(386+i,13+i,388+i,15+i,color);
            a.g.fill(386-i,13+i,388-i,15+i,color);
        }
    }

    private void profile(ProfileArt a,HydeEntity h,long now,float weight) {
        a.bevel(30,28,194,141,0xff161519);
        for(int y=-6;y<=6;y++){
            int r=65-y*y;
            a.g.fill(127-r,145+y,127+r,146+y,a.tint(0x89060509));
        }
        float ease=weight==0?1:1-(float)Math.exp(-Math.min(250,now-lastFrame)/65f);
        lastFrame=now;
        zoom+=(targetZoom-zoom)*ease;
        yaw+=(targetYaw-yaw)*ease;
        a.model(h,yaw,zoom*(.96f+.04f*a.opacity));
        a.panel(36,147,18,17,0xff5a4d46,0xe51a181a);
        a.mark(Mark.TURN,39,152,1);
        a.panel(201,147,18,17,0xff5a4d46,0xe51a181a);
        a.mark(Mark.EXPAND,205,151,1);
        if(a.over(36,147,18,17))tip="Reset view";
        if(a.over(201,147,18,17))tip="Toggle zoom · Scroll to adjust";
        a.bevel(30,172,194,98,0xff100f12);
        for(var slot:menu.slots){
            int x=slot.x,y=slot.y;
            boolean hover=a.over(x-1,y-1,18,18);
            if(slot.index<2){
                boolean worn=slot.hasItem();
                if(worn!=equipped[slot.index]){
                    equipped[slot.index]=worn;
                    equipTime[slot.index]=now;
                }
                boolean flash=weight>0 && now-equipTime[slot.index]<200;
                a.panel(x-4,y-4,24,24,hover||flash?INK:worn?GOLD:0xff79685a,flash?0xff483321:0xff151318);
                if(!worn){
                    if(slot.index==CreatureProfileMenu.SADDLE_SLOT)a.mark(Mark.SADDLE,x+1,y+3,1.1f);
                    else {
                        a.g.pose().pushPose();
                        a.g.pose().translate(x+1,y+1,0);
                        a.g.pose().scale(1.5f,1.5f,1);
                        a.glyph(2,0,0,MUTED);
                        a.g.pose().popPose();
                    }
                    if(hover)tip=menu.youthSeconds()>0?"Adults only":slot.index==0?"Hyde armor":"Hyde saddle";
                }
            }else{
                a.g.fill(x-2,y-2,x+19,y+19,a.tint(0xff564d4b));
                a.g.fill(x-1,y-1,x+18,y+18,a.tint(hover?0xff353031:0xff211f22));
                a.g.fill(x-1,y-1,x+18,y,a.tint(0xff121116));
            }
        }
        a.bevel(229,29,165,46,0xff181619);
        a.mark(Mark.HEAD,239,40,1.52f);
        a.g.fill(268,36,269,68,a.tint(0xff69574d));
        a.label(h.getType().getDescription().getString(),277,34,70);
        a.text(title(h.phenotype())+" Phenotype · "+(menu.youthSeconds()>0?"Young":"Adult"),277,47,10,MUTED,true,111);
        a.text(title(h.friendship()),277,60,11,GOLD,true,42);
        for(int i=0;i<5;i++){
            boolean lit=i<=h.friendship().ordinal();
            int x=327+13*i;
            for(int d=-4;d<=4;d++){
                int w=4-Math.abs(d);
                a.g.fill(x-w,64+d,x+w+1,65+d,a.tint(lit?GOLD:0xff8c7a6d));
                if(w>0)a.g.fill(x-w+1,64+d,x+w,65+d,a.tint(lit?(d<0||motion.bond*weight>.5f?0xffffdf96:0xffd19b52):0xff181519));
            }
        }
        if(a.over(275,56,115,17))tip=h.friendship().ordinal()==4?"Bonded":menu.bondProgress();
        a.bevel(229,80,165,82,0xff19171a);
        resource(a,"Health",motion.health,(int)Math.ceil(h.getHealth()),(int)h.getMaxHealth(),91);
        resource(a,"Stamina",motion.stamina,h.mountStamina(),h.mountMaxStamina(),127);
        a.rule(235,171,70,0xff856e5c);
        a.rule(318,171,70,0xff856e5c);
        for(int d=-3;d<=3;d++){
            int w=3-Math.abs(d);
            a.g.fill(311-w,171+d,312-w,172+d,a.tint(MUTED));
            a.g.fill(311+w,171+d,312+w,172+d,a.tint(MUTED));
        }
        a.bevel(229,181,165,84,0xff171618);
        feature(a,190,"Personality",title(menu.temper),Mark.MASK,switch(menu.temper){
            case BOLD -> new String[]{"Spots strangers","from farther away.","Warns briefly."};
            case WARY -> new String[]{"Lets strangers","come closer before","a longer warning."};
            case CALM -> new String[]{"Avoids pack fights","while wandering."};
        });
        a.rule(234,222,155,0xff665752);
        feature(a,231,"Build",title(menu.build),Mark.PAW,switch(menu.build){
            case LIGHTFOOTED -> new String[]{"Faster sprint.","A full jump costs","less stamina."};
            case POWERFUL -> new String[]{"Charges use less","stamina. Slower","at a sprint."};
            case BALANCED -> new String[]{"Moderate sprint","speed and jump","cost."};
        });
    }

    private void feature(ProfileArt a,int y,String category,String name,Mark icon,String[] lines){
        a.mark(icon,237,y+4,1.12f);
        a.text(category,258,y+1,11,INK,false,48);
        a.text(name,258,y+15,11,GOLD,true,49);
        a.g.fill(310,y+1,311,y+24,a.tint(0xff584d48));
        for(int i=0;i<lines.length;i++)a.text(lines[i],317,y+i*10,9.5f,0xffd5c9bc,false,71);
    }

    private void resource(ProfileArt a,String name,MountMotion.Meter m,int value,int max,int y) {
        a.mark(m.life?Mark.HEART:Mark.BOLT,239,y+4,1.25f);
        a.text(name,261,y,12,INK,false,57);
        a.text(""+value,342,y,12,INK,false,20);
        a.text("/ "+max,363,y+1,11,MUTED,true,26);
        a.g.pose().pushPose();
        a.g.pose().translate(261,y+14,0);
        a.g.pose().scale(.96f,.74f,1);
        a.meter(m,0,0);
        a.g.pose().popPose();
    }

    private void attributes(ProfileArt a,HydeEntity h) {
        a.card(12,57,232,155);
        a.card(252,57,236,155);
        a.text("Condition",24,70,15,GOLD,false,195);
        a.text(title(menu.build)+"   ·   Movement",265,70,15,GOLD,false,209);
        stat(a,24,94,"Maximum health",""+(int)h.getMaxHealth());
        stat(a,24,116,"Maximum stamina",""+h.mountMaxStamina());
        stat(a,24,138,"Armor",""+h.getArmorValue());
        stat(a,24,160,"Attack damage",number(h.getAttributeValue(Attributes.ATTACK_DAMAGE)));
        var key = a.over(24,94,204,18) ? Attributes.MAX_HEALTH : a.over(24,138,204,18) ? Attributes.ARMOR
                : a.over(24,160,204,18) ? Attributes.ATTACK_DAMAGE : null;
        var attr = key==null ? null : h.getAttribute(key);
        if (attr==null) a.note("Hover a total to inspect its base value.",24,191,204);
        else {
            double delta = attr.getValue()-attr.getBaseValue();
            a.note("Base "+number(attr.getBaseValue())+"    ·    Modifiers "+(delta>0?"+":"")+number(delta),24,191,204);
        }
        stat(a,265,94,"Sprint speed",number(menu.build.sprintSpeed*20)+" blocks/s");
        stat(a,265,116,"Jump height",number(Jump.MIN_HEIGHT)+" – "+number(Jump.MAX_HEIGHT)+" blocks");
        stat(a,265,138,"Full jump cost",number(menu.build.jumpCost/10d)+" stamina");
        stat(a,265,160,"Climbing",number(HydeLocomotion.CLIMB_SPEED*20)+" blocks/s");
        a.note("Base speeds on ordinary terrain.",265,191,210);
    }

    private static String number(double n) { return String.format(java.util.Locale.ROOT,"%.1f",n).replaceFirst("[.]0$",""); }

    private void stat(ProfileArt a,int x,int y,String label,String value) {
        a.text(label,x,y,12,MUTED,false,111);
        String previous=readings.put(label,value);
        long now=Util.getMillis();
        if(previous!=null && !previous.equals(value)) flashes.put(label,now);
        float t=MountMotion.unit((now-flashes.getOrDefault(label,now-500))/450f);
        int color=net.minecraft.util.FastColor.ARGB32.lerp((1-t)*MountHudConfig.MOTION.get().floatValue(),INK,GOLD);
        a.text(value,x+118,y,13,color,false,89);
    }

    private void behavior(ProfileArt a,HydeEntity h) {
        String[] descriptions={"Travel alongside your companion.","Follow and assist attacks from Loyal onward.",
                "Remain here and defend at close range.","Roam around the current location."};
        for(int i=0;i<4;i++){
            var order=HydeOrderWheel.SECTORS[i];
            int x=12+i%2*242,y=57+i/2*81;
            boolean active=h.activeOrder()==order, available=order.available(h.friendship());
            int color=HydeOrderWheel.accent(order);
            boolean hover=available && a.over(x,y,234,74);
            a.panel(x,y,234,74,active||hover?color:0xff484852,active?0x20202020|(color&0xffffff):0x60101016);
            a.command(i,x+10,y+21,28,active||hover?color:MUTED);
            a.text(title(order),x+48,y+15,15,active||hover?color:INK,false,92);
            if(active)a.note("Active",x+184,y+17,39);
            a.note(available?descriptions[i]:"Requires Friends",x+48,y+43,177);
        }
    }

    private void navigate(int tab) {
        if (!menu.getCarried().isEmpty() || tab==page) return;
        page=tab;
        changed=Util.getMillis();
    }

    @Override public boolean mouseClicked(double x,double y,int button) {
        double u=local(x,width,W),v=local(y,height,H);
        if (closing!=0) return true;
        if(page==0 && !menu.getCarried().isEmpty())return super.mouseClicked(u,v,button);
        if(u>=378&&u<=395&&v>=5&&v<=22){onClose();return true;}
        if(button==0&&u>=56&&u<=editRight&&v>=4&&v<26){
            editing=menu.creature.hasCustomName()?menu.creature.getCustomName().getString():"";
            return true;
        }
        editing=null;
        if(u>=0&&u<27&&v>=53&&v<137){navigate((int)(v-53)/28);return true;}
        if(page==2&&button==0){
            for(int i=0;i<4;i++){
                int left=12+i%2*242,top=57+i/2*81;
                var order=HydeOrderWheel.SECTORS[i];
                double ax=(u-24)/.76,ay=(v-22)/.84;
                if(ax>=left&&ax<left+234&&ay>=top&&ay<top+74&&order.available(menu.creature.friendship()))
                    PacketDistributor.sendToServer(new HydeOrderPayload(menu.creature.getId(),order.ordinal()));
            }
        }
        if(page!=0)return true;
        if(u>=30&&u<224&&v>=28&&v<169&&!(u>=164&&v<=60)){
            if(v>=146&&u<=55){targetZoom=1;targetYaw=39;}
            else if(v>=146&&u>=200)targetZoom=targetZoom>1?1:1.35f;
            else rotating=true;
            return true;
        }
        return super.mouseClicked(u,v,button);
    }

    @Override public boolean mouseReleased(double x,double y,int button) {
        if(rotating){rotating=false;return true;}
        return page!=0||super.mouseReleased(local(x,width,W),local(y,height,H),button);
    }

    @Override public boolean mouseDragged(double x,double y,int button,double dx,double dy) {
        if(rotating)targetYaw+=dx/scale;
        else if(page==0)return super.mouseDragged(local(x,width,W),local(y,height,H),button,dx/scale,dy/scale);
        return true;
    }

    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        double u=local(x,width,W),v=local(y,height,H);
        if(page==0&&u>=30&&u<224&&v>=28&&v<169) targetZoom=Math.clamp(targetZoom+(float)dy*.1f,.65f,1.8f);
        return true;
    }

    @Override public boolean charTyped(char c,int modifiers) {
        if(editing==null)return false;
        if(editing.length()<32 && !Character.isISOControl(c) && c!=167 && Character.getType(c)!=Character.FORMAT) editing+=c;
        return true;
    }

    @Override public boolean keyPressed(int key,int scan,int mods) {
        if(editing==null) {
            if(page==0)return super.keyPressed(key,scan,mods);
            if(key==256||minecraft.options.keyInventory.matches(key,scan))onClose();
            return true;
        }
        if(key==256) editing=null;
        else if(key==259 && !editing.isEmpty()) editing=editing.substring(0,editing.offsetByCodePoints(editing.length(),-1));
        else if(key==257||key==335){
            if(!editing.isBlank()&&editing.length()<=32)
                PacketDistributor.sendToServer(new ProfileRequest(menu.creature.getUUID(),menu.containerId,editing));
            editing=null;
        }
        return true;
    }
}
