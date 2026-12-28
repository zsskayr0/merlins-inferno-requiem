package dev.zsskayr.merlins_inferno.client.nest;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.nest.EggBirth;
import dev.zsskayr.merlins_inferno.nest.EggData;
import dev.zsskayr.merlins_inferno.nest.EggShape;
import dev.zsskayr.merlins_inferno.nest.EggSigns;
import dev.zsskayr.merlins_inferno.nest.LooseEgg;
import dev.zsskayr.merlins_inferno.nest.NestContent;
import dev.zsskayr.merlins_inferno.nest.WyvernEggBlock;
import dev.zsskayr.merlins_inferno.nest.WyvernEggBlockEntity;
import dev.zsskayr.merlins_inferno.nest.WyvernEggItem;
import java.util.EnumMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.BlockEntityWithoutLevelRenderer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.blockentity.BlockEntityRenderer;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.client.renderer.entity.EntityRendererProvider;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.texture.TextureAtlas;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.HumanoidArm;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.extensions.common.IClientItemExtensions;
import net.neoforged.neoforge.client.extensions.common.RegisterClientExtensionsEvent;

/** An egg wherever it is seen: planted, falling, in a slot, and under the arm of whoever has it. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class EggRenderers {
    private EggRenderers() {}

    @SubscribeEvent static void renderers(EntityRenderersEvent.RegisterRenderers event) {
        event.registerBlockEntityRenderer(NestContent.EGG_ENTITY.get(), context -> new Planted());
        event.registerEntityRenderer(NestContent.LOOSE_EGG.get(), Loose::new);
    }
    @SubscribeEvent static void layers(EntityRenderersEvent.AddLayers event) {
        for (var skin : event.getSkins()) if (event.getSkin(skin) instanceof LivingEntityRenderer<?, ?> renderer) add(renderer);
    }
    @SuppressWarnings("unchecked") private static void add(LivingEntityRenderer<?, ?> renderer) {
        var player = (LivingEntityRenderer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>>) renderer;
        player.addLayer(new Carried(player));
    }
    @SubscribeEvent static void items(RegisterClientExtensionsEvent event) {
        event.registerItem(new Held(), NestContent.EGG_ITEMS.values().stream().map(i -> (net.minecraft.world.item.Item) i.get()).toArray(net.minecraft.world.item.Item[]::new));
    }

    /** Standing where it was planted, with all that it shows of itself, until what is left of it is gone. */
    private static final class Planted implements BlockEntityRenderer<WyvernEggBlockEntity> {
        /** How far off what goes on about it is still drawn, in blocks. */
        private static final double SEEN = 40;
        private static final Map<WyvernSpecies, EggLife> LIVES = new EnumMap<>(WyvernSpecies.class);
        @Override public void render(WyvernEggBlockEntity egg, float partial, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
            boolean nested = egg.getLevel() != null && WyvernEggBlock.inNest(egg.getLevel(), egg.getBlockPos());
            double raised = nested ? EggBirth.RAISED : 0;
            float turned = Math.floorMod(egg.data().seed(), 4) * 90;
            pose.pushPose();
            pose.translate(.5, nested ? -1 : 0, .5);
            pose.mulPose(Axis.YP.rotationDegrees(turned));
            EggSigns signs = egg.signs();
            if (egg.getLevel() == null || !signs.ready()) {
                pose.translate(0, raised, 0);
                EggModel.render(egg.species(), egg.data(), pose, buffers, light);
            } else {
                EggLife life = LIVES.computeIfAbsent(egg.species(), EggLife::new);
                var camera = Minecraft.getInstance().gameRenderer.getMainCamera();
                boolean near = camera.getPosition().distanceToSqr(egg.getBlockPos().getCenter()) < SEEN * SEEN;
                double away = Math.toRadians(turned);
                life.at(new EggLife.Moment(signs.day(partial), signs.birth(partial), signs.clock(partial), signs.live(partial), signs.near(partial), signs.front(partial) - away,
                        signs.pulse(partial), signs.boil(partial), raised, nested), near);
                if (near) life.glare(local(camera.getLeftVector(), -1, away), local(camera.getUpVector(), 1, away));
                EggDrawing.draw(life, life.model().skin(egg.species(), egg.data()), pose, buffers, light);
            }
            pose.popPose();
        }
        /** A way in the world as the egg has it, which is turned so far. */
        private static double[] local(org.joml.Vector3f v, int sign, double turned) {
            double c = Math.cos(turned), s = Math.sin(turned);
            return new double[]{sign * (c * v.x - s * v.z), sign * v.y, sign * (s * v.x + c * v.z)};
        }
        @Override public net.minecraft.world.phys.AABB getRenderBoundingBox(WyvernEggBlockEntity egg) { return new net.minecraft.world.phys.AABB(egg.getBlockPos()).inflate(2.2, 1.2, 2.2); }
    }

    private static final class Loose extends EntityRenderer<LooseEgg> {
        Loose(EntityRendererProvider.Context context) {
            super(context);
            shadowRadius = .4F;
        }
        @Override public void render(LooseEgg egg, float yaw, float partial, PoseStack pose, MultiBufferSource buffers, int light) {
            draw(egg.egg(), pose, buffers, light);
            super.render(egg, yaw, partial, pose, buffers, light);
        }
        @Override public ResourceLocation getTextureLocation(LooseEgg egg) { return TextureAtlas.LOCATION_BLOCKS; }
    }
    /** Standing on the origin. */
    private static void draw(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) {
        if (stack.getItem() instanceof WyvernEggItem item) EggModel.render(item.species(), EggData.of(stack, item.species()), pose, buffers, light);
    }

    /** On its side at the hip, under the arm whose hand has it; the hand itself shows nothing then. */
    public static final class Carried extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
        /** How wide any of them is there, in sixteenths. */
        private static final float WIDE = 8.4F;
        /** The player's egg, or an empty stack. */
        public static ItemStack of(Player player) {
            for (InteractionHand hand : InteractionHand.values()) if (player.getItemInHand(hand).getItem() instanceof WyvernEggItem) return player.getItemInHand(hand);
            return ItemStack.EMPTY;
        }
        public static HumanoidArm arm(Player player) { return player.getMainHandItem().getItem() instanceof WyvernEggItem ? player.getMainArm() : player.getMainArm().getOpposite(); }
        /** About the origin, its tip to where the body faces, which is towards the north. */
        public static void lay(ItemStack stack, PoseStack pose, MultiBufferSource buffers, int light) {
            int[][] boxes = EggShape.BOXES.get(((WyvernEggItem) stack.getItem()).species());
            float size = WIDE / boxes[0][2];
            pose.mulPose(Axis.XP.rotationDegrees(-90));
            pose.scale(size, size, size);
            pose.translate(0, -boxes[2][1] / 32F, 0);
            draw(stack, pose, buffers, light);
        }
        Carried(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }
        @Override public void render(PoseStack pose, MultiBufferSource buffers, int light, AbstractClientPlayer player, float swing, float amount, float partial, float age, float yaw, float pitch) {
            ItemStack stack = of(player);
            if (player.isInvisible() || stack.isEmpty()) return;
            pose.pushPose();
            getParentModel().body.translateAndRotate(pose);
            // one who sits has it above the thigh
            pose.translate((arm(player) == HumanoidArm.LEFT ? 8.4 : -8.4) / 16, (player.isPassenger() ? 8.4 : 11.4) / 16, .5 / 16);
            lay(stack, pose, buffers, light);
            pose.popPose();
        }
    }

    private static final class Held implements IClientItemExtensions {
        private BlockEntityWithoutLevelRenderer renderer;
        @Override public BlockEntityWithoutLevelRenderer getCustomRenderer() {
            if (renderer == null) renderer = new BlockEntityWithoutLevelRenderer(Minecraft.getInstance().getBlockEntityRenderDispatcher(), Minecraft.getInstance().getEntityModels()) {
                @Override public void renderByItem(ItemStack stack, ItemDisplayContext where, PoseStack pose, MultiBufferSource buffers, int light, int overlay) {
                    if (where == ItemDisplayContext.THIRD_PERSON_LEFT_HAND || where == ItemDisplayContext.THIRD_PERSON_RIGHT_HAND) return;
                    pose.pushPose();
                    pose.translate(.5, 0, .5);
                    draw(stack, pose, buffers, light);
                    pose.popPose();
                }
            };
            return renderer;
        }
        @Override public HumanoidModel.ArmPose getArmPose(LivingEntity one, InteractionHand hand, ItemStack stack) { return EggPose.CARRY.getValue(); }
        /** In first person it lies low on the side of its arm. */
        @Override public boolean applyForgeHandTransform(PoseStack pose, LocalPlayer player, HumanoidArm arm, ItemStack stack, float partial, float equip, float swing) {
            pose.translate(arm == HumanoidArm.LEFT ? -.62 : .62, -.66 - equip * .6, -.95);
            pose.mulPose(Axis.XP.rotationDegrees(-78));
            return true;
        }
    }
}
