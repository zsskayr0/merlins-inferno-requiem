package dev.zsskayr.merlins_inferno.item;

import java.util.ArrayList;
import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.Equipable;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DispenserBlock;
import net.neoforged.neoforge.common.NeoForgeMod;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.compat.OptionalCurios;
import dev.zsskayr.merlins_inferno.portal.ElysiumDimension;
import dev.zsskayr.merlins_inferno.registry.ModAttachments;
import dev.zsskayr.merlins_inferno.registry.ModDataComponents;

/**
 * Gracious Halo: a halo of grace that lets its wearer fly like in Creative, for as long as it holds charge. It has no
 * durability - it has a charge, shown as the item's bar - and flying spends it, a tick of charge per tick in the air in the
 * Overworld, twice that in the Nether, three times in Oblivion and nothing in El'ysium (boosting costs the same factor). It is worn in the helmet slot, or in the Curios head slot (see {@code data/curios/tags/item/head.json}).
 * <p>
 * It is fed in two places: El'ysium feeds every halo the player carries, quickly (and flying there costs nothing), and a
 * {@link dev.zsskayr.merlins_inferno.block.VirtueAltarBlock Virtue Altar} feeds those of whoever stands near it, slowly.
 * When the charge runs out in the air the wearer gets a few seconds of Slow Falling, so the grace lets them down gently.
 * The flight itself is NeoForge's {@code creative_flight} attribute, held by a transient modifier for as long as a charged
 * halo is worn, so it never fights over the player's abilities with any other source of flight.
 */
public final class GraciousHaloItem extends Item implements Equipable {
    /** A full halo: thirty minutes in the air (36000 ticks). */
    public static final int MAX_CHARGE = 36000;
    /** The charge a Virtue Altar gives per tick to each halo of a player near it: empty to full in 5 minutes. */
    public static final double ALTAR_RECHARGE_PER_TICK = 6.0;
    /** The charge El'ysium gives per tick to each halo a player carries: empty to full in 30 seconds. */
    public static final int ELYSIUM_RECHARGE_PER_TICK = 60;
    /** Under this charge (a tenth) the wearer is warned once. */
    public static final int LOW_CHARGE = MAX_CHARGE / 10;
    /** How long the Slow Falling lasts when the charge runs out in the air. */
    private static final int SOFT_LANDING_TICKS = 200;
    /** How often El'ysium feeds the halos (ticks); each feeding gives this many ticks' worth. */
    private static final int ELYSIUM_PULSE_TICKS = 5;

    /** The boost: the flying speed is multiplied for a second and a half, costing a hundredth of a full halo (18 seconds of flight), with four seconds of cooldown from the press. */
    public static final int BOOST_COST = MAX_CHARGE / 100;
    private static final int BOOST_DURATION_TICKS = 30;
    /** Vanilla's flying speed, and what the boost raises it to (four times). */
    private static final float FLY_SPEED = 0.05F;
    private static final float BOOST_FLY_SPEED = FLY_SPEED * 4.0F;
    private static final int BOOST_COOLDOWN_TICKS = 80;

    /** What flying and boosting cost in each world, times the base: the Nether is twice as hungry, Oblivion three times, El'ysium costs nothing. */
    private static final WingsProfile.PerWorld COST = new WingsProfile.PerWorld(1, 2, 3, 0);

