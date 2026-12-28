package dev.zsskayr.merlins_inferno.client.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.mixin.ParticleAccessor;
import dev.zsskayr.merlins_inferno.registry.ModParticles;
import net.minecraft.client.Minecraft;
import net.minecraft.core.particles.SimpleParticleType;
import net.minecraft.util.RandomSource;
import net.minecraft.world.phys.Vec3;

/** What a wyvern breathes, a tick of it at a time: fire, or waves of wind with the rain's lightning on them. */
public final class WyvernFlame {
    /** Blocks past the mouth where it catches fire, clear of the jaws. */
    private static final double CLEAR = .7;

    private WyvernFlame() {}

    /**
     * From a mouth that goes on by {@code carried} within this tick. The fire goes with it: born where the mouth will be and
     * drawn from where it was, or it would come out of the neck, and at full speed out of the back.
     */
    public static void blow(Vec3 mouth, Vec3 along, Vec3 carried, RandomSource random) { blow(mouth, along, carried, 22, Integer.MAX_VALUE, random); }

    /** The same, of so many to the tick and none lasting longer than that: a smaller fire, as out of a flask. */
    public static void blow(Vec3 mouth, Vec3 along, Vec3 carried, int many, int most, RandomSource random) {
        mouth = mouth.add(along.scale(CLEAR));
        for (int i = 0; i < many; i++) {
            SimpleParticleType kind = (i % 7 == 0 ? ModParticles.WYVERN_SPARK : i % 5 == 0 ? ModParticles.WYVERN_SMOKE : ModParticles.WYVERN_FLAME).get();
            boolean spark = i % 7 == 0;
            Vec3 own = along.scale(1.05 + random.nextDouble() * .6).add(stray(random), stray(random), stray(random));
            Vec3 was = mouth.add(own.scale(random.nextDouble())), at = was.add(carried), v = carried.add(spark ? own.scale(.6) : own);
            var one = Minecraft.getInstance().particleEngine.createParticle(kind, at.x, at.y, at.z, v.x, v.y, v.z);
            if (one == null) continue;
            one.setParticleSpeed(v.x, v.y, v.z); // the sparks take none when they are made
            var before = (ParticleAccessor) one;
            before.merlins_inferno$setXo(was.x);
            before.merlins_inferno$setYo(was.y);
            before.merlins_inferno$setZo(was.z);
            one.setLifetime(Math.min(most, Math.min(one.getLifetime(), lasting(carried.length(), spark))));
        }
    }

