package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.menu.NestMenu;
import dev.zsskayr.merlins_inferno.nest.NestPlan.Cell;
import dev.zsskayr.merlins_inferno.nest.NestPlan.Material;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import java.util.ArrayList;
import java.util.BitSet;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.TagKey;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/**
 * What a Nest block was given and how far it has come. One block goes up every few seconds, out of what was handed over and
 * nothing else, and as many as were due if nobody was about. Only free room and the natural ground give way to it.
 */
public class NestBlockEntity extends BlockEntity {
    /** Ticks from one block to the next; half with a grown wyvern of its kind near. */
    static final int EVERY = 60;
    private static final int HELPS_WITHIN = 32, AT_ONCE = 8;
    /** Kinds of what is handed over at once that are shown. */
    private static final int SHOWN = 7;
    /** The share of a nest that may be in the way of something and it still goes up. */
    private static final double LOST = .12;
    private static final Set<NestBlockEntity> ALL = java.util.Collections.newSetFromMap(new WeakHashMap<>());

    private WyvernSpecies kind;
    /** One of them has been heard to land in this tick. */
    private boolean landed;
    private NestSize size, built;
    private int seed, essences;
    private boolean soul, helped;
    /** By place in the plan: what stands, and what had no room. */
    private BitSet done = new BitSet(), lost = new BitSet();
    private final Map<Item, Integer> stock = new LinkedHashMap<>();
    private long last = -1;
    private boolean changed;
    /** One that is on its way to its place, made of that, since then. It counts as done; the block itself stands once it is there. */
    private record Coming(int cell, Item item, long since) {}
    private final List<Coming> coming = new ArrayList<>();
    /** What was handed over last, for those who look on: how many times so far, by whom, and some of it. */
    private int gifts, giver;
    private final List<ItemStack> gift = new ArrayList<>();
    /** That has been told: what comes next is another. */
    private boolean handed;
    private NestSigns signs;

    public NestBlockEntity(BlockPos pos, BlockState state) { super(NestContent.NEST_ENTITY.get(), pos, state); }

    public WyvernSpecies kind() { return kind; }
    /** On a client: what it shows of itself. */
    public NestSigns signs() {
        if (signs == null) signs = new NestSigns(worldPosition.hashCode());
        return signs;
    }
    /** On a client: the block one of its places is to have, as far as that is known. */
    public BlockState comes(int cell) {
        for (Coming c : coming) if (c.cell == cell) return plan().cells.get(cell).with(((BlockItem) c.item).getBlock());
        return null;
    }
    /** Whether that place of the plan has its block. */
    public boolean stands(int cell) { return done.get(cell) && coming.stream().noneMatch(c -> c.cell == cell); }
    /** The size it is to have. */
    public NestSize size() { return size; }
    /** The size it has come to, or null while it is none. */
    public NestSize standing() { return built; }
    public int seed() { return seed; }
    private int turns() { return getBlockState().getValue(NestBlock.FACING).get2DDataValue(); }
    public NestPlan plan() { return kind == null ? null : NestPlan.of(kind, size, seed, turns()); }
    public double progress() { return kind == null ? 0 : (double) done.cardinality() / Math.max(1, plan().cells.size() - lost.cardinality()); }

    // ---- choosing

