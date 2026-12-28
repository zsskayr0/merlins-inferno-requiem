package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.systems.RenderSystem;
import com.mojang.blaze3d.vertex.BufferBuilder;
import com.mojang.blaze3d.vertex.DefaultVertexFormat;
import com.mojang.blaze3d.vertex.MeshData;
import com.mojang.blaze3d.vertex.Tesselator;
import com.mojang.blaze3d.vertex.VertexBuffer;
import com.mojang.blaze3d.vertex.VertexFormat;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.renderer.GameRenderer;
import net.minecraft.client.renderer.block.model.BakedQuad;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.util.RandomSource;
import net.minecraft.world.inventory.InventoryMenu;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.neoforge.client.model.data.ModelData;
import org.joml.Matrix4f;

/** Blocks as one small model for a screen, kept on the graphics card: a large nest has hundreds, too many to draw one by one. */
final class NestModel implements AutoCloseable {
    private static final Direction[] SIDES = {Direction.UP, Direction.NORTH, Direction.SOUTH, Direction.WEST, Direction.EAST, null};
    /** Half its width, and how high it stands. */
    final float reach, height;
    private VertexBuffer buffer;

    /** Those of {@code all} from one place in it up to another; faces between them are left out, and against {@code all} when {@code within}. */
    NestModel(Map<BlockPos, BlockState> all, int from, int to, boolean within) {
        float reach = 1, height = 1;
        Map<BlockPos, BlockState> part = new java.util.LinkedHashMap<>();
        int at = 0;
        for (var e : all.entrySet()) {
            if (at >= from && at < to) part.put(e.getKey(), e.getValue());
            at++;
            reach = Math.max(reach, (float) Math.hypot(e.getKey().getX(), e.getKey().getZ()) + .7F);
            height = Math.max(height, e.getKey().getY() + 1);
        }
        this.reach = reach;
        this.height = height;
        BufferBuilder out = Tesselator.getInstance().begin(VertexFormat.Mode.QUADS, DefaultVertexFormat.POSITION_TEX_COLOR);
        part.forEach((p, state) -> add(out, within ? all : part, p, state));
        MeshData mesh = out.build();
        if (mesh == null) return;
        buffer = new VertexBuffer(VertexBuffer.Usage.STATIC);
        buffer.bind();
        buffer.upload(mesh);
        VertexBuffer.unbind();
    }

    private static boolean solid(BlockState state, BlockPos p) { return state != null && state.isSolidRender(EmptyBlockGetter.INSTANCE, p); }

    private static void add(BufferBuilder out, Map<BlockPos, BlockState> near, BlockPos p, BlockState state) {
        var mc = Minecraft.getInstance();
        var model = mc.getBlockRenderer().getBlockModel(state);
        RandomSource random = RandomSource.create();
        for (Direction side : SIDES) {
            float corner = 1;
            if (side != null) {
                BlockPos q = p.relative(side);
                BlockState next = near.get(q);
                if (solid(next, q) || state.getBlock() instanceof LeavesBlock && next != null && next.is(state.getBlock())) continue;
                // darker where others stand close, so that the shape reads
                if (side == Direction.UP) {
                    for (int x = -1; x <= 1; x++) for (int z = -1; z <= 1; z++) if (solid(near.get(q.offset(x, 0, z)), q)) corner -= .055F;
                } else {
                    if (solid(near.get(q.below()), q)) corner -= .06F;
                    if (solid(near.get(q.above()), q)) corner -= .12F;
                }
            }
            if (state.getLightEmission(EmptyBlockGetter.INSTANCE, p) > 0) corner = 1;
            random.setSeed(state.getSeed(p));
            for (BakedQuad quad : model.getQuads(state, side, random, ModelData.EMPTY, null)) {
                float light = corner * (quad.isShade() && state.getLightEmission(EmptyBlockGetter.INSTANCE, p) == 0 ? shade(quad.getDirection()) : 1);
                int tint = quad.isTinted() ? mc.getBlockColors().getColor(state, null, null, quad.getTintIndex()) : -1;
                int color = 0xff000000 | Math.round((tint >> 16 & 255) * light) << 16 | Math.round((tint >> 8 & 255) * light) << 8 | Math.round((tint & 255) * light);
                int[] v = quad.getVertices();
                int stride = v.length / 4;
                for (int i = 0; i < 4; i++) {
                    int o = i * stride;
                    out.addVertex(p.getX() - .5F + Float.intBitsToFloat(v[o]), p.getY() + Float.intBitsToFloat(v[o + 1]), p.getZ() - .5F + Float.intBitsToFloat(v[o + 2]))
                            .setUv(Float.intBitsToFloat(v[o + 4]), Float.intBitsToFloat(v[o + 5])).setColor(color);
                }
            }
        }
    }
    private static float shade(Direction side) {
        return switch (side) { case UP -> 1; case DOWN -> .5F; case NORTH, SOUTH -> .8F; default -> .64F; };
    }

    /** Where the pose is, its middle at the origin. Below full strength only what is nearest shows, not every wall behind it. */
    void draw(GuiGraphics g, float red, float green, float blue, float alpha) {
        if (buffer == null || alpha <= .01F) return;
        var atlas = Minecraft.getInstance().getTextureManager().getTexture(InventoryMenu.BLOCK_ATLAS);
        atlas.setFilter(false, true);
        RenderSystem.setShaderTexture(0, InventoryMenu.BLOCK_ATLAS);
        RenderSystem.enableDepthTest();
        RenderSystem.depthMask(true);
        RenderSystem.disableCull();
        RenderSystem.enableBlend();
        RenderSystem.defaultBlendFunc();
        RenderSystem.setShaderColor(red, green, blue, alpha);
        Matrix4f at = new Matrix4f(RenderSystem.getModelViewMatrix()).mul(g.pose().last().pose());
        buffer.bind();
        if (alpha < 1) {
            RenderSystem.colorMask(false, false, false, false);
            buffer.drawWithShader(at, RenderSystem.getProjectionMatrix(), GameRenderer.getPositionTexColorShader());
            RenderSystem.colorMask(true, true, true, true);
        }
        buffer.drawWithShader(at, RenderSystem.getProjectionMatrix(), GameRenderer.getPositionTexColorShader());
        VertexBuffer.unbind();
        RenderSystem.setShaderColor(1, 1, 1, 1);
        RenderSystem.enableCull();
        atlas.setFilter(false, false);
    }

    @Override public void close() {
        if (buffer != null) buffer.close();
        buffer = null;
    }
}
