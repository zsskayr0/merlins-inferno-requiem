package dev.zsskayr.merlins_inferno.client.inspection;

import java.util.HashMap;
import java.util.Map;
import java.util.function.Function;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;

/**
 * What the inspection camera has to fit in view, in blocks at scale 1, measured from the creature's feet along the way
 * its body faces. Models reach well past their hitbox, so each creature states its own.
 *
 * @param front  how far the model reaches ahead of the feet
 * @param back   how far it reaches behind; a trailing tail may be left partly out
 * @param side   half its width
 * @param height the top of the model
 * @param faceAhead,faceUp where a close-up looks
 */
public record InspectionRig(double front, double back, double side, double height, double faceAhead, double faceUp) {
    private static final Map<EntityType<?>, Function<LivingEntity, InspectionRig>> RIGS = new HashMap<>();

    /** Call once per species. The function may answer differently by pose, e.g. with the wings spread. */
    public static <T extends LivingEntity> void register(EntityType<T> type, Class<T> entityClass, Function<T, InspectionRig> rig) {
        RIGS.put(type, entity -> rig.apply(entityClass.cast(entity)));
    }

    /** The creature's own rig at its present size, or one guessed from the hitbox. */
    public static InspectionRig of(LivingEntity creature) {
        var own = RIGS.get(creature.getType());
        InspectionRig rig;
        if (own == null) {
            double half = creature.getBbWidth() * .75, tall = creature.getBbHeight();
            rig = new InspectionRig(half, half, half, tall, half * .5, tall * .8);
        } else rig = own.apply(creature).scaled(creature.getScale());
        // Ridden, the rider is part of the picture.
        double top = rig.height;
        for (Entity rider : creature.getPassengers())
            top = Math.max(top, rider.getEyeY() - creature.getY() + .3);
        return top == rig.height ? rig : new InspectionRig(rig.front, rig.back, rig.side, top, rig.faceAhead, rig.faceUp);
    }

    private InspectionRig scaled(double s) {
        return new InspectionRig(front * s, back * s, side * s, height * s, faceAhead * s, faceUp * s);
    }
}