    private static final ResourceLocation FLIGHT_MODIFIER = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "gracious_halo_flight");

    public GraciousHaloItem(Properties properties) {
        super(properties.stacksTo(1));
        DispenserBlock.registerBehavior(this, ArmorItem.DISPENSE_ITEM_BEHAVIOR);
    }

    // --- charge ---

    /** The charge of a halo; a stack that never had one is full. */
    public static int charge(ItemStack halo) {
        return Mth.clamp(halo.getOrDefault(ModDataComponents.HALO_CHARGE, MAX_CHARGE), 0, MAX_CHARGE);
    }

    public static void setCharge(ItemStack halo, int charge) {
        halo.set(ModDataComponents.HALO_CHARGE, Mth.clamp(charge, 0, MAX_CHARGE));
    }

    public static int percent(ItemStack halo) {
        return Math.round(100.0F * charge(halo) / MAX_CHARGE);
    }

    // --- where a halo is ---

    /** The halo the entity wears: the helmet slot first, then the Curios slots; empty when it wears none. */
    public static ItemStack find(LivingEntity entity) {
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (head.getItem() instanceof GraciousHaloItem) return head;
        for (ItemStack stack : OptionalCurios.equipped(entity)) if (stack.getItem() instanceof GraciousHaloItem) return stack;
        return ItemStack.EMPTY;
    }

    /** The halo to draw: like {@link #find}, but one hidden with its Curios slot's eye toggle is skipped. */
    public static ItemStack findVisible(LivingEntity entity) {
        ItemStack head = entity.getItemBySlot(EquipmentSlot.HEAD);
        if (head.getItem() instanceof GraciousHaloItem) return head;
        for (ItemStack stack : OptionalCurios.visible(entity)) if (stack.getItem() instanceof GraciousHaloItem) return stack;
        return ItemStack.EMPTY;
    }

    /** Every halo the player carries: worn, in the Curios slots, or anywhere in the inventory. */
    private static List<ItemStack> carried(Player player) {
        List<ItemStack> halos = new ArrayList<>(2);
        var inventory = player.getInventory();
        for (int i = 0; i < inventory.getContainerSize(); i++) {
            ItemStack stack = inventory.getItem(i);
            if (stack.getItem() instanceof GraciousHaloItem) halos.add(stack);
        }
        for (ItemStack stack : OptionalCurios.equipped(player)) if (stack.getItem() instanceof GraciousHaloItem) halos.add(stack);
        return halos;
    }

    // --- feeding ---

    /** Gives every halo the player carries {@code amount} charge; true when any of them was below full and took some. */
    public static boolean recharge(Player player, int amount) {
        boolean fed = false;
        for (ItemStack halo : carried(player)) {
            int charge = charge(halo);
            if (charge < MAX_CHARGE) {
                setCharge(halo, charge + amount);
                fed = true;
            }
        }
        return fed;
    }

    // --- flight ---

    /** One server tick of a player: El'ysium feeds their halos, and the worn halo gives or takes away the flight and is spent by it. */
    public static void tick(ServerPlayer player) {
        boolean elysium = player.level().dimension() == ElysiumDimension.LEVEL;
        if (elysium && player.level().getGameTime() % ELYSIUM_PULSE_TICKS == 0L) {
            recharge(player, ELYSIUM_RECHARGE_PER_TICK * ELYSIUM_PULSE_TICKS);
        }
        ItemStack worn = find(player);
        boolean active = !worn.isEmpty() && charge(worn) > 0;
        setFlight(player, active);
        tickBoost(player);
        int cost = costFactor(player.level());
        if (active && cost > 0 && player.getAbilities().flying && !player.isCreative()) {
            spend(player, worn, cost);
        }
    }

    /** How many times the base cost flying costs in this world (0 where it is free). */
    private static int costFactor(Level level) {
        return (int) Math.round(COST.in(level));
    }

    /** Whether the player's halo can boost right now: flying, worn, off cooldown and with the charge for it (the boost costs more where flying does). */
    public static boolean canBoost(Player player) {
        ItemStack worn = find(player);
        return !worn.isEmpty() && player.getAbilities().flying && !player.getCooldowns().isOnCooldown(worn.getItem())
                && charge(worn) >= BOOST_COST * costFactor(player.level());
    }

    /** Server side of the boost key: flies a flying player faster for a few seconds (see {@link #tickBoost}), for a bite of the charge. */
    public static void tryBoost(Player player) {
        if (!(player instanceof ServerPlayer) || !canBoost(player)) return;
        ItemStack worn = find(player);
        if (!player.isCreative()) {
            setCharge(worn, charge(worn) - BOOST_COST * costFactor(player.level()));
        }
        player.getCooldowns().addCooldown(worn.getItem(), BOOST_COOLDOWN_TICKS);
        player.setData(ModAttachments.HALO_BOOST_UNTIL, player.level().getGameTime() + BOOST_DURATION_TICKS);
        player.level().playSound(null, player.getX(), player.getY(), player.getZ(), SoundEvents.AMETHYST_BLOCK_RESONATE, SoundSource.PLAYERS, 1.0F, 1.4F);
    }

    /**
     * Keeps the flying speed at the boost's while it lasts and puts it back after. The speed is part of the player's abilities (which
     * are saved), so a boost cut short by a relogin is undone here too: a speed that is the boost's with no boost running is reset.
     */
    private static void tickBoost(ServerPlayer player) {
        boolean boosted = player.level().getGameTime() < player.getData(ModAttachments.HALO_BOOST_UNTIL);
        float speed = player.getAbilities().getFlyingSpeed();
        if (boosted && speed != BOOST_FLY_SPEED) {
            player.getAbilities().setFlyingSpeed(BOOST_FLY_SPEED);
            player.onUpdateAbilities();
        } else if (!boosted && speed == BOOST_FLY_SPEED) {
            player.getAbilities().setFlyingSpeed(FLY_SPEED);
            player.onUpdateAbilities();
        }
    }

    /** A tick in the air: {@code cost} charge, a warning at a tenth, and a soft landing when it is gone. */
    private static void spend(ServerPlayer player, ItemStack worn, int cost) {
        int before = charge(worn);
        int after = Math.max(0, before - cost);
        setCharge(worn, after);
        if (before >= LOW_CHARGE && after < LOW_CHARGE) {
            player.displayClientMessage(Component.translatable("message.merlins_inferno.gracious_halo.fading"), true);
        }
        if (after <= 0) {
            player.addEffect(new MobEffectInstance(MobEffects.SLOW_FALLING, SOFT_LANDING_TICKS, 0, false, false, true));
            player.displayClientMessage(Component.translatable("message.merlins_inferno.gracious_halo.spent"), true);
        }
    }

    private static void setFlight(ServerPlayer player, boolean on) {
        AttributeInstance flight = player.getAttribute(NeoForgeMod.CREATIVE_FLIGHT);
        if (flight == null) return;
        boolean has = flight.hasModifier(FLIGHT_MODIFIER);
        if (on && !has) {
            flight.addTransientModifier(new AttributeModifier(FLIGHT_MODIFIER, 1.0, AttributeModifier.Operation.ADD_VALUE));
        } else if (!on && has) {
            flight.removeModifier(FLIGHT_MODIFIER);
            if (!player.mayFly() && player.getAbilities().flying) {
                player.getAbilities().flying = false;
                player.onUpdateAbilities();
            }
        }
    }

    // --- the item ---

    @Override public boolean isBarVisible(ItemStack stack) { return charge(stack) < MAX_CHARGE; }

    @Override public int getBarWidth(ItemStack stack) { return Math.round(13.0F * charge(stack) / MAX_CHARGE); }

    /** Dull when it is nearly empty, bright gold when it is full. */
    @Override public int getBarColor(ItemStack stack) {
        float full = (float) charge(stack) / MAX_CHARGE;
        int r = Mth.lerpInt(full, 0x78, 0xFF);
        int g = Mth.lerpInt(full, 0x70, 0xE0);
        int b = Mth.lerpInt(full, 0x5A, 0x7A);
        return r << 16 | g << 8 | b;
    }

    @Override public EquipmentSlot getEquipmentSlot() { return EquipmentSlot.HEAD; }

    @Override public InteractionResultHolder<ItemStack> use(Level level, Player player, InteractionHand hand) {
        return swapWithEquipmentSlot(this, level, player, hand);
    }

    @Override public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
        tooltip.add(Component.translatable(getDescriptionId() + ".tooltip").withStyle(ChatFormatting.DARK_GRAY));
    }
}
