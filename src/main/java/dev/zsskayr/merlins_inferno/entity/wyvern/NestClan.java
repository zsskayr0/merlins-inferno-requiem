package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.ecology.Territory;
import dev.zsskayr.merlins_inferno.ecology.TerritoryRegistry;
import dev.zsskayr.merlins_inferno.entity.wyvern.NestBrood.Place;
import dev.zsskayr.merlins_inferno.entity.wyvern.NestBrood.Role;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestPlan;
import dev.zsskayr.merlins_inferno.worldgen.wildnest.core.NestSite;
import java.nio.charset.StandardCharsets;
import java.util.Collection;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;

/** Who lives in a wild nest, and whose the land about it is, whether they are there just now or their land was put away. */
final class NestClan {
    static final String SITE = "wild_nest";
    /** Blocks past the edge of the nest up to which the land is theirs. */
    static final int GROUND = 64;
    /** Minutes for which one was not where it was last seen, its land being there, after which it is no more. */
    private static final int LOST = 15;

    final Territory land;
    private final TerritoryRegistry all;
    private final ServerLevel level;
    private final NestPlan plan;
    /** Minutes for which each place has been seen empty: hers and his, bed by bed. */
    private final int[] bare;

    NestClan(ServerLevel level, NestPlan plan) {
        this.level = level;
        this.plan = plan;
        all = TerritoryRegistry.get(level);
        bare = new int[2 * plan.homes.size()];
        NestSite site = plan.site;
        UUID id = UUID.nameUUIDFromBytes((SITE + " " + site.x() + " " + site.z()).getBytes(StandardCharsets.UTF_8));
        Territory known = all.find(id);
        if (known == null) {
            String kind = site.kind().name().toLowerCase(Locale.ROOT);
            known = all.register(new Territory(id, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, kind + "_wyvern"), new BlockPos(site.x(), site.y(), site.z()),
                    site.reach() + GROUND, SITE, kind, level.getGameTime()));
            known.nextBirth(level.getGameTime() + (long) (level.random.nextDouble() * NestBrood.LAYS));
        }
        land = known;
    }

    Place place(UUID one) {
        var resident = land.resident(one);
        return resident == null ? null : Place.read(resident.role);
    }
    UUID at(Place place) {
        for (var one : land.residents()) if (place.equals(Place.read(one.role))) return one.id;
        return null;
    }
    int young() { return (int) land.residents().stream().map(one -> Place.read(one.role)).filter(place -> place != null && place.role() == Role.YOUNG).count(); }
    boolean young(WyvernEntity mob) {
        Place place = place(mob.getUUID());
        return place != null && place.role() == Role.YOUNG;
    }
    /** Nobody has it, and that was seen for a while: those who have it may only not have been met yet. */
    boolean free(Place place) { return at(place) == null && bare[index(place)] >= NestBrood.BARE; }
    private static int index(Place place) { return 2 * place.bed() + (place.role() == Role.HIS ? 1 : 0); }

    /** It lives in that bed: as one of the two if it is grown and that place is nobody's, and else as one of the young. */
    void holds(WyvernEntity mob, int bed) {
        Place was = place(mob.getUUID()), seat = new Place(NestBrood.seat(mob.female()), bed);
        if (was != null && was.bed() == bed && was.role() != seat.mate().role()) seat = was;
        else if (!mob.grown() || at(seat) != null) seat = new Place(Role.YOUNG, bed);
        takes(mob, seat);
    }
    void takes(WyvernEntity mob, Place place) {
        all.join(land, mob.getUUID(), place.written(), mob.blockPosition(), level.getGameTime());
        if (place.role() != Role.YOUNG) bare[index(place)] = 0;
    }
    void lost(UUID one) { all.leave(one, level.getGameTime()); }

    /** Once a minute: who is still about. */
    void looks(Collection<WyvernEntity> about) {
        long now = level.getGameTime();
        for (var one : List.copyOf(land.residents())) {
            WyvernEntity mob = about.stream().filter(other -> other.getUUID().equals(one.id)).findFirst().orElse(null);
            if (mob != null) land.seen(one.id, mob.blockPosition(), now, true);
            else if (level.isPositionEntityTicking(BlockPos.of(one.lastPos)) && level.getEntity(one.id) == null && ++one.strikes > LOST) lost(one.id);
        }
        for (int i = 0; i < bare.length; i++) {
            double[] bed = plan.homes.get(i / 2).middle();
            boolean there = level.isPositionEntityTicking(BlockPos.containing(bed[0], bed[1], bed[2]));
            bare[i] = there && at(new Place(i % 2 == 0 ? Role.HER : Role.HIS, i / 2)) == null ? bare[i] + 1 : 0;
        }
        all.changed();
    }
}
