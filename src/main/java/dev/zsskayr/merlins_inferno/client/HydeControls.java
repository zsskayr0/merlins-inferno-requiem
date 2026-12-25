package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCruise;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCruise.Gait;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import dev.zsskayr.merlins_inferno.network.HydeInputPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.network.chat.Component;
import java.util.Locale;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.MovementInputUpdateEvent;
import net.neoforged.neoforge.client.event.ViewportEvent;
import net.neoforged.neoforge.client.event.RegisterKeyMappingsEvent;
import net.neoforged.neoforge.client.settings.IKeyConflictContext;
import net.neoforged.neoforge.client.settings.KeyConflictContext;
import net.neoforged.neoforge.network.PacketDistributor;
import org.lwjgl.glfw.GLFW;

@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class HydeControls {
    /** Anybody on its back, the one who is only taken along on a wyvern as well. */
    public enum Aboard implements IKeyConflictContext {
        INSTANCE;
        @Override public boolean isActive() {
            Minecraft mc = Minecraft.getInstance();
            return mc.player != null && mc.player.getVehicle() instanceof CreatureMount
                    && mc.screen == null && mc.isWindowActive();
        }
        @Override public boolean conflicts(IKeyConflictContext other) {
            return other == this || other instanceof Mounted || other instanceof Species || other == KeyConflictContext.IN_GAME;
        }
    }

    public enum Mounted implements IKeyConflictContext {
        INSTANCE;
        @Override public boolean isActive() {
            var player = Minecraft.getInstance().player;
            return Aboard.INSTANCE.isActive() && !(player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity wyvern && wyvern.behind(player));
        }
        @Override public boolean conflicts(IKeyConflictContext other) {
            // NeoForge suppresses unmodified bindings while Ctrl, Shift or Alt is held
            // unless the context participates in IN_GAME. These keys are controls themselves.
            return other == this || other instanceof Species || other instanceof Aboard || other == KeyConflictContext.IN_GAME;
        }
    }

    /** Keys only one of them reads: the same button may serve each its own way. */
    public enum Species implements IKeyConflictContext {
        HYDE, WYVERN;
        @Override public boolean isActive() {
            Minecraft mc = Minecraft.getInstance();
            return Mounted.INSTANCE.isActive() && (this == HYDE ? mc.player.getVehicle() instanceof HydeEntity
                    : mc.player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity);
        }
        @Override public boolean conflicts(IKeyConflictContext other) {
            return other == this || other == Mounted.INSTANCE || other == Aboard.INSTANCE || other == KeyConflictContext.IN_GAME;
        }
    }

    /** The chase view also serves wing and halo flight, outside the saddle. */
    public enum Chasing implements IKeyConflictContext {
        INSTANCE;
        @Override public boolean isActive() {
            Minecraft mc = Minecraft.getInstance();
            return Aboard.INSTANCE.isActive() || mc.player != null && mc.screen == null && mc.isWindowActive()
                    && HydeChaseCamera.flying(mc.player);
        }
        @Override public boolean conflicts(IKeyConflictContext other) {
            return other == this || other == KeyConflictContext.IN_GAME;
        }
    }

    public static final KeyMapping DISMOUNT = key("dismount", GLFW.GLFW_KEY_R, Aboard.INSTANCE);
    public static final KeyMapping DRIFT = key("drift", GLFW.GLFW_KEY_LEFT_SHIFT, Species.HYDE);
    public static final KeyMapping SPRINT = key("sprint", GLFW.GLFW_KEY_LEFT_CONTROL);
    public static final KeyMapping WALK = key("walk", GLFW.GLFW_KEY_LEFT_SHIFT);
    public static final KeyMapping BRAKE = key("brake", GLFW.GLFW_KEY_LEFT_ALT);
    public static final KeyMapping BITE = new KeyMapping("key.merlins_inferno.hyde_bite", Mounted.INSTANCE,
            InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_LEFT, "key.categories.merlins_inferno.hyde");
    public static final KeyMapping FREE_LOOK = new KeyMapping("key.merlins_inferno.hyde_free_look", Mounted.INSTANCE,
            InputConstants.Type.MOUSE, GLFW.GLFW_MOUSE_BUTTON_RIGHT, "key.categories.merlins_inferno.hyde");
    public static final KeyMapping GLIDE = key("glide", GLFW.GLFW_KEY_UNKNOWN);
    public static final KeyMapping CHARGE = key("ram", GLFW.GLFW_KEY_V);
    public static final KeyMapping CRUISE = key("cruise", GLFW.GLFW_KEY_CAPS_LOCK);
    /** A wyvern's fire. */
    public static final KeyMapping BREATH = key("breath", GLFW.GLFW_KEY_B, Species.WYVERN);
    /** A key of its own for the order wheel in the saddle. Shift and the inventory key open it as well. */
    public static final KeyMapping ORDERS = key("orders", GLFW.GLFW_KEY_Q);
    public static final KeyMapping CHASE = new KeyMapping("key.merlins_inferno.hyde_chase", Chasing.INSTANCE,
            InputConstants.Type.KEYSYM, GLFW.GLFW_KEY_F7, "key.categories.merlins_inferno.hyde");
    private static final KeyMapping[] KEYS = {DISMOUNT, DRIFT, SPRINT, WALK, BRAKE, BITE, FREE_LOOK, GLIDE, CHARGE, CHASE, CRUISE, ORDERS, BREATH};
    public static final int HOLD_TICKS = 10;
    private static int heldTicks;
    private static CreatureMount mount;
    /** Ctrl held this long is a sprint; anything shorter is the tap that starts a run. */
    private static final int SPRINT_HOLD_TICKS = 4;
    private static int sprintTicks;
    private static boolean running;
    /** Kept while menus are open; only leaving the saddle, the key or braking ends it. */
    private static HydeCruise cruise;
    private static HydeEntity cruising;

    private HydeControls() {}
    /** Whether this is one of the saddle's own keys. */
    public static boolean mounted(KeyMapping key) { return key.getKeyConflictContext() instanceof Aboard || key.getKeyConflictContext() instanceof Mounted || key.getKeyConflictContext() instanceof Species; }
    private static KeyMapping key(String name, int code) { return key(name, code, Mounted.INSTANCE); }
    private static KeyMapping key(String name, int code, IKeyConflictContext context) {
        return new KeyMapping("key.merlins_inferno.hyde_" + name, context,
                InputConstants.Type.KEYSYM, code, "key.categories.merlins_inferno.hyde");
    }
    @SubscribeEvent static void register(RegisterKeyMappingsEvent event) {
        for (KeyMapping key : KEYS) event.register(key);
    }

    @SubscribeEvent static void movement(MovementInputUpdateEvent event) {
        if (!(event.getEntity().getVehicle() instanceof CreatureMount hyde)) return;
        if (mount != hyde) {
            heldTicks = 0;
            drainClicks(Minecraft.getInstance().options.keyJump);
        }
        mount = hyde;
        int before = heldTicks;
        heldTicks = DISMOUNT.isDown() ? Math.min(HOLD_TICKS, heldTicks + 1) : 0;
        // A tap on the key Epic Fight also uses for its mode switch is that switch; holding it still dismounts.
        if (before > 0 && before < HOLD_TICKS && heldTicks == 0 && Minecraft.getInstance().screen == null
                && net.neoforged.fml.ModList.get().isLoaded("epicfight")
                && dev.zsskayr.merlins_inferno.compat.epicfight.EpicFightModeCompat.sharesKey(DISMOUNT.getKey())) {
            dev.zsskayr.merlins_inferno.compat.epicfight.EpicFightModeCompat.toggle();
        }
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
        HydeChaseCamera.tick(mc, drainClicks(CHASE) && Chasing.INSTANCE.isActive());
        if (!Aboard.INSTANCE.isActive() && mount != null) {
            mount = null;
            heldTicks = 0;
            for (KeyMapping key : KEYS) {
                key.setDown(false);
                drainClicks(key);
            }
        }
        if (mc.player == null || mc.player.getVehicle() != cruising) cruise = null;
        if (mc.player != null && mc.player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity wyvern) {
            if (wyvern.behind(mc.player)) dev.zsskayr.merlins_inferno.client.wyvern.WyvernControls.left();
            else dev.zsskayr.merlins_inferno.client.wyvern.WyvernControls.tick(mc, wyvern, active);
            KrandalControls.left();
            return;
        }
        dev.zsskayr.merlins_inferno.client.wyvern.WyvernControls.left();
        // The Krandal reads the same keys its own way (KrandalControls); nothing below is the Hyde's any less.
        if (mc.player != null && mc.player.getVehicle() instanceof KrandalEntity krandal) {
            KrandalControls.tick(mc, krandal, active);
            return;
        }
        KrandalControls.left();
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
        boolean walking = WALK.isDown() && !running && !swimming;
        boolean charging = (drainClicks(CHARGE) || CHARGE.isDown()) && active;
        if (drainClicks(CRUISE) && active) {
            Gait gait = cruise != null ? null : charging ? Gait.CHARGE : sprinting ? Gait.SPRINT : running ? Gait.RUN
                    : forward > 0 ? walking ? Gait.WALK : Gait.TROT : coasting(hyde.movementState());
            cruise = gait == null ? null : new HydeCruise(gait);
            cruising = hyde;
            announce(mc, gait);
        } else if (cruise != null && active && (mc.options.keyDown.isDown() || BRAKE.isDown())) {
            cruise = null;
            announce(mc, null);
        }
        boolean run = running;
        // A menu does not interrupt the cruise: the Hyde keeps its pace while the profile or inventory is open.
        if (cruise != null) {
            Gait gait = cruise.tick(hyde.mountStamina(), hyde.mountExhausted());
            if (gait == null) {
                forward = strafe = 0;
                run = sprinting = charging = false;
            } else {
                forward = 1;
                run |= !swimming && gait.ordinal() >= Gait.RUN.ordinal();
                sprinting |= gait.ordinal() >= Gait.SPRINT.ordinal();
                charging |= gait == Gait.CHARGE;
                walking = gait == Gait.WALK && !run && !swimming;
            }
        }
        boolean cruiseOnly = !active && cruise != null;
        int flags = !active && !cruiseOnly ? HydeInputBuffer.CANCEL : (sprinting ? 1 : 0)
                | (active && DRIFT.isDown() ? 2 : 0) | (active && BRAKE.isDown() ? 4 : 0) | (active && jump ? 8 : 0)
                | (active && (GLIDE.isUnbound() ? jump : drainClicks(GLIDE) || GLIDE.isDown()) ? 16 : 0)
                | (active && bite ? HydeInputBuffer.BITE : 0) | (charging ? HydeInputBuffer.CHARGE : 0)
                | (active && FREE_LOOK.isDown() ? HydeInputBuffer.FREE_LOOK : 0)
                | (run ? HydeInputBuffer.RUN : 0);
        // Walking is the trot pushed half way: 3 blocks a second. A run or a sprint ignores the key.
        float pace = walking ? .5F : 1F;
        PacketDistributor.sendToServer(new HydeInputPayload(forward * pace, strafe * pace, mc.player.getYRot(), flags));
    }
    /** The pace still being carried when no movement key is down. */
    private static Gait coasting(HydeMovementState state) {
        return switch (state) {
            case WALK -> Gait.WALK;
            case TROT -> Gait.TROT;
            case RUN -> Gait.RUN;
            case SPRINT -> Gait.SPRINT;
            case CHARGE -> Gait.CHARGE;
            default -> null;
        };
    }

    private static void announce(Minecraft mc, Gait gait) {
        String key = "message.merlins_inferno.hyde.cruise_";
        MountNotice.say(gait == null ? Component.translatable(key + "off") : Component.translatable(key + "on",
                Component.translatable(key + gait.name().toLowerCase(Locale.ROOT))));
    }

    @SubscribeEvent static void camera(ViewportEvent.ComputeCameraAngles event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.player == null || event.getCamera().getEntity() != mc.player) return;
        if (mc.player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity wyvern) {
            HydeChaseCamera.updateZoom(event, wyvern);
            dev.zsskayr.merlins_inferno.client.wyvern.WyvernView.angles(event, wyvern);
            return;
        }
        // The Krandal's view never rolls with it, least of all through its roll: only the chase distance is kept.
        if (mc.player.getVehicle() instanceof KrandalEntity krandal) {
            HydeChaseCamera.updateZoom(event, krandal);
            // The view leans with it into a turn, a share of what the body does. Its roll never turns the view.
            float lean = net.minecraft.util.Mth.clamp(krandal.bank((float) event.getPartialTick()) * dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.VIEW_ROLL,
                    -dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.VIEW_ROLL_MOST, dev.zsskayr.merlins_inferno.entity.krandal.KrandalTuning.VIEW_ROLL_MOST);
            event.setRoll(event.getRoll() + WingsBank.CAMERA_SIGN * lean);
            return;
        }
        if (!(mc.player.getVehicle() instanceof HydeEntity hyde)) {
            HydeChaseCamera.updateZoom(event, mc.player);
            return;
        }
        HydeChaseCamera.updateZoom(event, hyde);
        float roll = HydeChaseCamera.roll(hyde, (float)event.getPartialTick(), event.getCamera().isDetached());
        event.setRoll(event.getRoll() + WingsBank.CAMERA_SIGN * roll);
        HydeView.tremble(event, hyde);
    }

    static float dismountProgress(CreatureMount hyde) {
        return mount == hyde && heldTicks > 0 ? heldTicks / (float) HOLD_TICKS : -1;
    }
}
