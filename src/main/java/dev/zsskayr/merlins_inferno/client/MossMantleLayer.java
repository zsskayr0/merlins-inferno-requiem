package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.platform.NativeImage;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.compat.OptionalCurios;
import dev.zsskayr.merlins_inferno.entity.wyvern.ScaleColours;
import dev.zsskayr.merlins_inferno.item.wyvern.CharmItem;
import dev.zsskayr.merlins_inferno.item.wyvern.MossMantleItem;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import java.io.IOException;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;

/**
 * The Moss Mantle as it is worn: the approved model (Refactored Armors/Moss Mantle), its cloth in the body colour of its
 * scales at the shoulders running into that of the wings at the hem, and swinging out behind as its wearer moves.
 */
public final class MossMantleLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    private static final ResourceLocation SHEET = id("textures/entity/moss_mantle_worn.png"),
            MASK = id("textures/entity/moss_mantle_worn_mask.png"), DOWN = id("textures/entity/moss_mantle_worn_t.png");
    private static final Map<ScaleColours, ResourceLocation> PAINTED = new HashMap<>();
    private static final int DRY = 0xFF9A8F78;
    private final ModelPart root = model(), a = root.getChild("mantle_cloth_a"), b = a.getChild("mantle_cloth_b"), c = b.getChild("mantle_cloth_c");

    private MossMantleLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) { super(parent); }

    private static ResourceLocation id(String path) { return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path); }

    private static ModelPart model() {
        MeshDefinition mesh = new MeshDefinition();
        PartDefinition root = mesh.getRoot();
        PartDefinition mantle_collar = root.addOrReplaceChild("mantle_collar", CubeListBuilder.create().texOffs(8, 0).addBox(-5F, -0.5F, -3.5F, 10F, 2F, 7F).texOffs(40, 28).addBox(2F, 0.5F, -4.2F, 1F, 2F, 1F).texOffs(44, 28).addBox(-2F, 1.5F, -4.2F, 2F, 2F, 1F).texOffs(50, 28).addBox(-4F, 0.5F, -4.2F, 1F, 2F, 1F),
                PartPose.offsetAndRotation(0F, 0F, 0F, 0, 0, 0));
        PartDefinition mantle_shoulder_l = mantle_collar.addOrReplaceChild("mantle_shoulder_l", CubeListBuilder.create().texOffs(0, 20).addBox(-0.5F, -0.5F, -3F, 5F, 2F, 6F).texOffs(30, 28).addBox(1.5F, -1.5F, -1F, 2F, 1F, 3F),
                PartPose.offsetAndRotation(4.5F, -1F, 0F, 0, 0, 14F * Mth.DEG_TO_RAD));
        PartDefinition mantle_shoulder_r = mantle_collar.addOrReplaceChild("mantle_shoulder_r", CubeListBuilder.create().texOffs(38, 20).addBox(-3.5F, -0.5F, -2F, 4F, 2F, 5F),
                PartPose.offsetAndRotation(-4.5F, -1F, 0F, 0, 0, -8F * Mth.DEG_TO_RAD));
        PartDefinition mantle_clasp = root.addOrReplaceChild("mantle_clasp", CubeListBuilder.create().texOffs(54, 28).addBox(-2F, -1.5F, -1.2F, 4F, 2F, 1F).texOffs(42, 0).addBox(1F, 0.5F, -0.4F, 1F, 7.5F, 1F).texOffs(56, 20).addBox(-2F, 0.5F, -0.4F, 1F, 5.5F, 1F),
                PartPose.offsetAndRotation(0F, 3F, -3F, 0, 0, 0));
        PartDefinition mantle_front_l = root.addOrReplaceChild("mantle_front_l", CubeListBuilder.create().texOffs(46, 0).addBox(-2.5F, 0F, -0.5F, 3F, 8F, 1F),
                PartPose.offsetAndRotation(4.5F, 1F, -2.7F, 0, 0, 3F * Mth.DEG_TO_RAD));
        PartDefinition mantle_front_r = root.addOrReplaceChild("mantle_front_r", CubeListBuilder.create().texOffs(0, 0).addBox(-0.5F, 0F, -0.5F, 3F, 10F, 1F),
                PartPose.offsetAndRotation(-4.5F, 1F, -2.7F, 0, 0, -2F * Mth.DEG_TO_RAD));
        PartDefinition mantle_cloth_a = root.addOrReplaceChild("mantle_cloth_a", CubeListBuilder.create().texOffs(0, 11).addBox(-3F, 0F, -0.5F, 6F, 8F, 1F),
                PartPose.offsetAndRotation(0F, 0F, 3.2F, 3F * Mth.DEG_TO_RAD, 0, 0));
        PartDefinition mantle_cloth_a_wing_l = mantle_cloth_a.addOrReplaceChild("mantle_cloth_a_wing_l", CubeListBuilder.create().texOffs(14, 11).addBox(0F, 0F, -0.5F, 3F, 8F, 1F),
                PartPose.offsetAndRotation(3F, 0F, 0F, 0, 10F * Mth.DEG_TO_RAD, 0));
        PartDefinition mantle_cloth_a_wing_r = mantle_cloth_a.addOrReplaceChild("mantle_cloth_a_wing_r", CubeListBuilder.create().texOffs(22, 11).addBox(-3F, 0F, -0.5F, 3F, 8F, 1F),
                PartPose.offsetAndRotation(-3F, 0F, 0F, 0, -7F * Mth.DEG_TO_RAD, 0));
        PartDefinition mantle_cloth_b = mantle_cloth_a.addOrReplaceChild("mantle_cloth_b", CubeListBuilder.create().texOffs(30, 11).addBox(-3F, -0F, -0.5F, 6F, 8F, 1F),
                PartPose.offsetAndRotation(0F, 7.6F, 0F, 3F * Mth.DEG_TO_RAD, 0, 0));
        PartDefinition mantle_cloth_b_wing_l = mantle_cloth_b.addOrReplaceChild("mantle_cloth_b_wing_l", CubeListBuilder.create().texOffs(44, 11).addBox(0F, -0F, -0.5F, 4F, 8F, 1F),
                PartPose.offsetAndRotation(3F, 0F, 0F, 0, 12F * Mth.DEG_TO_RAD, 0));
        PartDefinition mantle_cloth_b_wing_r = mantle_cloth_b.addOrReplaceChild("mantle_cloth_b_wing_r", CubeListBuilder.create().texOffs(22, 20).addBox(-3F, -0F, -0.5F, 3F, 7F, 1F),
                PartPose.offsetAndRotation(-3F, 0F, 0F, 0, -9F * Mth.DEG_TO_RAD, 0));
        PartDefinition mantle_cloth_c = mantle_cloth_b.addOrReplaceChild("mantle_cloth_c", CubeListBuilder.create(),
                PartPose.offsetAndRotation(0F, 8F, 0F, 0, 0, 0));
        PartDefinition mantle_hem_1 = mantle_cloth_c.addOrReplaceChild("mantle_hem_1", CubeListBuilder.create().texOffs(0, 28).addBox(-1.5F, 0F, -0.5F, 3F, 6F, 1F),
                PartPose.offsetAndRotation(5.5F, 0F, 0F, 5F * Mth.DEG_TO_RAD, 6F * Mth.DEG_TO_RAD, 3F * Mth.DEG_TO_RAD));
        PartDefinition mantle_hem_2 = mantle_cloth_c.addOrReplaceChild("mantle_hem_2", CubeListBuilder.create().texOffs(30, 20).addBox(-1.5F, 0F, -0.5F, 3F, 7F, 1F),
                PartPose.offsetAndRotation(2.5F, 0F, 0F, 3F * Mth.DEG_TO_RAD, 0, -2F * Mth.DEG_TO_RAD));
        PartDefinition mantle_hem_3 = mantle_cloth_c.addOrReplaceChild("mantle_hem_3", CubeListBuilder.create().texOffs(16, 28).addBox(-1.5F, 0F, -0.5F, 3F, 5F, 1F),
                PartPose.offsetAndRotation(-0.5F, 0F, 0F, 6F * Mth.DEG_TO_RAD, -3F * Mth.DEG_TO_RAD, 1F * Mth.DEG_TO_RAD));
        PartDefinition mantle_hem_4 = mantle_cloth_c.addOrReplaceChild("mantle_hem_4", CubeListBuilder.create().texOffs(8, 28).addBox(-1.5F, 0F, -0.5F, 3F, 6F, 1F),
                PartPose.offsetAndRotation(-3.5F, 0F, 0F, 2F * Mth.DEG_TO_RAD, -5F * Mth.DEG_TO_RAD, -3F * Mth.DEG_TO_RAD));
        PartDefinition mantle_hem_5 = mantle_cloth_c.addOrReplaceChild("mantle_hem_5", CubeListBuilder.create().texOffs(24, 28).addBox(-1F, 0F, -0.5F, 2F, 4F, 1F),
                PartPose.offsetAndRotation(-6F, 0F, 0F, 4F * Mth.DEG_TO_RAD, -8F * Mth.DEG_TO_RAD, 4F * Mth.DEG_TO_RAD));
        return LayerDefinition.create(mesh, 64, 64).bakeRoot();
    }

    private static ItemStack worn(AbstractClientPlayer player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        if (chest.getItem() instanceof MossMantleItem) return chest;
        for (ItemStack stack : OptionalCurios.visible(player)) if (stack.getItem() instanceof MossMantleItem) return stack;
        return ItemStack.EMPTY;
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        if (player.isSpectator() || player.isInvisible()) return;
        ItemStack stack = worn(player);
        if (stack.isEmpty()) return;
        // how far it streams out, reckoned as the vanilla cape is
        double dx = Mth.lerp(partialTick, player.xCloakO, player.xCloak) - Mth.lerp(partialTick, player.xo, player.getX());
        double dz = Mth.lerp(partialTick, player.zCloakO, player.zCloak) - Mth.lerp(partialTick, player.zo, player.getZ());
        float yaw = Mth.rotLerp(partialTick, player.yBodyRotO, player.yBodyRot) * Mth.DEG_TO_RAD;
        float trail = Mth.clamp((float) (dx * Mth.sin(yaw) - dz * Mth.cos(yaw)) * 50, 0, 55) * Mth.DEG_TO_RAD;
        a.xRot = a.getInitialPose().xRot + trail * .5F;
        b.xRot = b.getInitialPose().xRot + trail * .3F;
        c.xRot = c.getInitialPose().xRot + trail * .2F + Mth.sin(ageInTicks * .06F) * .02F;

        pose.pushPose();
        getParentModel().body.translateAndRotate(pose);
        ScaleColours colours = stack.get(ModDataComponents.SCALE_COLOURS.get());
        VertexConsumer out = buffer.getBuffer(RenderType.entityCutoutNoCull(colours == null ? SHEET : PAINTED.computeIfAbsent(colours, MossMantleLayer::paint)));
        if (chestArmour(player)) pose.scale(1.15F, 1.05F, 1.3F);
        root.render(pose, out, light, OverlayTexture.NO_OVERLAY, CharmItem.tempered(stack) ? -1 : DRY);
        pose.popPose();
    }
    private static boolean chestArmour(AbstractClientPlayer player) {
        ItemStack chest = player.getItemBySlot(EquipmentSlot.CHEST);
        return !chest.isEmpty() && !(chest.getItem() instanceof MossMantleItem);
    }

    private static NativeImage read(ResourceLocation at) throws IOException {
        try (var in = Minecraft.getInstance().getResourceManager().getResourceOrThrow(at).open()) {
            return NativeImage.read(in);
        }
    }
    /** The sheet with its cloth dyed: each pixel keeps how light it is, and takes the colour of its height. */
    private static ResourceLocation paint(ScaleColours colours) {
        try (NativeImage mask = read(MASK); NativeImage down = read(DOWN)) {
            NativeImage sheet = read(SHEET);
            double sum = 0;
            int cloth = 0;
            for (int y = 0; y < sheet.getHeight(); y++) for (int x = 0; x < sheet.getWidth(); x++) {
                if (!cloth(sheet, mask, x, y)) continue;
                sum += light(sheet.getPixelRGBA(x, y));
                cloth++;
            }
            double usual = cloth == 0 ? 1 : sum / cloth;
            for (int y = 0; y < sheet.getHeight(); y++) for (int x = 0; x < sheet.getWidth(); x++) {
                if (!cloth(sheet, mask, x, y)) continue;
                int was = sheet.getPixelRGBA(x, y); // ABGR
                float t = (down.getPixelRGBA(x, y) & 0xFF) / 255F;
                double shade = light(was) / usual;
                int dyed = was & 0xFF000000;
                for (int channel = 0; channel < 3; channel++) {
                    float to = Mth.lerp(t, colours.body() >> (16 - 8 * channel) & 0xFF, colours.wings() >> (16 - 8 * channel) & 0xFF);
                    dyed |= (int) Mth.clamp(to * shade, 0, 255) << 8 * channel;
                }
                sheet.setPixelRGBA(x, y, dyed);
            }
            ResourceLocation at = id("moss_mantle_worn/" + Integer.toHexString(colours.body()) + "_" + Integer.toHexString(colours.wings()));
            Minecraft.getInstance().getTextureManager().register(at, new DynamicTexture(sheet));
            return at;
        } catch (IOException missing) {
            com.mojang.logging.LogUtils.getLogger().warn("Moss Mantle not painted", missing);
            return SHEET;
        }
    }
    private static boolean cloth(NativeImage sheet, NativeImage mask, int x, int y) {
        return (mask.getPixelRGBA(x, y) & 0xFF) > 127 && (sheet.getPixelRGBA(x, y) >>> 24) > 0;
    }
    private static double light(int abgr) { return Math.max(1, .299 * (abgr & 0xFF) + .587 * (abgr >> 8 & 0xFF) + .114 * (abgr >> 16 & 0xFF)); }

    @EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
    static final class Registration {
        @SubscribeEvent static void addLayers(EntityRenderersEvent.AddLayers event) {
            for (PlayerSkin.Model skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer) renderer.addLayer(new MossMantleLayer(renderer));
            }
        }
    }
}
