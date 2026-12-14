package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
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
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class HydeOrderWheel extends Screen {
    private static final Order[] SECTORS = {Order.FOLLOW, Order.GUARD, Order.STAY, Order.WANDER};
    private static final int[] X = {0, 55, 0, -55}, Y = {-59, 0, 59, 0};
    private static final ResourceLocation WHEEL = texture("orders/wheel"), HIGHLIGHT = texture("orders/highlight"),
            ICONS = texture("orders/icons"), ACTIVE = texture("orders/active");
    private final float[] intensity = new float[SECTORS.length];
    private long lastFrame = Util.getMillis();
    private static final String[] LABELS = {"Follow", "Guard", "Stay", "Wander"};
    private static final ResourceLocation FONT = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fell_rm");
    private static final long HOLD_MS = 350;
    private static Press pending;
    private final Press press;
    private final ResourceLocation face;

    private record Press(HydeEntity target, int button, long start) {
        boolean valid(Minecraft mc) {
            return mc.isWindowActive() && mc.player != null && target.level() == mc.level
                    && target.canReceiveOrder(mc.player);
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

    private static ResourceLocation texture(String path) {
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
            if (Util.getMillis() - click.start < HOLD_MS && click.valid(mc) && !reserved(mc) && mc.gameMode != null) {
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
        pending = reserved(mc) ? null : new Press(hyde, event.getButton(), Util.getMillis());
        event.setCanceled(true);
    }

    @SubscribeEvent
    static void tickPress(ClientTickEvent.Post event) {
        if (pending == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !pending.valid(mc) || reserved(mc)
                || GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), pending.button) != GLFW.GLFW_PRESS) {
            pending = null;
        } else if (Util.getMillis() - pending.start >= HOLD_MS) {
            Press held = pending;
            pending = null;
            mc.setScreen(new HydeOrderWheel(held));
        }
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
        if (button != press.button) return false;
        int i = selection(x, y);
        if (i >= 0 && SECTORS[i].available(press.target.friendship())) press.send(minecraft, SECTORS[i].ordinal());
        onClose();
        return true;
    }

    private static void pointer(GuiGraphics g, ResourceLocation image, int sector, int height) {
        g.pose().pushPose();
        g.pose().mulPose(Axis.ZP.rotationDegrees(90 * sector));
        g.blit(image, -112, -112, 0, 0, 224, height, 224, height);
        g.pose().popPose();
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        int selected = selection(mouseX, mouseY);
        Friendship stage = press.target.friendship();
        Order active = press.target.activeOrder();
        long now = Util.getMillis();
        float step = Math.clamp((now - lastFrame) / 100F, 0F, 1F);
        lastFrame = now;
        var pose = g.pose();
        pose.pushPose();
        pose.translate(width / 2, height / 2, 0);
        pose.scale(scale(), scale(), 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        g.blit(WHEEL, -112, -112, 0, 0, 224, 224, 224, 224);
        g.blit(face, -27, -27, 54, 54, 0, 0, 64, 64, 64, 64);
        for (int i = 0; i < SECTORS.length; i++) {
            boolean hover = i == selected && SECTORS[i].available(stage);
            intensity[i] = Math.clamp(intensity[i] + (hover ? step : -step), 0F, 1F);
            if (intensity[i] == 0) continue;
            int color = accent(SECTORS[i]);
            RenderSystem.setShaderColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F,
                    (color & 255) / 255F, intensity[i]);
            pointer(g, HIGHLIGHT, i, 112);
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        for (int i = 0; i < SECTORS.length; i++) {
            if (SECTORS[i] == active) pointer(g, ACTIVE, i, 224);
        }
        for (int i = 0; i < SECTORS.length; i++) {
            int color = commandColor(i, stage);
            RenderSystem.setShaderColor((color >> 16 & 255) / 255F, (color >> 8 & 255) / 255F, (color & 255) / 255F, 1);
            // The banner has a narrower silhouette. Align the bottom of each sprite above its label.
            int size = SECTORS[i] == Order.GUARD ? 22 : 20;
            g.blit(ICONS, X[i] - size / 2, Y[i] + 3 - size, size, size,
                    24 * i + 4, 3, 16, 16, 96, 24);
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
        for (int i = 0; i < SECTORS.length; i++) {
            Component text = Component.literal(LABELS[i]).withStyle(s -> s.withFont(FONT));
            pose.pushPose();
            pose.translate(X[i], Y[i] + 16, 0);
            float zoom = Math.min(.81F, 48F / Math.max(1, font.width(text)));
            pose.scale(zoom, zoom, 1);
            g.drawString(font, text, -font.width(text) / 2, -7, commandColor(i, stage), true);
            pose.popPose();
        }
        if (selected >= 0 && !SECTORS[selected].available(stage)) {
            Component hint = Component.translatable("gui.merlins_inferno.orders.locked").withStyle(s -> s.withFont(FONT));
            pose.scale(.55F, .55F, 1);
            g.drawString(font, hint, 100 - font.width(hint) / 2, 42, 0xffbdbdbd, true);
        }
        pose.popPose();
    }

    private static int accent(Order order) {
        return switch (order) {
            case FOLLOW -> 0xff94d6a2;
            case GUARD -> 0xffee8776;
            case STAY -> 0xfff2bc61;
            case WANDER -> 0xff87beeb;
        };
    }

    private int commandColor(int i, Friendship stage) {
        if (!SECTORS[i].available(stage)) return 0xff888888;
        float t = intensity[i];
        int bright = FastColor.ARGB32.lerp(.18F, accent(SECTORS[i]), 0xffffffff);
        return FastColor.ARGB32.lerp(t * t * (3 - 2 * t), 0xffcccccc, bright);
    }
}
