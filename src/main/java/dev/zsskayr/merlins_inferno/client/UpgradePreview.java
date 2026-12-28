package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade;
import net.minecraft.world.item.ItemStack;
import org.jetbrains.annotations.Nullable;

/** At the Artificer's Table, the piece worn is drawn with what is about to be put on it. Everything that draws armour asks here. */
public final class UpgradePreview {
    @Nullable private static ItemStack piece;
    @Nullable private static ArmorUpgrade upgrade;

    private UpgradePreview() {}

    static void show(@Nullable ItemStack on, @Nullable ArmorUpgrade what) {
        piece = what == null ? null : on;
        upgrade = what;
    }
    @Nullable public static ArmorUpgrade of(@Nullable ItemStack stack) { return stack != null && stack == piece ? upgrade : ArmorUpgrade.of(stack); }
}