    /** Whether this can be asked of it: never smaller than what stands, never another kind once there is any of it. */
    public boolean canChoose(WyvernSpecies kind, NestSize size) {
        if (level == null || kind == null || size == null || this.kind != null && this.kind != kind && !done.isEmpty() || this.kind == kind && this.size != null && size.ordinal() < this.size.ordinal() && !done.isEmpty()) return false;
        if (kind == this.kind && size == this.size) return true;
        List<Cell> cells = NestPlan.of(kind, size, 0, turns()).cells;
        Set<BlockPos> ours = standingCells().keySet();
        int over = 0, blocked = 0;
        for (Cell c : cells) {
            if (c.pos().getY() < 0) continue;
            over++;
            BlockPos p = worldPosition.offset(c.pos());
            if (!level.isLoaded(p) || !room(level.getBlockState(p), false) && !ours.contains(c.pos())) blocked++;
        }
        return blocked <= over * LOST;
    }
    public boolean choose(WyvernSpecies kind, NestSize size) {
        if (!(level instanceof ServerLevel server) || !canChoose(kind, size)) return false;
        if (kind == this.kind && size == this.size) return true;
        for (Coming c : List.copyOf(coming)) lands(server, c, true);
        coming.clear();
        Map<BlockPos, Cell> old = standingCells();
        boolean other = this.kind != kind;
        this.kind = kind;
        this.size = size;
        if (other || old.isEmpty()) seed = server.random.nextInt();
        done = new BitSet();
        lost = new BitSet();
        if (other) giveBack(server);
        grows(server, old);
        server.setBlock(worldPosition, getBlockState().setValue(NestBlock.KIND, NestBlock.Kind.of(kind)), 3);
        last = server.getGameTime();
        told();
        return true;
    }
    /** What of the smaller nest is where the larger wants it stays; the rest of it is taken down, to be used again. The ground is left. */
    private void grows(ServerLevel server, Map<BlockPos, Cell> old) {
        List<Cell> next = plan().cells;
        for (int i = 0; i < next.size(); i++) {
            Cell was = old.remove(next.get(i).pos());
            if (was == null) continue;
            if (was.material() == next.get(i).material()) done.set(i);
            else takeDown(server, was);
        }
        for (Cell c : old.values()) if (c.pos().getY() >= 0) takeDown(server, c);
    }
    private void takeDown(ServerLevel server, Cell cell) {
        BlockPos p = worldPosition.offset(cell.pos());
        Item item = server.getBlockState(p).getBlock().asItem();
        if (!new ItemStack(item).is(cell.material().tag())) return;
        stock.merge(item, 1, Integer::sum);
        server.setBlock(p, cell.pos().getY() < 0 ? net.minecraft.world.level.block.Blocks.DIRT.defaultBlockState() : net.minecraft.world.level.block.Blocks.AIR.defaultBlockState(), 2 | 16);
    }
    private Map<BlockPos, Cell> standingCells() {
        Map<BlockPos, Cell> at = new HashMap<>();
        if (kind != null) {
            List<Cell> cells = plan().cells;
            for (int i = done.nextSetBit(0); i >= 0; i = done.nextSetBit(i + 1)) if (i < cells.size()) at.put(cells.get(i).pos(), cells.get(i));
        }
        return at;
    }
    private void giveBack(ServerLevel server) {
        for (ItemStack stack : new ArrayList<>(leftovers())) Block.popResource(server, worldPosition.above(), stack);
        stock.clear();
        essences = 0;
        soul = false;
    }

    // ---- what it asks for

    /** One line of its list. Without {@code available} there is no such thing in the game yet. */
    public record Need(ItemStack icon, Component name, int given, int wanted, boolean available) {
        public boolean met() { return given >= wanted; }
    }
    static TagKey<Item> soul(WyvernSpecies kind) { return ModTags.Items.nest("soul_" + kind.id()); }
    public List<Need> needs() {
        List<Need> needs = new ArrayList<>();
        if (kind == null) return needs;
        ItemStack essence = new ItemStack(ModItems.DRACONIC_ESSENCE.get());
        needs.add(new Need(essence, essence.getHoverName(), essences, size.essences, true));
        if (size.soul) {
            var souls = BuiltInRegistries.ITEM.getTag(soul(kind)).filter(s -> s.size() > 0);
            ItemStack icon = souls.map(s -> new ItemStack(s.get(0))).orElse(ItemStack.EMPTY);
            needs.add(new Need(icon, icon.isEmpty() ? Component.translatable("nest.merlins_inferno.soul_" + kind.id()) : icon.getHoverName(), soul ? 1 : 0, 1, souls.isPresent()));
        }
        for (Material m : plan().wants().keySet()) {
            int wanted = wanted(m);
            if (wanted > 0) needs.add(new Need(icon(m), NestBlock.name(m), wanted - lacks(m), wanted, true));
        }
        return needs;
    }
    private ItemStack icon(Material m) {
        for (Cell c : plan().cells) if (c.material() == m) return new ItemStack(c.best());
        return ItemStack.EMPTY;
    }
    private int count(Material m, BitSet of) {
        int n = 0;
        List<Cell> cells = plan().cells;
        for (int i = of.nextSetBit(0); i >= 0; i = of.nextSetBit(i + 1)) if (i < cells.size() && cells.get(i).material() == m) n++;
        return n;
    }
    private int wanted(Material m) { return plan().wants().getOrDefault(m, 0) - count(m, lost); }
    private int stored(Material m) {
        int n = 0;
        for (var e : stock.entrySet()) if (new ItemStack(e.getKey()).is(m.tag())) n += e.getValue();
        return n;
    }
    private int lacks(Material m) { return Math.max(0, wanted(m) - count(m, done) - stored(m)); }
    private boolean paid() { return kind != null && essences >= size.essences && (soul || !size.soul); }

