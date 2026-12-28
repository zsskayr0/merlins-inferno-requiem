package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.flight.Vec;
import io.netty.buffer.Unpooled;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import org.junit.jupiter.api.Test;

/** The spikes a Boreal's breath raises: the shape they take, how they come up, whom they stop, and that both sides have the same. */
class IceSpikesTest {
    private static AABB body(double x, double y, double z) { return new AABB(x - .3, y, z - .3, x + .3, y + 1.8, z + .3); }
    private static List<AABB> boxes(IceGrowth ice, double grown, AABB there) {
        List<AABB> out = new ArrayList<>();
        for (IceSpike one : ice.spikes()) one.within(there, one.grown(grown), out);
        return out;
    }
    private static final AABB ALL = new AABB(-200, -200, -200, 200, 200, 200);
    private static double[] tip(IceSpike one) { return Vec.mad(one.at, one.along(1), 1); }

    private static void same(IceSpike one, double[] at, double[] dir, double length, double thick, double start, double gone) {
        assertArrayEquals(at, one.at, 2e-4);
        assertArrayEquals(dir, one.dir, 2e-4);
        assertArrayEquals(new double[]{length, thick, start, gone}, new double[]{one.length, one.thick, one.start, one.gone}, 2e-4);
    }
    /** The numbers are those spikes.js of the approved page has for the same places. */
    @Test void itIsTheApprovedOneOnTheGroundAWallAndATree() {
        IceGrowth flat = IceGrowthMaker.flat(7, 1), wall = IceGrowthMaker.wall(7), tree = IceGrowthMaker.tree(7);
        assertArrayEquals(new int[]{40, 24, 50, 31, 50, 31}, new int[]{flat.spikes().size(), flat.roots().size(), wall.spikes().size(), wall.roots().size(), tree.spikes().size(), tree.roots().size()});
        same(flat.roots().getFirst(), Vec.of(0, -.125, 0), Vec.of(.2337, .8892, .3932), 12.8, 1.95, .0095, .8115);
        same(flat.roots().get(2), Vec.of(-1.7555, -.125, 3.5838), Vec.of(.7252, .6776, -.1223), 10.5, 1.2, .1748, .5847);
        same(flat.roots().getLast(), Vec.of(-8.7373, -.125, -1.3848), Vec.of(.1068, .8215, .5601), 2.2171, .6161, .4276, .2676);
        same(wall.roots().getFirst(), Vec.of(0, 6.5, -.125), Vec.of(-.1379, .0506, .9891), 8.8921, 1.95, .0095, .8001);
        same(wall.roots().getLast(), Vec.of(5.2811, -.125, 3.907), Vec.of(-.216, .8096, .5457), 3.6365, .935, .2466, .4492);
        same(tree.roots().get(1), Vec.of(.507, 4.393, -.125), Vec.of(-.4221, .3805, .8228), 9.5123, .999, .1646, .6518);
        same(tree.roots().getLast(), Vec.of(4.7267, -.125, 5.2556), Vec.of(.2036, .9712, .1234), 3.0402, .6933, .379, .3394);
    }
    @Test void byAgeItGrowsFromSmallToEnormous() {
        assertEquals(1, IceGrowth.size(1), 1e-9);
        assertEquals(3.2, IceGrowth.size(2.4), 1e-9);
        assertEquals(.45, IceGrowth.size(.56), 1e-9);
        double was = 0;
        for (double body = .1; body < 3; body += .05) {
            double now = IceGrowth.size(body);
            assertTrue(now >= was);
            was = now;
        }
        assertEquals(24, IceGrowth.full(1));
        assertEquals(46, IceGrowth.full(3.2), 1);
        double small = 0, large = 0;
        for (int seed = 0; seed < 20; seed++) {
            small = Math.max(small, IceGrowthMaker.flat(seed, .45).spikes().stream().mapToDouble(one -> tip(one)[1]).max().orElse(0));
            large = Math.max(large, IceGrowthMaker.flat(seed, 3.2).spikes().stream().mapToDouble(one -> tip(one)[1]).max().orElse(0));
        }
        assertTrue(small > 4 && small < 7, "" + small);
        assertTrue(large > 34 && large < 48, "" + large);
    }
    @Test void bothSidesHaveTheSame() {
        for (IceGrowth ice : List.of(IceGrowthMaker.flat(3, 1), IceGrowthMaker.tree(4), IceGrowthMaker.cage(5))) {
            FriendlyByteBuf to = new FriendlyByteBuf(Unpooled.buffer());
            ice.write(to);
            assertTrue(to.readableBytes() < 4000, "" + to.readableBytes());
            IceGrowth there = IceGrowth.read(to);
            assertEquals(0, to.readableBytes());
            assertEquals(ice.spikes().size(), there.spikes().size());
            for (double grown : new double[]{.2, .6, 1}) {
                List<AABB> a = boxes(ice, grown, ALL), b = boxes(there, grown, ALL);
                assertEquals(a.size(), b.size(), 2);
                if (a.size() == b.size()) for (int i = 0; i < a.size(); i++) assertTrue(a.get(i).getCenter().distanceTo(b.get(i).getCenter()) < 1e-3);
            }
        }
    }
    @Test void onlyThePointShowsAtFirstAndItComesUpFromThere() {
        for (IceGrowth ice : List.of(IceGrowthMaker.flat(7, 1), IceGrowthMaker.flat(9, 3.2), IceGrowthMaker.wall(7), IceGrowthMaker.tree(7))) for (IceSpike one : ice.roots()) {
            assertEquals(0, one.grown(one.start));
            assertEquals(1, one.grown(1));
            double[] low = Vec.mad(tip(one), one.down(0), 1);
            assertTrue(Vec.dot(Vec.mad(low, one.at, -1), one.out) < 0, "its point is out before it comes");
            double was = -1e9;
            for (double u = 0; u <= 1; u += .1) {
                double high = Vec.dot(Vec.mad(tip(one), one.down(u), 1), one.out);
                assertTrue(high > was);
                was = high;
            }
        }
    }

