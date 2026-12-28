package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.block.BorealIceBlock;
import dev.zsskayr.merlins_inferno.effect.RootedEffect;
import dev.zsskayr.merlins_inferno.entity.wyvern.BreathShape;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.registry.ModBlocks;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.material.Fluids;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.neoforged.neoforge.common.util.BlockSnapshot;
import net.neoforged.neoforge.event.EventHooks;

/**
 * The Winter's Orb, which keeps the name it was first given in worlds and code. A Boreal's cold in the hand: held, still water
 * freezes ahead of its bearer's feet and what hunts them slows; it throws shards, parries, paints ice and, with a bonded Boreal,
 * breathes. It runs on cold, and used too hard it freezes the hand that holds it.
 */
public class FrostLantern extends CharmItem {
    public static final double SLOWS = 4;
    private static final int WIDE = 2, BEAT = 10;
    public static final float BITES = 85;
    /** Ticks a raised parry turns a blow back, and under how many a use is a throw. */
    public static final int PARRIES = 10, TAP = 5;
    private static final float SHARD = 6, ICE = 2, BREATH = 1.2F;
    private static final String MODE = "merlins_inferno_orb_mode", STACKS = "merlins_inferno_frost", SINCE = "merlins_inferno_frost_at";
    private static final int PARRY = 0, BUILD = 1, BREATHE = 2;
    /** How far its frost goes and how it opens. */
    private static final BreathShape FROST = new BreathShape(6, .2, .1, 1);

    public FrostLantern(Properties properties) { super(properties); }

    @Override public WyvernSpecies species() { return WyvernSpecies.BOREAL; }

    public static boolean parrying(Player player) { return player.isUsingItem() && player.getUseItem().getItem() instanceof FrostLantern && player.getPersistentData().getInt(MODE) == PARRY; }

