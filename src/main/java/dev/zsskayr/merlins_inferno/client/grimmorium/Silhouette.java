package dev.zsskayr.merlins_inferno.client.grimmorium;

import com.mojang.blaze3d.pipeline.RenderTarget;
import com.mojang.blaze3d.pipeline.TextureTarget;
import com.mojang.blaze3d.platform.GlStateManager.DestFactor;
import com.mojang.blaze3d.platform.GlStateManager.SourceFactor;
import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import org.joml.Matrix4f;

/**
 * The shape of a creature not yet seen, drawn as in pencil on the dark: a faint wash, a line round its edge and slanting
 * hatching, and nothing of its own colours. Whatever {@code mask} draws is drawn first into a buffer of its own; only
 * where it covered is then lit, and that light is added over the window.
 */
public final class Silhouette {
    /** The pencil's colour, as the scale man is drawn. */
    private static final float R = 0xd8 / 255F, G = 0xcc / 255F, B = 0xb4 / 255F;
    private static final float WASH = .07F, HATCH = .2F, EDGE = .5F;
    /** Hatching runs up to the right, a line every so many GUI pixels. */
    private static final int STEP = 7;
    private static RenderTarget shape, edge;

    private Silhouette() {}

    /** Draws what {@code mask} draws inside the box, as a pencilled shape at {@code strength} (0 to 1). */
    static void draw(GuiGraphics g, float x0, float y0, float x1, float y1, float strength, Runnable mask) {
        g.flush();
        draw(x0, y0, x1, y1, strength, 0, false, () -> {
            mask.run();
            g.flush();
        });
    }
    /**
     * Out in the world, by daylight too: what is behind the shape is darkened by {@code dim} first, or the pencil would be lost
     * on a bright sky, and with {@code among} whatever stands before it hides it. {@code mask} leaves the window's own view set.
     */
    public static void draw(float x0, float y0, float x1, float y1, float strength, float dim, boolean among, Runnable mask) {
        var mc = Minecraft.getInstance();
        RenderTarget main = mc.getMainRenderTarget();
        shape = fit(shape, main);
        edge = fit(edge, main);
        float w = mc.getWindow().getGuiScaledWidth(), h = mc.getWindow().getGuiScaledHeight();
        try {
            shape.setClearColor(0, 0, 0, 0);
            shape.clear(Minecraft.ON_OSX);
            if (among) shape.copyDepthFrom(main);
            shape.bindWrite(true);
            mask.run();

            RenderSystem.disableDepthTest();
            RenderSystem.enableBlend();
            RenderSystem.disableCull();
            // The edge: the shape pushed a pixel each way, less the shape itself, then given the pencil's colour.
            edge.setClearColor(0, 0, 0, 0);
            edge.clear(Minecraft.ON_OSX);
            edge.bindWrite(true);
            RenderSystem.defaultBlendFunc();
            for (int[] d : new int[][] {{1, 0}, {-1, 0}, {0, 1}, {0, -1}}) blit(shape, x0, y0, x1, y1, d[0], d[1], w, h);
            RenderSystem.blendFuncSeparate(SourceFactor.ZERO, DestFactor.ONE_MINUS_SRC_ALPHA, SourceFactor.ZERO, DestFactor.ONE_MINUS_SRC_ALPHA);
            blit(shape, x0, y0, x1, y1, 0, 0, w, h);
            gate();
            quad(x0, y0, x1, y1, EDGE);

            // The shape: a wash, then the hatching over it, each only where the shape is.
            shape.bindWrite(true);
            gate();
            quad(x0, y0, x1, y1, WASH);
            hatch(x0, y0, x1, y1, HATCH);

            // Both added over the window, as light on the dark.
            main.bindWrite(true);
            if (dim > 0) {
                RenderSystem.blendFuncSeparate(SourceFactor.ZERO, DestFactor.ONE_MINUS_SRC_ALPHA, SourceFactor.ZERO, DestFactor.ONE);
                RenderSystem.setShaderColor(1, 1, 1, dim * strength);
                blit(shape, x0, y0, x1, y1, 0, 0, w, h);
            }
            RenderSystem.blendFunc(SourceFactor.ONE, DestFactor.ONE);
            RenderSystem.setShaderColor(strength, strength, strength, 1);
            blit(shape, x0, y0, x1, y1, 0, 0, w, h);
            blit(edge, x0, y0, x1, y1, 0, 0, w, h);
        } finally {
            RenderSystem.setShaderColor(1, 1, 1, 1);
            RenderSystem.defaultBlendFunc();
            RenderSystem.enableCull();
            RenderSystem.enableDepthTest();
            main.bindWrite(true);
        }
    }

