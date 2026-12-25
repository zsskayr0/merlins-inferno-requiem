package dev.zsskayr.merlins_inferno.entity.creature;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernRoster;
import dev.zsskayr.merlins_inferno.network.PartyPayload;
import java.util.List;
import java.util.Map;
import java.util.WeakHashMap;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.OwnableEntity;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * All of a player's mounts that are about, whatever their kind, among themselves: the player is none of them, and only rides one
 * to command the others. An order given from the saddle reaches every one near enough to hear it; those of the ridden one's own
 * kind that go on foot keep to it as a pack. Whoever rides one is told of the others twice a second, for their cards; one who
 * does not, only of the wyverns that follow or guard, to see in the air how far they are.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class Party {
    /** Blocks an order carries to one on foot, and to a wyvern, which flies further from its owner's side. */
    private static final int WALKS = 30, FLIES = 96;
    /** Blocks round itself, and round its owner, that one on guard watches; and how near them it has to be to watch there. */
    private static final double WATCHES = 24, BESIDE = 48;
    /** Who has been told of any, and is to be told once there are none. */
    private static final Map<ServerPlayer, Boolean> TOLD = new WeakHashMap<>();

    private Party() {}

    public static boolean hears(CreatureMount one, Entity from) { return !one.ridden() && one.distanceTo(from) <= (one instanceof WyvernEntity ? FLIES : WALKS); }

    /** The others of this owner that are loaded where they are, the last one of use first. */
    public static List<CreatureMount> of(ServerPlayer owner) {
        return WyvernRoster.get(owner.server).owned(owner.getUUID()).stream().map(entry -> owner.serverLevel().getEntity(entry.id))
                .filter(CreatureMount.class::isInstance).map(CreatureMount.class::cast)
                .filter(one -> one.isAlive() && one != owner.getVehicle() && one.owned() && owner.getUUID().equals(one.getOwnerUUID())).toList();
    }

    /** Blocks from its home that one watching it goes out after what is hostile. */
    private static final double PATROL = 32;

    /**
     * What one watching its home goes out for: the nearest hostile mob about it. Not what would blow the house up, not what
     * leaves others alone until it is provoked, and not one that was given a name.
     */
    public static Mob prowler(CreatureMount guard, java.util.function.Predicate<Mob> mayFight) {
        if (!guard.guardsHome()) return null;
        var middle = net.minecraft.world.phys.Vec3.atBottomCenterOf(guard.home().pos());
        var about = new net.minecraft.world.phys.AABB(middle, middle).inflate(PATROL, 12, PATROL);
        return guard.level().getEntitiesOfClass(Mob.class, about, one -> one instanceof net.minecraft.world.entity.monster.Enemy && one.isAlive()
                        && !(one instanceof net.minecraft.world.entity.monster.Creeper) && !one.hasCustomName()
                        && !(one instanceof net.minecraft.world.entity.NeutralMob && one.getTarget() == null)
                        && !(one instanceof OwnableEntity pet && pet.getOwnerUUID() != null)
                        && guard.hasLineOfSight(one) && mayFight.test(one))
                .stream().min(java.util.Comparator.comparingDouble(guard::distanceToSqr)).orElse(null);
    }

    /**
     * What one on guard goes for before it is touched: a mob that is after its owner, after itself or after any other of
     * their mounts, and that it may fight. Those after the owner come first, then the nearest.
     */
    public static Mob threat(CreatureMount guard, LivingEntity owner, java.util.function.Predicate<Mob> mayFight) {
        if (!(owner instanceof ServerPlayer player) || player.level() != guard.level()) return null;
        boolean home = guard.guardsHome(); // by the house it leaves a creeper be
        var ours = new java.util.HashSet<Entity>(of(player));
        ours.add(player);
        ours.add(guard);
        if (player.getVehicle() != null) ours.add(player.getVehicle());
        java.util.function.Predicate<Mob> after = one -> one.isAlive() && !ours.contains(one) && ours.contains(one.getTarget())
                && !(one instanceof OwnableEntity pet && pet.getOwnerUUID() != null)
                && !(home && one instanceof net.minecraft.world.entity.monster.Creeper)
                && (guard.hasLineOfSight(one) || player.hasLineOfSight(one)) && mayFight.test(one);
        var found = new java.util.ArrayList<>(guard.level().getEntitiesOfClass(Mob.class, guard.getBoundingBox().inflate(WATCHES), after));
        if (guard.distanceTo(player) <= BESIDE) found.addAll(guard.level().getEntitiesOfClass(Mob.class, player.getBoundingBox().inflate(WATCHES), after));
        return found.stream().min(java.util.Comparator.<Mob>comparingInt(one -> one.getTarget() == player ? 0 : 1)
                .thenComparingDouble(guard::distanceToSqr)).orElse(null);
    }

    public static void order(ServerPlayer owner, CreatureMount leader, Order order) {
        leader.takeLead();
        for (CreatureMount one : of(owner)) if (hears(one, leader)) one.partyOrder(order, leader);
        tell(owner);
    }

    @SubscribeEvent static void tick(ServerTickEvent.Post event) {
        if (event.getServer().getTickCount() % 10 == 0) for (ServerPlayer owner : event.getServer().getPlayerList().getPlayers()) tell(owner);
    }

    /** One that was called has come: it follows, and keeps to the one its owner rides as the others do. */
    public static void join(ServerPlayer owner, CreatureMount one) {
        if (owner.getVehicle() instanceof CreatureMount ridden && ridden != one && ridden.steeredBy(owner)) {
            ridden.takeLead();
            one.partyOrder(Order.FOLLOW, ridden);
        } else one.setOrder(Order.FOLLOW);
    }

    public static void tell(ServerPlayer owner) {
        CreatureMount leads = owner.getVehicle() instanceof CreatureMount ridden && ridden.steeredBy(owner) ? ridden : null;
        Entity from = leads != null ? leads : owner;
        var entries = leads == null && owner.isPassenger() ? List.<PartyPayload.Entry>of() : of(owner).stream()
                .filter(one -> {
                    boolean along = one.activeOrder() == Order.FOLLOW || one.activeOrder() == Order.GUARD;
                    return leads == null ? along && one instanceof WyvernEntity && !one.ridden() : along || one.inPack() || hears(one, leads);
                })
                .map(one -> {
                    CreatureMount head = one.packLeader();
                    return new PartyPayload.Entry(one.getUUID(), one.hasCustomName() ? one.getCustomName().getString() : "", one.callCoat(), one.activeOrder(),
                            one.distanceTo(from), one.getHealth(), one.getMaxHealth(), leads != null && one.inPack(), leads != null && hears(one, leads), head == null || head == from ? "" : head.getDisplayName().getString());
                }).toList();
        if (entries.isEmpty() && TOLD.remove(owner) == null) return;
        if (!entries.isEmpty()) TOLD.put(owner, true);
        PacketDistributor.sendToPlayer(owner, new PartyPayload(entries));
    }
}
