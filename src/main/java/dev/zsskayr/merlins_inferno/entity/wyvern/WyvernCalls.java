package dev.zsskayr.merlins_inferno.entity.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureMount;
import dev.zsskayr.merlins_inferno.entity.creature.Party;
import dev.zsskayr.merlins_inferno.vessel.VesselCreature;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernRoster.Entry;
import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import dev.zsskayr.merlins_inferno.network.HomewardPayload;
import dev.zsskayr.merlins_inferno.network.WyvernComingPayload;
import dev.zsskayr.merlins_inferno.network.WyvernComingPayload.Said;
import dev.zsskayr.merlins_inferno.network.WyvernListPayload;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.level.TicketType;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.Mth;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.levelgen.Heightmap;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;
import net.neoforged.neoforge.network.PacketDistributor;

/**
 * A mount comes when it is called: from Friends on while it is near enough to simply fly over, a Loyal one from however far
 * in the same dimension, and only a Bonded one takes its owner out of the air. From further than it can fly over, the way is only counted, at the pace it flies: the land it is on is loaded at the end of it, for as long as it
 * takes to bring the animal to the edge of what is alive around its owner, and it flies the rest. A Hyde and a Krandal come
 * under the same rules on their own feet: they are stood on the ground a short run away, and need no sky for it.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class WyvernCalls {
    private static final TicketType<UUID> TICKET = TicketType.create("merlins_inferno_wyvern", UUID::compareTo, 100);
    /** Chunks around it that are loaded with it: the nine it is in the middle of are alive. */
    private static final int REACH = 3;
    /** How far from its owner one can be and still have its land kept, in blocks. */
    static final double KEPT = 2000;
    /** Where it comes into sight: blocks away, and over the highest ground on the way in. */
    private static final org.slf4j.Logger LOGGER = com.mojang.logging.LogUtils.getLogger();
    private static final double NEAREST = 40, FURTHEST = 128, OVER = 38;
    private static final double SPEED = 40, CLOSE = 72;
    /** How far behind an owner it missed it turns up, at least fifty blocks however it is measured, and how many ticks it bears it after that. */
    private static final double BESIDE = 56;
    private static final int RESTS = 600;
    /** How far away one that does not fly is stood when it comes, nearer where there is no ground that far off; and how many times that is tried. */
    /** Blocks a guard may be behind its owner before the land under it is kept alive for it to come after them. */
    private static final int GUARD_REACH = 16;
    private static final double[] RUN = {44, 30, 20, 12}, MISSED_IT = {BESIDE, 68, 80}, CLOSER = {16, 10, 6};
    private static final int TRIES = 40;
    /** How near anyone is to one on its way home for it not to be gone before their eyes. */
    private static final double WATCHED = 160;

    /** Blocks away at which nobody has to be told any more that it is coming. */
    private static final double THERE = 24;
    /** The one each player is being told about while it is on its way to them. */
    private static final Map<UUID, UUID> AWAITED = new HashMap<>();

    /** Who has been told of any on their way home, and is to be told once there are none. */
    private static final java.util.Set<ServerPlayer> SEES_OFF = java.util.Collections.newSetFromMap(new java.util.WeakHashMap<>());

    private WyvernCalls() {}

    // ---- its owner's say

    /** Calls one of a player's, or the last one that was of use when none is named. Once it has come it follows them, as one of their party. */
    public static void call(ServerPlayer player, UUID which) {
        if (!player.isAlive() || player.isSpectator()) return;
        WyvernRoster roster = WyvernRoster.get(player.server);
        Entry entry = pick(roster.answering(player.getUUID()), player, which);
        if (entry == null) {
            refuse(player, Said.NONE, null);
            return;
        }
        if (player.getVehicle() != null && player.getVehicle().getUUID().equals(entry.id)) return;
        if (!entry.dimension.equals(player.level().dimension())) {
            refuse(player, Said.ELSEWHERE, entry);
            return;
        }
        if (entry.kind().flies() && player.level().dimensionType().hasCeiling()) {
            refuse(player, Said.NO_SKY, entry);
            return;
        }
        CreatureMount mob = found(player.serverLevel(), entry);
        if (!hears(entry, mob, player)) {
            refuse(player, Said.FAR, entry);
            return;
        }
        if (entry.down) {
            refuse(player, Said.FALLEN, entry);
            return;
        }
        if (mob != null) entry.pos = mob.blockPosition();
        if (!entry.called) {
            entry.call();
            if (mob != null && near(mob, player)) {
                entry.called = false;
                mob.note.heed();
                Party.join(player, mob);
                mob.summon();
            }
        }
        entry.joins = false;
        roster.setDirty();
        await(player, entry);
    }
    /**
     * An order from however far in the same dimension. One that is out of the loaded land takes it once it is back in it; told
     * to follow, it comes as if called, but to go with its owner and not to take them on its back.
     */
    public static void order(ServerPlayer player, UUID which, int choice) {
        Order next = WyvernBehaviour.order(choice);
        WyvernRoster roster = WyvernRoster.get(player.server);
        Entry entry = roster.of(which);
        if (next == null || !player.isAlive() || player.isSpectator() || entry == null || !entry.owner.equals(player.getUUID()) || !entry.answers()) return;
        if (!entry.dimension.equals(player.level().dimension())) {
            refuse(player, Said.ELSEWHERE, entry);
            return;
        }
        CreatureMount mob = found(player.serverLevel(), entry);
        if (mob != null && !mob.isAlive()) return;
        if (!hears(entry, mob, player)) {
            refuse(player, Said.FAR, entry);
            return;
        }
        if (entry.down) {
            refuse(player, Said.FALLEN, entry);
            return;
        }
        if (next != Order.FOLLOW && entry.called) end(roster, entry);
        entry.homeward = false;
        entry.ordered = mob == null ? next : null;
        entry.idle = 0;
        roster.setDirty();
        if (mob != null) {
            entry.pos = mob.blockPosition();
            mob.command(next, player);
        } else CallKind.tellOrder(player, next, entry.name, entry.coat, -1, entry.pos.getX() + .5, entry.pos.getZ() + .5);
        if (next != Order.FOLLOW || mob != null && (mob.ridden() || near(mob, player)) || entry.kind().flies() && player.level().dimensionType().hasCeiling()) return;
        if (!entry.called) entry.call();
        entry.joins = true;
        await(player, entry);
    }
    /**
     * Sends one of a player's to the home they gave it, or all that follow them when none is named. It goes there itself while
     * there is anyone to see it; the rest of the way is counted, at its own pace. One without a home stays as it was.
     */
    public static void home(ServerPlayer player, UUID which) {
        if (!player.isAlive() || player.isSpectator()) return;
        WyvernRoster roster = WyvernRoster.get(player.server);
        List<Component> sent = new ArrayList<>(), homeless = new ArrayList<>(), elsewhere = new ArrayList<>();
        for (Entry entry : roster.owned(player.getUUID())) {
            if (which != null && !entry.id.equals(which) || !entry.dimension.equals(player.level().dimension())) continue;
            CreatureMount mob = found(player.serverLevel(), entry);
            if (entry.down && which != null) refuse(player, Said.FALLEN, entry);
            if (entry.down || mob != null && (mob.ridden() || !mob.isAlive())) continue;
            if (which == null && entry.order() != Order.FOLLOW && (mob == null || !mob.inPack())) continue;
            if (!hears(entry, mob, player) && (mob == null || !mob.canReceiveOrder(player))) {
                if (which != null) refuse(player, Said.FAR, entry);
                continue;
            }
            Component name = entry.name.isEmpty() ? Component.translatable(CallKind.nameKey(entry.coat)) : Component.literal(entry.name);
            if (mob != null) {
                entry.pos = mob.blockPosition();
                entry.home = mob.home();
            }
            if (!entry.homed()) {
                (entry.home == null ? homeless : elsewhere).add(name);
                continue;
            }
            entry.leave();
            entry.ordered = mob == null ? Order.WANDER : null;
            if (mob != null) mob.sendHome();
            roster.setDirty();
            sent.add(name);
        }
        var said = Component.empty();
        told(said, "sent_home", sent);
        told(said, "no_home", homeless);
        told(said, "home_elsewhere", elsewhere);
        if (said.getSiblings().isEmpty() && which == null) said.append(Component.translatable("message.merlins_inferno.wyvern.none_follow"));
        if (!said.getSiblings().isEmpty()) player.displayClientMessage(said, true);
        if (!sent.isEmpty()) seesOff(player, roster);
    }
    private static void told(net.minecraft.network.chat.MutableComponent said, String what, List<Component> names) {
        if (names.isEmpty()) return;
        if (!said.getSiblings().isEmpty()) said.append("   ");
        said.append(Component.translatable("message.merlins_inferno.wyvern." + what, net.minecraft.network.chat.ComponentUtils.formatList(names, Component.literal(", "))));
    }
    /** A second of the way home; at the end of it, it is stood there unless it has come by itself or is still in somebody's sight. */
    private static void homewards(MinecraftServer server, WyvernRoster roster, Entry entry, ServerPlayer owner) {
        ServerLevel level = server.getLevel(entry.dimension);
        CreatureMount mob = level == null ? null : found(level, entry);
        if (mob != null) mob.note.heed();
        // there already, or told something else since
        if (level == null || entry.down || !entry.homed() || entry.order() != Order.WANDER || mob != null && (mob.ridden() || !mob.isAlive() || !mob.homing())) {
            entry.homeward = false;
            roster.setDirty();
            return;
        }
        BlockPos home = entry.home.pos();
        double x = home.getX() + .5, z = home.getZ() + .5;
        entry.advance(x, z, entry.kind().pace);
        roster.setDirty();
        if (entry.left(x, z) > 0 || mob != null && level.hasNearbyAlivePlayer(mob.getX(), mob.getY(), mob.getZ(), WATCHED)) return;
        level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(home), REACH, entry.id);
        if (!level.isPositionEntityTicking(home)) return;
        if (mob == null) {
            ChunkPos last = new ChunkPos(entry.pos);
            level.getChunkSource().addRegionTicket(TICKET, last, REACH, entry.id);
            if (!entry.gone(20, level.areEntitiesLoaded(last.toLong()))) return;
            mob = remake(level, entry, Vec3.atBottomCenterOf(home));
            if (mob == null) {
                entry.homeward = false;
                refuse(owner, Said.LOST, entry);
                return;
            }
        }
        Vec3 to = null;
        for (BlockPos at : BlockPos.withinManhattan(home.below(), 3, 3, 3)) if ((to = foot(level, mob, at)) != null) break;
        if (to == null) to = Vec3.atBottomCenterOf(home); // it stood there when it was made its home
        mob.stand(to.x, to.y, to.z);
        mob.sendHome();
        entry.homeward = false;
        entry.sought = entry.missed = 0;
    }
    /** Whether the land around one of a player's is to be kept loaded. */
    public static void keep(ServerPlayer player, UUID which, boolean keeps) {
        WyvernRoster roster = WyvernRoster.get(player.server);
        Entry entry = roster.of(which);
        if (entry == null || !entry.owner.equals(player.getUUID()) || !entry.mayStay()) return;
        if (keeps && !entry.keeps && roster.answering(entry.owner).stream().filter(e -> e.keeps).count() >= WyvernRoster.KEPT_MOST) return;
        entry.keeps = keeps;
        entry.idle = 0;
        roster.setDirty();
    }
    /** The one on its way is not to come after all: it never left where it was. */
    public static void cancel(ServerPlayer player, UUID which) {
        WyvernRoster roster = WyvernRoster.get(player.server);
        Entry entry = roster.of(which);
        if (entry != null && entry.called && entry.owner.equals(player.getUUID())) end(roster, entry);
    }
    /** All that answer a player, as they are now. */
    public static List<WyvernListPayload.Card> cards(ServerPlayer player) {
        return WyvernRoster.get(player.server).answering(player.getUUID()).stream().map(e -> {
            ServerLevel level = player.server.getLevel(e.dimension);
            CreatureMount mob = e.called || level == null ? null : found(level, e);
            boolean way = e.called || e.homeward && mob == null;
            double x = way ? e.wayX : mob != null ? mob.getX() : e.pos.getX() + .5, z = way ? e.wayZ : mob != null ? mob.getZ() : e.pos.getZ() + .5;
            return new WyvernListPayload.Card(e.id, e.name, e.coat, e.female, e.dimension, x, z, e.called, e.keeps, e.order(),
                    hears(e, mob, player), e.mayStay(), e.homed(), e.homeward);
        }).toList();
    }
    private static Entry pick(List<Entry> all, ServerPlayer player, UUID which) {
        if (which != null) return all.stream().filter(e -> e.id.equals(which)).findFirst().orElse(null);
        // one that hears before one that does not, and one in this dimension before one that is not
        var here = all.stream().filter(e -> e.dimension.equals(player.level().dimension())).toList();
        return here.stream().filter(e -> hears(e, found(player.serverLevel(), e), player)).findFirst()
                .orElse(!here.isEmpty() ? here.getFirst() : all.isEmpty() ? null : all.getFirst());
    }

    // ---- what its owner is told

    private static void refuse(ServerPlayer player, Said why, Entry entry) {
        PacketDistributor.sendToPlayer(player, entry == null ? WyvernComingPayload.of(why, null, "", "", -1) : WyvernComingPayload.of(why, entry.id, entry.name, entry.coat, -1));
    }
    /** From now on its owner is told how far it still has to go. */
    private static void await(ServerPlayer owner, Entry entry) {
        AWAITED.put(owner.getUUID(), entry.id);
        tell(owner, entry, true);
    }
    /** How far it still has to go, or false when it is there or not coming any more. */
    private static boolean tell(ServerPlayer owner, Entry entry, boolean first) {
        if (entry == null) return false;
        CreatureMount mob = found(owner.serverLevel(), entry);
        double x = entry.wayX, z = entry.wayZ, left;
        float most = mob == null ? entry.most : mob.getMaxHealth(), life = mob == null ? entry.life * most : mob.getHealth();
        if (entry.called) {
            // once counted to the edge of what is alive it waits there to be loaded, unless it was nearer all along
            left = Math.max(entry.left(owner.getX(), owner.getZ()), Math.min(range(owner.server), Math.hypot(entry.pos.getX() + .5 - owner.getX(), entry.pos.getZ() + .5 - owner.getZ())));
            mob = null;
        } else {
            if (mob == null || !first && (!mob.coming() || mob.distanceTo(owner) < THERE)) return false;
            x = mob.getX();
            z = mob.getZ();
            left = mob.distanceTo(owner);
        }
        PacketDistributor.sendToPlayer(owner, new WyvernComingPayload(Said.COMING, entry.id, entry.name, entry.coat, mob == null ? -1 : mob.getId(), x, z, (float) left, life, most));
        return true;
    }

    /** How far those it sent home still have to go: by themselves while they are about, and as it is counted after that. */
    private static void seesOff(ServerPlayer owner, WyvernRoster roster) {
        var away = roster.owned(owner.getUUID()).stream().filter(entry -> entry.homeward && entry.homed()).map(entry -> {
            ServerLevel level = owner.server.getLevel(entry.dimension);
            CreatureMount mob = level == null ? null : found(level, entry);
            double x = entry.home.pos().getX() + .5, z = entry.home.pos().getZ() + .5;
            double left = mob != null && level.isPositionEntityTicking(mob.blockPosition()) ? Math.hypot(mob.getX() - x, mob.getZ() - z) : entry.left(x, z);
            return new HomewardPayload.Entry(entry.id, entry.name, entry.coat, (float) left);
        }).toList();
        if (away.isEmpty() && !SEES_OFF.remove(owner)) return;
        if (!away.isEmpty()) SEES_OFF.add(owner);
        PacketDistributor.sendToPlayer(owner, new HomewardPayload(away));
    }

    /** One of theirs lies where it fell: how far off it is, and the seconds it still has of how many. */
    public static void fallen(CreatureMount mob, int ticks) {
        if (!(mob.level() instanceof ServerLevel level) || mob.getOwnerUUID() == null || !(level.getServer().getPlayerList().getPlayer(mob.getOwnerUUID()) instanceof ServerPlayer owner)) return;
        boolean here = owner.level() == level;
        PacketDistributor.sendToPlayer(owner, new WyvernComingPayload(Said.DOWN, mob.getUUID(), named(mob), mob.callCoat(), here ? mob.getId() : -1, mob.getX(), mob.getZ(),
                here ? mob.distanceTo(owner) : -1, ticks / 20F, WyvernTuning.LIES / 20F));
    }
    /** It is on its feet again, or never will be. */
    public static void risen(CreatureMount mob) {
        if (mob.level() instanceof ServerLevel level && mob.getOwnerUUID() != null && level.getServer().getPlayerList().getPlayer(mob.getOwnerUUID()) instanceof ServerPlayer owner)
            PacketDistributor.sendToPlayer(owner, WyvernComingPayload.of(Said.OVER, mob.getUUID(), "", "", mob.getId()));
    }
    private static String named(CreatureMount mob) { return mob.hasCustomName() ? mob.getCustomName().getString() : ""; }

    // ---- what goes on meanwhile

    @SubscribeEvent static void tick(ServerTickEvent.Post event) {
        MinecraftServer server = event.getServer();
        int now = server.getTickCount();
        if (now % 5 != 0) return;
        WyvernRoster roster = WyvernRoster.get(server);
        boolean second = now % 20 == 0;
        for (Entry entry : List.copyOf(roster.all())) {
            ServerPlayer owner = server.getPlayerList().getPlayer(entry.owner);
            if (owner == null) continue; // it waits where it has got to
            if (second && entry.idle < WyvernRoster.FORGOTTEN) {
                entry.idle += 20;
                roster.setDirty();
            }
            if (entry.called) {
                AWAITED.putIfAbsent(entry.owner, entry.id);
                bring(server, roster, entry, owner, second);
            }
            if (second && entry.keeps) hold(roster, entry, owner);
            if (second && entry.homeward) homewards(server, roster, entry, owner);
            else if (second && !entry.called) roam(roster, entry, owner);
        }
        if (now % 10 == 0) for (ServerPlayer owner : server.getPlayerList().getPlayers()) seesOff(owner, roster);
        AWAITED.entrySet().removeIf(awaited -> {
            ServerPlayer owner = server.getPlayerList().getPlayer(awaited.getKey());
            if (owner == null) return true;
            Entry entry = roster.of(awaited.getValue());
            if (owner.isAlive() && tell(owner, entry, false)) return false;
            CreatureMount mob = entry == null ? null : found(owner.serverLevel(), entry);
            PacketDistributor.sendToPlayer(owner, WyvernComingPayload.of(Said.OVER, awaited.getValue(), "", "", mob == null ? -1 : mob.getId()));
            return true;
        });
    }

    private static void bring(MinecraftServer server, WyvernRoster roster, Entry entry, ServerPlayer owner, boolean second) {
        if (!owner.isAlive()) return;
        ServerLevel level = owner.serverLevel();
        CreatureMount mob = level.dimension().equals(entry.dimension) ? found(level, entry) : null;
        if (!level.dimension().equals(entry.dimension) || entry.down || mob != null && (mob.ridden() || !mob.isAlive())) {
            end(roster, entry);
            if (mob == null && !entry.down) refuse(owner, Said.ELSEWHERE, entry);
            return;
        }
        double range = range(server);
        boolean flies = entry.kind().flies(), anew = false;
        if (second) {
            entry.follow(owner.getX(), owner.getZ());
            roster.setDirty();
        }
        if (entry.left(owner.getX(), owner.getZ()) > (flies ? range : Math.min(range, RUN[0]))) return;
        if (mob == null) {
            ChunkPos last = new ChunkPos(entry.pos);
            level.getChunkSource().addRegionTicket(TICKET, last, REACH, entry.id);
            if (!entry.gone(5, level.areEntitiesLoaded(last.toLong()))) return;
            mob = remake(level, entry, owner.position());
            if (mob == null) {
                end(roster, entry);
                refuse(owner, Said.LOST, entry);
                return;
            }
            anew = true;
        }
        double dx = entry.wayX - owner.getX(), dz = entry.wayZ - owner.getZ();
        if (Math.hypot(dx, dz) < 8) { // it was right here, or its owner came to meet it: from where it stands
            dx = mob.getX() - owner.getX();
            dz = mob.getZ() - owner.getZ();
        }
        boolean joins = entry.joins, brought = anew || !near(mob, owner);
        if (brought && !wings(mob) && !land(level, mob, owner, Math.atan2(dz, dx), RUN) && !anew) {
            if (++entry.blocked < TRIES) return;
            end(roster, entry);
            refuse(owner, Said.NO_GROUND, entry);
            return;
        }
        end(roster, entry);
        mob.note.heed();
        if (!joins) Party.join(owner, mob);
        if (brought && wings(mob) && mob instanceof WyvernEntity wyvern) arrive(level, wyvern, owner, Math.atan2(dz, dx), range, wyvern.catches() && WyvernBehaviour.airborne(owner));
        if (!joins) mob.summon();
    }
    /**
     * One that wanders with its owner for a home. The land under it is kept alive while it comes after them; once they are
     * further than it can bear it is put near them, unless that has only just been done: whoever outflies it then is gone.
     */
    private static void roam(WyvernRoster roster, Entry entry, ServerPlayer owner) {
        entry.rests = Math.max(0, entry.rests - 20);
        ServerLevel level = owner.serverLevel();
        if (entry.down) return;
        // a guard goes with its owner once they are out of reach of its home, loaded or not
        boolean guard = entry.order() == Order.GUARD && (entry.home == null || !entry.home.dimension().equals(level.dimension())
                || !WyvernHome.guards(Math.hypot(owner.getX() - entry.home.pos().getX(), owner.getZ() - entry.home.pos().getZ()), entry.reach, false));
        if (!guard && (!entry.with || entry.order() != Order.WANDER)) {
            if (entry.lost) roster.setDirty();
            entry.lost = false;
            return;
        }
        if (!owner.isAlive() || owner.isSpectator() || !level.dimension().equals(entry.dimension)) return;
        CreatureMount mob = found(level, entry);
        if (mob != null && (mob.ridden() || !mob.isAlive())) return;
        BlockPos at = mob == null ? entry.pos : mob.blockPosition();
        // a guard is not let fall as far behind as one that only wanders
        var apart = WyvernHome.apart(Math.hypot(at.getX() - owner.getX(), at.getZ() - owner.getZ()), guard ? GUARD_REACH : entry.reach, entry.lost);
        boolean lost = apart == WyvernHome.Apart.GONE;
        if (lost != entry.lost) {
            entry.lost = lost;
            roster.setDirty();
            if (lost) say(owner, Said.STRAYED, entry);
        }
        if (lost || apart == WyvernHome.Apart.NEAR) {
            entry.sought = entry.missed = 0;
            return;
        }
        ChunkPos last = new ChunkPos(at);
        level.getChunkSource().addRegionTicket(TICKET, last, REACH, entry.id);
        if (apart != WyvernHome.Apart.LONELY || entry.rests > 0) return;
        if (mob == null) {
            if (!entry.gone(20, level.areEntitiesLoaded(last.toLong()))) return;
            mob = remake(level, entry, owner.position());
            if (mob == null) return;
        }
        if (!near(level, mob, owner)) return;
        entry.sought = entry.missed = 0;
        entry.rests = RESTS;
        roster.setDirty();
        if (!guard) say(owner, Said.LONELY, entry);
    }
    /** Puts it a little way behind its owner, out of the sky if it flies and there is one. */
    private static boolean near(ServerLevel level, CreatureMount mob, ServerPlayer owner) {
        if (wings(mob) && mob instanceof WyvernEntity wyvern && !level.dimensionType().hasCeiling()) arrive(level, wyvern, owner, behind(owner), BESIDE, false);
        else if (!land(level, mob, owner, behind(owner), MISSED_IT)) return false;
        mob.joined();
        return true;
    }
    /** It comes through the air: a wyvern too young to fly comes on its feet. */
    private static boolean wings(CreatureMount mob) { return mob instanceof WyvernEntity wyvern && wyvern.rideable(); }
    private static double behind(Player owner) {
        double yaw = Math.toRadians(owner.getYRot());
        return Math.atan2(-Math.cos(yaw), Math.sin(yaw));
    }
    /** For one that is on its way and gets no further: a few steps behind its owner. */
    public static boolean closer(CreatureMount mob, Player owner) {
        return owner instanceof ServerPlayer player && mob.level() == player.level() && land(player.serverLevel(), mob, player, behind(player), CLOSER);
    }
    /** Stands it on the ground this far from its owner, on that side of them if it can be, or else round about. */
    private static boolean land(ServerLevel level, CreatureMount mob, ServerPlayer owner, double from, double[] outs) {
        // under the open sky the ground is the top of the land, however high they are; anywhere else it is what they are on
        boolean open = !level.dimensionType().hasCeiling() && owner.getY() > level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, owner.getBlockX(), owner.getBlockZ()) - 4;
        for (double out : outs) for (int i = 0; i < 16; i++) {
            double a = from + (i % 2 == 0 ? 1 : -1) * ((i + 1) / 2) * Math.PI / 8;
            BlockPos at = BlockPos.containing(owner.getX() + Math.cos(a) * out, owner.getY(), owner.getZ() + Math.sin(a) * out);
            if (!FlightRoom.there(level, at)) continue;
            if (open) at = at.atY(level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, at.getX(), at.getZ()));
            for (int up = 0; up <= (open ? 4 : 24); up++) {
                Vec3 to = foot(level, mob, at.offset(0, (up % 2 == 0 ? up / 2 : -(up + 1) / 2) - 1, 0));
                if (to == null) continue;
                mob.setYRot(Vec.toGameYaw(Math.atan2(to.x - owner.getX(), to.z - owner.getZ())));
                mob.stand(to.x, to.y, to.z);
                return true;
            }
        }
        return false;
    }
    /** Where its feet go on this block, or null when it cannot stand there. */
    private static Vec3 foot(ServerLevel level, CreatureMount mob, BlockPos floor) {
        if (!(mob instanceof VesselCreature its) || level.isOutsideBuildHeight(floor) || !level.getWorldBorder().isWithinBounds(floor)) return null;
        double y = its.vesselSurface(level, floor);
        var on = level.getFluidState(floor.above());
        var under = level.getFluidState(floor);
        if (Double.isNaN(y) || !on.isEmpty() && !its.vesselSwims(on) || !under.isEmpty() && !its.vesselSwims(under)) return null;
        if (under.isEmpty()) {
            var block = level.getBlockState(floor);
            if (block.is(BlockTags.LEAVES) || block.is(BlockTags.LOGS) || block.is(BlockTags.CAMPFIRES) || block.is(Blocks.MAGMA_BLOCK) || level.getBlockState(floor.above()).is(BlockTags.FIRE)) return null;
            // not on a post, nor half over an edge
            int firm = 0;
            for (int side = 0; side < 4; side++) {
                BlockPos beside = floor.offset(side % 2 * 2 - 1, 0, side / 2 * 2 - 1);
                if (!level.getBlockState(beside).getCollisionShape(level, beside).isEmpty() || !level.getBlockState(beside.below()).getCollisionShape(level, beside.below()).isEmpty()) firm++;
            }
            if (firm < 3) return null;
        }
        Vec3 to = new Vec3(floor.getX() + .5, y, floor.getZ() + .5);
        return level.noCollision(mob, mob.getDimensions(mob.getPose()).makeBoundingBox(to).deflate(.05)) ? to : null;
    }
    private static void say(ServerPlayer owner, Said what, Entry entry) { PacketDistributor.sendToPlayer(owner, WyvernComingPayload.of(what, entry.id, entry.name, entry.coat, -1)); }

    private static void end(WyvernRoster roster, Entry entry) {
        entry.called = entry.joins = false;
        entry.sought = entry.missed = 0;
        roster.setDirty();
    }
    /** One that is not where it was last seen, out of its note: here, to be sent on from there. */
    private static CreatureMount remake(ServerLevel level, Entry entry, Vec3 at) {
        var tag = entry.remade(level.getGameTime());
        if (!(EntityType.create(tag, level).orElse(null) instanceof CreatureMount mob)) return null;
        if (entry.body == null) {
            if (!entry.name.isEmpty()) mob.setCustomName(Component.literal(entry.name));
            mob.setHealth(Math.max(1, mob.getMaxHealth() * entry.life));
        }
        mob.setDeltaMovement(Vec3.ZERO);
        mob.moveTo(at.x, at.y, at.z, mob.getYRot(), 0);
        if (!mob.isAlive() || !level.addFreshEntity(mob)) return null;
        LOGGER.info("{} was not where it was last seen, {}: it is back as it was then", mob, entry.pos.toShortString());
        return mob;
    }

    /** Puts it in the air at the edge of what is alive around its owner, on its way in from the side it was on. */
    private static void arrive(ServerLevel level, WyvernEntity mob, ServerPlayer owner, double from, double range, boolean falling) {
        if (falling) range = Math.min(range, CLOSE);
        double cos = Math.cos(from), sin = Math.sin(from), top = owner.getY();
        for (double out = 0; out <= range; out += 8) {
            BlockPos at = BlockPos.containing(owner.getX() + cos * out, 0, owner.getZ() + sin * out);
            if (FlightRoom.there(level, at)) top = Math.max(top, level.getHeight(Heightmap.Types.MOTION_BLOCKING, at.getX(), at.getZ()));
        }
        double x = owner.getX() + cos * range, z = owner.getZ() + sin * range;
        // somebody in the air is not kept waiting: it comes in fast and right over them
        mob.arrive(x, falling ? Math.max(top + 8, owner.getY() + 15) : top + OVER, z, Vec.toGameYaw(Math.atan2(cos, sin)), falling ? 60 : SPEED);
        level.playSound(null, owner.getX() + cos * 24, owner.getY() + 12, owner.getZ() + sin * 24, mob.voice().call(), SoundSource.NEUTRAL, 3, 1);
    }

    /** Keeps the land around it, while its owner is in the same dimension, not too far, and it is one of their few in use. */
    private static void hold(WyvernRoster roster, Entry entry, ServerPlayer owner) {
        ServerLevel level = owner.serverLevel();
        if (!entry.mayStay() || !level.dimension().equals(entry.dimension)) return;
        CreatureMount mob = found(level, entry);
        BlockPos at = mob == null ? entry.pos : mob.blockPosition();
        if (Math.hypot(at.getX() - owner.getX(), at.getZ() - owner.getZ()) > KEPT) return;
        if (roster.answering(entry.owner).stream().filter(e -> e.keeps).limit(WyvernRoster.KEPT_MOST).noneMatch(e -> e == entry)) return;
        level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(at), REACH, entry.id);
    }

    /** Whether the land around this one is kept alive wherever it goes. */
    static boolean kept(CreatureMount mob) {
        if (!(mob.level() instanceof ServerLevel level) || !(mob.getOwner() instanceof Player owner) || Math.hypot(mob.getX() - owner.getX(), mob.getZ() - owner.getZ()) > KEPT) return false;
        Entry entry = WyvernRoster.get(level.getServer()).of(mob.getUUID());
        return entry != null && entry.keeps && entry.mayStay();
    }
    /** Keeps the land under one that is after its owner alive, and a little of what is ahead of it. */
    public static void light(CreatureMount mob) {
        if (!(mob.level() instanceof ServerLevel level)) return;
        var ahead = mob.position().add(mob.getDeltaMovement().scale(24));
        level.getChunkSource().addRegionTicket(TICKET, mob.chunkPosition(), REACH, mob.getUUID());
        level.getChunkSource().addRegionTicket(TICKET, new ChunkPos(BlockPos.containing(ahead)), REACH, mob.getUUID());
    }

    private static CreatureMount found(ServerLevel level, Entry entry) { return level.getEntity(entry.id) instanceof CreatureMount mob && entry.real(mob.note.copy()) ? mob : null; }
    private static double range(MinecraftServer server) { return Mth.clamp(server.getPlayerList().getSimulationDistance() * 16 - 32, NEAREST, FURTHEST); }
    /** Whether it hears its owner from where it is. */
    private static boolean hears(Entry entry, CreatureMount mob, ServerPlayer owner) {
        return entry.hearsAfar() || entry.answers() && mob != null && mob.level() == owner.level() && near(mob, owner);
    }
    /** Near enough to come over by itself: it and all the way between are alive. */
    private static boolean near(CreatureMount mob, ServerPlayer owner) {
        return Math.hypot(mob.getX() - owner.getX(), mob.getZ() - owner.getZ()) <= range(owner.server) && owner.serverLevel().isPositionEntityTicking(mob.blockPosition());
    }
}
