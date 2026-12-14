package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import java.util.EnumMap;
import java.util.Locale;
import java.util.function.Function;
import dev.zsskayr.merlins_inferno.entity.creature.MountVitals;
import java.lang.ref.WeakReference;
import java.util.HashMap;
import java.util.Map;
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
    private record Frame(ResourceLocation panel, ResourceLocation plate, ResourceLocation socket,
                         ResourceLocation ornament, ResourceLocation ring) {
        Frame(String folder) {
            this(tex(folder + "/panel"), tex(folder + "/plate"), tex(folder + "/socket"),
                    tex(folder + "/ornament"), tex(folder + "/ring"));
        }
    }

    private static final Map<EntityType<?>, Function<LivingEntity, ResourceLocation>> PORTRAITS = new HashMap<>();
    private static final Map<HydePhenotype, ResourceLocation> HYDE = new EnumMap<>(HydePhenotype.class);
    private static final Map<Friendship, Frame> FRAMES = new EnumMap<>(Friendship.class);
    private static final ResourceLocation HEALTH = tex("bars/health"), STAMINA = tex("bars/stamina"),
            HEALTH_EMPTY = tex("bars/health_empty"), STAMINA_EMPTY = tex("bars/stamina_empty");

    static {
        for (var coat : HydePhenotype.values()) HYDE.put(coat, tex("portrait/hyde/" + coat.id()));
        for (var stage : Friendship.values()) FRAMES.put(stage, new Frame(stage.name().toLowerCase(Locale.ROOT)));
    }

    private static final int FILL_X = 81, FILL_W = 110, FILL_H = 10;
    private static final int TEXT = 0xFFF1CF, MUTED = 0xB8A18B;
    private static final long TRAIL_HOLD_MS = 450, FADE_IN_MS = 150, FADE_OUT_MS = 200;

    private static WeakReference<LivingEntity> shown = new WeakReference<>(null);
    private static int shownId = Integer.MIN_VALUE;
    private static float health, healthTrail, lastHealth, stamina;
    private static long trailHoldUntil, lastFrame;
    private static float fade;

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
        register(dev.zsskayr.merlins_inferno.registry.ModEntityTypes.HYDE.get(), HydeEntity.class,
                hyde -> HYDE.get(hyde.phenotype()));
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
        shownId = Integer.MIN_VALUE;
        fade = 0;
    }

    private static void render(GuiGraphics graphics, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        long now = Util.getMillis();
        float dt = lastFrame == 0 ? 0 : Math.min(.25F, (now - lastFrame) / 1000F);
        lastFrame = now;
        if (mc.player == null || !MountHudConfig.ENABLED.get()) {
            fade = 0;
            return;
        }
        LivingEntity ridden = mc.player.getVehicle() instanceof LivingEntity living && living instanceof MountVitals ? living : null;
        if (ridden != null && ridden.getId() != shownId) {
            shown = new WeakReference<>(ridden);
            shownId = ridden.getId();
            snap(ridden);
        }
        LivingEntity mount = shown.get();
        fade = ridden != null ? Math.min(1, fade + dt * 1000F / FADE_IN_MS) : Math.max(0, fade - dt * 1000F / FADE_OUT_MS);
        if (mount == null || fade <= 0 || mc.options.hideGui) return;
        animate(mount, now, dt);
        draw(graphics, mc, mount, (float) (MountHudConfig.OPACITY.get() * fade));
    }

    private static void snap(LivingEntity mount) {
        health = healthTrail = lastHealth = mount.getHealth();
        stamina = ((MountVitals) mount).mountStamina();
        trailHoldUntil = 0;
    }

    /** Frame-rate independent easing: the fill chases the value, the trail waits a moment, then follows. */
    private static void animate(LivingEntity mount, long now, float dt) {
        float target = Math.max(0, mount.getHealth());
        if (target < lastHealth) {
            healthTrail = Math.max(healthTrail, health);
            trailHoldUntil = now + TRAIL_HOLD_MS;
        }
        lastHealth = target;
        health += (target - health) * (1 - (float) Math.exp(-dt * 14));
        if (target >= healthTrail) healthTrail = health;
        else if (now > trailHoldUntil) healthTrail += (health - healthTrail) * (1 - (float) Math.exp(-dt * 5));
        float staminaTarget = ((MountVitals) mount).mountStamina();
        stamina += (staminaTarget - stamina) * (1 - (float) Math.exp(-dt * 12));
    }

    private static void draw(GuiGraphics g, Minecraft mc, LivingEntity mount, float alpha) {
        MountVitals vitals = (MountVitals) mount;
        Frame frame = FRAMES.get(vitals.friendship());
        double guiScale = mc.getWindow().getGuiScale();
        int width = mc.getWindow().getWidth(), height = mc.getWindow().getHeight();
        int inset = mc.player.getMainArm() == HumanoidArm.RIGHT && !mc.player.getOffhandItem().isEmpty() ? 122 : 94;
        var layout = MountHudLayout.place(width, height, guiScale, MountHudConfig.SCALE.get(),
                MountHudConfig.OFFSET_X.get(), MountHudConfig.OFFSET_Y.get(), inset);
        float scale = (float) (layout.pixels() / guiScale);
        float maxHealth = Math.max(1, mount.getMaxHealth());
        int maxStamina = Math.max(1, vitals.mountMaxStamina());

        g.pose().pushPose();
        g.pose().translate(layout.left() / guiScale, layout.top() / guiScale, 0);
        g.pose().scale(scale, scale, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            RenderSystem.setShaderColor(1, 1, 1, alpha);
            blit(g, frame.panel(), 48, 26, 212, 44);
            blit(g, frame.plate(), 60, 6, 140, 23);
            blit(g, frame.socket(), 79, 34, 114, 14);
            blit(g, frame.socket(), 79, 50, 114, 14);
            blit(g, HEALTH_EMPTY, FILL_X, 36, FILL_W, FILL_H);
            blit(g, STAMINA_EMPTY, FILL_X, 52, FILL_W, FILL_H);
            if (healthTrail > health) {
                RenderSystem.setShaderColor(1, 1, 1, alpha * .38F);
                fill(g, HEALTH, 36, healthTrail / maxHealth);
                RenderSystem.setShaderColor(1, 1, 1, alpha);
            }
            fill(g, HEALTH, 36, health / maxHealth);
            if (vitals.mountExhausted()) RenderSystem.setShaderColor(.7F, .62F, .58F, alpha);
            fill(g, STAMINA, 52, stamina / maxStamina);
            RenderSystem.setShaderColor(1, 1, 1, alpha);
            blit(g, frame.ornament(), 50, 0, 210, 88);
            var portrait = PORTRAITS.get(mount.getType());
            if (portrait != null) blit(g, portrait.apply(mount), 6, 12, 64, 64);
            blit(g, frame.ring(), 0, 6, 76, 76);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            int opacity = Math.round(alpha * 255);
            if (opacity >= 8) {
                drawName(g, mc.font, mount, opacity, layout.pixels());
                value(g, mc.font, Mth.ceil(mount.getHealth()), Math.round(maxHealth), 37, opacity);
                value(g, mc.font, vitals.mountStamina(), maxStamina, 53, opacity);
            }
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
    }

    private static void drawName(GuiGraphics g, Font font, LivingEntity mount, int opacity, int pixels) {
        Component custom = mount.getCustomName();
        String name = custom == null ? "" : ChatFormatting.stripFormatting(custom.getString()).strip();
        String species = mount.getType().getDescription().getString();
        float zoom = (pixels + pixels / 2) / (float) pixels;
        int limit = (int) (112 / zoom);
        String suffix = name.isBlank() ? "" : ellipsize(font, " · " + species, limit / 2);
        String title = ellipsize(font, name.isBlank() ? species : name, limit - font.width(suffix));
        g.pose().pushPose();
        g.pose().translate(78, Math.round((17 - 3.5F * zoom) * pixels) / (float) pixels, 0);
        g.pose().scale(zoom, zoom, 1);
        g.drawString(font, title, 0, 0, argb(opacity, TEXT), true);
        g.drawString(font, suffix, font.width(title), 0, argb(opacity, MUTED), true);
        g.pose().popPose();
    }

    private static String ellipsize(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width("…"))).stripTrailing() + "…";
    }

    private static void value(GuiGraphics g, Font font, int current, int max, int y, int opacity) {
        String label = current + " / " + max;
        if (font.width(label) > 52) label = current + "/" + max;
        int w = font.width(label);
        float zoom = Math.min(1, 52F / w);
        g.pose().pushPose();
        g.pose().translate(221 - Math.round(w * zoom / 2), y, 0);
        g.pose().scale(zoom, zoom, 1);
        g.drawString(font, label, 0, 0, argb(opacity, TEXT), true);
        g.pose().popPose();
    }

    private static void fill(GuiGraphics g, ResourceLocation texture, int y, float ratio) {
        int w = Mth.clamp(Math.round(FILL_W * ratio), 0, FILL_W);
        if (w > 0) g.blit(texture, FILL_X, y, 0, 0, w, FILL_H, FILL_W, FILL_H);
    }

    private static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y, int w, int h) {
        graphics.blit(texture, x, y, 0, 0, w, h, w, h);
    }

    private static int argb(int alpha, int rgb) { return alpha << 24 | rgb; }
}
