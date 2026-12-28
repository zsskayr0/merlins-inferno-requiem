package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.ecology.Territory;
import dev.zsskayr.merlins_inferno.ecology.TerritoryRegistry;
import dev.zsskayr.merlins_inferno.entity.creature.ties.Ties;
import dev.zsskayr.merlins_inferno.entity.wyvern.NestBrood.Place;
import dev.zsskayr.merlins_inferno.entity.wyvern.NestBrood.Role;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import dev.zsskayr.merlins_inferno.nest.WyvernEggBlock;
import dev.zsskayr.merlins_inferno.nest.WyvernEggBlockEntity;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.NestDwellers;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.NestPlans;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestPlan;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/** How a wild nest goes on: which egg is kept warm, when one is laid, where those that have grown up are to live, and who comes from elsewhere. By the rules of {@link NestBrood}. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
final class NestGrowth {
    /** Blocks from the nearest player from which nobody sees an egg being laid, or somebody come out of the blue. */
    private static final double UNSEEN = 24, AFAR = 56;
    private final NestFamily family;
    private final NestClan clan;
    private final NestPlan plan;
    private final ServerLevel level;
    /** The one egg that is kept warm just now. */
    private BlockPos warm;

    NestGrowth(NestFamily family, NestClan clan, ServerLevel level) {
        this.family = family;
        this.clan = clan;
        this.level = level;
        plan = family.plan;
    }
    boolean warms(BlockPos egg) { return egg.equals(warm); }

    void minute(long now) {
        clan.looks(family.members());
        warms();
        if (!family.quiet()) return;
        comesOfAge();
        lays(now);
        comes();
    }

    // ---- the eggs

    private int bed(BlockPos egg) { return family.bed(egg.getBottomCenter()); }
    private WyvernEntity here(Place place) {
        UUID one = clan.at(place);
        return one == null ? null : family.members().stream().filter(mob -> mob.getUUID().equals(one)).findFirst().orElse(null);
    }
    private List<BlockPos> laid() { return plan.eggs.stream().map(egg -> BlockPos.containing(egg[0], egg[1], egg[2])).toList(); }
    private WyvernEggBlockEntity egg(BlockPos at) {
        return FlightRoom.there(level, at) && level.getBlockEntity(at) instanceof WyvernEggBlockEntity egg && egg.data().waits() && !egg.over() ? egg : null;
    }
    /** One at a time, the furthest along first, and none while there are as many young as the nest has room for. */
    private void warms() {
        warm = null;
        if (clan.young() >= NestBrood.most(plan.homes.size())) return;
        long most = -1;
        for (BlockPos at : laid()) {
            WyvernEggBlockEntity egg = egg(at);
            if (egg == null || here(new Place(Role.HER, bed(at))) == null || egg.data().warmth() <= most) continue;
            most = egg.data().warmth();
            warm = at;
        }
    }
    /** One of them is out of its egg. */
    void born(BlockPos egg, WyvernEntity young) {
        int bed = bed(egg);
        double[] m = plan.homes.get(bed).middle();
        young.bornWild(BlockPos.containing(m[0], m[1], m[2]), clan.at(new Place(Role.HER, bed)), clan.at(new Place(Role.HIS, bed)));
        clan.takes(young, new Place(Role.YOUNG, bed));
        warm = null;
    }
    private void lays(long now) {
        if (now < clan.land.nextBirth()) return;
        List<BlockPos> free = new ArrayList<>();
        for (BlockPos at : laid()) {
            if (!FlightRoom.there(level, at)) return; // not all of the nest is there to be looked at
            BlockState state = level.getBlockState(at);
            if (!(state.getBlock() instanceof WyvernEggBlock) && state.canBeReplaced() && state.getFluidState().isEmpty() && level.getBlockState(at.below()).blocksMotion()) free.add(at);
        }
        if (free.isEmpty()) { // the next is due so long after one of these is gone
            clan.land.nextBirth(now + NestBrood.LAYS);
            return;
        }
        for (BlockPos at : free) {
            WyvernEntity her = here(new Place(Role.HER, bed(at))), him = here(new Place(Role.HIS, bed(at)));
            if (her == null || him == null || !her.grown() || !him.grown() || her.flying() || family.off(her.position(), bed(at)) > plan.homes.get(bed(at)).wide() + 4
                    || level.getNearestPlayer(at.getX(), at.getY(), at.getZ(), UNSEEN, false) != null) continue;
            for (WyvernEntity one : List.of(her, him)) dev.zsskayr.merlins_inferno.entity.creature.ties.Lineage.of(level.getServer()).notes(one);
            NestDwellers.egg(her.kind()).lay(level, at, her.conceives(him), level.random);
            clan.land.nextBirth(now + NestBrood.LAYS);
            return;
        }
    }

    // ---- those that have grown up

    private void comesOfAge() {
        for (WyvernEntity mob : family.members()) {
            if (!clan.young(mob) || !mob.grown() || !mob.canTakeWing() || mob.behaviour().watch().departs()) continue;
            var ties = Ties.of(level.getServer());
            Place place = NestBrood.takes(mob.female(), plan.homes.size(), clan::free, other -> {
                UUID mate = clan.at(other);
                return mate != null && ties.life(mob.getUUID()).kin(ties.life(mate), mob.getUUID(), mate);
            });
            if (place == null) mob.behaviour().watch().sends();
            else moves(mob, place);
            return; // the next in a minute
        }
    }
    private void moves(WyvernEntity mob, Place place) {
        double[] m = plan.homes.get(place.bed()).middle();
        clan.takes(mob, place);
        mob.nestsAt(BlockPos.containing(m[0], m[1], m[2]));
    }

    // ---- those from elsewhere

    private void comes() {
        RandomSource random = level.random;
        if (random.nextInt(NestBrood.STAYS) == 0) {
            List<Place> free = new ArrayList<>();
            for (int i = 0; i < plan.homes.size(); i++) for (Role role : new Role[]{Role.HER, Role.HIS}) if (clan.free(new Place(role, i))) free.add(new Place(role, i));
            if (!free.isEmpty()) settles(level, plan, clan, free.get(random.nextInt(free.size())));
        } else if (random.nextInt(NestBrood.PASSES) == 0 && !family.visited()) passes();
    }
    /** From the edge of their land it comes to live in that bed. */
    static boolean settles(ServerLevel level, NestPlan plan, NestClan clan, Place place) {
        double turn = level.random.nextDouble();
        double[] from = plan.at(turn);
        WyvernEntity one = comesFrom(level, plan, from, place.role() == Role.HER, Vec.yawOf(Vec.of(plan.site.x() - from[0], 0, plan.site.z() - from[2])), clan.at(place.mate()));
        if (one == null) return false;
        double[] m = plan.homes.get(place.bed()).middle();
        clan.takes(one, place);
        one.nestsAt(BlockPos.containing(m[0], m[1], m[2]));
        return true;
    }
    /** Somebody crosses their land, and means nothing by it. */
    private void passes() {
        double a = level.random.nextDouble() * Vec.TAU, r = plan.site.reach() + NestClan.GROUND - 8, aside = (level.random.nextDouble() - .5) * 1.2;
        double x = plan.site.x() + Math.sin(a) * r, z = plan.site.z() + Math.cos(a) * r, yaw = a + aside;
        BlockPos at = BlockPos.containing(x, 0, z);
        if (!FlightRoom.there(level, at)) return;
        double y = level.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()) + 34;
        WyvernEntity one = comesFrom(level, plan, new double[]{x, y, z}, level.random.nextBoolean(), yaw, null);
        if (one != null) one.behaviour().watch().wanders(yaw);
    }
    /** On the wing there, one that left another nest if there is any, or one nobody knows. Null where somebody would see it come, or the land is not there. */
    private static WyvernEntity comesFrom(ServerLevel level, NestPlan plan, double[] at, boolean female, double yaw, UUID mate) {
        BlockPos pos = BlockPos.containing(at[0], at[1], at[2]);
        if (!level.isPositionEntityTicking(pos) || level.getNearestPlayer(at[0], at[1], at[2], AFAR, false) != null) return null;
        WyvernSpecies kind = NestDwellers.species(plan.site.kind());
        var ties = Ties.of(level.getServer());
        CompoundTag kept = Wanderers.of(level.getServer()).takes(kind.id(), female, one -> mate == null || !one.hasUUID("UUID") || !ties.life(one.getUUID("UUID")).kin(ties.life(mate), one.getUUID("UUID"), mate));
        WyvernEntity one = NestDwellers.made(level, kind, female, WyvernAge.met(level.random));
        if (one == null) return null;
        if (kept != null) one.load(kept);
        one.moveTo(at[0], at[1], at[2], Vec.toGameYaw(yaw), 0);
        one.ground().yaw = yaw;
        one.setPersistenceRequired();
        if (!level.addFreshEntity(one)) return null;
        one.takeWing(14, 2);
        return one;
    }

    // ---- nests that stand empty

    private static final double ABOUT = 320;
    private static final Map<UUID, CompletableFuture<NestPlan>> ASKED = new HashMap<>();
    /** With nobody left in one there is nobody to look after it: that is done here, for those that somebody is near. */
    @SubscribeEvent static void ticks(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level) || level.getGameTime() % NestBrood.MINUTE != 600 || level.players().isEmpty()) return;
        TerritoryRegistry all = TerritoryRegistry.get(level);
        for (var player : level.players()) for (Territory land : all.near(player.blockPosition(), (int) ABOUT, one -> one.site().equals(NestClan.SITE) && one.readyForSettlers(level.getGameTime(), NestBrood.SETTLES))) {
            var asked = ASKED.computeIfAbsent(land.id(), id -> NestPlans.about(level, land.anchor()));
            if (!asked.isDone()) continue;
            ASKED.remove(land.id());
            NestPlan plan = asked.isCompletedExceptionally() ? null : asked.join();
            if (plan == null || plan.homes.isEmpty()) continue;
            NestClan clan = new NestClan(level, plan);
            int bed = level.random.nextInt(plan.homes.size());
            if (settles(level, plan, clan, new Place(Role.HER, bed))) settles(level, plan, clan, new Place(Role.HIS, bed));
        }
    }
    @SubscribeEvent static void stopped(ServerStoppedEvent event) { ASKED.clear(); }
}
