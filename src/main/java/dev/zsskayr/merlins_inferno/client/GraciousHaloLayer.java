package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.math.Axis;

import net.minecraft.client.Minecraft;
import net.minecraft.client.model.PlayerModel;
import net.minecraft.client.player.AbstractClientPlayer;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.RenderLayerParent;
import net.minecraft.client.renderer.entity.layers.RenderLayer;
import net.minecraft.client.renderer.entity.player.PlayerRenderer;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.client.resources.model.BakedModel;
import net.minecraft.client.resources.model.ModelResourceLocation;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.client.resources.PlayerSkin;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemDisplayContext;
import net.minecraft.world.item.ItemStack;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.EntityRenderersEvent;
import net.neoforged.neoforge.client.event.ModelEvent;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.GraciousHaloItem;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;

/**
 * Draws the Gracious Halo above the head, bobbing gently, wherever it is worn (helmet slot or Curios). It is a separate
 * three-plane model (ring, flares, star, see {@code models/item/gracious_halo_worn.json}, built from
 * {@code src/Models/Refactored Armors/Halo}), tilted back like the Blessed Gold halo. The item's own model switches off
 * the vanilla head display, so a halo in the helmet slot is not drawn twice. Its brightness follows its charge.
 */
public final class GraciousHaloLayer extends RenderLayer<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> {
    /** How far over the top of the head the halo floats (blocks), how big it is drawn, and how it bobs. */
    private static final float HEIGHT = 0.1875F;
    private static final float BOB = 0.02F;
    /** The halo leans so its front rises (degrees), like the bbmodel's 15 degrees. */
    private static final float TILT = -15.0F;
    private static final ModelResourceLocation RING = part("ring");
    private static final ModelResourceLocation FLARES = part("flares");
    private static final ModelResourceLocation STAR = part("star");
    private static final ModelResourceLocation RING_BLUE = part("ring_blue");
    private static final ModelResourceLocation FLARES_BLUE = part("flares_blue");
    private static final ModelResourceLocation STAR_BLUE = part("star_blue");
    /** How long (ticks) the halo stays blue after its charge last went up. */
    private static final int CHARGING_GLOW_TICKS = 20;
    /** Per wearer: the charge last seen and the game time it last went up, to tell when the halo is being fed. */
    private static final java.util.Map<java.util.UUID, long[]> FEEDING = new java.util.HashMap<>();
    /** Per wearer: the colour being shown (1 = blue) and the time it last changed, for the change animation. */
    private static final java.util.Map<java.util.UUID, float[]> COLOUR_FX = new java.util.HashMap<>();

    /** Leaving a world forgets every player's halo state. */
    public static void forgetAll() {
        FEEDING.clear();
        COLOUR_FX.clear();
    }
    private static final float COLOUR_CHANGE_TICKS = 14.0F;

