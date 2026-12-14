package dev.zsskayr.merlins_inferno.worldgen.dungeon;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonProfile.Layout;
import dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonTemplates.Connector;
import dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonTemplates.Marker;
import dev.zsskayr.merlins_inferno.worldgen.dungeon.DungeonTemplates.Shape;
import net.minecraft.Util;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.BoundingBox;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplateManager;

/**
 * Plans a dungeon as a graph of templates joined by their connectors, before a single block is placed.
 * <ol>
 * <li>A stair runs down from the entrance (a mausoleum floor) to the antechamber.</li>
 * <li>The main path: rooms drawn from the profile's pool (required kinds first come first served, no kind twice in a row),
 * each reached by a chain of corridor templates, ending in the final room. Placement backtracks on collision; when a room
 * cannot be reached from the head of the path, the path forks from an earlier room.</li>
 * <li>Branches grow off free connectors; one secret room may hide behind a false wall.</li>
 * <li>Loops join rooms far apart on the graph by straight, L, Z or U corridors.</li>
 * <li>Every connector left open is sealed (masonry or a cave-in).</li>
 * <li>Encounter and loot slots are switched on against the profile's budgets.</li>
 * </ol>
 * Everything is a pure function of the seed: a failed plan is retried with derived seeds ({@code replans}).
 */
public final class DungeonPlanner {
    // ------------------------------------------------------------------ graph
    public static final class Conn {
        final Node node;
        final BlockPos pos;
        final Direction facing;
        final String tag;
        boolean used;
        boolean secret;

        Conn(Node node, BlockPos pos, Direction facing, String tag) {
            this.node = node;
            this.pos = pos;
            this.facing = facing;
            this.tag = tag;
        }
    }

    public static final class Node {
        public final int id;
        public final Shape shape;
        public final Rotation rotation;
        public final BlockPos origin;
        public final BoundingBox box;
        public final List<Conn> conns = new ArrayList<>();
        public String role;

        Node(int id, Shape shape, Rotation rotation, BlockPos origin, String role) {
            this.id = id;
            this.shape = shape;
            this.rotation = rotation;
            this.origin = origin;
            this.role = role;
            this.box = shape.box(origin, rotation);
            for (Connector c : shape.connectors()) {
                conns.add(new Conn(this, shape.world(c.pos(), origin, rotation), rotation.rotate(c.facing()), c.tag()));
            }
        }

        public boolean isRoom() {
            return !shape.kind().equals("corridor") && !shape.kind().equals("entrance");
        }

        public List<BlockPos> connectorPositions() {
            return conns.stream().map(c -> c.pos).toList();
        }
    }

    record Edge(Node parent, Node child, Conn parentConn) {
    }

    /** A doorway left open, sealed after planning: {@code type} is masonry, cave_in or secret (a false wall). */
    public record Seal(BlockPos pos, Direction facing, String type) {
    }

    /** What happens at a content slot: {@code spawner:<table>}, {@code loot:<table id>}, {@code empty}, {@code light}, {@code guardian}. */
    public record Action(BlockPos pos, String action) {
    }

    public record Plan(List<Node> nodes, List<int[]> edges, List<Seal> seals, Map<Integer, List<Action>> actions, Node finalRoom,
                       BlockPos guardian, BlockPos entrance, int attempts, int loops) {
        public long rooms() {
            return nodes.stream().filter(Node::isRoom).count();
        }
    }

    // ------------------------------------------------------------------ state
    private final DungeonProfile profile;
    private final Layout layout;
    private final ShapeSource templates;
    private final RandomSource random;
    private final List<Node> nodes = new ArrayList<>();
    private final List<Edge> edges = new ArrayList<>();
    private final Map<String, Integer> counts = new HashMap<>();
    private final List<Node> main = new ArrayList<>();
    private final Map<Integer, Shape> straights = new HashMap<>();
    private int nextId;
    private int cx, cz, ymin, ymax;
    private int loops;

    /** Where template shapes come from: the server's template manager in game, plain files in tests. */
    @FunctionalInterface
    public interface ShapeSource {
        Shape get(ResourceLocation id, String kind);

        static ShapeSource of(StructureTemplateManager manager) {
            return (id, kind) -> DungeonTemplates.of(manager, id, kind);
        }
    }

    private DungeonPlanner(DungeonProfile profile, ShapeSource templates, long seed) {
        this.profile = profile;
        this.layout = profile.layout();
        this.templates = templates;
        this.random = RandomSource.create(seed);
    }

