package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.network.HydeInputPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class HydeControls {
    public enum Mounted implements IKeyConflictContext {
        INSTANCE;
        @Override public boolean isActive() {
            Minecraft mc = Minecraft.getInstance();
            return mc.player != null && mc.player.getVehicle() instanceof HydeEntity
                    && mc.screen == null && mc.isWindowActive();
        }
        @Override public boolean conflicts(IKeyConflictContext other) {
            // NeoForge suppresses unmodified bindings while Ctrl, Shift or Alt is held
            // unless the context participates in IN_GAME. These keys are controls themselves.
            return other == this || other == KeyConflictContext.IN_GAME;
        }
    }

    public static final KeyMapping DISMOUNT = key("dismount", GLFW.GLFW_KEY_R);
    public static final KeyMapping DRIFT = key("drift", GLFW.GLFW_KEY_LEFT_SHIFT);
    public static final KeyMapping SPRINT = key("sprint", GLFW.GLFW_KEY_LEFT_CONTROL);
    public static final KeyMapping WALK = key("walk", GLFW.GLFW_KEY_LEFT_SHIFT);
    public static final KeyMapping BRAKE = key("brake", GLFW.GLFW_KEY_LEFT_ALT);
    public static final KeyMapping BITE = new KeyMapping("key.merlins_inferno.hyde_bite", Mounted.INSTANCE,
            InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_LEFT, "key.categories.merlins_inferno.hyde");
    public static final KeyMapping FREE_LOOK = new KeyMapping("key.merlins_inferno.hyde_free_look", Mounted.INSTANCE,
            InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_RIGHT, "key.categories.merlins_inferno.hyde");
    public static final KeyMapping GLIDE = key("glide", GLFW.GLFW_KEY_UNKNOWN);
    public static final KeyMapping CHARGE = key("charge", GLFW.GLFW_KEY_UNKNOWN);
    public static final KeyMapping CHASE = key("chase", GLFW.GLFW_KEY_F7);
    private static final KeyMapping[] KEYS = {DISMOUNT, DRIFT, SPRINT, WALK, BRAKE, BITE, FREE_LOOK, GLIDE, CHARGE, CHASE};
    private static final int HOLD_TICKS = 10;
    private static int heldTicks;
    private static HydeEntity mount;
    /** Ctrl held this long is a sprint; anything shorter is the tap that starts a run. */
    private static final int SPRINT_HOLD_TICKS = 4;
    private static int sprintTicks;
    private static boolean running;

    private HydeControls() {}
    private static KeyMapping key(String name, int code) {
        return new KeyMapping("key.merlins_inferno.hyde_" + name, Mounted.INSTANCE,
                InputConstants.Type.KEYSYM, code, "key.categories.merlins_inferno.hyde");
    }
    @SubscribeEvent static void register(RegisterKeyMappingsEvent event) {
        for (KeyMapping key : KEYS) event.register(key);
    }

    @SubscribeEvent static void movement(MovementInputUpdateEvent event) {
        if (!(event.getEntity().getVehicle() instanceof HydeEntity hyde)) return;
        if (mount != hyde) {
            heldTicks = 0;
            drainClicks(Minecraft.getInstance().options.keyJump);
        }
        mount = hyde;
        heldTicks = DISMOUNT.isDown() ? Math.min(HOLD_TICKS, heldTicks + 1) : 0;
        // Vanilla sends this bit to the server in the passenger input packet.
        event.getInput().shiftKeyDown = heldTicks == HOLD_TICKS;
    }

    private static boolean drainClicks(KeyMapping key) {
        boolean pressed = false;
        while (key.consumeClick()) pressed = true;
        return pressed;
    }

    private static boolean sprintHeld(Minecraft mc) {
        if (SPRINT.isDown()) return true;
        // A press before mounting never reached the mounted key context. Respect custom bindings.
        var key = SPRINT.getKey();
        return !SPRINT.isUnbound() && key.getType() == InputConstants.Type.KEYSYM
                && SPRINT.isConflictContextAndModifierActive()
                && InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getValue());
    }

    @SubscribeEvent static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        boolean active = Mounted.INSTANCE.isActive();
        HydeChaseCamera.tick(mc, active && drainClicks(CHASE));
        if (!active && mount != null) {
            mount = null;
            heldTicks = 0;
            for (KeyMapping key : KEYS) {
                key.setDown(false);
                drainClicks(key);
            }
        }
        if (mc.player == null || !(mc.player.getVehicle() instanceof HydeEntity hyde)) return;
        // Open menus send neutral intent, so a held input cannot keep accelerating in the background.
        float forward = active ? (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0) : 0;
        float strafe = active ? (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0) : 0;
        hyde.motion().cameraStrafe(strafe);
        // A quick mouse click may begin and end between two ticks.
        boolean bite = drainClicks(BITE) || BITE.isDown();
        boolean jump = drainClicks(mc.options.keyJump) || mc.options.keyJump.isDown();
        // The run is latched by the key and lasts while moving forward; the sprint exists only while it is held.
        boolean held = sprintHeld(mc);
        boolean tapped = drainClicks(SPRINT) || held;
        boolean swimming = hyde.isInWater();
        sprintTicks = held && !swimming ? sprintTicks + 1 : 0;
        running = active && !swimming && forward > 0 && !BRAKE.isDown() && (running || tapped);
        boolean sprinting = swimming ? tapped : running && sprintTicks >= SPRINT_HOLD_TICKS;
        int flags = !active ? HydeInputBuffer.CANCEL : (sprinting ? 1 : 0) | (DRIFT.isDown() ? 2 : 0)
                | (BRAKE.isDown() ? 4 : 0) | (jump ? 8 : 0)
                | ((GLIDE.isUnbound() ? jump : drainClicks(GLIDE) || GLIDE.isDown()) ? 16 : 0)
                | (bite ? HydeInputBuffer.BITE : 0) | (CHARGE.isDown() ? HydeInputBuffer.CHARGE : 0)
                | (FREE_LOOK.isDown() ? HydeInputBuffer.FREE_LOOK : 0)
                | (running ? HydeInputBuffer.RUN : 0);
        // Walking is the trot pushed half way: 3 blocks a second. A run or a sprint ignores the key.
        float pace = WALK.isDown() && !running && !swimming ? .5F : 1F;
        PacketDistributor.sendToServer(new HydeInputPayload(forward * pace, strafe * pace, mc.player.getYRot(), flags));
    }
    @SubscribeEvent static void camera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getCamera().getEntity() != mc.player
                || !(mc.player.getVehicle() instanceof HydeEntity hyde)) return;
        HydeChaseCamera.updateZoom(event, hyde);
        float roll = HydeChaseCamera.roll(hyde, (float)event.getPartialTick(), event.getCamera().isDetached());
        event.setRoll(event.getRoll() + WingsBank.CAMERA_SIGN * roll);
    }

    @SubscribeEvent static void hud(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_debug"), (graphics, delta) -> {
            Minecraft mc = Minecraft.getInstance();
            if (mc.player == null || mc.options.hideGui || !(mc.player.getVehicle() instanceof HydeEntity hyde)) return;
            var label = Component.translatable("hud.merlins_inferno.hyde_prototype", hyde.movementState().name(),
                    String.format(java.util.Locale.ROOT, "%.1f", hyde.groundSpeed() * 20), hyde.stamina(), hyde.baseSprint());
            graphics.drawCenteredString(mc.font, label, graphics.guiWidth() / 2, graphics.guiHeight() - 75, 0xD4C7B5);
            if (heldTicks > 0 && mount == hyde) {
                int x = graphics.guiWidth() / 2 - 30, y = graphics.guiHeight() - 64;
                graphics.fill(x, y, x + 60, y + 3, 0xAA241E1A);
                graphics.fill(x, y, x + 60 * heldTicks / HOLD_TICKS, y + 3, 0xFFE4C18E);
            } else if (hyde.jumpStage() > 0) {
                int x = graphics.guiWidth() / 2 - 29, y = graphics.guiHeight() - 64;
                for (int i = 0; i < 3; i++, x += 20)
                    graphics.fill(x, y, x + 18, y + 3, i < hyde.jumpStage() ? 0xFFFFAA54 : 0xAA241E1A);
            }
        });
    }
}
