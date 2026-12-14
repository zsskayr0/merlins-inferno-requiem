package dev.zsskayr.merlins_inferno.client;

import java.text.Normalizer;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.Font;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.block.BlockRenderDispatcher;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.blockentity.BlockEntityRendererProvider;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.Style;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ModelEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.block.tomb.CandleHolder;
import dev.zsskayr.merlins_inferno.block.tomb.CandleSockets;
import dev.zsskayr.merlins_inferno.block.tomb.EpitaphHolder;
import dev.zsskayr.merlins_inferno.block.tomb.FuneraryBlock;
import dev.zsskayr.merlins_inferno.block.tomb.FuneraryLayout;
import dev.zsskayr.merlins_inferno.block.tomb.FuneraryLid;
import dev.zsskayr.merlins_inferno.block.tomb.SarcophagusBlockEntity;
import dev.zsskayr.merlins_inferno.block.tomb.TombEpitaph;

/**
 * Draws what a tomb or sarcophagus cannot bake into its block model: the epitaph on its blank plaque (like sign text),
 * the candles stood on its wax stubs, and the stone lid of a sarcophagus while it slides. Each part returns at once
 * when there is nothing to draw, so a graveyard of blank, candleless, closed monuments costs nothing here.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public class FuneraryRenderer<T extends BlockEntity & EpitaphHolder> implements BlockEntityRenderer<T> {
    public static final ResourceLocation ANCIENT_FONT = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "ancient");
    private static final Style ANCIENT = Style.EMPTY.withFont(ANCIENT_FONT);
    /** Engraved look: dark grooves in pale stone, pale grooves in dark stone. */
    private static final int ON_STONE = 0xFF26221F;
    private static final int ON_DARK = 0xFF8E8A84;
    /** Sign text size (1/96 of a block per font unit) is the largest an epitaph gets. */
    private static final float MAX_SCALE = 1.0F / 96.0F;

    private final Font font;
    private final BlockRenderDispatcher blocks;

    public FuneraryRenderer(BlockEntityRendererProvider.Context context) {
        this.font = context.getFont();
        this.blocks = context.getBlockRenderDispatcher();
    }

    // --- lid models: one per cell the lid crosses, per material; baked standalone so the renderer can move them ---

    private static ModelResourceLocation lidModel(FuneraryLayout layout, int variant, String material, int[] cell) {
        String name = layout.depth == 1 ? "c" + cell[0] + "_r" + cell[2] : "c" + cell[0] + "_d" + cell[1] + "_r" + cell[2];
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID,
                "block/" + layout.family() + "/" + layout.key(variant) + "/" + material + "/lid_" + name));
    }

    @SubscribeEvent
    static void onRegisterModels(ModelEvent.RegisterAdditional event) {
        for (FuneraryLayout layout : FuneraryLayout.values()) {
            for (int v = 0; v < layout.variants(); v++) {
                if (layout.lid(v) == null) {
                    continue;
                }
                for (String material : layout.materials()) {
                    for (int[] cell : layout.lidCells(v)) {
                        event.register(lidModel(layout, v, material, cell));
                    }
                }
            }
        }
    }

    @Override
    public void render(T tomb, float partialTick, PoseStack poseStack, MultiBufferSource buffers, int light, int overlay) {
        BlockState state = tomb.getBlockState();
        if (!(state.getBlock() instanceof FuneraryBlock block)) {
            return;
        }
        renderEpitaph(tomb, block, state, partialTick, poseStack, buffers, light);
        if (tomb instanceof CandleHolder holder) {
            renderCandles(holder.candles(), block, state, tomb, poseStack, buffers, overlay);
        }
        if (tomb instanceof SarcophagusBlockEntity sarcophagus && sarcophagus.drawsLid()) {
            renderLid(sarcophagus, block, state, partialTick, poseStack, buffers, overlay);
        }
    }

    /**
     * Model space: the block's facing, around the origin cell (a flipped one shows its last column at the origin), raised
     * as far as a buried coffin rises from its soil.
     */
    private static void facing(PoseStack poseStack, FuneraryBlock block, BlockState state) {
        int turns = switch (state.getValue(FuneraryBlock.FACING)) {
            case EAST -> 1;
            case SOUTH -> 2;
            case WEST -> 3;
            default -> 0;
        };
        poseStack.translate(0.5, 0.0, 0.5);
        poseStack.mulPose(Axis.YP.rotationDegrees(-90.0F * turns));
        poseStack.translate(-0.5, 0.0, -0.5);
        if (block.flipped(state)) {
            poseStack.translate(-(block.layout().cols - 1), 0.0, 0.0);
        }
        poseStack.translate(0.0, block.burialDy(state) / 16.0, 0.0);
    }

    /** Moves the pose (already in model space) along with the lid, as far as it has opened this frame. */
    private static void lidPose(PoseStack poseStack, FuneraryLid lid, float progress, double jitter) {
        float eased = lid.ease(progress);
        float k = lid.tilt(eased);
        poseStack.translate((lid.cx + lid.slideX(eased) + jitter) / 16.0, (lid.cy + lid.slideY(eased)) / 16.0,
                (lid.cz + lid.slideZ(eased)) / 16.0);
        poseStack.mulPose(Axis.ZP.rotationDegrees(lid.rz * k));
        poseStack.mulPose(Axis.YP.rotationDegrees(lid.ry * k));
        poseStack.mulPose(Axis.XP.rotationDegrees(lid.rx * k));
        poseStack.translate(-lid.cx / 16.0, -lid.cy / 16.0, -lid.cz / 16.0);
    }

    // --- the lid ---

    private void renderLid(SarcophagusBlockEntity sarcophagus, FuneraryBlock block, BlockState state, float partialTick,
            PoseStack poseStack, MultiBufferSource buffers, int overlay) {
        FuneraryLid lid = sarcophagus.lid();
        Level level = sarcophagus.getLevel();
        if (lid == null || level == null) {
            return;
        }
        int variant = block.variant(state);
        float progress = block.isOpen(state) ? sarcophagus.lidProgress(partialTick) : 0.0F;
        double jitter = 0.0;
        if (lid.isStraining(progress)) { // the stone shudders as it breaks loose (or grinds home)
            double t = level.getGameTime() + partialTick;
            jitter = Math.sin(t * 2.9) * 0.12 + Math.sin(t * 7.3) * 0.06;
        }
        poseStack.pushPose();
        facing(poseStack, block, state);
        lidPose(poseStack, lid, progress, jitter);
        BlockPos origin = sarcophagus.getBlockPos();
        RenderType type = RenderType.cutout();
        String material = block.material();
        for (int[] cell : block.layout().lidCells(variant)) {
            BakedModel model = Minecraft.getInstance().getModelManager().getModel(lidModel(block.layout(), variant, material, cell));
            poseStack.pushPose();
            poseStack.translate(cell[0], cell[2], cell[1]);
            // lit and shaded from the cell it closes, like the baked lid it replaces
            BlockPos at = block.cellAt(origin, state, cell[0], cell[1], cell[2]);
            this.blocks.getModelRenderer().tesselateBlock(level, model, state, at, poseStack, buffers.getBuffer(type), false,
                    RandomSource.create(), 42L, overlay, ModelData.EMPTY, type);
            poseStack.popPose();
        }
        poseStack.popPose();
    }

    // --- candles ---

    private void renderCandles(CandleSockets candles, FuneraryBlock block, BlockState state, BlockEntity be, PoseStack poseStack,
            MultiBufferSource buffers, int overlay) {
        double[][] sockets = block.sockets(state);
        Level level = be.getLevel();
        if (sockets.length == 0 || level == null) {
            return;
        }
        for (int i = 0; i < sockets.length; i++) {
            if (!candles.has(i)) {
                continue;
            }
            double[] s = sockets[i];
            Vec3 world = block.modelToWorld(be.getBlockPos(), state, s[0], s[1] + 3, s[2]);
            int light = LevelRenderer.getLightColor(level, BlockPos.containing(world));
            poseStack.pushPose();
            facing(poseStack, block, state);
            // the vanilla single candle stands in the middle of its block
            poseStack.translate((s[0] - 8.0) / 16.0, s[1] / 16.0, (s[2] - 8.0) / 16.0);
            this.blocks.renderSingleBlock(CandleSockets.candleState(candles.get(i), candles.isLit(i)), poseStack, buffers, light, overlay,
                    ModelData.EMPTY, RenderType.cutout());
            poseStack.popPose();
        }
    }

    // --- the epitaph ---

    private void renderEpitaph(T tomb, FuneraryBlock block, BlockState state, float partialTick, PoseStack poseStack,
            MultiBufferSource buffers, int light) {
        TombEpitaph epitaph = tomb.epitaph();
        double[][] plaques = tomb.plaques();
        if (epitaph == null || epitaph.isEmpty() || plaques.length == 0) {
            return;
        }
        List<FormattedCharSequence> lines = new ArrayList<>();
        int widest = 1;
        for (String line : epitaph.lines()) {
            FormattedCharSequence seq = epitaph.ancient()
                    ? Component.literal(runic(line)).withStyle(ANCIENT).getVisualOrderText()
                    : Component.literal(line).getVisualOrderText();
            lines.add(seq);
            widest = Math.max(widest, this.font.width(seq));
        }
        // pale scratches on dark stone and on a coffin's iron plate, dark grooves in pale stone
        int color = state.getBlock().defaultMapColor() == MapColor.DEEPSLATE || "coffin".equals(block.layout().family()) ? ON_DARK : ON_STONE;
        int textHeight = lines.size() * this.font.lineHeight - 1;
        for (double[] p : plaques) {
            double width = (p[2] - p[0] - 1.0) / 16.0;
            double height = (p[3] - p[1] - 1.0) / 16.0;
            float scale = (float) Math.min(MAX_SCALE, Math.min(width / widest, height / textHeight));
            poseStack.pushPose();
            facing(poseStack, block, state);
            // a plate on a lid goes wherever the lid is
            if (p.length > 12 && p[12] == 1 && tomb instanceof SarcophagusBlockEntity sarcophagus && sarcophagus.drawsLid()
                    && sarcophagus.lid() != null) {
                lidPose(poseStack, sarcophagus.lid(), block.isOpen(state) ? sarcophagus.lidProgress(partialTick) : 0.0F, 0.0);
            }
            if (p[5] == 4) { // lying face up (x1, z1, x2, z2, top y), read from the foot: its top line towards the head
                poseStack.translate((p[0] + p[2]) / 32.0, p[4] / 16.0 + 0.004, (p[1] + p[3]) / 32.0);
                poseStack.mulPose(Axis.XP.rotationDegrees(-90.0F));
                poseStack.scale(scale, -scale, scale);
                drawLines(lines, textHeight, color, poseStack, buffers, light);
                poseStack.popPose();
                continue;
            }
            // a leaning slab carries its plaque with it
            if (p[5] != 0) {
                poseStack.translate(p[7] / 16.0, p[8] / 16.0, p[9] / 16.0);
                Axis axis = p[5] == 1 ? Axis.XP : p[5] == 2 ? Axis.YP : Axis.ZP;
                poseStack.mulPose(axis.rotationDegrees((float) p[6]));
                poseStack.translate(-p[7] / 16.0, -p[8] / 16.0, -p[9] / 16.0);
            }
            poseStack.translate((p[0] + p[2]) / 32.0, (p[1] + p[3]) / 32.0, p[4] / 16.0 - 0.004);
            poseStack.mulPose(Axis.YP.rotationDegrees(180.0F)); // text faces north, like the tomb's front
            poseStack.scale(scale, -scale, scale);
            drawLines(lines, textHeight, color, poseStack, buffers, light);
            poseStack.popPose();
        }
    }

    private void drawLines(List<FormattedCharSequence> lines, int textHeight, int color, PoseStack poseStack, MultiBufferSource buffers,
            int light) {
        float y = -textHeight / 2.0F;
        for (FormattedCharSequence line : lines) {
            this.font.drawInBatch(line, -this.font.width(line) / 2.0F, y, color, false, poseStack.last().pose(), buffers,
                    Font.DisplayMode.POLYGON_OFFSET, 0, light);
            y += this.font.lineHeight;
        }
    }

    /** The rune font only has A-Z, digits and a little punctuation: upper-case and strip accents. */
    private static String runic(String text) {
        return Normalizer.normalize(text, Normalizer.Form.NFD).replaceAll("\\p{M}", "").toUpperCase(Locale.ROOT);
    }

    @Override
    public boolean shouldRenderOffScreen(T tomb) {
        return true; // the plaque, a candle or the lid of a wide monument can be in a cell other than the origin
    }

    /** The whole monument and its lid slid off the rim. */
    @Override
    public AABB getRenderBoundingBox(T tomb) {
        if (tomb.getBlockState().getBlock() instanceof FuneraryBlock block) {
            FuneraryLayout l = block.layout();
            return new AABB(tomb.getBlockPos()).inflate(Math.max(l.cols, l.depth) + 1, l.rows + 1, Math.max(l.cols, l.depth) + 1);
        }
        return new AABB(tomb.getBlockPos());
    }

    @Override
    public int getViewDistance() {
        return 48;
    }
}
