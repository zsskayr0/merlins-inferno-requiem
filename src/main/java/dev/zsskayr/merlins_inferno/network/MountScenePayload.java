package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.scene.Breed;
import java.util.List;
import java.util.function.Consumer;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;

/**
 * Two mounts are at something together: whom, how many ticks into it they are, less than 0 before it begins, and all of it as it was written
 * down. With nothing in {@code take}, the one of that number is over.
 */
public record MountScenePayload(int number, int elapsed, List<Who> who, byte[] take) implements CustomPacketPayload {
    /** One of them, and the body it is in: the other may not be there to ask. */
    public record Who(int entity, Breed breed, boolean female, double days, double size) {
        private static Who read(FriendlyByteBuf buf) { return new Who(buf.readVarInt(), Breed.of(buf.readUtf(32)), buf.readBoolean(), buf.readDouble(), buf.readDouble()); }
        private void write(FriendlyByteBuf buf) {
            buf.writeVarInt(entity);
            buf.writeUtf(breed.id(), 32);
            buf.writeBoolean(female);
            buf.writeDouble(days);
            buf.writeDouble(size);
        }
    }
    /** Bytes; a scene is a fiftieth of that. */
    private static final int MOST = 900_000;
    public static final Type<MountScenePayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "mount_scene"));
    public static final StreamCodec<FriendlyByteBuf, MountScenePayload> CODEC = StreamCodec.of((buf, p) -> {
        buf.writeVarInt(p.number);
        buf.writeInt(p.elapsed);
        buf.writeByteArray(p.take);
        if (!p.over()) for (Who one : p.who) one.write(buf);
    }, buf -> {
        int number = buf.readVarInt(), elapsed = buf.readInt();
        byte[] take = buf.readByteArray(MOST);
        return new MountScenePayload(number, elapsed, take.length == 0 ? List.of() : List.of(Who.read(buf), Who.read(buf)), take);
    });
    @Override public Type<MountScenePayload> type() { return TYPE; }

    public static MountScenePayload over(int number) { return new MountScenePayload(number, 0, List.of(), new byte[0]); }
    public boolean over() { return take.length == 0; }

    /** Client: whoever draws them. */
    public static Consumer<MountScenePayload> reader = told -> {};
}
