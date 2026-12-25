package dev.zsskayr.merlins_inferno.entity.circe;

import java.util.List;

import javax.annotation.Nullable;

import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/**
 * One house of hers in the world: where it stands, which way it is turned, and who lives there. Cells are those of the
 * drawing the house was built from (x east, y up from the ground layer, z south, the front door looking south);
 * {@code centre} is where the drawing's (-1, 0, 8), the middle of the grounds, came to lie.
 */
public record CirceHouse(BlockPos centre, Rotation rotation) {
    public static final int CENTRE_X = -1, CENTRE_Z = 8;

    /** Before the hearth. */
    private static final BlockPos HOME = new BlockPos(-1, 2, 3);
    /** On the grass before the porch, should her own floor be taken. */
    private static final BlockPos DOORSTEP = new BlockPos(0, 1, 13);
    private static final List<BlockPos> PIGS = List.of(new BlockPos(12, 1, 2), new BlockPos(12, 1, 8), new BlockPos(15, 1, 9));
    private static final List<BlockPos> WOLVES = List.of(new BlockPos(-6, 1, 13), new BlockPos(6, 1, 13), new BlockPos(-8, 1, 24), new BlockPos(8, 1, 20));
    /** How far from the middle a beast of the house may be and still count as at home. */
    private static final double GROUNDS = 48;

    public BlockPos cell(int x, int y, int z) {
        return this.centre.offset(new BlockPos(x - CENTRE_X, y, z - CENTRE_Z).rotate(this.rotation));
    }

    private BlockPos cell(BlockPos cell) { return cell(cell.getX(), cell.getY(), cell.getZ()); }

    /** A point of the drawing, for what does not stand in the middle of a block. */
    public Vec3 point(double x, double y, double z) {
        double dx = x - CENTRE_X - .5, dz = z - CENTRE_Z - .5;
        Vec3 turned = switch (this.rotation) {
            case NONE -> new Vec3(dx, y, dz);
            case CLOCKWISE_90 -> new Vec3(-dz, y, dx);
            case CLOCKWISE_180 -> new Vec3(-dx, y, -dz);
            case COUNTERCLOCKWISE_90 -> new Vec3(dz, y, -dx);
        };
        return new Vec3(this.centre.getX() + .5, this.centre.getY(), this.centre.getZ() + .5).add(turned);
    }

    public float yaw(float yaw) {
        return Mth.wrapDegrees(yaw + switch (this.rotation) {
            case NONE -> 0;
            case CLOCKWISE_90 -> 90;
            case CLOCKWISE_180 -> 180;
            case COUNTERCLOCKWISE_90 -> 270;
        });
    }

    // ---- the first time, as the world is made ----------------------------------------------------------------------

    /** Puts whoever lives inside {@code chunk} in their place. Each chunk is made once, so each of them comes once. */
    public void settle(ServerLevelAccessor level, BoundingBox chunk) {
        if (chunk.isInside(cell(HOME))) add(level, circe(level), cell(HOME), MobSpawnType.STRUCTURE);
        for (BlockPos post : PIGS) if (chunk.isInside(cell(post))) add(level, ModEntityTypes.GROVE_PIG.get().create(level.getLevel()), cell(post), MobSpawnType.STRUCTURE);
        for (BlockPos post : WOLVES) if (chunk.isInside(cell(post))) add(level, ModEntityTypes.GROVE_WOLF.get().create(level.getLevel()), cell(post), MobSpawnType.STRUCTURE);
    }

    @Nullable
    private CirceEntity circe(ServerLevelAccessor level) {
        CirceEntity circe = ModEntityTypes.CIRCE.get().create(level.getLevel());
        if (circe != null) circe.livesIn(this);
        return circe;
    }

    private void add(ServerLevelAccessor level, @Nullable Mob mob, BlockPos at, MobSpawnType how) {
        if (mob == null) return;
        // the pen and the yard look at the house, she looks at her door
        mob.moveTo(at.getX() + .5, at.getY(), at.getZ() + .5, yaw(mob instanceof CirceEntity ? 0 : 180), 0);
        mob.yHeadRot = mob.yBodyRot = mob.getYRot();
        mob.finalizeSpawn(level, level.getCurrentDifficultyAt(at), how, null);
        level.addFreshEntityWithPassengers(mob);
    }

    // ---- and every time after her death ----------------------------------------------------------------------------

    /** Whether the whole place, and everyone in it, is there to be looked at. */
    boolean loaded(ServerLevel level) {
        if (!level.isPositionEntityTicking(this.centre)) return false;
        int far = (int) GROUNDS >> 4, x = this.centre.getX() >> 4, z = this.centre.getZ() >> 4;
        for (int i = -far; i <= far; i++) for (int j = -far; j <= far; j++) {
            if (!level.hasChunk(x + i, z + j) || !level.areEntitiesLoaded(net.minecraft.world.level.ChunkPos.asLong(x + i, z + j))) return false;
        }
        return true;
    }

    /** She is at home again, and so is every beast that was lost. */
    void comeHome(ServerLevel level) {
        AABB grounds = new AABB(this.centre).inflate(GROUNDS);
        if (level.getEntitiesOfClass(CirceEntity.class, grounds, one -> one.isAlive() && equals(one.house())).isEmpty()) {
            CirceEntity circe = circe(level);
            BlockPos home = cell(HOME);
            if (circe != null) {
                if (!fits(level, circe, home)) home = open(level, cell(DOORSTEP));
                add(level, circe, home, MobSpawnType.EVENT);
                level.sendParticles(HexEntity.VIOLET, circe.getX(), circe.getY(.5), circe.getZ(), 30, .4, .7, .4, .02);
                level.playSound(null, home, SoundEvents.ILLUSIONER_MIRROR_MOVE, SoundSource.HOSTILE, 1, 1.2F);
            }
        }
        refill(level, ModEntityTypes.GROVE_PIG.get(), PIGS, level.getEntitiesOfClass(GrovePig.class, grounds, LivingEntity::isAlive).size());
        refill(level, ModEntityTypes.GROVE_WOLF.get(), WOLVES, level.getEntitiesOfClass(GroveWolf.class, grounds, wolf -> wolf.isAlive() && !wolf.called()).size());
    }

    private void refill(ServerLevel level, EntityType<? extends Mob> type, List<BlockPos> posts, int left) {
        for (int i = left; i < posts.size(); i++) {
            Mob beast = type.create(level);
            if (beast == null) continue;
            BlockPos post = cell(posts.get(i));
            add(level, beast, fits(level, beast, post) ? post : open(level, post), MobSpawnType.EVENT);
        }
    }

    /** Players build and dig: the place may no longer be what it was. */
    private static boolean fits(ServerLevel level, Mob mob, BlockPos at) {
        return level.getBlockState(at.below()).blocksMotion() && level.noCollision(mob.getType().getSpawnAABB(at.getX() + .5, at.getY(), at.getZ() + .5));
    }

    private static BlockPos open(ServerLevel level, BlockPos about) {
        return level.getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, about);
    }

    // ---- kept with the world ---------------------------------------------------------------------------------------

    CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putLong("Centre", this.centre.asLong());
        tag.putString("Rotation", this.rotation.name());
        return tag;
    }

    static CirceHouse load(CompoundTag tag) {
        return new CirceHouse(BlockPos.of(tag.getLong("Centre")), rotation(tag.getString("Rotation")));
    }

    public static Rotation rotation(String name) {
        for (Rotation rotation : Rotation.values()) if (rotation.name().equals(name)) return rotation;
        return Rotation.NONE;
    }
}
