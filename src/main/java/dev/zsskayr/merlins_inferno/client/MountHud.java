package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.inspection.InspectionRig;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.client.wyvern.WyvernCloth;
import dev.zsskayr.merlins_inferno.entity.creature.Pigment;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.CallKind;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.entity.creature.MountVitals;
import dev.zsskayr.merlins_inferno.mixin.ChatLinesAccessor;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.ChatFormatting;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.ChatVisiblity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RenderGuiLayerEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * A page of the Grimmorium's paper for the creature ridden: a banner in its coat's colour with its symbol on it, its
 * health and breath, a slip under it with a wyvern's speed in flight, and a ribbon for each action under way, sliding out of the page's side, the newest at the top.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class MountHud {
    private record Beast(Function<LivingEntity, String> coat, ResourceLocation symbol) {}
    /** The charge is each beast's own, so its icon and its name are too. */
    private record Charge(ResourceLocation icon, String label) {}

    private static final Map<EntityType<?>, Beast> BEASTS = new HashMap<>();
    private static final Map<EntityType<?>, Charge> CHARGES = new HashMap<>(), FIRES = new HashMap<>();
    private static final Map<String, ResourceLocation> BANNERS = new HashMap<>(), RIBBONS = new HashMap<>();
    static final ResourceLocation HEALTH = tex("compass/health"), SOCKET = tex("compass/socket"), DISMOUNT_ICON = tex("symbol/dismount"), HOME_ICON = tex("symbol/home");
    private static final ResourceLocation STAMINA = tex("compass/stamina"),
            JUMP_ICON = tex("ribbon/jump"),
            REINS_ICON = tex("symbol/reins"), PIN_ICON = tex("symbol/pin");

    static final int PAGE_W = PaperPiece.MOUNT.width, PAGE_H = PaperPiece.MOUNT.height, BANNER_W = 55, BANNER_H = 95;
    /** Ribbons are {@value #RIBBON_W} long, the first {@value #RIBBON_UNDER} always hidden under the page. */
    static final int RIBBON_X = 224, RIBBON_Y = 7, RIBBON_STEP = 22, RIBBON_W = 98, RIBBON_H = 21, RIBBON_UNDER = 6;
    private static final int FILL_X = 83, FILL_W = 80, FILL_H = 4;
    private static final int TEXT = 0xD6D6D6, INK = PaperArt.INK & 0xffffff, MUTED = PaperArt.MUTED & 0xffffff,
            RED = PaperArt.RED & 0xffffff, GREEN = PaperArt.GREEN & 0xffffff, CREAM = 0xecddc0, GOLD = 0xffdb8c;
    static final ResourceLocation ROMAN = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fell_rm");
    static final ResourceLocation ITALIC = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fell_it");
    private static WeakReference<LivingEntity> shown = new WeakReference<>(null);
    private static MountMotion motion = new MountMotion();

    private MountHud() {}

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/mount_hud/" + name + ".png");
    }

    /** A coat's cloth. A wyvern's, whose coat tells every part's colour, is dyed as it is needed. */
    private static ResourceLocation banner(String coat) {
        if (CallKind.of(coat) == CallKind.COURSER) return WyvernCloth.courser("banner", coat);
        var wyvern = wyvern(coat);
        if (wyvern == null && WyvernCloth.pigment(coat) != Pigment.OWN) return WyvernCloth.pigmented("banner", WyvernCloth.pigment(coat), false);
        return wyvern != null ? WyvernCloth.banner(wyvern) : BANNERS.computeIfAbsent(coat, key -> tex("banner/" + key));
    }
    private static ResourceLocation ribbon(String coat) {
        if (CallKind.of(coat) == CallKind.COURSER) return WyvernCloth.courser("ribbon", coat);
        var wyvern = wyvern(coat);
        if (wyvern == null && WyvernCloth.pigment(coat) != Pigment.OWN) return WyvernCloth.pigmented("ribbon", WyvernCloth.pigment(coat), false);
        return wyvern != null ? WyvernCloth.ribbon(wyvern) : RIBBONS.computeIfAbsent(coat, key -> tex("ribbon/" + key));
    }
    /** White times {@code rgb}, for what is drawn next. */
    static void tinted(int rgb, float light, float alpha) {
        RenderSystem.setShaderColor((rgb >> 16 & 255) / 255f * light, (rgb >> 8 & 255) / 255f * light, (rgb & 255) / 255f * light, alpha);
    }
    /** Gold is lost on a white ribbon: there what is ready is told in a darker one. */
    private static int gold(String coat) { return WyvernCloth.words(coat, GOLD) == GOLD ? GOLD : 0x96600f; }
    private static WyvernCoat wyvern(String coat) { return coat.indexOf('.') < 0 ? null : WyvernCoat.read(coat.substring(coat.indexOf('/') + 1)); }

    /**
     * Register after entity registration. {@code beast} names the symbol, {@code coat} each variant's cloth:
     * textures {@code symbol/<beast>}, {@code banner/<beast>/<coat>} and {@code ribbon/<beast>/<coat>}, but for the wyverns'.
     */
    public static <T extends LivingEntity & MountVitals> void register(EntityType<T> type, Class<T> entityClass,
                                                                 String beast, Function<T, String> coat) {
        BEASTS.put(type, new Beast(entity -> beast + "/" + coat.apply(entityClass.cast(entity)), tex("symbol/" + beast)));
    }

    /** Its icon is {@code symbol/charge/<beast>}; {@code word} is the end of the ribbon's language key. */
    public static void registerCharge(EntityType<?> type, String beast, String word) {
        CHARGES.put(type, new Charge(tex("symbol/charge/" + beast), word));
    }

    /** For a beast that breathes fire. Its icon is {@code symbol/fire/<beast>}. */
    public static void registerFire(EntityType<?> type, String beast) {
        FIRES.put(type, new Charge(tex("symbol/fire/" + beast), "fire"));
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        register(ModEntityTypes.HYDE.get(), HydeEntity.class, "hyde", CoatFace::of);
        registerCharge(ModEntityTypes.HYDE.get(), "hyde", "charge");
        InspectionRig.register(ModEntityTypes.HYDE.get(), HydeEntity.class,
                hyde -> new InspectionRig(1.7, 1.3, .6, 1.9, 1.15, 1.5));
        register(ModEntityTypes.KRANDAL.get(), dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity.class,
                "krandal", CoatFace::of);
        registerCharge(ModEntityTypes.KRANDAL.get(), "krandal", "roll");
        InspectionRig.register(ModEntityTypes.KRANDAL.get(), dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity.class,
                krandal -> new InspectionRig(5.8, 8.8, 1.5, 2.4, 4.6, 1.3));
        register(ModEntityTypes.COURSER.get(), dev.zsskayr.merlins_inferno.entity.courser.CourserEntity.class, "courser", CoatFace::of);
        registerCharge(ModEntityTypes.COURSER.get(), "courser", "leap");
        InspectionRig.register(ModEntityTypes.COURSER.get(), dev.zsskayr.merlins_inferno.entity.courser.CourserEntity.class, courser -> new InspectionRig(2.6, 2.7, .9, 2.7, 2.2, 1.7));
        InspectionRig.register(net.minecraft.world.entity.EntityType.PLAYER, net.minecraft.world.entity.player.Player.class,
                player -> new InspectionRig(.5, .5, .75, 2.3, .2, 1.6)); // with horns and shoulders
        InspectionRig.register(ModEntityTypes.DRUID.get(), dev.zsskayr.merlins_inferno.entity.DruidEntity.class,
                druid -> new InspectionRig(.6, .6, .7, 2.75, .3, 1.75));
        InspectionRig.register(ModEntityTypes.SACRED_PRIEST.get(), dev.zsskayr.merlins_inferno.entity.SacredPriestEntity.class,
                priest -> new InspectionRig(.6, .6, .6, 2.05, .3, 1.7));
        wyvern(ModEntityTypes.SOLSTICE_WYVERN.get(), "solstice", "fire");
        wyvern(ModEntityTypes.TEMPEST_WYVERN.get(), "tempest", "gust");
        wyvern(ModEntityTypes.BOREAL_WYVERN.get(), "boreal", "frost");
        wyvern(ModEntityTypes.VERDANT_WYVERN.get(), "verdant", "spring");
        event.registerAbove(VanillaGuiLayers.HOTBAR, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "mount_hud"), MountHud::render);
    }
    private static void wyvern(EntityType<dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity> type, String beast, String breath) {
        register(type, dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity.class, beast, wyvern -> wyvern.coat().id());
        registerCharge(type, beast, type == ModEntityTypes.VERDANT_WYVERN.get() ? "unseen" : type == ModEntityTypes.BOREAL_WYVERN.get() ? "ice_wall" : "charge");
        FIRES.put(type, new Charge(tex("symbol/fire/" + beast), breath));
        InspectionRig.register(type, dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity.class,
                wyvern -> wyvern.kind() == dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies.BOREAL ? new InspectionRig(5.6, 8.9, wyvern.flying() ? 7.8 : 2.9, 5.7, 4.4, 3.7)
                        : wyvern.kind() == dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies.VERDANT ? new InspectionRig(4.1, 6.2, wyvern.flying() ? 5.6 : 2.2, 3.7, 3.4, 2.9)
                        : new InspectionRig(4.1, 5, wyvern.flying() ? 6 : 2.4, 3.7, 3.4, 2.9));
    }

    /** The HUD shows this mount's health, so the vanilla hearts would only repeat it. */
    @SubscribeEvent
    static void hideVanillaHearts(RenderGuiLayerEvent.Pre event) {
        if (event.getName().equals(VanillaGuiLayers.VEHICLE_HEALTH) && MountHudConfig.ENABLED.get()) {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player != null && mc.player.getVehicle() instanceof MountVitals) event.setCanceled(true);
        }
    }

    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        shown = new WeakReference<>(null);
        motion = new MountMotion();
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LivingEntity ridden = mc.player != null && mc.player.getVehicle() instanceof LivingEntity living
                && living instanceof MountVitals ? living : null;
        LivingEntity mount = shown.get();
        if (ridden != null && mount != ridden) {
            mount = ridden;
            shown = new WeakReference<>(mount);
            motion = new MountMotion();
        }
        if (mount == null) return;
        if (mc.player == null || !MountHudConfig.ENABLED.get() || mount.level() != mc.level
                || (ridden == null && mc.player.isPassenger())) {
            shown.clear();
            return;
        }
        MountVitals v = (MountVitals) mount;
        float exit = mount instanceof dev.zsskayr.merlins_inferno.entity.creature.CreatureMount h ? HydeControls.dismountProgress(h) : -1;
        SpeedGauge.read(motion.gauge, mount);
        motion.veil(Util.getMillis(), dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity.unseen(mount), MountHudConfig.MOTION.get().floatValue());
        motion.again = v.mountRestedProgress();
        motion.update(Util.getMillis(), MountHudConfig.MOTION.get().floatValue(), ridden != null,
                v.friendship().ordinal(), mount.getHealth(), mount.getMaxHealth(), v.mountStamina(),
                v.mountMaxStamina(), v.mountExhausted(), v.mountJumpProgress(), v.mountChargeProgress(), v.mountFireProgress(),
                dev.zsskayr.merlins_inferno.client.wyvern.WyvernTrip.progress(mount),
                Math.max(HydeControls.letting(mount), dev.zsskayr.merlins_inferno.client.wyvern.WyvernControls.letting(mount)), exit);
        if (ridden == null && !motion.visible()) shown.clear();
        if (motion.visible() && !mc.options.hideGui)
            draw(graphics, mc, mount, MountHudConfig.OPACITY.get().floatValue());
    }

    private static void draw(GuiGraphics g, Minecraft mc, LivingEntity mount, float alpha) {
        MountVitals vitals = (MountVitals) mount;
        double guiScale = mc.getWindow().getGuiScale();
        int width = mc.getWindow().getWidth(), height = mc.getWindow().getHeight();
        var layout = MountHudLayout.place(width, height, guiScale, MountHudConfig.SCALE.get(),
                MountHudConfig.OFFSET_X.get(), MountHudConfig.OFFSET_Y.get(), inset(mc));
        float scale = (float) (layout.pixels() / guiScale);
        float maxHealth = Math.max(1, mount.getMaxHealth());
        int maxStamina = Math.max(1, vitals.mountMaxStamina());

        g.pose().pushPose();
        int top = topClearOfChat(mc, layout, guiScale);
        g.pose().translate(layout.left() / guiScale, top / guiScale, 0);
        g.pose().scale(scale, scale, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            var beast = BEASTS.get(mount.getType());
            String coat = beast == null ? null : beast.coat().apply(mount);
            if (coat != null && motion.ready()) {
                // Under the page, whose edge they come out from; one that is leaving, under those taking its place.
                var window = new Window(layout.left(), top, layout.pixels(), height);
                for (boolean called : new boolean[]{false, true})
                    for (var action : motion.ribbons)
                        if (action.called() == called && action == motion.trip) journey(g, mc.font, window, action, coat, alpha);
                        else if (action.called() == called) ribbon(g, mc.font, window, action, coat,
                                (action == motion.fire ? FIRES : CHARGES).get(mount.getType()), alpha);
            }
            if (coat != null && motion.gauge.out > 0) {
                // As the ribbons, hidden until it is past the page's edge.
                new Window(layout.left(), top, layout.pixels(), height).clip(SpeedGauge.X, 4 + PAGE_H - 1, PaperPiece.MOUNT_SLIP.width + 2, 30, 0);
                try {
                    SpeedGauge.draw(g, mc.font, motion.gauge, layout.pixels(), alpha);
                } finally {
                    RenderSystem.disableScissor();
                }
                RenderSystem.enableBlend();
            }
            float in = motion.slide(), sheet = alpha * MountMotion.unit(in * 3);
            float away = -(1 - PaperMotion.out(in)) * Math.min(layout.left() / (float) layout.pixels() + PAGE_W + 12, 2 * PAGE_W);
            // As the Grimmorium's: they arrive askew, the one beneath the other way, and are squared up as by a hand.
            float askew = 1 - PaperMotion.out(motion.settle());
            var back = PaperPiece.MOUNT_BACK;
            g.pose().pushPose();
            tilt(g, away - 9 * askew, 2 * askew, -3.2f * askew);
            if (back.present()) shadow(g, back.texture, 6, 9, back.width, back.height, .27f * sheet);
            back.draw(g, 4, 6, 0, sheet);
            g.pose().popPose();

            g.pose().pushPose();
            tilt(g, away + 5 * askew, 4 * askew, 2.4f * askew);
            PaperPiece.MOUNT.draw(g, 4, 4, 0, sheet);
            RenderSystem.enableBlend();
            var hp = motion.health;
            // The meters are measured from the profile's place for them, 3px to the right of the page's.
            g.pose().pushPose();
            g.pose().translate(-3, 0, 0);
            RenderSystem.setShaderColor(1, 1, 1, sheet);
            blit(g, SOCKET, 80, 37, 86, 8);
            blit(g, SOCKET, 80, 52, 86, 8);
            meter(g, motion.health, 39, sheet, motion.intensity);
            meter(g, motion.stamina, 54, sheet, motion.intensity);
            g.pose().popPose();
            RenderSystem.setShaderColor(1, 1, 1, 1);
            int opacity = Math.round(sheet * 255);
            if (opacity >= 8) {
                drawName(g, mc.font, mount, opacity);
                // The banner keeps its coat's colour whatever happens: the number warns, with the pills.
                float alarm = Math.max(hp.damage, hp.pulse) * motion.intensity;
                value(g, mc.font, Mth.ceil(mount.getHealth()), Math.round(maxHealth), 45, opacity, blend(alarm, INK, RED));
                value(g, mc.font, vitals.mountStamina(), maxStamina, 60, opacity, blend(motion.stamina.fatigue, INK, MUTED));
            }
            g.pose().popPose();

            float drop = motion.banner();
            if (coat != null && drop > 0) {
                float cover = alpha * MountMotion.unit(drop * 4);
                float above = Math.min(top / (float) layout.pixels() + BANNER_H + 4, 2 * BANNER_H);
                int dx = Math.round(hp.shake() * motion.intensity);
                var cloth = banner(coat);
                float glow = 1 + motion.bond * motion.intensity * .42f;
                g.pose().pushPose();
                g.pose().translate(0, -above * (1 - fall(drop)), 0);
                shadow(g, cloth, 13 + dx, 3, BANNER_W, BANNER_H, .37f * cover);
                RenderSystem.setShaderColor(glow, glow, glow, cover);
                blit(g, cloth, 11 + dx, 0, BANNER_W, BANNER_H);
                float veil = motion.veil();
                if (veil < 1) {
                    tinted(WyvernCloth.mark(coat), 1, cover * (1 - veil));
                    blit(g, beast.symbol(), 9 + dx, 12, 59, 59);
                }
                if (veil > 0) {
                    tinted(WyvernCloth.mark(coat), 1, cover * veil);
                    blit(g, UNSEEN, 9 + dx, 12, 59, 59);
                }
                g.pose().popPose();
                RenderSystem.setShaderColor(1, 1, 1, 1);
            }
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
    }

    static final int CARD_X = 10, CARD_W = 176, CARD_H = 34, CARD_TALL = 46, CARD_GAP = 12, PACK_Y = 112;
    /** The Verdant's emblem while it is out of sight: hatched, as the bestiary has what is not yet seen. */
    private static final ResourceLocation UNSEEN = tex("symbol/unseen/verdant");
    static final ResourceLocation SLIP = tex("pack/slip"), ORDER_ICONS = tex("orders/icons");

    static ResourceLocation symbol(String coat) { return tex("symbol/" + dev.zsskayr.merlins_inferno.entity.wyvern.CallKind.symbol(coat)); }

    /** Leave vanilla chat untouched. Only move our panel when visible lines actually intersect it. */
    /** Its page is up, or still on its way out. */
    static boolean showing() { return shown.get() != null; }
    /** It is in its place, and what belongs under it may come. */
    static boolean settled() { return showing() && motion.ready(); }
    /** How much of the screen's middle is the hotbar's, to one side. */
    static int inset(Minecraft mc) { return mc.player.getMainArm() == HumanoidArm.RIGHT && !mc.player.getOffhandItem().isEmpty() ? 122 : 94; }

    static int topClearOfChat(Minecraft mc, MountHudLayout layout, double guiScale) {
        var chat = mc.gui.getChat();
        if (mc.options.chatVisibility().get() == ChatVisiblity.HIDDEN
                || layout.left() >= (chat.getWidth() + 8) * guiScale) return layout.top();
        var lines = ((ChatLinesAccessor) chat).merlins_inferno$lines();
        int count = Math.min(lines.size(), chat.getLinesPerPage());
        if (!chat.isChatFocused()) {
            int i = 0;
            while (i < count && mc.gui.getGuiTicks() - lines.get(i).addedTime() < 200) i++;
            count = i;
        }
        if (count == 0) return layout.top();
        int lineHeight = (int) (9 * (mc.options.chatLineSpacing().get() + 1));
        int bottom = mc.getWindow().getHeight() - (int) Math.ceil((42 + count * lineHeight * chat.getScale()) * guiScale);
        return Math.max(0, Math.min(layout.top(), bottom - MountHudLayout.HEIGHT * layout.pixels()));
    }

    static Component styled(String text, ResourceLocation face) {
        return Component.literal(text).withStyle(style -> style.withFont(face));
    }

    static Component fit(Font font, Component text, ResourceLocation face, int width) {
        if (font.width(text) <= width) return text;
        Component dots = styled("…", face);
        return styled(font.substrByWidth(text, width - font.width(dots)).getString() + "…", face);
    }

    // Both font providers use a 16px em. Minecraft places the baseline at y + 7.
    static void label(GuiGraphics g, Font font, Component text, float x, int baseline, float size, int opacity) {
        label(g, font, text, x, baseline, size, opacity, TEXT);
    }

    private static void label(GuiGraphics g, Font font, Component text, float x, int baseline, float size, int opacity, int rgb) {
        if (opacity < 4) return;
        g.pose().pushPose();
        g.pose().translate(x, baseline, 0);
        g.pose().scale(size / 16, size / 16, 1);
        g.drawString(font, text, 0, -7, argb(opacity, rgb), true);
        RenderSystem.enableBlend(); // text leaves it off, and what comes after has shadows
        g.pose().popPose();
    }

    /** Ink on paper: the same as a label, without the shadow. */
    static void write(GuiGraphics g, Font font, Component text, float x, int baseline, float size, int opacity, int rgb) {
        if (opacity < 4) return;
        g.pose().pushPose();
        g.pose().translate(x, baseline, 0);
        g.pose().scale(size / 16, size / 16, 1);
        g.drawString(font, text, 0, -7, argb(opacity, rgb), false);
        RenderSystem.enableBlend(); // text leaves it off, and what comes after has shadows
        g.pose().popPose();
    }

    private static void drawName(GuiGraphics g, Font font, LivingEntity mount, int opacity) {
        Component custom = mount.getCustomName();
        String name = custom == null ? "" : ChatFormatting.stripFormatting(custom.getString()).strip();
        String species = mount.getType().getDescription().getString();
        Component suffix = name.isBlank() ? Component.empty() : fit(font, styled("· " + Component.translatableWithFallback(mount.getType().getDescriptionId() + ".short", species).getString(), ITALIC), ITALIC, 63);
        int available = (int) ((126 - font.width(suffix) * 12.75F / 16) * 16 / 17);
        Component title = fit(font, styled(name.isBlank() ? species : name, ROMAN), ROMAN, available);
        write(g, font, title, 78, 29, 17, opacity, INK);
        write(g, font, suffix, 83 + font.width(title) * 17F / 16, 29, 12.75F, opacity, MUTED);
    }

    private static void value(GuiGraphics g, Font font, int current, int max, int baseline, int opacity, int ink) {
        // Reserve the same column for every reading, even when crossing a power of ten.
        float size = 12F * Math.min(1, 3F / Integer.toString(max).length());
        Component amount = styled(Integer.toString(current), ROMAN), limit = styled("/" + max, ITALIC);
        write(g, font, amount, 196 - font.width(amount) * size / 16, baseline, size, opacity, ink);
        write(g, font, limit, 197.5F, baseline, size * .86F, opacity, MUTED);
    }

    /** Moves what follows with a sheet: away from its place, and turned about the page's middle. */
    private static void tilt(GuiGraphics g, float dx, float dy, float degrees) {
        g.pose().translate(4 + PAGE_W / 2f + dx, 4 + PAGE_H / 2f + dy, 0);
        g.pose().mulPose(Axis.ZP.rotationDegrees(degrees));
        g.pose().translate(-4 - PAGE_W / 2f, -4 - PAGE_H / 2f, 0);
    }

    /** A creature's banner with its symbol, as the page wears it. */
    static void beast(GuiGraphics g, LivingEntity mount, int x, int y, float alpha) {
        var beast = BEASTS.get(mount.getType());
        if (beast == null) return;
        String coat = beast.coat().apply(mount);
        var cloth = banner(coat);
        shadow(g, cloth, x + 2, y + 3, BANNER_W, BANNER_H, .37f * alpha);
        RenderSystem.setShaderColor(1, 1, 1, alpha);
        blit(g, cloth, x, y, BANNER_W, BANNER_H);
        tinted(WyvernCloth.mark(coat), 1, alpha);
        blit(g, beast.symbol(), x - 2, y + 12, 59, 59);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** The banner's drop: a hair too far, as cloth with some weight, then back to its place. */
    static float fall(float t) {
        float rest = t - 1;
        return 1 + 2 * rest * rest * rest + rest * rest;
    }

    static void shadow(GuiGraphics g, ResourceLocation texture, int x, int y, int w, int h, float strength) {
        RenderSystem.setShaderColor(0, 0, 0, strength);
        blit(g, texture, x, y, w, h);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** Where the HUD lies in the window: its corner and scale in real pixels, for clipping. */
    private record Window(int left, int top, int pixels, int height) {
        /** {@code down} is a further shift in real pixels. */
        void clip(int x, int y, int w, int h, int down) {
            RenderSystem.enableScissor(left + x * pixels, height - top - down - (y + h) * pixels, w * pixels, h * pixels);
        }
    }

    /** How much of a ribbon is out when its action is this far in. */
    static float out(float shown) { return RIBBON_W * PaperMotion.out(MountMotion.unit(shown)); }

    /** It slides out from under the page rather than fades, its forked end first. The sheet is the empty ribbon, then the lit one. */
    private static void ribbon(GuiGraphics g, Font font, Window window, MountMotion.Action state, String coat,
                               Charge charge, float alpha) {
        float out = out(state.alpha);
        boolean rested = state == motion.rested, charging = rested || state == motion.charge || state == motion.fire;
        if (out <= 0 || charging && charge == null) return;
        ResourceLocation icon = charging ? charge.icon() : state == motion.jump ? JUMP_ICON : state == motion.let ? REINS_ICON : DISMOUNT_ICON;
        String label = rested ? "ready" : charging ? charge.label() : state == motion.jump ? "leap" : state == motion.let ? "end_cruise" : "dismount";
        int x = RIBBON_X, y = RIBBON_Y, sheet = 2 * RIBBON_H;
        // It moves by the screen's own pixels, finer than the HUD's, so it glides.
        int down = Math.round(motion.row(state) * RIBBON_STEP * window.pixels());
        float back = Math.round((out - RIBBON_W) * window.pixels()) / (float) window.pixels();
        var cloth = ribbon(coat);
        int lit = RIBBON_UNDER + Math.round((RIBBON_W - RIBBON_UNDER) * Mth.clamp(state.fill, 0, 1));
        float light = 1 + .45f * state.flash * motion.intensity;
        g.pose().pushPose();
        g.pose().translate(back, down / (float) window.pixels(), 0);
        // What has yet to come out stays hidden, even through a page the player made see-through.
        window.clip(x, y - 2, RIBBON_W + 2, RIBBON_H + 6, down);
        try {
            RenderSystem.setShaderColor(0, 0, 0, .31f * alpha);
            g.blit(cloth, x + 1, y + 2, 0, 0, RIBBON_W, RIBBON_H, RIBBON_W, sheet);
            RenderSystem.setShaderColor(light, light, light, alpha);
            g.blit(cloth, x, y, 0, RIBBON_H, lit, RIBBON_H, RIBBON_W, sheet);
            if (lit < RIBBON_W) g.blit(cloth, x + lit, y, lit, 0, RIBBON_W - lit, RIBBON_H, RIBBON_W, sheet);
            tinted(WyvernCloth.words(coat, 0xffffff), 1, alpha);
            if (state != motion.jump) {
                g.pose().pushPose();
                g.pose().translate(0, -1.5F, 0);
                blit(g, icon, x + RIBBON_UNDER + 2, y, 24, 24);
                g.pose().popPose();
            } else blit(g, icon, x + RIBBON_UNDER + 6, y + 3, 16, 16);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            Component word = Component.translatable("gui.merlins_inferno.mount_hud." + label).withStyle(s -> s.withFont(ITALIC));
            float size = Math.min(11, 46 * 16F / Math.max(1, font.width(word)));
            // A leap wound up all the way turns to gold; so does what can be used again.
            write(g, font, word, x + RIBBON_UNDER + 29, y + 14, size, Math.round(alpha * 255),
                    rested || state == motion.jump && state.fullyCharged() ? gold(coat) : WyvernCloth.words(coat, CREAM));
        } finally {
            RenderSystem.disableScissor();
            g.pose().popPose();
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }

    private static void sign(GuiGraphics g, ResourceLocation icon, int x) {
        g.pose().pushPose();
        g.pose().translate(0, -1.5F, 0);
        blit(g, icon, x + RIBBON_UNDER, RIBBON_Y, 24, 24);
        g.pose().popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** The journey's ribbon is the same cloth, longer: its plain middle is drawn out. */
    private static final int LONG_W = 188, END = 40;

    private static void journey(GuiGraphics g, Font font, Window window, MountMotion.Action state, String coat, float alpha) {
        float shown = LONG_W * PaperMotion.out(MountMotion.unit(state.alpha));
        if (shown <= 0) return;
        var sign = dev.zsskayr.merlins_inferno.client.wyvern.WyvernTrip.sign();
        int x = RIBBON_X, y = RIBBON_Y, down = Math.round(motion.row(state) * RIBBON_STEP * window.pixels());
        float back = Math.round((shown - LONG_W) * window.pixels()) / (float) window.pixels();
        var cloth = ribbon(coat);
        int lit = RIBBON_UNDER + Math.round((LONG_W - RIBBON_UNDER) * Mth.clamp(Mth.lerp(motion.reins, state.fill, motion.grip), 0, 1));
        // Struck, it jolts and flares a little in its coat's own colour, as the banner keeps its own whatever happens.
        float light = 1 + (.45f * state.flash + .35f * sign.flash()) * motion.intensity;
        back += Math.round(Math.sin(sign.flash() * 22) * 3 * sign.flash() * motion.intensity * window.pixels()) / (float) window.pixels();
        g.pose().pushPose();
        g.pose().translate(back, down / (float) window.pixels(), 0);
        window.clip(x, y - 2, LONG_W + 2, RIBBON_H + 6, down);
        try {
            RenderSystem.setShaderColor(0, 0, 0, .31f * alpha);
            drawnOut(g, cloth, x + 1, y + 2, 0, LONG_W, 0, RIBBON_W, 2 * RIBBON_H);
            RenderSystem.setShaderColor(light, light, light, alpha);
            drawnOut(g, cloth, x, y, 0, lit, RIBBON_H, RIBBON_W, 2 * RIBBON_H);
            drawnOut(g, cloth, x, y, lit, LONG_W, 0, RIBBON_W, 2 * RIBBON_H);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            // A key held to take the reins back: the pin and the place give way to the hand, and come back if it lets go.
            int ink = sign.there() ? gold(coat) : WyvernCloth.words(coat, CREAM);
            float way = Math.max(0, 1 - 2 * motion.reins), hand = Math.max(0, 2 * motion.reins - 1);
            int opacity = Math.round(alpha * way * 255), other = Math.round(alpha * hand * 255);
            RenderSystem.enableBlend();
            if (opacity >= 8) {
                tinted(sign.there() ? gold(coat) == GOLD ? 0xffdb8c : gold(coat) : WyvernCloth.words(coat, 0xffffff), 1, alpha * way);
                sign(g, PIN_ICON, x);
                Component name = styled(sign.name(), ITALIC), told = styled(sign.told(), ITALIC);
                float size = Math.min(12, 66 * 16F / Math.max(1, font.width(name))), small = Math.min(11, 68 * 16F / Math.max(1, font.width(told)));
                write(g, font, name, x + 30, y + 14, size, opacity, ink);
                write(g, font, told, x + LONG_W - 19 - font.width(told) * small / 16, y + 14, small, opacity, ink);
            }
            if (other >= 8) {
                tinted(WyvernCloth.words(coat, 0xffffff), 1, alpha * hand);
                sign(g, REINS_ICON, x);
                Component word = Component.translatable("gui.merlins_inferno.mount_hud.reins").withStyle(s -> s.withFont(ITALIC));
                write(g, font, word, x + 30, y + 14, Math.min(12, 134 * 16F / Math.max(1, font.width(word))), other, WyvernCloth.words(coat, CREAM));
            }
        } finally {
            RenderSystem.disableScissor();
            g.pose().popPose();
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
    }
    /** A stretch of the long ribbon, from a sheet {@code w} wide: both its ends whole and one column between them as often as it takes. */
    private static void drawnOut(GuiGraphics g, ResourceLocation cloth, int x, int y, int from, int to, int v, int w, int h) {
        int tail = LONG_W - END;
        if (from < END) g.blit(cloth, x + from, y, from, v, Math.min(to, END) - from, RIBBON_H, w, h);
        int a = Math.max(from, END), b = Math.min(to, tail);
        if (a < b) g.blit(cloth, x + a, y, b - a, RIBBON_H, END, v, 1, RIBBON_H, w, h);
        a = Math.max(from, tail);
        if (a < to) g.blit(cloth, x + a, y, w - END + a - tail, v, to - a, RIBBON_H, w, h);
    }

    private static int blend(float t, int from, int to) {
        return FastColor.ARGB32.lerp(Mth.clamp(t, 0, 1), 0xff000000 | from, 0xff000000 | to) & 0xffffff;
    }

    static void meter(GuiGraphics g, MountMotion.Meter m, int y, float alpha, float weight) {
        float pulse = m.pulse * weight;
        float light = 1 + .24f * pulse + .18f * m.maxChange * weight;
        float gray = m.fatigue;
        RenderSystem.setShaderColor(light * (1 - .36f * gray), light * (1 - .30f * pulse - .18f * gray),
                light * (1 - .3f * pulse + .60f * gray), alpha);
        var art = m.life ? HEALTH : STAMINA;
        int width = (int)(m.fill * FILL_W);
        if (width > 0) g.blit(art, FILL_X, y, 0, 0, width, FILL_H, FILL_W, FILL_H);
        float fraction = m.fill * FILL_W - width;
        if (fraction > 0) {
            RenderSystem.setShaderColor(light * (1 - .36f * gray), light * (1 - .30f * pulse - .18f * gray),
                    light * (1 - .3f * pulse + .60f * gray), alpha * fraction);
            g.blit(art, FILL_X + width, y, width, 0, 1, FILL_H, FILL_W, FILL_H);
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        float fx = alpha * weight;
        if (m.life) overlay(g, y, m.fill, m.trail, 0xffb9ab, fx * .85f * m.ghost());
        else {
            overlay(g, y, m.fill - .085f, m.fill, 0x302821, fx * .36f * m.drained);
            overlay(g, y, 0, 1, 0xb3afb0, fx * .32f * m.exhaustion);
        }
        overlay(g, y, m.recovery, m.fill, m.life ? 0xffe4dc : 0xffedb3,
                fx * (m.life ? .65f : .4f) * m.gleam() * (1 - gray));
    }

    // Match the 7x4 rounded islands and one-pixel gutters in the original fill.
    private static void overlay(GuiGraphics g, int y, float start, float end, int rgb, float strength) {
        if (strength < .004f || end <= start) return;
        int color = argb(Math.round(strength * 255), rgb);
        for (int i = 0; i < FILL_W; i += 8) {
            int left = Math.max(i, Math.round(start * FILL_W));
            int right = Math.min(i + 7, Math.round(end * FILL_W));
            if (right <= left) continue;
            g.fill(FILL_X + left, y + 1, FILL_X + right, y + 3, color);
            left = Math.max(left, i + 1);
            right = Math.min(right, i + 6);
            if (right <= left) continue;
            g.fill(FILL_X + left, y, FILL_X + right, y + 1, color);
            g.fill(FILL_X + left, y + 3, FILL_X + right, y + 4, color);
        }
    }

    private static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y, int w, int h) {
        graphics.blit(texture, x, y, 0, 0, w, h, w, h);
    }

    private static int argb(int alpha, int rgb) { return alpha << 24 | rgb; }
}