    // ---- it takes the shape of the place

    @Test void eachTakesTheSlopeOfWhatItStandsOn() {
        IceGrowth ice = IceGrowthMaker.on(5, 1, (x, y, z) -> y < x * .5);
        assertTrue(ice.roots().size() > 15);
        double lean = ice.roots().stream().mapToDouble(one -> one.out[0]).average().orElse(0);
        assertEquals(-.447, lean, .08);
        for (IceSpike one : ice.roots()) assertEquals(one.at[0] * .5, one.at[1], .4);
    }
    @Test void underARoofItComesOutOfTheFloorAndStopsAtTheRoof() {
        for (int seed = 0; seed < 12; seed++) {
            IceGrowth ice = IceGrowthMaker.on(seed, 1, (x, y, z) -> y < 0 || y > 5);
            assertTrue(ice.roots().size() > 15, seed + ": " + ice.roots().size());
            for (IceSpike one : ice.roots()) {
                assertTrue(one.at[1] < .3);
                assertTrue(tip(one)[1] < 7.6, "" + tip(one)[1]);
            }
        }
    }
    @Test void overAnEdgeNothingStandsOnAir() {
        IceGrowth ice = IceGrowthMaker.on(2, 1, (x, y, z) -> y < 0 && x < 2);
        assertTrue(ice.roots().size() > 8);
        for (IceSpike one : ice.roots()) assertTrue(one.at[0] < 2.01);
        assertTrue(IceGrowthMaker.on(2, 1, (x, y, z) -> false).roots().isEmpty());
        // nor does what is within show under something thin
        for (IceSpike one : IceGrowthMaker.on(2, 1, (x, y, z) -> y < 0 && y >= -1).roots()) {
            assertTrue(one.under < 1.2 && !one.open, "" + one.under);
        }
    }
    @Test void outOfARoofItHangs() {
        var thicket = new IceGrowth.Thicket(new double[]{0, 9, 0}, new double[]{0, -1, 0}, Vec.unit(new double[]{0, -.6, 1}), 1, 4, (x, y, z) -> y < 0 || y >= 9, false);
        thicket.floor = 0;
        IceGrowth ice = thicket.grow();
        assertTrue(ice.roots().getFirst().dir[1] < -.3);
        assertTrue(ice.roots().stream().filter(one -> one.at[1] > 8).count() > 10);
    }
    @Test void itKeepsClearOfWhoeverBreathes() {
        for (int seed = 0; seed < 60; seed++) {
            var thicket = new IceGrowth.Thicket(new double[3], new double[]{0, 1, 0}, Vec.unit(new double[]{0, 1, .4}), 1, seed, IceGrowthMaker.FLAT, false);
            double[] mouth = {0, 9, 4};
            thicket.clear.add(new IceGrowth.Round(mouth, 2.5));
            thicket.bare = new IceGrowth.Round(new double[]{0, 0, 7}, 5);
            for (IceSpike one : thicket.grow().roots()) {
                assertTrue(Math.hypot(one.at[0], one.at[2] - 7) > 4.99);
                for (double s = 0; s <= 1; s += .02) assertTrue(Vec.len(Vec.mad(Vec.mad(Vec.mad(one.at, one.dir, one.length * s), mouth, -1), mouth, 0)) > 2.4);
            }
        }
    }

    // ---- it is solid

