package dev.zsskayr.merlins_inferno.entity.creature.manners;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Predicate;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.npc.AbstractVillager;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.structure.StructureStart;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * What there is to be pointed out from where a creature is: others of its kind, animals, villages and ruins, high ground,
 * land it likes, the sun and the moon, and home. It only ever looks at land that is there already, and shows nothing twice
 * until it has shown a good many others.
 */
public final class Sights {
    /** What a species is taken with over what its personality makes of things, and what it looks for that others do not. */
    public interface Taste {
        default double fond(Sight.Kind kind) { return 1; }
        /** What a building is to it. */
        default Sight.Kind building(StructureStart start) { return Sight.Kind.PLACE; }
        /** Things of its own. It may only look where {@link Sights#loaded} says so. */
        default void more(ServerLevel level, Vec3 eyes, Vec3 going, Consumer<Sight> found) {}
    }
    /** Blocks it sees that far: living things, and places. And how near is too near to need pointing at. */
    private static final double FAR = 72, NEAR = 16;
    private static final int CHUNKS = 11, REMEMBERS = 24;
    /** Radians to either side of the way it goes in which it finds things. */
    private static final double WIDE = 1.4;
    /** Blocks that high ground stands over the land under it. */
    private static final int STANDS_OVER = 32;

    private final Mob mob;
    private final TagKey<Biome> delights;
    private final Predicate<LivingEntity> prey;
    private final Taste taste;
    private final Set<String> shown = new LinkedHashSet<>();

    /** {@code delights}: the land its species likes. {@code prey}: what it would hunt just now. */
    public Sights(Mob mob, TagKey<Biome> delights, Predicate<LivingEntity> prey) { this(mob, delights, prey, new Taste() {}); }
    public Sights(Mob mob, TagKey<Biome> delights, Predicate<LivingEntity> prey, Taste taste) {
        this.mob = mob;
        this.delights = delights;
        this.prey = prey;
        this.taste = taste;
    }

    /** One of them, leaning on what it is fond of; null when there is nothing. {@code home}: it would like to go there. */
    public Sight find(Manners manners, Vec3 going, BlockPos home) {
        List<Sight> all = new ArrayList<>();
        if (!(mob.level() instanceof ServerLevel level)) return null;
        Vec3 eyes = mob.getEyePosition();
        beings(level, all);
        places(level, eyes, all);
        if (!level.dimensionType().hasCeiling()) {
            heights(level, eyes, all);
            sky(level, eyes, all);
        }
        land(level, eyes, going, all);
        taste.more(level, eyes, going, all::add);
        if (home != null) add(all, Sight.Kind.HOME, "home", Vec3.atCenterOf(home), null);
        double sum = 0;
        for (var i = all.iterator(); i.hasNext(); ) {
            Sight one = i.next();
            if (shown.contains(one.key()) || !ahead(eyes, going, one.place()) || !one.endless() && one.kind() != Sight.Kind.HOME && !sees(level, eyes, one)) i.remove();
            else sum += fond(manners, one);
        }
        RandomSource random = mob.getRandom();
        double roll = random.nextDouble() * sum;
        for (Sight one : all) if ((roll -= fond(manners, one)) <= 0) {
            shown.add(one.key());
            if (shown.size() > REMEMBERS) shown.remove(shown.iterator().next());
            return one;
        }
        return null;
    }

    private double fond(Manners manners, Sight one) { return manners.fond(one.kind()) * taste.fond(one.kind()); }
    private static void add(List<Sight> all, Sight.Kind kind, String key, Vec3 at, LivingEntity who) { all.add(new Sight(kind, key, at, who)); }
    static boolean ahead(Vec3 from, Vec3 going, Vec3 to) {
        Vec3 off = to.subtract(from);
        double far = off.horizontalDistance(), on = going.horizontalDistance();
        if (off.length() < NEAR) return false;
        return far < 1e-3 || on < 1e-3 || (off.x * going.x + off.z * going.z) / (far * on) > Math.cos(WIDE);
    }

