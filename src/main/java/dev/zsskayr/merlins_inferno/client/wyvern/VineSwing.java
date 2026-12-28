package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.wyvern.CharmItem;
import dev.zsskayr.merlins_inferno.item.wyvern.VerdantVineItem;
import dev.zsskayr.merlins_inferno.network.CharmActionPayload;
import dev.zsskayr.merlins_inferno.network.VineStatePayload;
import java.util.HashMap;
import java.util.Map;
import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.client.renderer.RenderType;
import net.minecraft.core.BlockPos;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLevelStageEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/** The swing on a Verdant Vine, which is the swinger's own machine's to work out, and the vines as they are seen. */
@EventBusSubscriber(modid = Merlins_inferno.MODID, value = Dist.CLIENT)
public final class VineSwing {
    /** Within so many blocks it does not swing: it pulls. */
    private static final double CLOSE = 6, FASTEST = 1.5;
    private static Vec3 anchor;
    private static double length;
    private static boolean pulling, jumped;
    private static final Map<Integer, Vec3> SEEN = new HashMap<>();
    private VineSwing() {}

    /** Where it would catch from here: for the aim mark too. Null where there is nothing to hold. */
    public static Vec3 aimed(Player player) {
        Vec3 eye = player.getEyePosition();
        BlockHitResult hit = player.level().clip(new ClipContext(eye, eye.add(player.getLookAngle().scale(VerdantVineItem.REACH_GREEN)), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, player));
        if (hit.getType() != HitResult.Type.BLOCK) return null;
        BlockPos at = hit.getBlockPos();
        var state = player.level().getBlockState(at);
        double most = state.is(BlockTags.LEAVES) || state.is(BlockTags.LOGS) ? VerdantVineItem.REACH_GREEN : VerdantVineItem.REACH;
        return hit.getLocation().distanceTo(eye) <= most ? hit.getLocation() : null;
    }

    public static void thrown(Player player, ItemStack stack) {
        if (!(player instanceof LocalPlayer local) || local.isPassenger() || CharmItem.state(stack).fill() < 1) return;
        if (anchor != null) {
            start(local, anchor, true);
            return;
        }
        Vec3 to = aimed(local);
        if (to != null) start(local, to, local.getEyePosition().distanceTo(to) < CLOSE);
    }
    private static void start(LocalPlayer player, Vec3 to, boolean pull) {
        anchor = to;
        pulling = pull;
        length = player.getEyePosition().distanceTo(to);
        jumped = player.input.jumping;
        PacketDistributor.sendToServer(CharmActionPayload.at(pull ? CharmActionPayload.PULL : CharmActionPayload.SWING, to));
    }
    private static void letGo() {
        if (anchor == null) return;
        anchor = null;
        PacketDistributor.sendToServer(CharmActionPayload.of(CharmActionPayload.RELEASE));
    }
    public static void told(VineStatePayload told) {
        if (told.latched()) SEEN.put(told.entityId(), new Vec3(told.x(), told.y(), told.z()));
        else {
            SEEN.remove(told.entityId());
            var player = Minecraft.getInstance().player;
            if (player != null && player.getId() == told.entityId()) anchor = null;
        }
    }

    @SubscribeEvent static void tick(ClientTickEvent.Post event) {
        LocalPlayer player = Minecraft.getInstance().player;
        if (anchor == null || player == null || Minecraft.getInstance().isPaused()) return;
        boolean holds = player.getMainHandItem().getItem() instanceof VerdantVineItem || player.getOffhandItem().getItem() instanceof VerdantVineItem;
        boolean jump = player.input.jumping;
        if (!holds || player.isPassenger() || player.isSpectator() || player.getAbilities().flying || player.position().distanceTo(anchor) > VerdantVineItem.REACH_GREEN + 8) {
            letGo();
            return;
        }
        if (jump && !jumped) {
            // letting go keeps the way it had, with a little over
            player.setDeltaMovement(player.getDeltaMovement().add(0, .3, 0));
            letGo();
            return;
        }
        jumped = jump;
        Vec3 from = player.position().add(0, player.getBbHeight() * .7, 0), out = from.subtract(anchor), v = player.getDeltaMovement();
        double far = out.length();
        if (far < .01) return;
        Vec3 n = out.scale(1 / far);
        if (pulling) {
            if (far < 1.8 || player.horizontalCollision && v.y <= 0) {
                player.setDeltaMovement(v.x * .2, .42, v.z * .2);
                letGo();
                return;
            }
            player.setDeltaMovement(n.scale(-Math.min(1.1, .3 + far * .1)).add(0, .04, 0));
            return;
        }
        if (player.input.shiftKeyDown) length = Math.min(VerdantVineItem.REACH_GREEN, length + .15);
        else if (Minecraft.getInstance().options.keySprint.isDown()) length = Math.max(2, length - .2);
        if (player.onGround()) {
            length = Math.max(length, far);
            return;
        }
        // the air takes less of a swing than of a fall, and its swinger pumps it
        v = v.multiply(1.075, 1, 1.075);
        if (player.input.up) {
            Vec3 ahead = Vec3.directionFromRotation(0, player.getYRot());
            v = v.add(ahead.scale(.035));
        }
        if (far > length) {
            double outward = v.dot(n);
            if (outward > 0) v = v.subtract(n.scale(outward));
            v = v.subtract(n.scale(Math.min(.5, (far - length) * .2)));
        }
        if (v.length() > FASTEST) v = v.normalize().scale(FASTEST);
        player.setDeltaMovement(v);
    }

    @SubscribeEvent static void left(ClientPlayerNetworkEvent.LoggingOut event) {
        anchor = null;
        SEEN.clear();
    }

    @SubscribeEvent static void draw(RenderLevelStageEvent event) {
        if (event.getStage() != RenderLevelStageEvent.Stage.AFTER_ENTITIES || SEEN.isEmpty()) return;
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        float partial = event.getPartialTick().getGameTimeDeltaPartialTick(false);
        Vec3 camera = event.getCamera().getPosition();
        var buffers = mc.renderBuffers().bufferSource();
        for (var one : SEEN.entrySet()) {
            var entity = mc.level.getEntity(one.getKey());
            if (!(entity instanceof Player player)) continue;
            Vec3 hand = player.getPosition(partial).add(0, player.getBbHeight() * .75, 0);
            VineStrand.draw(mc.level, event.getPoseStack().last(), buffers, camera, hand, one.getValue());
            buffers.endBatch(RenderType.entityCutoutNoCull(VineStrand.TEXTURE));
        }
    }
}
