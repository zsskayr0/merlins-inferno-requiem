package dev.zsskayr.merlins_inferno.nest;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import net.minecraft.util.Mth;
import net.minecraft.world.item.ItemStack;

/**
 * What a client shows of a Nest block at work, brought on by a tick at a time: the blocks on their way into it, what was handed
 * over last, how far it is, and since when it is whole. Free of any drawing.
 */
public final class NestSigns {
    /** Ticks a block is on its way, and for which what is left of its coming still shows; what is handed over, and the moment it is whole. */
    public static final int ARRIVES = 30, LATELY = 52, HANDS = 48, ENDS = 100;

    /** One block of it: by its place in the plan; {@code landed} is since when it stands, or -1. */
    public static final class Coming {
        public final int cell;
        final long since;
        private int age, landed = -1;
        Coming(int cell, long since, int age) {
            this.cell = cell;
            this.since = since;
            this.age = age;
        }
        /** From 0 to 1; one whose place somebody stands in waits at 1. */
        public double way(float partial) { return Math.min(1, (age + partial) / ARRIVES); }
        /** Seconds since it stands, or -1. */
        public double stood(float partial) { return landed < 0 ? -1 : (landed + partial) / 20.0; }
    }
    /** What somebody handed over, a few of it for all; {@code by} is who, by the number of the entity. */
    public static final class Gift {
        public final List<ItemStack> of;
        public final int by;
        private int age;
        Gift(List<ItemStack> of, int by) {
            this.of = of;
            this.by = by;
        }
        public double age(float partial) { return (age + partial) / 20.0; }
    }

    private final List<Coming> coming = new ArrayList<>();
    private final List<Gift> gifts = new ArrayList<>();
    private boolean begun, whole;
    private int gifted, age, ended = -1;
    private double air, airWas, far, farWas;

    NestSigns(int seed) { age = (seed & 1023) * 20; }

    /**
     * {@code told}: those on their way by their place in the plan, with when they set out; {@code number}: how many times something was
     * handed over, and {@code of} and {@code by} the last of it; {@code far}: how much of it there is; {@code fed}: it has been given anything.
     */
    void tick(Map<Integer, Long> told, int number, List<ItemStack> of, int by, double far, boolean fed, boolean whole, long now) {
        double k = whole ? .38 : told.isEmpty() && far <= 0 ? fed ? .25 : 0 : .35 + .65 * far;
        if (!begun) {
            begun = true;
            this.whole = whole;
            gifted = number;
            air = k;
            this.far = far;
        }
        airWas = air;
        farWas = this.far;
        age++;
        if (number != gifted && !of.isEmpty()) gifts.add(new Gift(of, by));
        gifted = number;
        gifts.removeIf(g -> ++g.age > HANDS);
        Map<Integer, Long> anew = new HashMap<>(told);
        for (var each = coming.iterator(); each.hasNext(); ) {
            Coming c = each.next();
            c.age++;
            if (c.landed >= 0) {
                if (++c.landed > LATELY) each.remove();
            } else if (!java.util.Objects.equals(anew.remove(c.cell), c.since)) c.landed = 0;
        }
        anew.forEach((cell, since) -> coming.add(new Coming(cell, since, (int) Math.clamp(now - since, 0, ARRIVES))));
        if (whole && !this.whole) ended = 0;
        else if (ended >= 0 && ++ended > ENDS + 100 || !whole) ended = -1;
        this.whole = whole;
        // one last gust when it is whole, and then it quiets down
        air = Mth.approach((float) air, (float) (ended >= 0 && ended < 30 ? 1 : k), ended >= 0 ? .0105F : .02F);
        this.far = Mth.approach((float) this.far, (float) far, .02F);
    }
    public List<Coming> coming() { return coming; }
    public List<Gift> gifts() { return gifts; }
    public boolean ready() { return begun; }
    public boolean whole() { return whole; }
    /** How much goes on in the air about it, from 0 to 1. */
    public double air(float partial) { return Mth.lerp(partial, airWas, air); }
    public double far(float partial) { return Mth.lerp(partial, farWas, far); }
    public double clock(float partial) { return (age + partial) / 20.0; }
    /** Seconds since it became whole while somebody was by, or -1. */
    public double ended(float partial) { return ended < 0 ? -1 : (ended + partial) / 20.0; }
}
