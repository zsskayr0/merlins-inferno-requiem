package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.entity.wyvern.CallKind;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernCoat;
import dev.zsskayr.merlins_inferno.network.OrderToldPayload;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.DeltaTracker;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.Entity;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientChatReceivedEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterGuiLayersEvent;
import net.neoforged.neoforge.client.gui.VanillaGuiLayers;

/**
 * What there is to say of a mount, on the slip a call is told on: the order it was given, with its mark and its name, or a
 * line of words. It takes the place of the game's own letters over the hotbar, for the mounts only.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class MountNotice {
    /** On the slip: its middle, where a name begins, where the words end, how wide a line may be, and how far over a call's slip it is. */
    private static final int MIDDLE = 14, NAME = 33, END = 154, ROOM = 142, OVER = 4;
    private static final List<String> OURS = List.of("message.merlins_inferno.hyde.", "message.merlins_inferno.krandal.", "message.merlins_inferno.wyvern.", "message.merlins_inferno.mount.", "message.merlins_inferno.ties.", "message.merlins_inferno.nest.");

    static final class State {
        /** How long it stays: an order or a few words, and a sentence that takes longer to read. */
        static final float SHORT = 2600, LONG = 4500;
        private static final int SENTENCE = 45;
        private static final float IN = 300, AWAY = 220;
        /** One of the two, or neither before the first. */
        OrderToldPayload order;
        String words = "";
        float out;
        private float stays;

        void hear(OrderToldPayload told) {
            order = told;
            words = "";
            stays = SHORT;
        }
        void hear(String said) {
            order = null;
            words = said;
            stays = said.length() > SENTENCE ? LONG : SHORT;
        }
        void update(float dt, float strength) {
            boolean show = stays > 0;
            stays = Math.max(0, stays - dt);
            out = strength == 0 ? show ? 1 : 0 : MountMotion.unit(out + (show ? dt / IN : -dt / AWAY) / strength);
        }
        boolean idle() { return stays <= 0 && out <= 0; }
    }

    private static State state = new State();
    private static long then;

    private MountNotice() {}

    /** Called by the call's, once that one is there: this one comes out from behind it. */
    static void layers(RegisterGuiLayersEvent event) {
        OrderToldPayload.reader = told -> state.hear(told);
        event.registerAbove(VanillaGuiLayers.OVERLAY_MESSAGE, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "mount_notice"), MountNotice::render);
    }
    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) { state = new State(); }

    /** Whether it is about a mount. What tells of several at once has its lines as siblings of nothing. */
    static boolean ours(Component said) {
        if (said.getContents() instanceof TranslatableContents words) return OURS.stream().anyMatch(words.getKey()::startsWith);
        return said.getContents().toString().equals("empty") && !said.getSiblings().isEmpty() && ours(said.getSiblings().getFirst());
    }
    @SubscribeEvent
    static void said(ClientChatReceivedEvent.System event) {
        if (!event.isOverlay() || !ours(event.getMessage())) return;
        event.setCanceled(true);
        say(event.getMessage());
    }
    static void say(Component said) {
        state.hear(said.getString());
        Minecraft.getInstance().getNarrator().say(said);
    }

    private static void render(GuiGraphics g, DeltaTracker delta) {
        Minecraft mc = Minecraft.getInstance();
        long now = Util.getMillis();
        float dt = mc.isPaused() ? 0 : Math.min(now - then, 250);
        then = now;
        if (mc.player == null || state.idle()) return;
        state.update(dt, MountHudConfig.MOTION.get().floatValue());
        if (state.out <= 0 || mc.options.hideGui) return;
        float alpha = MountHudConfig.OPACITY.get().floatValue();
        int opacity = Math.round(alpha * 255);
        CallNotice.slip(g, mc, state.out, (PaperPiece.WINGS_SLIP.height + OVER) * CallNotice.onFoot(), alpha, () -> {
            if (opacity < 8) return;
            if (state.order == null) words(g, mc.font, state.words, opacity);
            else order(g, mc.font, mc.player, state.order, delta.getGameTimeDeltaPartialTick(false), opacity, alpha);
        });
    }

    /** One line while that can be read, or else two. */
    private static void words(GuiGraphics g, Font font, String said, int opacity) {
        Component whole = MountHud.styled(said, MountHud.ITALIC);
        float size = Math.min(13, ROOM * 16F / Math.max(1, font.width(whole)));
        List<Component> lines = List.of(whole);
        if (size < 10) for (size = 11; size >= 8; size -= .5F) {
            lines = font.getSplitter().splitLines(whole, (int) (ROOM * 16 / size), Style.EMPTY).stream().map(line -> MountHud.styled(line.getString().strip(), MountHud.ITALIC)).toList();
            if (lines.size() <= 2) break;
        }
        int middle = PaperPiece.WINGS_SLIP.width / 2;
        for (int i = 0; i < Math.min(2, lines.size()); i++) {
            Component line = lines.get(i);
            MountHud.write(g, font, line, middle - font.width(line) * size / 32, lines.size() == 1 ? MIDDLE + 4 : 13 + 10 * i, size, opacity, CallNotice.INK);
        }
    }
    private static void order(GuiGraphics g, Font font, LocalPlayer player, OrderToldPayload told, float partial, int opacity, float alpha) {
        boolean refused = told.order() == null;
        Component doing = refused ? Component.translatable("message.merlins_inferno.wyvern.order_locked").withStyle(s -> s.withFont(MountHud.ITALIC))
                : MountHud.styled(CallNotice.doing(told.order()), MountHud.ITALIC);
        float size = refused ? 11 : 12, end = END - font.width(doing) * size / 16;
        MountHud.write(g, font, doing, end, MIDDLE + 4, size, opacity, refused ? CallNotice.RED : CallNotice.tone(told.order()));
        if (!refused) {
            end -= 19;
            CallNotice.icon(g, told.order(), (int) end, MIDDLE - 8, alpha);
        }
        CallNotice.name(g, font, CallNotice.called(told.name(), told.coat()), MountHud.ROMAN, NAME, MIDDLE + 4, 14, end - 5 - NAME, opacity, CallNotice.INK);
        RenderSystem.enableBlend();
        CallNotice.ink(CallNotice.INK, alpha);
        g.pose().pushPose();
        g.pose().translate(19, MIDDLE + .5F, 0);
        if (CallKind.of(told.coat()).flies()) {
            // from above, and turned to where it is, as on its call
            Entity mob = told.entity() < 0 ? null : player.level().getEntity(told.entity());
            double x = mob == null ? told.x() : Mth.lerp(partial, mob.xo, mob.getX()), z = mob == null ? told.z() : Mth.lerp(partial, mob.zo, mob.getZ());
            g.pose().mulPose(Axis.ZP.rotationDegrees(CallNotice.turn(x - Mth.lerp(partial, player.xo, player.getX()), z - Mth.lerp(partial, player.zo, player.getZ()), player.getViewYRot(partial))));
            g.blit(SpeedGauge.flying(WyvernCoat.byId(told.coat()).species, false), -10, -10, 0, 0, 21, 21, 21, 21);
        } else g.blit(MountHud.symbol(told.coat()), -12, -12, 0, 0, 24, 24, 24, 24);
        g.pose().popPose();
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
}