    /** How many of these it still has a use for. */
    public int takes(ItemStack stack, Player by) {
        if (stack.isEmpty() || level == null) return 0;
        if (kind == null) return begins(stack) == null ? 0 : stack.getCount();
        if (stack.is(ModItems.DRACONIC_ESSENCE.get())) return Math.min(stack.getCount(), Math.max(0, size.essences - essences));
        if (stack.is(soul(kind))) return size.soul && !soul ? 1 : 0;
        if (!(stack.getItem() instanceof BlockItem)) return 0;
        for (Material m : plan().wants().keySet()) if (stack.is(m.tag())) return Math.min(stack.getCount(), lacks(m));
        return 0;
    }
    /** Takes what it has a use for, and says how many that were; the stack is for the caller to lessen. */
    public int give(ItemStack stack, Player by) {
        int n = keep(stack, by);
        if (n > 0) given(by);
        return n;
    }
    /** All that was handed over at once is in it. */
    private void given(Player by) {
        gifts++;
        giver = by == null ? -1 : by.getId();
        level.playSound(null, worldPosition, ModSounds.NEST_GIVE.get(), SoundSource.BLOCKS, .5F, 1);
        handed = true;
        told();
    }
    private void shows(ItemStack stack, int n) {
        if (handed) gift.clear();
        handed = false;
        if (gift.size() < SHOWN) gift.add(stack.copyWithCount(Math.min(n, stack.getMaxStackSize())));
    }
    private int keep(ItemStack stack, Player by) {
        if (level == null || level.isClientSide) return 0;
        if (kind == null) {
            WyvernSpecies first = begins(stack);
            if (first == null || !choose(first, NestSize.SMALL)) {
                if (first != null && by != null) by.displayClientMessage(Component.translatable("message.merlins_inferno.nest.no_room"), true);
                return 0;
            }
        }
        int n = takes(stack, by);
        if (n <= 0) return 0;
        if (stack.is(ModItems.DRACONIC_ESSENCE.get())) essences += n;
        else if (stack.is(soul(kind))) soul = true;
        else stock.merge(stack.getItem(), n, Integer::sum);
        shows(stack, n);
        return n;
    }
    /** Everything they have on them that it has a use for; in Creative, all that it lacks. */
    public void giveAll(Player player) {
        if (kind == null || level == null || level.isClientSide) return;
        if (player.isCreative()) {
            essences = size.essences;
            soul = size.soul;
            for (Material m : plan().wants().keySet()) {
                if (lacks(m) > 0) shows(new ItemStack(preferred(m, 1)), lacks(m));
                for (int i = lacks(m); i > 0; i--) stock.merge(preferred(m, i), 1, Integer::sum);
            }
            given(player);
            return;
        }
        boolean any = false;
        for (ItemStack stack : player.getInventory().items) {
            int n = keep(stack, player);
            if (n <= 0) continue;
            stack.shrink(n);
            any = true;
        }
        if (any) given(player);
    }
    private Item preferred(Material m, int nth) {
        List<Cell> open = new ArrayList<>();
        List<Cell> cells = plan().cells;
        for (int i = 0; i < cells.size(); i++) if (cells.get(i).material() == m && !done.get(i) && !lost.get(i)) open.add(cells.get(i));
        return open.get(Math.floorMod(nth - 1, open.size())).best().asItem();
    }
    /** Whose nest something is the beginning of, when nobody chose. */
    private static WyvernSpecies begins(ItemStack stack) {
        if (!(stack.getItem() instanceof BlockItem)) return null;
        if (stack.is(Material.DARK_STONE.tag()) || stack.is(Material.MAGMA.tag())) return WyvernSpecies.SOLSTICE;
        if (stack.is(Material.ICE.tag()) || stack.is(Material.SNOW.tag())) return WyvernSpecies.BOREAL;
        if (stack.is(Material.MOSS.tag()) || stack.is(Material.FLOWERS.tag())) return WyvernSpecies.VERDANT;
        return stack.is(Material.LOGS.tag()) ? WyvernSpecies.TEMPEST : null;
    }
    List<ItemStack> leftovers() {
        List<ItemStack> all = new ArrayList<>();
        Map<Item, Integer> stock = new LinkedHashMap<>(this.stock);
        for (Coming c : coming) stock.merge(c.item, 1, Integer::sum);
        stock.forEach((item, n) -> {
            for (int left = n; left > 0; left -= item.getDefaultMaxStackSize()) all.add(new ItemStack(item, Math.min(left, item.getDefaultMaxStackSize())));
        });
        if (essences > 0) all.add(new ItemStack(ModItems.DRACONIC_ESSENCE.get(), essences));
        if (soul && kind != null) BuiltInRegistries.ITEM.getTag(soul(kind)).filter(s -> s.size() > 0).ifPresent(s -> all.add(new ItemStack(s.get(0))));
        return all;
    }

