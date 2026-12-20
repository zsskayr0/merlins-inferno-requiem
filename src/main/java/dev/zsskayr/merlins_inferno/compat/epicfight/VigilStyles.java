package dev.zsskayr.merlins_inferno.compat.epicfight;

import yesman.epicfight.world.capabilities.item.Style;

/**
 * Epic Fight wield styles of our own. TWIN is Vigil's Sorrow held with a second Vigil's Sorrow in the off hand. It must
 * allow the off hand: Epic Fight hides an off-hand weapon whose own single-wield style (TWIN, for the second Vigil) does
 * not. Registered with {@link Style#ENUM_MANAGER} from the mod constructor.
 */
public enum VigilStyles implements Style {
    TWIN(true);

    private final boolean canUseOffhand;
    private final int id;

    VigilStyles(boolean canUseOffhand) {
        this.id = Style.ENUM_MANAGER.assign(this);
        this.canUseOffhand = canUseOffhand;
    }

    @Override
    public int universalOrdinal() {
        return this.id;
    }

    @Override
    public boolean canUseOffhand() {
        return this.canUseOffhand;
    }
}
