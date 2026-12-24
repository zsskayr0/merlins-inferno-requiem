package dev.zsskayr.merlins_inferno.client;

import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.mojang.logging.LogUtils;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.ages.Aged;
import dev.zsskayr.merlins_inferno.client.ages.AgedRenderer;
import dev.zsskayr.merlins_inferno.item.CreatureArmor;
import dev.zsskayr.merlins_inferno.item.CreatureArmorItem;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.LightTexture;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.client.renderer.texture.OverlayTexture;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.GsonHelper;
import net.minecraft.world.entity.Mob;
import software.bernie.geckolib.animatable.GeoAnimatable;
import software.bernie.geckolib.cache.GeckoLibCache;
import software.bernie.geckolib.cache.object.BakedGeoModel;
import software.bernie.geckolib.cache.object.GeoBone;
import software.bernie.geckolib.cache.object.GeoCube;
import software.bernie.geckolib.renderer.GeoRenderer;
import software.bernie.geckolib.renderer.layer.GeoRenderLayer;

/**
 * The worn armor, drawn over any coat from the BODY stack the server synced. Everything is found by name, so art drops
 * in without code (see docs/hyde/armor.md):
 * <ul>
 * <li>{@code textures/entity/<species>/equipment/armor/<material>.png}: overlay on the creature's own UVs;</li>
 * <li>{@code <material>_glowmask.png}, optional: the overlay's lit pixels;</li>
 * <li>{@code geo/<species>_armor/<material>.geo.json} with {@code <material>_geometry.png}, optional: extra cubes that
 * follow the rig's bones by name.</li>
 * <li>{@code geometry/<species>_armor/<material>.json}, optional: faceted plates on the same geometry atlas.</li>
 * </ul>
 */
public final class CreatureArmorLayer<T extends Mob & GeoAnimatable> extends GeoRenderLayer<T> {
    /** The renderer, and this with it, is rebuilt on every resource reload. */
    private final Map<ResourceLocation, Boolean> present = new HashMap<>();
    private final Map<CreatureArmor, Map<String, GeoCube>> plates = new HashMap<>();

    public CreatureArmorLayer(GeoRenderer<T> renderer) { super(renderer); }

    @Override
    public void renderForBone(PoseStack pose, T creature, GeoBone bone, RenderType skinType,
                              MultiBufferSource buffers, VertexConsumer skinBuffer, float partialTick,
                              int light, int overlay) {
        if (bone.isHidden() || creature.isInvisible()
                || !(creature.getBodyArmorItem().getItem() instanceof CreatureArmorItem item) || !item.fits(creature)) return;
        CreatureArmor armor = item.armor();
        GeoCube plate = plates.computeIfAbsent(armor, CreatureArmorLayer::loadPlates).get(bone.getName());
        if (plate == null) return;

        Aged aged = aged(creature);
        if (aged != null) plate = aged.worn(plate, bone.getName());
        RenderType type = RenderType.entityCutoutNoCull(asset(texturePrefix(armor) + "_geometry.png"));
        pose.pushPose();
        getRenderer().renderCube(pose, plate, buffers.getBuffer(type), light, overlay, -1);
        pose.popPose();
    }

    /** The body it has at its age, which what it wears is fitted to; null for the one the armor was made on. */
    @SuppressWarnings("unchecked")
    private Aged aged(T creature) { return getRenderer() instanceof AgedRenderer<?> ages ? ((AgedRenderer<T>) ages).aged(creature) : null; }

    private static Map<String, GeoCube> loadPlates(CreatureArmor armor) {
        ResourceLocation path = asset("geometry/" + armor.species() + "_armor/" + armor.material() + ".json");
        var resource = Minecraft.getInstance().getResourceManager().getResource(path);
        if (resource.isEmpty()) return Map.of();
        try (var reader = resource.get().openAsReader()) {
            return EquipmentMesh.bake(GsonHelper.parse(reader));
        } catch (IOException | RuntimeException error) {
            LogUtils.getLogger().error("Unable to load the creature armor mesh {}", path, error);
            return Map.of();
        }
    }

    @Override public void render(PoseStack pose, T creature, BakedGeoModel model, RenderType type,
                                 MultiBufferSource buffers, VertexConsumer buffer, float partialTick,
                                 int light, int overlay) {
        if (!(creature.getBodyArmorItem().getItem() instanceof CreatureArmorItem item) || !item.fits(creature)
                || creature.isInvisible()) return;
        CreatureArmor armor = item.armor();
        String folder = texturePrefix(armor);
        int lit = OverlayTexture.NO_OVERLAY;

        draw(pose, creature, model, RenderType.entityCutoutNoCullZOffset(asset(folder + ".png")), buffers,
                partialTick, light, overlay);
        ResourceLocation glow = asset(folder + "_glowmask.png");
        if (exists(glow)) draw(pose, creature, model, RenderType.eyes(glow), buffers, partialTick,
                LightTexture.FULL_BRIGHT, lit);

        BakedGeoModel extra = GeckoLibCache.getBakedModels()
                .get(asset("geo/" + armor.species() + "_armor/" + armor.material() + ".geo.json"));
        if (extra == null) return;
        Aged aged = aged(creature);
        if (aged != null) extra = aged.worn(extra);
        follow(extra.topLevelBones(), model);
        draw(pose, creature, extra, RenderType.entityCutoutNoCull(asset(folder + "_geometry.png")), buffers,
                partialTick, light, overlay);
    }

    private void draw(PoseStack pose, T creature, BakedGeoModel model, RenderType type, MultiBufferSource buffers,
                      float partialTick, int light, int overlay) {
        getRenderer().reRender(model, pose, buffers, creature, type, buffers.getBuffer(type), partialTick, light,
                overlay, -1);
    }

    /** Each bone of the armor model takes the pose of the rig bone with the same name. */
    private static void follow(List<GeoBone> bones, BakedGeoModel rig) {
        for (GeoBone bone : bones) {
            rig.getBone(bone.getName()).ifPresent(source -> {
                bone.setRotX(source.getRotX());
                bone.setRotY(source.getRotY());
                bone.setRotZ(source.getRotZ());
                bone.setPosX(source.getPosX());
                bone.setPosY(source.getPosY());
                bone.setPosZ(source.getPosZ());
                bone.setScaleX(source.getScaleX());
                bone.setScaleY(source.getScaleY());
                bone.setScaleZ(source.getScaleZ());
            });
            follow(bone.getChildBones(), rig);
        }
    }

    private boolean exists(ResourceLocation location) {
        return present.computeIfAbsent(location,
                key -> Minecraft.getInstance().getResourceManager().getResource(key).isPresent());
    }

    private static ResourceLocation asset(String path) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path);
    }

    private static String texturePrefix(CreatureArmor armor) {
        return "textures/entity/" + armor.species() + "/equipment/armor/" + armor.material();
    }
}
