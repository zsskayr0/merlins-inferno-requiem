package dev.zsskayr.merlins_inferno.entity.hyde.ecology;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import com.mojang.brigadier.arguments.StringArgumentType;
import com.mojang.brigadier.context.CommandContext;
import com.mojang.brigadier.exceptions.CommandSyntaxException;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.ecology.Territory;
import dev.zsskayr.merlins_inferno.ecology.TerritoryRegistry;
import dev.zsskayr.merlins_inferno.entity.HydeEntity;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.worldgen.structure.HydeDenPiece;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.SharedSuggestionProvider;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.TagKey;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.RegisterCommandsEvent;

/** {@code /hyde ecology ...}: operator tools for balancing and for chasing population bugs. Never needed to play. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class HydeEcologyCommands {
    public static final TagKey<Structure> DENS = TagKey.create(Registries.STRUCTURE,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_dens"));

    private HydeEcologyCommands() {}

    @SubscribeEvent
    static void register(RegisterCommandsEvent event) {
        var socials = Arrays.stream(HydeSocial.values()).filter(s -> s != HydeSocial.FAMILY).map(HydeSocial::id).toList();
        event.getDispatcher().register(Commands.literal("hyde").requires(s -> s.hasPermission(2))
                .then(Commands.literal("ecology")
                        .then(Commands.literal("nearest").executes(HydeEcologyCommands::nearest))
                        .then(Commands.literal("info").executes(HydeEcologyCommands::info))
                        .then(Commands.literal("density").executes(c -> density(c, 128))
                                .then(Commands.argument("radius", IntegerArgumentType.integer(8, 512)).executes(c -> density(c, IntegerArgumentType.getInteger(c, "radius")))))
                        .then(Commands.literal("spawncheck").executes(HydeEcologyCommands::spawnCheck))
                        .then(Commands.literal("den").then(Commands.argument("kind", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(dens(c.getSource().getLevel())
                                        .map(dev.zsskayr.merlins_inferno.worldgen.structure.HydeDenStructure::queries).orElse(List.of()), b))
                                .executes(c -> den(c, null))
                                .then(Commands.argument("social", StringArgumentType.word())
                                        .suggests((c, b) -> SharedSuggestionProvider.suggest(append(socials, "vacant"), b))
                                        .executes(c -> den(c, StringArgumentType.getString(c, "social"))))))
                        .then(Commands.literal("group").then(Commands.argument("social", StringArgumentType.word())
                                .suggests((c, b) -> SharedSuggestionProvider.suggest(socials, b)).executes(HydeEcologyCommands::group)))
                        .then(Commands.literal("family").executes(HydeEcologyCommands::family))
                        .then(Commands.literal("vacate").executes(c -> vacate(c, false))
                                .then(Commands.literal("purge").executes(c -> vacate(c, true))))
                        .then(Commands.literal("recolonize").executes(HydeEcologyCommands::recolonize))
                        .then(Commands.literal("audit").executes(HydeEcologyCommands::audit))
                        .then(Commands.literal("metrics").executes(c -> metrics(c, false))
                                .then(Commands.literal("reset").executes(c -> metrics(c, true))))
                        .then(Commands.literal("debug").executes(HydeEcologyCommands::debug))));
    }

    private static java.util.List<String> append(java.util.List<String> list, String extra) {
        var copy = new java.util.ArrayList<>(list);
        copy.add(extra);
        return copy;
    }

    private static void say(CommandContext<CommandSourceStack> c, String text) {
        c.getSource().sendSuccess(() -> Component.literal(text), false);
    }

    private static Territory closest(ServerLevel level, BlockPos pos, int range) {
        return TerritoryRegistry.get(level).near(pos, range, t -> t.species().equals(HydeEcology.SPECIES)).stream()
                .min(Comparator.comparingDouble(t -> t.anchor().distSqr(pos))).orElse(null);
    }

    private static int nearest(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getLevel();
        BlockPos pos = BlockPos.containing(c.getSource().getPosition());
        Territory t = closest(level, pos, 1024);
        if (t != null) say(c, "Nearest known territory: " + t.anchor().toShortString() + " (" + (int) Math.sqrt(t.anchor().distSqr(pos))
                + " blocks) " + HydeEcology.describe(t, level.getGameTime()).getString());
        BlockPos den = level.findNearestMapStructure(DENS, pos, 64, false);
        if (den != null) {
            String state = "not generated yet";
            var chunk = level.getChunkSource().getChunkNow(den.getX() >> 4, den.getZ() >> 4);
            if (chunk != null) for (var start : chunk.getAllStarts().entrySet()) {
                if (start.getKey().type() != dev.zsskayr.merlins_inferno.registry.ModStructureTypes.HYDE_DEN.get()) continue;
                for (var piece : start.getValue().getPieces()) {
                    if (piece instanceof dev.zsskayr.merlins_inferno.worldgen.structure.HydeDenPiece p) {
                        state = p.siteId() + " " + p.status().name().toLowerCase(Locale.ROOT)
                                + (p.status() == dev.zsskayr.merlins_inferno.worldgen.structure.HydeDenPiece.Status.FAILED ? " (" + p.reason() + ")"
                                : " rest " + p.rest().toShortString());
                    }
                }
            }
            say(c, "Nearest den structure: " + den.toShortString() + " (" + (int) Math.sqrt(den.distSqr(pos)) + " blocks), " + state);
        }
        if (t == null && den == null) c.getSource().sendFailure(Component.literal("No Hyde den known or locatable here."));
        return t != null || den != null ? 1 : 0;
    }

    private static int info(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getLevel();
        BlockPos pos = BlockPos.containing(c.getSource().getPosition());
        Territory t = closest(level, pos, 64);
        if (t == null) { c.getSource().sendFailure(Component.literal("No territory within 64 blocks.")); return 0; }
        long now = level.getGameTime();
        say(c, "Territory " + t.id() + "\n " + HydeEcology.describe(t, now).getString()
                + "\n den problem: " + String.valueOf(HydeEcology.denProblem(level, t, HydeHabitat.of(level.dimension())))
                + "\n recolonisation: " + (t.state() == Territory.State.VACANT ? HydeEcology.recolonise(level, TerritoryRegistry.get(level), t,
                HydeHabitat.of(level.dimension()), false) : "n/a")
                + "\n mate: " + (t.state() == Territory.State.OCCUPIED ? HydeEcology.bringMate(level, TerritoryRegistry.get(level), t,
                HydeHabitat.of(level.dimension()), false) : "n/a"));
        for (var r : t.residents()) {
            var e = level.getEntity(r.id);
            String state = e instanceof HydeEntity h ? (h.isAlive() ? "loaded " + h.ecologyStatus() : "dead") : "unloaded";
            say(c, String.format(Locale.ROOT, " - %s %s %s last %s seen %ds ago strikes %d", r.id.toString().substring(0, 8), r.role,
                    state, BlockPos.of(r.lastPos).toShortString(), (now - r.lastSeen) / 20, r.strikes));
        }
        return 1;
    }

    private static int density(CommandContext<CommandSourceStack> c, int radius) {
        ServerLevel level = c.getSource().getLevel();
        BlockPos pos = BlockPos.containing(c.getSource().getPosition());
        var hydes = level.getEntitiesOfClass(HydeEntity.class, new AABB(pos).inflate(radius, 128, radius), HydeEntity::isAlive);
        long wild = hydes.stream().filter(h -> !h.owned()).count();
        long residents = hydes.stream().filter(h -> !h.owned() && h.kin().resident()).count();
        long young = hydes.stream().filter(h -> !h.owned() && h.young()).count();
        var territories = TerritoryRegistry.get(level).near(pos, radius, t -> t.species().equals(HydeEcology.SPECIES));
        long occupied = territories.stream().filter(t -> t.state() == Territory.State.OCCUPIED).count();
        long vacant = territories.stream().filter(t -> t.state() == Territory.State.VACANT).count();
        say(c, String.format(Locale.ROOT, "Within %d: loaded Hydes %d (wild %d, residents %d, wanderers %d, young %d, tamed %d). "
                        + "Territories %d (occupied %d, vacant %d, abandoned %d). Registry total %d.", radius, hydes.size(), wild,
                residents, wild - residents, young, hydes.size() - wild, territories.size(), occupied, vacant,
                territories.size() - occupied - vacant, TerritoryRegistry.get(level).size()));
        return hydes.size();
    }

    private static int spawnCheck(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getLevel();
        BlockPos pos = BlockPos.containing(c.getSource().getPosition());
        var verdict = HydeSpawnRules.check(ModEntityTypes.HYDE.get(), level, MobSpawnType.NATURAL, pos, level.random, false);
        say(c, "Natural spawn here: " + verdict.id() + " (chance roll not applied)");
        StringBuilder tally = new StringBuilder("Since start, natural attempts by outcome:");
        HydeSpawnRules.tally().forEach((v, n) -> tally.append(' ').append(v.id()).append('=').append(n));
        say(c, tally.toString());
        return verdict == HydeSpawnRules.Verdict.OK ? 1 : 0;
    }

    private static int den(CommandContext<CommandSourceStack> c, String socialId) throws CommandSyntaxException {
        var player = c.getSource().getPlayerOrException();
        ServerLevel level = c.getSource().getLevel();
        String query = StringArgumentType.getString(c, "kind");
        var dens = dens(level).orElse(null);
        if (dens == null) {
            c.getSource().sendFailure(Component.literal("The hyde_den structure is missing."));
            return 0;
        }
        var template = dens.find(query, level.random).orElse(null);
        if (template == null) { c.getSource().sendFailure(Component.literal("No den template matches " + query + ".")); return 0; }
        // In front of the player, mouth turned towards them.
        var facing = player.getDirection().getOpposite();
        BlockPos centre = player.blockPosition().relative(player.getDirection(), template.reach() + 3);
        var site = HydeDenSites.place(template, centre.getX(), centre.getZ(), player.getBlockY() - 1, facing);
        var piece = new HydeDenPiece(level.getStructureManager(), site, level.random.nextLong()).withoutSettlers();
        BoundingBox box = piece.getBoundingBox().inflatedBy(16);
        piece.postProcess(level, level.structureManager(), level.getChunkSource().getGenerator(), level.random, box,
                new ChunkPos(site.rest()), site.rest());
        BlockPos rest = site.rest();
        piece.markBuilt();
        HydeEcology.ensureDen(level, piece);
        var registry = TerritoryRegistry.get(level);
        Territory t = registry.atAnchor(rest);
        var habitat = HydeHabitat.of(level.dimension());
        String settled = "vacant";
        if (t != null && !"vacant".equals(socialId)) {
            var social = socialId == null ? habitat.rollSocial(level.random) : HydeSocial.of(socialId);
            HydeEcology.spawnGroup(level, t.id(), t.anchor(), t.radius(), t.site(), facing, social, habitat, level.random, MobSpawnType.COMMAND);
            t.social(social.id());
            settled = social.id();
        }
        say(c, "Built " + template.name() + " (" + template.siteId() + "), rest " + rest.toShortString() + ", " + settled);
        return 1;
    }

    private static java.util.Optional<dev.zsskayr.merlins_inferno.worldgen.structure.HydeDenStructure> dens(ServerLevel level) {
        var structure = level.registryAccess().registryOrThrow(Registries.STRUCTURE)
                .get(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_den"));
        return structure instanceof dev.zsskayr.merlins_inferno.worldgen.structure.HydeDenStructure d ? java.util.Optional.of(d) : java.util.Optional.empty();
    }

    private static int group(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        var player = c.getSource().getPlayerOrException();
        ServerLevel level = c.getSource().getLevel();
        var social = HydeSocial.of(StringArgumentType.getString(c, "social"));
        var habitat = HydeHabitat.of(level.dimension());
        BlockPos anchor = player.blockPosition().relative(player.getDirection(), 4);
        UUID id = UUID.randomUUID();
        TerritoryRegistry.get(level).register(new Territory(id, HydeEcology.SPECIES, anchor, habitat.rangeRadius(), "range", social.id(),
                level.getGameTime()));
        var group = HydeEcology.spawnGroup(level, id, anchor, habitat.rangeRadius(), "range", player.getDirection().getOpposite(),
                social, habitat, level.random, MobSpawnType.COMMAND);
        say(c, "Spawned " + group.size() + " as " + social.id() + " around " + anchor.toShortString());
        return group.size();
    }

    private static int family(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getLevel();
        var at = c.getSource().getPosition();
        var hyde = level.getEntitiesOfClass(HydeEntity.class, new AABB(at, at).inflate(16), HydeEntity::isAlive).stream()
                .min(Comparator.comparingDouble(h -> h.distanceToSqr(at))).orElse(null);
        if (hyde == null) { c.getSource().sendFailure(Component.literal("No Hyde within 16 blocks.")); return 0; }
        var kin = hyde.kin();
        say(c, "Hyde " + hyde.getUUID() + " " + kin.sex(hyde.getUUID()) + " " + hyde.phenotype().id() + (hyde.young() ? " young" : " adult")
                + (hyde.owned() ? " tamed" : "") + "\n role " + kin.role().id() + " territory " + kin.territory()
                + "\n mother " + relative(level, kin.mother()) + "\n father " + relative(level, kin.father())
                + "\n mate " + relative(level, kin.mate()) + "\n " + hyde.ecologyStatus());
        level.getEntitiesOfClass(HydeEntity.class, hyde.getBoundingBox().inflate(64), h -> hyde.getUUID().equals(h.kin().mother())
                || hyde.getUUID().equals(h.kin().father())).forEach(child -> say(c, " child " + child.getUUID().toString().substring(0, 8)
                + " " + child.phenotype().id() + (child.young() ? " young" : " grown") + (child.owned() ? " tamed" : "")));
        return 1;
    }

    private static String relative(ServerLevel level, UUID id) {
        if (id == null) return "-";
        var e = level.getEntity(id);
        return id.toString().substring(0, 8) + (e instanceof HydeEntity h ? " (" + h.phenotype().id() + ", loaded at "
                + h.blockPosition().toShortString() + ")" : " (not loaded)");
    }

    private static int vacate(CommandContext<CommandSourceStack> c, boolean purge) {
        ServerLevel level = c.getSource().getLevel();
        Territory t = closest(level, BlockPos.containing(c.getSource().getPosition()), 64);
        if (t == null) { c.getSource().sendFailure(Component.literal("No territory within 64 blocks.")); return 0; }
        var registry = TerritoryRegistry.get(level);
        int n = 0;
        for (var r : java.util.List.copyOf(t.residents())) {
            if (level.getEntity(r.id) instanceof HydeEntity h) {
                if (purge) h.discard(); else h.kin().unsettle();
            }
            registry.leave(r.id, level.getGameTime());
            n++;
        }
        say(c, (purge ? "Removed " : "Released ") + n + " residents; territory is now " + t.state() + " since tick " + t.vacantSince());
        return n;
    }

    private static int recolonize(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getLevel();
        Territory t = closest(level, BlockPos.containing(c.getSource().getPosition()), 64);
        if (t == null) { c.getSource().sendFailure(Component.literal("No territory within 64 blocks.")); return 0; }
        var habitat = HydeHabitat.of(level.dimension());
        if (t.state() == Territory.State.OCCUPIED) {
            String mate = HydeEcology.bringMate(level, TerritoryRegistry.get(level), t, habitat, true);
            say(c, "Occupied den; bringing a mate: " + mate);
            return mate.equals("paired") ? 1 : 0;
        }
        String normal = HydeEcology.recolonise(level, TerritoryRegistry.get(level), t, habitat, false);
        if (normal.startsWith("settled")) { say(c, "Recolonised by the normal rules: " + normal); return 1; }
        if (t.state() == Territory.State.ABANDONED) TerritoryRegistry.get(level).vacate(t, level.getGameTime());
        String forced = HydeEcology.recolonise(level, TerritoryRegistry.get(level), t, habitat, true);
        say(c, "Normal rules said: " + normal + ". Forced: " + forced);
        return forced.startsWith("settled") ? 1 : 0;
    }

    private static int audit(CommandContext<CommandSourceStack> c) {
        ServerLevel level = c.getSource().getLevel();
        var registry = TerritoryRegistry.get(level);
        var habitat = HydeHabitat.of(level.dimension());
        int audited = 0, orphans = 0, mismatched = 0, emptyOccupied = 0;
        for (Territory t : toList(registry.all())) {
            if (!t.species().equals(HydeEcology.SPECIES)) continue;
            if (t.state() == Territory.State.OCCUPIED && t.population() == 0) emptyOccupied++;
            if (level.isPositionEntityTicking(t.anchor())) { HydeEcology.audit(level, registry, t, habitat); audited++; }
        }
        for (var h : level.getEntities(ModEntityTypes.HYDE.get(), h -> h.isAlive())) {
            var kin = h.kin();
            Territory listed = registry.ofResident(h.getUUID());
            if (kin.resident() && listed == null && kin.registered()) orphans++;
            if (listed != null && (h.owned() || !listed.id().equals(kin.territory()))) mismatched++;
        }
        say(c, String.format(Locale.ROOT, "Audited %d loaded territories of %d. Orphaned residents %d, mismatched %d, occupied-but-empty %d.",
                audited, registry.size(), orphans, mismatched, emptyOccupied));
        return orphans + mismatched + emptyOccupied;
    }

    private static java.util.List<Territory> toList(Iterable<Territory> all) {
        var list = new java.util.ArrayList<Territory>();
        all.forEach(list::add);
        return list;
    }

    private static int metrics(CommandContext<CommandSourceStack> c, boolean reset) {
        if (reset) { HydeEcology.Metrics.reset(); HydeSpawnRules.resetTally(); say(c, "Ecology metrics reset."); return 1; }
        long observes = Math.max(1, HydeEcology.Metrics.observes);
        say(c, String.format(Locale.ROOT, "observe: %d runs, mean %.3f ms, worst %.3f ms; chunks scanned %d; audits %d; territories found %d",
                HydeEcology.Metrics.observes, HydeEcology.Metrics.observeNanos / 1e6 / observes, HydeEcology.Metrics.worstNanos / 1e6,
                HydeEcology.Metrics.scannedChunks, HydeEcology.Metrics.audits, HydeEcology.Metrics.territoriesFound));
        say(c, String.format(Locale.ROOT, "settled %d, recolonised %d, claimed %d, paired %d, births %d, dispersals %d, tamed %d, deaths %d, missing %d, abandoned %d",
                HydeEcology.Metrics.settled, HydeEcology.Metrics.recolonised, HydeEcology.Metrics.claimed, HydeEcology.Metrics.paired, HydeEcology.Metrics.births,
                HydeEcology.Metrics.dispersals, HydeEcology.Metrics.tamed, HydeEcology.Metrics.deaths, HydeEcology.Metrics.missing,
                HydeEcology.Metrics.abandoned));
        StringBuilder tally = new StringBuilder("natural spawn outcomes:");
        HydeSpawnRules.tally().forEach((v, n) -> tally.append(' ').append(v.id()).append('=').append(n));
        say(c, tally.toString());
        return 1;
    }

    private static int debug(CommandContext<CommandSourceStack> c) throws CommandSyntaxException {
        boolean on = HydeEcology.toggleDebug(c.getSource().getPlayerOrException());
        say(c, "Hyde ecology overlay " + (on ? "on" : "off"));
        return on ? 1 : 0;
    }
}
