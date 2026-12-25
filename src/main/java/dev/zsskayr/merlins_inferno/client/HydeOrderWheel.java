package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.network.PartyPayload;
import dev.zsskayr.merlins_inferno.network.WyvernCallPayload;
import dev.zsskayr.merlins_inferno.network.HydeOrderPayload;
import dev.zsskayr.merlins_inferno.network.ProfileRequest;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import java.util.Locale;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.FastColor;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.EntityHitResult;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.InputEvent;
import net.neoforged.neoforge.entity.PartEntity;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

/**
 * The orders for a creature: its own page and banner in the middle, and a swallow-tailed banner for each order to its
 * sides, grey until the mouse is on it. The order in force keeps its colour and a wax seal. Holding use opens it, and it
 * stays open: a click on a banner gives its order, one on the page opens the profile, one beside them closes it.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class HydeOrderWheel extends Screen {
    static final Order[] SECTORS = {Order.FOLLOW, Order.GUARD, Order.STAY, Order.WANDER};
    /** Each order's left edge from the middle: wander and stay to one side, follow and guard to the other. */
    static final int[] X = {44, 104, -99, -159};
    static final int BANNER_W = 55, BANNER_H = 104;
    static final int TOP = -50;
    private static final int SHEET_W = 4 * BANNER_W, SHEET_H = 2 * BANNER_H;
    private static final int LIT = 0xf2efe9, UNLIT = 0x96908a;
    private static final ResourceLocation BANNERS = texture("orders/banners"),
            TAG = texture("orders/tag"), SEAL = texture("orders/seal"), ICONS = texture("orders/icons");
    private final OrderBoardMotion motion = new OrderBoardMotion();
    /** The order just given, which takes the seal at once, and the banner the mouse was last on. */
    private int given = -1, over = -1;
    private static HydeOrderWheel departing;
    private static final ResourceLocation FONT = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fell_rm");
    /** The button under the banners that sends all who follow home. */
    private static final int[] SEND = {-46, HomeSlip.TOP, 92, 15};
    private static Press pending;
    private final Press press;
    /** A wyvern's home, under the banners; null for the others. */
    private final HomeSlip home;

    /** {@code hit} is what the hand is on: the animal, or its neck, a wing or its tail. A pack press comes from the saddle: the order goes to all of theirs around the ridden one. */
    private record Press(CreatureMount target, Entity hit, int button, long start, boolean pack) {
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
        home = !press.pack && press.target instanceof CreatureMount mount ? new HomeSlip(mount) : null;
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
            if (Util.getMillis() - click.start < OrderBoardMotion.HOLD_MS && click.valid(mc) && mc.gameMode != null) {
                if (reserved(mc)) return;
                var result = mc.gameMode.interact(mc.player, click.hit, InteractionHand.MAIN_HAND);
                if (result.shouldSwing()) mc.player.swing(InteractionHand.MAIN_HAND);
            }
            return;
        }
        if (event.getAction() != GLFW.GLFW_PRESS || !mc.options.keyUse.matchesMouse(event.getButton())
                || mc.player == null || mc.player.isUsingItem() || !mc.mouseHandler.isMouseGrabbed()
                || !(mc.hitResult instanceof EntityHitResult hit && beast(hit.getEntity()) instanceof CreatureMount hyde)
                || !hyde.canReceiveOrder(mc.player) || reserved(mc) && !mc.player.getMainHandItem().isEmpty()) return;
        event.setCanceled(true);
        if (reserved(mc)) {
            inspect(hyde);
            mc.player.swing(InteractionHand.MAIN_HAND);
            return;
        }
        // Defer mounting until release so holding use cannot mount before the wheel opens.
        pending = new Press(hyde, hit.getEntity(), event.getButton(), Util.getMillis(), false);
    }

    /** The whole animal, when what was hit is a part of one. */
    static Entity beast(Entity hit) { return hit instanceof PartEntity<?> part ? part.getParent() : hit; }

    private static void inspect(CreatureMount hyde) {
        PacketDistributor.sendToServer(new ProfileRequest(hyde.getUUID(), 0, ""));
    }

    @SubscribeEvent
    static void tickPress(RenderFrameEvent.Pre event) {
        if (departing != null && departing.motion.finished()) departing = null;
        if (pending == null) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || !pending.valid(mc)
                || GLFW.glfwGetMouseButton(mc.getWindow().getWindow(), pending.button) != GLFW.GLFW_PRESS) {
            pending = null;
        } else if (Util.getMillis() - pending.start >= OrderBoardMotion.HOLD_MS) {
            Press held = pending;
            pending = null;
            open(mc, held);
        }
    }

    static boolean packOpen(Minecraft mc) {
        return mc.screen instanceof HydeOrderWheel wheel && wheel.press.pack;
    }

    /** Shift and the inventory key in the saddle, with one of theirs near enough to hear, open the wheel instead. */
    @SubscribeEvent
    static void packKey(ClientTickEvent.Pre event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.screen != null || mc.player == null || !(mc.player.getVehicle() instanceof CreatureMount hyde)
                || !hyde.steeredBy(mc.player) || !hyde.mayRide(mc.player)) return;
        // Either way in: the orders key by itself, or Shift and the inventory key.
        boolean own = false, pressed = false;
        while (HydeControls.ORDERS.consumeClick()) own = pressed = true;
        // In the saddle the orders key is only that: on the key that drops what is held, nothing is dropped.
        if (HydeControls.ORDERS.same(mc.options.keyDrop)) while (mc.options.keyDrop.consumeClick()) { }
        boolean heard = PartyPayload.received.stream().anyMatch(PartyPayload.Entry::hears);
        if (heard && Screen.hasShiftDown()) while (mc.options.keyInventory.consumeClick()) pressed = true;
        if (!pressed) return;
        if (!heard) {
            // The key did work: there is simply nobody to order.
            if (own) mc.player.displayClientMessage(Component.translatable("message.merlins_inferno.mount.no_pack"), true);
            return;
        }
        open(mc, new Press(hyde, hyde, -1, Util.getMillis(), true));
    }

    private static void open(Minecraft mc, Press press) {
        departing = null;
        mc.setScreen(new HydeOrderWheel(press));
        sound(SoundEvents.BOOK_PAGE_TURN, 1.1F, .8F);
    }

    private static void sound(SoundEvent sound, float pitch, float volume) {
        Minecraft.getInstance().getSoundManager().play(SimpleSoundInstance.forUI(sound, pitch, volume));
    }

    @Override public boolean mouseClicked(double x, double y, int button) {
        if (button != GLFW.GLFW_MOUSE_BUTTON_LEFT) {
            onClose();
            return true;
        }
        if (home != null && HomeSlip.on(slipX(x), slipY(y))) {
            if (press.valid(minecraft) && home.sent(slipX(x), slipY(y))) {
                sound(SoundEvents.BOOK_PUT, 1.15F, .9F);
                onClose();
            } else if (press.valid(minecraft) && home.clicked(slipX(x), slipY(y))) sound(SoundEvents.BOOK_PAGE_TURN, 1.45F, .5F);
            return true;
        }
        if (sends() && HomeSlip.over(SEND, (x - width / 2) / scale(), (y - height / 2) / scale())) {
            PacketDistributor.sendToServer(WyvernCallPayload.home(null));
            sound(SoundEvents.BOOK_PUT, 1.15F, .9F);
            onClose();
            return true;
        }
        int i = selection(x, y);
        if (i >= 0) {
            if (!press.pack && !SECTORS[i].available(press.target.friendship())) return true;
            give(i);
        } else if (!press.pack && press.valid(minecraft) && MountHudLayout.page((x - width / 2) / scale(), (y - height / 2) / scale())) {
            inspect(press.target);
            minecraft.setScreen(null);
            return true;
        }
        onClose();
        return true;
    }
    @Override public boolean mouseDragged(double x, double y, int button, double dx, double dy) {
        if (home != null && home.dragged(slipX(x))) sound(SoundEvents.BOOK_PAGE_TURN, 1.7F, .25F);
        return home != null;
    }
    @Override public boolean mouseScrolled(double x, double y, double across, double by) {
        if (home != null && home.scrolled(by)) sound(SoundEvents.BOOK_PAGE_TURN, 1.7F, .25F);
        return home != null;
    }
    /** From the saddle, with any that follow and hear: they can all be sent home. */
    private boolean sends() {
        return press.pack && PartyPayload.received.stream().anyMatch(one -> one.hears() && (one.member() || one.order() == Order.FOLLOW));
    }
    private double slipX(double x) { return (x - width / 2) / scale() + HomeSlip.W / 2.0; }
    private double slipY(double y) { return (y - height / 2) / scale() - HomeSlip.TOP; }

    @Override public boolean keyPressed(int key, int scan, int modifiers) {
        if ((minecraft.options.keyInventory.matches(key, scan) || HydeControls.ORDERS.matches(key, scan))) {
            onClose();
            return true;
        }
        return super.keyPressed(key, scan, modifiers);
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override public void tick() {
        if (!press.valid(minecraft)) onClose();
    }

    /** The seal comes down on the order as it is given. */
    private void give(int i) {
        if (!press.valid(minecraft)) return;
        press.send(minecraft, SECTORS[i].ordinal());
        given = i;
        sound(SoundEvents.BOOK_PUT, 1.15F, .9F);
    }

    private float scale() { return Math.min(1F, Math.min(width / 344F, height / (press.pack ? 2 * (SEND[1] + SEND[3] + 4F) : home == null ? 220F : 2 * (HomeSlip.TOP + HomeSlip.H + 4F)))); }

    private int selection(double x, double y) { return MountHudLayout.order((x - width / 2) / scale(), (y - height / 2) / scale()); }

    @Override public boolean mouseReleased(double x, double y, int button) {
        if (home != null) home.released();
        return true; // it is not held open
    }

    @Override public void onClose() {
        if (press.valid(minecraft)) {
            motion.close();
            departing = this;
            if (given < 0) sound(SoundEvents.BOOK_PAGE_TURN, .9F, .5F);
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
        departing.draw(event.getGuiGraphics(), -1, -1, -1, Util.getMillis());
    }

    @Override public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        draw(g, selection(mouseX, mouseY), mouseX, mouseY, Util.getMillis());
    }

    private void draw(GuiGraphics g, int selected, int mouseX, int mouseY, long now) {
        // Each packmate answers by its own trust, and they may not agree on one current order.
        Friendship stage = press.pack ? Friendship.BONDED : press.target.friendship();
        Order active = press.pack ? null : press.target.activeOrder();
        int current = given;
        for (int i = 0; i < SECTORS.length && given < 0; i++) if (SECTORS[i] == active) current = i;
        boolean locked = selected >= 0 && !SECTORS[selected].available(stage);
        motion.update(now, PaperMotion.weight(), selected, locked, current);
        if (selected != over && !motion.closing()) {
            over = selected;
            // Each a little apart in pitch, as so many sheets of paper.
            if (selected >= 0) sound(SoundEvents.BOOK_PAGE_TURN, locked ? 1.2F : 1.55F + .07F * selected, locked ? .25F : .4F);
        }

        var pose = g.pose();
        pose.pushPose();
        pose.translate(width / 2, height / 2, 0);
        pose.scale(scale(), scale(), 1);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        // The raised one last, over its neighbours.
        for (int i = 0; i < SECTORS.length; i++) if (i != selected) banner(g, motion, i, X[i], TOP, i == current, !SECTORS[i].available(stage));
        if (selected >= 0) banner(g, motion, selected, X[selected], TOP, selected == current, locked);

        float in = motion.page(), page = in * in * (3 - 2 * in), below = 14 * (1 - PaperMotion.out(in));
        pose.pushPose();
        pose.translate(0, below, 0);
        var back = PaperPiece.ORDERS_BACK;
        if (back.present()) MountHud.shadow(g, back.texture, -38, -50, back.width, back.height, .27F * page);
        back.draw(g, -40, -52, 0, page);
        PaperPiece.ORDERS.draw(g, -39, -54, 0, page);
        RenderSystem.enableBlend();
        if (!press.pack) {
            Component inspect = MountHud.styled("LMB · Inspect", MountHud.ITALIC);
            MountHud.write(g, font, inspect, -font.width(inspect) * 8.5F / 32, 45, 8.5F, Math.round(255 * page), PaperArt.MUTED & 0xffffff);
        }
        pose.popPose();
        if (home != null) {
            pose.pushPose();
            pose.translate(-HomeSlip.W / 2F, HomeSlip.TOP + below, 0);
            home.draw(g, font, slipX(mouseX), slipY(mouseY), page);
            pose.popPose();
        }
        if (sends()) HomeSlip.button(g, font, "Send Party Home", SEND, HomeSlip.over(SEND, (mouseX - width / 2) / scale(), (mouseY - height / 2) / scale()), Math.round(255 * page));
        float drop = motion.beast();
        if (drop > 0) {
            pose.pushPose();
            pose.translate(0, -60 * (1 - MountHud.fall(drop)), 0);
            MountHud.beast(g, press.target, -27, -59, PaperMotion.unit(drop * 3));
            pose.popPose();
        }
        for (int i = 0; i < SECTORS.length; i++) {
            boolean closed = !SECTORS[i].available(stage);
            float shown = motion.name(i), size = closed ? 14 : 19;
            int alpha = Math.round(255 * shown);
            if (alpha < 4) continue;
            Component name = Component.translatable("gui.merlins_inferno.orders." + (closed ? "locked" : SECTORS[i].name().toLowerCase(Locale.ROOT)))
                    .withStyle(s -> s.withFont(FONT));
            pose.pushPose();
            pose.translate(0, 82 + 5 * (1 - shown), 0);
            pose.scale(size / 16, size / 16, 1);
            g.drawString(font, name, -font.width(name) / 2, -7, FastColor.ARGB32.color(alpha, closed ? 0xffbeb8b0 : accent(SECTORS[i])), true);
            pose.popPose();
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.disableBlend();
        pose.popPose();
    }

    /** One order's banner about its own middle, so it grows to all sides as it rises. */
    static void banner(GuiGraphics g, OrderBoardMotion motion, int i, int x, int y, boolean current, boolean locked) {
        float in = motion.dropped(i == 0 || i == 2), lift = motion.lift(i), heat = motion.heat(i), zoom = 1 + .12F * lift;
        if (in <= 0) return;
        // It drops into its place whole, as the creature's own does.
        float shown = PaperMotion.unit(in * 2.5F), seen = shown * (locked && !current ? .55F : 1);
        var pose = g.pose();
        pose.pushPose();
        pose.translate(x + BANNER_W / 2F, y + BANNER_H / 2F - 7 * lift - 30 * (1 - MountHud.fall(in)), 0);
        pose.scale(zoom, zoom, 1);
        pose.translate(-BANNER_W / 2F, -BANNER_H / 2F, 0);
        pose.pushPose();
        pose.translate(2 + 1.5F * lift, 3 + 3 * lift, 0);
        RenderSystem.setShaderColor(0, 0, 0, .34F * (.6F + .4F * heat) * seen);
        cloth(g, i, 0);
        pose.popPose();
        if (current) {
            RenderSystem.setShaderColor(1, 1, 1, shown);
            g.blit(TAG, 17, -8, 0, 0, 21, 14, 21, 14);
        }
        RenderSystem.setShaderColor(1, 1, 1, seen);
        if (heat < 1) cloth(g, i, BANNER_H);
        if (heat > 0) {
            RenderSystem.setShaderColor(1, 1, 1, heat * seen);
            cloth(g, i, 0);
        }
        int ink = FastColor.ARGB32.lerp(heat, 0xff000000 | UNLIT, 0xff000000 | LIT);
        pose.pushPose();
        pose.translate(11.5F, 22, 0);
        RenderSystem.setShaderColor((ink >> 16 & 255) / 255F, (ink >> 8 & 255) / 255F, (ink & 255) / 255F, seen);
        g.blit(ICONS, 0, 0, 32, 32, 24 * i + 4, 3, 16, 16, 96, 24);
        pose.popPose();
        RenderSystem.setShaderColor(1, 1, 1, shown);
        if (current) g.blit(SEAL, 22, -6, 0, 0, 12, 13, 12, 13);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        pose.popPose();
    }

    private static void cloth(GuiGraphics g, int i, int row) {
        g.blit(BANNERS, 0, 0, BANNER_W * i, row, BANNER_W, BANNER_H, SHEET_W, SHEET_H);
    }

    static int accent(Order order) {
        return switch (order) {
            case FOLLOW -> 0xff94d6a2;
            case GUARD -> 0xffee8776;
            case STAY -> 0xfff2bc61;
            case WANDER -> 0xff87beeb;
        };
    }
}
