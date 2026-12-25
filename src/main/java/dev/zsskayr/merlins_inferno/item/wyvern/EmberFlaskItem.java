package dev.zsskayr.merlins_inferno.item.wyvern;

import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;

/** A Solstice's fire in a flask. Where it breaks the ground burns: see {@link EmberPool}. */
public class EmberFlaskItem extends Item {
    private static final int WAIT = 20;

    public EmberFlaskItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        level.playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.SPLASH_POTION_THROW, SoundSource.PLAYERS, .5F, .4F / (level.random.nextFloat() * .4F + .8F));
        player.getCooldowns().addCooldown(this, WAIT);
        if (!level.isClientSide) {
            EmberFlask flask = new EmberFlask(level, player);
            flask.setItem(stack);
            flask.shootFromRotation(player, player.getXRot(), player.getYRot(), -10, .9F, 1);
            level.addFreshEntity(flask);
        }
        player.awardStat(Stats.ITEM_USED.get(this));
        stack.consume(1, player);
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
}
