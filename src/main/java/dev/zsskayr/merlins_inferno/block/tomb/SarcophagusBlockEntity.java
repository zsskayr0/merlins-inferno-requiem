package dev.zsskayr.merlins_inferno.block.tomb;

import java.util.HashSet;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.NonNullList;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.network.Connection;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.network.protocol.game.ClientboundStopSoundPacket;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.TagKey;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.ContainerHelper;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobSpawnType;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.ContainerOpenersCounter;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.gameevent.GameEvent;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.EventHooks;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.compat.lootr.LootrCompat;
import dev.zsskayr.merlins_inferno.registry.ModBlockEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModSounds;

/**
 * The inventory, epitaph, candles and lid of a sarcophagus (or a wooden coffin, which works the same with a hinged lid),
 * kept only in its origin cell.
 * <p>
 * A sealed sarcophagus (a variant with a lid) does not open like a chest. A click starts the lid moving: the stone
 * breaks loose, grinds aside and settles, and only then does the inventory appear for whoever asked. Closing the screen
 * slides it back. While the lid is off the rim, every cell carries {@code open=true} so its baked model leaves the lid
 * out and the renderer draws it moving; the block entity only ticks in that state, so a closed sarcophagus costs
 * nothing. Desecrated variants lie open and give their inventory at once.
 * <p>
 * Something may sleep inside ({@code Sleeper}: an entity id, a {@code #tag} of entity types, or an entity compound). It
 * wakes once, while the lid is opening, and is gone from the sarcophagus for good. Only sarcophagi placed by the world
 * get one: structure templates mark theirs {@code Natural:1b} (which also rolls the size's funerary loot, the thinner
 * {@code _violated} table when it lies open), or set
 * {@code Sleeper} and {@code LootTable} themselves. One placed by a player is a plain container.
 * <p>
 * With Lootr installed, a sarcophagus that carries a loot table gives every player their own roll of it
 * ({@link PersonalLoot}), like Lootr's chests; without Lootr it is rolled once into the shared inventory, as vanilla does.
 */