    /**
     * Plans a dungeon whose stair opens at {@code entrance} (the block above the mausoleum floor) and runs toward {@code facing}.
     * Returns null when no plan with the final room fits.
     */
    public static Plan plan(DungeonProfile profile, ShapeSource templates, BlockPos entrance, Direction facing, long seed,
                            int minBuildHeight) {
        Layout layout = profile.layout();
        Plan best = null;
        for (int attempt = 0; attempt < Math.max(1, layout.bounds().replans()); attempt++) {
            DungeonPlanner planner = new DungeonPlanner(profile, templates, seed * 31 + attempt);
            Plan plan = planner.run(entrance, facing, minBuildHeight, attempt + 1);
            if (plan != null && plan.finalRoom() != null && plan.rooms() >= layout.totalRooms().min()) {
                return plan;
            }
            if (plan != null && plan.finalRoom() != null && best == null) {
                best = plan;
            }
        }
        return best;
    }

    // ------------------------------------------------------------------ primitives
    private boolean fits(Node node) {
        BoundingBox b = node.box;
        if (b.minY() < ymin || b.maxY() > ymax) {
            return false;
        }
        int r = layout.bounds().radius();
        if (Math.abs(b.minX() - cx) > r || Math.abs(b.maxX() - cx) > r || Math.abs(b.minZ() - cz) > r || Math.abs(b.maxZ() - cz) > r) {
            return false;
        }
        for (Node n : nodes) {
            if (n.box.intersects(b)) {
                return false;
            }
        }
        return true;
    }

    private record Attach(Node node, Conn conn) {
    }

    private Attach tryAttach(Conn conn, Shape shape, String role, String wantTag) {
        List<int[]> options = new ArrayList<>();
        for (int rot = 0; rot < 4; rot++) {
            Rotation rotation = Rotation.values()[rot];
            for (int i = 0; i < shape.connectors().size(); i++) {
                Connector c = shape.connectors().get(i);
                if (!c.tag().equals(wantTag) || rotation.rotate(c.facing()) != conn.facing.getOpposite()) {
                    continue;
                }
                options.add(new int[]{rot, i});
            }
        }
        Util.shuffle(options, random);
        BlockPos target = conn.pos.relative(conn.facing);
        for (int[] o : options) {
            Rotation rotation = Rotation.values()[o[0]];
            Connector c = shape.connectors().get(o[1]);
            BlockPos origin = target.subtract(shape.world(c.pos(), BlockPos.ZERO, rotation));
            Node node = new Node(nextId + 1, shape, rotation, origin, role);
            if (fits(node)) {
                node.conns.get(o[1]).used = true;
                return new Attach(node, node.conns.get(o[1]));
            }
        }
        return null;
    }

    private void commit(Attach attach, Conn parent) {
        nextId = Math.max(nextId, attach.node.id);
        nodes.add(attach.node);
        parent.used = true;
        edges.add(new Edge(parent.node, attach.node, parent));
        counts.merge(attach.node.shape.kind(), 1, Integer::sum);
    }

    private void rollback(int n) {
        for (int i = 0; i < n; i++) {
            Node node = nodes.remove(nodes.size() - 1);
            counts.merge(node.shape.kind(), -1, Integer::sum);
            Edge e = edges.remove(edges.size() - 1);
            e.parentConn.used = false;
        }
    }

    private <T> T weighted(Map<T, Float> pool, Set<T> avoid, boolean capped) {
        return weighted(pool, avoid, capped, counts);
    }

    private <T> T weighted(Map<T, Float> pool, Set<T> avoid, boolean capped, Map<String, Integer> counts) {
        List<Map.Entry<T, Float>> items = new ArrayList<>();
        float total = 0;
        for (Map.Entry<T, Float> e : pool.entrySet()) {
            if (e.getValue() <= 0 || avoid.contains(e.getKey())) {
                continue;
            }
            if (capped && e.getKey() instanceof String k && counts.getOrDefault(k, 0) >= layout.maxCount().getOrDefault(k, 99)) {
                continue;
            }
            if (capped && e.getKey() instanceof String k && !profile.templates().rooms().containsKey(k)) {
                continue;
            }
            items.add(e);
            total += e.getValue();
        }
        if (items.isEmpty()) {
            return null;
        }
        items.sort(Comparator.comparing(e -> e.getKey().toString()));   // map order must not decide anything
        float r = random.nextFloat() * total;
        for (Map.Entry<T, Float> e : items) {
            r -= e.getValue();
            if (r <= 0) {
                return e.getKey();
            }
        }
        return items.get(items.size() - 1).getKey();
    }

