package dev.zsskayr.merlins_inferno.entity.cain;

import dev.zsskayr.merlins_inferno.entity.CainEntity;
import net.minecraft.world.damagesource.CombatRules;
import net.minecraft.world.damagesource.DamageSource;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CainDamageTest {
    @Test
    void fullEbonyOnNormalTakesNineBlowsOrEightWithTwoWitherTicks() {
        // Dark Coven VII adds 40 from the sword and 7 from the legendary tier.
        float raw = (float)((CainEntity.ATTACK_DAMAGE + 40 + 7) * CainEntity.MELEE_DAMAGE_SCALE);
        // No weapon enchantments. Vanilla caps Ebony's 38 armor and 24 toughness at 30 and 20.
        // CombatRules only checks the weapon on this path. No registered damage type or world is needed.
        var source = new DamageSource(null);
        float hit = CombatRules.getDamageAfterAbsorb(null, raw, source, 30, 20);
        assertEquals(2.31f, hit, .001f);
        assertEquals(9, (int)Math.ceil(20 / hit));
        assertEquals(8, (int)Math.ceil((20 - 2) / hit));
    }
}
