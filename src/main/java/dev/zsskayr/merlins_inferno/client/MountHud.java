package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.inspection.InspectionRig;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePack;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.network.HydePackPayload;
import dev.zsskayr.merlins_inferno.entity.creature.MountVitals;
import dev.zsskayr.merlins_inferno.mixin.ChatLinesAccessor;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import java.lang.ref.WeakReference;
import java.util.EnumMap;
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

/** Each mount supplies its portrait independently of its relationship with the rider. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class MountHud {
    private record Action(ResourceLocation row, ResourceLocation fill, ResourceLocation arc) {
        Action(String name) {
            this(tex("compass/" + name + "_row"), tex("compass/" + name + "_fill"), tex("compass/" + name + "_arc"));
        }
    }

    private static final Map<EntityType<?>, Function<LivingEntity, ResourceLocation>> PORTRAITS = new HashMap<>();
    private static final Map<HydePhenotype, ResourceLocation> HYDE = new EnumMap<>(HydePhenotype.class);
    private static final ResourceLocation PANEL = tex("compass/panel"), RING = tex("compass/ring"),
            SOCKET = tex("compass/socket"), HEALTH = tex("compass/health"), STAMINA = tex("compass/stamina");
    private static final Action JUMP = new Action("jump"), DISMOUNT = new Action("dismount");

    static {
        for (var coat : HydePhenotype.values()) HYDE.put(coat, tex("portrait/hyde/" + coat.id()));
    }

    private static final int FILL_X = 83, FILL_W = 80, FILL_H = 4;
    private static final int TEXT = 0xD6D6D6;
    private static final ResourceLocation ROMAN = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fell_rm");
    private static final ResourceLocation ITALIC = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fell_it");
    private static WeakReference<LivingEntity> shown = new WeakReference<>(null);
    private static MountMotion motion = new MountMotion();

    private MountHud() {}

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/mount_hud/" + name + ".png");
    }

    /** Register after entity registration. Supply a circular 64px portrait for each variant. */
    public static <T extends LivingEntity & MountVitals> void register(EntityType<T> type, Class<T> entityClass,
                                                                 Function<T, ResourceLocation> portrait) {
        PORTRAITS.put(type, entity -> portrait.apply(entityClass.cast(entity)));
    }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        register(ModEntityTypes.HYDE.get(), HydeEntity.class,
                hyde -> HYDE.get(hyde.phenotype()));
        InspectionRig.register(ModEntityTypes.HYDE.get(), HydeEntity.class,
                hyde -> new InspectionRig(1.7, 1.3, .6, 1.9, 1.15, 1.5));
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
        register(ModEntityTypes.KRANDAL.get(), dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity.class,
                "krandal", krandal -> krandal.variant().id());
        registerCharge(ModEntityTypes.KRANDAL.get(), "krandal", "roll");
        InspectionRig.register(ModEntityTypes.KRANDAL.get(), dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity.class,
                krandal -> new InspectionRig(5.8, 8.8, 1.5, 2.4, 4.6, 1.3));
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
        if (mc.player == null || !MountHudConfig.ENABLED.get() || mount.isRemoved() || mount.level() != mc.level
                || (ridden == null && mc.player.isPassenger())) {
            shown.clear();
            return;
        }
        MountVitals v = (MountVitals) mount;
        float exit = mount instanceof HydeEntity h ? HydeControls.dismountProgress(h) : -1;
        motion.update(Util.getMillis(), MountHudConfig.MOTION.get().floatValue(), ridden != null,
                v.friendship().ordinal(), mount.getHealth(), mount.getMaxHealth(), v.mountStamina(),
                v.mountMaxStamina(), v.mountExhausted(), v.mountJumpProgress(), exit);
        if (ridden == null && motion.alpha == 0) shown.clear();
        if (motion.alpha > 0 && !mc.options.hideGui)
            draw(graphics, mc, mount, MountHudConfig.OPACITY.get().floatValue() * (float) Mth.smoothstep(motion.alpha));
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
        g.pose().translate(layout.left() / guiScale, topClearOfChat(mc, layout, guiScale) / guiScale, 0);
        g.pose().scale(scale, scale, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            RenderSystem.setShaderColor(1, 1, 1, alpha);
            blit(g, PANEL, 29, 9, 208, 62);
            blit(g, SOCKET, 80, 37, 86, 8);
            blit(g, SOCKET, 80, 52, 86, 8);
            meter(g, motion.health, 39, alpha, motion.intensity);
            meter(g, motion.stamina, 54, alpha, motion.intensity);
            var hp = motion.health;
            int dx = Math.round(hp.shake() * motion.intensity);
            RenderSystem.setShaderColor(1, 1, 1, alpha);
            var portrait = PORTRAITS.get(mount.getType());
            if (portrait != null) blit(g, portrait.apply(mount), 6 + dx, 12, 64, 64);
            float red = (hp.damage + .24f * hp.pulse) * motion.intensity;
            float glow = motion.bond * motion.intensity * .42f;
            RenderSystem.setShaderColor(1 + red + glow, 1 - .65f * red + glow, 1 - .7f * red + glow, alpha);
            blit(g, RING, dx, 6, 76, 76);
            action(g, JUMP, 82, motion.jump, alpha);
            action(g, DISMOUNT, 82 + Math.round(30 * motion.stack), motion.exit, alpha);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            int opacity = Math.round(alpha * 255);
            if (opacity >= 8) {
                drawName(g, mc.font, mount, opacity);
                value(g, mc.font, Mth.ceil(mount.getHealth()), Math.round(maxHealth), 44, opacity);
                value(g, mc.font, vitals.mountStamina(), maxStamina, 59, opacity);
            }
            // The cards make way for the jump and dismount rows.
            if (mount instanceof HydeEntity && mc.player.getVehicle() == mount)
                pack(g, mc, 94 + Math.round(30 * motion.jump.alpha) + Math.round(30 * motion.exit.alpha), alpha);
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
    }

    private static final int CARD_X = 8, CARD_STEP = 46, CARDS = 4;
    private static final int FOR_LEADER = 0xEE5C50, FOR_PLAYER = 0x94D6A2, FAR_RED = 0xEE5C50, QUIET = 0xAAAAAA;
    private static final ResourceLocation PACK_PANEL = tex("pack/panel"), PACK_RING = tex("pack/ring"),
            ORDER_ICONS = tex("orders/icons");

    /**
     * The owner's other Hydes under the ridden one's panel: those in the pack or already following. While the pack wheel
     * is open, every one near enough to take an order joins them.
     */
    private static void pack(GuiGraphics g, Minecraft mc, int top, float alpha) {
        boolean choosing = HydeOrderWheel.packOpen(mc);
        var cards = HydePackPayload.received.stream().filter(entry -> choosing || entry.member()
                || entry.order() == Order.FOLLOW.ordinal() || entry.order() == Order.GUARD.ordinal()).toList();
        for (int i = 0; i < Math.min(CARDS, cards.size()); i++)
            card(g, mc, cards.get(i), top + i * CARD_STEP, alpha);
        if (cards.size() > CARDS)
            label(g, mc.font, styled("+" + (cards.size() - CARDS), ITALIC), CARD_X + 48, top + CARDS * CARD_STEP + 10, 12,
                    Math.round(alpha * 180));
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    private static void card(GuiGraphics g, Minecraft mc, HydePackPayload.Entry entry, int y, float alpha) {
        boolean far = entry.distance() > HydePack.RANGE;
        float light = far ? .55F : 1;
        Order order = Order.values()[Mth.clamp(entry.order(), 0, Order.values().length - 1)];
        var coats = HydePhenotype.values();
        RenderSystem.setShaderColor(light, light, light, alpha * (far ? .6F : 1));
        blit(g, PACK_PANEL, CARD_X + 21, y + 3, 160, 36);
        blit(g, tex("pack/" + coats[Mth.clamp(entry.coat(), 0, coats.length - 1)].id()), CARD_X + 5, y + 5, 32, 32);
        blit(g, PACK_RING, CARD_X, y, 42, 42);
        int tint = switch (order) {
            case FOLLOW -> FOR_PLAYER;
            case GUARD -> 0xEE8776;
            case STAY -> 0xF2BC61;
            case WANDER -> 0x87BEEB;
        };
        // The sheet runs follow, guard, stay, wander.
        int icon = switch (order) {
            case FOLLOW -> 0;
            case GUARD -> 1;
            case STAY -> 2;
            case WANDER -> 3;
        };
        RenderSystem.setShaderColor(light * (tint >> 16 & 255) / 255F, light * (tint >> 8 & 255) / 255F,
                light * (tint & 255) / 255F, alpha * (far ? .6F : 1));
        g.blit(ORDER_ICONS, CARD_X + 46, y + 6, 16, 16, 24 * icon + 4, 3, 16, 16, 96, 24);
        RenderSystem.setShaderColor(1, 1, 1, 1);

        int opacity = Math.round(alpha * 255), faded = far ? Math.round(alpha * 110) : opacity;
        if (opacity < 8) return;
        String species = ModEntityTypes.HYDE.get().getDescription().getString();
        Component name = fit(mc.font, styled(entry.name().isBlank() ? species : entry.name(), ROMAN), ROMAN, 96);
        label(g, mc.font, name, CARD_X + 68, y + 19, 14, faded);
        label(g, mc.font, styled("· " + entry.distance() + " m", ITALIC), CARD_X + 72 + mc.font.width(name) * 14F / 16,
                y + 19, 11, far ? opacity : Math.round(opacity * .65F), far ? FAR_RED : TEXT);

        boolean escorting = order == Order.FOLLOW || order == Order.GUARD;
        Component doing = styled(switch (order) {
            case FOLLOW -> "Following";
            case GUARD -> "Guarding";
            case STAY -> "Staying";
            case WANDER -> "Wandering";
        }, ITALIC);
        label(g, mc.font, doing, CARD_X + 48, y + 34, 11, faded, QUIET);
        if (!escorting) return;
        boolean led = !entry.leader().isEmpty();
        String target = led ? entry.leader() : mc.player.getGameProfile().getName();
        float x = CARD_X + 52 + mc.font.width(doing) * 11F / 16;
        label(g, mc.font, fit(mc.font, styled(target, ROMAN), ROMAN, (int)((CARD_X + 174 - x) * 16 / 11.5F)), x, y + 34,
                11.5F, faded, led ? FOR_LEADER : FOR_PLAYER);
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

    private static Component styled(String text, ResourceLocation face) {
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
        g.pose().popPose();
    }

    private static void drawName(GuiGraphics g, Font font, LivingEntity mount, int opacity) {
        Component custom = mount.getCustomName();
        String name = custom == null ? "" : ChatFormatting.stripFormatting(custom.getString()).strip();
        String species = mount.getType().getDescription().getString();
        Component suffix = name.isBlank() ? Component.empty() : fit(font, styled("· " + species, ITALIC), ITALIC, 63);
        int available = (int) ((132 - font.width(suffix) * 12.75F / 16) * 16 / 17);
        Component title = fit(font, styled(name.isBlank() ? species : name, ROMAN), ROMAN, available);
        label(g, font, title, 78, 25, 17, opacity);
        label(g, font, suffix, 83 + font.width(title) * 17F / 16, 25, 12.75F, Math.round(opacity * .65F));
    }

    private static void value(GuiGraphics g, Font font, int current, int max, int baseline, int opacity) {
        Component amount = styled(Integer.toString(current), ROMAN).copy().withStyle(ChatFormatting.BOLD);
        Component limit = styled(Integer.toString(max), ITALIC).copy().withStyle(ChatFormatting.BOLD);
        // Reserve the same column for every reading, even when crossing a power of ten.
        float size = Math.min(13F, 13F * 3 / Integer.toString(max).length());
        size = Math.min(size, 16F * 20 / Math.max(1, font.width(amount)));
        float secondary = Math.min(12F, 16F * 21 / Math.max(1, font.width(limit)));
        Component slash = styled("/", ROMAN);
        label(g, font, amount, 192 - font.width(amount) * size / 16, baseline, size, opacity);
        label(g, font, slash, 195 - font.width(slash) * secondary / 32, baseline, secondary, Math.round(opacity * .7F));
        label(g, font, limit, 199, baseline, secondary, Math.round(opacity * .76F));
    }

    private static void action(GuiGraphics g, Action art, int y, MountMotion.Action state, float alpha) {
        if (state.alpha <= 0) return;
        float progress = state.fill;
        float light = 1 + .45f * state.flash * motion.intensity;
        RenderSystem.setShaderColor(light, light, light, alpha * state.alpha);
        // All parts share the same centerline, including at odd GUI scales.
        int center = y + 14;
        blit(g, art.row(), 24, y, 142, 28);
        if (art == JUMP) {
            boolean full = state.fullyCharged();
            float r = full ? 1 : .84f, green = full ? .86f : .863f, b = full ? .55f : .886f;
            float opacity = alpha * state.alpha;
            RenderSystem.setShaderColor(r * light, green * light, b * light, opacity);
            // Each extra block fills 14 texels. Gutters consume no charge time.
            float blocks = Mth.clamp(progress, 0f, 1f) * 6;
            int complete = Math.min(5, (int) blocks);
            float edge = complete * 18 + (blocks - complete) * 14;
            int width = (int) edge;
            if (width > 0) g.blit(art.fill(), 55, center - 2, 0, 0, width, 4, 104, 4);
            if (edge > width) {
                RenderSystem.setShaderColor(r * light, green * light, b * light, opacity * (edge - width));
                g.blit(art.fill(), 55 + width, center - 2, width, 0, 1, 4, 104, 4);
                RenderSystem.setShaderColor(r * light, green * light, b * light, opacity);
            }
        } else {
            int width = Mth.clamp(Math.round(progress * 102), 0, 102);
            if (width > 0) g.blit(art.fill(), 56, center - 2, 0, 0, width, 4, 102, 4);
        }
        int step = art == JUMP ? (int) (progress * 30) : Mth.clamp(Math.round(progress * 30), 0, 30);
        if (step > 0) g.blit(art.arc(), 24, y, 0, (step - 1) * 28, 28, 28, 28, 840);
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
