package dev.zsskayr.merlins_inferno.client.mikhael;

import javax.annotation.Nullable;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import org.joml.Vector3f;

import dev.zsskayr.merlins_inferno.entity.celestial.MikhaelEntity;
import dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelClips;

/**
 * What his clips say that can be seen or heard where a bone is: a sole meeting the ground, the air the wings throw,
 * stone breaking under a fist, the halo flaring. The blows' own sounds come from the server with the blows.
 */
final class MikhaelEvents {
    private MikhaelEvents() {
    }

    /** Whether anything is shown for this event; the rest only mark ticks for the fight. */
    static boolean shown(String event) {
        return switch (event) {
            case "step_r", "step_l", "wing_gust", "ground_crack", "halo_flare" -> true;
            default -> false;
        };
    }

    /** The rig's skeleton has just been posed as the body is drawn. */
    static void play(MikhaelEntity entity, MikhaelRig rig, String event, float partial, @Nullable MikhaelClips.Gait gait) {
        Level level = entity.level();
        RandomSource random = entity.getRandom();
        switch (event) {
            case "step_r", "step_l" -> {
                Vec3 sole = world(entity, partial, rig.skeleton.point(event.equals("step_r") ? rig.soleRight : rig.soleLeft));
                BlockPos below = BlockPos.containing(sole.x, sole.y - .3, sole.z);
                BlockState ground = level.getBlockState(below);
                if (ground.isAir() || entity.isSilent()) return;
                boolean running = gait != null && gait.reference() > 4.5;
                SoundType sound = ground.getSoundType(level, below, entity);
                level.playLocalSound(sole.x, sole.y, sole.z, sound.getStepSound(), SoundSource.HOSTILE,
                        sound.getVolume() * (running ? .85f : .5f), sound.getPitch() * (.55f + random.nextFloat() * .08f), false);
                if (running) debris(level, random, ground, sole, 3, .5, .06);
            }
            case "wing_gust" -> {
                Vec3 centre = entity.getPosition(partial);
                for (int tip : rig.wingTips) {
                    Vec3 at = world(entity, partial, rig.skeleton.point(tip));
                    Vec3 out = new Vec3(at.x - centre.x, 0, at.z - centre.z);
                    out = out.lengthSqr() < 1e-4 ? Vec3.ZERO : out.normalize().scale(.12);
                    for (int i = 0; i < 3; i++) {
                        level.addParticle(ParticleTypes.CLOUD, at.x + spread(random, .5), at.y + spread(random, .4), at.z + spread(random, .5),
                                out.x + spread(random, .03), .01 + random.nextDouble() * .03, out.z + spread(random, .03));
                    }
                }
            }
            case "ground_crack" -> {
                Vector3f right = rig.skeleton.point(rig.strikeRight), left = rig.skeleton.point(rig.strikeLeft);
                Vector3f lowest = right.y <= left.y ? right : left;
                // A crack with both fists high is his whole weight coming down on his feet.
                Vec3 at = world(entity, partial, lowest.y > 1.4f ? new Vector3f(0, 0, .3f) : lowest);
                BlockPos below = BlockPos.containing(at.x, entity.getY() - .3, at.z);
                BlockState ground = level.getBlockState(below);
                if (ground.isAir()) return;
                debris(level, random, ground, new Vec3(at.x, entity.getY() + .1, at.z), 26, 1.3, .18);
            }
            case "halo_flare" -> {
                Vec3 at = world(entity, partial, rig.skeleton.point(rig.halo));
                for (int i = 0; i < 14; i++) {
                    level.addParticle(ParticleTypes.END_ROD, at.x + spread(random, .5), at.y + spread(random, .5), at.z + spread(random, .5),
                            spread(random, .07), spread(random, .07), spread(random, .07));
                }
            }
            default -> {
            }
        }
    }

    private static void debris(Level level, RandomSource random, BlockState ground, Vec3 at, int count, double radius, double speed) {
        BlockParticleOption dust = new BlockParticleOption(ParticleTypes.BLOCK, ground);
        for (int i = 0; i < count; i++) {
            double angle = random.nextDouble() * Math.PI * 2, far = radius * Math.sqrt(random.nextDouble());
            double x = Math.cos(angle), z = Math.sin(angle);
            level.addParticle(dust, at.x + x * far, at.y, at.z + z * far, x * speed, speed * (1 + random.nextDouble()), z * speed);
        }
    }

    private static double spread(RandomSource random, double amount) {
        return (random.nextDouble() * 2 - 1) * amount;
    }

    /** A point of the body's own frame (to its right, up, ahead) in the world, as the body is drawn this frame. */
    private static Vec3 world(MikhaelEntity entity, float partial, Vector3f local) {
        float yaw = Mth.rotLerp(partial, entity.yBodyRotO, entity.yBodyRot) * Mth.DEG_TO_RAD;
        double sin = Mth.sin(yaw), cos = Mth.cos(yaw);
        Vec3 feet = entity.getPosition(partial);
        return new Vec3(feet.x - cos * local.x - sin * local.z, feet.y + local.y, feet.z - sin * local.x + cos * local.z);
    }
}
