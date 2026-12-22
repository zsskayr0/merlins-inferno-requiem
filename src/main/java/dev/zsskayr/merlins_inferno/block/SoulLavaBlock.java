package dev.zsskayr.merlins_inferno.block;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.event.EbonyArmorHandler;
import dev.zsskayr.merlins_inferno.mark.DemonifiedWard;
import dev.zsskayr.merlins_inferno.registry.ModEffects;
import dev.zsskayr.merlins_inferno.registry.ModFluids;
import dev.zsskayr.merlins_inferno.registry.ModTags;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.damagesource.DamageType;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.FlowingFluid;

/**
 * Soul Lava burns whatever falls in, like lava, and then burns what lava cannot: no Fire Resistance, no immunity to fire
 * and no armour but a full set of Ebony keeps a living body whole in it. It also demonifies whoever it touches, see
 * {@link DemonifiedWard} for what keeps that off.
 * <p>
 * Two kinds are spared. Whatever is tagged {@code merlins_inferno:soul_lava_dwellers} lives in it (the Cinder, the
 * Krandal), and so does whoever rides one. And a
 * creature that walks on lava (the Hyde, a strider) walks on this too, unharmed for as long as it stays on top: once it
 * is under, it burns like anything else.
 */
public class SoulLavaBlock extends LiquidBlock {
    public static final ResourceKey<DamageType> BURN = ResourceKey.create(Registries.DAMAGE_TYPE,
            ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "soul_lava"));
    /** Damage of one burn; a body is burnt again as soon as it can be hurt again, twice a second. */
    public static final float DAMAGE = 6.0F;
    /** Demonified IV, renewed while the touch lasts. */
    public static final int TAINT_AMPLIFIER = LyriumRadiance.INNER_AMPLIFIER, TAINT_TICKS = LyriumRadiance.DURATION_TICKS;
    /** How much of its height a walker on lava may sink before it counts as under. */
    private static final double AFLOAT = 0.6;

    public SoulLavaBlock(FlowingFluid fluid, Properties properties) {
        super(fluid, properties);
    }

    @Override
    protected void entityInside(BlockState state, Level level, BlockPos pos, Entity entity) {
        if (!(entity instanceof LivingEntity living)) {
            if (!entity.fireImmune()) {
                entity.lavaHurt();
            }
            return;
        }
        if (level.isClientSide() || !living.isAlive() || spared(living, state)) {
            return;
        }
        if (!living.fireImmune()) {
            living.lavaHurt();
        }
        if (!EbonyArmorHandler.wearsFullSet(living)) {
            living.hurt(level.damageSources().source(BURN), DAMAGE);
        }
        taint(living);
    }

    private static boolean spared(LivingEntity living, BlockState state) {
        if (living.getType().is(ModTags.EntityTypes.SOUL_LAVA_DWELLERS)) {
            return true;
        }
        // Whoever rides a dweller goes where it goes.
        if (living.getVehicle() != null && living.getVehicle().getType().is(ModTags.EntityTypes.SOUL_LAVA_DWELLERS)) {
            return true;
        }
        return living.canStandOnFluid(state.getFluidState())
                && living.getFluidTypeHeight(ModFluids.SOUL_LAVA_TYPE.get()) < AFLOAT * living.getBbHeight();
    }

    private static void taint(LivingEntity living) {
        if (!RedLyriumRadiance.isHuman(living) || DemonifiedWard.isImmune(living)) {
            return;
        }
        MobEffectInstance current = living.getEffect(ModEffects.DEMONIFIED);
        if (current == null || current.getAmplifier() < TAINT_AMPLIFIER || current.getDuration() < TAINT_TICKS / 2) {
            living.addEffect(new MobEffectInstance(ModEffects.DEMONIFIED, TAINT_TICKS, TAINT_AMPLIFIER));
        }
    }
}
