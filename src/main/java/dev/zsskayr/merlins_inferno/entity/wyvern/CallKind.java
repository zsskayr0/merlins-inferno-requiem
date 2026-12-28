package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.network.OrderToldPayload;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.network.PacketDistributor;

/** What the animal behind a note is, told by its coat: a wyvern's own, or for the others the species and its coat after a stroke. */
public enum CallKind {
    HYDE(15), KRANDAL(8), COURSER(11), WYVERN(Measure.PACE);

    /** Blocks a second it makes on its way to its owner while the way is only counted. */
    public final double pace;
    private final String under;

    CallKind(double pace) {
        this.pace = pace;
        under = name().toLowerCase(java.util.Locale.ROOT);
    }

    public static CallKind of(String coat) {
        for (CallKind kind : values()) if (coat.startsWith(kind.under + "/")) return kind;
        return WYVERN;
    }
    public boolean flies() { return this == WYVERN; }
    public String coat(String its) { return under + "/" + its; }
    /** Tells the one who gave it that an order was taken, or with none that it is not trusted enough for it. */
    public static void tellOrder(Player by, Order given, CreatureMount mob) {
        tellOrder(by, given, mob.hasCustomName() ? mob.getCustomName().getString() : "", mob.callCoat(), mob.getId(), mob.getX(), mob.getZ());
    }
    static void tellOrder(Player by, Order given, String name, String coat, int entity, double x, double z) {
        if (by instanceof ServerPlayer player) PacketDistributor.sendToPlayer(player, new OrderToldPayload(given, name, coat, entity, x, z));
    }
    /** The name of its mark, and what it is called when it has no name of its own. */
    public static String symbol(String coat) { return of(coat).flies() ? WyvernCoat.byId(coat).species.id() : of(coat).under; }
    public static String nameKey(String coat) { return of(coat).flies() ? WyvernCoat.byId(coat).species.nameKey() : "entity.merlins_inferno." + of(coat).under; }
}
