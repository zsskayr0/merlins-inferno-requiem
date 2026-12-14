package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.entity.creature.MountVitals;
import dev.zsskayr.merlins_inferno.mixin.ChatLinesAccessor;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import java.lang.ref.WeakReference;
import java.util.EnumMap;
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
    private record Frame(ResourceLocation panel, ResourceLocation socket,
                         ResourceLocation ornament, ResourceLocation ring,
                         ResourceLocation jump, ResourceLocation charge) {
        Frame(String folder) {
            this(tex(folder + "/panel"), tex(folder + "/socket"),
                    tex(folder + "/ornament"), tex(folder + "/ring"),
                    tex(folder + "/jump_row"), tex(folder + "/charge_row"));
        }
    }

    private static final Map<EntityType<?>, Function<LivingEntity, ResourceLocation>> PORTRAITS = new HashMap<>();
    private static final Map<HydePhenotype, ResourceLocation> HYDE = new EnumMap<>(HydePhenotype.class);
    private static final Map<Friendship, Frame> FRAMES = new EnumMap<>(Friendship.class);
    private static final ResourceLocation HEALTH = tex("bars/health"), STAMINA = tex("bars/stamina"),
            HEALTH_EMPTY = tex("bars/health_empty"), STAMINA_EMPTY = tex("bars/stamina_empty");

    static {
        for (var coat : HydePhenotype.values()) HYDE.put(coat, tex("portrait/hyde/" + coat.id()));
        FRAMES.put(Friendship.UNEASY, new Frame("uneasy"));
    }

    private static final ResourceLocation JUMP = tex("bars/jump_fill"), CHARGE = tex("bars/charge_fill");
    private static final int FILL_X = 81, FILL_W = 84, FILL_H = 6;
    private static final int TEXT = 0xF2E6D0;
    private static final ResourceLocation ROMAN = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fell_rm");
    private static final ResourceLocation ITALIC = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fell_it");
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
        register(ModEntityTypes.HYDE.get(), HydeEntity.class,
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
        Frame frame = FRAMES.getOrDefault(vitals.friendship(), FRAMES.get(Friendship.UNEASY));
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
            blit(g, frame.panel(), 38, 6, 204, 64);
            blit(g, frame.socket(), 79, 36, 88, 10);
            blit(g, frame.socket(), 79, 51, 88, 10);
            blit(g, HEALTH_EMPTY, FILL_X, 38, FILL_W, FILL_H);
            blit(g, STAMINA_EMPTY, FILL_X, 53, FILL_W, FILL_H);
            if (healthTrail > health) {
                RenderSystem.setShaderColor(1, 1, 1, alpha * .38F);
                fill(g, HEALTH, 38, healthTrail / maxHealth);
                RenderSystem.setShaderColor(1, 1, 1, alpha);
            }
            fill(g, HEALTH, 38, health / maxHealth);
            if (vitals.mountExhausted()) RenderSystem.setShaderColor(.7F, .62F, .58F, alpha);
            fill(g, STAMINA, 53, stamina / maxStamina);
            RenderSystem.setShaderColor(1, 1, 1, alpha);
            blit(g, frame.ornament(), 78, 27, 96, 34);
            var portrait = PORTRAITS.get(mount.getType());
            if (portrait != null) blit(g, portrait.apply(mount), 6, 12, 64, 64);
            blit(g, frame.ring(), 0, 6, 76, 76);
            float jump = vitals.mountJumpProgress(), charge = vitals.mountChargeProgress();
            int chargeY = jump >= 0 ? 100 : 84;
            if (jump >= 0) action(g, frame.jump(), JUMP, 84, jump);
            if (charge >= 0) action(g, frame.charge(), CHARGE, chargeY, charge);
            RenderSystem.setShaderColor(1, 1, 1, 1);
            int opacity = Math.round(alpha * 255);
            if (opacity >= 8) {
                drawName(g, mc.font, mount, opacity);
                value(g, mc.font, Mth.ceil(mount.getHealth()), Math.round(maxHealth), 44, opacity);
                value(g, mc.font, vitals.mountStamina(), maxStamina, 59, opacity);
            }
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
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
        if (opacity < 4) return;
        g.pose().pushPose();
        g.pose().translate(x, baseline, 0);
        g.pose().scale(size / 16, size / 16, 1);
        g.drawString(font, text, 0, -7, argb(opacity, TEXT), false);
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
        Component amount = styled(Integer.toString(current), ROMAN);
        Component limit = styled(Integer.toString(max), ITALIC);
        // Reserve the same column for every reading, even when crossing a power of ten.
        float size = Math.min(12F, 12F * 3 / Integer.toString(max).length());
        size = Math.min(size, 16F * 16 / Math.max(1, font.width(amount)));
        float secondary = Math.min(10.6F, 16F * 18 / Math.max(1, font.width(limit)));
        Component slash = styled("/", ROMAN);
        label(g, font, amount, 190 - font.width(amount) * size / 16, baseline, size, opacity);
        label(g, font, slash, 193 - font.width(slash) * secondary / 32, baseline, secondary, Math.round(opacity * .6F));
        label(g, font, limit, 196, baseline, secondary, Math.round(opacity * .65F));
    }

    private static void action(GuiGraphics g, ResourceLocation row, ResourceLocation bar, int y, float progress) {
        blit(g, row, 16, y, 145, 14);
        int width = Mth.clamp(Math.round(progress * 108), 0, 108);
        if (width > 0) g.blit(bar, 45, y + 4, 0, 0, width, 6, 108, 6);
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
