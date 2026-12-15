package dev.zsskayr.merlins_inferno.item;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;
import dev.zsskayr.merlins_inferno.vessel.CreatureVessels;
import dev.zsskayr.merlins_inferno.vessel.SoulContents;
import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/**
 * Holds one creature, any number of times over. Empty or filled is the {@code soul_contents} component; the creature
 * itself lives in the ledger (see {@code vessel.VesselLedger}). Storing is handled by {@code vessel.VesselEvents}.
 */
public final class SoulVesselItem extends Item {
    /** Only the two icon glyphs: the text itself stays in the game's own font. */
    private static final ResourceLocation ICONS = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "soul_icons");

    public SoulVesselItem(Properties properties) {
        super(properties);
    }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        ItemStack stack = player.getItemInHand(hand);
        SoulContents contents = stack.get(ModDataComponents.SOUL_CONTENTS.get());
        if (contents == null) return InteractionResultHolder.pass(stack);
        // Source fluids too: a creature that walks on lava can be set down on it.
        var hit = getPlayerPOVHitResult(level, player, ClipContext.Fluid.SOURCE_ONLY);
        if (hit.getType() != HitResult.Type.BLOCK) {
            if (!player.isSecondaryUseActive()) return InteractionResultHolder.pass(stack);
            if (!level.isClientSide) showProfile(player, contents);
            return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
        }
        if (player instanceof ServerPlayer owner && CreatureVessels.release(owner, stack, hit)) {
            player.getCooldowns().addCooldown(this, 10);
        }
        return InteractionResultHolder.sidedSuccess(stack, level.isClientSide);
    }

    /** Read only. The full Creature Profile screen will take this over when it exists. */
    private static void showProfile(Player player, SoulContents contents) {
        for (Component line : lines(contents)) player.sendSystemMessage(line);
        for (Component line : contents.profile()) player.sendSystemMessage(line.copy().withStyle(ChatFormatting.GRAY));
    }

    /** The creature's own name, when it has one, above its breed and species: "Morrigan", then "Carmite Hyde". */
    private static List<Component> lines(SoulContents contents) {
        var lines = new java.util.ArrayList<Component>();
        contents.name().ifPresent(name -> lines.add(name.copy().withStyle(style -> style.withColor(0xE8D9B5))));
        lines.add(Component.empty().append(contents.variant()).append(" ").append(contents.species())
                .withStyle(ChatFormatting.GRAY));
        lines.add(meter("\uE000", contents.health(), contents.maxHealth()));
        if (contents.maxStamina() > 0) lines.add(meter("\uE001", contents.stamina(), contents.maxStamina()));
        return lines;
    }

    private static Component meter(String icon, int value, int max) {
        return Component.empty()
                .append(Component.literal(icon).withStyle(style -> style.withFont(ICONS).withColor(ChatFormatting.WHITE)))
                .append(Component.literal(" " + value + "/" + max).withStyle(ChatFormatting.GRAY));
    }

    @Override
    public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        SoulContents contents = stack.get(ModDataComponents.SOUL_CONTENTS.get());
        if (contents == null) return;
        tooltip.addAll(lines(contents));
    }

    // A filled vessel lying in the world does not rot, burn, blow up or fall out of it.

    @Override
    public boolean canBeHurtBy(ItemStack stack, DamageSource source) {
        return !stack.has(ModDataComponents.SOUL_CONTENTS.get()) && super.canBeHurtBy(stack, source);
    }

    @Override
    public boolean onEntityItemUpdate(ItemStack stack, ItemEntity entity) {
        if (!entity.level().isClientSide && stack.has(ModDataComponents.SOUL_CONTENTS.get())) {
            if (entity.getAge() >= 0) entity.setUnlimitedLifetime();
            if (entity.getY() < entity.level().getMinBuildHeight()) {
                entity.setNoGravity(true);
                entity.setDeltaMovement(Vec3.ZERO);
                entity.teleportTo(entity.getX(), entity.level().getMinBuildHeight() + 2, entity.getZ());
            }
        }
        return false;
    }
}