    private static RenderTarget fit(RenderTarget target, RenderTarget main) {
        if (target == null) target = new TextureTarget(main.width, main.height, true, Minecraft.ON_OSX);
        if (main.isStencilEnabled() && !target.isStencilEnabled()) target.enableStencil(); // or its depth could not be copied
        if (target.width != main.width || target.height != main.height) target.resize(main.width, main.height, Minecraft.ON_OSX);
        return target;
    }

    /** What is drawn next keeps its colour only as far as the shape already there covers, and leaves its cover. */
    private static void gate() {
        RenderSystem.blendFuncSeparate(SourceFactor.DST_ALPHA, DestFactor.ZERO, SourceFactor.ZERO, DestFactor.ONE);
    }

    /** A target's picture over the box, moved by (dx, dy). */
    private static void blit(RenderTarget from, float x0, float y0, float x1, float y1, float dx, float dy, float w, float h) {
        RenderSystem.setShader(GameRenderer::getPositionTexShader);
        RenderSystem.setShaderTexture(0, from.getColorTextureId());
        Matrix4f m = new Matrix4f();
        var b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX);
        b.addVertex(m, x0 + dx, y0 + dy, 0).setUv(x0 / w, 1 - y0 / h);
        b.addVertex(m, x0 + dx, y1 + dy, 0).setUv(x0 / w, 1 - y1 / h);
        b.addVertex(m, x1 + dx, y1 + dy, 0).setUv(x1 / w, 1 - y1 / h);
        b.addVertex(m, x1 + dx, y0 + dy, 0).setUv(x1 / w, 1 - y0 / h);
        BufferUploader.drawWithShader(b.buildOrThrow());
    }

    private static void quad(float x0, float y0, float x1, float y1, float light) {
        RenderSystem.setShader(GameRenderer::getPositionShader);
        RenderSystem.setShaderColor(R * light, G * light, B * light, 1);
        Matrix4f m = new Matrix4f();
        var b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        b.addVertex(m, x0, y0, 0);
        b.addVertex(m, x0, y1, 0);
        b.addVertex(m, x1, y1, 0);
        b.addVertex(m, x1, y0, 0);
        BufferUploader.drawWithShader(b.buildOrThrow());
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }

    /** Lines a pixel wide, rising to the right, laid on the window's own grid so they stay put as the shape turns. */
    private static void hatch(float x0, float y0, float x1, float y1, float light) {
        RenderSystem.setShader(GameRenderer::getPositionShader);
        RenderSystem.setShaderColor(R * light, G * light, B * light, 1);
        Matrix4f m = new Matrix4f();
        float tall = y1 - y0;
        var b = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION);
        for (float k = (float) Math.floor((x0 - tall + y1) / STEP) * STEP - y1; k < x1; k += STEP) {
            b.addVertex(m, k, y1, 0);
            b.addVertex(m, k + 1, y1, 0);
            b.addVertex(m, k + 1 + tall, y0, 0);
            b.addVertex(m, k + tall, y0, 0);
        }
        var built = b.build();
        if (built != null) BufferUploader.drawWithShader(built);
        RenderSystem.setShaderColor(1, 1, 1, 1);
    }
}
