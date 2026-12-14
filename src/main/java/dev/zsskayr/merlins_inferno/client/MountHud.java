package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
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

/**
 * The shared HUD of the creature being ridden, bottom-right: species emblem, name, health and stamina. Replaces the
 * vanilla mount hearts for every {@link MountVitals} mount. Textures come from scripts/mount_hud.py; the offsets below
 * mirror its layout (one texel = one GUI pixel at scale 1).
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class MountHud {
    /** Emblem art and backing disc of a species. A Wyvern registers its own here once its model is approved. */
    public record Species(ResourceLocation emblem, ResourceLocation background) {}

    private static final Map<EntityType<?>, Species> SPECIES = new HashMap<>();
    private static final ResourceLocation CRIMSON = tex("emblem_bg_crimson");
    public static final ResourceLocation AZURE = tex("emblem_bg_azure");
    private static final Species UNKNOWN = new Species(null, CRIMSON);

    private static final ResourceLocation FRAME = tex("frame"), EMBLEM_FRAME = tex("emblem_frame"),
            TRACK = tex("bar_track"), HEALTH = tex("bar_health"), STAMINA = tex("bar_stamina"),
            TRAIL = tex("bar_trail"), SPENT = tex("bar_spent"), SHINE = tex("bar_shine"),
            HEART = tex("icon_heart"), BOLT = tex("icon_bolt"), BOLT_SPENT = tex("icon_bolt_spent"),
            GEM = tex("ornament_gem"), GEM_LIT = tex("ornament_gem_lit"), SETTING = tex("ornament_setting");

    private static final int W = 160, H = 52, MARGIN = 6;
    private static final int BAR_X = 44, HEALTH_Y = 18, STAMINA_Y = 31, BAR_W = 108, BAR_H = 12;
    private static final int FILL_X = BAR_X + 15, FILL_W = 93, FILL_H = 8;
    private static final int NAME_X = 42, NAME_Y = 6, NAME_W = 78;
    private static final int EMBLEM_X = 9, EMBLEM_Y = 11, EMBLEM_SIZE = 30;
    private static final int TEXT = 0xF2E8D8, TEXT_MUTED = 0xA89A88, TEXT_SPENT = 0xB8A890;
    private static final float CRITICAL = .25F, LOW_STAMINA = .2F;
    private static final long TRAIL_HOLD_MS = 450, FADE_IN_MS = 150, FADE_OUT_MS = 200;

    private static WeakReference<LivingEntity> shown = new WeakReference<>(null);
    private static int shownId = Integer.MIN_VALUE;
    private static float health, healthTrail, lastHealth, stamina;
    private static long trailHoldUntil, lastFrame;
    private static float fade;

    static {
        register(dev.zsskayr.merlins_inferno.registry.ModEntityTypes.HYDE.get(), new Species(tex("emblem/hyde"), CRIMSON));
    }

    private MountHud() {}

    private static ResourceLocation tex(String name) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/mount_hud/" + name + ".png");
    }

    public static void register(EntityType<?> type, Species species) { SPECIES.put(type, species); }

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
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
        draw(graphics, mc, mount, now, (float) (MountHudConfig.OPACITY.get() * fade));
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

    private static void draw(GuiGraphics graphics, Minecraft mc, LivingEntity mount, long now, float alpha) {
        MountVitals vitals = (MountVitals) mount;
        double guiScale = mc.getWindow().getGuiScale();
        // Every texel stays a whole number of screen pixels, whatever GUI scale and HUD scale are combined.
        float scale = (float) (Math.max(1, Math.round(guiScale * MountHudConfig.SCALE.get())) / guiScale);
        float width = W * scale, height = H * scale;
        int gw = graphics.guiWidth(), gh = graphics.guiHeight();
        float x = gw - MARGIN - width, y = gh - MARGIN - height;
        // On a narrow GUI the corner reaches under the hotbar: sit above it instead.
        int hotbarRight = gw / 2 + 91 + 32;
        if (mc.player.getMainArm() == HumanoidArm.LEFT && !mc.player.getOffhandItem().isEmpty()) hotbarRight += 29;
        if (x < hotbarRight) y = Math.min(y, gh - 24 - height);
        x = Mth.clamp(x + MountHudConfig.OFFSET_X.get(), 0, Math.max(0, gw - width));
        y = Mth.clamp(y + MountHudConfig.OFFSET_Y.get(), 0, Math.max(0, gh - height));
        x = (float) (Math.round(x * guiScale) / guiScale);
        y = (float) (Math.round(y * guiScale) / guiScale);

        float maxHealth = Math.max(1, mount.getMaxHealth());
        int maxStamina = Math.max(1, vitals.mountMaxStamina());
        float healthRatio = Mth.clamp(health / maxHealth, 0, 1);
        float trailRatio = Mth.clamp(healthTrail / maxHealth, 0, 1);
        float staminaRatio = Mth.clamp(stamina / maxStamina, 0, 1);
        boolean critical = mount.getHealth() > 0 && mount.getHealth() / maxHealth <= CRITICAL;
        boolean exhausted = vitals.mountExhausted();
        boolean low = !exhausted && vitals.mountStamina() / (float) maxStamina <= LOW_STAMINA;
        float t = now / 1000F;

        graphics.pose().pushPose();
        graphics.pose().translate(x, y, 0);
        graphics.pose().scale(scale, scale, 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        tint(1, alpha);
        blit(graphics, FRAME, 0, 0, W, H);

        // health
        blit(graphics, TRACK, BAR_X, HEALTH_Y, BAR_W, BAR_H);
        fill(graphics, TRAIL, HEALTH_Y, trailRatio);
        fill(graphics, HEALTH, HEALTH_Y, healthRatio);
        if (critical) shine(graphics, HEALTH_Y, healthRatio, alpha * .32F * pulse(t, 1.4F));
        blit(graphics, HEART, BAR_X + 3, HEALTH_Y + 2, 8, 7);

        // stamina
        blit(graphics, TRACK, BAR_X, STAMINA_Y, BAR_W, BAR_H);
        fill(graphics, exhausted ? SPENT : STAMINA, STAMINA_Y, staminaRatio);
        if (low) shine(graphics, STAMINA_Y, staminaRatio, alpha * .4F * pulse(t, .9F));
        // exhausted: the bolt goes dull and flickers back, so the state reads at a glance without a flash
        boolean dull = exhausted && (t % 1.2F) < .85F;
        blit(graphics, dull ? BOLT_SPENT : BOLT, BAR_X + 3, STAMINA_Y + 1, 8, 9);

        blit(graphics, SETTING, 93, 43, 13, 7);
        blit(graphics, GEM, 96, 43, 7, 7);
        if (critical) {
            tint(1, alpha * pulse(t, 1.4F));
            blit(graphics, GEM_LIT, 96, 43, 7, 7);
            tint(1, alpha);
        }

        Species species = SPECIES.getOrDefault(mount.getType(), UNKNOWN);
        blit(graphics, species.background(), EMBLEM_X, EMBLEM_Y, EMBLEM_SIZE, EMBLEM_SIZE);
        if (species.emblem() != null) blit(graphics, species.emblem(), EMBLEM_X, EMBLEM_Y, EMBLEM_SIZE, EMBLEM_SIZE);
        blit(graphics, EMBLEM_FRAME, 0, 0, 48, 52);
        tint(1, 1);

        int textAlpha = Mth.clamp(Math.round(alpha * 255), 0, 255);
        if (textAlpha >= 8) {
            Font font = mc.font;
            drawName(graphics, font, mount, textAlpha);
            int center = FILL_X + FILL_W / 2 + 1;
            centered(graphics, font, Mth.ceil(Math.max(0, mount.getHealth())) + " / " + Math.round(maxHealth),
                    center, HEALTH_Y + 2, argb(textAlpha, TEXT));
            centered(graphics, font, vitals.mountStamina() + " / " + maxStamina,
                    center, STAMINA_Y + 2, argb(textAlpha, exhausted ? TEXT_SPENT : TEXT));
        }
        RenderSystem.disableBlend();
        graphics.pose().popPose();
    }

    /** "Name · Species"; an unnamed creature shows its species as the title. Long names are cut, never stretch the frame. */
    private static void drawName(GuiGraphics graphics, Font font, LivingEntity mount, int alpha) {
        String species = mount.getType().getDescription().getString();
        Component custom = mount.getCustomName();
        String name = custom == null ? "" : ChatFormatting.stripFormatting(custom.getString()).strip();
        if (name.isEmpty()) {
            graphics.drawString(font, ellipsize(font, species, NAME_W), NAME_X, NAME_Y, argb(alpha, TEXT), true);
            return;
        }
        Component tail = Component.literal(" · " + species).withStyle(ChatFormatting.ITALIC);
        int tailWidth = font.width(tail);
        if (font.width(name) + tailWidth <= NAME_W || NAME_W - tailWidth >= 40) {
            String cut = ellipsize(font, name, NAME_W - tailWidth);
            graphics.drawString(font, cut, NAME_X, NAME_Y, argb(alpha, TEXT), true);
            graphics.drawString(font, tail, NAME_X + font.width(cut), NAME_Y, argb(alpha * 3 / 4, TEXT_MUTED), true);
        } else {
            graphics.drawString(font, ellipsize(font, name, NAME_W), NAME_X, NAME_Y, argb(alpha, TEXT), true);
        }
    }

    private static String ellipsize(Font font, String text, int width) {
        if (font.width(text) <= width) return text;
        return font.plainSubstrByWidth(text, Math.max(0, width - font.width("…"))).stripTrailing() + "…";
    }

    private static void centered(GuiGraphics graphics, Font font, String text, int center, int y, int color) {
        graphics.drawString(font, text, center - font.width(text) / 2, y, color, true);
    }

    private static void fill(GuiGraphics graphics, ResourceLocation texture, int barY, float ratio) {
        int w = Math.round(FILL_W * ratio);
        if (w > 0) graphics.blit(texture, FILL_X, barY + 2, 0, 0, w, FILL_H, FILL_W, FILL_H);
    }

    private static void shine(GuiGraphics graphics, int barY, float ratio, float alpha) {
        if (alpha <= 0.01F) return;
        tint(1, alpha);
        fill(graphics, SHINE, barY, ratio);
        tint(1, alpha / Math.max(alpha, 1e-3F) * currentAlpha);
    }

    private static float currentAlpha = 1;

    private static void tint(float brightness, float alpha) {
        currentAlpha = alpha;
        RenderSystem.setShaderColor(brightness, brightness, brightness, alpha);
    }

    private static void blit(GuiGraphics graphics, ResourceLocation texture, int x, int y, int w, int h) {
        graphics.blit(texture, x, y, 0, 0, w, h, w, h);
    }

    private static float pulse(float seconds, float period) {
        return .5F + .5F * Mth.sin(seconds * Mth.TWO_PI / period);
    }

    private static int argb(int alpha, int rgb) { return alpha << 24 | rgb; }
}
