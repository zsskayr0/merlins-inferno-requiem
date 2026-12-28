package dev.zsskayr.merlins_inferno.nest;

import dev.zsskayr.merlins_inferno.entity.wyvern.NestBrood;
import dev.zsskayr.merlins_inferno.entity.wyvern.NestFamily;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.registry.ModEntityTypes;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.core.component.DataComponentMap;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtOps;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** What is in a planted egg, and how it comes along: it only does where it would have been laid, and keeps what it has elsewhere. */
public class WyvernEggBlockEntity extends BlockEntity {
    private static final int LOOKS_EVERY = 40;
    /** How near whoever planted it must be for it to come out; it waits for them. */
    private static final double NEAR = 16;
    /** How near they are when it leans to them. */
    private static final double BY = 12;

    private EggData data;
    private long seen = -1;
    private double speed;
    /** Ticks since it began to hatch, or -1; whether the one inside is out; and which way its keeper is, if they are by. */
    private int birth = -1;
    private boolean out, near;
    private float front;
    private double toldDay = -1;
    private boolean toldRight;
    private EggSigns signs;

    public WyvernEggBlockEntity(BlockPos pos, BlockState state) {
        super(NestContent.EGG_ENTITY.get(), pos, state);
        data = EggData.plain(species());
    }
    /** What there is to be told of it to one who looks. Server only. */
    public EggPage page(net.minecraft.server.level.ServerPlayer to) {
        EggPage.State state = speed <= 0 ? NestBlockEntity.wants(level, worldPosition, species()) : data.ready() ? EggPage.State.READY : EggPage.State.WARMS;
        java.util.UUID keeper = data.keeper().orElse(null);
        String name = keeper == null || to.server.getProfileCache() == null ? "" : to.server.getProfileCache().get(keeper).map(com.mojang.authlib.GameProfile::getName).orElse("");
        return new EggPage((float) day(), EggPage.minutes(data.warmth(), speed), state,
                data.line().map(line -> dev.zsskayr.merlins_inferno.entity.creature.ties.LineagePage.parents(to.server, line.mother(), line.father(), keeper)).orElse(java.util.List.of()), name, to.getUUID().equals(keeper));
    }
    /** The middle of it, where it lies. */
    public Vec3 middle() {
        double top = java.util.Arrays.stream(EggShape.BOXES.get(species())).mapToInt(b -> b[1]).max().orElse(16) / 16.0;
        return worldPosition.getBottomCenter().add(0, top / 2 - (level != null && WyvernEggBlock.inNest(level, worldPosition) ? WyvernEggBlock.SUNK : 0), 0);
    }
    public WyvernSpecies species() { return ((WyvernEggBlock) getBlockState().getBlock()).species; }
    public EggData data() { return data; }
    /** On a client: what it shows of itself. */
    public EggSigns signs() {
        if (signs == null) signs = new EggSigns(species(), data.seed() ^ worldPosition.hashCode());
        return signs;
    }
    /** Seconds since it began to hatch, or -1; both sides know. */
    private double hatching() { return level != null && level.isClientSide ? signs().birth(0) : birth < 0 ? -1 : birth / 20.0; }
    public boolean hatches() { return hatching() >= 0; }
    /** Whether the shell has begun to open: there is nothing left to touch. */
    public boolean opened() { return hatching() >= EggBirth.opens(species()); }
    /** Whether only what is left of it lies there. */
    public boolean over() { return hatching() >= EggBirth.LONG; }
    void set(EggData data) {
        this.data = data;
        setChanged();
    }
    void plantedBy(Player player) {
        set(data.keptBy(player.getUUID()));
    }

