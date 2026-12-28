package dev.zsskayr.merlins_inferno.client.nest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.nest.NestLife.Moving;
import dev.zsskayr.merlins_inferno.client.nest.NestLife.Place;
import dev.zsskayr.merlins_inferno.nest.NestBlockEntity;
import dev.zsskayr.merlins_inferno.nest.NestContent;
import dev.zsskayr.merlins_inferno.nest.NestPlan;
import dev.zsskayr.merlins_inferno.nest.NestSigns;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.LevelRenderer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.RenderTypeHelper;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.model.data.ModelData;

/** What a Nest block shows of itself while it builds, and the air about it afterwards. The block and what stands of the nest are the world's own. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
final class NestRenderer implements BlockEntityRenderer<NestBlockEntity> {
    private static final ResourceLocation SHEET = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/entity/nest/air.png");
    /** How far off any of it is drawn, and from where it thins out, in blocks from its outside. */
    private static final double SEEN = 40, THINS = 30;

    /** What is known of one as it was planned: its drawing and its places. */
    private record Drawn(NestPlan plan, NestLife life, List<Place> places) {}
    private final Map<NestBlockEntity, Drawn> drawn = new WeakHashMap<>();

    @SubscribeEvent static void renderers(EntityRenderersEvent.RegisterRenderers event) { event.registerBlockEntityRenderer(NestContent.NEST_ENTITY.get(), context -> new NestRenderer()); }

    private Drawn of(NestBlockEntity nest) {
        NestPlan plan = nest.plan();
        Drawn had = drawn.get(nest);
        if (had == null || had.plan != plan) drawn.put(nest, had = new Drawn(plan, new NestLife(nest.kind(), nest.size().across / 2.0), places(plan)));
        return had;
    }
    static List<Place> places(NestPlan plan) {
        var all = new java.util.HashSet<BlockPos>();
        for (NestPlan.Cell c : plan.cells) if (c.material() != NestPlan.Material.FLOWERS) all.add(c.pos());
        List<Place> places = new ArrayList<>(plan.cells.size());
        for (NestPlan.Cell c : plan.cells) {
            int open = 0;
            for (Direction side : Direction.values()) if (!all.contains(c.pos().relative(side)) && (c.pos().getY() >= 0 || side == Direction.UP)) open |= 1 << side.ordinal();
            boolean flower = c.material() == NestPlan.Material.FLOWERS;
            places.add(new Place(c.pos().getX(), c.pos().getY(), c.pos().getZ(), flower ? 0 : open, flower ? c.with(c.best()) : null));
        }
        return places;
    }

    @Override public void render(NestBlockEntity nest, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
        NestSigns signs = nest.signs();
        if (nest.kind() == null || !signs.ready() || !(nest.getLevel() instanceof ClientLevel level)) return;
        Minecraft mc = Minecraft.getInstance();
        var camera = mc.gameRenderer.getMainCamera();
        double away = camera.getPosition().distanceTo(nest.getBlockPos().getCenter()) - nest.size().across / 2.0;
        if (away > SEEN) return;
        Drawn it = of(nest);
        NestLife life = it.life;
        var left = camera.getLeftVector();
        var up = camera.getUpVector();
        life.begin(signs.clock(partial), new double[]{-left.x, -left.y, -left.z}, new double[]{up.x, up.y, up.z});
        Vec3 corner = Vec3.atLowerCornerOf(nest.getBlockPos());
        for (NestSigns.Gift gift : signs.gifts()) life.given(gift.of, hand(level.getEntity(gift.by), corner, partial), gift.age(partial));
        for (NestSigns.Coming c : signs.coming()) {
            if (c.cell >= it.places.size()) continue;
            Place place = it.places.get(c.cell);
            if (c.stood(partial) >= 0) {
                if (nest.stands(c.cell)) life.lately(place, c.stood(partial));
                continue;
            }
            BlockState state = nest.comes(c.cell);
            if (state != null) life.comes(place, state, c.way(partial), c.cell);
        }
        double k = signs.air(partial) * Math.clamp((SEEN - away) / (SEEN - THINS), 0, 1), dark = Math.clamp((1 - level.getSkyDarken(partial)) / .6, 0, 1), ended = signs.ended(partial);
        if (!signs.whole()) life.works(k);
        life.air(k, signs.far(partial), ended, signs.whole(), level.dimensionType().hasSkyLight() ? dark : 0);
        if (ended >= 0 && ended < NestSigns.ENDS / 20.0) life.ends(ended, it.places);

        int about = LevelRenderer.getLightColor(level, nest.getBlockPos().above());
        for (Moving m : life.moving) block(mc, level, nest.getBlockPos(), m, pose, buffers, about);
        life.solid.draw(buffers.getBuffer(RenderType.entityCutoutNoCull(SHEET)), pose.last(), about);
        life.light.draw(buffers.getBuffer(RenderType.eyes(SHEET)), pose.last(), LightTexture.FULL_BRIGHT);
    }
    /** Where it is given from; out of the air over it when nobody is to be seen. */
    private static double[] hand(Entity by, Vec3 corner, float partial) {
        Vec3 at = by == null ? new Vec3(.5, 2.4, .5) : by.getPosition(partial).add(0, by.getBbHeight() * .65, 0).add(Vec3.directionFromRotation(0, by.getViewYRot(partial)).scale(.5)).subtract(corner);
        return new double[]{at.x, at.y, at.z};
    }
    private static void block(Minecraft mc, ClientLevel level, BlockPos nest, Moving m, PoseStack pose, MultiBufferSource buffers, int about) {
        BlockPos in = nest.offset((int) Math.floor(m.x()), (int) Math.floor(m.y()), (int) Math.floor(m.z()));
        int there = LevelRenderer.getLightColor(level, in), light = m.heat() > 0 ? LightTexture.FULL_BRIGHT : LightTexture.pack(Math.max(LightTexture.block(there), LightTexture.block(about)), Math.max(LightTexture.sky(there), LightTexture.sky(about)));
        pose.pushPose();
        pose.translate(m.x(), m.y(), m.z());
        pose.mulPose(Axis.YP.rotation((float) m.turn()));
        pose.mulPose(Axis.XP.rotation((float) m.tip()));
        if (m.state() == null) {
            pose.scale((float) m.wide() * 1.6F, (float) m.high() * 1.6F, (float) m.wide() * 1.6F);
            mc.getItemRenderer().renderStatic(m.item(), ItemDisplayContext.FIXED, light, OverlayTexture.NO_OVERLAY, pose, buffers, level, 0);
        } else {
            pose.scale((float) m.wide(), (float) m.high(), (float) m.wide());
            pose.translate(-.5, -.5, -.5);
            var model = mc.getBlockRenderer().getBlockModel(m.state());
            int tint = mc.getBlockColors().getColor(m.state(), level, in, 0);
            for (RenderType type : model.getRenderTypes(m.state(), RandomSource.create(42), ModelData.EMPTY)) mc.getBlockRenderer().getModelRenderer().renderModel(pose.last(), buffers.getBuffer(RenderTypeHelper.getEntityRenderType(type, false)),
                    m.state(), model, (tint >> 16 & 255) / 255F, (tint >> 8 & 255) / 255F, (tint & 255) / 255F, light, OverlayTexture.NO_OVERLAY, ModelData.EMPTY, type);
            if (m.heat() > 0) heats(m.heat(), pose, buffers);
        }
        pose.popPose();
    }
    private static final Place WHOLE = new Place(0, 0, 0, 63, null);
    private static final NestLife SKIN = new NestLife(dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies.SOLSTICE, 1);
    private static void heats(double heat, PoseStack pose, MultiBufferSource buffers) {
        SKIN.light.clear();
        SKIN.glows(WHOLE, heat);
        SKIN.light.draw(buffers.getBuffer(RenderType.eyes(SHEET)), pose.last(), LightTexture.FULL_BRIGHT);
    }

    @Override public AABB getRenderBoundingBox(NestBlockEntity nest) {
        double r = nest.size() == null ? 2 : nest.size().across * .7 + 5;
        return new AABB(nest.getBlockPos()).inflate(r, 1, r).expandTowards(0, r, 0);
    }
    @Override public int getViewDistance() { return 64; }
}
