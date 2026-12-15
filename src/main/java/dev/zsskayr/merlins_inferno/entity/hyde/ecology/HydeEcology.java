package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.ecology.Territory;
import dev.zsskayr.merlins_inferno.ecology.TerritoryRegistry;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Role;
import dev.zsskayr.merlins_inferno.entity.hyde.ecology.HydeSocial.Sex;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModStructureTypes;
import dev.zsskayr.merlins_inferno.worldgen.structure.HydeDenPiece;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LightLayer;
import net.minecraft.world.level.ServerLevelAccessor;
import net.minecraft.world.level.WorldGenLevel;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.EntityLeaveLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingDeathEvent;
import net.neoforged.neoforge.event.level.BlockEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.LevelTickEvent;

/**
 * The Hyde population: dens become territories, residents are counted in and out, empty dens are settled again after a
 * while, pairs have young and grown young move on. All of it runs near players: each tick-second one player of a level
 * is looked around (its loaded chunks for new dens, the territories within reach for audits), so the cost follows the
 * players, never the size of the world. Nothing is simulated for unloaded ground: an unloaded resident is only absent.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class HydeEcology {
    public static final ResourceLocation SPECIES = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde");
    private static final int SCAN_CHUNKS = 4;
    private static final int AUDIT_RANGE = 112;
    private static final int INTEGRITY_EVERY = 200;
    private static final int OBSTRUCTED_LIMIT = 6;
    private static final int MISSING_STRIKES = 3;

    private static final Map<ResourceKey<Level>, LongOpenHashSet> SCANNED = new HashMap<>();
    private static final Map<UUID, Long> LAST_CHECK = new HashMap<>();
    private static final Map<UUID, Long> LAST_ROLL = new HashMap<>();
    /** Since when each den has had a single resident waiting for a mate (in memory: a restart only delays the arrival). */
    private static final Map<UUID, Long> LONELY = new HashMap<>();
    private static final Set<UUID> DEBUG = new HashSet<>();

    private HydeEcology() {}

    /** Plain counters for /hyde ecology metrics; time is measured, not estimated. */
    public static final class Metrics {
        public static long observeNanos, observes, worstNanos, scannedChunks, audits, territoriesFound, settled, recolonised,
                births, dispersals, tamed, deaths, missing, abandoned, claimed, paired;
        public static void reset() {
            observeNanos = observes = worstNanos = scannedChunks = audits = territoriesFound = settled = recolonised = 0;
            births = dispersals = tamed = deaths = missing = abandoned = claimed = paired = 0;
        }
    }

    public static UUID denTerritoryId(BlockPos rest) {
        return UUID.nameUUIDFromBytes(("merlins_inferno:hyde_den/" + rest.asLong()).getBytes(StandardCharsets.UTF_8));
    }

    // ---- groups

    /** First residents of a freshly generated den (worldgen thread: entities only, no registry access). */
    public static void populateDen(WorldGenLevel level, HydeDenPiece piece, RandomSource random) {
        HydeHabitat habitat = HydeHabitat.of(level.getLevel().dimension());
        if (random.nextFloat() < habitat.vacantDenChance()) return;
        HydeSocial social = habitat.rollSocial(random);
        spawnGroup(level, denTerritoryId(piece.rest()), piece.rest(), habitat.territoryRadius(), piece.siteId(),
                piece.facing(), social, habitat, random, MobSpawnType.STRUCTURE);
    }

    /** How many animals a den keeps: a small one has room for three, the rest for the habitat's limit. */
    public static int capacity(String site, HydeHabitat habitat) {
        return site != null && site.endsWith("_" + HydeDenKind.SMALL.id()) ? Math.min(3, habitat.maxResidents()) : habitat.maxResidents();
    }

    /**
     * A whole group at once, so relations are real: parents and cubs, or mates, know each other's ids before any of them
     * is in the world. A group larger than the den holds loses its last members (cubs first); members that do not fit
     * the ground are skipped rather than pushed into rock.
     */
    public static List<HydeEntity> spawnGroup(ServerLevelAccessor level, UUID territory, BlockPos anchor, int radius, String site,
                                              Direction facing, HydeSocial social, HydeHabitat habitat, RandomSource random,
                                              MobSpawnType reason) {
        List<HydeEntity> group = new ArrayList<>();
        var members = social.members(random, habitat.twinChance());
        int room = Math.max(1, capacity(site, habitat));
        if (members.size() > room) members = members.subList(0, room);
        HydePhenotype motherCoat = habitat.rollPhenotype(random), fatherCoat = habitat.rollPhenotype(random);
        for (int i = 0; i < members.size(); i++) {
            var member = members.get(i);
            HydeEntity hyde = ModEntityTypes.HYDE.get().create(level.getLevel());
            if (hyde == null || !place(level, hyde, anchor, facing, i, random)) continue;
            hyde.finalizeSpawn(level, level.getCurrentDifficultyAt(anchor), reason, null);
            // Its age follows its place: cubs are babies or children, parents adults or old ones (HydeAge#wild).
            hyde.setWildAge(member.role());
            var kin = hyde.kin();
            kin.sex(member.sex());
            kin.settle(territory, member.role(), anchor, radius, site, social.id());
            boolean sired = social == HydeSocial.FAMILY || social == HydeSocial.PACK;
            hyde.setPhenotype(switch (member.role()) {
                case CUB, ADULT -> sired ? habitat.cubPhenotype(motherCoat, fatherCoat, random)
                        : member.role() == Role.CUB ? habitat.cubPhenotype(motherCoat, null, random) : motherCoat;
                case MATE -> member.sex() == Sex.FEMALE ? motherCoat : fatherCoat;
                default -> motherCoat;
            });
            group.add(hyde);
        }
        UUID mother = null, female = null, male = null;
        for (HydeEntity h : group) {
            if (h.kin().role() == Role.MOTHER) mother = h.getUUID();
            if (h.kin().role() == Role.MATE) { if (h.kin().sex(h.getUUID()) == Sex.FEMALE) female = h.getUUID(); else male = h.getUUID(); }
        }
        if (mother == null) mother = female;
        for (HydeEntity h : group) {
            boolean offspring = h.kin().role() == Role.CUB || h.kin().role() == Role.ADULT && social == HydeSocial.PACK;
            if (offspring) h.kin().parents(mother, mother != null && mother.equals(female) ? male : null);
            if (h.kin().role() == Role.MATE) h.kin().mate(h.getUUID().equals(female) ? male : female);
            level.addFreshEntityWithPassengers(h);
        }
        return group;
    }

    /** Puts the {@code slot}th animal of a group on its spot beside the bed, or the next free one; false if none fits. */
    private static boolean place(ServerLevelAccessor level, HydeEntity hyde, BlockPos anchor, Direction facing, int slot,
                                 RandomSource random) {
        Direction side = facing.getClockWise();
        double[][] offsets = {{.5, .5}, {-1.2, .4}, {1.9, .6}, {.5, 1.9}, {-.8, -1.2}};
        for (int k = slot; k < offsets.length + slot; k++) {
            double[] o = offsets[k % offsets.length];
            double x = anchor.getX() + .5 + side.getStepX() * o[0] + facing.getStepX() * o[1];
            double z = anchor.getZ() + .5 + side.getStepZ() * o[0] + facing.getStepZ() * o[1];
            hyde.moveTo(x, anchor.getY(), z, facing.toYRot() + random.nextInt(60) - 30, 0);
            if (level.noCollision(hyde) && !level.getBlockState(BlockPos.containing(x, anchor.getY() - 1, z)).isAir()) return true;
        }
        return false;
    }

    // ---- pairs

    /**
     * The grown residents of a den, as entities, or {@code null} while any of them is out of reach (its sex is then
     * unknown, so the den is not judged).
     */
    static List<HydeEntity> grownResidents(ServerLevel level, Territory t) {
        List<HydeEntity> adults = new ArrayList<>();
        for (var r : t.residents()) {
            if (!(level.getEntity(r.id) instanceof HydeEntity h) || !h.isAlive()) return null;
            if (!h.young() && !h.owned()) adults.add(h);
        }
        return adults;
    }

    static HydeSocial.Opening opening(List<HydeEntity> adults) {
        if (adults == null || adults.isEmpty()) return null;
        List<HydeSocial.Adult> view = new ArrayList<>();
        for (HydeEntity h : adults) view.add(new HydeSocial.Adult(h.getUUID(), h.kin().sex(h.getUUID()), h.kin().mate(),
                h.kin().role() != Role.ADULT));
        return HydeSocial.opening(view);
    }

    /** A den that could take one more animal and is fit to live in. */
    private static boolean roomFor(Territory t, HydeHabitat habitat) {
        return t.hasDen() && t.state() == Territory.State.OCCUPIED && t.population() < capacity(t.site(), habitat)
                && t.obstructed() == 0 && t.disturbance() < habitat.disturbanceLimit();
    }

    /**
     * A wanderer meets a den whose resident is single and of the other sex, and moves in as its mate. Pairs come before
     * empty dens: a lone animal in a den is the place most in need of company.
     */
    public static boolean claimMate(HydeEntity hyde) {
        if (!(hyde.level() instanceof ServerLevel level) || hyde.owned() || hyde.young() || hyde.kin().resident()) return false;
        var habitat = HydeHabitat.of(level.dimension());
        var registry = TerritoryRegistry.get(level);
        Sex own = hyde.kin().sex(hyde.getUUID());
        Territory best = null;
        HydeSocial.Opening bestOpening = null;
        double bestDistance = Double.MAX_VALUE;
        for (Territory t : registry.near(hyde.blockPosition(), 64, t -> t.species().equals(SPECIES) && roomFor(t, habitat))) {
            var opening = opening(grownResidents(level, t));
            if (opening == null || opening.wanted() != own) continue;
            double d = t.anchor().distSqr(hyde.blockPosition());
            if (d < bestDistance) { bestDistance = d; best = t; bestOpening = opening; }
        }
        return best != null && pair(level, registry, best, hyde, bestOpening.partner());
    }

    /** Settles {@code newcomer} in {@code t} as the mate of {@code partner}, a resident; both remember each other. */
    static boolean pair(ServerLevel level, TerritoryRegistry registry, Territory t, HydeEntity newcomer, UUID partner) {
        if (!(level.getEntity(partner) instanceof HydeEntity other)) return false;
        long now = level.getGameTime();
        boolean young = false;
        for (var r : t.residents()) if (level.getEntity(r.id) instanceof HydeEntity h && h.young()) young = true;
        HydeSocial social = young || other.kin().role() == Role.MOTHER ? HydeSocial.FAMILY : HydeSocial.BREEDING_PAIR;
        var kin = newcomer.kin();
        kin.settle(t.id(), Role.MATE, t.anchor(), t.radius(), t.site(), social.id());
        if (!registry.join(t, newcomer.getUUID(), Role.MATE.id(), newcomer.blockPosition(), now)) { kin.unsettle(); return false; }
        kin.registered(true);
        kin.mate(partner);
        other.kin().mate(newcomer.getUUID());
        // A mother keeps her role while she has young; a lone adult becomes one of a pair.
        if (other.kin().role() == Role.ADULT) {
            other.kin().role(Role.MATE);
            registry.join(t, partner, Role.MATE.id(), other.blockPosition(), now);
        }
        t.social(social.id());
        LONELY.remove(t.id());
        registry.changed();
        Metrics.paired++;
        return true;
    }

    /**
     * The den's own answer to a lasting loneliness: when its single resident has waited half the recolonisation cooldown
     * without a wanderer coming by, a mate arrives under the same rules as settlers of an empty den (out of sight, within a
     * player's loaded area, never beside a tamed Hyde, one roll a minute). {@code force} skips the clock and the roll.
     */
    public static String bringMate(ServerLevel level, TerritoryRegistry registry, Territory t, HydeHabitat habitat, boolean force) {
        long now = level.getGameTime();
        if (!t.hasDen()) return "no_den";
        if (t.state() != Territory.State.OCCUPIED) return "not_occupied";
        if (!level.isPositionEntityTicking(t.anchor())) return "unloaded";
        var opening = opening(grownResidents(level, t));
        if (opening == null) { LONELY.remove(t.id()); return "no_opening"; }
        if (t.population() >= capacity(t.site(), habitat)) return "full";
        long since = LONELY.computeIfAbsent(t.id(), k -> now);
        if (!force && now - since < habitat.recolonizeCooldown() / 2) return "lonely";
        String blocked = settlerBlocked(level, t, habitat, force);
        if (blocked != null) return blocked;
        HydeEntity mate = ModEntityTypes.HYDE.get().create(level);
        if (mate == null) return "no_room";
        Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(level.random);
        if (!place(level, mate, t.anchor(), facing, t.population(), level.random)) return "no_room";
        mate.finalizeSpawn(level, level.getCurrentDifficultyAt(t.anchor()), MobSpawnType.NATURAL, null);
        mate.setWildAge(Role.MATE);
        mate.kin().sex(opening.wanted());
        if (!pair(level, registry, t, mate, opening.partner())) return "no_room";
        level.addFreshEntity(mate);
        return "paired";
    }

    // ---- life events, called by the animals themselves

    /** From finalizeSpawn: youth, coat and sex of a Hyde that appears on its own (natural, egg, command, structure). */
    public static void firstLife(HydeEntity hyde, ServerLevelAccessor world, MobSpawnType type) {
        var habitat = HydeHabitat.of(world.getLevel().dimension());
        var random = hyde.getRandom();
        boolean young = type == MobSpawnType.NATURAL ? random.nextFloat() < habitat.juvenileChance() : random.nextInt(3) == 0;
        hyde.setWildAge(young ? Role.JUVENILE : Role.WANDERER);
        hyde.setPhenotype(habitat.rollPhenotype(random));
        hyde.kin().sex(Sex.of(random));
        hyde.kin().role(young ? Role.JUVENILE : Role.WANDERER);
    }

    public static void report(HydeEntity hyde) {
        if (!(hyde.level() instanceof ServerLevel level) || !hyde.kin().resident()) return;
        var registry = TerritoryRegistry.get(level);
        Territory t = registry.find(hyde.kin().territory());
        if (t != null && t.resident(hyde.getUUID()) != null) {
            t.seen(hyde.getUUID(), hyde.blockPosition(), level.getGameTime(), true);
            registry.changed();
        }
    }

    public static void tamed(HydeEntity hyde) {
        if (!(hyde.level() instanceof ServerLevel level)) return;
        TerritoryRegistry.get(level).leave(hyde.getUUID(), level.getGameTime());
        if (hyde.kin().resident()) hyde.kin().unsettle();
        Metrics.tamed++;
    }

    /** Grown up. A cub leaves its mother's ground; a lone youngster keeps its den as an adult. True if it leaves. */
    public static boolean matured(HydeEntity hyde) {
        var kin = hyde.kin();
        if (kin.role() == Role.JUVENILE && kin.resident()) {
            kin.role(Role.ADULT);
            if (hyde.level() instanceof ServerLevel level) {
                var registry = TerritoryRegistry.get(level);
                Territory t = registry.find(kin.territory());
                if (t != null) {
                    registry.join(t, hyde.getUUID(), Role.ADULT.id(), hyde.blockPosition(), level.getGameTime());
                    t.social(HydeSocial.SOLITARY_ADULT.id());
                }
            }
            return false;
        }
        if (kin.resident() && hyde.level() instanceof ServerLevel level) {
            TerritoryRegistry.get(level).leave(hyde.getUUID(), level.getGameTime());
            kin.unsettle();
            Metrics.dispersals++;
        }
        kin.role(Role.WANDERER);
        return true;
    }

    /** A wanderer finds an empty den that has been empty for a while and takes it. */
    public static boolean claimVacant(HydeEntity hyde) {
        if (!(hyde.level() instanceof ServerLevel level) || hyde.owned() || hyde.kin().resident()) return false;
        var habitat = HydeHabitat.of(level.dimension());
        long now = level.getGameTime();
        var registry = TerritoryRegistry.get(level);
        Territory best = null;
        double bestDistance = Double.MAX_VALUE;
        for (Territory t : registry.near(hyde.blockPosition(), 64, t -> t.species().equals(SPECIES) && t.hasDen()
                && t.readyForSettlers(now, habitat.recolonizeCooldown() / 2) && t.obstructed() == 0
                && t.disturbance() < habitat.disturbanceLimit())) {
            double d = t.anchor().distSqr(hyde.blockPosition());
            if (d < bestDistance) { bestDistance = d; best = t; }
        }
        if (best == null) return false;
        var kin = hyde.kin();
        kin.settle(best.id(), Role.ADULT, best.anchor(), best.radius(), best.site(), HydeSocial.SOLITARY_ADULT.id());
        if (!registry.join(best, hyde.getUUID(), Role.ADULT.id(), hyde.blockPosition(), now)) { kin.unsettle(); return false; }
        kin.registered(true);
        best.social(HydeSocial.SOLITARY_ADULT.id());
        Metrics.claimed++;
        return true;
    }

    public static void considerConceiving(HydeEntity female) {
        if (!(female.level() instanceof ServerLevel level) || female.owned() || female.young()) return;
        var kin = female.kin();
        if (kin.sex(female.getUUID()) != Sex.FEMALE || kin.mate() == null || !kin.resident() || kin.gestation() > 0) return;
        var registry = TerritoryRegistry.get(level);
        Territory t = registry.find(kin.territory());
        var habitat = HydeHabitat.of(level.dimension());
        long now = level.getGameTime();
        if (t == null || t.population() >= capacity(t.site(), habitat) || now < t.nextBirth()) return;
        if (!(level.getEntity(kin.mate()) instanceof HydeEntity mate) || !mate.isAlive() || mate.owned() || mate.young()
                || mate.distanceToSqr(female) > 24 * 24 || t.resident(mate.getUUID()) == null) return;
        if (female.getRandom().nextFloat() >= habitat.conceiveChance()) return;
        kin.gestation(Math.max(1, habitat.gestation()));
    }

    /** Live birth, at the mother's side. The cub is a full member from its first tick: parents, coat and home. */
    public static void birth(HydeEntity mother) {
        if (!(mother.level() instanceof ServerLevel level) || mother.owned()) return;
        var kin = mother.kin();
        var registry = TerritoryRegistry.get(level);
        Territory t = registry.find(kin.territory());
        var habitat = HydeHabitat.of(level.dimension());
        long now = level.getGameTime();
        if (t == null || t.population() >= capacity(t.site(), habitat)) return;
        HydeEntity cub = ModEntityTypes.HYDE.get().create(level);
        if (cub == null) return;
        cub.moveTo(mother.getX(), mother.getY(), mother.getZ(), mother.getYRot(), 0);
        if (!level.noCollision(cub)) return;
        cub.finalizeSpawn(level, level.getCurrentDifficultyAt(mother.blockPosition()), MobSpawnType.BREEDING, null);
        cub.setAge(0); // born today
        HydePhenotype father = kin.mate() != null && level.getEntity(kin.mate()) instanceof HydeEntity mate ? mate.phenotype() : null;
        cub.setPhenotype(habitat.cubPhenotype(mother.phenotype(), father, cub.getRandom()));
        cub.kin().sex(Sex.of(cub.getRandom()));
        cub.kin().parents(mother.getUUID(), kin.mate());
        cub.kin().settle(t.id(), Role.CUB, t.anchor(), t.radius(), t.site(), HydeSocial.FAMILY.id());
        t.social(HydeSocial.FAMILY.id());
        t.nextBirth(now + habitat.birthCooldown());
        kin.role(Role.MOTHER);
        registry.join(t, mother.getUUID(), Role.MOTHER.id(), mother.blockPosition(), now);
        level.addFreshEntity(cub);
        Metrics.births++;
    }

    // ---- registry upkeep from entity events

    @SubscribeEvent
    static void onJoin(EntityJoinLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof HydeEntity hyde)) return;
        link(level, hyde);
    }

    /** Reconciles the animal's own memory of home with the registry. Public for tests. */
    public static void link(ServerLevel level, HydeEntity hyde) {
        var registry = TerritoryRegistry.get(level);
        long now = level.getGameTime();
        var kin = hyde.kin();
        UUID id = hyde.getUUID();
        if (hyde.owned() || !kin.resident()) {
            if (registry.ofResident(id) != null) registry.leave(id, now);
            if (hyde.owned() && kin.resident()) kin.unsettle();
            return;
        }
        Territory t = registry.find(kin.territory());
        if (t == null) {
            if (kin.registered()) { kin.unsettle(); return; }
            t = registry.register(new Territory(kin.territory(), SPECIES, kin.anchor(), Math.max(8, kin.radius()), kin.site(),
                    kin.social(), now));
            if (!t.id().equals(kin.territory())) { kin.unsettle(); return; }
            Metrics.territoriesFound++;
        }
        if (t.resident(id) != null) {
            t.seen(id, hyde.blockPosition(), now, true);
            kin.registered(true);
            registry.changed();
            return;
        }
        if (!kin.registered() && registry.join(t, id, kin.role().id(), hyde.blockPosition(), now)) {
            kin.registered(true);
            Metrics.settled++;
            return;
        }
        // It was counted out while away: it no longer lives here.
        kin.unsettle();
    }

    @SubscribeEvent
    static void onLeave(EntityLeaveLevelEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof HydeEntity hyde)) return;
        Entity.RemovalReason reason = hyde.getRemovalReason();
        if (reason == null) return;
        var registry = TerritoryRegistry.get(level);
        long now = level.getGameTime();
        switch (reason) {
            case UNLOADED_TO_CHUNK, UNLOADED_WITH_PLAYER -> {
                Territory t = registry.ofResident(hyde.getUUID());
                if (t != null) {
                    t.seen(hyde.getUUID(), hyde.blockPosition(), now, false);
                    registry.changed();
                }
            }
            case KILLED, DISCARDED, CHANGED_DIMENSION -> {
                if (registry.leave(hyde.getUUID(), now) != null && reason == Entity.RemovalReason.KILLED) Metrics.deaths++;
            }
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    static void onDeath(LivingDeathEvent event) {
        if (event.isCanceled() || !(event.getEntity() instanceof HydeEntity hyde) || !(hyde.level() instanceof ServerLevel level)) return;
        if (TerritoryRegistry.get(level).leave(hyde.getUUID(), level.getGameTime()) != null) Metrics.deaths++;
        // A cub killed in front of its mother turns her on the killer.
        if (hyde.young() && hyde.kin().mother() != null && level.getEntity(hyde.kin().mother()) instanceof HydeEntity mother
                && event.getSource().getEntity() instanceof net.minecraft.world.entity.LivingEntity killer) mother.wildAlarm(killer);
    }

    /** Building in a den counts against it; enough of it and wild Hydes give the place up for good. */
    @SubscribeEvent
    static void onPlace(BlockEvent.EntityPlaceEvent event) {
        if (!(event.getLevel() instanceof ServerLevel level) || !(event.getEntity() instanceof ServerPlayer)) return;
        var registry = TerritoryRegistry.get(level);
        Territory t = registry.at(event.getPos(), SPECIES, 0);
        if (t == null || !t.hasDen() || t.anchor().distSqr(event.getPos()) > 7 * 7) return;
        t.disturb(1);
        if (t.disturbance() >= HydeHabitat.of(level.dimension()).disturbanceLimit() && t.state() != Territory.State.ABANDONED) {
            t.abandon(level.getGameTime());
            Metrics.abandoned++;
        }
        registry.changed();
    }

    @SubscribeEvent
    static void onStopped(ServerStoppedEvent event) {
        SCANNED.clear();
        LAST_CHECK.clear();
        LAST_ROLL.clear();
        LONELY.clear();
        DEBUG.clear();
    }

    @SubscribeEvent
    static void onLevelTick(LevelTickEvent.Post event) {
        if (!(event.getLevel() instanceof ServerLevel level)) return;
        long time = level.getGameTime();
        var players = level.players();
        if (players.isEmpty()) return;
        if (time % 20 == 0) {
            ServerPlayer player = players.get((int) ((time / 20) % players.size()));
            if (!player.isSpectator()) observe(level, player);
        }
        if (time % 10 == 0 && !DEBUG.isEmpty()) {
            for (ServerPlayer p : players) if (DEBUG.contains(p.getUUID())) HydeEcologyDebug.draw(level, p);
        }
    }

    // ---- looking around one player

    public static void observe(ServerLevel level, ServerPlayer player) {
        long start = System.nanoTime();
        discover(level, player.chunkPosition().x, player.chunkPosition().z, SCAN_CHUNKS);
        var registry = TerritoryRegistry.get(level);
        var habitat = HydeHabitat.of(level.dimension());
        for (Territory t : registry.near(player.blockPosition(), AUDIT_RANGE, t -> t.species().equals(SPECIES))) {
            audit(level, registry, t, habitat);
            recolonise(level, registry, t, habitat, false);
            bringMate(level, registry, t, habitat, false);
        }
        long spent = System.nanoTime() - start;
        Metrics.observeNanos += spent;
        Metrics.observes++;
        Metrics.worstNanos = Math.max(Metrics.worstNanos, spent);
    }

    /** New dens in loaded chunks become territories. Each chunk is looked at once per server run. */
    public static int discover(ServerLevel level, int centreX, int centreZ, int radius) {
        var seen = SCANNED.computeIfAbsent(level.dimension(), k -> new LongOpenHashSet());
        if (seen.size() > 250_000) seen.clear();
        int found = 0;
        for (int cx = centreX - radius; cx <= centreX + radius; cx++) for (int cz = centreZ - radius; cz <= centreZ + radius; cz++) {
            long key = net.minecraft.world.level.ChunkPos.asLong(cx, cz);
            if (seen.contains(key)) continue;
            LevelChunk chunk = level.getChunkSource().getChunkNow(cx, cz);
            if (chunk == null) continue;
            seen.add(key);
            Metrics.scannedChunks++;
            for (var entry : chunk.getAllStarts().entrySet()) {
                if (entry.getKey().type() != ModStructureTypes.HYDE_DEN.get() || !entry.getValue().isValid()) continue;
                for (var piece : entry.getValue().getPieces()) {
                    if (!(piece instanceof HydeDenPiece den)) continue;
                    // A den spans several chunks and is finished by the one holding its bed; if the start was saved
                    // before that, the flag never made it to disk. A generated bed chunk settles it; else look again later.
                    if (den.status() == HydeDenPiece.Status.PENDING) {
                        if (level.getChunkSource().getChunkNow(den.rest().getX() >> 4, den.rest().getZ() >> 4) != null) den.markBuilt();
                        else seen.remove(key);
                    }
                    if (den.status() == HydeDenPiece.Status.BUILT && ensureDen(level, den)) found++;
                }
            }
        }
        return found;
    }

    /** Registers a generated den; true if it was not known yet. */
    public static boolean ensureDen(ServerLevel level, HydeDenPiece den) {
        var registry = TerritoryRegistry.get(level);
        if (registry.atAnchor(den.rest()) != null) return false;
        var habitat = HydeHabitat.of(level.dimension());
        registry.register(new Territory(denTerritoryId(den.rest()), SPECIES, den.rest(), habitat.territoryRadius(),
                den.siteId(), HydeSocial.SOLITARY_ADULT.id(), level.getGameTime()));
        Metrics.territoriesFound++;
        return true;
    }

    /**
     * Residents whose last chunk is loaded but who are not in it are missing; after a few such audits they are counted out.
     * A resident nobody has seen for {@code residentTimeout} while its home is loaded has left. Unloaded is never missing.
     */
    public static void audit(ServerLevel level, TerritoryRegistry registry, Territory t, HydeHabitat habitat) {
        Metrics.audits++;
        long now = level.getGameTime();
        boolean homeLoaded = level.isPositionEntityTicking(t.anchor());
        for (var r : List.copyOf(t.residents())) {
            Entity e = level.getEntity(r.id);
            if (e instanceof HydeEntity h && h.isAlive()) {
                if (h.owned() || !t.id().equals(h.kin().territory())) registry.leave(r.id, now);
                else t.seen(r.id, h.blockPosition(), now, true);
                continue;
            }
            BlockPos last = BlockPos.of(r.lastPos);
            if (level.isPositionEntityTicking(last)) {
                if (++r.strikes >= MISSING_STRIKES) {
                    registry.leave(r.id, now);
                    Metrics.missing++;
                }
            } else if (homeLoaded && now - r.lastSeen > habitat.residentTimeout()) {
                registry.leave(r.id, now);
                Metrics.missing++;
            }
        }
        if (t.hasDen() && homeLoaded && t.state() != Territory.State.ABANDONED
                && now - LAST_CHECK.getOrDefault(t.id(), Long.MIN_VALUE / 2) >= INTEGRITY_EVERY) {
            LAST_CHECK.put(t.id(), now);
            if (t.obstruct(denProblem(level, t, habitat) != null) >= OBSTRUCTED_LIMIT) {
                t.abandon(now);
                Metrics.abandoned++;
            }
        }
        registry.changed();
    }

    /** Why a Hyde could not live in this den right now, or {@code null} if it can. */
    public static String denProblem(ServerLevel level, Territory t, HydeHabitat habitat) {
        BlockPos rest = t.anchor();
        var box = new AABB(rest.getX(), rest.getY(), rest.getZ(), rest.getX() + 1.35, rest.getY() + 1.55, rest.getZ() + 1.35)
                .move(.1, .01, .1);
        if (!level.noCollision(box)) return "blocked";
        if (!level.getFluidState(rest).isEmpty()) return "flooded";
        if (!level.getBlockState(rest.below()).isFaceSturdy(level, rest.below(), Direction.UP)) return "no_floor";
        if (level.getBrightness(LightLayer.BLOCK, rest) > habitat.maxBlockLight() + 2) return "lit";
        return null;
    }

    /**
     * An empty den is settled again only after its cooldown, out of sight but within the loaded area of a player, never with
     * anyone close, never next to a tamed Hyde, and only on a roll made at most once a minute. {@code force} skips the
     * clock and the roll (debug).
     */
    public static String recolonise(ServerLevel level, TerritoryRegistry registry, Territory t, HydeHabitat habitat, boolean force) {
        long now = level.getGameTime();
        if (!t.hasDen()) return "no_den";
        if (t.state() == Territory.State.ABANDONED) return "abandoned";
        if (t.state() != Territory.State.VACANT) return "occupied";
        if (!force && !t.readyForSettlers(now, habitat.recolonizeCooldown())) return "cooldown";
        String blocked = settlerBlocked(level, t, habitat, force);
        if (blocked != null) return blocked;
        HydeSocial social = habitat.rollSocial(level.random);
        Direction facing = Direction.Plane.HORIZONTAL.getRandomDirection(level.random);
        var group = spawnGroup(level, t.id(), t.anchor(), t.radius(), t.site(), facing, social, habitat, level.random, MobSpawnType.NATURAL);
        if (group.isEmpty()) return "no_room";
        t.social(social.id());
        registry.changed();
        Metrics.recolonised++;
        return "settled:" + social.id();
    }

    /**
     * What keeps newcomers from arriving at a den right now, or {@code null}: unloaded, a player too close or none near
     * enough, an unlivable or disturbed den, a tamed Hyde beside it, or (unless forced) the once-a-minute roll.
     */
    private static String settlerBlocked(ServerLevel level, Territory t, HydeHabitat habitat, boolean force) {
        long now = level.getGameTime();
        if (!level.isPositionEntityTicking(t.anchor())) return "unloaded";
        double nearest = Double.MAX_VALUE;
        for (ServerPlayer p : level.players()) if (!p.isSpectator()) nearest = Math.min(nearest, p.distanceToSqr(Vec3.atCenterOf(t.anchor())));
        if (!force && nearest < (double) habitat.settlerMinDistance() * habitat.settlerMinDistance()) return "player_close";
        if (!force && nearest > (double) habitat.settlerMaxDistance() * habitat.settlerMaxDistance()) return "no_player";
        String problem = denProblem(level, t, habitat);
        if (problem != null) return problem;
        if (t.disturbance() >= habitat.disturbanceLimit()) return "disturbed";
        if (!level.getEntitiesOfClass(HydeEntity.class, new AABB(t.anchor()).inflate(habitat.tamedClearance()), HydeEntity::owned).isEmpty())
            return "tamed_nearby";
        if (!force) {
            long last = LAST_ROLL.getOrDefault(t.id(), Long.MIN_VALUE / 2);
            if (now - last < 1200) return "waiting";
            LAST_ROLL.put(t.id(), now);
            if (level.random.nextFloat() >= habitat.recolonizeChance()) return "chance";
        }
        return null;
    }

    // ---- debug toggles

    public static boolean toggleDebug(ServerPlayer player) {
        if (!DEBUG.remove(player.getUUID())) { DEBUG.add(player.getUUID()); return true; }
        return false;
    }

    public static Component describe(Territory t, long now) {
        return Component.literal(String.format(java.util.Locale.ROOT, "%s %s [%s] %s r=%d pop=%d vacant=%ds dist=%d obstr=%d",
                t.site(), t.social(), t.state(), t.anchor().toShortString(), t.radius(), t.population(),
                t.state() == Territory.State.OCCUPIED ? 0 : (now - t.vacantSince()) / 20, t.disturbance(), t.obstructed()));
    }

    static DustParticleOptions colour(Territory t) {
        return switch (t.state()) {
            case OCCUPIED -> new DustParticleOptions(new org.joml.Vector3f(.2F, .9F, .3F), 1.2F);
            case VACANT -> new DustParticleOptions(new org.joml.Vector3f(1F, .85F, .1F), 1.2F);
            case ABANDONED -> new DustParticleOptions(new org.joml.Vector3f(.9F, .1F, .1F), 1.2F);
        };
    }
}