    private void beings(ServerLevel level, List<Sight> all) {
        for (Mob one : level.getEntitiesOfClass(Mob.class, mob.getBoundingBox().inflate(FAR), one -> one != mob && one.isAlive() && !one.isInvisible() && !one.isPassenger())) {
            Sight.Kind kind = one instanceof CreatureMount other ? other.getOwnerUUID() != null ? null : one.getType() == mob.getType() ? Sight.Kind.KIN : Sight.Kind.BEAST
                    : one instanceof OwnableEntity pet && pet.getOwnerUUID() != null ? null
                    : one instanceof AbstractVillager ? Sight.Kind.PEOPLE : prey.test(one) ? Sight.Kind.PREY : null;
            if (kind == null) continue;
            // one of a herd, or of a village, stands for all of them
            add(all, kind, kind == Sight.Kind.KIN || kind == Sight.Kind.BEAST ? one.getStringUUID() : kind + " " + (one.getBlockX() >> 6) + " " + (one.getBlockZ() >> 6), one.position(), one);
        }
    }
    private void places(ServerLevel level, Vec3 eyes, List<Sight> all) {
        int cx = mob.getBlockX() >> 4, cz = mob.getBlockZ() >> 4;
        for (int x = cx - CHUNKS; x <= cx + CHUNKS; x++) for (int z = cz - CHUNKS; z <= cz + CHUNKS; z++) {
            LevelChunk chunk = level.getChunkSource().getChunkNow(x, z);
            if (chunk == null) continue;
            for (var entry : chunk.getAllStarts().entrySet()) {
                StructureStart start = entry.getValue();
                if (!start.isValid()) continue;
                var box = start.getBoundingBox();
                BlockPos middle = box.getCenter();
                // nothing of what lies under the ground
                Integer ground = height(level, middle.getX(), middle.getZ());
                if (ground == null || box.maxY() < ground - 1 || box.maxY() - level.getMinBuildHeight() < 1) continue;
                add(all, taste.building(start), "place " + x + " " + z + " " + box.minY(), new Vec3(middle.getX() + .5, Math.min(box.maxY(), ground + 8), middle.getZ() + .5), null);
            }
        }
    }
    private void heights(ServerLevel level, Vec3 eyes, List<Sight> all) {
        Integer here = height(level, mob.getBlockX(), mob.getBlockZ());
        if (here == null) return;
        Vec3 best = null;
        for (int ring = 3; ring <= CHUNKS; ring += 2) for (int i = 0; i < 24; i++) {
            double turn = i * Math.PI / 12, x = eyes.x + Math.cos(turn) * ring * 16, z = eyes.z + Math.sin(turn) * ring * 16;
            Integer top = height(level, (int) Math.floor(x), (int) Math.floor(z));
            if (top != null && top > here + STANDS_OVER && (best == null || top > best.y)) best = new Vec3(x, top, z);
        }
        if (best != null) add(all, Sight.Kind.PEAK, "peak " + ((int) best.x >> 6) + " " + ((int) best.z >> 6), best, null);
    }
    /** Land it likes, further on, when it is not in it already. */
    private void land(ServerLevel level, Vec3 eyes, Vec3 going, List<Sight> all) {
        if (level.getBiome(mob.blockPosition()).is(delights)) return;
        double way = Math.atan2(going.z, going.x);
        for (int out = 64; out <= CHUNKS * 16; out += 32) for (int side = -2; side <= 2; side++) {
            double turn = way + side * .5;
            int x = (int) Math.floor(eyes.x + Math.cos(turn) * out), z = (int) Math.floor(eyes.z + Math.sin(turn) * out);
            Integer top = height(level, x, z);
            if (top == null) continue;
            var biome = level.getBiome(new BlockPos(x, top, z));
            if (!biome.is(delights)) continue;
            add(all, Sight.Kind.LAND, "land " + biome.unwrapKey().map(k -> k.location().toString()).orElse(""), new Vec3(x, top, z), null);
            return;
        }
    }
    /** The sun as it rises or goes down, and a full moon coming up. */
    private void sky(ServerLevel level, Vec3 eyes, List<Sight> all) {
        if (!level.dimensionType().hasSkyLight() || level.isRaining() || !level.canSeeSky(mob.blockPosition())) return;
        long time = level.getDayTime() % 24000;
        double side = time > 23000 || time < 600 ? 1 : time > 11600 && time < 13000 ? -1 : time > 13200 && time < 15000 && level.getMoonPhase() == 0 ? 1 : 0;
        if (side != 0) add(all, Sight.Kind.SKY, "sky " + level.getDayTime() / 6000, eyes.add(side * 400, 60, 0), null);
    }

    /** The top of the land there, or null when it is not loaded. */
    private static Integer height(ServerLevel level, int x, int z) {
        LevelChunk chunk = level.getChunkSource().getChunkNow(x >> 4, z >> 4);
        return chunk == null ? null : chunk.getHeight(Heightmap.Types.WORLD_SURFACE, x & 15, z & 15) + 1;
    }
    /** Whether the land is there all the way between two points, so that looking along it loads nothing. */
    public static boolean loaded(ServerLevel level, Vec3 from, Vec3 to) {
        Vec3 way = to.subtract(from);
        double far = way.length();
        for (double on = 0; on <= far; on += 8) if (level.getChunkSource().getChunkNow((int) Math.floor(from.x + way.x * on / far) >> 4, (int) Math.floor(from.z + way.z * on / far) >> 4) == null) return false;
        return true;
    }
    private boolean sees(ServerLevel level, Vec3 eyes, Sight one) {
        Vec3 to = one.place();
        if (!loaded(level, eyes, to)) return false;
        HitResult hit = level.clip(new ClipContext(eyes, to, ClipContext.Block.VISUAL, ClipContext.Fluid.NONE, mob));
        // what is seen of a place, or of a hill, is the near side of it
        return hit.getType() == HitResult.Type.MISS || one.who() == null && hit.getLocation().distanceTo(to) < 24;
    }
    public static TagKey<Biome> delights(net.minecraft.resources.ResourceLocation species) { return TagKey.create(Registries.BIOME, species.withPrefix("delights/")); }
}
