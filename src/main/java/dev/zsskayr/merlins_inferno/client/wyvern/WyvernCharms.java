package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.BreathShape;
import dev.zsskayr.merlins_inferno.entity.wyvern.WindPulse;
import dev.zsskayr.merlins_inferno.item.wyvern.GaleStroke;
import dev.zsskayr.merlins_inferno.item.wyvern.MossMantleItem;
import dev.zsskayr.merlins_inferno.network.WyvernCharmPayload;
import net.minecraft.client.Minecraft;
import net.minecraft.world.phys.Vec3;

/** The things made of a wyvern, as they are seen in somebody's hands. */
public final class WyvernCharms {
    /** A stroke of the fan: a wave of a Tempest's wind, small. */
    private static final BreathShape STROKE = new BreathShape(GaleStroke.REACH, .3, .3, 1);
    private WyvernCharms() {}

    public static void seen(WyvernCharmPayload told) {
        var level = Minecraft.getInstance().level;
        var by = level == null ? null : level.getEntity(told.entityId());
        if (by == null) return;
        if (!told.isFan()) {
            MossMantleItem.hide(by, told.ticks());
            return;
        }
        Vec3 look = by.getLookAngle(), from = by.getEyePosition().add(look.scale(.9)).add(0, -.35, 0);
        WyvernFlame.gust(WindPulse.of(from, look, Vec3.ZERO, STROKE), STROKE, GaleStroke.REACH, new WyvernGale.Charge(0, 0), level.random);
    }
}