    /** What it is short of, in the line over the hotbar. */
    void tell(Player player) {
        for (Need need : needs()) if (!need.met()) {
            player.displayClientMessage(Component.translatable("message.merlins_inferno.nest.wants", need.name(), need.given(), need.wanted()), true);
            return;
        }
        player.displayClientMessage(Component.translatable("message.merlins_inferno.nest." + (built == size ? "done" : "builds")), true);
    }
    void open(ServerPlayer player) {
        player.openMenu(new SimpleMenuProvider((id, inventory, p) -> new NestMenu(id, inventory, worldPosition), getBlockState().getBlock().getName()), worldPosition);
    }

    // ---- building

    void tick(ServerLevel level) {
        long now = level.getGameTime();
        landed = false;
        for (var each = coming.iterator(); each.hasNext(); ) if (lands(level, each.next(), false)) {
            each.remove();
            changed = true;
        }
        if (last < 0 || kind == null || !paid() || built == size) {
            last = now;
            if (changed) told();
            return;
        }
        if (now % 100 == 0) helped = !level.getEntitiesOfClass(WyvernEntity.class, new AABB(worldPosition).inflate(HELPS_WITHIN), w -> w.kind() == kind && w.owned() && w.rideable()).isEmpty();
        int every = helped ? EVERY / 2 : EVERY, under = coming.size();
        for (int i = 0; i < AT_ONCE && now - last >= every; i++) {
            last += every;
            if (!step(level, last)) {
                last = now;
                break;
            }
        }
        // one sound for all that set out at once
        if (coming.size() > under) level.playSound(null, worldPosition.offset(plan().cells.get(coming.getLast().cell).pos()), NestSounds.coming(kind), SoundSource.BLOCKS, .35F, varied(level));
        if (coming.isEmpty() && done.cardinality() + lost.cardinality() >= plan().cells.size()) {
            built = size;
            level.playSound(null, worldPosition, NestSounds.whole(kind), SoundSource.BLOCKS, .8F, 1);
            changed = true;
        }
        if (changed) told();
    }
    /** The next block for which there is something, or false when there is none. */
    private boolean step(ServerLevel level, long now) {
        List<Cell> cells = plan().cells;
        for (int i = 0; i < cells.size(); i++) {
            if (done.get(i) || lost.get(i)) continue;
            Cell cell = cells.get(i);
            BlockPos p = worldPosition.offset(cell.pos());
            if (!level.isLoaded(p)) continue;
            if (!fits(level, cell, p) || stoodIn(level, cell, p)) {
                if (fits(level, cell, p)) continue; // later
                lost.set(i);
                changed = true;
                continue;
            }
            Item item = out(cell);
            if (item == null) continue;
            BlockState state = cell.with(((BlockItem) item).getBlock());
            if (!state.canSurvive(level, p)) {
                // a flower waits for what it is to stand on, and does without if that is not to be
                if (!waits(cells, cell.pos().below())) {
                    lost.set(i);
                    changed = true;
                }
                continue;
            }
            done.set(i);
            changed = true;
            stock.computeIfPresent(item, (k, n) -> n > 1 ? n - 1 : null);
            Coming one = new Coming(i, item, now);
            if (!lands(level, one, false)) coming.add(one);
            return true;
        }
        return false;
    }
    private boolean fits(ServerLevel level, Cell cell, BlockPos p) { return room(level.getBlockState(p), cell.pos().getY() < 0) && p.getY() < level.getMaxBuildHeight(); }
    private static boolean stoodIn(ServerLevel level, Cell cell, BlockPos p) { return cell.pos().getY() >= 0 && !level.getEntitiesOfClass(net.minecraft.world.entity.LivingEntity.class, new AABB(p)).isEmpty(); }
    /** Puts it in its place once it is there, or {@code anyhow}; if that is taken by then, it is as if it had never set out. Whether it is done with. */
    private boolean lands(ServerLevel level, Coming one, boolean anyhow) {
        Cell cell = plan().cells.get(one.cell);
        BlockPos p = worldPosition.offset(cell.pos());
        if (!anyhow && (level.getGameTime() - one.since < NestSigns.ARRIVES || !level.isLoaded(p) || fits(level, cell, p) && stoodIn(level, cell, p))) return false;
        BlockState state = cell.with(((BlockItem) one.item).getBlock());
        if (!fits(level, cell, p) || stoodIn(level, cell, p) || !state.canSurvive(level, p)) {
            done.clear(one.cell);
            stock.merge(one.item, 1, Integer::sum);
            return true;
        }
        level.setBlock(p, state, 2 | 16);
        if (!landed) level.playSound(null, p, NestSounds.lands(kind), SoundSource.BLOCKS, .45F, varied(level));
        landed = true;
        return true;
    }
    private static float varied(ServerLevel level) { return .95F + level.random.nextFloat() * .1F; }
    private boolean waits(List<Cell> cells, BlockPos pos) {
        for (int i = 0; i < cells.size(); i++) if (cells.get(i).pos().equals(pos)) return !lost.get(i) && !stands(i);
        return false;
    }
    void clientTick() {
        if (level == null) return;
        Map<Integer, Long> told = new LinkedHashMap<>();
        for (Coming c : coming) told.put(c.cell, c.since);
        signs().tick(told, gifts, List.copyOf(gift), giver, progress(), essences > 0 || soul || !stock.isEmpty(), size != null && built == size, level.getGameTime());
    }
    /** What it would best be made of if there is any, or else the most plentiful of what will do. */
    private Item out(Cell cell) {
        Item best = cell.best().asItem();
        if (stock.containsKey(best)) return best;
        Item most = null;
        for (var e : stock.entrySet()) if (new ItemStack(e.getKey()).is(cell.material().tag()) && (most == null || e.getValue() > stock.get(most))) most = e.getKey();
        return most;
    }
    /** Air and what grows in it; under its bed, the natural ground as well. */
    private static boolean room(BlockState state, boolean ground) {
        if (state.hasBlockEntity()) return false;
        return state.canBeReplaced() || state.is(net.minecraft.tags.BlockTags.FLOWERS) || ground && state.is(ModTags.Blocks.NEST_GROUND);
    }