    /** The same of frost: a cold mist that rolls on and thins out, with rime glinting in it. */
    public static void frost(Vec3 mouth, Vec3 along, Vec3 carried, RandomSource random) { frost(mouth, along, carried, 24, Integer.MAX_VALUE, random); }
    /** A smaller one, as out of an orb: so many to the tick, none lasting longer than that. */
    public static void frost(Vec3 mouth, Vec3 along, Vec3 carried, int many, int most, RandomSource random) { mist(mouth, along, carried, ModParticles.WYVERN_FROST.get(), ModParticles.WYVERN_RIME.get(), 4, many, most, random); }
    /** And of spring: a haze of pollen, with petals in it. */
    public static void spring(Vec3 mouth, Vec3 along, Vec3 carried, RandomSource random) { mist(mouth, along, carried, ModParticles.WYVERN_POLLEN.get(), ModParticles.WYVERN_PETAL.get(), 5, 24, Integer.MAX_VALUE, random); }
    private static void mist(Vec3 mouth, Vec3 along, Vec3 carried, SimpleParticleType haze, SimpleParticleType bit, int each, int many, int most, RandomSource random) {
        mouth = mouth.add(along.scale(CLEAR));
        for (int i = 0; i < many; i++) {
            boolean rime = i % each == 0;
            Vec3 own = along.scale(1.15 + random.nextDouble() * .75).add(stray(random), stray(random), stray(random));
            Vec3 was = mouth.add(own.scale(random.nextDouble())), at = was.add(carried), v = carried.add(own);
            var one = Minecraft.getInstance().particleEngine.createParticle(rime ? bit : haze, at.x, at.y, at.z, v.x, v.y, v.z);
            if (one == null) continue;
            one.setParticleSpeed(v.x, v.y, v.z);
            var before = (ParticleAccessor) one;
            before.merlins_inferno$setXo(was.x);
            before.merlins_inferno$setYo(was.y);
            before.merlins_inferno$setZo(was.z);
            one.setLifetime(Math.min(most, Math.min(one.getLifetime(), lasting(carried.length(), false))));
        }
    }
    /** The body of it, as far and as wide as it strikes; {@code open} blocks off something stops it. */
    public static void stream(WyvernSpecies.Kind breath, Vec3 mouth, Vec3 along, Vec3 carried, dev.zsskayr.merlins_inferno.entity.wyvern.BreathShape shape, double open, RandomSource random) {
        WyvernPlume.stream(breath, mouth.add(along.scale(CLEAR)), along, carried, shape, open, random);
    }
    /** All round it while it blows, out over the ground from under it to where that ends. */
    public static void around(Vec3 core, double up, double most, Vec3 carried, WyvernSpecies.Kind breath, RandomSource random) { WyvernPlume.around(breath, core, up, most, carried, random); }
    /** The same of a wave of wind: a ring over the ground that ends where it does. */
    public static void swept(Vec3 core, double up, double most, Vec3 carried, WyvernGale.Charge charge) { WyvernGale.around(Minecraft.getInstance().level, core.subtract(0, up * .7, 0), most, carried, charge); }
    /** A spine of ice on its way from a wing. */
    public static void spine(Vec3 from, Vec3 to) { WyvernGale.spine(Minecraft.getInstance().level, from, to); }
    /** Thorns off a tail, all over the place they are thrown at. */
    public static void thorns(Vec3[] from, Vec3 to, double wide) { WyvernGale.thorns(Minecraft.getInstance().level, from, to, wide); }
    /** A puff of petals where one goes out of sight, or comes back. */
    public static void petals(Vec3 at, double wide, Vec3 carried, RandomSource random) {
        for (int i = 0; i < 40; i++) {
            Vec3 out = new Vec3(random.nextGaussian(), random.nextGaussian() * .5, random.nextGaussian()).scale(wide * .4), v = out.scale(.05).add(carried);
            Minecraft.getInstance().particleEngine.createParticle(ModParticles.WYVERN_PETAL.get(), at.x + out.x, at.y + out.y, at.z + out.z, v.x, v.y, v.z);
        }
    }
    /** A wave of pressed air out of a gust; in the rain, with lightning on its edge. */
    public static void gust(dev.zsskayr.merlins_inferno.entity.wyvern.WindPulse pulse, dev.zsskayr.merlins_inferno.entity.wyvern.BreathShape shape, double open, WyvernGale.Charge charge, RandomSource random) {
        WyvernGale.pulse(Minecraft.getInstance().level, pulse, charge);
        WyvernPlume.gust(pulse.from(), pulse.along(), pulse.carried(), shape, open, random);
    }
    /** A shot, which ends in something or {@code struck} someone that far off. */
    public static void shot(Vec3 mouth, Vec3 along, double far, boolean struck, Vec3 carried, WyvernGale.Charge charge) { WyvernGale.shot(Minecraft.getInstance().level, mouth, along, far, struck, carried, charge); }
    /** The breath that throws it: great rings it goes through. */
    public static void burst(Vec3 mouth, Vec3 ahead, Vec3 carried, WyvernGale.Charge charge) { WyvernGale.thrown(Minecraft.getInstance().level, mouth, ahead, carried, charge); }
    /** The barrier giving way, for those that breathe wind. */
    public static void barrier(Vec3 at, Vec3 ahead, Vec3 speed, WyvernGale.Charge charge) { WyvernGale.barrier(Minecraft.getInstance().level, at, ahead, speed, charge); }
    /** Lightning out of the sky into it. */
    public static void strike(java.util.function.Supplier<Vec3> on, WyvernGale.Charge charge) { WyvernGale.strike(Minecraft.getInstance().level, on, charge); }
    /** The lightning a charged bolt leaves behind the ends of its wings and of its tail. */
    public static void trail(Vec3[] from, Vec3[] to, WyvernGale.Charge charge) {
        Vec3 middle = to[0].add(to[1]).scale(.5);
        for (int i = 0; i < to.length; i++) WyvernGale.trail(Minecraft.getInstance().level, from[i], to[i], to[i].subtract(middle).normalize(), charge);
    }
    private static double stray(RandomSource random) { return (random.nextDouble() - .5) * .2; }
    /** Ticks a flame may last: the air slows it, and one that lasted longer would be overtaken by the animal that blew it. */
    static int lasting(double carried, boolean spark) { return (int) Math.min(spark ? 16 : 100, 55 / Math.max(carried, .1)); }
}
