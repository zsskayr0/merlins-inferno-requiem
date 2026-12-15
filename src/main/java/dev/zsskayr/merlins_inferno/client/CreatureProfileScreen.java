package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.CreatureStat;
import dev.zsskayr.merlins_inferno.entity.creature.individuality.Trait;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeAttack;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeEffort;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion.Jump;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeTuning;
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
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.protocol.game.ServerboundContainerClosePacket;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.player.Inventory;

public final class CreatureProfileScreen extends AbstractContainerScreen<CreatureProfileMenu> {
    private static final int W = 448, H = 280;
    /** The profile page has no title bar, so its panel starts lower. */
    private static final int PROFILE_TOP = 20;
    private final MountMotion motion = new MountMotion();
    private final long opened = Util.getMillis();
    private long changed, closing;
    private static final float DEFAULT_YAW = 40;
    private float scale, yaw = DEFAULT_YAW, zoom = 1, targetYaw=DEFAULT_YAW, targetZoom=1;
    /** Degrees; zero is level with the creature, negative looks down on it. */
    private float pitch, targetPitch;
    private String tip;
    /** A trait's bonuses and penalties; wins over {@link #tip}. */
    private java.util.List<Component> tipLines;
    /** Where the clickable name sits: the identity block on the profile page, the top left on the others. */
    private int editLeft, editTop, editRight;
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
        // 1 keeps items the size of the player's GUI scale; only a window too small for the panel shrinks it.
        scale = Math.min(1f,Math.min(width / (W+64f),height / (H+54f)));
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
        tipLines=null;
        a.frame(15,W-15,page==0?PROFILE_TOP:0,H);
        header(a,h);
        float enter=1-weight*(1-MountMotion.unit((now-changed)/150f));
        var body=new ProfileArt(g,font,a.mx,a.my,alpha*enter);
        if(page==0)profile(body,h,now,weight);
        else {
            g.pose().pushPose();
            g.pose().translate(24,22,0);
            g.pose().scale(.84f,.84f,1);
            var secondary=new ProfileArt(g,font,(a.mx-24)/.84,(a.my-22)/.84,alpha*enter);
            if(page==1) attributes(secondary,h);
            else behavior(secondary,h);
            g.pose().popPose();
        }
        for(int i=0;i<TABS.length;i++){
            int top=48+i*35;
            boolean active=page==i, hover=a.over(-18,top,33,30);
            int shade=active?GOLD:hover?INK:MUTED;
            int length=active?34+Math.round(4*enter):hover?35:32;
            a.bookmark(top,length,active,hover);
            a.icon(switch(i) {
                case 0 -> Mark.PROFILE;
                case 1 -> Mark.ATTRIBUTES;
                default -> Mark.BEHAVIOR;
            },18-length/2,top+15,active?18:16,shade);
            if(hover)tip=TABS[i];
        }
        if(page==0)super.render(g,(int)Math.floor(a.mx),(int)Math.floor(a.my),dt);
        g.pose().popPose();
        if(page==0 && hoveredSlot!=null && hoveredSlot.hasItem())renderTooltip(g,x,y);
        else if(tipLines!=null && menu.getCarried().isEmpty())
            g.renderComponentTooltip(font,tipLines,x,y);
        else if(tip!=null && menu.getCarried().isEmpty())
            g.renderTooltip(font,Component.literal(tip),x,y);
    }

    private void header(ProfileArt a,HydeEntity h) {
        if(page!=0)name(a,h,47,11,21,257);
        int y=buttonsTop();
        a.panel(391,y,17,17,0xff685951,0xff171519);
        a.icon(Mark.INVENTORY,400,y+9,13,a.over(391,y,17,17)?GOLD:MUTED);
        if(a.over(391,y,17,17))tip="Inventory";
        a.panel(411,y,17,17,0xff685951,0xff171519);
        a.icon(Mark.CLOSE,420,y+9,13,a.over(411,y,17,17)?GOLD:MUTED);
    }

    /** Beside the identity block on the profile page, in the title bar on the others. */
    private int buttonsTop() { return page==0?1:7; }

    /** Sex mark, name and pencil; returns where the pencil ends. */
    private int name(ProfileArt a,HydeEntity h,int x,int y,int size,int room) {
        boolean female=menu.sex().equals("Female");
        a.icon(female?Mark.FEMALE:Mark.MALE,x,y+size/4,size*3/4,female?0xffd96373:0xff83b9dc);
        String name=editing!=null?editing+"|":h.hasCustomName()?h.getCustomName().getString():h.getType().getDescription().getString();
        int left=x+size/2+1;
        a.text(name,left,y,size,editing==null?INK:GOLD,false,room);
        int pen=left+6+Math.min(room,font.width(Component.literal(name).withStyle(st->st.withFont(ROMAN)))*size/16);
        editLeft=x-size/2;
        editTop=y-7*size/21;
        editRight=pen+size/2+1;
        boolean hover=a.over(editLeft,editTop,editRight-editLeft,size+1);
        a.icon(Mark.EDIT,pen,y+size/4,size*3/5,hover?GOLD:MUTED);
        if(hover)tip=editing==null?"Rename":"Enter to save · Esc to cancel";
        return editRight;
    }

    private void profile(ProfileArt a,HydeEntity h,long now,float weight) {
        boolean basalt=h.phenotype()==dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype.BASALT;
        a.bevel(26,28,202,141,basalt?0xff32323a:0xff1d1c21);
        if(basalt){
            for(int i=0;i<9;i++){
                int inset=5+i*5;
                a.g.fill(26+inset,28+inset,228-inset,156-i*2,a.tint(0x08787988));
            }
        }
        for(int y=0;y<44;y++)a.g.fill(29,122+y,225,123+y,a.tint(((44-Math.abs(20-y)*2)<<24)|0x635047));
        float ease=weight==0?1:1-(float)Math.exp(-Math.min(250,now-lastFrame)/65f);
        lastFrame=now;
        zoom+=(targetZoom-zoom)*ease;
        yaw+=(targetYaw-yaw)*ease;
        pitch+=(targetPitch-pitch)*ease;
        a.model(h,yaw,pitch,zoom*(.96f+.04f*a.opacity),basalt);
        a.panel(36,147,18,17,0xff5a4d46,0xe51a181a);
        a.icon(Mark.TURN,45,155,14,a.over(36,147,18,17)?GOLD:MUTED);
        a.panel(201,147,18,17,0xff5a4d46,0xe51a181a);
        a.icon(Mark.EXPAND,210,155,14,a.over(201,147,18,17)?GOLD:MUTED);
        if(a.over(36,147,18,17))tip="Reset view";
        if(a.over(201,147,18,17))tip="Toggle zoom · Scroll to adjust";
        a.bevel(26,173,202,98,0xff100f12);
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
                    a.icon(slot.index==CreatureProfileMenu.SADDLE_SLOT?Mark.SADDLE:Mark.ARMOR,
                            x+8,y+8,16,hover?INK:MUTED);
                    if(hover)tip=slot.index==0?(menu.armorYouthSeconds()>0?"From Young Adult":"Hyde armor")
                            :menu.youthSeconds()>0?"From Teen":"Hyde saddle";
                }
            }else{
                a.g.fill(x-2,y-2,x+19,y+19,a.tint(0xff564d4b));
                a.g.fill(x-1,y-1,x+18,y+18,a.tint(hover?0xff353031:0xff211f22));
                a.g.fill(x-1,y-1,x+18,y,a.tint(0xff121116));
            }
        }
        a.icon(Mark.HEAD,261,52,26,MUTED);
        a.g.fill(285,36,286,68,a.tint(0xff69574d));
        name(a,h,302,39,15,70);
        a.text(title(h.phenotype())+" "+h.getType().getDescription().getString()+" · "+net.minecraft.network.chat.Component.translatable(h.ageStage().translationKey())
                .getString(),298,56,10,MUTED,true,136);
        if(a.over(298,55,130,11)){
            int days=(int)Math.floor(h.ageDays()), grown=(int)Math.floor(h.growthProgress()*100);
            tip=days+(days==1?" day old":" days old")+" · "+(grown>=100?"fully grown":grown+"% grown");
        }
        resource(a,"Health",motion.health,(int)Math.ceil(h.getHealth()),(int)h.getMaxHealth(),83);
        resource(a,"Stamina",motion.stamina,h.mountStamina(),h.mountMaxStamina(),111);
        hunger(a,h.hungerShown(),139);
        a.rule(245,174,85,0xff856e5c);
        a.rule(344,174,85,0xff856e5c);
        for(int d=-3;d<=3;d++){
            int w=3-Math.abs(d);
            a.g.fill(337-w,174+d,338-w,175+d,a.tint(MUTED));
            a.g.fill(337+w,174+d,338+w,175+d,a.tint(MUTED));
        }
        a.icon(Mark.MASK,254,198,19,MUTED);
        a.text(Component.translatable(h.personality().translationKey()).getString(),270,194,14,GOLD,true,58);
        a.g.fill(332,187,333,212,a.tint(0xff584d48));
        bond(a,h);
        a.rule(244,220,186,0xff665752);
        traits(a,h);
    }

    private void bond(ProfileArt a,HydeEntity h){
        for(int i=0;i<5;i++){
            boolean lit=i<=h.friendship().ordinal();
            int x=355+14*i;
            for(int d=-4;d<=4;d++){
                int w=4-Math.abs(d);
                a.g.fill(x-w,193+d,x+w+1,194+d,a.tint(lit?GOLD:0xff8c7a6d));
                if(w>0)a.g.fill(x-w+1,193+d,x+w,194+d,a.tint(lit?(d<0||motion.bond*MountHudConfig.MOTION.get()>.5?0xffffdf96:0xffd19b52):0xff181519));
            }
        }
        centered(a,title(h.friendship()),383,202,11,GOLD,ITALIC,90);
        if(a.over(338,186,96,28))tip=h.friendship().ordinal()==4?"Bonded":menu.bondProgress();
    }

    /** Each trait's name above its mark, side by side; hovering one lists what it changes. */
    private void traits(ProfileArt a,HydeEntity h){
        var list=h.individuality().traits();
        if(list.isEmpty())return;
        int slot=186/list.size();
        for(int i=0;i<list.size();i++){
            Trait t=list.get(i);
            int center=244+slot*i+slot/2;
            boolean hover=a.over(244+slot*i,226,slot,40);
            int color=hover?INK:t.negative()?0xffd98a7a:GOLD;
            centered(a,Component.translatable(t.translationKey()).getString(),center,229,11,color,ROMAN,slot-4);
            a.trait(t.id(),center,253,19,color);
            if(hover)tipLines=traitStats(t);
        }
    }

    private void centered(ProfileArt a,String text,int center,int y,int size,int color,
                          net.minecraft.resources.ResourceLocation face,int room){
        int wide=Math.min(room,font.width(Component.literal(text).withStyle(st->st.withFont(face)))*size/16);
        a.text(text,center-wide/2,y,size,color,face==ITALIC,wide+1);
    }

    private static java.util.List<Component> traitStats(Trait t){
        var lines=new java.util.ArrayList<Component>();
        t.effects().forEach((stat,amount)->{
            String value=stat.flat?signed(amount):signed(amount*100)+"%";
            lines.add(Component.literal(value+" ").append(Component.translatable("stat.merlins_inferno."+stat.id()))
                    .withStyle(st->st.withColor(stat.favourable(amount)?0x9fcf8a:0xd98a7a)));
        });
        return lines;
    }

    private static String signed(double n){ return (n>0?"+":n<0?"\u2212":"")+number(Math.abs(n)); }


    private void resource(ProfileArt a,String name,MountMotion.Meter m,int value,int max,int y) {
        heading(a,m.life?Mark.HEART:Mark.BOLT,m.life?0xffed8776:0xfff2bc61,name,value,max,y);
        a.g.pose().pushPose();
        a.g.pose().translate(276,y+13,0);
        a.g.pose().scale(1.16f,.74f,1);
        a.meter(m,0,0);
        a.g.pose().popPose();
    }

    private void hunger(ProfileArt a,int value,int y) {
        heading(a,Mark.HUNGER,0xffb88462,"Hunger",value,100,y);
        a.g.pose().pushPose();
        a.g.pose().translate(276,y+13,0);
        a.g.pose().scale(1.16f,.74f,1);
        a.gauge(value/100f,0,0);
        a.g.pose().popPose();
    }

    private static void heading(ProfileArt a,Mark mark,int color,String name,int value,int max,int y) {
        a.icon(mark,259,y+11,18,color);
        a.text(name,276,y+3,12,INK,false,57);
        a.text(""+value,373,y+3,12,INK,false,20);
        a.text("/ "+max,397,y+4,11,MUTED,true,26);
    }

    /**
     * One reading: the species' base, what the traits make of it, and the value in play. Anything between the traits'
     * value and the final one (armor, age, the bond, effects) is shown as "other", so every modifier has a source.
     */
    private record Reading(String label,CreatureStat stat,double base,double traited,double total,
                           java.util.function.DoubleFunction<String> format){}

    private static Reading reading(String label,CreatureStat stat,HydeTuning tuning,double base,double total,
                                   java.util.function.DoubleFunction<String> format){
        return new Reading(label,stat,base,stat==null?base:tuning.sheet().apply(stat,base),total,format);
    }

    private void attributes(ProfileArt a,HydeEntity h) {
        var t=h.tuning();
        a.card(12,57,232,155);
        a.card(252,57,236,155);
        a.text("Condition",24,64,15,GOLD,false,195);
        a.text("Movement",265,64,15,GOLD,false,209);
        var health=h.getAttribute(Attributes.MAX_HEALTH);
        var toughness=h.getAttribute(Attributes.ARMOR_TOUGHNESS);
        var knockback=h.getAttribute(Attributes.KNOCKBACK_RESISTANCE);
        var bite=h.getAttribute(Attributes.ATTACK_DAMAGE);
        double charge=HydeAttack.MAX_DAMAGE*t.strength()*(h.friendship().ordinal()==4?1.5:1);
        double rest=10*20/10d; // tenths a tick at rest, in stamina a second
        Reading[] left={
                reading("Maximum health",CreatureStat.MAX_HEALTH,t,health.getBaseValue(),h.getMaxHealth(),CreatureProfileScreen::number),
                reading("Healing",CreatureStat.HEALING,t,100,100*t.healing(),n->number(n)+"%"),
                reading("Armor",null,t,h.getAttribute(Attributes.ARMOR).getBaseValue(),h.getArmorValue(),CreatureProfileScreen::number),
                reading("Toughness",CreatureStat.ARMOR_TOUGHNESS,t,toughness.getBaseValue(),toughness.getValue(),CreatureProfileScreen::number),
                reading("Knockback resistance",CreatureStat.KNOCKBACK_RESISTANCE,t,100*knockback.getBaseValue(),100*knockback.getValue(),n->number(n)+"%"),
                reading("Bite damage",CreatureStat.ATTACK_DAMAGE,t,bite.getBaseValue(),bite.getValue(),CreatureProfileScreen::number),
                reading("Charge damage",CreatureStat.ATTACK_DAMAGE,t,HydeAttack.MAX_DAMAGE,charge,n->"up to "+number(n)),
                reading("Maximum stamina",CreatureStat.MAX_STAMINA,t,HydeEffort.CAPACITY/10d,h.mountMaxStamina(),CreatureProfileScreen::number),
                reading("Recovery at rest",CreatureStat.STAMINA_RECOVERY,t,rest,rest*t.recovery(),n->number(n)+"/s")};
        double sprintCost=2*20/10d, climbCost=HydeEffort.CLIMB*20/10d, burn=HydeEffort.CHARGE_BURN*20/10d;
        Reading[] right={
                reading("Sprint speed",CreatureStat.SPRINT_SPEED,t,HydeTuning.BASE_SPRINT*20,t.sprintSpeed()*20,n->number(n)+" blocks/s"),
                reading("Acceleration",CreatureStat.ACCELERATION,t,100,100*t.handling().acceleration(),n->number(n)+"%"),
                reading("Turning",CreatureStat.TURN_CONTROL,t,100,100*t.handling().turn(),n->number(n)+"%"),
                reading("Momentum",CreatureStat.MOMENTUM_RETENTION,t,100,100*t.handling().retention(),n->number(n)+"%"),
                reading("Grip on poor ground",CreatureStat.GRIP,t,100,100*t.multiplier(CreatureStat.GRIP),n->number(n)+"%"),
                reading("Jump height",CreatureStat.JUMP_POWER,t,Jump.MAX_HEIGHT,Jump.MAX_HEIGHT*t.jumpPower(),
                        n->number(n*Jump.MIN_HEIGHT/Jump.MAX_HEIGHT)+" \u2013 "+number(n)+" blocks"),
                reading("Sprint and jumps",CreatureStat.LOCOMOTION_COST,t,sprintCost,sprintCost*t.locomotion(),n->number(n)+" stamina/s"),
                reading("Climbing",CreatureStat.CLIMB_COST,t,climbCost,climbCost*t.climb(),n->number(n)+" stamina/s"),
                reading("Charge",CreatureStat.CHARGE_COST,t,HydeTuning.BASE_CHARGE_COST/10d,t.chargeCost()/10d,
                        n->number(n)+" + "+number(n/(HydeTuning.BASE_CHARGE_COST/10d)*burn)+"/s")};
        Reading hovered=null;
        int column=24;
        for(int i=0;i<left.length;i++) if(stat(a,24,82+i*13,h,left[i]))hovered=left[i];
        for(int i=0;i<right.length;i++) if(stat(a,265,82+i*13,h,right[i])){hovered=right[i];column=265;}
        if(hovered==null){
            a.note("Hover a reading to see where it comes from.",24,199,204);
            a.note("On ordinary ground, without roads.",265,199,210);
        }else a.note(breakdown(h,hovered),column,199,column==24?204:210);
    }

    /** Base, each trait, anything else, and the result: the order they are applied in. */
    private static String breakdown(HydeEntity h,Reading r){
        var parts=new java.util.ArrayList<String>();
        parts.add("Base "+r.format.apply(r.base));
        if(r.stat!=null) for(var c:h.tuning().sheet().contributions(r.stat))
            parts.add(Component.translatable(c.trait().translationKey()).getString()+" "
                    +(r.stat.flat?signed(c.amount()):signed(c.amount()*100)+"%"));
        double other=r.total-r.traited;
        if(Math.abs(other)>.05) parts.add("Other "+signed(other));
        parts.add("Final "+r.format.apply(r.total));
        return String.join("  \u00b7  ",parts);
    }

    private static String number(double n) { return String.format(java.util.Locale.ROOT,"%.1f",n).replaceFirst("[.]0$",""); }

    /** Gold where the traits help, rust where they hinder. Returns whether the reading is under the cursor. */
    private boolean stat(ProfileArt a,int x,int y,HydeEntity h,Reading r) {
        boolean hover=a.over(x,y-1,204,13);
        a.text(r.label,x,y,11,hover?INK:MUTED,false,111);
        String value=r.format.apply(r.total);
        String previous=readings.put(r.label,value);
        long now=Util.getMillis();
        if(previous!=null && !previous.equals(value)) flashes.put(r.label,now);
        float t=MountMotion.unit((now-flashes.getOrDefault(r.label,now-500))/450f);
        int rest=INK;
        if(r.stat!=null && h.tuning().sheet().modifies(r.stat))
            rest=r.stat.favourable(r.traited-r.base)?GOLD:0xffd98a7a;
        int color=net.minecraft.util.FastColor.ARGB32.lerp((1-t)*MountHudConfig.MOTION.get().floatValue(),rest,GOLD);
        a.text(value,x+118,y,12,color,false,89);
        return hover;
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
        boolean locked=!h.isOwnedBy(minecraft.player), on=h.huntingAllowed();
        boolean hover=!locked && a.over(HUNT_X,HUNT_Y,HUNT_W,HUNT_H);
        a.panel(HUNT_X,HUNT_Y,HUNT_W,HUNT_H,hover?0xffaf9680:0xff484852,0x60101016);
        a.text("Allow Hunting",HUNT_X+16,HUNT_Y+9,15,locked?MUTED:INK,false,200);
        a.note("Allows this creature to hunt nearby prey when hungry.",HUNT_X+16,HUNT_Y+29,380);
        a.toggle(HUNT_X+HUNT_W-46,HUNT_Y+16,on,hover,locked);
    }

    private static final int HUNT_X=12,HUNT_Y=222,HUNT_W=476,HUNT_H=46;

    /** Swaps screens directly, so the cursor stays where it is. */
    private void openInventory() {
        var player=minecraft.player;
        player.connection.send(new ServerboundContainerClosePacket(menu.containerId));
        player.containerMenu=player.inventoryMenu;
        minecraft.setScreen(new InventoryScreen(player));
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
        if(u>=411&&u<=428&&v>=buttonsTop()&&v<=buttonsTop()+17){onClose();return true;}
        if(button==0&&u>=391&&u<=408&&v>=buttonsTop()&&v<=buttonsTop()+17){openInventory();return true;}
        if(button==0&&u>=editLeft&&u<=editRight&&v>=editTop&&v<editTop+(page==0?16:22)){
            editing=menu.creature.hasCustomName()?menu.creature.getCustomName().getString():"";
            return true;
        }
        editing=null;
        if(u>=-22&&u<16&&v>=48&&v<153){
            int tab=(int)(v-48)/35;
            if(v<78+tab*35 && (tab==page||u>=-16))navigate(tab);
            return true;
        }
        if(page==2&&button==0){
            for(int i=0;i<4;i++){
                int left=12+i%2*242,top=57+i/2*81;
                var order=HydeOrderWheel.SECTORS[i];
                double ax=(u-24)/.84,ay=(v-22)/.84;
                if(ax>=left&&ax<left+234&&ay>=top&&ay<top+74&&order.available(menu.creature.friendship()))
                    PacketDistributor.sendToServer(new HydeOrderPayload(menu.creature.getId(),order.ordinal()));
            }
            double ax=(u-24)/.84,ay=(v-22)/.84;
            if(ax>=HUNT_X&&ax<HUNT_X+HUNT_W&&ay>=HUNT_Y&&ay<HUNT_Y+HUNT_H&&menu.creature.isOwnedBy(minecraft.player))
                PacketDistributor.sendToServer(new dev.zsskayr.merlins_inferno.network.HydeHuntingPayload(
                        menu.creature.getId(),!menu.creature.huntingAllowed()));
        }
        if(page!=0)return true;
        if(u>=26&&u<228&&v>=28&&v<169&&!(u>=164&&v<=60)){
            if(v>=146&&u<=55){
                targetZoom=1;
                targetPitch=0;
                targetYaw=DEFAULT_YAW+360*Math.round((yaw-DEFAULT_YAW)/360); // the short way back
            }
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
        if(rotating){
            targetYaw+=dx/scale;
            targetPitch=Math.clamp(targetPitch-(float)(dy/scale),-90f,90f);
        }
        else if(page==0)return super.mouseDragged(local(x,width,W),local(y,height,H),button,dx/scale,dy/scale);
        return true;
    }

    @Override public boolean mouseScrolled(double x,double y,double dx,double dy) {
        double u=local(x,width,W),v=local(y,height,H);
        if(page==0&&u>=26&&u<228&&v>=28&&v<169) targetZoom=Math.clamp(targetZoom*(1+(float)dy*.12f),.5f,3f);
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
