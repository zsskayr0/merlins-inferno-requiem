package dev.zsskayr.merlins_inferno.item.wyvern;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernEntity;
import dev.zsskayr.merlins_inferno.registry.ModSounds;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.BonemealableBlock;
import net.minecraft.world.phys.Vec3;
import net.neoforged.neoforge.event.VanillaGameEvent;
import net.minecraft.world.level.gameevent.GameEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.entity.living.LivingFallEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;

/** What the Moss Mantle does while it is worn. */
@EventBusSubscriber(modid = Merlins_inferno.MODID)
public final class MantleHandler {
    static final String STILL = "merlins_inferno_mantle_still";
    private static final String WAS = "merlins_inferno_mantle_was";
    private static final int TAKES = 40;
    private static final ResourceLocation PACE = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "moss_mantle");
    private MantleHandler() {}

    @SubscribeEvent static void tick(PlayerTickEvent.Post event) {
        Player player = event.getEntity();
        if (!(player.level() instanceof ServerLevel level) || player.tickCount % 5 != 0) return;
        ItemStack stack = MossMantleItem.worn(player);
        var at = player.blockPosition();
        boolean green = !stack.isEmpty() && (CharmEnv.onSoil(level, at) || CharmEnv.amidGreen(level, at));
        pace(player.getAttribute(Attributes.MOVEMENT_SPEED), green, .15, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
        pace(player.getAttribute(Attributes.STEP_HEIGHT), green, .5, AttributeModifier.Operation.ADD_VALUE);
        var data = player.getPersistentData();
        if (stack.isEmpty()) {
            data.remove(STILL);
            return;
        }
        ((MossMantleItem) stack.getItem()).keep(stack, level, player);

        Vec3 now = player.position();
        double moved = now.distanceToSqr(data.getDouble(WAS + "x"), data.getDouble(WAS + "y"), data.getDouble(WAS + "z"));
        data.putDouble(WAS + "x", now.x);
        data.putDouble(WAS + "y", now.y);
        data.putDouble(WAS + "z", now.z);
        boolean quiet = !player.isSprinting() && !player.isPassenger() && (player.isCrouching() || moved < .01) && CharmEnv.amidGreen(level, at);
        int still = quiet ? data.getInt(STILL) + 5 : 0;
        data.putInt(STILL, Math.min(still, 1000));
        if (still < TAKES) return;
        if (MossMantleItem.left(player) <= 15) {
            if (still == TAKES) {
                WyvernEntity.lost(level, player.getBoundingBox());
                level.playSound(null, player.getX(), player.getY(), player.getZ(), ModSounds.MANTLE_VANISH.get(), SoundSource.PLAYERS, .4F, 1);
            }
            MossMantleItem.vanish(player, 15);
        }
        // hidden among green things, it mends
        if (still % 60 == 0) {
            player.removeEffect(MobEffects.POISON);
            player.heal(1);
        }
        if (still % 100 == 0) {
            var near = at.offset(level.random.nextInt(5) - 2, level.random.nextInt(2) - 1, level.random.nextInt(5) - 2);
            var state = level.getBlockState(near);
            if (state.getBlock() instanceof BonemealableBlock && state.isRandomlyTicking()) state.randomTick(level, near, level.random);
        }
    }
    private static void pace(AttributeInstance attribute, boolean on, double by, AttributeModifier.Operation how) {
        if (attribute == null) return;
        if (on) attribute.addOrUpdateTransientModifier(new AttributeModifier(PACE, by, how));
        else attribute.removeModifier(PACE);
    }

    /** Nor is it felt: no sculk hears their steps. */
    @SubscribeEvent static void stepped(VanillaGameEvent event) {
        if (event.getVanillaEvent().is(GameEvent.STEP.key()) && event.getCause() instanceof Player player && !MossMantleItem.worn(player).isEmpty())
            event.setCanceled(true);
    }
    @SubscribeEvent static void fell(LivingFallEvent event) {
        if (event.getEntity() instanceof Player player && !MossMantleItem.worn(player).isEmpty() && CharmEnv.onSoil(player.level(), player.blockPosition()))
            event.setDamageMultiplier(event.getDamageMultiplier() * .25F);
    }
    @SubscribeEvent static void pricked(LivingIncomingDamageEvent event) {
        if (event.getSource().is(net.minecraft.world.damagesource.DamageTypes.SWEET_BERRY_BUSH) && event.getEntity() instanceof Player player && !MossMantleItem.worn(player).isEmpty())
            event.setCanceled(true);
    }
}
