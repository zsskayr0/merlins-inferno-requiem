package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.platform.InputConstants;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCruise;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCruise.Gait;
import dev.zsskayr.merlins_inferno.client.wyvern.HydeTrip;
import dev.zsskayr.merlins_inferno.client.wyvern.HydeWhere;
import dev.zsskayr.merlins_inferno.client.wyvern.ReinHold;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeGround;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeInputBuffer;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeJourney;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeLocomotion;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeMovementState;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeWay;
import dev.zsskayr.merlins_inferno.network.HydeInputPayload;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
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
            return Aboard.INSTANCE.isActive() && !(player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity wyvern && wyvern.behind(player))
                    && !(player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.courser.CourserEntity courser && courser.behind(player));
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
    /** Its rider was running before they were on it; the jump that took them up is still held; and the ticks it sprints on for with no key but ahead, as long as a wyvern does. */
    private static boolean ran, leapt;
    private static int onward;
    private static final int ONWARD = 60;
    /** Kept while menus are open; only leaving the saddle, the key or braking ends it. */
    private static HydeCruise cruise;
    private static HydeEntity cruising;
    /** The land before a cruising one, and the hold that ends a cruise or a trip, as on a wyvern. */
    private static HydeGround ground;
    private static HydeWay round;
    private static HydeWhere where;
    /** Which way a cruise goes, whatever it goes round; and ticks until it may bound over a hole again. */
    private static float course;
    private static int bound;
    /** Whether a cruising one burns low, by the clicks of its rider. */
    private static final dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame FIRE = new dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame();
    private static final ReinHold REINS = new ReinHold();
    /** The cruise key is still down from before, and whether that press is the one that began a cruise. */
    private static boolean pressed, begun;
    /** On a trip the view is the rider's own, and is carried round with the animal; ticks it still has to get back to its heading. */
    private static boolean carried;
    private static int returning;
    private static float lastYaw, owed, leftYaw, leftPitch;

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
            leapt = Minecraft.getInstance().options.keyJump.isDown();
            // taken up on the run, it goes on at that
            onward = ran && hyde instanceof HydeEntity && Math.hypot(hyde.getX() - hyde.xo, hyde.getZ() - hyde.zo) > HydeLocomotion.WALK_SPEED ? ONWARD : 0;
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

    static boolean drainClicks(KeyMapping key) {
        boolean pressed = false;
        while (key.consumeClick()) pressed = true;
        return pressed;
    }

    static boolean sprintHeld(Minecraft mc) {
        if (SPRINT.isDown()) return true;
        // A press before mounting never reached the mounted key context. Respect custom bindings.
        var key = SPRINT.getKey();
        return !SPRINT.isUnbound() && key.getType() == InputConstants.Type.KEYSYM
                && SPRINT.isConflictContextAndModifierActive()
                && InputConstants.isKeyDown(mc.getWindow().getWindow(), key.getValue());
    }

    @SubscribeEvent static void tick(ClientTickEvent.Post event) {
        Minecraft mc = Minecraft.getInstance();
        if (mc.isPaused()) return; // never so on a server or an open LAN world. Here the world stands still, and whatever finds its way by itself would take itself for stuck
        boolean active = Mounted.INSTANCE.isActive();
        if (mc.player != null && !mc.player.isPassenger()) ran = mc.player.isSprinting();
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
        if (mc.player == null || !(mc.player.getVehicle() instanceof HydeEntity)) left();
        if (mc.player == null || !(mc.player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.courser.CourserEntity)) CourserControls.left();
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
        if (mc.player != null && mc.player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.courser.CourserEntity courser) {
            if (courser.behind(mc.player)) CourserControls.left();
            else CourserControls.tick(mc, courser, active);
            return;
        }
        if (mc.player == null || !(mc.player.getVehicle() instanceof HydeEntity hyde)) return;
        // Open menus send neutral intent, so a held input cannot keep accelerating in the background.
        float forward = active ? (mc.options.keyUp.isDown() ? 1 : 0) - (mc.options.keyDown.isDown() ? 1 : 0) : 0;
        float strafe = active ? (mc.options.keyLeft.isDown() ? 1 : 0) - (mc.options.keyRight.isDown() ? 1 : 0) : 0;
        hyde.motion().cameraStrafe(strafe);
        // A quick mouse click may begin and end between two ticks.
        boolean bite = drainClicks(BITE) || BITE.isDown();
        boolean jump = drainClicks(mc.options.keyJump) || mc.options.keyJump.isDown();
        if (leapt) {
            leapt = mc.options.keyJump.isDown();
            jump = false;
        }
        // The run is latched by the key and lasts while moving forward; the sprint exists only while it is held.
        boolean held = sprintHeld(mc);
        boolean tapped = drainClicks(SPRINT) || held;
        boolean swimming = HydeTrip.swims(hyde);
        sprintTicks = held && !swimming ? sprintTicks + 1 : 0;
        onward = active && !swimming && forward > 0 && !BRAKE.isDown() ? Math.max(0, onward - 1) : 0;
        if (onward > 0) sprintTicks = Math.max(sprintTicks, SPRINT_HOLD_TICKS);
        running = active && !swimming && forward > 0 && !BRAKE.isDown() && (running || tapped || onward > 0);
        boolean sprinting = swimming ? tapped : running && sprintTicks >= SPRINT_HOLD_TICKS;
        boolean walking = WALK.isDown() && !running && !swimming;
        boolean charging = (drainClicks(CHARGE) || CHARGE.isDown()) && active;
        // Held down it clicks again and again: only the first of them is a press.
        boolean press = drainClicks(CRUISE) && active && !pressed;
        pressed = CRUISE.isDown();
        begun &= pressed;
        // On a trip it is the Hyde that knows the way. Out of that, or of a cruise, it only comes by a key held long enough.
        boolean out = HydeTrip.under(hyde), freed = REINS.held(active && (out || cruise != null) ? ending(mc, out) : 0);
        if (freed) REINS.end();
        var trip = HydeTrip.tick(mc, hyde, freed, active && held, charging);
        if (trip != null) {
            travel(mc.player, hyde, trip, active && bite);
            return;
        }
        boolean back = regains(mc.player, hyde);
        if (press && cruise == null && !out) {
            boolean low = hyde.flame() == dev.zsskayr.merlins_inferno.entity.hyde.HydeFlame.Burn.LOW;
            FIRE.keep(low);
            Gait gait = low ? Gait.SPRINT : charging ? Gait.CHARGE : sprinting ? Gait.SPRINT : running ? Gait.RUN
                    : forward > 0 ? walking ? Gait.WALK : Gait.TROT : coasting(hyde.movementState());
            cruise = gait == null ? null : new HydeCruise(gait);
            cruising = hyde;
            ground = new HydeGround(hyde);
            round = new HydeWay(ground, true);
            where = new HydeWhere(hyde);
            course = hyde.getYRot();
            begun = gait != null;
            announce(mc, gait);
        } else if (freed && cruise != null) {
            cruise = null;
            announce(mc, null);
        }
        boolean brake = active && BRAKE.isDown();
        boolean run = running;
        boolean freely = active && FREE_LOOK.isDown() || back, hop = false, burns = false;
        float yaw = mc.player.getYRot();
        if (bound > 0) bound--;
        // A menu does not interrupt the cruise: the Hyde keeps its pace while the profile or inventory is open.
        if (cruise != null) {
            FIRE.tick(charging, HydeTrip.low(hyde) > 0);
            cruise.lit(FIRE.kept());
            boolean over = HydeTrip.over(hyde, where.speed()), fords = FIRE.kept() && HydeTrip.fords(hyde, where.speed());
            Gait gait = cruise.tick(HydeTrip.breath(hyde), hyde.mountExhausted(),
                    over || HydeJourney.crosses(ground, where.x(), where.y(), where.z(), where.yaw(), where.speed(), fords || cruise.burns()));
            burns = cruise.burns() && !swimming;
            if (active && (mc.options.keyDown.isDown() || BRAKE.isDown())) {
                // held on it ends the cruise; let go before that, it goes on
                run = sprinting = charging = false;
            } else if (gait == null) {
                forward = strafe = 0;
                run = sprinting = charging = false;
            } else {
                forward = 1;
                run |= !swimming && gait.ordinal() >= Gait.RUN.ordinal();
                sprinting |= gait.ordinal() >= Gait.SPRINT.ordinal();
                charging |= gait == Gait.CHARGE;
                walking = gait == Gait.WALK && !run && !swimming;
                double top = burns ? HydeTrip.low(hyde) : sprinting ? HydeTrip.sprint(hyde) : HydeLocomotion.RUN_SPEED * HydeTrip.swift(hyde);
                ground.tick();
                ground.skims(HydeTrip.skims(hyde, where.speed()) || fords);
                round.burns(burns);
                where.tick(ground);
                if (!freely) course = yaw;
                if (!swimming && strafe == 0 && !DRIFT.isDown()) {
                    // round a trunk or a hole and back on its course; which way that is stays its rider's
                    var aim = round.holds(where.x(), where.y(), where.z(), where.yaw(), where.speed(), course, hyde.onGround(), hyde.tickCount);
                    if (aim != null) {
                        yaw = aim.yaw();
                        freely = false;
                        double most = over ? Math.max(aim.most(), HydeLocomotion.RUN_SPEED) : aim.most();
                        if (run && !aim.climbs() && most < top) {
                            var stride = stride(hyde, where.speed(), most, burns);
                            forward = stride.forward();
                            run = stride.run();
                            sprinting = stride.sprint();
                            brake |= stride.brake();
                            charging = false;
                        }
                        hop = bounds(hyde, aim.leaps());
                    }
                }
                if (run && hyde.onGround() && !round.round()) {
                    double most = HydeJourney.minds(ground, where.x(), where.y(), where.z(), where.yaw(), burns);
                    if (over) most = Math.max(most, HydeLocomotion.RUN_SPEED); // any slower and the water lets it through
                    if (most < top) {
                        var stride = stride(hyde, where.speed(), most, burns);
                        forward = stride.forward();
                        run = stride.run();
                        sprinting = stride.sprint();
                        brake |= stride.brake();
                        charging = false;
                    }
                }
            }
        }
        boolean cruiseOnly = !active && cruise != null;
        int flags = !active && !cruiseOnly ? HydeInputBuffer.CANCEL : (sprinting ? 1 : 0)
                | (active && DRIFT.isDown() ? 2 : 0) | (brake ? 4 : 0) | (active && jump || hop ? 8 : 0)
                | (active && (GLIDE.isUnbound() ? jump : drainClicks(GLIDE) || GLIDE.isDown()) ? 16 : 0)
                | (active && bite ? HydeInputBuffer.BITE : 0) | (charging ? HydeInputBuffer.CHARGE : 0)
                | (freely ? HydeInputBuffer.FREE_LOOK : 0)
                | (run ? HydeInputBuffer.RUN : 0)
                | (cruise != null ? HydeInputBuffer.PACED : 0) | (burns ? HydeInputBuffer.EMBERS : 0);
        // Walking is the trot pushed half way: 3 blocks a second. A run or a sprint ignores the key.
        float pace = walking ? .5F : 1F;
        PacketDistributor.sendToServer(new HydeInputPayload(forward * pace, strafe * pace, yaw, flags));
    }
    /** One press of the jump for a hole, and none again before it is down. */
    private static boolean bounds(HydeEntity hyde, boolean leaps) {
        if (!leaps || bound > 0 || !hyde.onGround()) return false;
        bound = 15;
        return true;
    }
    /** The keys that end the cruise or the trip it is on if they are held, a bit each. Ahead is where it is going already. */
    private static int ending(Minecraft mc, boolean trip) {
        var o = mc.options;
        KeyMapping[] keys = trip ? new KeyMapping[]{CRUISE, o.keyDown, BRAKE, o.keyLeft, o.keyRight, WALK} : new KeyMapping[]{CRUISE, o.keyDown, BRAKE};
        int down = 0;
        for (int i = 0; i < keys.length; i++) if (keys[i].isDown()) down |= 1 << i;
        return begun ? down & ~1 : down; // the press that began it is not the one to end it
    }
    private static HydeJourney.Stride stride(HydeEntity hyde, double speed, double pace, boolean burns) {
        double swift = HydeTrip.swift(hyde), own = pace / swift;
        if (pace <= HydeLocomotion.RUN_SPEED) own = Math.min(own, HydeLocomotion.RUN_SPEED); // a slow one runs as fast as it can
        return HydeJourney.Stride.of(own, speed / swift, hyde.sprintsAt(), burns ? HydeTrip.low(hyde) / swift : 0);
    }
    /** One tick on its way by itself, a menu open or not. */
    private static void travel(LocalPlayer player, HydeEntity hyde, HydeJourney.Reins reins, boolean bite) {
        cruise = null;
        running = false;
        returning = 0;
        float yaw = hyde.getYRot();
        if (!carried) {
            owed = 0;
            lastYaw = yaw;
        }
        carried = true;
        owed += Mth.wrapDegrees(yaw - lastYaw);
        lastYaw = yaw;
        player.setYRot(player.getYRot() + owed * .3F);
        owed *= .7F;
        boolean swims = HydeTrip.swims(hyde);
        if (bound > 0) bound--;
        var stride = stride(hyde, HydeTrip.speed(), reins.pace(), reins.lit());
        // up for air, and up a bank it is held by: a stroke for each press
        boolean up = swims && (hyde.isUnderWater() || hyde.horizontalCollision || reins.pace() > 0 && Math.hypot(hyde.getX() - hyde.xo, hyde.getZ() - hyde.zo) < .03);
        int flags = (stride.sprint() ? 1 : 0) | (stride.brake() ? 4 : 0) | (up && hyde.tickCount % 2 == 0 || bounds(hyde, reins.leap()) ? 8 : 0) | (reins.membrane() ? 16 : 0)
                | (bite ? HydeInputBuffer.BITE : 0) | (stride.run() ? HydeInputBuffer.RUN : 0)
                | HydeInputBuffer.PACED | (reins.lit() ? HydeInputBuffer.EMBERS : 0);
        hyde.motion().cameraStrafe(0);
        PacketDistributor.sendToServer(new HydeInputPayload(stride.forward(), 0, reins.yaw(), flags));
    }
    /** After a trip the view goes back to where it is heading before it leads again; a hand on the mouse takes it at once. */
    private static boolean regains(LocalPlayer player, HydeEntity hyde) {
        if (carried) {
            carried = false;
            returning = 30;
        } else if (returning > 0 && (Math.abs(Mth.wrapDegrees(player.getYRot() - leftYaw)) > 1.5F || Math.abs(player.getXRot() - leftPitch) > 1.5F)) returning = 0;
        if (returning == 0) return false;
        float yaw = Mth.wrapDegrees(hyde.getYRot() - player.getYRot());
        player.setYRot(player.getYRot() + yaw * .32F);
        leftYaw = player.getYRot();
        leftPitch = player.getXRot();
        if (Math.abs(yaw) < 1) returning = 0;
        else returning--;
        return returning > 0;
    }
    /** Out of its saddle. */
    private static void left() {
        if (!(Minecraft.getInstance().player != null && Minecraft.getInstance().player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.courser.CourserEntity)) HydeTrip.leave();
        REINS.end();
        pressed = begun = carried = false;
        returning = 0;
        ground = null;
        round = null;
        where = null;
        bound = 0;
    }
    /** How far the hold that ends a cruise or a trip has come, for the HUD; -1 with none. */
    static float letting(Entity mount) { return mount instanceof HydeEntity ? REINS.progress() : mount instanceof dev.zsskayr.merlins_inferno.entity.courser.CourserEntity ? CourserControls.letting() : -1; }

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

    static void announce(Minecraft mc, Gait gait) {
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
        if (mc.player.getVehicle() instanceof dev.zsskayr.merlins_inferno.entity.courser.CourserEntity courser) {
            HydeChaseCamera.updateZoom(event, courser);
            event.setRoll(event.getRoll() + WingsBank.CAMERA_SIGN * .22F * courser.poise().bank((float) event.getPartialTick()));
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