    void tick(ServerLevel level) {
        if (birth >= 0) {
            hatch(level);
            return;
        }
        long now = level.getGameTime();
        if (seen >= 0 && (now + worldPosition.hashCode()) % LOOKS_EVERY != 0) return;
        if (seen < 0) set(data.planted(GlobalPos.of(level.dimension(), worldPosition)));
        // while nobody was about it went on as it was when they left
        else if (speed > 0 && now > seen) data = data.warmed(Math.round((now - seen) * speed));
        seen = now;
        // of those in a wild nest one at a time is kept warm, and the others are as they were laid
        speed = data.waits() ? NestFamily.warms(level, worldPosition) ? NestBrood.WARMTH : 0 : EggPlaces.speed(level, worldPosition, species());
        Player keeper = keeper(level);
        double off = keeper == null ? Double.MAX_VALUE : Math.sqrt(keeper.distanceToSqr(worldPosition.getCenter()));
        boolean by = off < BY;
        float to = keeper == null ? front : towards(keeper.position());
        boolean moved = by && Math.abs(Math.IEEEremainder(to - front, 2 * Math.PI)) > .15;
        if (by != near || moved || speed > 0 != toldRight || Math.abs(day() - toldDay) > .02) {
            near = by;
            if (by) front = to;
            tell(level);
        }
        setChanged();
        if (data.ready() && speed > 0 && (data.keeper().isEmpty() || off < NEAR)) {
            if (keeper != null) front = to;
            begin(level);
        } else watch(level);
    }
    private GlobalPos here(ServerLevel level) { return GlobalPos.of(level.dimension(), worldPosition); }
    /** Has its keeper told once it is ready, however far off they are by then. */
    private void watch(ServerLevel level) {
        EggWatch all = EggWatch.of(level.getServer());
        if (speed <= 0 || data.keeper().isEmpty()) all.forget(here(level));
        else all.expect(here(level), data.keeper().get(), species(), level.getGameTime() + (long) Math.ceil((EggData.HATCHES - data.warmth()) / speed));
    }
    private double day() { return data.warmth() / (double) EggData.DAY; }
    private Player keeper(ServerLevel level) { return data.keeper().map(level::getPlayerByUUID).orElse(null); }
    private float towards(Vec3 at) { return (float) Math.atan2(at.x - worldPosition.getX() - .5, at.z - worldPosition.getZ() - .5); }
    private void tell(ServerLevel level) {
        toldRight = speed > 0;
        toldDay = day();
        level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 2);
    }
    private void begin(ServerLevel level) {
        birth = 0;
        // one who was told it waits for them knows why they came
        if (!EggWatch.of(level.getServer()).forget(here(level)) && keeper(level) instanceof net.minecraft.server.level.ServerPlayer keeper) EggWatch.tell(keeper, "egg_hatches", species());
        setChanged();
        tell(level);
    }
    /** For testing: so many days along, or hatching at once wherever it is. */
    public void put(double days) {
        if (birth >= 0 || !(level instanceof ServerLevel here)) return;
        set(data.at(Math.round(days * EggData.DAY)));
        tell(here);
    }
    public void hatchNow() {
        if (birth >= 0 || !(level instanceof ServerLevel here)) return;
        Player keeper = keeper(here);
        if (keeper != null) front = towards(keeper.position());
        begin(here);
    }

    /** One tick of its hatching. */
    private void hatch(ServerLevel level) {
        birth++;
        if (birth % 20 == 0) setChanged();
        double opens = EggBirth.opens(species());
        int knocks = (int) Math.round(EggBirth.KNOCKS * 20);
        // a Boreal's falls silent before it breaks
        if (birth % knocks == 1 && birth < (species() == WyvernSpecies.BOREAL ? 2.4 : opens) * 20) level.playSound(null, worldPosition, ModSounds.EGG_KNOCK.get(), SoundSource.NEUTRAL, .5F, .95F + level.random.nextFloat() * .1F);
        if (!out && birth >= opens * 20) {
            out = true;
            level.playSound(null, worldPosition, ModSounds.EGG_CRACK.get(), SoundSource.NEUTRAL, .9F, 1);
            level.playSound(null, worldPosition, opening(species()), SoundSource.NEUTRAL, .8F, 1);
            WyvernEntity young = type(species()).create(level);
            if (young != null) {
                young.hatches(data.colours(species()), data.female(level.random), data.keeper().orElse(null));
                data.line().ifPresent(young::takesAfter);
                if (data.waits()) NestFamily.born(level, worldPosition, young);
                front = young.rises(worldPosition, WyvernEggBlock.inNest(level, worldPosition), front, keeper(level), birth);
                level.addFreshEntity(young);
            }
            setChanged();
            tell(level);
        }
        if (birth == Math.round(EggBirth.open(species()) * 20) && species() == WyvernSpecies.SOLSTICE) level.playSound(null, worldPosition, ModSounds.EGG_COOL.get(), SoundSource.NEUTRAL, .5F, 1);
        if (birth >= EggBirth.GONE * 20) level.setBlock(worldPosition, level.getFluidState(worldPosition).createLegacyBlock(), 3);
    }
    private static SoundEvent opening(WyvernSpecies species) {
        return (switch (species) {
            case SOLSTICE -> ModSounds.EGG_OPEN_SOLSTICE;
            case TEMPEST -> ModSounds.EGG_OPEN_TEMPEST;
            case VERDANT -> ModSounds.EGG_OPEN_VERDANT;
            case BOREAL -> ModSounds.EGG_OPEN_BOREAL;
        }).get();
    }
    void clientTick() { signs().tick(); }

    public static EntityType<WyvernEntity> type(WyvernSpecies species) {
        return switch (species) {
            case SOLSTICE -> ModEntityTypes.SOLSTICE_WYVERN.get();
            case TEMPEST -> ModEntityTypes.TEMPEST_WYVERN.get();
            case BOREAL -> ModEntityTypes.BOREAL_WYVERN.get();
            case VERDANT -> ModEntityTypes.VERDANT_WYVERN.get();
        };
    }
    // ---- carried over from the egg in the hand, saved, and told

    @Override protected void applyImplicitComponents(DataComponentInput input) {
        super.applyImplicitComponents(input);
        EggData given = input.get(NestContent.EGG_DATA.get());
        if (given != null) data = given;
    }
    @Override protected void collectImplicitComponents(DataComponentMap.Builder components) {
        super.collectImplicitComponents(components);
        components.set(NestContent.EGG_DATA.get(), data);
    }
    @Override protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        EggData.CODEC.encodeStart(NbtOps.INSTANCE, data).ifSuccess(t -> tag.put("Egg", t));
        tag.putLong("Seen", seen);
        tag.putDouble("Speed", speed);
        tag.putFloat("Front", front);
        if (birth >= 0) tag.putInt("Birth", birth);
        tag.putBoolean("Out", out);
    }
    @Override protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        EggData.CODEC.parse(NbtOps.INSTANCE, tag.get("Egg")).ifSuccess(d -> data = d);
        seen = tag.contains("Seen") ? tag.getLong("Seen") : -1;
        speed = tag.getDouble("Speed");
        front = tag.getFloat("Front");
        birth = tag.contains("Birth") ? tag.getInt("Birth") : -1;
        out = tag.getBoolean("Out");
        if (!tag.contains("Day")) return;
        EggSigns shown = signs();
        shown.day = tag.getFloat("Day");
        shown.right = tag.getBoolean("Right");
        shown.near = tag.getBoolean("Near");
        shown.front = front;
        shown.born(birth);
    }
    @Override public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        EggData.CODEC.encodeStart(NbtOps.INSTANCE, EggData.shell(data.coat(), data.seed())).ifSuccess(t -> tag.put("Egg", t));
        tag.putFloat("Day", (float) day());
        tag.putBoolean("Right", speed > 0);
        tag.putBoolean("Near", near);
        tag.putFloat("Front", front);
        if (birth >= 0) tag.putInt("Birth", birth);
        return tag;
    }
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
}
