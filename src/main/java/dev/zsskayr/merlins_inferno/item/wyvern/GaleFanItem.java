package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.effect.RootedEffect;
import dev.zsskayr.merlins_inferno.network.WyvernCharmPayload;
import dev.zsskayr.merlins_inferno.registry.ModItems;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.sounds.SoundSource;
import net.minecraft.stats.Stats;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.network.PacketDistributor;

/** A Tempest's scales on a stick: one stroke of it throws back whatever stands before its bearer. */
public class GaleFanItem extends Item {
    /** Ticks between two strokes. */
    private static final int WAIT = 60;

    public GaleFanItem(Properties properties) { super(properties); }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        player.getCooldowns().addCooldown(this, WAIT);
        player.awardStat(Stats.ITEM_USED.get(this));
        if (!level.isClientSide) {
            Vec3 eye = player.getEyePosition(), look = player.getLookAngle();
            for (LivingEntity victim : level.getEntitiesOfClass(LivingEntity.class, player.getBoundingBox().inflate(GaleStroke.REACH + 1), one -> Foes.fair(player, one) && !one.isPassenger() && !RootedEffect.great(one))) {
                if (!GaleStroke.before(victim.getBoundingBox().getCenter().subtract(eye), look, victim.getBbWidth() / 2) || !player.hasLineOfSight(victim)) continue;
                double held = 1 - victim.getAttributeValue(Attributes.KNOCKBACK_RESISTANCE);
                if (held <= 0) continue;
                Vec3 out = victim.position().subtract(player.position()).multiply(1, 0, 1);
                out = out.lengthSqr() < .01 ? look.multiply(1, 0, 1).normalize() : out.normalize();
                victim.setDeltaMovement(out.x * GaleStroke.AWAY * held, GaleStroke.UP * held, out.z * GaleStroke.AWAY * held);
                victim.hurtMarked = true;
            }
            level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.WYVERN_GUST.get(), SoundSource.PLAYERS, .9F, 1.35F);
            PacketDistributor.sendToPlayersTrackingEntityAndSelf(player, WyvernCharmPayload.fan(player));
            stack.hurtAndBreak(1, player, LivingEntity.getSlotForHand(hand));
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }
    @Override public boolean isValidRepairItem(ItemStack stack, ItemStack with) { return with.is(ModItems.TEMPEST_SCALE.get()); }
    @Override public int getEnchantmentValue() { return 1; }
}
