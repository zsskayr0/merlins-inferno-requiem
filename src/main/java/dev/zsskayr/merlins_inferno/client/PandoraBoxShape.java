package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.BufferUploader;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexFormat;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import java.util.List;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import org.joml.Matrix4f;
import org.joml.Quaternionf;
import org.joml.Vector3f;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.GeoBone;

/** The Box's own model in a screen, at any moment of its opening clip. */
final class PandoraBoxShape {
    private static final ResourceLocation MODEL = at("geo/pandora_box.geo.json"), TEXTURE = at("textures/block/pandora_box.png"), EYES = at("textures/block/pandora_box_glowmask.png");
    private static ResourceLocation at(String path) { return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path); }
    /** The lid in the clip {@code animation.pandora_box.open}: seconds, and how far it is up in degrees. */
    private static final float[] TIMES = {0, .375F, .4167F, .4583F, .5F, .5416F, .575F, .6041F, .625F, .65F}, LID = {0, 0, 32.2F, 76.7F, 110, 122.4F, 120, 116.9F, 113, 110};
    private static final Vector3f LIGHT = new Vector3f(-.3F, .7F, .64F);

    /** Its foot at {@code x, foot}, {@code size} units a pixel of the model; {@code light} 1 as painted, {@code eyes} how strongly they shine. */
    static void draw(GuiGraphics g, float x, float foot, float size, Quaternionf turn, float clip, float light, float alpha, float eyes) {
        if (alpha <= .01F) return;
        g.flush();
        g.pose().pushPose();
        g.pose().translate(x, foot, 600);
        g.pose().scale(size * 16, -size * 16, size * 16);
        g.pose().mulPose(turn);
        Matrix4f at = new Matrix4f(g.pose().last().pose());
        g.pose().popPose();
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShader(GameRenderer::getPositionTexColorShader);
        if (alpha < 1) {
            // first only how far away it is, so that its back does not show through
            RenderSystem.colorMask(false, false, false, false);
            all(TEXTURE, at, turn, clip, light, alpha);
            RenderSystem.colorMask(true, true, true, true);
        }
        all(TEXTURE, at, turn, clip, light, alpha);
        if (eyes > .01F) all(EYES, at, turn, clip, 0, alpha * eyes);
        RenderSystem.enableCull();
    }

    private static void all(ResourceLocation texture, Matrix4f at, Quaternionf turn, float clip, float light, float alpha) {
        var model = GeckoLibCache.getBakedModels().get(MODEL);
        if (model == null) return;
        BufferBuilder to = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        bones(model.topLevelBones(), to, at, turn, clip, light, alpha);
        var mesh = to.build();
        if (mesh == null) return;
        RenderSystem.setShaderTexture(0, texture);
        BufferUploader.drawWithShader(mesh);
    }

    private static void bones(List<GeoBone> bones, BufferBuilder to, Matrix4f above, Quaternionf turn, float clip, float light, float alpha) {
        for (GeoBone bone : bones) {
            Matrix4f at = new Matrix4f(above);
            Quaternionf turned = turn;
            if (bone.getName().equals("lid")) {
                float up = (float) Math.toRadians(lid(clip)), px = bone.getPivotX() / 16, py = bone.getPivotY() / 16, pz = bone.getPivotZ() / 16;
                float shaken = clip > 0 && clip < .375F ? .25F * Mth.sin(clip / .15F * Mth.PI) : 0;
                at.translate(px + shaken / 16, py, pz).rotateX(up).translate(-px, -py, -pz);
                turned = new Quaternionf(turn).rotateX(up);
            } else if (bone.getName().startsWith("lock_")) at.translate(0, 2 * lock(bone.getName(), clip) / 16, 0);
            for (var cube : bone.getCubes()) for (var quad : cube.quads()) {
                if (quad == null) continue;
                Vector3f n = turned.transform(new Vector3f(quad.normal()));
                float lit = light <= 0 ? 1 : light * (.72F + .28F * Math.abs(n.dot(LIGHT)));
                for (var v : quad.vertices()) to.addVertex(at, v.position().x, v.position().y, v.position().z).setUv(v.texU(), v.texV()).setColor(lit, lit, lit, alpha);
            }
            bones(bone.getChildBones(), to, at, turned, clip, light, alpha);
        }
    }

    static float lid(float clip) {
        for (int i = 1; i < TIMES.length; i++) if (clip < TIMES[i]) return Mth.lerp((clip - TIMES[i - 1]) / (TIMES[i] - TIMES[i - 1]), LID[i - 1], LID[i]);
        return LID[LID.length - 1];
    }
    /** They spring one after the other: left, middle, right. */
    private static float lock(String name, float clip) {
        float from = name.endsWith("l") ? 0 : name.endsWith("c") ? .125F : .25F;
        return PandoraOpening.part(clip, from, from + .125F);
    }

    private PandoraBoxShape() {}
}
