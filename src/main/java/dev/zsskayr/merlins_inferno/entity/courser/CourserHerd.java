package dev.zsskayr.merlins_inferno.entity.courser;

import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.Vec3;

/**
 * The family that a wild Courser goes about with: a couple and two or three of their young. They stay in one place while there is something
 * to graze, and then move on together, always about the same way. The male is the one they go by, or the oldest of them when there is none.
 */
final class CourserHerd {
    private static final double SEES = 48;
    private final CourserEntity mob;
    private UUID id;
    /** Come by itself, and its family not there yet. */
    private boolean comes;
    private List<CourserEntity> all = List.of();
    private Vec3 camp;
    private int stays;
    private double course = Double.NaN;

    CourserHerd(CourserEntity mob) { this.mob = mob; }

    UUID id() { return id; }
    void leave() {
        id = null;
        all = List.of();
        camp = null;
    }
    /** Those of them that are about, itself among them. */
    List<CourserEntity> all() { return all; }
    CourserEntity leader() { return all.isEmpty() ? mob : all.getFirst(); }
    boolean leads() { return leader() == mob; }
    /** Where they are for now. */
    Vec3 camp() {
        CourserHerd its = leader().behaviour().herd();
        return its.camp == null ? leader().position() : its.camp;
    }
    /** The grown one that a young one keeps to: its mother, or another of her sex, or whoever leads. */
    CourserEntity guardian() {
        for (CourserEntity one : all) if (!one.small() && mob.company.bornOf(one)) return one;
        return all.stream().filter(one -> one != mob && !one.small() && one.female()).min(Comparator.comparingDouble(one -> one.distanceToSqr(mob))).orElse(leader());
    }

    void tick() {
        if (comes) {
            comes = false;
            brings();
        }
        if (id == null) id = mob.getUUID();
        if ((mob.tickCount + mob.getId()) % 20 == 0 || all.isEmpty())
            all = mob.level().getEntitiesOfClass(CourserEntity.class, mob.getBoundingBox().inflate(SEES, 24, SEES), one -> one.isAlive() && !one.owned() && id.equals(one.behaviour().herd().id)).stream()
                    .sorted(Comparator.comparing((CourserEntity one) -> one.small()).thenComparing(CourserEntity::female).thenComparing(one -> -one.ageTicks())).toList();
        if (all.isEmpty()) all = List.of(mob);
        if (!leads()) return;
        if (camp == null) {
            camp = mob.position();
            stays = CourserTuning.CAMPS / 2 + mob.getRandom().nextInt(CourserTuning.CAMPS_MORE);
        }
        // by night they stay where they are
        if (stays > 0) stays--;
        else if (CourserBehaviour.day(mob.level())) moves();
    }
    /** On to the next place, about the way they were going. */
    private void moves() {
        var random = mob.getRandom();
        if (Double.isNaN(course)) course = random.nextDouble() * Math.PI * 2;
        for (int i = 0; i < 10; i++) {
            double way = course + random.nextGaussian() * (.35 + i * .3), far = CourserTuning.MOVES + random.nextDouble() * CourserTuning.MOVES_MORE;
            Vec3 to = mob.position().add(Math.cos(way) * far, 0, Math.sin(way) * far);
            var at = net.minecraft.core.BlockPos.containing(to);
            if (!mob.level().isLoaded(at)) continue;
            at = mob.level().getHeightmapPos(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at);
            if (Math.abs(at.getY() - mob.getY()) > 20 || !mob.level().getFluidState(at.below()).isEmpty()) continue;
            camp = Vec3.atBottomCenterOf(at);
            course = way;
            break;
        }
        stays = CourserTuning.CAMPS + random.nextInt(CourserTuning.CAMPS_MORE);
    }
    /** What one of them is afraid of all of them are. */
    void alarm(net.minecraft.world.entity.LivingEntity from) { for (CourserEntity one : all) one.behaviour().alarmed(from); }

    // ---- how they come to be there

    /** Its breed is that of the land: each of the four has one of its own. */
    static void breeds(CourserEntity mob, ServerLevelAccessor level) {
        var biome = level.getBiome(mob.blockPosition());
        CourserKind kind = null;
        for (CourserKind one : CourserKind.values()) if (biome.is(ModTags.Biomes.courser(one))) kind = one;
        if (kind == null) {
            float warm = biome.value().getBaseTemperature();
            kind = warm < .3F ? CourserKind.WINTER : warm > .95F ? CourserKind.SUMMER : warm < .65F ? CourserKind.AUTUMN : CourserKind.SPRING;
        }
        mob.setCoat(CourserWild.roll(kind, mob.getRandom()));
    }
    /** Its family is made in its first tick: while the land is still being made there is no telling what is about it. */
    static void arrives(CourserEntity mob, ServerLevelAccessor level) { mob.behaviour().herd().comes = true; }
    private void brings() {
        if (!(mob.level() instanceof ServerLevel here) || mob.owned()) return;
        id = mob.getUUID();
        CourserEntity mate = ModEntityTypes.COURSER.get().create(here);
        if (mate == null) return;
        mate.setCoat(CourserWild.roll(mob.coat().breed, mob.getRandom()));
        mate.setFemale(!mob.female());
        mate.moveTo(mob.local(0, 2.2), mob.getYRot() + mob.getRandom().nextFloat() * 60 - 30, 0);
        if (!here.noCollision(mate)) mate.moveTo(mob.position(), mob.getYRot(), 0);
        mate.behaviour().herd().id = id;
        here.addFreshEntity(mate);
        CourserEntity mother = mob.female() ? mob : mate, father = mob.female() ? mate : mob;
        int young = mob.getRandom().nextFloat() < .65F ? 2 : 3;
        for (int i = 0; i < young; i++) {
            CourserEntity one = mother.young(mother.conceives(father), CourserAge.young(mob.getRandom()));
            if (one == null) continue;
            one.behaviour().herd().id = id;
            here.addFreshEntity(one);
            one.company.descends(mother.getUUID(), father.getUUID());
        }
    }

    void save(CompoundTag tag) {
        if (id != null) tag.putUUID("CourserHerd", id);
        if (comes) tag.putBoolean("CourserComes", true);
        if (!Double.isNaN(course)) tag.putDouble("CourserCourse", course);
    }
    void load(CompoundTag tag) {
        id = tag.hasUUID("CourserHerd") ? tag.getUUID("CourserHerd") : null;
        comes = tag.getBoolean("CourserComes");
        course = tag.contains("CourserCourse", 99) ? tag.getDouble("CourserCourse") : Double.NaN;
    }
}
