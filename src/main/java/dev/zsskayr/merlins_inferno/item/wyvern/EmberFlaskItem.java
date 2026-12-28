package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.entity.wyvern.BreathShape;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.TntBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * A Solstice's fire in a flask: it holds ember and heats as it is used, until it burns the hand that holds it. It throws
 * embers, lights and melts, feeds a furnace without being used up, and with a bonded Solstice breathes a small fire.
 */
public class EmberFlaskItem extends CharmItem {
    /** The heat at which each of its three stages begins: warm, hot, white hot. */
    public static final float WARM = 25, HOT = 55, WHITE = 85;
    /** Ticks a flask takes from white hot to cold, where the land neither helps nor hinders. */
    private static final float COOLS = 900;
    private static final float TAP = 3, BOMB = 20, SMELT = 10, BREATH = .8F;
    private static final int CHARGED = 20, BREATHES_AT = 8;
    /** How far its fire goes and how it opens. */
    private static final BreathShape FIRE = new BreathShape(6, .2, .1, 1);
    private static final String FILLING = "merlins_inferno_flask_filling", BURNING = "merlins_inferno_flask_burns";

    public EmberFlaskItem(Properties properties) { super(properties); }

    @Override public WyvernSpecies species() { return WyvernSpecies.SOLSTICE; }
    public static int stage(ItemStack stack) {
        float heat = state(stack).heat();
        return heat >= WHITE ? 3 : heat >= HOT ? 2 : heat >= WARM ? 1 : 0;
    }
    private static void heats(ItemStack stack, float by) { set(stack, state(stack).fill(), state(stack).heat() + by); }
    private static void sound(Level level, Player player, SoundEvent sound, float volume) {
        level.playSound(null, player.getX(), player.getY(), player.getZ(), sound, SoundSource.PLAYERS, volume, .9F + level.random.nextFloat() * .2F);
    }

    /** How fast it cools there, as a share of the usual. */
    private static float cooling(Level level, net.minecraft.world.entity.Entity bearer) {
        BlockPos at = bearer.blockPosition();
        float rate = CharmEnv.hot(level) ? .5F : 1;
        if (CharmEnv.cold(level, at)) rate *= 1.7F;
        if (level.isRainingAt(at.above())) rate *= 1.5F;
        if (bearer instanceof Player player && player.getInventory().contains(one -> one.is(ModItems.FROST_LANTERN.get()) && tempered(one))) rate *= 1.6F;
        return rate;
    }
    @Override protected void passes(ItemStack stack, Level level, net.minecraft.world.entity.Entity bearer, long ticks) {
        if (bearer.isInWaterOrBubble() && bearer instanceof LivingEntity living && (living.getMainHandItem() == stack || living.getOffhandItem() == stack)) {
            set(stack, state(stack).fill() - ticks * .1F, state(stack).heat() - ticks * .5F);
            return;
        }
        heats(stack, -ticks * CharmState.MOST / COOLS * cooling(level, bearer));
    }
    @Override protected void held(ItemStack stack, Level level, LivingEntity by) {
        if (by.getTicksFrozen() > 0) by.setTicksFrozen(Math.max(0, by.getTicksFrozen() - 4)); // no cold takes whoever holds it
        if (!(by instanceof Player player) || player.hasInfiniteMaterials()) return;
        var data = player.getPersistentData();
        if (stage(stack) < 3) {
            data.remove(BURNING);
            if (stage(stack) == 2 && player.tickCount % 100 == 0) sound(level, player, ModSounds.EMBER_HOT.get(), .4F);
            return;
        }
        if (level instanceof ServerLevel server && player.tickCount % 4 == 0)
            server.sendParticles(ParticleTypes.SMOKE, player.getX(), player.getY(.6), player.getZ(), 2, .2, .2, .2, .01);
        if (player.tickCount % 20 != 0) return;
        int burns = data.getInt(BURNING) + 1;
        data.putInt(BURNING, burns);
        player.hurt(player.damageSources().onFire(), Math.min(burns, 6));
        sound(level, player, ModSounds.EMBER_BURN.get(), .8F);
    }

