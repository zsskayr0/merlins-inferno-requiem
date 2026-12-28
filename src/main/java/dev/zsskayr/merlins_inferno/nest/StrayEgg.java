package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.Comparator;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

/** An egg that is out of its wild nest, and where it is, until it lies again where it lay. It goes back as it was, whoever had it. */
public final class StrayEgg {
    /** Blocks about where it was last seen in which it is looked for, once nobody has it. */
    private static final double ABOUT = 24;

    /** Where it was laid. */
    public final BlockPos from;
    private final WyvernSpecies species;
    private final EggData data;
    private Player holder;
    private LooseEgg loose;
    private BlockPos lies;
    private Vec3 seen;
    private int lost;
    private long rests;
    private boolean settled;

    private StrayEgg(WyvernSpecies species, EggData data, BlockPos from) {
        this.species = species;
        this.data = data;
        this.from = from.immutable();
        seen = from.getCenter();
    }
    /** The one that lies there now, just before it is taken. */
    public static StrayEgg of(Level level, BlockPos at) {
        return level.getBlockEntity(at) instanceof WyvernEggBlockEntity egg ? new StrayEgg(egg.species(), egg.data(), at) : null;
    }
    private boolean is(ItemStack stack) { return stack.getItem() instanceof WyvernEggItem egg && egg.species() == species && is(EggData.of(stack, species)); }
    private boolean is(EggData other) { return other.seed() == data.seed() && other.coat().equals(data.coat()); }
    private boolean has(Player player) { return player.isAlive() && (is(player.getMainHandItem()) || is(player.getOffhandItem())); }
    private boolean there(BlockEntity one) { return one instanceof WyvernEggBlockEntity egg && egg.species() == species && !egg.hatches() && is(egg.data()); }

    /** Where it has got to. */
    public void look(ServerLevel level) {
        if (holder == null || holder.level() != level || !has(holder)) holder = level.players().stream().filter(this::has).findFirst().orElse(null);
        if (holder != null) {
            seen = holder.position();
            loose = null;
            lies = null;
            lost = 0;
            return;
        }
        if (loose != null && loose.isRemoved()) loose = null;
        if (loose == null && lies == null) loose = level.getEntitiesOfClass(LooseEgg.class, AABB.ofSize(seen, 2 * ABOUT, 128, 2 * ABOUT), one -> is(one.egg())).stream().findFirst().orElse(null);
        if (loose != null) {
            seen = loose.position();
            lost = 0;
            return;
        }
        if (lies == null || !level.isLoaded(lies) || !there(level.getBlockEntity(lies))) lies = planted(level);
        if (lies == null) lost++;
        else {
            seen = lies.getBottomCenter();
            lost = 0;
        }
    }
    private BlockPos planted(ServerLevel level) {
        BlockPos.MutableBlockPos best = null;
        for (int x = (int) (seen.x - ABOUT) >> 4; x <= (int) (seen.x + ABOUT) >> 4; x++) for (int z = (int) (seen.z - ABOUT) >> 4; z <= (int) (seen.z + ABOUT) >> 4; z++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            BlockPos one = chunk.getBlockEntities().values().stream().filter(this::there).map(BlockEntity::getBlockPos).min(Comparator.comparingDouble(at -> at.distToCenterSqr(seen))).orElse(null);
            if (one != null && (best == null || one.distToCenterSqr(seen) < best.distToCenterSqr(seen))) best = one.mutable();
        }
        return best == null ? null : best.immutable();
    }
    /** Who has it in their arms, or null. */
    public Player holder() { return holder; }
    /** Where it lies or falls, or where it was last seen. */
    public Vec3 seen() { return seen; }
    /** Whether it lies about for anybody to take. */
    public boolean free() { return holder == null && (loose != null || lies != null); }
    /** It lies where it lay, or as near to that as it can be. */
    public boolean home() { return settled || from.equals(lies); }
    /** Nobody of theirs could get at it: it is left where it is until then. */
    public void leave(long until) { rests = until; }
    public boolean rests(long now) { return now < rests; }
    /** How many times in a row it was not to be found. */
    public int lost() { return lost; }

    /** Up from where it is. False when it is there no more. */
    public boolean takesUp(ServerLevel level) {
        look(level);
        if (!free()) return false;
        if (loose != null) loose.discard();
        else ((WyvernEggBlock) level.getBlockState(lies).getBlock()).take(level, lies);
        loose = null;
        lies = null;
        lost = 0;
        return true;
    }
    public ItemStack stack() { return NestContent.egg(species, data); }
    /** Back where it lay; or, where something else is now, beside that. */
    public void setsDown(ServerLevel level) {
        if (level.getBlockState(from).canBeReplaced() && !net.minecraft.world.level.block.FallingBlock.isFree(level.getBlockState(from.below()))
                && LooseEgg.put(level, from, stack(), null, net.minecraft.sounds.SoundSource.NEUTRAL)) lies = from;
        else {
            falls(level, from.getBottomCenter().add(0, .2, 0));
            settled = true;
        }
    }
    /** Let go of there. */
    public void falls(ServerLevel level, Vec3 at) {
        loose = LooseEgg.at(level, at, stack());
        seen = at;
        level.addFreshEntity(loose);
    }

    public CompoundTag save() {
        CompoundTag tag = new CompoundTag();
        tag.putString("Kind", species.name());
        tag.put("From", NbtUtils.writeBlockPos(from));
        EggData.CODEC.encodeStart(NbtOps.INSTANCE, data).ifSuccess(t -> tag.put("Egg", t));
        return tag;
    }
    /** Null when it cannot be read. */
    public static StrayEgg load(CompoundTag tag) {
        EggData data = EggData.CODEC.parse(NbtOps.INSTANCE, tag.get("Egg")).result().orElse(null);
        BlockPos from = NbtUtils.readBlockPos(tag, "From").orElse(null);
        for (WyvernSpecies one : WyvernSpecies.values()) if (one.name().equals(tag.getString("Kind")) && data != null && from != null) return new StrayEgg(one, data, from);
        return null;
    }
}
