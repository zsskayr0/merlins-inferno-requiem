package dev.zsskayr.merlins_inferno.entity.creature;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.UUIDUtil;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

/**
 * How a mount's bond with its owner has gone, a value a day, for the line on its profile; and closer together over the last
 * day, to tell what it has gained or lost of late. Time is what its owner has played, as in {@link CreatureBond}. Saved with it.
 */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class BondHistory {
    /** The points it had at a time. */
    public record Mark(long at, float points) {
        static final Codec<Mark> CODEC = RecordCodecBuilder.create(i -> i.group(Codec.LONG.fieldOf("at").forGetter(Mark::at),
                Codec.FLOAT.fieldOf("points").forGetter(Mark::points)).apply(i, Mark::new));
    }
    public static final Codec<BondHistory> CODEC = RecordCodecBuilder.create(i -> i.group(
            UUIDUtil.CODEC.optionalFieldOf("owner").forGetter(h -> java.util.Optional.ofNullable(h.owner)),
            Mark.CODEC.listOf().fieldOf("days").forGetter(h -> h.days), Mark.CODEC.listOf().fieldOf("late").forGetter(h -> h.late))
            .apply(i, (owner, days, late) -> new BondHistory(owner.orElse(null), days, late)));

    /** Marks that are kept: beyond that, the ones that change the line the least are left out. */
    static final int MOST = 90;
    /** Ticks between two marks of the last day, and between two looks at a mount. */
    private static final int CLOSE = 600, LOOKS = 100;

    private UUID owner;
    private final List<Mark> days, late;

    public BondHistory() { this(null, List.of(), List.of()); }
    private BondHistory(UUID owner, List<Mark> days, List<Mark> late) {
        this.owner = owner;
        this.days = new ArrayList<>(days);
        this.late = new ArrayList<>(late);
    }

    public List<Mark> days() { return List.copyOf(days); }
    /** What it has gained or lost in the last day, in whole points. */
    public int lately() { return late.isEmpty() ? 0 : Math.round(late.getLast().points - late.getFirst().points); }

    /** The first one stays as it was, and a day is what it was at its end. */
    void mark(UUID with, float points, long now) {
        if (!with.equals(owner)) {
            owner = with;
            days.clear();
            late.clear();
        }
        if (!days.isEmpty() && now < days.getLast().at) { // their time in this world was counted anew
            long back = days.getLast().at - now;
            days.replaceAll(m -> new Mark(m.at - back, m.points));
            late.replaceAll(m -> new Mark(m.at - back, m.points));
        }
        Mark is = new Mark(now, points);
        if (days.size() > 1 && Math.floorDiv(days.getLast().at, CreatureBond.DAY) == Math.floorDiv(now, CreatureBond.DAY)) days.removeLast();
        days.add(is);
        if (days.size() > MOST) thin();
        if (late.size() > 1 && now - late.get(late.size() - 2).at < CLOSE) late.removeLast();
        late.add(is);
        while (late.size() > 2 && late.get(1).at <= now - CreatureBond.DAY) late.removeFirst();
    }
    private void thin() {
        int least = 1;
        double by = Double.MAX_VALUE;
        for (int i = 1; i < days.size() - 1; i++) {
            Mark a = days.get(i - 1), b = days.get(i), c = days.get(i + 1);
            double area = Math.abs((double) (b.at - a.at) * (c.points - a.points) - (double) (c.at - a.at) * (b.points - a.points));
            if (area < by) {
                by = area;
                least = i;
            }
        }
        days.remove(least);
    }

    /** Points as a height, every stage being one: 3.5 is half of the way from Loyal to Bonded. */
    public static float height(double points) {
        Friendship in = Friendship.UNEASY;
        for (Friendship one : Friendship.values()) if (points >= one.from) in = one;
        return (float) Math.min(5, in.ordinal() + (points - in.from) / (in.to() - in.from));
    }

    /** How it is this moment, with that in it. Null for one that has no owner about. Server only. */
    public static BondHistory of(CreatureMount mob) {
        ServerPlayer keeper = mob.owned() ? mob.keeper() : null;
        if (keeper == null || mob.bond().owner() == null) return null;
        long now = CreatureMount.played(keeper);
        CreatureBond bond = mob.bond();
        BondHistory all = mob.getData(ModAttachments.BOND_HISTORY);
        all.mark(bond.owner(), (float) Math.max(0, bond.points() - (mob.company.left() ? 0 : bond.cooled(now))), now);
        return all;
    }
    @SubscribeEvent static void tick(EntityTickEvent.Post event) {
        if (event.getEntity() instanceof CreatureMount mob && !mob.level().isClientSide && mob.isAlive() && (mob.tickCount + mob.getId()) % LOOKS == 0) of(mob);
    }
}
