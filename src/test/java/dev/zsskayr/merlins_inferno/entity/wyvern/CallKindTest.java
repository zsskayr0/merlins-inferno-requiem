package dev.zsskayr.merlins_inferno.entity.wyvern;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond.Friendship;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeBehaviour.Order;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalDye;
import dev.zsskayr.merlins_inferno.entity.krandal.KrandalVariant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import org.junit.jupiter.api.Test;

class CallKindTest {
    private static final UUID OWNER = new UUID(1, 1), A = new UUID(2, 1);

    private static WyvernRoster.Entry note(String coat) {
        var entry = new WyvernRoster().note(A, OWNER, Level.NETHER, new BlockPos(1000, 70, 0));
        entry.coat = coat;
        entry.bond = Friendship.LOYAL;
        entry.order = Order.WANDER;
        entry.female = true;
        return entry;
    }

    @Test void aCoatTellsTheAnimalAndHasAllThatIsDrawnOfIt() {
        List<String> coats = new ArrayList<>();
        for (var its : HydePhenotype.values()) coats.add(CallKind.HYDE.coat(its.id()));
        for (var its : KrandalVariant.values()) coats.add(CallKind.KRANDAL.coat(its.id()));
        for (var its : KrandalDye.of(KrandalDye.Part.HIDE)) coats.add(CallKind.KRANDAL.coat(its.id()));
        for (String coat : coats) {
            assertFalse(CallKind.of(coat).flies());
            for (String art : new String[]{"ribbon/" + coat, (coat.startsWith("hyde/") ? "banner/small/" : "banner/") + coat, "symbol/" + CallKind.symbol(coat), "symbol/running/" + CallKind.symbol(coat)})
                assertNotNull(getClass().getResource("/assets/merlins_inferno/textures/gui/mount_hud/" + art + ".png"), art);
        }
        for (String coat : new String[]{"gold", "copper", ""}) assertEquals(CallKind.WYVERN, CallKind.of(coat));
        assertEquals("entity.merlins_inferno.hyde", CallKind.nameKey("hyde/basalt"));
        assertEquals("solstice", CallKind.symbol("gold"));
    }
    @Test void eachComesAtItsOwnPace() {
        for (String coat : new String[]{"hyde/basalt", "krandal/mire", "gold"}) {
            var entry = note(coat);
            entry.call();
            double left = entry.left(0, 0);
            for (int i = 0; i < 10; i++) entry.follow(0, 0);
            assertEquals(CallKind.of(coat).pace * 10, left - entry.left(0, 0), .01, coat);
        }
    }
    @Test void oneNeverWrittenDownIsStillTheAnimalItWas() {
        CompoundTag hyde = note("hyde/quartz").remade(50), krandal = note("krandal/mire").remade(50);
        assertEquals("merlins_inferno:hyde", hyde.getString("id"));
        assertEquals("quartz", hyde.getString("HydePhenotype"));
        assertEquals("WANDER", hyde.getString("HydeOrder"));
        assertEquals("merlins_inferno:krandal", krandal.getString("id"));
        assertEquals("mire", krandal.getString("KrandalVariant"));
        assertTrue(krandal.getBoolean("KrandalFemale"));
        for (var tag : List.of(hyde, krandal)) {
            assertEquals(OWNER, tag.getUUID("Owner"));
            assertEquals("LOYAL", tag.getCompound("CreatureBond").getString("Friendship"));
        }
    }
    @Test void itIsKeptWithTheWorldAsWhatItIs() {
        var roster = new WyvernRoster();
        var entry = roster.note(A, OWNER, Level.NETHER, BlockPos.ZERO);
        entry.coat = "krandal/blight";
        entry.bond = Friendship.FRIENDS;
        entry.with = true;
        entry.reach = 150;
        var back = WyvernRoster.load(roster.save(new CompoundTag(), null), null).of(A);
        assertEquals(CallKind.KRANDAL, back.kind());
        assertTrue(back.with && back.reach == 150 && back.answers() && !back.hearsAfar());
    }
}