    @Override public InteractionResult useOn(UseOnContext context) {
        Player player = context.getPlayer();
        ItemStack stack = context.getItemInHand();
        if (player == null || !tempered(stack)) return InteractionResult.PASS;
        Level level = context.getLevel();
        BlockPos pos = context.getClickedPos();
        BlockState state = level.getBlockState(pos);
        if (state.is(BlockTags.FIRE) || state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT)) {
            start(player, context.getHand(), true);
            return InteractionResult.CONSUME;
        }
        if (state.is(Blocks.SNOW) || state.is(Blocks.SNOW_BLOCK) || state.is(Blocks.POWDER_SNOW) || state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE)) {
            if (!player.mayBuild() || !level.mayInteract(player, pos) || !spend(player, stack, TAP)) return InteractionResult.FAIL;
            if (!level.isClientSide) {
                level.setBlockAndUpdate(pos, state.is(Blocks.ICE) || state.is(Blocks.FROSTED_ICE) ? Blocks.WATER.defaultBlockState() : Blocks.AIR.defaultBlockState());
                sound(level, player, ModSounds.EMBER_HOT.get(), .7F);
                heats(stack, 4);
            }
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        if (state.getBlock() instanceof TntBlock) {
            if (!player.mayBuild() || !spend(player, stack, TAP)) return InteractionResult.FAIL;
            state.onCaughtFire(level, pos, context.getClickedFace(), player);
            level.setBlock(pos, Blocks.AIR.defaultBlockState(), 11);
            return InteractionResult.sidedSuccess(level.isClientSide);
        }
        // campfires, candles and portals are lit as with flint and steel
        boolean unlit = CampfireBlock.canLight(state) || net.minecraft.world.level.block.CandleBlock.canLight(state) || net.minecraft.world.level.block.CandleCakeBlock.canLight(state);
        if ((unlit || state.is(Blocks.OBSIDIAN)) && state(stack).fill() >= TAP) {
            InteractionResult lit = Items.FLINT_AND_STEEL.useOn(context);
            if (lit.consumesAction()) spend(player, stack, TAP);
            return lit;
        }
        return InteractionResult.PASS;
    }
    private static void start(Player player, InteractionHand hand, boolean filling) {
        player.getPersistentData().putBoolean(FILLING, filling);
        player.startUsingItem(hand);
    }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        if (!tempered(stack)) return InteractionResultHolder.pass(stack);
        var at = CharmAim.block(player, player.blockInteractionRange(), ClipContext.Fluid.SOURCE_ONLY);
        if (at.getType() == HitResult.Type.BLOCK && level.getFluidState(at.getBlockPos()).is(FluidTags.LAVA)) {
            if (!level.isClientSide) {
                set(stack, state(stack).fill() + 40, state(stack).heat() + 20);
                sound(level, player, ModSounds.EMBER_REFILL.get(), 1);
            }
            player.getCooldowns().addCooldown(this, 10);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        start(player, hand, false);
        return InteractionResultHolder.consume(stack);
    }
    @Override public int getUseDuration(ItemStack stack, LivingEntity user) { return 72000; }

    @Override public void onUseTick(Level level, LivingEntity user, ItemStack stack, int left) {
        if (!(user instanceof Player player)) return;
        int used = getUseDuration(stack, user) - left;
        if (player.getPersistentData().getBoolean(FILLING)) {
            var at = CharmAim.block(player, player.blockInteractionRange(), ClipContext.Fluid.NONE);
            if (at.getType() != HitResult.Type.BLOCK || level.isClientSide) return;
            BlockState state = level.getBlockState(at.getBlockPos()), over = level.getBlockState(at.getBlockPos().relative(at.getDirection()));
            boolean fire = over.is(BlockTags.FIRE) || state.getBlock() instanceof CampfireBlock && state.getValue(CampfireBlock.LIT);
            if (!fire) return;
            set(stack, state(stack).fill() + 1, state(stack).heat());
            if (used % 20 == 0) sound(level, player, ModSounds.EMBER_REFILL.get(), .5F);
            return;
        }
        if (!upgraded(stack)) {
            // it swells until it is ready; a tap is over before that is heard
            if (used == 4 && !level.isClientSide && state(stack).fill() >= BOMB) sound(level, player, ModSounds.EMBER_CHARGE.get(), .8F);
            return;
        }
        if (used < BREATHES_AT) return;
        if (!spend(player, stack, BREATH)) {
            player.stopUsingItem();
            return;
        }
        if (level.isClientSide) {
            // a Solstice's own fire, cut to the reach of the flask
            Vec3 look = player.getLookAngle(), mouth = player.getEyePosition().add(look.scale(.1)).add(0, -.3, 0), carried = player.position().subtract(player.xOld, player.yOld, player.zOld);
            dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.blow(mouth, look, carried, 9, 4, level.random);
            dev.zsskayr.merlins_inferno.client.wyvern.WyvernFlame.stream(WyvernSpecies.Kind.FIRE, mouth, look, carried, FIRE, FIRE.reach(), level.random);
            return;
        }
        heats(stack, 1.1F);
        if (used % 10 == 0) sound(level, player, ModSounds.EMBER_BREATH.get(), .9F);
        if (used % 5 != 0) return;
        float harm = stage(stack) >= 2 ? 4 : 3;
        for (LivingEntity victim : CharmAim.cone(player, 6, 22)) {
            if (victim.fireImmune()) continue;
            victim.igniteForSeconds(3);
            victim.hurt(player.damageSources().source(net.minecraft.world.damagesource.DamageTypes.IN_FIRE, player), harm);
        }
    }

    @Override public void releaseUsing(ItemStack stack, Level level, LivingEntity user, int left) {
        if (!(user instanceof Player player) || player.getPersistentData().getBoolean(FILLING)) return;
        int used = getUseDuration(stack, user) - left;
        if (upgraded(stack) && used >= BREATHES_AT) return;
        boolean bomb = !upgraded(stack) && used >= CHARGED && (player.hasInfiniteMaterials() || state(stack).fill() >= BOMB);
        if (!spend(player, stack, bomb ? BOMB : TAP)) return;
        player.getCooldowns().addCooldown(this, bomb ? 30 : 8);
        if (level.isClientSide) return;
        sound(level, player, ModSounds.EMBER_THROW.get(), .7F);
        EmberFlask ember = new EmberFlask(level, player);
        ember.setItem(bomb ? stack.copy() : new ItemStack(Items.BLAZE_POWDER));
        ember.big(bomb);
        ember.shootFromRotation(player, player.getXRot(), player.getYRot(), bomb ? -10 : 0, bomb ? .9F : 1.6F, 1);
        level.addFreshEntity(ember);
        heats(stack, bomb ? 22 : 6);
    }

    // in a furnace it is fuel that is not used up
    @Override public int getBurnTime(ItemStack stack, RecipeType<?> type) { return tempered(stack) && state(stack).fill() >= SMELT ? 200 : 0; }
    @Override public boolean hasCraftingRemainingItem(ItemStack stack) { return tempered(stack); }
    @Override public ItemStack getCraftingRemainingItem(ItemStack stack) {
        ItemStack left = stack.copy();
        set(left, state(stack).fill() - SMELT, state(stack).heat() + 15);
        left.set(ModDataComponents.TEMPERED.get(), true);
        return left;
    }
}
