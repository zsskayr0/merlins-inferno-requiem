package dev.zsskayr.merlins_inferno.vessel;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import java.util.ArrayList;
import java.util.List;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** Decoration only: by the time a stream starts, the storing or releasing has already happened. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class VesselEffects {
    private static final int TICKS = 12, MOTES = 28;
    /** Hyde red, like the filled vessel's eye. */
    private static final DustParticleOptions DUST = new DustParticleOptions(new org.joml.Vector3f(.87F, .2F, .08F), .8F);
    private static final List<Stream> STREAMS = new ArrayList<>();

    private static final class Stream {
        final ServerLevel level;
        final Vec3[] body;
        final Vec3 vessel;
        final boolean inward;
        int age;

        Stream(ServerPlayer player, Entity creature, boolean inward) {
            level = player.serverLevel();
            this.inward = inward;
            vessel = player.getEyePosition().add(player.getLookAngle().scale(.6)).add(0, -.35, 0);
            var box = creature.getBoundingBox();
            var random = level.getRandom();
            body = new Vec3[MOTES];
            for (int i = 0; i < MOTES; i++) {
                body[i] = new Vec3(box.minX + random.nextDouble() * box.getXsize(), box.minY + random.nextDouble() * box.getYsize(),
                        box.minZ + random.nextDouble() * box.getZsize());
            }
        }

        boolean tick() {
            float t = ++age / (float)TICKS;
            float eased = t * t;
            for (int i = 0; i < body.length; i++) {
                // Motes leave the body a few at a time, so it seems to dissolve rather than jump.
                float own = Math.max(0, Math.min(1, eased * 1.6F - (i % 4) * .2F));
                Vec3 point = inward ? body[i].lerp(vessel, own) : vessel.lerp(body[i], Math.min(1, t * 1.6F - (i % 4) * .15F));
                if (inward && own >= 1) continue;
                level.sendParticles(DUST, point.x, point.y, point.z, 1, 0, 0, 0, 0);
                if ((i + age) % 9 == 0) level.sendParticles(ParticleTypes.FLAME, point.x, point.y, point.z, 1, .02, .02, .02, .005);
            }
            return age >= TICKS;
        }
    }

    private VesselEffects() {}

    static void capture(ServerPlayer player, Entity creature) {
        STREAMS.add(new Stream(player, creature, true));
        player.level().playSound(null, creature.getX(), creature.getY(), creature.getZ(),
                ModSounds.SOUL_VESSEL_CAPTURE.get(), SoundSource.PLAYERS, 1, 1);
        soul(player, creature);
    }

    static void release(ServerPlayer player, Entity creature) {
        STREAMS.add(new Stream(player, creature, false));
        player.level().playSound(null, creature.getX(), creature.getY(), creature.getZ(),
                ModSounds.SOUL_VESSEL_RELEASE.get(), SoundSource.PLAYERS, 1, 1);
        soul(player, creature);
    }

    private static void soul(ServerPlayer player, Entity creature) {
        player.level().playSound(null, creature.getX(), creature.getY(), creature.getZ(),
                SoundEvents.SOUL_ESCAPE.value(), SoundSource.PLAYERS, 2, .6F);
    }

    static void clear() { STREAMS.clear(); }

    @SubscribeEvent
    static void tick(ServerTickEvent.Post event) {
        STREAMS.removeIf(Stream::tick);
    }
}