    /** Walks so many steps of so much, as the game would have it: the ground is at nothing. */
    private static AABB walk(AABB body, Vec3 go, int steps, List<AABB> ice) {
        for (int i = 0; i < steps; i++) {
            Vec3 on = IceSolid.stopped(body, new Vec3(go.x, body.minY <= 0 ? 0 : Math.max(-.3, -body.minY), go.z), ice, .6, there -> true);
            body = body.move(on);
        }
        return body;
    }
    @Test void nobodyWalksThroughIt() {
        for (int seed = 0; seed < 10; seed++) {
            List<AABB> ice = boxes(IceGrowthMaker.flat(seed, 1), 1, ALL);
            for (int k = 0; k < 16; k++) {
                double a = k * Math.PI / 8;
                AABB body = body(Math.cos(a) * 25, 0, Math.sin(a) * 25);
                for (int i = 0; i < 260; i++) {
                    Vec3 go = new Vec3(-Math.cos(a) * .2, body.minY <= 0 ? 0 : Math.max(-.3, -body.minY), -Math.sin(a) * .2);
                    body = body.move(IceSolid.stopped(body, go, ice, .6, there -> true));
                    for (AABB one : ice) assertFalse(one.deflate(1e-4).intersects(body), "seed " + seed + " from " + k + " it is inside");
                }
            }
        }
    }
    @Test void oneStandsOnItStepsUpAndFallsOntoIt() {
        List<AABB> steps = List.of(new AABB(1, 0, -1, 2, .5, 1), new AABB(2, 0, -1, 3, 1, 1), new AABB(3, 0, -1, 4, 3, 1));
        AABB up = walk(body(0, 0, 0), new Vec3(.2, 0, 0), 30, steps);
        assertEquals(1, up.minY, 1e-6);
        assertEquals(3, up.maxX, 1e-6);
        assertEquals(new Vec3(0, -1, 0), IceSolid.stopped(body(3.5, 4, 0), new Vec3(0, -2, 0), steps, .6, there -> true));
        // with a roof over it there is no step up
        assertEquals(1, walk(body(0, 0, 0), new Vec3(.2, 0, 0), 30, List.of(steps.getFirst(), new AABB(1, 1.9, -1, 2, 3, 1))).maxX, 1e-6);
        assertEquals(1, IceSolid.stopped(body(.6, 0, 0), new Vec3(.2, 0, 0), steps, .6, there -> false).x + .9, .11);
        // who is already in it gets out
        assertEquals(.2, IceSolid.stopped(body(3.5, 1, 0), new Vec3(.2, 0, 0), steps, .6, there -> true).x, 1e-9);
    }
    @Test void itStopsWhatIsBeforeItAndNothingBesides() {
        IceGrowth ice = IceGrowthMaker.flat(7, 1);
        IceSpike great = ice.roots().getFirst();
        double[] p = Vec.mad(great.at, great.along(.5), 1);
        assertFalse(boxes(ice, 1, body(p[0], p[1] - 1, p[2])).isEmpty());
        assertTrue(boxes(ice, 1, body(0, 0, 25)).isEmpty());
        assertTrue(boxes(ice, 1, body(0, 16, 0)).isEmpty());
        // none of it before it comes, and a little when it is a little out
        assertTrue(boxes(ice, 0, ALL).isEmpty());
        assertTrue(boxes(ice, .1, new AABB(-20, 3, -20, 20, 20, 20)).isEmpty());
        assertFalse(boxes(ice, .1, new AABB(-20, 0, -20, 20, 3, 20)).isEmpty());
    }
    @Test void whatIsHeldStandsClearOfItsRing() {
        for (double[] size : new double[][]{{.6, 1.95}, {1.4, 2.7}, {.4, .7}, {.9, 1.4}}) for (int seed = 0; seed < 40; seed++) {
            IceGrowth ring = IceGrowth.cage(seed, .3, .7, size[0], size[1], (x, z) -> 0);
            assertEquals(13, ring.roots().size());
            double half = size[0] / 2;
            AABB legs = new AABB(.3 - half, 0, .7 - half, .3 + half, Math.min(1, size[1]), .7 + half);
            for (IceSpike one : ring.spikes()) for (double u = 0; u <= 1; u += .05) {
                double[] p = Vec.mad(one.at, one.along(u), 1);
                assertTrue(Math.sqrt(legs.distanceToSqr(new Vec3(p[0], p[1], p[2]))) > one.wide(u) * .95, size[0] + " " + seed);
            }
        }
        assertTrue(IceGrowth.cage(1, 0, 0, .6, 1.95, (x, z) -> IceGrowth.NOWHERE).roots().isEmpty());
    }
    @Test void itIsLaidOutAndAskedAboutQuickly() {
        for (int i = 0; i < 40; i++) IceGrowthMaker.wall(i);
        long t = System.nanoTime();
        for (int i = 0; i < 40; i++) IceGrowthMaker.wall(i);
        double laid = (System.nanoTime() - t) / 40e6;
        IceGrowth ice = IceGrowthMaker.flat(7, 3.2);
        int all = boxes(ice, 1, ALL).size();
        for (int i = 0; i < 3000; i++) boxes(ice, .8, body(i % 30 - 15, 0, i % 17 - 8));
        t = System.nanoTime();
        for (int i = 0; i < 3000; i++) boxes(ice, .8, body(i % 30 - 15, 0, i % 17 - 8));
        System.out.println("laid out in " + laid + " ms; the largest is " + all + " boxes, asked in " + (System.nanoTime() - t) / 3000e3 + " us");
    }
}
