package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.individuality.Personality;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernHome.Apart;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class WyvernHomeTest {
    @Test void theCuriousGoFurthestAndTheCautiousStayClose() {
        assertEquals(500, WyvernHome.reach(WyvernHome.USUAL, Personality.CURIOUS));
        assertEquals(100, WyvernHome.reach(WyvernHome.USUAL, Personality.CAUTIOUS));
        for (Personality its : Personality.values()) {
            for (int mark = 1; mark < WyvernHome.MARKS; mark++) assertTrue(WyvernHome.reach(mark, its) > WyvernHome.reach(mark - 1, its));
            for (int mark = 0; mark < WyvernHome.MARKS; mark++) {
                int reach = WyvernHome.reach(mark, its);
                assertTrue(reach <= WyvernHome.reach(mark, Personality.CURIOUS) && reach >= WyvernHome.reach(mark, Personality.CAUTIOUS));
                assertTrue(reach + WyvernHome.LONELY < WyvernHome.GONE, "it is missed before it is gone");
            }
        }
        assertEquals(WyvernHome.reach(WyvernHome.MARKS - 1, Personality.BOLD), WyvernHome.reach(99, Personality.BOLD));
    }
    @Test void aRoundThatGoesTooFarIsNoReasonToLeaveHome() {
        assertTrue(WyvernHome.keeps(200, 200, false));
        assertFalse(WyvernHome.keeps(230, 200, false));
        assertTrue(WyvernHome.keeps(230, 200, true));
        assertFalse(WyvernHome.keeps(400, 200, true));
    }
    @Test void itComesThenMissesThemThenLosesThem() {
        assertEquals(Apart.NEAR, WyvernHome.apart(150, 200, false));
        assertEquals(Apart.COMES, WyvernHome.apart(300, 200, false));
        assertEquals(Apart.LONELY, WyvernHome.apart(400, 200, false));
        assertEquals(Apart.GONE, WyvernHome.apart(2500, 200, false));
        // having lost them it is not put near them, until they are close enough by themselves
        assertEquals(Apart.GONE, WyvernHome.apart(400, 200, true));
        assertEquals(Apart.COMES, WyvernHome.apart(300, 200, true));
    }
    @Test void whomItGoesWithIsKeptWithTheWorldAndUnknownInOlderNotes() {
        var roster = new WyvernRoster();
        java.util.UUID a = new java.util.UUID(5, 1), b = new java.util.UUID(5, 2), owner = new java.util.UUID(1, 1);
        var with = roster.note(a, owner, Level.OVERWORLD, BlockPos.ZERO);
        with.with = with.lost = true;
        with.reach = 320;
        roster.note(b, owner, Level.OVERWORLD, BlockPos.ZERO);
        var again = WyvernRoster.load(roster.save(new CompoundTag(), null), null);
        assertTrue(again.of(a).with && again.of(a).lost);
        assertEquals(320, again.of(a).reach);
        assertFalse(again.of(b).with || again.of(b).lost);
    }
}