    private Shape room(ResourceLocation id, String kind) {
        return templates.get(id, kind);
    }

    private Conn corridorChain(Conn start, String role, int n, int[] placed) {
        Conn cur = start;
        for (int k = 0; k < n; k++) {
            boolean ok = false;
            for (int attempt = 0; attempt < 8 && !ok; attempt++) {
                ResourceLocation id = weighted(profile.templates().corridors(), Set.of(), false);
                if (id == null) {
                    return null;
                }
                Attach a = tryAttach(cur, room(id, "corridor"), role, "door");
                if (a != null) {
                    commit(a, cur);
                    placed[0]++;
                    List<Conn> free = new ArrayList<>(a.node.conns.stream().filter(c -> !c.used).toList());
                    if (free.isEmpty()) {
                        return null;
                    }
                    cur = free.get(random.nextInt(free.size()));
                    ok = true;
                }
            }
            if (!ok) {
                return null;
            }
        }
        return cur;
    }

    private Node placeRoom(Conn conn, String kind, String role, String wantTag) {
        List<ResourceLocation> variants = new ArrayList<>(profile.templates().rooms().getOrDefault(kind, List.of()));
        Util.shuffle(variants, random);
        for (ResourceLocation id : variants) {
            Attach a = tryAttach(conn, room(id, kind), role, wantTag);
            if (a != null) {
                commit(a, conn);
                return a.node;
            }
        }
        return null;
    }

    private double away(Conn c) {
        Direction d = c.facing;
        double now = Math.hypot(c.pos.getX() - cx, c.pos.getZ() - cz);
        double ahead = Math.hypot(c.pos.getX() + d.getStepX() * 4 - cx, c.pos.getZ() + d.getStepZ() * 4 - cz);
        return ahead - now;
    }

    private Node extend(Node from, String kind, String role, DungeonProfile.Range chain, int tries) {
        for (int attempt = 0; attempt < tries; attempt++) {
            List<Conn> free = new ArrayList<>(from.conns.stream().filter(c -> !c.used).toList());
            if (free.isEmpty()) {
                return null;
            }
            Map<Conn, Double> score = new HashMap<>();
            for (Conn c : free) {
                score.put(c, -away(c) + random.nextDouble() * 6);
            }
            free.sort(Comparator.comparingDouble(score::get));
            Conn conn = attempt < 4 ? free.get(0) : free.get(random.nextInt(free.size()));
            int[] placed = {0};
            Conn end = corridorChain(conn, role, chain.sample(random), placed);
            if (end == null) {
                rollback(placed[0]);
                continue;
            }
            Node room = placeRoom(end, kind, role, "door");
            if (room != null) {
                return room;
            }
            rollback(placed[0]);
        }
        return null;
    }