public class SarcophagusBlockEntity extends RandomizableContainerBlockEntity implements EpitaphHolder, CandleHolder {
    /** Block event: the lid starts to move; param 1 opening, 0 closing. */
    static final int EVENT_LID = 1;
    /** The sleeper wakes when the lid has moved this far, before anyone sees the inventory. */
    private static final float AWAKEN_AT = 0.55F;
    /** Ticks a lid stays open with nobody looking inside before it slides back. */
    private static final int LINGER = 60;
    private static final int LINGER_AFTER_SLEEPER = 400;
    /** How far (blocks, from the middle of the lid) a waiting player may be: further and they gave up on it. */
    private static final double REACH = 7.0;
    public static final TagKey<EntityType<?>> SLEEPERS = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "sarcophagus_sleepers"));
    public static final TagKey<EntityType<?>> ROYAL_SLEEPERS = TagKey.create(Registries.ENTITY_TYPE,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "sarcophagus_royal_sleepers"));

    private NonNullList<ItemStack> items;
    private final Inscription inscription = new Inscription();
    private final CandleSockets candles = new CandleSockets();
    private final ContainerOpenersCounter openers = new ContainerOpenersCounter() {
        @Override
        protected void onOpen(Level level, BlockPos pos, BlockState state) {
            if (lid() == null) { // an open coffin: hands among the bones
                level.playSound(null, pos, SoundEvents.BONE_BLOCK_HIT, SoundSource.BLOCKS, 0.8F, 0.7F);
            }
        }

        @Override
        protected void onClose(Level level, BlockPos pos, BlockState state) {
            if (lid() != null && opening) {
                move(false);
            }
        }

        @Override
        protected void openerCountChanged(Level level, BlockPos pos, BlockState state, int count, int openCount) {
        }

        @Override
        protected boolean isOwnContainer(Player player) {
            return player.containerMenu instanceof ChestMenu menu && (menu.getContainer() == SarcophagusBlockEntity.this
                    || menu.getContainer() instanceof PersonalLoot.Inventory own && own.owner == SarcophagusBlockEntity.this);
        }
    };

    // --- the lid: 0 closed .. 1 open, linear in time (FuneraryLid#ease shapes the motion) ---
    private float progress;
    private float prevProgress;
    private boolean opening;
    private int idle;
    private int linger = LINGER;
    /** The lid turned back mid-way: its sound was cut, so it lands with a thud of its own. */
    private boolean partialStroke;
    /** Players waiting for the lid to open, to see the inventory. */
    private final Set<UUID> pending = new HashSet<>();
    /** Client: game time the lid came back to rest, so it stays drawn until the chunk shows the baked lid again. */
    private long settledAt = -1000L;

    // --- what the world put inside ---
    @Nullable
    private String sleeper;
    @Nullable
    private CompoundTag sleeperData;
    private boolean natural;
    /** Per-player loot, only while Lootr is installed. */
    @Nullable
    private PersonalLoot personal;
    /** Client: the server says this one is guarded (see {@link #isGuarded()}). */
    private boolean guardedOnClient;

    public SarcophagusBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.SARCOPHAGUS.get(), pos, state);
        this.items = NonNullList.withSize(slots(state), ItemStack.EMPTY);
    }

    private static int slots(BlockState state) {
        return state.getBlock() instanceof FuneraryBlock block && block.layout().slots > 0 ? block.layout().slots : 27;
    }

    @Override
    public Inscription inscription() {
        return this.inscription;
    }

    @Override
    public CandleSockets candles() {
        return this.candles;
    }

    @Nullable
    private FuneraryBlock block() {
        return getBlockState().getBlock() instanceof FuneraryBlock block ? block : null;
    }

    /** The sealed lid of this sarcophagus, or null when it lies open. */
    @Nullable
    public FuneraryLid lid() {
        FuneraryBlock block = block();
        return block == null ? null : block.lid(getBlockState());
    }

    /** How far the lid has moved this frame, 0 closed .. 1 open, before easing. */
    public float lidProgress(float partialTick) {
        return Mth.lerp(partialTick, this.prevProgress, this.progress);
    }

    /** Whether the renderer must draw the lid: off the rim, or just settled and waiting for the chunk to catch up. */
    public boolean drawsLid() {
        FuneraryBlock block = block();
        if (block == null || lid() == null) {
            return false;
        }
        return block.isOpen(getBlockState()) || this.level != null && this.level.getGameTime() - this.settledAt < 4;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide && this.inscription.resolvePool(getBlockPos())) {
            setChanged();
        }
    }

    // --- opening ---

    /** A player asks to look inside: at once when there is no lid or it is already open, else after the lid moves. */
    void use(ServerPlayer player) {
        rollNatural();
        FuneraryLid lid = lid();
        if (lid == null || this.opening && this.progress >= 1.0F) {
            player.openMenu(this);
            return;
        }
        this.pending.add(player.getUUID());
        if (!this.opening) {
            move(true);
        }
    }

    /** Starts the lid towards open or closed, from wherever it is now. */
    private void move(boolean open) {
        if (!(this.level instanceof ServerLevel level) || lid() == null) {
            return;
        }
        boolean fromRest = open ? this.progress <= 0.0F : this.progress >= 1.0F;
        this.opening = open;
        this.idle = 0;
        if (open) {
            setLidOpen(true);
        }
        level.blockEvent(getBlockPos(), getBlockState().getBlock(), EVENT_LID, open ? 1 : 0);
        Vec3 c = centre();
        if (fromRest) {
            this.partialStroke = false;
            level.playSound(null, c.x, c.y, c.z, lidSound(open), SoundSource.BLOCKS, 1.0F, 0.95F + level.random.nextFloat() * 0.1F);
        } else {
            // turned back mid-way: cut the stroke that was sounding, grind the other way, land with a separate thud
            this.partialStroke = true;
            stopLidSounds(level);
            level.playSound(null, c.x, c.y, c.z, lidSound(true), SoundSource.BLOCKS, 0.8F, 0.95F + level.random.nextFloat() * 0.1F);
        }
        setChanged();
    }

    private void setLidOpen(boolean open) {
        FuneraryBlock block = block();
        if (block == null || this.level == null || block.isOpen(getBlockState()) == open) {
            return;
        }
        BlockState base = getBlockState();
        BlockPos origin = getBlockPos();
        block.forEachCell(base, (col, depth, row) -> {
            BlockPos at = block.cell(origin, base, col, depth, row);
            BlockState here = this.level.getBlockState(at);
            if (here.is(block)) {
                this.level.setBlock(at, here.setValue(FuneraryBlock.OPEN, open), FuneraryBlock.UPDATE_CLIENTS | FuneraryBlock.UPDATE_KNOWN_SHAPE);
            }
        });
    }

    /** Silences this lid's grinding for the players around (it is the only way to stop a sound already playing). */
    private void stopLidSounds(ServerLevel level) {
        Vec3 c = centre();
        for (ServerPlayer player : level.players()) {
            if (player.distanceToSqr(c) < 48.0 * 48.0) {
                for (boolean open : new boolean[] {true, false}) {
                    player.connection.send(new ClientboundStopSoundPacket(BuiltInRegistries.SOUND_EVENT.getKey(lidSound(open)), SoundSource.BLOCKS));
                }
            }
        }
    }

    /** Still there for the lid: alive, in this world, not spectating, within reach of it. */
    private boolean waiting(ServerLevel level, UUID id, Vec3 centre) {
        return level.getPlayerByUUID(id) instanceof ServerPlayer player && player.isAlive() && !player.isSpectator()
                && player.level() == level && player.distanceToSqr(centre) < REACH * REACH;
    }

    private SoundEvent lidSound(boolean open) {
        if (getBlockState().is(BlockTags.MINEABLE_WITH_AXE)) {
            return open ? ModSounds.COFFIN_OPEN.get() : ModSounds.COFFIN_CLOSE.get();
        }
        FuneraryBlock block = block();
        FuneraryLayout layout = block == null ? FuneraryLayout.SARCOPHAGUS_STANDARD : block.layout();
        return switch (layout) {
            case SARCOPHAGUS_GRAND -> open ? ModSounds.SARCOPHAGUS_OPEN_GRAND.get() : ModSounds.SARCOPHAGUS_CLOSE_GRAND.get();
            case SARCOPHAGUS_MONUMENTAL -> open ? ModSounds.SARCOPHAGUS_OPEN_MONUMENTAL.get() : ModSounds.SARCOPHAGUS_CLOSE_MONUMENTAL.get();
            default -> open ? ModSounds.SARCOPHAGUS_OPEN_STANDARD.get() : ModSounds.SARCOPHAGUS_CLOSE_STANDARD.get();
        };
    }

    /** The middle of the closed lid, in the world. */
    private Vec3 centre() {
        FuneraryLid lid = lid();
        FuneraryBlock block = block();
        if (lid == null || block == null) {
            return Vec3.atCenterOf(getBlockPos());
        }
        return block.modelToWorld(getBlockPos(), getBlockState(), (lid.x1 + lid.x2) / 2, (lid.y1 + lid.y2) / 2, (lid.z1 + lid.z2) / 2);
    }

    @Override
    public boolean triggerEvent(int id, int param) {
        if (id == EVENT_LID) {
            this.opening = param == 1;
            return true;
        }
        return super.triggerEvent(id, param);
    }

    /** One step of the lid; both sides run it, so the motion is smooth on the client without packets per tick. */
    private void step(FuneraryLid lid) {
        this.prevProgress = this.progress;
        if (this.opening) {
            this.progress = Math.min(1.0F, this.progress + 1.0F / lid.openTicks);
        } else {
            this.progress = Math.max(0.0F, this.progress - 1.0F / lid.closeTicks);
        }
    }

    static void serverTick(Level level, BlockPos pos, BlockState state, SarcophagusBlockEntity be) {
        FuneraryLid lid = be.lid();
        if (lid == null) {
            return;
        }
        if (be.opening && be.progress < 1.0F && !be.pending.isEmpty() && level instanceof ServerLevel server) {
            // everyone who asked walked off (pushed, carried, dead, gone): the lid stops and slides back from where it is
            Vec3 c = be.centre();
            be.pending.removeIf(id -> !be.waiting(server, id, c));
            if (be.pending.isEmpty() && be.openers.getOpenerCount() == 0) {
                be.move(false);
            }
        }
        float before = be.progress;
        be.step(lid);
        if (be.opening) {
            if ((be.sleeper != null || be.sleeperData != null) && before < AWAKEN_AT && be.progress >= AWAKEN_AT) {
                be.awaken((ServerLevel) level);
            }
            if (before < 1.0F && be.progress >= 1.0F) {
                be.opened();
            } else if (be.progress >= 1.0F && be.openers.getOpenerCount() == 0 && be.pending.isEmpty() && ++be.idle > be.linger) {
                be.move(false);
            }
        } else if (be.progress <= 0.0F) {
            be.closed();
        }
    }

    /** The lid has come to rest open: whoever is still waiting nearby sees the inside. */
    private void opened() {
        if (!(this.level instanceof ServerLevel level)) {
            return;
        }
        Vec3 c = centre();
        for (UUID id : this.pending) {
            if (waiting(level, id, c) && level.getPlayerByUUID(id) instanceof ServerPlayer player) {
                player.openMenu(this);
            }
        }
        this.pending.clear();
        this.idle = 0;
        setChanged();
    }

    private void closed() {
        if (this.partialStroke && this.level instanceof ServerLevel level) {
            stopLidSounds(level);
            Vec3 c = centre();
            boolean wood = getBlockState().is(BlockTags.MINEABLE_WITH_AXE);
            level.playSound(null, c.x, c.y, c.z, wood ? SoundEvents.WOODEN_TRAPDOOR_CLOSE : SoundEvents.DEEPSLATE_PLACE, SoundSource.BLOCKS,
                    1.0F, wood ? 0.7F : 0.5F);
            this.partialStroke = false;
        }
        this.progress = 0.0F;
        this.prevProgress = 0.0F;
        this.opening = false;
        this.pending.clear();
        this.linger = LINGER;
        setLidOpen(false);
        setChanged();
    }

    static void clientTick(Level level, BlockPos pos, BlockState state, SarcophagusBlockEntity be) {
        FuneraryLid lid = be.lid();
        if (lid == null) {
            return;
        }
        float before = be.progress;
        be.step(lid);
        if (be.progress != before && !state.is(BlockTags.MINEABLE_WITH_AXE)) {
            // stone dust shaken loose along the rim, thicker while the stone strains
            RandomSource random = level.random;
            float chance = lid.isStraining(be.progress) ? 0.9F : 0.45F;
            int n = (lid.x2 - lid.x1) * (lid.z2 - lid.z1) > 600 ? 2 : 1;
            for (int i = 0; i < n; i++) {
                if (random.nextFloat() < chance) {
                    be.dust(lid, lid.ease(be.progress), random, false);
                }
            }
            if (before < 1.0F && be.progress >= 1.0F) {
                for (int i = 0; i < 6; i++) {
                    be.dust(lid, 1.0F, random, true);
                }
            }
        }
    }

    /** A mote of dust (or a crumb of stone) from a random point of the lid's lower edge. */
    private void dust(FuneraryLid lid, float eased, RandomSource random, boolean crumb) {
        FuneraryBlock block = block();
        if (block == null || this.level == null) {
            return;
        }
        double w = lid.x2 - lid.x1, d = lid.z2 - lid.z1;
        double t = random.nextDouble() * 2 * (w + d);
        double x, z;
        if (t < w) {
            x = lid.x1 + t;
            z = lid.z1;
        } else if (t < 2 * w) {
            x = lid.x1 + t - w;
            z = lid.z2;
        } else if (t < 2 * w + d) {
            x = lid.x1;
            z = lid.z1 + t - 2 * w;
        } else {
            x = lid.x2;
            z = lid.z1 + t - 2 * w - d;
        }
        double[] p = lid.move(eased, x, lid.y1, z);
        Vec3 at = block.modelToWorld(getBlockPos(), getBlockState(), p[0], p[1], p[2]);
        if (crumb || random.nextFloat() < 0.15F) {
            this.level.addParticle(new BlockParticleOption(ParticleTypes.BLOCK, getBlockState()), at.x, at.y, at.z,
                    (random.nextDouble() - 0.5) * 0.06, 0.02, (random.nextDouble() - 0.5) * 0.06);
        } else {
            this.level.addParticle(new BlockParticleOption(ParticleTypes.FALLING_DUST, getBlockState()), at.x, at.y, at.z, 0.0, 0.0, 0.0);
        }
    }

    /** Client: the lid settling onto the rim shakes out a ring of dust, and stays drawn until the chunk catches up. */
    @Override
    public void setBlockState(BlockState state) {
        boolean wasOpen = block() != null && block().isOpen(getBlockState());
        super.setBlockState(state);
        if (this.level != null && this.level.isClientSide && wasOpen && block() != null && !block().isOpen(state)) {
            FuneraryLid lid = lid();
            this.progress = 0.0F;
            this.prevProgress = 0.0F;
            this.settledAt = this.level.getGameTime();
            if (lid != null && !state.is(BlockTags.MINEABLE_WITH_AXE)) {
                for (int i = 0; i < 14; i++) {
                    dust(lid, 0.0F, this.level.random, i % 3 == 0);
                }
            }
        }
    }

    // --- the sleeper ---

    /** Structure-placed sarcophagi ({@code Natural}) get their loot and, maybe, a sleeper the first time they are used. */
    private void rollNatural() {
        if (!this.natural || this.level == null) {
            return;
        }
        this.natural = false;
        RandomSource random = this.level.random;
        FuneraryBlock block = block();
        String size = block == null ? "standard" : switch (block.layout()) {
            case SARCOPHAGUS_GRAND -> "grand";
            case SARCOPHAGUS_MONUMENTAL -> "monumental";
            case COFFIN_STANDARD, COFFIN_GRATED, COFFIN_PLAIN -> "coffin";
            default -> "standard";
        };
        if (getLootTable() == null && this.items.stream().allMatch(ItemStack::isEmpty)) {
            // a violated coffin or desecrated sarcophagus (no lid left) was robbed first: thinner loot, what the robbers dropped
            String table = (size.equals("coffin") ? "chests/coffin" : "chests/sarcophagus/" + size) + (lid() == null ? "_violated" : "");
            setLootTable(ResourceKey.create(Registries.LOOT_TABLE, ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, table)),
                    random.nextLong());
        }
        float chance = switch (size) {
            case "grand" -> 0.08F;
            case "monumental" -> 0.2F;      // the founder's tomb, the one place a royal sleeper is half expected
            default -> 0.05F;               // coffins and standard sarcophagi
        };
        if (lid() != null && this.sleeper == null && this.sleeperData == null && random.nextFloat() < chance) {
            this.sleeper = "#" + (size.equals("monumental") ? ROYAL_SLEEPERS : SLEEPERS).location();
        }
        setChanged();
    }

    /** The dead inside rise from the opening, once; the inventory waits until the living deal with them. */
    private void awaken(ServerLevel level) {
        String id = this.sleeper;
        CompoundTag data = this.sleeperData;
        this.sleeper = null;
        this.sleeperData = null;
        setChanged();
        Entity entity = null;
        if (data != null) {
            entity = EntityType.create(data, level).orElse(null);
        } else if (id != null) {
            Optional<EntityType<?>> type;
            if (id.startsWith("#")) {
                ResourceLocation tag = ResourceLocation.tryParse(id.substring(1));
                type = tag == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getTag(TagKey.create(Registries.ENTITY_TYPE, tag))
                        .flatMap(set -> set.getRandomElement(level.random)).map(Holder::value);
            } else {
                ResourceLocation key = ResourceLocation.tryParse(id);
                type = key == null ? Optional.empty() : BuiltInRegistries.ENTITY_TYPE.getOptional(key);
            }
            entity = type.map(t -> t.create(level)).orElse(null);
        }
        FuneraryLid lid = lid();
        FuneraryBlock block = block();
        if (entity == null || lid == null || block == null) {
            return;
        }
        // it rises out of the opening: from the rim, pushed up until it fits
        Vec3 spot = block.modelToWorld(getBlockPos(), getBlockState(), (lid.x1 + lid.x2) / 2, lid.y1, (lid.z1 + lid.z2) / 2);
        float yaw = getBlockState().getValue(FuneraryBlock.FACING).toYRot() + 180.0F;
        entity.moveTo(spot.x, spot.y, spot.z, yaw, 0.0F);
        for (int up = 0; up < 6 && !level.noCollision(entity); up++) {
            entity.setPos(spot.x, spot.y + 0.5 * (up + 1), spot.z);
        }
        Player target = null;
        for (UUID uuid : this.pending) {
            if (level.getPlayerByUUID(uuid) instanceof Player p && !p.isCreative() && !p.isSpectator()) {
                target = p;
                break;
            }
        }
        if (entity instanceof Mob mob) {
            if (data == null) {
                EventHooks.finalizeMobSpawn(mob, level, level.getCurrentDifficultyAt(getBlockPos()), MobSpawnType.TRIGGERED, null);
            }
            mob.setPersistenceRequired();
            if (target != null) {
                mob.setTarget(target);
            }
        }
        level.addFreshEntityWithPassengers(entity);
        level.sendParticles(ParticleTypes.SOUL, spot.x, spot.y + 0.3, spot.z, 14, 0.5, 0.3, 0.5, 0.03);
        level.sendParticles(ParticleTypes.LARGE_SMOKE, spot.x, spot.y + 0.2, spot.z, 10, 0.6, 0.2, 0.6, 0.01);
        level.playSound(null, spot.x, spot.y, spot.z, ModSounds.SARCOPHAGUS_AWAKEN.get(), SoundSource.HOSTILE, 1.0F, 0.8F);
        level.gameEvent(entity, GameEvent.ENTITY_PLACE, spot);
        // nobody gets the inventory thrown in their face while the dead are up; the lid stays open for a while
        this.pending.clear();
        this.linger = LINGER_AFTER_SLEEPER;
    }

    // --- container ---

    @Override
    public int getContainerSize() {
        return this.items.size();
    }

    @Override
    protected NonNullList<ItemStack> getItems() {
        return this.items;
    }

    @Override
    protected void setItems(NonNullList<ItemStack> items) {
        this.items = items;
    }

    @Override
    protected Component getDefaultName() {
        return getBlockState().getBlock().getName();
    }

    /**
     * Whether this sarcophagus holds (or will hold) everyone's own loot, so only a sneaking player may break it, like
     * Lootr's containers. Never without Lootr: then it breaks like any vanilla container.
     */
    public boolean isGuarded() {
        if (this.level != null && this.level.isClientSide) {
            return this.guardedOnClient;
        }
        return LootrCompat.isLoaded() && (this.personal != null || getLootTable() != null || this.natural);
    }

    /** With Lootr, each player sees their own roll of the loot table; the shared inventory then stays empty. */
    @Nullable
    @Override
    public AbstractContainerMenu createMenu(int id, Inventory inventory, Player player) {
        // one already split per player stays split, even if Lootr is removed later: nobody loses what they had
        if (this.personal != null || LootrCompat.isLoaded() && getLootTable() != null) {
            if (this.personal == null) {
                this.personal = new PersonalLoot(getLootTable(), getLootTableSeed());
                setLootTable(null);
                setChanged();
            }
            if (!canOpen(player)) {
                return null;
            }
            PersonalLoot.Inventory own = this.personal.of(player, this, this.items.size());
            return this.items.size() >= 54 ? ChestMenu.sixRows(id, inventory, own) : ChestMenu.threeRows(id, inventory, own);
        }
        return super.createMenu(id, inventory, player);
    }

    @Override
    protected AbstractContainerMenu createMenu(int id, Inventory inventory) {
        return this.items.size() >= 54 ? ChestMenu.sixRows(id, inventory, this) : ChestMenu.threeRows(id, inventory, this);
    }

    @Override
    public void startOpen(Player player) {
        if (!this.remove && !player.isSpectator() && this.level != null) {
            this.openers.incrementOpeners(player, this.level, getBlockPos(), getBlockState());
        }
    }

    @Override
    public void stopOpen(Player player) {
        if (!this.remove && !player.isSpectator() && this.level != null) {
            this.openers.decrementOpeners(player, this.level, getBlockPos(), getBlockState());
        }
    }

    void recheckOpen() {
        if (!this.remove && this.level != null) {
            this.openers.recheckOpeners(this.level, getBlockPos(), getBlockState());
        }
    }

    // --- saving and syncing ---

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.items = NonNullList.withSize(getContainerSize(), ItemStack.EMPTY);
        if (!tryLoadLootTable(tag)) {
            ContainerHelper.loadAllItems(tag, this.items, registries);
        }
        this.inscription.load(tag);
        this.candles.load(tag);
        loadLid(tag);
        this.sleeper = tag.contains("Sleeper", Tag.TAG_STRING) ? tag.getString("Sleeper") : null;
        this.sleeperData = tag.contains("Sleeper", Tag.TAG_COMPOUND) ? tag.getCompound("Sleeper") : null;
        this.natural = tag.getBoolean("Natural");
        this.personal = PersonalLoot.load(tag, this, this.items.size(), registries);
    }

    private void loadLid(CompoundTag tag) {
        this.progress = Mth.clamp(tag.getFloat("Lid"), 0.0F, 1.0F);
        this.prevProgress = this.progress;
        this.opening = tag.getBoolean("LidOpening");
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        if (!trySaveLootTable(tag)) {
            ContainerHelper.saveAllItems(tag, this.items, registries);
        }
        this.inscription.save(tag);
        this.candles.save(tag);
        saveLid(tag);
        if (this.sleeperData != null) {
            tag.put("Sleeper", this.sleeperData);
        } else if (this.sleeper != null) {
            tag.putString("Sleeper", this.sleeper);
        }
        if (this.natural) {
            tag.putBoolean("Natural", true);
        }
        if (this.personal != null) {
            this.personal.save(tag, registries);
        }
    }

    private void saveLid(CompoundTag tag) {
        if (this.progress > 0.0F || this.opening) {
            tag.putFloat("Lid", this.progress);
            tag.putBoolean("LidOpening", this.opening);
        }
    }

    /** Clients need the epitaph, the candles and where the lid is; never the contents or what sleeps inside. */
    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        this.inscription.saveForClient(tag);
        this.candles.save(tag);
        saveLid(tag);
        if (isGuarded()) {
            tag.putBoolean("Guarded", true);
        }
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        this.inscription.load(tag);
        this.candles.load(tag);
        this.guardedOnClient = tag.getBoolean("Guarded");
        loadLid(tag);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        CompoundTag tag = packet.getTag();
        this.inscription.load(tag);
        this.candles.load(tag);
        this.guardedOnClient = tag.getBoolean("Guarded");
        // the lid runs on its own on the client; only a fresh view of it (chunk load) takes the server's position
        if (this.progress == 0.0F && !this.opening) {
            loadLid(tag);
        }
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
