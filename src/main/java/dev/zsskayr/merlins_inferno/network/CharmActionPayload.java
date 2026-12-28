package dev.zsskayr.merlins_inferno.network;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.wyvern.GaleFanItem;
import dev.zsskayr.merlins_inferno.item.wyvern.MossMantleItem;
import dev.zsskayr.merlins_inferno.item.wyvern.VerdantVineItem;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;

/** What a player's keys and moves ask of the things made of a wyvern. The place is the vine's anchor, and nothing otherwise. */
public record CharmActionPayload(int action, double x, double y, double z) implements CustomPacketPayload {
    public static final int JUMP = 0, VANISH = 1, ROOTS = 2, SWING = 3, PULL = 4, RELEASE = 5;
    public static final Type<CharmActionPayload> TYPE = new Type<>(ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "charm_action"));
    public static final StreamCodec<ByteBuf, CharmActionPayload> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, CharmActionPayload::action,
            ByteBufCodecs.DOUBLE, CharmActionPayload::x, ByteBufCodecs.DOUBLE, CharmActionPayload::y, ByteBufCodecs.DOUBLE, CharmActionPayload::z, CharmActionPayload::new);
    @Override public Type<CharmActionPayload> type() { return TYPE; }

    public static CharmActionPayload of(int action) { return new CharmActionPayload(action, 0, 0, 0); }
    public static CharmActionPayload at(int action, Vec3 place) { return new CharmActionPayload(action, place.x, place.y, place.z); }

    static void handle(CharmActionPayload told, ServerPlayer player) {
        switch (told.action) {
            case JUMP -> {
                for (InteractionHand hand : InteractionHand.values()) {
                    ItemStack stack = player.getItemInHand(hand);
                    if (!GaleFanItem.canJump(player, stack) || player.onGround()) continue;
                    GaleFanItem.jumped(player, stack);
                    break;
                }
            }
            case VANISH -> MossMantleItem.vanishKey(player);
            case ROOTS -> MossMantleItem.rootsKey(player);
            case SWING, PULL -> VerdantVineItem.latch(player, new Vec3(told.x, told.y, told.z), told.action == PULL);
            case RELEASE -> VerdantVineItem.release(player);
            default -> {}
        }
    }
}
