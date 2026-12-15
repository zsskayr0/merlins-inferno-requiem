package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePack;
import dev.zsskayr.merlins_inferno.network.HydePackPayload;
import dev.zsskayr.merlins_inferno.network.HydeOrderPayload;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FastColor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class HydeOrderWheel extends Screen {
    static final Order[] SECTORS = {Order.FOLLOW, Order.GUARD, Order.STAY, Order.WANDER};
    private static final int[] X = {0, 55, 0, -55}, Y = {-59, 0, 59, 0};
    private static final ResourceLocation WHEEL = texture("orders/wheel"), HIGHLIGHT = texture("orders/highlight"),
            ICONS = texture("orders/icons");
    private final CompassMotion motion = new CompassMotion(Util.getMillis());
    private static HydeOrderWheel departing;
    private static final String[] LABELS = {"Follow", "Guard", "Stay", "Wander"};
    private static final ResourceLocation FONT = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fell_rm");
    private static Press pending;
    private final Press press;
    private final ResourceLocation face;

    /** A pack press comes from the saddle: the order goes to the Hydes around the ridden one. */
    private record Press(HydeEntity target, int button, long start, boolean pack, boolean shift) {
        boolean valid(Minecraft mc) {
            return mc.isWindowActive() && mc.player != null && target.level() == mc.level
                    && (pack ? target.isAlive() && mc.player.getVehicle() == target : target.canReceiveOrder(mc.player));
        }

        void send(Minecraft mc, int choice) {
            if (!valid(mc)) return;
            PacketDistributor.sendToServer(new HydeOrderPayload(target.getId(), choice));
            mc.player.swing(InteractionHand.MAIN_HAND);
        }
    }

    private HydeOrderWheel(Press press) {
        super(press.target.getDisplayName());
        this.press = press;
        face = texture("portrait/hyde/" + press.target.phenotype().id());
    }

    static ResourceLocation texture(String path) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/mount_hud/" + path + ".png");
    }

    private static boolean reserved(Minecraft mc) {
        return mc.options.keyShift.isDown() || Screen.hasShiftDown()
                || (mc.player != null && mc.player.isSecondaryUseActive());
    }

    @SubscribeEvent
    static void button(InputEvent.MouseButton.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null) return;
        if (event.getAction() == GLFW.GLFW_RELEASE && pending != null && event.getButton() == pending.button) {
            Press click = pending;
            pending = null;
            if (Util.getMillis() - click.start < CompassMotion.HOLD_MS && click.valid(mc) && mc.gameMode != null) {
                if (click.shift) {
                    int at = java.util.Arrays.asList(SECTORS).indexOf(click.target.activeOrder());
                    do { at = (at + 1) % SECTORS.length; }
                    while (!SECTORS[at].available(click.target.friendship()));
                    click.send(mc, SECTORS[at].ordinal());
                    return;
                }
                if (reserved(mc)) return;
                var result = mc.gameMode.interact(mc.player, click.target, InteractionHand.MAIN_HAND);
                if (result.shouldSwing()) mc.player.swing(InteractionHand.MAIN_HAND);
            }
            return;
        }
        if (event.getAction() != GLFW.GLFW_PRESS || !mc.options.keyUse.matchesMouse(event.getButton())
                || mc.player == null || mc.player.isUsingItem() || !mc.mouseHandler.isMouseGrabbed()
                || !(mc.hitResult instanceof EntityHitResult hit && hit.getEntity() instanceof HydeEntity hyde)
                || !hyde.canReceiveOrder(mc.player)) return;
        // Defer mounting until release so holding use cannot mount before the wheel opens.
        pending = new Press(hyde, event.getButton(), Util.getMillis(), false, reserved(mc));
        event.setCanceled(true);
    }

    @SubscribeEvent
    static void tickPress(RenderFrameEvent.Pre event) {
        if (departing != null && departing.motion.finished(Util.getMillis())) departing = null;
        if (pending == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !pending.valid(mc)
                || GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), pending.button) != GLFW.GLFW_PRESS) {
            pending = null;
        } else if (Util.getMillis() - pending.start >= CompassMotion.HOLD_MS) {
            Press held = pending;
            pending = null;
            departing = null;
            mc.setScreen(new HydeOrderWheel(held));
        }
    }

    static boolean packOpen(Minecraft mc) {
        return mc.screen instanceof HydeOrderWheel wheel && wheel.press.pack;
    }

    /** Shift and the inventory key in the saddle, with a Hyde near enough to hear, open the wheel instead. */
    @SubscribeEvent
    static void packKey(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null || !(mc.player.getVehicle() instanceof HydeEntity hyde)
                || !hyde.mayRide(mc.player) || !Screen.hasShiftDown()
                || HydePackPayload.received.stream().noneMatch(entry -> entry.distance() <= HydePack.RANGE)) return;
        boolean pressed = false;
        while (mc.options.keyInventory.consumeClick()) pressed = true;
        if (!pressed) return;
        departing = null;
        mc.setScreen(new HydeOrderWheel(new Press(hyde, -1, Util.getMillis(), true, false)));
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (!press.pack && button == GLFW.GLFW_MOUSE_BUTTON_LEFT && press.valid(minecraft)) {
            PacketDistributor.sendToServer(new dev.zsskayr.merlins_inferno.network.ProfileRequest(press.target.getUUID(), 0, ""));
            minecraft.setScreen(null);
            return true;
        }
        if (!press.pack) return super.mouseClicked(x, y, button);
        int i = selection(x, y);
        if (i >= 0) press.send(minecraft, SECTORS[i].ordinal());
        onClose();
        return true;
    }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if (press.pack && minecraft.options.keyInventory.matches(key, scan)) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        if (!press.valid(minecraft)) onClose();
    }

    private float scale() { return Math.min(1F, Math.min(width, height) / 224F); }

    private int selection(double x, double y) {
        return MountHudLayout.orderSector(x - width / 2, y - height / 2, scale());
    }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (press.pack || button != press.button) return false;
        int i = selection(x, y);
        if (i >= 0 && SECTORS[i].available(press.target.friendship())) press.send(minecraft, SECTORS[i].ordinal());
        onClose();
        return true;
    }

    @Override public void onClose() {
        if (press.valid(minecraft)) {
            motion.close(Util.getMillis());
            departing = this;
        }
        super.onClose();
    }

    // Release the cursor immediately. Only the visual tail remains on the HUD.
    @SubscribeEvent
    static void drawExit(RenderGuiEvent.Post event) {
        if (departing == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.level != departing.press.target.level() || mc.options.hideGui) {
            departing = null;
            return;
        }
        departing.draw(event.getGuiGraphics(), -1, Util.getMillis());
    }

    private static void pointer(GuiGraphics g, ResourceLocation image, float sector, int height) {
        g.pose().pushPose();
        g.pose().mulPose(Axis.ZP.rotationDegrees(90 * sector));
        g.blit(image, -112, -112, 0, 0, 224, height, 224, height);
        g.pose().popPose();
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        draw(g, selection(mouseX, mouseY), Util.getMillis());
    }

    private void draw(GuiGraphics g, int selected, long now) {
        // Each packmate answers by its own trust, and they may not agree on one current order.
        Friendship stage = press.pack ? Friendship.BONDED : press.target.friendship();
        Order active = press.pack ? null : press.target.activeOrder();
        int hover = selected >= 0 && SECTORS[selected].available(stage) ? selected : -1;
        motion.update(now, hover, hover < 0 ? 0 : accent(SECTORS[hover]));
        float ring = motion.expansion();
        float opacity = motion.labels();
        var pose = g.pose();
        pose.pushPose();
        pose.translate(width / 2, height / 2, 0);
        pose.scale(scale(), scale(), 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        pose.pushPose();
        float radius = .27F + .73F * ring;
        pose.scale(radius, radius, 1);
        RenderSystem.setShaderColor(1, 1, 1, ring);
        g.blit(WHEEL, -112, -112, 0, 0, 224, 224, 224, 224);
        if (motion.hover() > 0 && opacity > 0) {
            int color = motion.tint();
            RenderSystem.setShaderColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F,
                    (color & 255) / 255F, motion.hover() * opacity);
            pointer(g, HIGHLIGHT, motion.turns(), 112);
        }
        pose.popPose();
        RenderSystem.setShaderColor(1, 1, 1, motion.portrait());
        g.blit(face, -27, -27, 54, 54, 0, 0, 64, 64, 64, 64);
        RenderSystem.setShaderColor(1, 1, 1, opacity);
        for (int i = 0; i < SECTORS.length; i++) {
            if (SECTORS[i] != active) continue;
            g.pose().pushPose();
            g.pose().mulPose(Axis.ZP.rotationDegrees(90 * i));
            for (int y = -4; y <= 4; y++) {
                int w = 4 - Math.abs(y);
                g.fill(-w, y - 96, w + 1, y - 95, 0xff16161b);
                if (w > 0) g.fill(1 - w, y - 96, w, y - 95, accent(active));
            }
            g.pose().popPose();
        }
        for (int i = 0; i < SECTORS.length; i++) {
            int color = commandColor(i, stage);
            RenderSystem.setShaderColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, opacity);
            // The banner has a narrower silhouette. Align the bottom of each sprite above its label.
            int size = SECTORS[i] == Order.GUARD ? 22 : 20;
            g.blit(ICONS, X[i] - size / 2, Y[i] + 3 - size, size, size,
                    24 * i + 4, 3, 16, 16, 96, 24);
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
        int alpha = Math.round(255 * opacity);
        if (alpha < 4) {
            pose.popPose();
            return;
        }
        for (int i = 0; i < SECTORS.length; i++) {
            Component text = Component.literal(LABELS[i]).withStyle(s -> s.withFont(FONT));
            pose.pushPose();
            pose.translate(X[i], Y[i] + 16, 0);
            float zoom = Math.min(.81F, 48F / Math.max(1, font.width(text)));
            pose.scale(zoom, zoom, 1);
            g.drawString(font, text, -font.width(text) / 2, -7, FastColor.ARGB32.color(alpha, commandColor(i, stage)), true);
            pose.popPose();
        }
        if (!press.pack) {
            pose.pushPose();
            pose.translate(0, 26, 0);
            pose.scale(.54F, .54F, 1);
            Component inspect = Component.literal("LMB · Inspect").withStyle(s -> s.withFont(FONT));
            g.drawString(font, inspect, -font.width(inspect) / 2, -5, FastColor.ARGB32.color(alpha, 0xffdedede), true);
            pose.popPose();
        }
        if (selected >= 0 && !SECTORS[selected].available(stage)) {
            Component hint = Component.translatable("gui.merlins_inferno.orders.locked").withStyle(s -> s.withFont(FONT));
            pose.scale(.55F, .55F, 1);
            g.drawString(font, hint, 100 - font.width(hint) / 2, 42, FastColor.ARGB32.color(alpha, 0xffbdbdbd), true);
        }
        pose.popPose();
    }

    static int accent(Order order) {
        return switch (order) {
            case FOLLOW -> 0xff94d6a2;
            case GUARD -> 0xffee8776;
            case STAY -> 0xfff2bc61;
            case WANDER -> 0xff87beeb;
        };
    }

    private int commandColor(int i, Friendship stage) {
        if (!SECTORS[i].available(stage)) return 0xff888888;
        float t = motion.emphasis(i);
        int bright = FastColor.ARGB32.lerp(.18F, accent(SECTORS[i]), 0xffffffff);
        return FastColor.ARGB32.lerp(t, 0xffcccccc, bright);
    }
}