    // ------------------------------------------------------------------ the graph
    private Plan run(BlockPos entrance, Direction facing, int minBuildHeight, int attempt) {
        cx = entrance.getX();
        cz = entrance.getZ();
        int surface = entrance.getY() - 1;
        ymax = surface - 2;
        ymin = Math.max(surface - layout.bounds().maxDepth(), minBuildHeight + 4);
        int depth = layout.entryDepth().sample(random);
        Shape stair = DungeonTemplates.stair(depth);
        Rotation rotation = switch (facing) {
            case WEST -> Rotation.CLOCKWISE_90;
            case NORTH -> Rotation.CLOCKWISE_180;
            case EAST -> Rotation.COUNTERCLOCKWISE_90;
            default -> Rotation.NONE;
        };
        BlockPos head = new BlockPos(2, depth + 2, 0);
        BlockPos origin = entrance.subtract(stair.world(head, BlockPos.ZERO, rotation));
        Node ent = new Node(++nextId, stair, rotation, origin, "main");
        if (ent.box.minY() < ymin) {
            return null;
        }
        nodes.add(ent);
        main.add(ent);
        Node ante = placeRoom(ent.conns.get(0), "antechamber", "main", "door");
        if (ante == null) {
            return null;
        }
        main.add(ante);
        // main path
        Node cur = ante;
        for (String kind : mainSequence()) {
            Node next = extend(cur, kind, "main", layout.corridorChain(), 12);
            if (next == null) {
                List<Node> back = new ArrayList<>(main.subList(1, Math.max(2, main.size() - 1)));
                java.util.Collections.reverse(back);
                for (Node b : back) {
                    next = extend(b, kind, "main", layout.corridorChain(), kind.equals(layout.finalRoom()) ? 20 : 8);
                    if (next != null) {
                        break;
                    }
                }
            }
            if (next == null) {
                continue;
            }
            main.add(next);
            cur = next;
            if (loops < layout.loops() && main.size() >= 4 && !kind.equals(layout.finalRoom())) {
                tryLoop(next, main.subList(1, main.size() - 2));
            }
        }
        Node fin = null;
        for (Node n : main) {
            if (n.shape.kind().equals(layout.finalRoom())) {
                fin = n;
            }
        }
        if (fin == null) {
            return null;
        }
        // branches
        int want = layout.branches().sample(random);
        int got = 0;
        for (int tries = 0; got < want && tries < want * 5; tries++) {
            if (roomCount() >= layout.totalRooms().max() - 1) {
                break;
            }
            final Node finalRoom = fin;
            List<Node> hosts = nodes.stream().filter(n -> n != finalRoom && !n.shape.kind().equals("entrance") && n.conns.stream().anyMatch(c -> !c.used)).toList();
            if (hosts.isEmpty()) {
                break;
            }
            Node host = hosts.get(random.nextInt(hosts.size()));
            String kind = weighted(layout.branchPool(), Set.of(), true);
            if (kind == null) {
                break;
            }
            Node room = extend(host, kind, "branch", layout.branchChain(), 4);
            if (room != null) {
                got++;
                if (random.nextFloat() < layout.branchDeeper() && roomCount() < layout.totalRooms().max() - 1) {
                    String k2 = weighted(layout.branchPool(), Set.of(), true);
                    if (k2 != null) {
                        extend(room, k2, "branch", new DungeonProfile.Range(1, 1), 4);
                    }
                }
            }
        }
        // the secret room behind a false wall
        if (layout.secretRoom().isPresent() && random.nextFloat() < layout.secretChance() && roomCount() < layout.totalRooms().max()) {
            String kind = layout.secretRoom().get();
            List<Node> hosts = new ArrayList<>(nodes.stream().filter(n -> n.isRoom() && !n.shape.kind().equals(kind)).toList());
            Util.shuffle(hosts, random);
            outer:
            for (Node host : hosts) {
                for (Conn c : host.conns) {
                    if (c.used) {
                        continue;
                    }
                    Node s = placeRoom(c, kind, "secret", "secret");
                    if (s != null) {
                        c.secret = true;
                        break outer;
                    }
                }
            }
        }
        // late loops between whatever is still open
        if (loops < layout.loops()) {
            List<Node> late = nodes.stream().filter(n -> !n.shape.kind().equals("entrance") && !n.role.equals("secret")).toList();
            for (Node n : late) {
                if (loops >= layout.loops()) {
                    break;
                }
                tryLoop(n, late);
            }
        }
        return finish(fin, ent, entrance, attempt);
    }

    private long roomCount() {
        return nodes.stream().filter(Node::isRoom).count();
    }

    private List<String> mainSequence() {
        int n = layout.mainRooms().sample(random);
        List<String> required = new ArrayList<>(layout.required());
        Util.shuffle(required, random);
        List<String> seq = new ArrayList<>();
        Map<String, Integer> planned = new HashMap<>(counts);
        String last = null;
        for (int i = 0; i < n; i++) {
            String k;
            if (!required.isEmpty() && (random.nextFloat() < 0.5F || n - i <= required.size())) {
                k = required.remove(required.size() - 1);
            } else {
                k = weighted(layout.mainPool(), last == null ? Set.of() : Set.of(last), true, planned);
            }
            if (k == null) {
                break;
            }
            seq.add(k);
            planned.merge(k, 1, Integer::sum);
            last = k;
        }
        seq.add(layout.finalRoom());
        return seq;
    }

