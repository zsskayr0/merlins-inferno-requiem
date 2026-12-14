package dev.zsskayr.merlins_inferno.block.tomb;

import net.minecraft.core.BlockPos;
import net.minecraft.core.HolderLookup;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.Connection;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;

import dev.zsskayr.merlins_inferno.registry.ModBlockEntityTypes;

/** The epitaph and candles of a tomb, kept in its origin cell. It never ticks. */
public class TombBlockEntity extends BlockEntity implements EpitaphHolder, CandleHolder {
    private final Inscription inscription = new Inscription();
    private final CandleSockets candles = new CandleSockets();

    public TombBlockEntity(BlockPos pos, BlockState state) {
        super(ModBlockEntityTypes.TOMB.get(), pos, state);
    }

    @Override
    public Inscription inscription() {
        return this.inscription;
    }

    @Override
    public CandleSockets candles() {
        return this.candles;
    }

    @Override
    public void onLoad() {
        super.onLoad();
        if (this.level != null && !this.level.isClientSide && this.inscription.resolvePool(getBlockPos())) {
            setChanged();
        }
    }

    @Override
    protected void loadAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.loadAdditional(tag, registries);
        this.inscription.load(tag);
        this.candles.load(tag);
    }

    @Override
    protected void saveAdditional(CompoundTag tag, HolderLookup.Provider registries) {
        super.saveAdditional(tag, registries);
        this.inscription.save(tag);
        this.candles.save(tag);
    }

    @Override
    public CompoundTag getUpdateTag(HolderLookup.Provider registries) {
        CompoundTag tag = new CompoundTag();
        this.inscription.saveForClient(tag);
        this.candles.save(tag);
        return tag;
    }

    @Override
    public void handleUpdateTag(CompoundTag tag, HolderLookup.Provider registries) {
        this.inscription.load(tag);
        this.candles.load(tag);
    }

    @Override
    public void onDataPacket(Connection connection, ClientboundBlockEntityDataPacket packet, HolderLookup.Provider registries) {
        this.inscription.load(packet.getTag());
        this.candles.load(packet.getTag());
    }

    @Override
    public Packet<ClientGamePacketListener> getUpdatePacket() {
        return ClientboundBlockEntityDataPacket.create(this);
    }
}