    @Override protected void passes(ItemStack stack, Level level, Entity bearer, long ticks) {
        float rate = .2F;
        if (CharmEnv.hot(level)) rate *= .2F;
        else {
            if (CharmEnv.cold(level, bearer.blockPosition())) rate *= 2;
            if (level.isNight()) rate *= 2;
        }
        set(stack, state(stack).fill() + rate * ticks, state(stack).heat() - .3F * ticks);
    }
    static void chills(ItemStack stack, float by) { set(stack, state(stack).fill(), state(stack).heat() + by); }
    /** Spends cold on a use, which chills the orb. */
    static boolean draws(Player player, ItemStack stack, float cold, float chill) {
        if (!spend(player, stack, cold)) return false;
        if (!player.hasInfiniteMaterials()) chills(stack, chill);
        return true;
    }
    private static void sound(Level level, Player player, SoundEvent sound, float volume) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, .9F + level.random.nextFloat() * .2F);
    }

    @Override protected void held(ItemStack stack, Level level, LivingEntity by) {
        if (!(by instanceof Player player) || player.isSpectator() || !(level instanceof ServerLevel server)) return;
        if (state(stack).heat() >= BITES && !player.hasInfiniteMaterials()) {
            player.setTicksFrozen(player.getTicksRequiredToFreeze() + 4);
            if (player.tickCount % 40 == 0) {
                player.hurt(player.damageSources().freeze(), 2);
                sound(level, player, ModSounds.ORB_FROSTBITE.get(), .8F);
            }
        }
        if (player.onGround() && !player.isPassenger() && player.mayBuild()) freeze(server, player, WIDE, false);
        if (player.tickCount % BEAT != 0) return;
        for (LivingEntity foe : server.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(SLOWS), one -> Foes.hostile(player, one) && player.distanceToSqr(one) <= SLOWS * SLOWS)) {
            foe.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 3 * BEAT, 1, false, false), player);
            server.sendParticles(ParticleTypes.SNOWFLAKE, foe.getX(), foe.getY(.5), foe.getZ(), 2, foe.getBbWidth() / 3, foe.getBbHeight() / 4, foe.getBbWidth() / 3, .01);
        }
    }
    /** The ice melts by itself, as that of Frost Walker does. */
    private static void freeze(ServerLevel level, Player player, int wide, boolean anyWater) {
        BlockPos under = BlockPos.containing(player.getX(), player.getY() - .5, player.getZ());
        var ice = Blocks.FROSTED_ICE.defaultBlockState();
        for (BlockPos near : BlockPos.betweenClosed(under.offset(-wide, 0, -wide), under.offset(wide, 0, wide))) {
            if (near.distSqr(under) > wide * wide + 1 || !level.isLoaded(near)) continue;
            var was = level.getBlockState(near);
            if (!was.is(Blocks.WATER) || was.getFluidState().getType() != Fluids.WATER || !level.getBlockState(near.above()).isAir()) continue;
            BlockPos at = near.immutable();
            if (!level.mayInteract(player, at) || !level.isUnobstructed(ice, at, CollisionContext.empty())
                    || EventHooks.onBlockPlace(player, BlockSnapshot.create(level.dimension(), level, at), Direction.UP)) continue;
            level.setBlockAndUpdate(at, ice);
        }
    }

    private static void start(Player player, InteractionHand hand, int mode) {
        player.getPersistentData().putInt(MODE, mode);
        player.startUsingItem(hand);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (player == null || !tempered(stack) || player.isCrouching() && upgraded(stack)) return InteractionResult.PASS;
        Level level = context.getLevel();
        BlockPos over = context.getClickedPos().relative(context.getClickedFace());
        if (level.getBlockState(over).is(BlockTags.FIRE)) {
            if (!player.mayBuild() || !draws(player, stack, ICE, 2)) return InteractionResult.FAIL;
            level.removeBlock(over, false);
            sound(level, player, ModSounds.ORB_SHARD.get(), .6F);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        start(player, context.getHand(), BUILD);
        return InteractionResult.CONSUME;
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!tempered(stack)) return InteractionResultHolder.pass(stack);
        if (player.isCrouching() && upgraded(stack)) {
            start(player, hand, BREATHE);
            return InteractionResultHolder.consume(stack);
        }
        var at = CharmAim.block(player, player.blockInteractionRange(), ClipContext.Fluid.SOURCE_ONLY);
        if (at.getType() == HitResult.Type.BLOCK && !level.getFluidState(at.getBlockPos()).isEmpty()) {
            BlockPos pos = at.getBlockPos();
            boolean lava = level.getFluidState(pos).is(FluidTags.LAVA);
            if (!player.mayBuild() || !level.mayInteract(player, pos) || !draws(player, stack, SHARD, 4)) return InteractionResultHolder.fail(stack);
            if (!level.isClientSide) {
                if (lava) level.setBlockAndUpdate(pos, Blocks.STONE.defaultBlockState());
                else for (BlockPos near : BlockPos.betweenClosed(pos.offset(-2, 0, -2), pos.offset(2, 0, 2))) {
                    var was = level.getBlockState(near);
                    if (was.is(Blocks.WATER) && was.getFluidState().isSource() && level.getBlockState(near.above()).isAir() && level.mayInteract(player, near))
                        level.setBlockAndUpdate(near.immutable(), Blocks.FROSTED_ICE.defaultBlockState());
                }
                sound(level, player, ModSounds.ORB_BUILD.get(), 1);
            }
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        start(player, hand, PARRY);
        return InteractionResultHolder.consume(stack);
    }
    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }

    @Override public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        if (!(user instanceof Player player)) return;
        int used = getUseDuration(stack, user) - left, mode = player.getPersistentData().getInt(MODE);
        Vec3 look = player.getLookAngle();
        if (mode == BUILD) {
            if (level.isClientSide || used % 3 != 1 || !player.mayBuild()) return;
            paint((ServerLevel) level, player, stack);
        } else if (mode == BREATHE) {
            if (!draws(player, stack, BREATH, .5F)) {
                player.stopUsingItem();
                return;
            }
            if (level.isClientSide) {
                // a Boreal's own frost, cut to the reach of the orb
                Vec3 mouth = player.getEyePosition().add(look.scale(.1)).add(0, -.3, 0), carried = player.position().subtract(player.xOld, player.yOld, player.zOld);
                dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.frost(mouth, look, carried, 9, 4, level.random);
                dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.stream(WyvernSpecies.Kind.ICE, mouth, look, carried, FROST, FROST.reach(), level.random);
                return;
            }
            if (used % 12 == 0) sound(level, player, ModSounds.ORB_BREATH.get(), .9F);
            if (used % 8 != 0) return;
            for (LivingEntity victim : CharmAim.cone(player, 6, 25)) {
                victim.hurt(player.damageSources().freeze(), 2);
                frosts(player, victim);
            }
            frostGround((ServerLevel) level, player);
        } else if (!level.isClientSide) {
            if (!draws(player, stack, .5F, .25F)) player.stopUsingItem();
        }
    }
    private static void paint(ServerLevel level, Player player, ItemStack stack) {
        var hit = CharmAim.block(player, 6, ClipContext.Fluid.NONE);
        BlockPos at;
        if (hit.getType() == HitResult.Type.BLOCK) at = hit.getBlockPos().relative(hit.getDirection());
        else {
            at = BlockPos.containing(player.getEyePosition().add(player.getLookAngle().scale(4)));
            boolean held = false;
            for (Direction side : Direction.values()) if (!level.getBlockState(at.relative(side)).getCollisionShape(level, at.relative(side)).isEmpty()) held = true;
            if (!held) return;
        }
        var was = level.getBlockState(at);
        if (!BorealIceBlock.fits(was) || !level.mayInteract(player, at)) return;
        var ice = ((BorealIceBlock) ModBlocks.BOREAL_ICE.get()).instead(was);
        if (!level.isUnobstructed(ice, at, CollisionContext.empty()) || EventHooks.onBlockPlace(player, BlockSnapshot.create(level.dimension(), level, at), Direction.UP)) return;
        if (!draws(player, stack, ICE, 2)) return;
        level.setBlockAndUpdate(at, ice);
        // a block every three ticks: every other one is heard
        if (level.getGameTime() % 6 < 3) sound(level, player, ModSounds.ORB_BUILD.get(), .4F);
    }
    private static void frostGround(ServerLevel level, Player player) {
        if (!player.mayBuild()) return;
        for (int i = 0; i < 4; i++) {
            Vec3 to = player.getEyePosition().add(player.getLookAngle().scale(1.5 + level.random.nextDouble() * 4.5)).add(level.random.nextGaussian() * .7, 0, level.random.nextGaussian() * .7);
            BlockPos at = BlockPos.containing(to);
            for (int down = 0; down < 4; down++, at = at.below()) {
                if (!level.isEmptyBlock(at)) break;
                if (Blocks.SNOW.defaultBlockState().canSurvive(level, at)) {
                    if (level.mayInteract(player, at)) level.setBlockAndUpdate(at, Blocks.SNOW.defaultBlockState());
                    break;
                }
            }
        }
    }

    @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int left) {
        if (!(user instanceof Player player) || player.getPersistentData().getInt(MODE) != PARRY || getUseDuration(stack, user) - left >= TAP) return;
        if (!draws(player, stack, SHARD, 4)) return;
        player.getCooldowns().addCooldown(this, 8);
        if (!(level instanceof ServerLevel server)) return;
        sound(level, player, ModSounds.ORB_SHARD.get(), .8F);
        LivingEntity victim = CharmAim.along(player, 16);
        Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
        double far = victim == null ? CharmAim.block(player, 16, ClipContext.Fluid.NONE).getLocation().distanceTo(eye) : victim.distanceTo(player);
        for (double d = 1; d < far; d += .5) {
            Vec3 on = eye.add(look.scale(d)).add(0, -.15, 0);
            server.sendParticles(ParticleTypes.SNOWFLAKE, on.x, on.y, on.z, 1, .02, .02, .02, 0);
        }
        if (victim == null) return;
        victim.hurt(player.damageSources().indirectMagic(player, player), 3);
        level.playSound(null, victim.getX(), victim.getY(), victim.getZ(), ModSounds.ORB_HIT.get(), SoundSource.PLAYERS, .8F, 1);
        frosts(player, victim);
    }
    /** Each touch of frost slows more; the third holds it in ice, unless it is too strong for that. */
    static void frosts(Player player, LivingEntity victim) {
        var data = victim.getPersistentData();
        long now = victim.level().getGameTime();
        int stacks = now - data.getLong(SINCE) > 100 ? 1 : data.getInt(STACKS) + 1;
        data.putLong(SINCE, now);
        if (stacks >= 3 && !RootedEffect.strong(victim)) {
            stacks = 0;
            victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 6, false, false), player);
            victim.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 60, 1, false, false), player);
            victim.setTicksFrozen(victim.getTicksRequiredToFreeze() + 60);
            victim.level().playSound(null, victim.getX(), victim.getY(), victim.getZ(), ModSounds.ORB_FREEZE.get(), SoundSource.PLAYERS, 1, 1);
        } else victim.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, Math.min(stacks, 2) - 1, false, false), player);
        data.putInt(STACKS, stacks);
    }
}
