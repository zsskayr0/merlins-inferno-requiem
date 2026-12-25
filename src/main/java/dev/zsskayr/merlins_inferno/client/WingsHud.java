package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.FlightSpecies;
import dev.zsskayr.merlins_inferno.item.WingsItem;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import java.util.Locale;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * How fast one glides on the mod's wings, on a slip of paper where a mount's page would be: the player seen from above, on
 * the wings worn, along the Solstice's own line, so that the two can be compared. From under the slip hangs a banner in the
 * wings' colour: a boost pulls it in, and it comes down again, grey, as the boost comes back; whole and in colour, it is ready.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class WingsHud {
    /** The slip, in the columns of the mount's, and its line below its top. The whole lies {@value #LEFT} further to the left. */
    static final int X = SpeedGauge.X, Y = 5, LINE_Y = 14, LEFT = 48;
    /** The banner, how much of it comes out from under the slip, and as far as it comes before it is ready. */
    static final int BANNER_X = 60, BANNER_W = 27, BANNER_H = 42, DOWN = 34, WAITING = 31;
    /** A frame of the player, the middle of the shoulders in it, and how many there are to a row. */
    static final int FRAME = 26, MIDDLE_X = 14, MIDDLE_Y = 13, FRAMES = 16, ROWS = 6;
    private static final int LEANING = 0, BEATING = 1, FOLDING = 2, FOLDED = 3, BOOSTING = 4, OPENING = 5;
    /** How long each takes, in milliseconds, as the wings' own clips. */
    private static final float BEAT_MS = 1480, FOLD_MS = 480, DIVE_MS = 1800, BOOST_MS = 1300, OPEN_MS = 460;
    private static final float PULL_MS = 220;
    private static final int WAKE = 5, INK = PaperArt.INK & 0xffffff, MUTED = PaperArt.MUTED & 0xffffff;
    private static final FlightSpecies RULER = FlightSpecies.SOLSTICE;

    enum Look {
        TATTERED(0xa66230), FALLEN(0xb01e2e), SERAPH(0x289cd6);
        /** The wind's colour in a boost. */
        final int gust;
        final ResourceLocation frames, banner, emblem;
        Look(int gust) {
            this.gust = gust;
            String name = name().toLowerCase(Locale.ROOT);
            frames = tex("symbol/wings/" + name);
            banner = tex("banner/wings/" + name);
            emblem = tex("symbol/wings/" + name + "_emblem");
        }
        static Look of(Item wings) {
            return wings == ModItems.SERAPH_WINGS.get() ? SERAPH : wings == ModItems.FALLEN_WINGS.get() ? FALLEN : TATTERED;
        }
        private static ResourceLocation tex(String name) {
            return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/mount_hud/" + name + ".png");
        }
    }

    enum Mode {
        GLIDE, BEAT, DIVE, BOOST;
        /** As the wings on the player's back have it (AnimatedWingsModel). */
        static Mode of(Mode was, boolean boosting, float pitch, int ticks) {
            if (boosting) return BOOST;
            if (pitch > (was == DIVE ? 32 : 43)) return DIVE;
            return ticks < 32 || pitch < (was == BEAT ? -10 : -18) ? BEAT : GLIDE;
        }
    }

    /** The boost's way back, in ticks. The game knows only which share of it is left, and starts that anew all the time on the ground. */
    static final class Recharge {
        private Object of;
        private float full, left;
        /** {@code share}: what the game says is left of it, none if it is ready; {@code full}: all of it, in this world. */
        void tick(Object wings, float share, int full, int ticks, boolean ground, boolean boosting) {
            if (share <= 0) {
                left = 0;
                of = null;
            } else if (of != wings || boosting && share * full > left + 20) {
                of = wings;
                this.full = full;
                left = share * full;
            } else left = Math.max(1, left - ticks * (ground ? 2 : 1)); // as WingsItem.tickGroundRecharge
        }
        /** 0 just boosted, 1 ready. */
        float back(float partialTick) { return left <= 0 ? 1 : Mth.clamp(1 - (left - partialTick) / full, 0, .999F); }
    }

    static final class State {
        final SpeedGauge.State gauge = new SpeedGauge.State();
        Look look = Look.TATTERED;
        Mode mode = Mode.BEAT;
        /** How much of the banner is out, how far down its colour has come, and how its point swings. */
        float down, flood, sway;
        /** The banner has just fallen all the way: the boost is back. */
        boolean rang;
        private boolean ready;
        private float since, from, clock;
        /** How far the wings are folded and unfolded, and how far along their beat, their dive and their boost are. */
        private float fold, open, beat, dive, boost;
        int row, frame;

        void update(boolean flying, Look look, float speed, Mode mode, float lean, float back, float dt, float strength) {
            boolean fresh = gauge.out == 0;
            rang = false;
            if (flying) {
                gauge.gust = mode == Mode.BOOST ? look.gust : -1;
                gauge.tell(speed, RULER, false);
                this.look = look;
            }
            gauge.update(flying, dt, strength);
            if (gauge.out == 0) return;
            if (fresh) {
                ready = false;
                down = open = fold = beat = boost = 0;
                flood = back >= 1 ? 1 : 0;
            }
            if (flying) {
                banner(back, dt, strength);
                pose(mode, lean, dt, strength);
            }
            clock += dt / 1000;
            float q = since / 1000;
            sway = (ready ? 3.2F * (float) Math.exp(-2.2F * q) * Mth.sin(9 * q) : .5F * Mth.sin(3 * clock)) * Math.min(1, strength);
            if (strength > 0) sway -= lean * .05F;
        }
        private void banner(float back, float dt, float strength) {
            if (back < 1) {
                ready = false;
                float to = WAITING * back;
                // pulled in as it is, and only then grey
                if (flood > 0 && down > to && strength > 0) down = Math.max(to, down - DOWN * dt / PULL_MS);
                else down = to;
                if (down <= to) flood = 0;
                return;
            }
            if (!ready) {
                ready = true;
                since = 0;
                from = down;
                rang = down > DOWN / 2F;
            } else since += dt;
            float q = since / 1000;
            if (strength == 0) down = DOWN;
            else if (from > DOWN / 2F) down = DOWN - (DOWN - from) * (float) (Math.exp(-9 * q) * Math.cos(16 * q)); // the last of it falls, and springs
            else down = Mth.lerp(ease(q / .5F), from, DOWN);
            flood = strength == 0 ? 1 : Math.max(flood, ease(q / .3F));
        }
        private void pose(Mode mode, float lean, float dt, float strength) {
            this.mode = mode;
            if (strength == 0) {
                row = mode == Mode.DIVE || mode == Mode.BOOST ? FOLDED : LEANING;
                frame = row == FOLDED ? 0 : leaning(0);
                return;
            }
            open = MountMotion.unit(open + dt / OPEN_MS);
            if (mode == Mode.BOOST) {
                boost += dt;
                fold = Mth.clamp((boost / BOOST_MS - .3F) / .2F, 0, 1); // the beat it begins with ends in folded wings
                show(BOOSTING, boost / BOOST_MS);
                return;
            }
            boost = 0;
            fold = MountMotion.unit(fold + (mode == Mode.DIVE ? dt : -dt) / FOLD_MS);
            dive = (dive + dt / DIVE_MS) % 1;
            // a beat begun is finished
            if (mode == Mode.BEAT) beat = (beat + dt / BEAT_MS) % 1;
            else if (beat > 0) beat = beat + dt / BEAT_MS >= 1 ? 0 : beat + dt / BEAT_MS;
            if (open < 1) show(OPENING, open);
            else if (fold >= 1) show(FOLDED, dive);
            else if (fold > 0) {
                show(FOLDING, fold);
                beat = 0;
            } else if (beat > 0) show(BEATING, beat);
            else {
                row = LEANING;
                frame = leaning(lean);
            }
        }
        private void show(int row, float at) {
            this.row = row;
            frame = Math.clamp((int) (at * FRAMES), 0, FRAMES - 1);
        }
        private static int leaning(float degrees) { return Math.clamp(Math.round((degrees / WingsBank.MAX_DEGREES + 1) / 2 * (FRAMES - 1)), 0, FRAMES - 1); }
    }
    private static float ease(float t) {
        t = MountMotion.unit(t);
        return t * t * (3 - 2 * t);
    }

    private static State state = new State();
    private static Recharge recharge = new Recharge();
    private static long then;
    private static int ticks;

    private WingsHud() {}

    @SubscribeEvent
    static void layers(RegisterGuiLayersEvent event) {
        event.registerAbove(VanillaGuiLayers.HOTBAR, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "wings_hud"), WingsHud::render);
    }
    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) {
        state = new State();
        recharge = new Recharge();
    }

    /** How far the slip is out. */
    static float out() { return state.gauge.out; }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer player = mc.player;
        long now = Util.getMillis();
        float dt = Math.min(now - then, 250);
        then = now;
        if (player == null || !MountHudConfig.ENABLED.get()) return;
        int passed = Math.clamp(player.tickCount - ticks, 0, 200);
        ticks = player.tickCount;
        Item worn = WingsItem.find(player).getItem();
        boolean flying = false, boosting = false;
        float back = 1, partial = delta.getGameTimeDeltaPartialTick(false);
        if (worn instanceof WingsItem wings) {
            boosting = player.getData(ModAttachments.WINGS_BOOST_UNTIL) > player.level().getGameTime();
            recharge.tick(worn, player.getCooldowns().isOnCooldown(worn) ? Math.max(.001F, player.getCooldowns().getCooldownPercent(worn, 0)) : 0,
                    wings.cooldownIn(player.level()), passed, player.onGround(), boosting);
            back = recharge.back(partial);
            // the page of a mount it has just leapt from goes first
            flying = player.isFallFlying() && WingsItem.usesModWings(player) && !MountHud.showing();
        }
        if (!flying && state.gauge.out == 0) return;
        state.update(flying, flying ? Look.of(worn) : state.look, (float) player.getDeltaMovement().length() * 20,
                Mode.of(state.mode, boosting, player.getXRot(), player.getFallFlyingTicks()), WingsBank.degrees(player, partial), back, dt, MountHudConfig.MOTION.get().floatValue());
        if (state.rang) mc.getSoundManager().play(SimpleSoundInstance.forUI(SoundEvents.BOOK_PAGE_TURN, 1.4F, .5F));
        if (state.gauge.out > 0 && !mc.options.hideGui) draw(g, mc, MountHudConfig.OPACITY.get().floatValue());
    }

    private static void draw(GuiGraphics g, Minecraft mc, float alpha) {
        double gui = mc.getWindow().getGuiScale();
        var layout = MountHudLayout.place(mc.getWindow().getWidth(), mc.getWindow().getHeight(), gui, MountHudConfig.SCALE.get(),
                MountHudConfig.OFFSET_X.get(), MountHudConfig.OFFSET_Y.get(), 94);
        int pixels = layout.pixels(), top = MountHud.topClearOfChat(mc, layout, gui);
        float scale = (float) (pixels / gui), above = Math.min(top / (float) pixels + Y + BANNER_H + 28, 160) * (1 - PaperMotion.out(state.gauge.out));
        g.pose().pushPose();
        g.pose().translate(layout.left() / gui, top / gui, 0);
        g.pose().scale(scale, scale, 1);
        g.pose().translate(-LEFT, -Math.round(above * pixels) / (float) pixels, 0);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        try {
            banner(g, pixels, alpha);
            var paper = PaperPiece.WINGS_SLIP;
            if (paper.present()) MountHud.shadow(g, paper.texture, X + 2, Y + 3, paper.width, paper.height, .3F * alpha);
            paper.draw(g, X, Y, 0, alpha);
            if (Math.round(alpha * 255) >= 8) line(g, mc, pixels, alpha);
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.disableBlend();
            g.pose().popPose();
        }
    }

    private static void line(GuiGraphics g, Minecraft mc, int pixels, float alpha) {
        var gauge = state.gauge;
        int line = Y + LINE_Y, opacity = Math.round(alpha * 255);
        float push = gauge.push(), aside = gauge.aside(), mark = gauge.middle(), wake = mark - WAKE, longest = 4 + gauge.speed * (state.mode == Mode.BOOST ? .8F : .5F);
        SpeedGauge.number(g, mc.font, gauge.read, "m/s", SpeedGauge.METRES - Math.round(aside * pixels) / (float) pixels, line + 4, opacity);
        SpeedGauge.number(g, mc.font, gauge.hourly, "km/h", SpeedGauge.KILOMETRES, line + 4, opacity);
        g.pose().pushPose();
        g.pose().translate(0, line, 0);
        g.pose().scale(1F / pixels, 1F / pixels, 1);
        SpeedGauge.bar(g, SpeedGauge.DASH - aside, SpeedGauge.DASH - aside + 4, 1, pixels, MUTED, opacity);
        SpeedGauge.bar(g, SpeedGauge.LINE_X - 2, SpeedGauge.LINE_X + SpeedGauge.LINE_W - push + SpeedGauge.NOSE, 0, pixels, SpeedGauge.RULE, opacity);
        int notch = Math.round(SpeedGauge.at(steady(state.look), RULER, push) * pixels);
        g.fill(notch, -2 * pixels, notch + pixels, 3 * pixels, opacity << 24 | MUTED);
        SpeedGauge.streaks(g, gauge, wake, longest, pixels, opacity);
        SpeedGauge.bar(g, Math.max(SpeedGauge.LINE_X - 2, wake - longest), wake + 2, 0, pixels, INK, opacity);
        RenderSystem.enableBlend();
        RenderSystem.setShaderColor((INK >> 16) / 255F, (INK >> 8 & 255) / 255F, (INK & 255) / 255F, alpha);
        int size = FRAME * pixels;
        g.blit(state.look.frames, Math.round((mark - MIDDLE_X) * pixels), pixels / 2 - MIDDLE_Y * pixels, state.frame * size, state.row * size, size, size, FRAMES * size, ROWS * size);
        RenderSystem.setShaderColor(1, 1, 1, 1);
        g.pose().popPose();
    }

    /** From under the slip's lower edge, point first. */
    private static void banner(GuiGraphics g, int pixels, float alpha) {
        float down = Math.round(state.down * pixels) / (float) pixels, hidden = BANNER_H - down, sway = state.sway;
        if (down <= 0) return;
        var look = state.look;
        float y = Y + PaperPiece.WINGS_SLIP.height - 2, seam = hidden + down * state.flood;
        RenderSystem.setShaderColor(0, 0, 0, .34F * alpha);
        hang(g, look.banner, BANNER_X + 2, y + 1, hidden, hidden, BANNER_H, 0, .5F, sway);
        if (state.flood < 1) {
            RenderSystem.setShaderColor(1, 1, 1, alpha);
            hang(g, look.banner, BANNER_X, y, hidden, seam, BANNER_H, .5F, 1, sway);
            RenderSystem.setShaderColor(.62F, .62F, .62F, alpha);
            hang(g, look.emblem, BANNER_X, y, hidden, seam, BANNER_H, 0, 1, sway);
        }
        if (state.flood > 0) {
            RenderSystem.setShaderColor(1, 1, 1, alpha);
            hang(g, look.banner, BANNER_X, y, hidden, hidden, seam, 0, .5F, sway);
            hang(g, look.emblem, BANNER_X, y, hidden, hidden, seam, 0, 1, sway);
        }
        // the slip's shadow on it
        for (int i = 0; i < 2; i++) {
            RenderSystem.setShaderColor(0, 0, 0, (i == 0 ? .13F : .16F) * alpha);
            hang(g, look.banner, BANNER_X, y, hidden, hidden, Math.min(BANNER_H, hidden + (i == 0 ? 6 : 4)), 0, .5F, sway);
        }
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
    /** The rows of a banner's texture from one to another, those before {@code hidden} being under the slip, leaning more the lower they are. */
    private static void hang(GuiGraphics g, ResourceLocation texture, float x, float y, float hidden, float from, float to, float u0, float u1, float sway) {
        if (to - from < .01F) return;
        RenderSystem.setShaderTexture(0, texture);
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.enableBlend();
        var matrix = g.pose().last().pose();
        var buffer = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        int bands = Math.max(1, Mth.ceil((to - from) / 4));
        for (int i = 0; i < bands; i++) {
            float a = Mth.lerp(i / (float) bands, from, to), b = Mth.lerp((i + 1) / (float) bands, from, to);
            float xa = x + lean(a - hidden, sway), xb = x + lean(b - hidden, sway), ya = y + a - hidden, yb = y + b - hidden;
            buffer.addVertex(matrix, xa, ya, 0).setUv(u0, a / BANNER_H);
            buffer.addVertex(matrix, xb, yb, 0).setUv(u0, b / BANNER_H);
            buffer.addVertex(matrix, xb + BANNER_W, yb, 0).setUv(u1, b / BANNER_H);
            buffer.addVertex(matrix, xa + BANNER_W, ya, 0).setUv(u1, a / BANNER_H);
        }
        BufferUploader.drawWithShader(buffer.buildOrThrow());
    }
    private static float lean(float down, float sway) { return sway * (float) Math.pow(Math.max(0, down) / DOWN, 1.4); }

    private static final float[] STEADY = new float[Look.values().length];
    /** What these wings hold to by themselves, in blocks a second: past its notch, the speed came from a dive or a boost. */
    private static float steady(Look look) {
        int i = look.ordinal();
        if (STEADY[i] == 0) STEADY[i] = steady((look == Look.SERAPH ? ModItems.SERAPH_WINGS : look == Look.FALLEN ? ModItems.FALLEN_WINGS : ModItems.TATTERED_WINGS).get().glide());
        return STEADY[i];
    }
    /** The game's own glide, a little nose down, until it settles; {@code glide}: what these wings keep of their way ahead each tick. */
    static float steady(double glide) {
        double pitch = Math.toRadians(3), lift = Math.cos(pitch) * Math.cos(pitch), x = 1, y = 0;
        for (int i = 0; i < 2000; i++) {
            double ahead = x;
            y += .08 * (-1 + lift * .75);
            if (y < 0) {
                double gain = y * -.1 * lift;
                x += gain;
                y += gain;
            }
            x += (ahead - x) * .1;
            x *= glide;
            y *= y < 0 ? .98 * (1 - .01569) : .98; // LivingEntityMixin's wingGlide
        }
        return (float) Math.sqrt(x * x + y * y) * 20;
    }
}