    // ------------------------------------------------------------------ loops
    private int hops(Node a, Node b) {
        Map<Integer, Set<Integer>> adj = new HashMap<>();
        for (Edge e : edges) {
            adj.computeIfAbsent(e.parent.id, k -> new HashSet<>()).add(e.child.id);
            adj.computeIfAbsent(e.child.id, k -> new HashSet<>()).add(e.parent.id);
        }
        Map<Integer, Integer> dist = new HashMap<>();
        ArrayDeque<Integer> q = new ArrayDeque<>();
        dist.put(a.id, 0);
        q.add(a.id);
        while (!q.isEmpty()) {
            int u = q.poll();
            if (u == b.id) {
                return dist.get(u);
            }
            for (int v : adj.getOrDefault(u, Set.of())) {
                if (!dist.containsKey(v)) {
                    dist.put(v, dist.get(u) + 1);
                    q.add(v);
                }
            }
        }
        return 99;
    }

    private void tryLoop(Node room, List<Node> earlier) {
        List<Conn> mine = new ArrayList<>(room.conns.stream().filter(c -> !c.used).toList());
        List<Conn> others = new ArrayList<>();
        for (Node n : earlier) {
            if (n != room && !n.shape.kind().equals("entrance")) {
                n.conns.stream().filter(c -> !c.used).forEach(others::add);
            }
        }
        Util.shuffle(mine, random);
        Util.shuffle(others, random);
        for (Conn a : mine) {
            for (Conn b : others) {
                if (a.node == b.node || a.pos.getY() != b.pos.getY() || a.pos.distManhattan(b.pos) > 34 || hops(a.node, b.node) < 3) {
                    continue;
                }
                if (route(a, b)) {
                    loops++;
                    return;
                }
            }
        }
    }

    private Shape straight(int n) {
        return straights.computeIfAbsent(n, DungeonTemplates::straight);
    }

    private int budget;

    private boolean route(Conn a, Conn b) {
        budget = 3000;
        int before = nodes.size();
        if (routeFrom(a, b, 2)) {
            return true;
        }
        rollback(nodes.size() - before);
        return false;
    }

    /** Straight finish onto b, else (straight k) + corner + recurse, up to {@code turns} corners. */
    private boolean routeFrom(Conn cur, Conn b, int turns) {
        if (--budget < 0) {
            return false;
        }
        if (finish(cur, b)) {
            b.used = true;
            cur.used = true;
            return true;
        }
        if (turns == 0) {
            return false;
        }
        Shape turn = room(profile.templates().turn(), "corridor");
        for (int k = 0; k < 13; k++) {
            int placed = 0;
            Conn c2 = cur;
            if (k > 0) {
                Attach s = tryAttach(c2, straight(k), "loop", "door");
                if (s == null) {
                    break;
                }
                commit(s, c2);
                placed = 1;
                c2 = s.node.conns.stream().filter(c -> !c.used).findFirst().orElse(null);
                if (c2 == null) {
                    rollback(placed);
                    break;
                }
            }
            for (int which = 0; which < turn.connectors().size(); which++) {
                Attach t = attachTurn(c2, turn, which);
                if (t == null) {
                    continue;
                }
                commit(t, c2);
                Conn exit = t.node.conns.stream().filter(c -> !c.used).findFirst().orElse(null);
                if (exit != null && routeFrom(exit, b, turns - 1)) {
                    return true;
                }
                rollback(1);
            }
            rollback(placed);
        }
        return false;
    }

    private boolean finish(Conn cur, Conn b) {
        if (b.facing != cur.facing.getOpposite()) {
            return false;
        }
        BlockPos front = cur.pos.relative(cur.facing);
        if (front.equals(b.pos)) {
            return true;
        }
        BlockPos target = b.pos.relative(b.facing);
        int dx = target.getX() - cur.pos.getX(), dz = target.getZ() - cur.pos.getZ();
        int n;
        if (cur.facing.getStepX() != 0 && dz == 0 && dx * cur.facing.getStepX() > 0) {
            n = Math.abs(dx);
        } else if (cur.facing.getStepZ() != 0 && dx == 0 && dz * cur.facing.getStepZ() > 0) {
            n = Math.abs(dz);
        } else {
            return false;
        }
        Attach s = tryAttach(cur, straight(n), "loop", "door");
        if (s == null) {
            return false;
        }
        commit(s, cur);
        s.node.conns.forEach(c -> c.used = true);
        return true;
    }

