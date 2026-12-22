package dev.zsskayr.merlins_inferno.client.grimmorium;

import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.client.grimmorium.content.Entry;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.EntryPieces;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Hover;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Pen;
import dev.zsskayr.merlins_inferno.client.grimmorium.layout.Piece;
import dev.zsskayr.merlins_inferno.client.paper.Paper;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.client.paper.PaperMotion;
import dev.zsskayr.merlins_inferno.client.paper.PaperPiece;
import dev.zsskayr.merlins_inferno.grimmorium.GrimmoriumNetwork;
import java.util.List;
import net.minecraft.Util;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.language.I18n;
import net.minecraft.network.chat.Component;
import net.minecraft.world.InteractionHand;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * The client's half of reading a Torn Note: which entry it is part of, and the scrap itself, held up over the world with
 * what this note brought back of the entry written on it.
 */
public final class TornNote {
    private TornNote() {}

    /**
     * Picks an entry the reader has not written, as a Loose Page would, shows the scrap and tells the server. False, with
     * a word on screen, when there is nothing left it could hold.
     */
    public static boolean read(InteractionHand hand) {
        List<Entry> open = LoosePage.unwritten();
        var mc = Minecraft.getInstance();
        if (open.isEmpty()) {
            if (mc.player != null) mc.player.displayClientMessage(Component.translatable("item.merlins_inferno.torn_note.nothing"), true);
            return false;
        }
        Entry chosen = open.get(mc.player == null ? 0 : mc.player.getRandom().nextInt(open.size()));
        int note = Math.min(TornPage.NOTES, Known.notes(chosen) + 1);
        PacketDistributor.sendToServer(new GrimmoriumNetwork.ReadNote(chosen.id().toString(), hand));
        mc.setScreen(new Scrap(chosen, note));
        return true;
    }

    /** The note held up: the sheet's top with the entry's name, what the note holds, its foot torn off. */
    static final class Scrap extends Screen {
        private static final int W = PaperPiece.SHEET.width, IN = 13, TOP = 52, MOST = 236, FOOT = 34;
        private static final float TURN = -2.5F, DROP_MS = 420;
        private final Entry entry;
        private final int note;
        private final long opened = Util.getMillis();
        private List<Piece> pieces;

        Scrap(Entry entry, int note) {
            super(Component.translatable("item.merlins_inferno.torn_note"));
            this.entry = entry;
            this.note = note;
        }

        @Override public boolean isPauseScreen() { return false; }

        @Override public void renderBackground(GuiGraphics g, int x, int y, float dt) {
            Paper.vignette(g, width, height, .75F * since(0, 300));
        }

        private float since(float at, float span) { return PaperMotion.since(Util.getMillis(), opened, at, span); }

        /** How deep the tear bites into the foot at a column: a ragged walk, the same every frame. */
        private int bite(int cx) {
            int k = cx / 6, h = (entry.id().hashCode() + note) * 0x9E3779B1 + k * 0x85EBCA6B;
            h ^= h >>> 15;
            int near = cx % 6 < 3 ? 0 : 1;
            return 4 + Math.floorMod(h, 7) + near * Math.floorMod(h >>> 8, 3);
        }

        @Override public void render(GuiGraphics g, int mx, int my, float dt) {
            super.render(g, mx, my, dt);
            var mc = Minecraft.getInstance();
            var a = new PaperArt(g, mc.font, -1e4, -1e4, 1);
            if (pieces == null) pieces = EntryPieces.of(entry, a, TornPage.note(entry, note), false);
            // As many of its pieces as the scrap holds; the tear took the rest.
            int y = TOP, shown = 0;
            while (shown < pieces.size() && y + pieces.get(shown).height() <= MOST - FOOT) y += pieces.get(shown++).height();
            int h = Math.max(TOP + 40, y + FOOT);
            float scale = Math.min(1F, Math.min(width / (W + 40F), height / (h + 40F)));
            float drop = PaperMotion.out(since(0, DROP_MS)), opacity = since(0, DROP_MS * .6F);
            g.pose().pushPose();
            g.pose().translate((width - W * scale) / 2, (height - h * scale) / 2 + (1 - drop) * 24, 0);
            g.pose().scale(scale, scale, 1);
            g.pose().translate(W / 2F, h / 2F, 0);
            g.pose().mulPose(Axis.ZP.rotationDegrees(TURN));
            g.pose().translate(-W / 2F, -h / 2F, 0);
            PaperPiece.SHEET.drawTorn(g, 0, 0, h, this::bite, opacity);
            var p = new PaperArt(g, mc.font, -1e4, -1e4, opacity);
            p.text(I18n.get(entry.titleKey()), IN + 32, 22, 17, PaperArt.INK, false, W - 2 * IN - 32);
            net.minecraft.core.registries.BuiltInRegistries.ITEM.getOptional(entry.icon()).ifPresent(item -> {
                g.pose().pushPose();
                g.pose().translate(IN, 19, 0);
                g.pose().scale(1.5F, 1.5F, 1);
                g.renderItem(new net.minecraft.world.item.ItemStack(item), 0, 0);
                g.pose().popPose();
            });
            Pen.rule(p, IN, 46, W - 2 * IN);
            Hover hover = new Hover();
            for (int k = 0, at = TOP; k < shown; at += pieces.get(k++).height()) pieces.get(k).draw(p, IN, at, hover);
            String said = I18n.get("gui.merlins_inferno.grimmorium.torn." + (note >= TornPage.NOTES ? "whole" : "copied"));
            p.text(said, IN, h - FOOT + 6, 10, PaperArt.MUTED, true, W - 2 * IN);
            g.pose().popPose();
        }

        @Override public boolean mouseClicked(double x, double y, int button) {
            if (Util.getMillis() - opened > 250) onClose();
            return true;
        }

        @Override public boolean keyPressed(int key, int scan, int modifiers) {
            if (Util.getMillis() - opened > 250 && key != org.lwjgl.glfw.GLFW.GLFW_KEY_ESCAPE) {
                onClose();
                return true;
            }
            return super.keyPressed(key, scan, modifiers);
        }
    }
}
