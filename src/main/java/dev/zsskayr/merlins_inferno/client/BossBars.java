package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.EliasEntity;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.UUID;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.contents.TranslatableContents;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.BossEvent;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.CustomizeGuiOverlayEvent;

/** The bars of the mod's bosses in place of the game's own, each drawn by {@link BossArt} under its name. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class BossBars {
    private static final String KEY = "entity." + Merlins_inferno.MODID + ".";
    private static final ResourceLocation GLOW = texture("glow");
    private static final int CREAM = 0xf2e6cb, PALE = 0xd6ccbc, ROOM = 300;
    /** Seconds: how long it takes to come up, and after how long unseen it is a new bar again. */
    private static final float COMES = .45F, GONE = 1;

    private static final class Shown {
        final BossArt.State state = new BossArt.State();
        float since, seen;
    }
    private static final Map<UUID, Shown> SHOWN = new HashMap<>();

    private BossBars() {}

    private static ResourceLocation texture(String name) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/boss/" + name + ".png");
    }
    /** Whose bar it is, by the name it goes by, also inside a team's colours; none for one that was renamed. */
    static BossArt of(Component name) {
        if (name.getContents() instanceof TranslatableContents words && words.getKey().startsWith(KEY)) {
            String who = words.getKey().substring(KEY.length());
            for (BossArt art : BossArt.values()) if (art.name().toLowerCase(Locale.ROOT).equals(who)) return art;
        }
        for (Component part : name.getSiblings()) {
            BossArt art = of(part);
            if (art != null) return art;
        }
        return null;
    }
    /** The name, and what follows its comma or nothing. */
    static String[] title(String name) {
        int comma = name.indexOf(", ");
        return comma < 1 ? new String[] {name, ""} : new String[] {name.substring(0, comma), name.substring(comma + 2)};
    }

    @SubscribeEvent
    static void draw(CustomizeGuiOverlayEvent.BossEventProgress event) {
        BossEvent boss = event.getBossEvent();
        BossArt art = of(boss.getName());
        if (art == null) return;
        event.setCanceled(true);
        Minecraft mc = Minecraft.getInstance();
        GuiGraphics g = event.getGuiGraphics();
        float now = (Util.getMillis() % 86_400_000L) / 1000F, scale = Math.min(1, g.guiWidth() / (BossArt.WIDTH + 10F));
        event.setIncrement(Math.round(art.height * scale));
        SHOWN.values().removeIf(s -> Math.abs(now - s.seen) > GONE);
        Shown shown = SHOWN.computeIfAbsent(boss.getId(), id -> { Shown s = new Shown(); s.since = now; return s; });
        shown.seen = now;
        if (art == BossArt.ELIAS) {
            shown.state.fury = boss.getColor() == BossEvent.BossBarColor.RED;
            shown.state.tolls = shown.state.fury ? -1 : tolls(mc);
        }
        boolean moves = MountHudConfig.MOTION.get() > 0;
        float alpha = moves ? Math.clamp((now - shown.since) / COMES, 0F, 1F) : 1;

        g.pose().pushPose();
        g.pose().translate(g.guiWidth() / 2F - BossArt.WIDTH / 2F * scale, event.getY() - 12, 0);
        g.pose().scale(scale, scale, 1);
        String[] title = title(boss.getName().getString());
        boolean alone = title[1].isEmpty();
        line(g, mc.font, title[0], MountHud.ROMAN, alone ? 18 : 15, 17, CREAM, alpha);
        if (!alone) line(g, mc.font, title[1], MountHud.ITALIC, 28, 11, PALE, alpha);
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        shown.state.draw(art, pen(g, texture(art.name().toLowerCase(Locale.ROOT)), alpha), boss.getProgress(), now, moves);
        g.setColor(1, 1, 1, 1);
        g.pose().popPose();
    }
    @SubscribeEvent
    static void logout(ClientPlayerNetworkEvent.LoggingOut event) { SHOWN.clear(); }

    /** Of the nearest Elias: his bar does not say whose it is. */
    private static int tolls(Minecraft mc) {
        if (mc.level == null || mc.player == null) return -1;
        double near = Double.MAX_VALUE;
        int tolls = -1;
        for (var entity : mc.level.entitiesForRendering()) if (entity instanceof EliasEntity elias && elias.distanceToSqr(mc.player) < near) {
            near = elias.distanceToSqr(mc.player);
            tolls = elias.bellTolls();
        }
        return tolls;
    }
    private static void line(GuiGraphics g, Font font, String text, ResourceLocation face, int baseline, float size, int rgb, float alpha) {
        int opacity = Math.round(alpha * 255);
        if (opacity < 4) return;
        Component styled = MountHud.styled(text, face);
        int width = font.width(styled);
        float to = Math.min(size / 16, (float) ROOM / Math.max(1, width));
        g.pose().pushPose();
        g.pose().translate(BossArt.WIDTH / 2F - width * to / 2, baseline, 0);
        g.pose().scale(to, to, 1);
        g.drawString(font, styled, 0, -7, opacity << 24 | rgb, true);
        g.pose().popPose();
    }
    private static BossArt.Pen pen(GuiGraphics g, ResourceLocation sheet, float strength) {
        return new BossArt.Pen() {
            private void at(ResourceLocation from, float x, float y, float sx, float sy, int u, int v, int w, int h, int tw, int th, int rgb, float alpha) {
                g.setColor((rgb >> 16 & 255) / 255F, (rgb >> 8 & 255) / 255F, (rgb & 255) / 255F, alpha * strength);
                g.pose().pushPose();
                g.pose().translate(x, y, 0);
                g.pose().scale(sx, sy, 1);
                g.blit(from, 0, 0, u, v, w, h, tw, th);
                g.pose().popPose();
            }
            @Override public void put(int u, int v, int w, int h, float x, float y, int rgb, float alpha) {
                at(sheet, x, y, 1, 1, u, v, w, h, BossArt.WIDTH, BossArt.SHEET, rgb, alpha);
            }
            @Override public void glow(float x, float y, float rx, float ry, int rgb, float alpha) {
                at(GLOW, x - rx, y - ry, rx / 16, ry / 16, 0, 0, 32, 32, 32, 32, rgb, alpha);
            }
        };
    }
}