    private static ModelResourceLocation part(String name) {
        return ModelResourceLocation.standalone(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "item/gracious_halo_" + name));
    }

    private GraciousHaloLayer(RenderLayerParent<AbstractClientPlayer, PlayerModel<AbstractClientPlayer>> parent) {
        super(parent);
    }

    @Override
    public void render(PoseStack pose, MultiBufferSource buffer, int light, AbstractClientPlayer player, float limbSwing,
                       float limbSwingAmount, float partialTick, float ageInTicks, float netHeadYaw, float headPitch) {
        ItemStack halo = GraciousHaloItem.findVisible(player);
        if (halo.isEmpty() || player.isInvisible()) return;
        pose.pushPose();
        getParentModel().head.translateAndRotate(pose);
        renderAtHead(pose, buffer, halo, ageInTicks, isBlue(player, halo), player.getUUID());
        pose.popPose();
    }

    /** The halo turns blue while it is being fed (its charge went up a moment ago) and while its boost lasts. */
    public static boolean isBlue(net.minecraft.world.entity.player.Player player, ItemStack halo) {
        long now = player.level().getGameTime();
        if (now < player.getData(ModAttachments.HALO_BOOST_UNTIL)) return true;
        long[] seen = FEEDING.computeIfAbsent(player.getUUID(), id -> new long[] {GraciousHaloItem.charge(halo), -1_000_000L}); // "never fed": far back, but not so far that now - it overflows
        long charge = GraciousHaloItem.charge(halo);
        if (charge > seen[0]) seen[1] = now;
        seen[0] = charge;
        return now - seen[1] < CHARGING_GLOW_TICKS;
    }

    /**
     * Draws the halo with the pose already at the head's origin (the neck, head rotation applied). The vanilla layer gets
     * there through the head model part; Epic Fight's patched layer gets there through its animated head joint.
     */
    public static void renderAtHead(PoseStack pose, MultiBufferSource buffer, ItemStack halo, float t, boolean blue, java.util.UUID wearer) {
        pose.pushPose();
        // the head's top is half a block up from its origin (y points down in model space)
        pose.translate(0.0F, -0.5F - HEIGHT + Mth.sin(t * 0.08F) * BOB, 0.0F);
        pose.mulPose(Axis.XP.rotationDegrees(TILT));
        pose.scale(1.0F, -1.0F, -1.0F); // item models are y-up, entity space is y-down
        // The charge shows on the halo itself: full it shines at full strength and its flares are wide open, as it runs
        // low it dims and its flares and star draw in, and in its last tenth it flickers.
        float charge = GraciousHaloItem.charge(halo) / (float) GraciousHaloItem.MAX_CHARGE;
        float glow = charge;
        if (GraciousHaloItem.charge(halo) < GraciousHaloItem.LOW_CHARGE) {
            glow *= 0.55F + 0.45F * Mth.sin(t * 0.9F) * Mth.sin(t * 0.37F);
        }
        float level = 2.0F + 13.0F * glow;
        float reach = 0.7F + 0.3F * charge;

        // Changing colour: the old colour swells outwards and dims like a ripple while the new one blooms in from a
        // little smaller, with a twist, so the halo seems to breathe out one colour and in the other.
        float[] fx = COLOUR_FX.computeIfAbsent(wearer, id -> new float[] {blue ? 1.0F : 0.0F, t - 1000.0F});
        if ((fx[0] > 0.5F) != blue) {
            fx[0] = blue ? 1.0F : 0.0F;
            fx[1] = t;
        }
        if (t < fx[1]) fx[1] = t - 1000.0F; // the clock restarted (relog): no transition
        float p = Mth.clamp((t - fx[1]) / COLOUR_CHANGE_TICKS, 0.0F, 1.0F);
        if (p < 1.0F) {
            float out = 1.0F - (1.0F - p) * (1.0F - p);                       // easeOutQuad
            float in = 1.0F + 2.7F * (float) Math.pow(p - 1.0F, 3) + 1.7F * (p - 1.0F) * (p - 1.0F); // easeOutBack
            drawSet(pose, buffer, halo, t, !blue, level * (1.0F - out) * 0.8F, reach, 1.0F + 0.4F * out, 0.0F);
            drawSet(pose, buffer, halo, t, blue, level * (0.35F + 0.65F * p), reach, 0.6F + 0.4F * in, (1.0F - p) * -110.0F);
        } else {
            drawSet(pose, buffer, halo, t, blue, level, reach, 1.0F, 0.0F);
        }
        pose.popPose();
    }

    /** The three planes in one colour: the ring breathes; the flares and star spin in eased bursts, then settle. */
    private static void drawSet(PoseStack pose, MultiBufferSource buffer, ItemStack halo, float t, boolean blue, float level,
                                float reach, float size, float twist) {
        int lv = Math.max(0, Math.min(15, Math.round(level)));
        int light = LightTexture.pack(lv, lv);
        drawPart(pose, buffer, halo, blue ? RING_BLUE : RING, light, twist * 0.5F, Mth.sin(t * 0.05F) * 1.5F, Mth.cos(t * 0.043F) * 1.5F,
                size * (1.0F + Mth.sin(t * 0.06F) * 0.02F));
        drawPart(pose, buffer, halo, blue ? FLARES_BLUE : FLARES, light, burst(t, 96.0F, 0.0F, 0.34F, 300.0F) + twist,
                Mth.sin(t * 0.07F + 1.0F) * 2.5F, Mth.cos(t * 0.06F) * 2.5F, size * reach);
        drawPart(pose, buffer, halo, blue ? STAR_BLUE : STAR, light, -burst(t, 74.0F, 0.45F, 0.42F, 420.0F) - twist,
                Mth.cos(t * 0.09F) * 3.0F, Mth.sin(t * 0.075F + 2.0F) * 3.0F, size * reach * (1.0F + Mth.sin(t * 0.11F) * 0.04F));
    }

    private static void drawPart(PoseStack pose, MultiBufferSource buffer, ItemStack halo, ModelResourceLocation location, int light,
                                 float yaw, float pitch, float roll, float scale) {
        pose.pushPose();
        pose.mulPose(Axis.YP.rotationDegrees(yaw));
        pose.mulPose(Axis.XP.rotationDegrees(pitch));
        pose.mulPose(Axis.ZP.rotationDegrees(roll));
        pose.scale(scale, 1.0F, scale);
        BakedModel model = Minecraft.getInstance().getModelManager().getModel(location);
        Minecraft.getInstance().getItemRenderer().render(halo, ItemDisplayContext.NONE, false, pose, buffer, light,
                OverlayTexture.NO_OVERLAY, model);
        pose.popPose();
    }

    /**
     * An angle that keeps adding {@code turn} degrees once per {@code period} ticks: a quick start, a soft stop with a
     * touch of overshoot, then a rest until the next turn. {@code burstShare} is the part of the period spent turning.
     */
    private static float burst(float t, float period, float phase, float burstShare, float turn) {
        float cycles = t / period + phase;
        float whole = (float) Math.floor(cycles);
        float x = Mth.clamp((cycles - whole) / burstShare, 0.0F, 1.0F);
        float c1 = 1.1F;
        float c3 = c1 + 1.0F;
        float eased = 1.0F + c3 * (x - 1.0F) * (x - 1.0F) * (x - 1.0F) + c1 * (x - 1.0F) * (x - 1.0F); // easeOutBack
        return (whole + eased) * turn;
    }

    @EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
    static final class Registration {
        @SubscribeEvent static void registerModel(ModelEvent.RegisterAdditional event) {
            event.register(RING);
            event.register(FLARES);
            event.register(STAR);
            event.register(RING_BLUE);
            event.register(FLARES_BLUE);
            event.register(STAR_BLUE);
        }

        @SubscribeEvent static void addLayers(EntityRenderersEvent.AddLayers event) {
            for (PlayerSkin.Model skin : event.getSkins()) {
                if (event.getSkin(skin) instanceof PlayerRenderer renderer) {
                    renderer.addLayer(new GraciousHaloLayer(renderer));
                }
            }
        }
    }
}
