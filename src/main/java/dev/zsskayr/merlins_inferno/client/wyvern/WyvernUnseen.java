package dev.zsskayr.merlins_inferno.client.wyvern;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.blaze3d.vertex.VertexFormat;
import com.mojang.blaze3d.vertex.VertexSorting;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.grimmorium.Silhouette;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernTuning;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.RenderFrameEvent;
import net.neoforged.neoforge.client.event.RenderGuiEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.client.event.RenderPlayerEvent;
import net.neoforged.neoforge.client.event.ScreenEvent;
import org.joml.Matrix4f;

/**
 * How a wyvern out of sight, and whoever is on it, are drawn: to those on its back in pencil, as the bestiary has what was not yet seen,
 * and to anybody else not at all. The pencil goes over the finished frame, so shader packs have no say in it and it casts no
 * shadow. Of a rider only the skin is drawn, so what they wear and hold goes at once.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class WyvernUnseen {
    /** Corners as the view has them, four to a face, each with its place on the texture. */
    private static final class Cut {
        private final ResourceLocation texture;
        private final boolean rider;
        private float[] corners = new float[5 * 4 * 256];
        private int size;
        private Cut(ResourceLocation texture, boolean rider) {
            this.texture = texture;
            this.rider = rider;
        }
        private void corner(float x, float y, float z) {
            if (size + 5 > corners.length) corners = Arrays.copyOf(corners, corners.length * 2);
            corners[size] = x;
            corners[size + 1] = y;
            corners[size + 2] = z;
            size += 5;
        }
        private void on(float u, float v) {
            corners[size - 2] = u;
            corners[size - 1] = v;
        }
        private void draw() {
            if (size == 0) return;
            RenderSystem.setShader(GameRenderer::getPositionTexShader);
            RenderSystem.setShaderTexture(0, texture);
            var b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
            for (int i = 0; i < size; i += 5) b.addVertex(corners[i], corners[i + 1], corners[i + 2]).setUv(corners[i + 3], corners[i + 4]);
            BufferUploader.drawWithShader(b.buildOrThrow());
        }
    }
    /** What one consumer is told of a skin: thinner to the frame, if it is still in it, and to the pencil as it is. */
    private record Skin(VertexConsumer frame, float much, Cut cut) implements VertexConsumer {
        @Override public VertexConsumer addVertex(float x, float y, float z) {
            if (frame != null) frame.addVertex(x, y, z);
            if (cut != null) cut.corner(x, y, z);
            return this;
        }
        @Override public VertexConsumer setColor(int r, int g, int b, int a) {
            if (frame != null) frame.setColor(r, g, b, Math.round(a * much));
            return this;
        }
        @Override public VertexConsumer setUv(float u, float v) {
            if (frame != null) frame.setUv(u, v);
            if (cut != null) cut.on(u, v);
            return this;
        }
        @Override public VertexConsumer setUv1(int u, int v) {
            if (frame != null) frame.setUv1(u, v);
            return this;
        }
        @Override public VertexConsumer setUv2(int u, int v) {
            if (frame != null) frame.setUv2(u, v);
            return this;
        }
        @Override public VertexConsumer setNormal(float x, float y, float z) {
            if (frame != null) frame.setNormal(x, y, z);
            return this;
        }
    }
    private static final Skin NOWHERE = new Skin(null, 0, null);
    private static final List<Cut> CUTS = new ArrayList<>();
    private static final Matrix4f VIEW = new Matrix4f(), LENS = new Matrix4f();
    private static boolean again, page;

    private WyvernUnseen() {}

    private static boolean aboard(WyvernEntity mob) {
        var player = Minecraft.getInstance().player;
        return player != null && player.getVehicle() == mob;
    }
    /** Whether there is nothing of it to be seen from here. */
    public static boolean hidden(WyvernEntity mob) { return mob.gone(1) == 1 && !aboard(mob); }
    /** How much of its own colours is left, from 0 to 1. A page of the interface has no pencil, and shows it thin. */
    static float shown(WyvernEntity mob, float partial) { return Math.max(1 - mob.gone(partial), page && aboard(mob) ? WyvernTuning.VEIL_SHOWS : 0); }
    /** Whether what is being drawn just now is what this player sees of it: not a page, and not the shadows of a shader pack. */
    static boolean pencilled(WyvernEntity mob) { return !page && aboard(mob) && RenderSystem.getProjectionMatrix().m33() != 1; }

    /** Whether a rider is being drawn once more, for the pencil. */
    public static boolean asking() { return again; }

    private static Cut cut(ResourceLocation texture, boolean rider) {
        VIEW.set(RenderSystem.getModelViewMatrix());
        LENS.set(RenderSystem.getProjectionMatrix());
        Cut cut = new Cut(texture, rider);
        CUTS.add(cut);
        return cut;
    }
    static void pencil(ResourceLocation texture, float[] points, float[] uvs, int corners) {
        Cut cut = cut(texture, false);
        for (int i = 0; i < corners; i++) {
            cut.corner(points[i * 3], points[i * 3 + 1], points[i * 3 + 2]);
            cut.on(uvs[i * 2], uvs[i * 2 + 1]);
        }
    }

    /** Ahead of whatever else has a say in how a rider is drawn: that is asked again, for the thin one. */
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void rider(RenderPlayerEvent.Pre event) {
        if (again || !(event.getEntity() instanceof AbstractClientPlayer player)) return;
        WyvernEntity mob = player.getVehicle() instanceof WyvernEntity ridden && ridden.gone(event.getPartialTick()) != 0 ? ridden : null;
        boolean cloaked = mob == null && mantled(player);
        if (mob == null && !cloaked) return;
        event.setCanceled(true);
        float shown = mob == null ? 0 : shown(mob, event.getPartialTick());
        boolean framed = shown >= .02F, pencilled = mob == null ? !page && RenderSystem.getProjectionMatrix().m33() != 1 : pencilled(mob);
        if (!framed && !pencilled) return;
        ResourceLocation texture = player.getSkin().texture();
        RenderType skin = RenderType.entityTranslucent(texture);
        Cut cut = pencilled ? cut(texture, true) : null;
        MultiBufferSource buffers = event.getMultiBufferSource(), thin = type -> type == skin ? new Skin(framed ? buffers.getBuffer(type) : null, shown, cut) : NOWHERE;
        again = true;
        try {
            event.getRenderer().render(player, Mth.rotLerp(event.getPartialTick(), player.yRotO, player.getYRot()), event.getPartialTick(), event.getPoseStack(), thin, event.getPackedLight());
        } finally {
            again = false;
        }
    }

    /** Their own Moss Mantle's hiding, which only they see, and in pencil too. */
    private static boolean mantled(net.minecraft.world.entity.player.Player player) {
        return player == Minecraft.getInstance().player && dev.zsskayr.merlins_inferno.item.wyvern.MossMantleItem.hides(player);
    }

    @SubscribeEvent static void frame(RenderFrameEvent.Pre event) {
        page = false;
        CUTS.clear();
    }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void hud(RenderGuiEvent.Pre event) { page = true; }
    @SubscribeEvent(priority = EventPriority.HIGHEST) static void screen(ScreenEvent.Render.Pre event) { page = true; }

    /** Once the frame is finished, and before the hand is in it. */
    @SubscribeEvent static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_LEVEL || CUTS.isEmpty()) return;
        var player = Minecraft.getInstance().player;
        var window = Minecraft.getInstance().getWindow();
        if (player == null) return;
        WyvernEntity mob = player.getVehicle() instanceof WyvernEntity ridden ? ridden : null;
        if (mob == null && !mantled(player)) return;
        float w = window.getGuiScaledWidth(), h = window.getGuiScaledHeight(), much = mob == null ? 1 : mob.gone(event.getPartialTick().getGameTimeDeltaPartialTick(false));
        CUTS.sort(Comparator.comparing(cut -> cut.rider));
        var stack = RenderSystem.getModelViewStack();
        RenderSystem.backupProjectionMatrix();
        stack.pushMatrix();
        try {
            for (Cut cut : CUTS) Silhouette.draw(0, 0, w, h, much, WyvernTuning.VEIL_DIMS, true, () -> {
                look(VIEW, LENS);
                RenderSystem.disableBlend();
                RenderSystem.disableCull();
                RenderSystem.enableDepthTest();
                RenderSystem.depthFunc(515);
                RenderSystem.depthMask(true);
                RenderSystem.setShaderColor(1, 1, 1, 1);
                // a rider has a line round them of their own, or they would be lost in the body, but for what of it is before them
                if (cut.rider) {
                    RenderSystem.colorMask(false, false, false, false);
                    for (Cut body : CUTS) if (!body.rider) body.draw();
                    RenderSystem.colorMask(true, true, true, true);
                }
                cut.draw();
                look(new Matrix4f(), new Matrix4f().setOrtho(0, w, h, 0, -1000, 1000));
            });
        } finally {
            stack.popMatrix();
            RenderSystem.applyModelViewMatrix();
            RenderSystem.restoreProjectionMatrix();
            RenderSystem.disableBlend();
            CUTS.clear();
        }
    }
    private static void look(Matrix4f view, Matrix4f lens) {
        RenderSystem.getModelViewStack().set(view);
        RenderSystem.applyModelViewMatrix();
        RenderSystem.setProjectionMatrix(lens, VertexSorting.ORTHOGRAPHIC_Z);
    }
}