    // ---- warming

    @Override public void onLoad() {
        super.onLoad();
        if (level != null && !level.isClientSide) ALL.add(this);
    }
    @Override public void setRemoved() {
        super.setRemoved();
        if (level != null && !level.isClientSide) ALL.remove(this);
    }
    /** Where the eggs lie in a nest of that size, from its middle. */
    private static double bed(NestSize size) { return 4.6 * size.scale; }
    /** How fast an egg there comes along for being in a nest of its kind, or 0 when it is in none. */
    static double warmth(Level level, BlockPos egg, WyvernSpecies species) {
        for (NestBlockEntity nest : ALL) {
            if (nest.getLevel() != level || nest.isRemoved() || nest.built == null || nest.kind != species || !nest.holds(egg)) continue;
            List<BlockPos> eggs = nest.eggs();
            int place = eggs.indexOf(egg);
            if (place >= 0 && place < nest.built.eggs) return EggPlaces.nested(Math.min(eggs.size(), nest.built.eggs));
        }
        return 0;
    }
    /** Whether an egg there lies in any of them: on the block itself, or beside it in what is built of it. */
    static boolean about(Level level, BlockPos egg) { return at(level, egg) != null; }
    private static NestBlockEntity at(Level level, BlockPos egg) {
        if (level.getBlockEntity(egg.below()) instanceof NestBlockEntity under) return under;
        for (NestBlockEntity nest : ALL) if (nest.getLevel() == level && !nest.isRemoved() && nest.built != null && nest.holds(egg)) return nest;
        return null;
    }
    /** Why an egg of that kind does not come along there. */
    static EggPage.State wants(Level level, BlockPos egg, WyvernSpecies species) {
        NestBlockEntity nest = at(level, egg);
        if (nest == null || nest.kind == null) return EggPage.State.UNFINISHED;
        if (nest.kind != species) return EggPage.State.OTHER_KIND;
        return nest.built == null ? EggPage.State.UNFINISHED : EggPage.State.FULL;
    }
    private boolean holds(BlockPos egg) {
        BlockPos d = egg.subtract(worldPosition);
        return d.getY() >= 0 && d.getY() <= 1 && Math.hypot(d.getX(), d.getZ()) <= bed(built);
    }
    /** The eggs of its kind that lie in it, the nearest to the middle first. */
    public List<BlockPos> eggs() {
        List<BlockPos> found = new ArrayList<>();
        if (built == null || level == null) return found;
        int far = (int) Math.ceil(bed(built));
        for (BlockPos p : BlockPos.betweenClosed(worldPosition.offset(-far, 0, -far), worldPosition.offset(far, 1, far)))
            if (level.getBlockState(p).getBlock() instanceof WyvernEggBlock egg && egg.species == kind && holds(p) && WyvernEggBlock.lies(level, p)) found.add(p.immutable());
        found.sort(java.util.Comparator.<BlockPos>comparingDouble(p -> p.distSqr(worldPosition)).thenComparingLong(BlockPos::asLong));
        return found;
    }

