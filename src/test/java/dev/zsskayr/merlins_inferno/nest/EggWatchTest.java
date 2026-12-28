package dev.zsskayr.merlins_inferno.nest;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.GlobalPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class EggWatchTest {
    private static final GlobalPos EGG = GlobalPos.of(Level.NETHER, new BlockPos(-12, 70, 900));
    private static final UUID KEEPER = new UUID(3, 4);

    @Test void tellsOnceAndAfterItsTime() {
        EggWatch watch = new EggWatch();
        watch.expect(EGG, KEEPER, WyvernSpecies.BOREAL, 5000);
        assertFalse(watch.eggs().get(EGG).due(5000));
        assertTrue(watch.eggs().get(EGG).due(5000 + EggWatch.LATE));
        watch.eggs().get(EGG).told = true;
        watch.expect(EGG, KEEPER, WyvernSpecies.BOREAL, 6000);
        assertFalse(watch.eggs().get(EGG).due(90000));
        assertTrue(watch.forget(EGG));
        assertFalse(watch.forget(EGG));
    }
    @Test void isTheSameAfterTheWorldWasSaved() {
        EggWatch watch = new EggWatch();
        watch.expect(EGG, KEEPER, WyvernSpecies.TEMPEST, 777);
        var read = EggWatch.load(watch.save(new CompoundTag(), null), null).eggs().get(EGG);
        assertEquals(KEEPER, read.keeper);
        assertEquals(WyvernSpecies.TEMPEST, read.species);
        assertEquals(777, read.at);
        assertFalse(read.told);
    }
}
