package dev.zsskayr.merlins_inferno.vessel;

import com.mojang.serialization.Dynamic;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.MountVitals;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.WeakHashMap;
import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.datafix.DataFixers;
import net.minecraft.util.datafix.fixes.References;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import org.slf4j.Logger;
import com.mojang.logging.LogUtils;

/** Server side of the Soul Vessel: takes creatures out of the world and puts them back. */
public final class CreatureVessels {
    private static final Logger LOGGER = LogUtils.getLogger();
    /** On the creature itself, saved with the rest of its persistent data. */
    public static final String SEAL = Merlins_inferno.MODID + ":soul_seal";
    /** A creature struck this recently is too agitated to be drawn in. Short on purpose: not a cooldown to wait out. */
    private static final int AGITATED = 60;
    private static final String MESSAGE = "message.merlins_inferno.soul_vessel.";

    private static final Map<MinecraftServer, VesselLedger> LEDGERS = new WeakHashMap<>();
    /** Creatures being added back right now: the ledger still says stored, and the join check must let them in. */
    private static final Set<UUID> RELEASING = new HashSet<>();

    private CreatureVessels() {}

    public static VesselLedger ledger(MinecraftServer server) {
        return LEDGERS.computeIfAbsent(server, s -> new VesselLedger(
                s.getWorldPath(LevelResource.ROOT).resolve("data").resolve(Merlins_inferno.MODID + "_soul_vessels"),
                UUID.randomUUID()));
    }

    static VesselLedger existingLedger(MinecraftServer server) { return LEDGERS.get(server); }
    static void close(MinecraftServer server) { LEDGERS.remove(server); }
    static boolean releasing(UUID creature) { return RELEASING.contains(creature); }

    public static long seal(Entity entity) { return entity.getPersistentData().getLong(SEAL); }

    private static void tell(ServerPlayer player, String key) {
        player.displayClientMessage(Component.translatable(key.indexOf('.') < 0 ? MESSAGE + key : key), true);
    }

    // Storing

    /** Draws the creature into an empty vessel. Every refusal leaves both exactly as they were. */
    public static boolean store(ServerPlayer player, ItemStack stack, Entity target) {
        if (!(target instanceof VesselCreature creature) || !(target instanceof LivingEntity living)) return false;
        if (stack.has(ModDataComponents.SOUL_CONTENTS.get()) || stack.getCount() != 1) return false;
        if (!player.isAlive() || player.isSpectator() || target.level() != player.level() || target.isRemoved()) return false;
        if (!living.isAlive() || living.isDeadOrDying()) { tell(player, "dying"); return false; }
        if (creature.getOwnerUUID() == null) { tell(player, "wild"); return false; }
        if (!creature.getOwnerUUID().equals(player.getUUID())) { tell(player, "not_yours"); return false; }
        if (target.isVehicle()) { tell(player, "ridden"); return false; }
        if (living.getLastHurtByMob() != null && living.tickCount - living.getLastHurtByMobTimestamp() < AGITATED) {
            tell(player, "agitated");
            return false;
        }
        String refusal = creature.vesselRefusal(player);
        if (refusal != null) { tell(player, refusal); return false; }

        creature.beforeVesselStore();
        if (target instanceof Mob mob && mob.isLeashed()) mob.dropLeash(true, true);
        if (target.isPassenger()) target.stopRiding();
        CompoundTag data = new CompoundTag();
        SoulContents picture;
        UUID ticket = UUID.randomUUID(); // replaced by the ledger's before the item sees it
        try {
            if (!target.saveAsPassenger(data)) { tell(player, "failed"); return false; }
            picture = picture(living, creature, ticket);
            var summary = (CompoundTag)SoulContents.CODEC.encodeStart(
                    player.registryAccess().createSerializationContext(NbtOps.INSTANCE), picture).getOrThrow();
            ticket = ledger(player.server).store(target.getUUID(), player.getUUID(), seal(target), data,
                    SharedConstants.getCurrentVersion().getDataVersion().getVersion(), label(target), summary,
                    player.server.overworld().getGameTime(), player.level().dimension().location().toString());
        } catch (IOException | RuntimeException failure) {
            LOGGER.error("Soul Vessel could not store {} {}", target.getType(), target.getUUID(), failure);
            tell(player, "failed");
            return false;
        }
        // The record is on the disk. Only now does the creature leave the world.
        stack.set(ModDataComponents.SOUL_CONTENTS.get(), picture.withTicket(ticket));
        VesselEffects.capture(player, living);
        target.discard();
        return true;
    }

