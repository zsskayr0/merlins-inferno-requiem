package dev.zsskayr.merlins_inferno.event;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.Set;
import java.util.UUID;

import net.minecraft.core.BlockPos;

import org.junit.jupiter.api.Test;

class BossChestAccessTest {
    private static final UUID FIGHTER = UUID.fromString("00000000-0000-0000-0000-000000000001");
    private static final UUID HELPER = UUID.fromString("00000000-0000-0000-0000-000000000002");
    private static final UUID FRIEND_WHO_ONLY_OPENS = UUID.fromString("00000000-0000-0000-0000-000000000003");

    @Test
    void onlyThoseWhoFoughtOpenTheChest() {
        Set<UUID> fought = Set.of(FIGHTER, HELPER);
        assertTrue(BossChestAccess.mayOpen(fought, FIGHTER));
        assertTrue(BossChestAccess.mayOpen(fought, HELPER));
        assertFalse(BossChestAccess.mayOpen(fought, FRIEND_WHO_ONLY_OPENS));
    }

    @Test
    void theLedgerSurvivesARestart() {
        BossChestAccess.Ledger ledger = new BossChestAccess.Ledger();
        BlockPos chest = new BlockPos(12, 64, -300);
        ledger.chests.put(chest.asLong(), Set.of(FIGHTER, HELPER));
        ledger.chests.put(new BlockPos(0, -40, 0).asLong(), Set.of(FIGHTER));

        BossChestAccess.Ledger loaded = new BossChestAccess.Ledger();
        loaded.read(ledger.write());
        assertEquals(Set.of(FIGHTER, HELPER), loaded.participants(chest));
        assertEquals(Set.of(FIGHTER), loaded.participants(new BlockPos(0, -40, 0)));
        assertNull(loaded.participants(new BlockPos(1, 1, 1)));
    }
}
