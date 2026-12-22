package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.inspection.InspectionRig;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePack;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.network.HydePackPayload;
import dev.zsskayr.merlins_inferno.entity.creature.MountVitals;
import dev.zsskayr.merlins_inferno.mixin.ChatLinesAccessor;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.List;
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
 * health and breath, and a ribbon for each action under way, sliding out of the page's side, the newest at the top.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class MountHud {
    private record Beast(Function<LivingEntity, String> coat, ResourceLocation symbol) {}
    /** The charge is each beast's own, so its icon and its name are too. */
    private record Charge(ResourceLocation icon, String label) {}

    private static final Map<EntityType<?>, Beast> BEASTS = new HashMap<>();
    private static final Map<EntityType<?>, Charge> CHARGES = new HashMap<>();
    private static final Map<String, ResourceLocation> BANNERS = new HashMap<>(), RIBBONS = new HashMap<>();
    private static final ResourceLocation HEALTH = tex("compass/health"), STAMINA = tex("compass/stamina"),
            SOCKET = tex("compass/socket"), JUMP_ICON = tex("ribbon/jump"), DISMOUNT_ICON = tex("ribbon/dismount");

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

    /**
     * Register after entity registration. {@code beast} names the symbol, {@code coat} each variant's cloth:
     * textures {@code symbol/<beast>}, {@code banner/<beast>/<coat>} and {@code ribbon/<beast>/<coat>}.
     */
    public static <T extends LivingEntity & MountVitals> void register(EntityType<T> type, Class<T> entityClass,
                                                                 String beast, Function<T, String> coat) {
        BEASTS.put(type, new Beast(entity -> beast + "/" + coat.apply(entityClass.cast(entity)), tex("symbol/" + beast)));
    }

    /** Its icon is {@code symbol/charge/<beast>}; {@code word} is the end of the ribbon's language key. */
    public static void registerCharge(EntityType<?> type, String beast, String word) {
        CHARGES.put(type, new Charge(tex("symbol/charge/" + beast), word));
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        register(ModEntityTypes.HYDE.get(), HydeEntity.class, "hyde", hyde -> hyde.phenotype().id());
        registerCharge(ModEntityTypes.HYDE.get(), "hyde", "charge");
        InspectionRig.register(ModEntityTypes.HYDE.get(), HydeEntity.class,
                hyde -> new InspectionRig(1.7, 1.3, .6, 1.9, 1.15, 1.5));
        register(ModEntityTypes.KRANDAL.get(), dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity.class,
                "krandal", krandal -> krandal.variant().id());
        registerCharge(ModEntityTypes.KRANDAL.get(), "krandal", "roll");
        InspectionRig.register(ModEntityTypes.KRANDAL.get(), dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity.class,
                krandal -> new InspectionRig(5.8, 8.8, 1.5, 2.4, 4.6, 1.3));
        event.registerAbove(VanillaGuiLayers.HOTBAR, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "mount_hud"), MountHud::render);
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
        HydePackPayload.received = List.of();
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
        motion.update(Util.getMillis(), MountHudConfig.MOTION.get().floatValue(), ridden != null,
                v.friendship().ordinal(), mount.getHealth(), mount.getMaxHealth(), v.mountStamina(),
                v.mountMaxStamina(), v.mountExhausted(), v.mountJumpProgress(), v.mountChargeProgress(), exit);
        if (ridden == null && !motion.visible()) shown.clear();
        if (motion.visible() && !mc.options.hideGui)
            draw(graphics, mc, mount, MountHudConfig.OPACITY.get().floatValue());
    }

    private static void draw(GuiGraphics g, Minecraft mc, LivingEntity mount, float alpha) {
        MountVitals vitals = (MountVitals) mount;
        double guiScale = mc.getWindow().getGuiScale();
        int width = mc.getWindow().getWidth(), height = mc.getWindow().getHeight();
        int inset = mc.player.getMainArm() == HumanoidArm.RIGHT && !mc.player.getOffhandItem().isEmpty() ? 122 : 94;
        var layout = MountHudLayout.place(width, height, guiScale, MountHudConfig.SCALE.get(),
                MountHudConfig.OFFSET_X.get(), MountHudConfig.OFFSET_Y.get(), inset);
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
                        if (action.called() == called) ribbon(g, mc.font, window, action, coat, CHARGES.get(mount.getType()), alpha);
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
                var cloth = BANNERS.computeIfAbsent(coat, key -> tex("banner/" + key));
                float glow = 1 + motion.bond * motion.intensity * .42f;
                g.pose().pushPose();
                g.pose().translate(0, -above * (1 - fall(drop)), 0);
                shadow(g, cloth, 13 + dx, 3, BANNER_W, BANNER_H, .37f * cover);
                RenderSystem.setShaderColor(glow, glow, glow, cover);
                blit(g, cloth, 11 + dx, 0, BANNER_W, BANNER_H);
                RenderSystem.setShaderColor(1, 1, 1, cover);
                blit(g, beast.symbol(), 9 + dx, 12, 59, 59);
                g.pose().popPose();
                RenderSystem.setShaderColor(1, 1, 1, 1);
            }
            if (mount instanceof HydeEntity || mount instanceof dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity) pack(g, mc, 100, alpha);
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
    }

    private static final int CARD_X = 10, CARD_W = 176, CARD_H = 34, CARD_STEP = 46, CARDS = 4;
    /** The orders in inks dark enough for the paper; the wheel keeps its bright ones. */
    private static final int STAY = 0x96600f, WANDER = 0x2c5a80;
    private static final ResourceLocation SLIP = tex("pack/slip"), ORDER_ICONS = tex("orders/icons"), HYDE_SYMBOL = tex("symbol/hyde"), KRANDAL_SYMBOL = tex("symbol/krandal");

    /**
     * The owner's other Hydes under the ridden one's panel: those in the pack or already following. While the pack wheel
     * is open, every one near enough to take an order joins them.
     */
    private static void pack(GuiGraphics g, Minecraft mc, int top, float alpha) {
        boolean choosing = HydeOrderWheel.packOpen(mc);
        var cards = HydePackPayload.received.stream().filter(entry -> choosing || entry.member()
                || entry.order() == Order.FOLLOW.ordinal() || entry.order() == Order.GUARD.ordinal()).toList();
        for (int i = 0; i < Math.min(CARDS, cards.size()); i++) {
            float in = motion.card(i);
            if (in <= 0) continue;
            g.pose().pushPose();
            g.pose().translate(-(1 - PaperMotion.out(in)) * (CARD_X + CARD_W), 0, 0);
            card(g, mc, cards.get(i), i, top + i * CARD_STEP, alpha * MountMotion.unit(in * 3));
            g.pose().popPose();
        }
        if (cards.size() > CARDS)
            label(g, mc.font, styled("+" + (cards.size() - CARDS), ITALIC), CARD_X + 48, top + CARDS * CARD_STEP + 10, 12,
                    Math.round(alpha * motion.card(CARDS) * 180));
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** A scrap of the same paper with a small banner of its own, faded when it is too far off to hear. */
    private static void card(GuiGraphics g, Minecraft mc, HydePackPayload.Entry entry, int index, int y, float alpha) {
        boolean far = entry.distance() > HydePack.RANGE;
        float seen = alpha * (far ? .6F : 1);
        Order order = Order.values()[Mth.clamp(entry.order(), 0, Order.values().length - 1)];
        var coats = HydePhenotype.values();
        // A Krandal's card: its own cloth and symbol. It has no small banner of its own yet, so the page's is drawn small.
        boolean krandal = entry.coat() >= dev.zsskayr.merlins_inferno.entity.krandal.KrandalPack.COAT;
        String coat = krandal ? dev.zsskayr.merlins_inferno.entity.krandal.KrandalVariant.values()[Mth.clamp(
                entry.coat() - dev.zsskayr.merlins_inferno.entity.krandal.KrandalPack.COAT, 0,
                dev.zsskayr.merlins_inferno.entity.krandal.KrandalVariant.values().length - 1)].id()
                : coats[Mth.clamp(entry.coat(), 0, coats.length - 1)].id();
        var cloth = BANNERS.computeIfAbsent(krandal ? "krandal/" + coat : "small/hyde/" + coat, key -> tex("banner/" + key));
        int torn = index % 2 * CARD_H;
        RenderSystem.setShaderColor(0, 0, 0, .27F * seen);
        g.blit(SLIP, CARD_X + 1, y + 2, 0, torn, CARD_W, CARD_H, CARD_W, 2 * CARD_H);
        RenderSystem.setShaderColor(1, 1, 1, seen);
        g.blit(SLIP, CARD_X, y, 0, torn, CARD_W, CARD_H, CARD_W, 2 * CARD_H);
        shadow(g, cloth, CARD_X + 7, y, 27, 42, .37F * seen);
        RenderSystem.setShaderColor(1, 1, 1, seen);
        blit(g, cloth, CARD_X + 6, y - 2, 27, 42);
        g.pose().pushPose();
        g.pose().translate(.5F, 0, 0);
        blit(g, krandal ? KRANDAL_SYMBOL : HYDE_SYMBOL, CARD_X + 4, y + 1, 30, 30);
        g.pose().popPose();
        int tint = switch (order) {
            case FOLLOW -> GREEN;
            case GUARD -> RED;
            case STAY -> STAY;
            case WANDER -> WANDER;
        };
        // The sheet runs follow, guard, stay, wander.
        int icon = switch (order) {
            case FOLLOW -> 0;
            case GUARD -> 1;
            case STAY -> 2;
            case WANDER -> 3;
        };
        RenderSystem.setShaderColor((tint >> 16 & 255) / 255F, (tint >> 8 & 255) / 255F, (tint & 255) / 255F, seen);
        g.blit(ORDER_ICONS, CARD_X + 38, y + 2, 16, 16, 24 * icon + 4, 3, 16, 16, 96, 24);
        RenderSystem.setShaderColor(1, 1, 1, 1);

        int opacity = Math.round(alpha * 255), faded = Math.round(seen * 255);
        if (opacity < 8) return;
        String species = ModEntityTypes.HYDE.get().getDescription().getString();
        Component name = fit(mc.font, styled(entry.name().isBlank() ? species : entry.name(), ROMAN), ROMAN, 96);
        write(g, mc.font, name, CARD_X + 57, y + 14, 14, faded, INK);
        write(g, mc.font, styled(entry.distance() + " m", ITALIC), CARD_X + 62 + mc.font.width(name) * 14F / 16, y + 14, 11,
                opacity, far ? RED : MUTED);

        Component doing = styled(switch (order) {
            case FOLLOW -> "Following";
            case GUARD -> "Guarding";
            case STAY -> "Staying";
            case WANDER -> "Wandering";
        }, ITALIC);
        write(g, mc.font, doing, CARD_X + 40, y + 28, 11, faded, MUTED);
        if (order != Order.FOLLOW && order != Order.GUARD) return;
        boolean led = !entry.leader().isEmpty();
        String target = led ? entry.leader() : mc.player.getGameProfile().getName();
        float x = CARD_X + 44 + mc.font.width(doing) * 11F / 16;
        write(g, mc.font, fit(mc.font, styled(target, ROMAN), ROMAN, (int)((CARD_X + CARD_W - 6 - x) * 16 / 11.5F)), x, y + 28,
                11.5F, faded, led ? RED : GREEN);
    }

    /** Leave vanilla chat untouched. Only move our panel when visible lines actually intersect it. */
    private static int topClearOfChat(Minecraft mc, MountHudLayout layout, double guiScale) {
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

    private static Component fit(Font font, Component text, ResourceLocation face, int width) {
        if (font.width(text) <= width) return text;
        Component dots = styled("…", face);
        return styled(font.substrByWidth(text, width - font.width(dots)).getString() + "…", face);
    }

    // Both font providers use a 16px em. Minecraft places the baseline at y + 7.
    private static void label(GuiGraphics g, Font font, Component text, float x, int baseline, float size, int opacity) {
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
        Component suffix = name.isBlank() ? Component.empty() : fit(font, styled("· " + species, ITALIC), ITALIC, 63);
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
        var cloth = BANNERS.computeIfAbsent(beast.coat().apply(mount), key -> tex("banner/" + key));
        shadow(g, cloth, x + 2, y + 3, BANNER_W, BANNER_H, .37f * alpha);
        RenderSystem.setShaderColor(1, 1, 1, alpha);
        blit(g, cloth, x, y, BANNER_W, BANNER_H);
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
        boolean charging = state == motion.charge;
        if (out <= 0 || charging && charge == null) return;
        ResourceLocation icon = charging ? charge.icon() : state == motion.jump ? JUMP_ICON : DISMOUNT_ICON;
        String label = charging ? charge.label() : state == motion.jump ? "leap" : "dismount";
        int x = RIBBON_X, y = RIBBON_Y, sheet = 2 * RIBBON_H;
        // It moves by the screen's own pixels, finer than the HUD's, so it glides.
        int down = Math.round(motion.row(state) * RIBBON_STEP * window.pixels());
        float back = Math.round((out - RIBBON_W) * window.pixels()) / (float) window.pixels();
        var cloth = RIBBONS.computeIfAbsent(coat, key -> tex("ribbon/" + key));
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
            RenderSystem.setShaderColor(1, 1, 1, alpha);
            if (charging) {
                g.pose().pushPose();
                g.pose().translate(0, -1.5F, 0);
                blit(g, icon, x + RIBBON_UNDER + 2, y, 24, 24);
                g.pose().popPose();
            } else blit(g, icon, x + RIBBON_UNDER + 6, y + 3, 16, 16);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            Component word = Component.translatable("gui.merlins_inferno.mount_hud." + label).withStyle(s -> s.withFont(ITALIC));
            float size = Math.min(11, 46 * 16F / Math.max(1, font.width(word)));
            // A leap wound up all the way turns to gold.
            write(g, font, word, x + RIBBON_UNDER + 29, y + 14, size, Math.round(alpha * 255),
                    state == motion.jump && state.fullyCharged() ? GOLD : CREAM);
        } finally {
            RenderSystem.disableScissor();
            g.pose().popPose();
            RenderSystem.setShaderColor(1, 1, 1, 1);
        }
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