    private static SoulContents picture(LivingEntity living, VesselCreature creature, UUID ticket) {
        var vitals = living instanceof MountVitals mount ? mount : null;
        List<Component> profile = new ArrayList<>();
        creature.vesselProfile(profile);
        return new SoulContents(living.getUUID(), ticket, living.getType().getDescription(),
                Optional.ofNullable(living.getCustomName()), creature.vesselVariant(),
                (int)Math.ceil(living.getHealth()), (int)Math.ceil(living.getMaxHealth()),
                vitals == null ? 0 : vitals.mountStamina(), vitals == null ? 0 : vitals.mountMaxStamina(), profile);
    }

    private static String label(Entity entity) {
        String name = entity.hasCustomName() ? entity.getCustomName().getString() + " / " : "";
        return name + EntityType.getKey(entity.getType());
    }

    // Releasing

    /** Materialises the vessel's creature where the player is aiming. The vessel empties only if it really appears. */
    public static boolean release(ServerPlayer player, ItemStack stack, BlockHitResult hit) {
        SoulContents contents = stack.get(ModDataComponents.SOUL_CONTENTS.get());
        if (contents == null || hit.getType() != HitResult.Type.BLOCK || player.isSpectator() || !player.isAlive()) return false;
        ServerLevel level = player.serverLevel();
        BlockPos clicked = hit.getBlockPos();
        if (!level.mayInteract(player, clicked) || !player.mayUseItemAt(clicked.relative(hit.getDirection()), hit.getDirection(), stack)) {
            tell(player, "forbidden");
            return false;
        }
        VesselLedger ledger = ledger(player.server);
        VesselLedger.Entry entry;
        try {
            entry = ledger.get(contents.creature());
        } catch (IOException unreadable) {
            LOGGER.error("Unreadable Soul Vessel record {}", contents.creature(), unreadable);
            tell(player, "unreadable");
            return false;
        }
        var verdict = ledger.check(entry, contents.ticket(), player.getUUID());
        switch (verdict) {
            case MISSING -> { tell(player, "unreadable"); return false; }
            case NOT_OWNER -> { tell(player, "not_yours"); return false; }
            case HOLLOW, DEAD -> {
                stack.remove(ModDataComponents.SOUL_CONTENTS.get());
                tell(player, verdict == VesselLedger.Verdict.DEAD ? "dead" : "hollow");
                return false;
            }
            default -> {}
        }
        if (loaded(player.server, contents.creature()) != null) {
            tell(player, "already_out");
            return false;
        }

        Entity entity = materialise(level, entry);
        if (entity == null) { tell(player, "unreadable"); return false; }
        var creature = (VesselCreature)entity;
        entity.refreshDimensions();
        Vec3 point = place(level, entity, creature, hit);
        if (point == null) { tell(player, "no_room"); return false; }

        long seal = entry.seal() + 1;
        entity.getPersistentData().putLong(SEAL, seal);
        entity.moveTo(point.x, point.y, point.z, player.getYRot() + 180, 0);
        settle(entity);
        creature.afterVesselRelease(Math.max(0, player.server.overworld().getGameTime() - entry.storedAt()));

        RELEASING.add(entity.getUUID());
        boolean added;
        try { added = level.addFreshEntity(entity); }
        finally { RELEASING.remove(entity.getUUID()); }
        if (!added) { tell(player, "forbidden"); return false; }
        try {
            ledger.released(entity.getUUID(), seal, level.dimension().location().toString(), entity.blockPosition().toShortString());
        } catch (IOException failure) {
            // Still the same tick: taking it back out leaves the vessel as it was.
            LOGGER.error("Soul Vessel could not record the release of {}", entity.getUUID(), failure);
            entity.discard();
            tell(player, "failed");
            return false;
        }
        stack.remove(ModDataComponents.SOUL_CONTENTS.get());
        VesselEffects.release(player, entity);
        return true;
    }

    public static Entity loaded(MinecraftServer server, UUID creature) {
        for (ServerLevel level : server.getAllLevels()) {
            Entity entity = level.getEntity(creature);
            if (entity != null && !entity.isRemoved()) return entity;
        }
        return null;
    }