    // ---- laying

    /** The nearest of that kind with room for another egg, or null. */
    public static NestBlockEntity free(Level level, net.minecraft.world.phys.Vec3 from, double within, WyvernSpecies kind) {
        return ALL.stream().filter(nest -> nest.getLevel() == level && !nest.isRemoved() && nest.built != null && nest.kind == kind
                        && nest.worldPosition.getCenter().distanceTo(from) <= within && !nest.places(1).isEmpty())
                .min(java.util.Comparator.comparingDouble(nest -> nest.worldPosition.getCenter().distanceToSqr(from))).orElse(null);
    }
    /** Blocks from its middle to the outside of it. */
    public double reach() { return 9.5 * built.scale; }
    /** Where that many more could lie; fewer when there is no more room. */
    private List<BlockPos> places(int most) {
        List<BlockPos> lie = eggs().stream().map(p -> p.subtract(worldPosition)).toList();
        return spots(built, Math.min(most, built.eggs - lie.size()), lie, d -> {
            BlockPos p = worldPosition.offset(d);
            BlockState there = level.getBlockState(p);
            return there.canBeReplaced() && there.getFluidState().isEmpty() && !net.minecraft.world.level.block.FallingBlock.isFree(level.getBlockState(p.below()));
        }).stream().map(worldPosition::offset).toList();
    }
    /** From the middle of a nest: first on the block itself, then about it, with a block between one egg and the next. */
    static List<BlockPos> spots(NestSize size, int most, List<BlockPos> lie, java.util.function.Predicate<BlockPos> open) {
        int far = (int) Math.ceil(bed(size));
        List<BlockPos> all = new ArrayList<>(), found = new ArrayList<>();
        for (BlockPos p : BlockPos.betweenClosed(-far, 0, -far, far, 1, far)) if (Math.hypot(p.getX(), p.getZ()) <= bed(size) && !p.equals(BlockPos.ZERO)) all.add(p.immutable());
        all.sort(java.util.Comparator.<BlockPos>comparingInt(p -> p.getX() * p.getX() + p.getZ() * p.getZ()).thenComparingLong(BlockPos::asLong));
        for (BlockPos p : all) {
            if (found.size() >= most) break;
            if (java.util.stream.Stream.concat(lie.stream(), found.stream()).noneMatch(o -> o.distSqr(p) < 4) && open.test(p)) found.add(p);
        }
        return found;
    }
    /** She lays them here, once she is off the places for them or {@code anyhow}; those there is no room for are lost. Whether they are there now. */
    public boolean lays(List<dev.zsskayr.merlins_inferno.entity.creature.ties.Unborn> litter, WyvernEntity mother, boolean anyhow) {
        List<BlockPos> places = places(litter.size());
        if (places.isEmpty() || !(level instanceof ServerLevel here)) return false;
        if (!anyhow) for (BlockPos p : places) if (mother.over(new AABB(p).inflate(.3))) return false;
        for (int i = 0; i < places.size(); i++) LooseEgg.put(here, places.get(i), NestContent.egg(kind, EggData.laid(litter.get(i), mother.getOwnerUUID(), here.random)), null, SoundSource.NEUTRAL);
        return true;
    }