    private Attach attachTurn(Conn conn, Shape turn, int which) {
        Connector c = turn.connectors().get(which);
        BlockPos target = conn.pos.relative(conn.facing);
        for (Rotation rotation : Rotation.values()) {
            if (rotation.rotate(c.facing()) != conn.facing.getOpposite()) {
                continue;
            }
            BlockPos origin = target.subtract(turn.world(c.pos(), BlockPos.ZERO, rotation));
            Node node = new Node(nextId + 1, turn, rotation, origin, "loop");
            if (fits(node)) {
                node.conns.get(which).used = true;
                return new Attach(node, node.conns.get(which));
            }
        }
        return null;
    }

    // ------------------------------------------------------------------ seals, encounters, loot
    private Plan finish(Node fin, Node ent, BlockPos entrance, int attempt) {
        List<Seal> seals = new ArrayList<>();
        for (Node n : nodes) {
            for (Conn c : n.conns) {
                if (c.secret) {
                    seals.add(new Seal(c.pos, c.facing, "secret"));
                } else if (!c.used) {
                    seals.add(new Seal(c.pos, c.facing, random.nextFloat() < 0.3F ? "cave_in" : "masonry"));
                }
            }
        }
        Map<Integer, List<Action>> actions = new LinkedHashMap<>();
        record Slot(Node node, BlockPos pos, String slot) {
        }
        List<Slot> enc = new ArrayList<>();
        List<Slot> loot = new ArrayList<>();
        BlockPos guardian = null;
        for (Node n : nodes) {
            for (Marker m : n.shape.markers()) {
                BlockPos p = n.shape.world(m.pos(), n.origin, n.rotation);
                String s = m.slot();
                if (s.startsWith("enc:")) {
                    enc.add(new Slot(n, p, s.substring(4)));
                } else if (s.startsWith("loot:")) {
                    loot.add(new Slot(n, p, s.substring(5)));
                } else if (s.equals("guardian")) {
                    if (n == fin) {
                        guardian = p;
                    }
                    add(actions, n, p, "guardian");
                } else if (s.equals("light")) {
                    add(actions, n, p, random.nextFloat() < 0.5F ? "light" : "keep");
                }
            }
        }
        // encounters: the final room's own guard, then the main path, then branches
        DungeonProfile.Encounters e = profile.encounters();
        int budgetLeft = e.budget().sample(random);
        int guards = 0, rituals = 0;
        List<Slot> rest = new ArrayList<>();
        List<Slot> finals = new ArrayList<>();
        for (Slot s : enc) {
            (s.node == fin ? finals : rest).add(s);
        }
        Util.shuffle(finals, random);
        Map<Slot, Double> order = new HashMap<>();
        for (Slot s : rest) {
            order.put(s, (s.node.role.equals("main") ? 0 : 1) + random.nextDouble() * 1.5);
        }
        rest.sort(Comparator.comparingDouble(order::get));
        Set<Slot> active = new HashSet<>();
        for (Slot s : finals) {
            if (guards++ < e.finalGuard()) {
                active.add(s);
            }
        }
        for (Slot s : rest) {
            if (budgetLeft <= 0) {
                break;
            }
            if (e.ritualTables().contains(s.slot)) {
                if (rituals >= e.ritualMax()) {
                    continue;
                }
                rituals++;
            }
            if (!s.node.role.equals("main") && random.nextFloat() < e.quietChance()) {
                continue;
            }
            active.add(s);
            budgetLeft--;
        }
        for (Slot s : enc) {
            add(actions, s.node, s.pos, active.contains(s) && e.tables().containsKey(s.slot) ? "spawner:" + s.slot : "keep");
        }
        // loot: tiers upgrade in the final room, minor slots roll against minor_chance
        DungeonProfile.Loot l = profile.loot();
        for (Slot s : loot) {
            String tier = s.slot;
            if (s.node == fin && tier.equals("minor")) {
                tier = "major";
            }
            boolean on = !tier.equals("minor") || random.nextFloat() < l.minorChance();
            ResourceLocation table = l.tables().get(tier);
            add(actions, s.node, s.pos, on && table != null ? "loot:" + tier : "empty");
        }
        List<int[]> links = edges.stream().map(ed -> new int[]{ed.parent.id, ed.child.id}).toList();
        return new Plan(List.copyOf(nodes), links, seals, actions, fin, guardian, entrance, attempt, loops);
    }

    private static void add(Map<Integer, List<Action>> actions, Node n, BlockPos p, String a) {
        actions.computeIfAbsent(n.id, k -> new ArrayList<>()).add(new Action(p, a));
    }
}