    /** Rebuilds the creature from its record, without adding it to the world. Null when it cannot be done faithfully. */
    private static Entity materialise(ServerLevel level, VesselLedger.Entry entry) {
        try {
            CompoundTag data = entry.entity();
            int current = SharedConstants.getCurrentVersion().getDataVersion().getVersion();
            if (entry.dataVersion() > current) return null;
            if (entry.dataVersion() < current) {
                Tag updated = DataFixers.getDataFixer().update(References.ENTITY, new Dynamic<>(NbtOps.INSTANCE, (Tag)data),
                        entry.dataVersion(), current).getValue();
                data = (CompoundTag)updated;
            }
            Entity entity = EntityType.create(data, level).orElse(null);
            if (!(entity instanceof VesselCreature) || !entity.getUUID().equals(entry.creature())) return null;
            return entity;
        } catch (RuntimeException broken) {
            LOGGER.error("Soul Vessel creature {} could not be rebuilt; its record is untouched", entry.creature(), broken);
            return null;
        }
    }

    /** Momentary physical state does not survive a suspension. Health, effects and everything lasting do. */
    private static void settle(Entity entity) {
        entity.setDeltaMovement(Vec3.ZERO);
        entity.resetFallDistance();
        entity.clearFire();
        entity.setTicksFrozen(0);
        entity.setPortalCooldown();
        entity.setAirSupply(entity.getMaxAirSupply());
        if (entity instanceof LivingEntity living) {
            living.hurtTime = 0;
            living.yBodyRot = living.yHeadRot = living.getYRot();
        }
    }

    /**
     * A spot by the aimed block where the whole body fits, has something under it and is not behind a wall from the
     * aim. Tries the block itself first, then its neighbours, so a wide creature does not need a precise click.
     */
    /** Liquid in the body's space that this creature does not live in. */
    private static boolean drowned(ServerLevel level, VesselCreature creature, net.minecraft.world.phys.AABB box) {
        for (BlockPos pos : BlockPos.betweenClosed(BlockPos.containing(box.minX, box.minY, box.minZ),
                BlockPos.containing(box.maxX - 1e-7, box.maxY - 1e-7, box.maxZ - 1e-7))) {
            var fluid = level.getFluidState(pos);
            if (!fluid.isEmpty() && !creature.vesselSwims(fluid)) return true;
        }
        return false;
    }

    private static Vec3 place(ServerLevel level, Entity entity, VesselCreature creature, BlockHitResult hit) {
        Direction face = hit.getDirection();
        BlockPos clicked = hit.getBlockPos();
        boolean fluid = !level.getFluidState(clicked).isEmpty() && level.getBlockState(clicked).getCollisionShape(level, clicked).isEmpty();
        BlockPos base = fluid || face == Direction.UP ? clicked.above() : clicked.relative(face);
        Vec3 aim = hit.getLocation().add(Vec3.atLowerCornerOf(face.getNormal()).scale(.05)).add(0, .1, 0);
        int[][] around = {{0, 0}, {1, 0}, {-1, 0}, {0, 1}, {0, -1}, {1, 1}, {1, -1}, {-1, 1}, {-1, -1}};
        for (int[] offset : around) {
            for (int dy : new int[]{0, 1, -1, -2, -3}) {
                BlockPos feet = base.offset(offset[0], dy, offset[1]);
                BlockPos floor = feet.below();
                if (!level.isLoaded(feet) || level.isOutsideBuildHeight(feet)) continue;
                double y = creature.vesselSurface(level, floor);
                if (Double.isNaN(y)) continue;
                Vec3 point = new Vec3(feet.getX() + .5, y, feet.getZ() + .5);
                entity.setPos(point);
                var box = entity.getBoundingBox();
                // Liquid is looked for above the floor block: the floor itself may be what it floats on.
                if (!level.getWorldBorder().isWithinBounds(box) || box.maxY > level.getMaxBuildHeight()
                        || !level.noCollision(entity, box)
                        || drowned(level, creature, box.setMinY(Math.max(box.minY, floor.getY() + 1.001)))) continue;
                if (level.clip(new ClipContext(aim, box.getCenter(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, entity))
                        .getType() != HitResult.Type.MISS) continue;
                return point;
            }
        }
        return null;
    }
}