    // ---- saved, and told

    private void told() {
        changed = false;
        setChanged();
        if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (kind != null) {
            tag.putString("Kind", kind.name());
            tag.putInt("Size", size.ordinal());
        }
        tag.putInt("Built", built == null ? -1 : built.ordinal());
        tag.putInt("Seed", seed);
        tag.putInt("Essences", essences);
        tag.putBoolean("Soul", soul);
        tag.putLongArray("Done", done.toLongArray());
        tag.putLongArray("Lost", lost.toLongArray());
        tag.putLong("Last", last);
        CompoundTag held = new CompoundTag();
        stock.forEach((item, n) -> held.putInt(BuiltInRegistries.ITEM.getKey(item).toString(), n));
        tag.put("Stock", held);
        ListTag away = new ListTag();
        for (Coming c : coming) {
            CompoundTag t = new CompoundTag();
            t.putInt("Cell", c.cell);
            t.putString("Item", BuiltInRegistries.ITEM.getKey(c.item).toString());
            t.putLong("Since", c.since);
            away.add(t);
        }
        tag.put("Coming", away);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        kind = null;
        for (WyvernSpecies one : WyvernSpecies.values()) if (one.name().equals(tag.getString("Kind"))) kind = one;
        size = kind == null ? null : NestSize.of(Math.clamp(tag.getInt("Size"), 0, 2));
        built = tag.contains("Built") ? NestSize.of(tag.getInt("Built")) : null;
        seed = tag.getInt("Seed");
        essences = tag.getInt("Essences");
        soul = tag.getBoolean("Soul");
        done = BitSet.valueOf(tag.getLongArray("Done"));
        lost = BitSet.valueOf(tag.getLongArray("Lost"));
        last = tag.contains("Last") ? tag.getLong("Last") : -1;
        coming.clear();
        if (kind != null) for (Tag one : tag.getList("Coming", Tag.TAG_COMPOUND)) {
            CompoundTag t = (CompoundTag) one;
            Item item = ResourceLocation.tryParse(t.getString("Item")) == null ? null : BuiltInRegistries.ITEM.getOptional(ResourceLocation.tryParse(t.getString("Item"))).orElse(null);
            if (item instanceof BlockItem && t.getInt("Cell") >= 0 && t.getInt("Cell") < plan().cells.size()) coming.add(new Coming(t.getInt("Cell"), item, t.getLong("Since")));
        }
        gifts = tag.getInt("Gifts");
        giver = tag.getInt("Giver");
        gift.clear();
        for (Tag one : tag.getList("Gift", Tag.TAG_COMPOUND)) ItemStack.parse(registries, one).ifPresent(gift::add);
        stock.clear();
        CompoundTag held = tag.getCompound("Stock");
        for (String id : held.getAllKeys()) {
            ResourceLocation name = ResourceLocation.tryParse(id);
            if (name != null) BuiltInRegistries.ITEM.getOptional(name).filter(i -> i instanceof BlockItem).ifPresent(i -> stock.put(i, held.getInt(id)));
        }
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = saveCustomOnly(registries);
        tag.putInt("Gifts", gifts);
        tag.putInt("Giver", giver);
        ListTag shown = new ListTag();
        for (ItemStack stack : gift) shown.add(stack.save(registries));
        tag.put("Gift", shown);
        return tag;
    }
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
