package dev.zsskayr.merlins_inferno.entity.hyde;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Loaded companions can leave the simulation radius before their own next AI tick. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class HydeFollow {
    private static final Map<HydeEntity, HydeFollow> LOADED = new WeakHashMap<>();
    private static final Map<ServerPlayer, Vec3> TELEPORTS = new WeakHashMap<>();
    private Vec3 lastOwnerPosition;
    private boolean regroup;
    private int retry;

    static List<HydeEntity> loaded() { return List.copyOf(LOADED.keySet()); }

    public static void teleported(ServerPlayer owner) {
        TELEPORTS.put(owner, owner.position());
    }

    @SubscribeEvent static void added(EntityJoinLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof HydeEntity mob)
            LOADED.put(mob, new HydeFollow());
    }

    @SubscribeEvent static void removed(EntityLeaveLevelEvent event) {
        if (!event.getLevel().isClientSide() && event.getEntity() instanceof HydeEntity mob) LOADED.remove(mob);
    }

    @SubscribeEvent static void tick(ServerTickEvent.Post event) {
        // A dimension transfer replaces the entity and changes both level registries.
        for (HydeEntity mob : List.copyOf(LOADED.keySet())) {
            var tracker = LOADED.get(mob);
            if (tracker == null || !mob.isAlive() || mob.getServer() != event.getServer()) continue;
            var owner = mob.owned() ? event.getServer().getPlayerList().getPlayer(mob.getOwnerUUID()) : null;
            // A pack member whose leader is keeping its own place is not dragged away from it to the owner.
            var leader = mob.packLeader();
            if (owner == null || !owner.isAlive() || owner.isSpectator() || !mob.followsOwner()
                    || leader != null && !leader.followsOwner() && owner.getVehicle() != leader) {
                tracker.lastOwnerPosition = null;
                tracker.regroup = false;
                tracker.retry = 0;
                continue;
            }
            tracker.update(mob, owner);
        }
        TELEPORTS.clear();
    }

    private void update(HydeEntity mob, ServerPlayer owner) {
        Vec3 destination = TELEPORTS.get(owner);
        boolean changedLevel = mob.level() != owner.level();
        // Ignore rotation packets and small position corrections.
        if (destination != null && (lastOwnerPosition == null || destination.distanceToSqr(lastOwnerPosition) > 9)) {
            regroup = true;
            retry = 0;
        }
        lastOwnerPosition = owner.position();
        double distance = mob.distanceToSqr(owner);
        if (!changedLevel && distance <= 9) regroup = false;
        if (!changedLevel && !regroup && distance <= 100 * 100) {
            retry = 0;
            return;
        }
        if (retry-- > 0) return;
        retry = 19;
        boolean near = changedLevel || regroup;
        Vec3 point = landing(mob, owner, near);
        if (point == null) return;
        mob.prepareForRecall();
        if (mob.teleportTo(owner.serverLevel(), point.x, point.y, point.z, Set.of(), owner.getYRot(), 0)) {
            regroup = false;
            retry = 0;
        }
    }

    private static Vec3 landing(HydeEntity mob, ServerPlayer owner, boolean near) {
        ServerLevel world = owner.serverLevel();
        Vec3 back = Vec3.directionFromRotation(0, owner.getYRot()).scale(-1);
        for (int radius : near ? new int[]{3, 5, 8} : new int[]{30, 27, 24}) {
            for (int i = 0; i < 16; i++) {
                Vec3 offset = back.yRot((float)(i * Math.PI / 8)).scale(radius);
                BlockPos center = BlockPos.containing(owner.position().add(offset));
                if (!world.hasChunksAt(center.offset(-1, 0, -1), center.offset(1, 0, 1))) continue;
                for (int n = 0; n <= (near ? 6 : 24); n++) {
                    BlockPos feet = center.above(n % 2 == 0 ? -n / 2 : (n + 1) / 2);
                    if (world.isOutsideBuildHeight(feet)) continue;
                    var floor = world.getBlockState(feet.below());
                    if (!floor.isFaceSturdy(world, feet.below(), Direction.UP) || floor.is(Blocks.MAGMA_BLOCK)
                            || floor.is(Blocks.CACTUS) || floor.is(BlockTags.CAMPFIRES)
                            || world.getBlockState(feet).is(BlockTags.FIRE)) continue;
                    Vec3 point = Vec3.atBottomCenterOf(feet);
                    var box = mob.getBoundingBox().move(point.subtract(mob.position()));
                    if (world.getWorldBorder().isWithinBounds(feet) && world.noCollision(mob, box)
                            && !world.containsAnyLiquid(box) && world.getEntities(mob, box).isEmpty()) return point;
                }
            }
        }
        return null;
    }
}
