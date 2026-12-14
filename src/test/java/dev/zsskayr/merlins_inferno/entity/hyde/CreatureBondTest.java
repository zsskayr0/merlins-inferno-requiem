package dev.zsskayr.merlins_inferno.entity.hyde;

import java.util.UUID;
import dev.zsskayr.merlins_inferno.entity.creature.CreatureBond;
import net.minecraft.nbt.CompoundTag;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class CreatureBondTest {
    @Test void advancingRequiresAnOwnerAndClearsOnlyTheCompletedStage() {
        var bond = new CreatureBond();
        assertFalse(bond.advance());
        bond.begin(UUID.randomUUID());
        assertFalse(bond.share(CreatureBond.Experience.CARE));
        assertTrue(bond.advance());
        assertEquals(CreatureBond.Friendship.TOLERANT, bond.friendship());
        assertFalse(bond.share(CreatureBond.Experience.TRAIN));
        assertTrue(bond.share(CreatureBond.Experience.EXPLORE));
        assertEquals(CreatureBond.Friendship.FRIENDS, bond.friendship());
    }

    @Test void initialBondStartsUneasyAndOwnerSurvivesNbtRoundTrip() {
        UUID owner = UUID.randomUUID();
        var first = new CreatureBond(); first.begin(owner);
        var restored = new CreatureBond(); restored.load(first.save());
        assertTrue(restored.belongsTo(owner));
        assertFalse(restored.belongsTo(UUID.randomUUID()));
        assertEquals(CreatureBond.Friendship.UNEASY, restored.friendship());
    }
    @Test void missingOrUnknownRelationshipDataDoesNotCreateOwnership() {
        var tag = new CompoundTag(); tag.putString("Friendship", "FUTURE_VALUE");
        var bond = new CreatureBond(); bond.load(tag);
        assertNull(bond.owner());
        assertEquals(CreatureBond.Friendship.UNEASY, bond.friendship());
    }
}
