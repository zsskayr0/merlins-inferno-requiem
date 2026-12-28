package dev.zsskayr.merlins_inferno.registry;

import java.util.List;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.DoubleHighBlockItem;
import net.minecraft.world.item.HangingSignItem;
import net.minecraft.world.item.HoeItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.Item.TooltipContext;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.ShovelItem;
import net.minecraft.world.item.SignItem;
import net.minecraft.world.item.SwordItem;
import net.minecraft.world.item.Tiers;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.component.Unbreakable;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.DeferredSpawnEggItem;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.item.AntidoteItem;
import dev.zsskayr.merlins_inferno.item.ChampionSeekerItem;
import dev.zsskayr.merlins_inferno.item.DarkCovenItem;
import dev.zsskayr.merlins_inferno.item.MinorSightPotionItem;
import dev.zsskayr.merlins_inferno.item.GrimmoriumItem;
import dev.zsskayr.merlins_inferno.item.OblivionKeyItem;
import dev.zsskayr.merlins_inferno.item.PandoraBoxItem;
import dev.zsskayr.merlins_inferno.item.SoulOfServingItem;
import dev.zsskayr.merlins_inferno.item.ModTiers;

/**
 * Central registry for every {@code Item} the mod adds (including {@code BlockItem}s,
 * which stay here rather than in {@link ModBlocks} since items are what the player
 * actually interacts with in an inventory).
 * <p>
 * Add new items as {@code public static final} fields below, then call
 * {@link #register(IEventBus)} once from the main mod class.
 */
public final class ModItems {
    public static final DeferredRegister.Items ITEMS = DeferredRegister.createItems(Merlins_inferno.MODID);
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.LavaLensItem> LAVA_LENS = ITEMS.registerItem("lava_lens",
            dev.zsskayr.merlins_inferno.item.LavaLensItem::new);

    // Elytra-style wings boosted by a keybind instead of fireworks (item.WingsItem; what sets each pair apart is its WingsProfile).
    // All three are forged in the Pandora Box, in a chain: a Draconic Heart makes the Tattered Wings (mundane), the Tattered make the
    // Fallen (infernal), the Fallen make the Seraph (angelical). Each mends only in an anvil with its own material (Eldren Ingot,
    // Ebony Bar, Luminite Gem), never by combining two pairs. Durability is the elytra's 432, twice and three times that.
    // Tiers: Tattered < Fallen < Seraph. The Tattered Wings are the weakest pair everywhere (23 s, 15% weaker pull).
    // The Seraph Wings are the best of the mod in every world (7 s, 95% harder pull, 32 min of flight): on an angel's wings one
    // keeps up with a Solstice Wyvern. The Fallen Wings sit between them
    // (13 s, 8 s in Oblivion, 25% harder pull, half the wear), except in El'ysium, where they fly like the Tattered Wings.
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.WingsItem> TATTERED_WINGS = ITEMS.registerItem("tattered_wings",
            props -> new dev.zsskayr.merlins_inferno.item.WingsItem(props.rarity(Rarity.RARE).durability(432),
                    new dev.zsskayr.merlins_inferno.item.WingsProfile(23 * 20, net.minecraft.core.particles.ParticleTypes.CLOUD,
                            wingsTexture("tattered_wings"),
                            new dev.zsskayr.merlins_inferno.item.WingsProfile.PerWorld(1, 1, 2),
                            new dev.zsskayr.merlins_inferno.item.WingsProfile.PerWorld(0.85, 0.85, 0.85).withElysium(0.85), 0.992,
                            ModTags.Items.MUNDANE_WINGS_ARMOR, ModItems.ELDREN_INGOT)));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.WingsItem> SERAPH_WINGS = ITEMS.registerItem("seraph_wings",
            props -> new dev.zsskayr.merlins_inferno.item.WingsItem(props.rarity(Rarity.EPIC).durability(432 * 2),
                    new dev.zsskayr.merlins_inferno.item.WingsProfile(7 * 20, net.minecraft.core.particles.ParticleTypes.END_ROD,
                            wingsTexture("seraph_wings"),
                            new dev.zsskayr.merlins_inferno.item.WingsProfile.PerWorld(0.45, 0.45, 0.45).withElysium(0.45),
                            new dev.zsskayr.merlins_inferno.item.WingsProfile.PerWorld(1.95, 1.95, 1.95).withElysium(1.95), 0.9945,
                            ModTags.Items.SERAPH_WINGS_ARMOR, ModItems.LUMINITE_GEM))); // Oryon Ingot once it exists
    // The Fallen Wings also count as an iron chestplate's worth of armour, with a netherite chestplate's toughness, while worn in the chest slot.
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.WingsItem> FALLEN_WINGS = ITEMS.registerItem("fallen_wings",
            props -> new dev.zsskayr.merlins_inferno.item.WingsItem(props.rarity(Rarity.EPIC).fireResistant().durability(432 * 3)
                    .attributes(net.minecraft.world.item.component.ItemAttributeModifiers.builder().add(
                            net.minecraft.world.entity.ai.attributes.Attributes.ARMOR,
                            new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fallen_wings_armor"), 6.0,
                                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                            net.minecraft.world.entity.EquipmentSlotGroup.CHEST).add(
                            net.minecraft.world.entity.ai.attributes.Attributes.ARMOR_TOUGHNESS,
                            new net.minecraft.world.entity.ai.attributes.AttributeModifier(
                                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "fallen_wings_toughness"), 3.0,
                                    net.minecraft.world.entity.ai.attributes.AttributeModifier.Operation.ADD_VALUE),
                            net.minecraft.world.entity.EquipmentSlotGroup.CHEST).build()),
                    new dev.zsskayr.merlins_inferno.item.WingsProfile(13 * 20, net.minecraft.core.particles.ParticleTypes.SOUL_FIRE_FLAME,
                            wingsTexture("fallen_wings"),
                            new dev.zsskayr.merlins_inferno.item.WingsProfile.PerWorld(0.5, 0.5, 0.5).withElysium(1),
                            new dev.zsskayr.merlins_inferno.item.WingsProfile.PerWorld(1.25, 1.25, 1.25).withElysium(0.85),
                            // 13 s at home and in the Nether, 8 s in Oblivion, 23 s in El'ysium like the Tattered Wings
                            new dev.zsskayr.merlins_inferno.item.WingsProfile.PerWorld(1, 1, 8 / 13.0).withElysium(23 / 13.0), 0.992,
                            ModTags.Items.FALLEN_WINGS_ARMOR, ModItems.EBONY_BAR)));

    private static net.minecraft.resources.ResourceLocation wingsTexture(String name) {
        return net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/entity/wings/" + name + ".png");
    }

    // The mod's in-game guidebook - see item.GrimmoriumItem for what "using" it does.
    public static final DeferredItem<GrimmoriumItem> GRIMMORIUM = ITEMS.registerItem("grimmorium",
            props -> new GrimmoriumItem(props.stacksTo(1)));
    /** Fills in one unwritten entry of the Grimmorium, of the world's Circle or earlier (item.LoosePageItem). */
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.LoosePageItem> LOOSE_PAGE = ITEMS.registerItem("loose_page",
            props -> new dev.zsskayr.merlins_inferno.item.LoosePageItem(props.stacksTo(16)));
    /** Gives part of one unwritten entry, the rest struck through or torn (item.TornNoteItem). */
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.TornNoteItem> TORN_NOTE = ITEMS.registerItem("torn_note",
            props -> new dev.zsskayr.merlins_inferno.item.TornNoteItem(props.stacksTo(16)));

    // --- Rowanwood material set: see ModTiers.SYLVAN / ModArmorMaterials.SYLVAN for the
    // balance rationale (mines like Diamond, hits/blocks like Iron, outlasts both). ---

    public static final DeferredItem<BlockItem> SYLVAN_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SYLVAN_BLOCK, new Item.Properties());
    public static final DeferredItem<Item> SYLVAN_INGOT = ITEMS.registerSimpleItem("sylvan_ingot", new Item.Properties());

    // How Sylvan Ingot is actually obtained: either essence, surrounded by log/leaves/iron in the
    // same shape (see data/merlins_inferno/recipe/sylvan_scrap_from_*.json), crafts into a
    // Sylvan Scrap - which then smelts (or blasts) into the bar itself. Plain items, no
    // in-world behavior of their own.
    // The Rowanwood essences:
    //  - Mundane Essence: early game, obtained from the Druids (DruidEntity#updateTrades - it's
    //    what they hand over, not a currency the player pays them with).
    //  - Fae Essence: dropped by the Dullahan.
    //  - Mundane and Fae both craft the Sylvan Scrap (data/.../recipe/sylvan_scrap_from_*.json).
    public static final DeferredItem<Item> MUNDANE_ESSENCE = ITEMS.registerSimpleItem("mundane_essence", new Item.Properties());
    // Dropped by third-party "fairy" mobs at 10% - see ModTags.EntityTypes.FAIRIES and
    // data/merlins_inferno/loot_modifiers/fae_essence_from_fairies.json (empty tag by default,
    // since this mod doesn't know which fairy-adding mods are installed).
    public static final DeferredItem<Item> FAE_ESSENCE = ITEMS.registerSimpleItem("fae_essence", new Item.Properties());
    // The rune of the Gates (Runic, Mundane, Devil, Angel and Faeric): the key of their Fae-and-stone craft.
    public static final DeferredItem<Item> TRANSMOG_RUNE = ITEMS.registerSimpleItem("transmog_rune", new Item.Properties());
    public static final DeferredItem<Item> SYLVAN_SCRAP = ITEMS.registerSimpleItem("sylvan_scrap", new Item.Properties());

    public static final DeferredItem<SwordItem> SYLVAN_SWORD = ITEMS.registerItem("sylvan_sword",
            props -> new SwordItem(ModTiers.SYLVAN, props.attributes(SwordItem.createAttributes(ModTiers.SYLVAN, 3, -2.4F))));
    public static final DeferredItem<AxeItem> SYLVAN_AXE = ITEMS.registerItem("sylvan_axe",
            props -> new AxeItem(ModTiers.SYLVAN, props.attributes(AxeItem.createAttributes(ModTiers.SYLVAN, 6.0F, -3.1F))));
    public static final DeferredItem<ShovelItem> SYLVAN_SHOVEL = ITEMS.registerItem("sylvan_shovel",
            props -> new ShovelItem(ModTiers.SYLVAN, props.attributes(ShovelItem.createAttributes(ModTiers.SYLVAN, 1.5F, -3.0F))));
    public static final DeferredItem<PickaxeItem> SYLVAN_PICKAXE = ITEMS.registerItem("sylvan_pickaxe",
            props -> new PickaxeItem(ModTiers.SYLVAN, props.attributes(PickaxeItem.createAttributes(ModTiers.SYLVAN, 1.0F, -2.8F))));
    public static final DeferredItem<HoeItem> SYLVAN_HOE = ITEMS.registerItem("sylvan_hoe",
            props -> new HoeItem(ModTiers.SYLVAN, props.attributes(HoeItem.createAttributes(ModTiers.SYLVAN, -2.0F, -1.0F))));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.MaterialBowItem> SYLVAN_BOW = ITEMS.registerItem("sylvan_bow",
            props -> new dev.zsskayr.merlins_inferno.item.MaterialBowItem(props.durability(520), 0.5D, SYLVAN_INGOT));

    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.DruidArmorItem> SYLVAN_HELMET = ITEMS.registerItem("sylvan_helmet",
            props -> new dev.zsskayr.merlins_inferno.item.DruidArmorItem(ModArmorMaterials.SYLVAN, ArmorItem.Type.HELMET, props.durability(ArmorItem.Type.HELMET.getDurability(40))));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.DruidArmorItem> SYLVAN_CHESTPLATE = ITEMS.registerItem("sylvan_chestplate",
            props -> new dev.zsskayr.merlins_inferno.item.DruidArmorItem(ModArmorMaterials.SYLVAN, ArmorItem.Type.CHESTPLATE, props.durability(ArmorItem.Type.CHESTPLATE.getDurability(40))));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.DruidArmorItem> SYLVAN_LEGGINGS = ITEMS.registerItem("sylvan_leggings",
            props -> new dev.zsskayr.merlins_inferno.item.DruidArmorItem(ModArmorMaterials.SYLVAN, ArmorItem.Type.LEGGINGS, props.durability(ArmorItem.Type.LEGGINGS.getDurability(40))));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.DruidArmorItem> SYLVAN_BOOTS = ITEMS.registerItem("sylvan_boots",
            props -> new dev.zsskayr.merlins_inferno.item.DruidArmorItem(ModArmorMaterials.SYLVAN, ArmorItem.Type.BOOTS, props.durability(ArmorItem.Type.BOOTS.getDurability(40))));

    // --- Demonblood material set: see ModTiers.DEMONBLOOD for the balance rationale (Netherite's
    // stats, higher enchantability, +10% damage vs "humans" via DemonbloodCombatHandler - called
    // out below in each tool's tooltip). Tool attack attributes mirror vanilla's actual Netherite
    // tool values 1:1. Every demonblood_*.json recipe also crafts its result pre-enchanted with
    // Bane of Humanity I (see data/merlins_inferno/recipe/demonblood_*.json's result.components). ---

    // Dropped by Imps (see data/merlins_inferno/loot_table/entities/imp.json). Combined with
    // Infernal Essence + Netherite Scrap into Demonblood Scrap
    // (data/merlins_inferno/recipe/demonblood_scrap.json), which the Hell Forge then turns into the
    // bar below (data/merlins_inferno/recipe/demonblood_bar_from_hell_forge.json).
    public static final DeferredItem<Item> DEMON_BLOOD = ITEMS.registerSimpleItem("demon_blood", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> INFERNAL_SINEW = ITEMS.registerSimpleItem("infernal_sinew", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> MONSTER_LEATHER = ITEMS.registerSimpleItem("monster_leather", new Item.Properties());
    /** A tuft a tamed Hyde sheds as it grows, and now and then once it is Friends with its owner. */
    public static final DeferredItem<Item> HYDE_FUR = ITEMS.registerSimpleItem("hyde_fur", new Item.Properties().fireResistant());
    /** The whole skin, fur and all: off a grown Hyde that died, or made up of shed fur on Monster Leather. */
    public static final DeferredItem<Item> HYDE_PELT = ITEMS.registerSimpleItem("hyde_pelt", new Item.Properties().fireResistant());
    /** Two pelts on the back: see {@link dev.zsskayr.merlins_inferno.item.HydeCloak}. */
    public static final DeferredItem<Item> HYDE_CLOAK = ITEMS.registerSimpleItem("hyde_cloak", new Item.Properties().stacksTo(1).fireResistant());
    /** A plate of the bony armour off a Krandal's back: one to an animal old enough to carry a rider. */
    public static final DeferredItem<Item> KRANDAL_SCUTE = ITEMS.registerSimpleItem("krandal_scute", new Item.Properties().fireResistant());
    /** A slab of that back on a slab of Blightstone: see {@link dev.zsskayr.merlins_inferno.item.KrandalShieldItem}. */
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.KrandalShieldItem> KRANDAL_SCUTE_SHIELD =
            ITEMS.registerItem("krandal_scute_shield", props -> new dev.zsskayr.merlins_inferno.item.KrandalShieldItem(
                    props.durability(dev.zsskayr.merlins_inferno.item.KrandalShieldItem.DURABILITY).fireResistant()
                            .attributes(dev.zsskayr.merlins_inferno.item.KrandalShieldItem.weight())));
    public static final DeferredItem<Item> DEVIL_FLESH = ITEMS.registerSimpleItem("devil_flesh", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> SOUL_LAVA_CRYSTAL = ITEMS.registerSimpleItem("soul_lava_crystal", new Item.Properties().fireResistant().stacksTo(16));
    public static final DeferredItem<BlockItem> SOUL_MAGMA_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SOUL_MAGMA);
    // An eighth of a crystal (125 mB): fine control of a Hellforge's fuel level, and so its heat.
    public static final DeferredItem<Item> LAVA_SHARD = ITEMS.registerSimpleItem("lava_shard", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> SOUL_LAVA_SHARD = ITEMS.registerSimpleItem("soul_lava_shard", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> YMIRS_BLOOD_SHARD = ITEMS.registerSimpleItem("ymirs_blood_shard", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> YMIRS_BLOOD_CRYSTAL = ITEMS.registerSimpleItem("ymirs_blood_crystal", new Item.Properties().fireResistant().stacksTo(16));
    public static final DeferredItem<Item> BINDING_CRYSTAL = ITEMS.registerSimpleItem("binding_crystal", new Item.Properties().stacksTo(64));
    public static final DeferredItem<Item> LAVA_CRYSTAL = ITEMS.registerSimpleItem("lava_crystal", new Item.Properties().fireResistant().stacksTo(16));
    public static final DeferredItem<Item> WITHERED_BONE = ITEMS.registerSimpleItem("withered_bone", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> DEMONBLOOD_SCRAP = ITEMS.registerSimpleItem("demonblood_scrap", new Item.Properties().fireResistant());

    // Plain crafting material - no in-world use yet beyond crafting the tools below.
    public static final DeferredItem<BlockItem> DEMONBLOOD_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DEMONBLOOD_BLOCK, new Item.Properties().fireResistant());
    public static final DeferredItem<Item> DEMONBLOOD_BAR = ITEMS.registerSimpleItem("demonblood_bar", new Item.Properties().fireResistant());

    public static final DeferredItem<SwordItem> DEMONBLOOD_SWORD = ITEMS.registerItem("demonblood_sword",
            props -> new SwordItem(ModTiers.DEMONBLOOD, props.fireResistant().attributes(SwordItem.createAttributes(ModTiers.DEMONBLOOD, 3, -2.4F))) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendHumanDamageTooltip(tooltip);
                }
            });
    public static final DeferredItem<AxeItem> DEMONBLOOD_AXE = ITEMS.registerItem("demonblood_axe",
            props -> new AxeItem(ModTiers.DEMONBLOOD, props.fireResistant().attributes(AxeItem.createAttributes(ModTiers.DEMONBLOOD, 5.0F, -3.0F))) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendHumanDamageTooltip(tooltip);
                }
            });
    public static final DeferredItem<ShovelItem> DEMONBLOOD_SHOVEL = ITEMS.registerItem("demonblood_shovel",
            props -> new ShovelItem(ModTiers.DEMONBLOOD, props.fireResistant().attributes(ShovelItem.createAttributes(ModTiers.DEMONBLOOD, 1.5F, -3.0F))) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendHumanDamageTooltip(tooltip);
                }
            });
    public static final DeferredItem<PickaxeItem> DEMONBLOOD_PICKAXE = ITEMS.registerItem("demonblood_pickaxe",
            props -> new PickaxeItem(ModTiers.DEMONBLOOD, props.fireResistant().attributes(PickaxeItem.createAttributes(ModTiers.DEMONBLOOD, 1.0F, -2.8F))) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendHumanDamageTooltip(tooltip);
                }
            });
    public static final DeferredItem<HoeItem> DEMONBLOOD_HOE = ITEMS.registerItem("demonblood_hoe",
            props -> new HoeItem(ModTiers.DEMONBLOOD, props.fireResistant().attributes(HoeItem.createAttributes(ModTiers.DEMONBLOOD, -4.0F, 0.0F))) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendHumanDamageTooltip(tooltip);
                }
            });
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.MaterialBowItem> DEMONBLOOD_BOW = ITEMS.registerItem("demonblood_bow",
            props -> new dev.zsskayr.merlins_inferno.item.MaterialBowItem(props.durability(1400).fireResistant(), 1.5D, DEMONBLOOD_BAR));

    public static final DeferredItem<ArmorItem> DEMONBLOOD_HELMET = ITEMS.registerItem("demonblood_helmet",
            props -> new dev.zsskayr.merlins_inferno.item.DemonbloodArmorItem(ModArmorMaterials.DEMONBLOOD, ArmorItem.Type.HELMET, props.durability(ArmorItem.Type.HELMET.getDurability(37)).fireResistant()) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendDemonFuryTooltip(tooltip);
                }
            });
    public static final DeferredItem<ArmorItem> DEMONBLOOD_CHESTPLATE = ITEMS.registerItem("demonblood_chestplate",
            props -> new dev.zsskayr.merlins_inferno.item.DemonbloodArmorItem(ModArmorMaterials.DEMONBLOOD, ArmorItem.Type.CHESTPLATE, props.durability(ArmorItem.Type.CHESTPLATE.getDurability(37)).fireResistant()) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendDemonFuryTooltip(tooltip);
                }
            });
    public static final DeferredItem<ArmorItem> DEMONBLOOD_LEGGINGS = ITEMS.registerItem("demonblood_leggings",
            props -> new dev.zsskayr.merlins_inferno.item.DemonbloodArmorItem(ModArmorMaterials.DEMONBLOOD, ArmorItem.Type.LEGGINGS, props.durability(ArmorItem.Type.LEGGINGS.getDurability(37)).fireResistant()) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendDemonFuryTooltip(tooltip);
                }
            });
    public static final DeferredItem<ArmorItem> DEMONBLOOD_BOOTS = ITEMS.registerItem("demonblood_boots",
            props -> new dev.zsskayr.merlins_inferno.item.DemonbloodArmorItem(ModArmorMaterials.DEMONBLOOD, ArmorItem.Type.BOOTS, props.durability(ArmorItem.Type.BOOTS.getDurability(37)).fireResistant()) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendDemonFuryTooltip(tooltip);
                }
            });

    /** Shared tooltip line for every Demonblood tool - see {@code DemonbloodCombatHandler}. */
    private static void appendHumanDamageTooltip(List<Component> tooltip) {
        tooltip.add(Component.translatable("item.merlins_inferno.demonblood_tooltip.humans_bonus").withStyle(ChatFormatting.DARK_RED));
    }

    /** Shared tooltip line for every Demonblood armor piece - see {@code DemonbloodCombatHandler}. */
    private static void appendDemonFuryTooltip(List<Component> tooltip) {
        tooltip.add(Component.translatable("item.merlins_inferno.demonblood_armor_tooltip.demon_fury").withStyle(ChatFormatting.DARK_RED));
    }

    // --- Lyrium/Seraphium material set: see ModTiers.SERAPHIUM / ModArmorMaterials.SERAPHIUM for
    // the balance rationale (the strongest of the 3 sets). Lyrium's refinement chain (design doc:
    // "Pilar Angelical") has 6 conceptual stages now (Shard added below the original 5, per the
    // texture set actually provided); only the first 4 have any obtainment/crafting path wired up
    // yet - Pure and True are registered as plain hooks for the altar/structure content that
    // unlocks them, deliberately out of scope for now. ---

    // Stage 0: the literal ore fragment. Refined Lyrium can be split into three shards, which are
    // combined with an iron nugget to make the Lyrium Rod used by Seraphium tools.
    public static final DeferredItem<Item> LYRIUM_SHARD = ITEMS.registerSimpleItem("lyrium_shard", new Item.Properties());
    public static final DeferredItem<Item> LYRIUM_ROD = ITEMS.registerSimpleItem("lyrium_rod", new Item.Properties());
    // Stage 1: mined raw (no ore-block/worldgen wired up yet - obtain via /give or drops added
    // later, same situation Infernal Essence started in). Its own "weapon" role isn't a separate
    // item - holding it already triggers Sanctified (see SanctifiedTickHandler) at a level that
    // includes the Undead damage bonus, which is the whole point of carrying it into a fight.
    public static final DeferredItem<Item> LYRIUM_RAW = ITEMS.registerSimpleItem("lyrium_raw", new Item.Properties());
    public static final DeferredItem<Item> RED_LYRIUM_RAW = ITEMS.registerSimpleItem("red_lyrium_raw", new Item.Properties());
    // Stage 2: smelting raw Lyrium (the "quick and dirty" process, early-game accessible) gives
    // this - safe to carry/store (does not trigger Sanctified) and usable in basic potions later.
    public static final DeferredItem<Item> LYRIUM_IMPURE = ITEMS.registerSimpleItem("lyrium_impure", new Item.Properties());
    // Stage 3: the first genuinely useful stage - unlocks the Seraphium Bar recipe. Obtained via
    // the Cleric villager trade (LyriumVillagerTrades) or rare pillager-structure loot
    // (see data/merlins_inferno/loot_modifiers) - no crafting path yet (the brief leaves the
    // mid-game processing structure/machine as a later decision).
    public static final DeferredItem<Item> LYRIUM_REFINED = ITEMS.registerSimpleItem("lyrium_refined", new Item.Properties());
    // Stages 4-5: mid/end-game, explicitly out of scope beyond existing as registered items (hooks
    // for future altar/structure content).
    public static final DeferredItem<Item> LYRIUM_PURE = ITEMS.registerSimpleItem("lyrium_pure", new Item.Properties());
    public static final DeferredItem<Item> LYRIUM_TRUE = ITEMS.registerSimpleItem("lyrium_true", new Item.Properties());
    // Red Lyrium mirrors the same stages.
    public static final DeferredItem<Item> RED_LYRIUM_IMPURE = ITEMS.registerSimpleItem("red_lyrium_impure", new Item.Properties());
    public static final DeferredItem<Item> RED_LYRIUM_REFINED = ITEMS.registerSimpleItem("red_lyrium_refined", new Item.Properties());
    public static final DeferredItem<Item> RED_LYRIUM_PURE = ITEMS.registerSimpleItem("red_lyrium_pure", new Item.Properties());
    public static final DeferredItem<Item> RED_LYRIUM_TRUE = ITEMS.registerSimpleItem("red_lyrium_true", new Item.Properties());

    // Elias' essence retains the existing holy recipes; Celestial Essence is a separate cosmic resource.
    public static final DeferredItem<Item> ANGELIC_ESSENCE = ITEMS.registerSimpleItem("angelic_essence", new Item.Properties());
    public static final DeferredItem<Item> CELESTIAL_ESSENCE = ITEMS.registerSimpleItem("celestial_essence", new Item.Properties());
    public static final DeferredItem<Item> DAEDRIC_ESSENCE = ITEMS.registerSimpleItem("daedric_essence", new Item.Properties());
    // Vanilla boss essences, outside the routes: the Wither drops 1-3 Withered Essence (the C1 -> C2 Pandora catalyst),
    // the Ender Dragon 3-7 Draconic Essence. Looting adds to both, Druid's Touch doubles them (event.DruidsTouchHandler).
    public static final DeferredItem<Item> WITHERED_ESSENCE = ITEMS.registerSimpleItem("withered_essence", new Item.Properties().fireResistant());
    /** One per player in the End when the Ender Dragon dies (event.DraconicHeartHandler); the Tattered Wings' catalyst in the Pandora Box. */
    public static final DeferredItem<Item> DRACONIC_HEART = ITEMS.registerSimpleItem("draconic_heart", new Item.Properties().rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<Item> DRACONIC_ESSENCE = ITEMS.registerSimpleItem("draconic_essence", new Item.Properties().fireResistant());

    // Seals: transcendence catalysts tied to the wings; no survival sources or uses yet.
    public static final DeferredItem<Item> SEAL_OF_DISSENT = ITEMS.registerSimpleItem("seal_of_dissent", new Item.Properties());
    public static final DeferredItem<Item> SEAL_OF_RADIANCE = ITEMS.registerSimpleItem("seal_of_radiance", new Item.Properties());
    public static final DeferredItem<Item> SEAL_OF_BECOMING = ITEMS.registerSimpleItem("seal_of_becoming", new Item.Properties());

    // Infernal route: the 7 boss Souls (one per Deadly Sin) and each boss's Lore Fragment (50% boss drop, read on use).
    // Andras' Soul of Avarice is also his Pandora Box key (replaced the old Book of Contracts).
    public static final DeferredItem<Item> SOUL_OF_AVARICE = ITEMS.registerSimpleItem("soul_of_avarice",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> SOUL_OF_FAMINE = ITEMS.registerSimpleItem("soul_of_famine", new Item.Properties());
    public static final DeferredItem<Item> SOUL_OF_WRATH = ITEMS.registerSimpleItem("soul_of_wrath", new Item.Properties());
    public static final DeferredItem<Item> SOUL_OF_REMORSE = ITEMS.registerSimpleItem("soul_of_remorse", new Item.Properties());
    public static final DeferredItem<Item> SOUL_OF_BETRAYAL = ITEMS.registerSimpleItem("soul_of_betrayal", new Item.Properties());
    public static final DeferredItem<Item> SOUL_OF_DESPAIR = ITEMS.registerSimpleItem("soul_of_despair", new Item.Properties());
    public static final DeferredItem<Item> SOUL_OF_VAINGLORY = ITEMS.registerSimpleItem("soul_of_vainglory", new Item.Properties());
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.LoreFragmentItem> FRAGMENT_ANDRAS = ITEMS.registerItem("fragment_andras",
            dev.zsskayr.merlins_inferno.item.LoreFragmentItem::new);
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.LoreFragmentItem> FRAGMENT_MARAGOTH = ITEMS.registerItem("fragment_maragoth",
            dev.zsskayr.merlins_inferno.item.LoreFragmentItem::new);
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.LoreFragmentItem> FRAGMENT_SAMAEL = ITEMS.registerItem("fragment_samael",
            dev.zsskayr.merlins_inferno.item.LoreFragmentItem::new);
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.LoreFragmentItem> FRAGMENT_CAIN = ITEMS.registerItem("fragment_cain",
            dev.zsskayr.merlins_inferno.item.LoreFragmentItem::new);
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.LoreFragmentItem> FRAGMENT_JASON = ITEMS.registerItem("fragment_jason",
            dev.zsskayr.merlins_inferno.item.LoreFragmentItem::new);
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.LoreFragmentItem> FRAGMENT_ORPHEUS = ITEMS.registerItem("fragment_orpheus",
            dev.zsskayr.merlins_inferno.item.LoreFragmentItem::new);
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.LoreFragmentItem> FRAGMENT_LUCIUS = ITEMS.registerItem("fragment_lucius",
            dev.zsskayr.merlins_inferno.item.LoreFragmentItem::new);

    // Mirrors Rowanwood's own 2-stage chain: refined Lyrium + Diamond + Angelic Essence crafts
    // into this Scrap, which then smelts into the actual Bar (see
    // data/merlins_inferno/recipe/seraphium_scrap.json / seraphium_bar_from_smelting.json).
    public static final DeferredItem<Item> SERAPHIUM_SCRAP = ITEMS.registerSimpleItem("seraphium_scrap", new Item.Properties());
    public static final DeferredItem<BlockItem> SERAPHIUM_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SERAPHIUM_BLOCK, new Item.Properties());
    public static final DeferredItem<Item> SERAPHIUM_BAR = ITEMS.registerSimpleItem("seraphium_bar", new Item.Properties());

    public static final DeferredItem<SwordItem> SERAPHIUM_SWORD = ITEMS.registerItem("seraphium_sword",
            props -> new SwordItem(ModTiers.SERAPHIUM, props.attributes(SwordItem.createAttributes(ModTiers.SERAPHIUM, 3, -2.4F))) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendSeraphiumTooltip(tooltip);
                }
            });
    public static final DeferredItem<AxeItem> SERAPHIUM_AXE = ITEMS.registerItem("seraphium_axe",
            props -> new AxeItem(ModTiers.SERAPHIUM, props.attributes(AxeItem.createAttributes(ModTiers.SERAPHIUM, 6.0F, -3.0F))) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendSeraphiumTooltip(tooltip);
                }
            });
    public static final DeferredItem<ShovelItem> SERAPHIUM_SHOVEL = ITEMS.registerItem("seraphium_shovel",
            props -> new ShovelItem(ModTiers.SERAPHIUM, props.attributes(ShovelItem.createAttributes(ModTiers.SERAPHIUM, 1.5F, -3.0F))) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendSeraphiumTooltip(tooltip);
                }
            });
    public static final DeferredItem<PickaxeItem> SERAPHIUM_PICKAXE = ITEMS.registerItem("seraphium_pickaxe",
            props -> new PickaxeItem(ModTiers.SERAPHIUM, props.attributes(PickaxeItem.createAttributes(ModTiers.SERAPHIUM, 1.0F, -2.8F))) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendSeraphiumTooltip(tooltip);
                }
            });
    public static final DeferredItem<HoeItem> SERAPHIUM_HOE = ITEMS.registerItem("seraphium_hoe",
            props -> new HoeItem(ModTiers.SERAPHIUM, props.attributes(HoeItem.createAttributes(ModTiers.SERAPHIUM, -5.0F, 0.0F))) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    appendSeraphiumTooltip(tooltip);
                }
            });
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.MaterialBowItem> SERAPHIUM_BOW = ITEMS.registerItem("seraphium_bow",
            props -> new dev.zsskayr.merlins_inferno.item.MaterialBowItem(props.durability(1400), 1.5D, SERAPHIUM_BAR));

    /**
     * Shared tooltip line for every Seraphium tool - Deuteronomy 13:5 (Vulgate), the refrain used
     * throughout the book for casting out evil: "sic auferes malum de medio tui" ("so shall you
     * purge the evil from your midst"). See {@code event.SeraphiumCombatHandler} for what the set
     * actually does in combat.
     */
    private static void appendSeraphiumTooltip(List<Component> tooltip) {
        tooltip.add(Component.translatable("item.merlins_inferno.seraphium_tooltip.latin_verse").withStyle(ChatFormatting.GOLD, ChatFormatting.ITALIC));
    }

    public static final DeferredItem<ArmorItem> SERAPHIUM_HELMET = ITEMS.registerItem("seraphium_helmet",
            props -> new dev.zsskayr.merlins_inferno.item.SeraphiumArmorItem(ModArmorMaterials.SERAPHIUM, ArmorItem.Type.HELMET, props.durability(ArmorItem.Type.HELMET.getDurability(45))));
    public static final DeferredItem<ArmorItem> SERAPHIUM_CHESTPLATE = ITEMS.registerItem("seraphium_chestplate",
            props -> new dev.zsskayr.merlins_inferno.item.SeraphiumArmorItem(ModArmorMaterials.SERAPHIUM, ArmorItem.Type.CHESTPLATE, props.durability(ArmorItem.Type.CHESTPLATE.getDurability(45))));
    public static final DeferredItem<ArmorItem> SERAPHIUM_LEGGINGS = ITEMS.registerItem("seraphium_leggings",
            props -> new dev.zsskayr.merlins_inferno.item.SeraphiumArmorItem(ModArmorMaterials.SERAPHIUM, ArmorItem.Type.LEGGINGS, props.durability(ArmorItem.Type.LEGGINGS.getDurability(45))));
    public static final DeferredItem<ArmorItem> SERAPHIUM_BOOTS = ITEMS.registerItem("seraphium_boots",
            props -> new dev.zsskayr.merlins_inferno.item.SeraphiumArmorItem(ModArmorMaterials.SERAPHIUM, ArmorItem.Type.BOOTS, props.durability(ArmorItem.Type.BOOTS.getDurability(45))));

    // --- BlockItems for the Hallowed Grove's two trees (see ModBlocks). ---

    public static final DeferredItem<BlockItem> ASHWOOD_LOG_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_LOG);
    public static final DeferredItem<BlockItem> ASHWOOD_WOOD_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_WOOD);
    public static final DeferredItem<BlockItem> ASHWOOD_PLANKS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_PLANKS);
    public static final DeferredItem<BlockItem> ASHWOOD_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_LEAVES);
    public static final DeferredItem<BlockItem> PINK_ASHWOOD_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PINK_ASHWOOD_LEAVES);
    public static final DeferredItem<BlockItem> BLUE_SPRUCE_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLUE_SPRUCE_LEAVES);
    public static final DeferredItem<BlockItem> AMBER_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.AMBER_LEAVES);
    public static final DeferredItem<BlockItem> SCARLET_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SCARLET_LEAVES);
    public static final DeferredItem<BlockItem> RUSSET_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.RUSSET_LEAVES);
    public static final DeferredItem<BlockItem> AMBER_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.AMBER_SAPLING);
    public static final DeferredItem<BlockItem> ASHWOOD_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_SAPLING);
    public static final DeferredItem<BlockItem> ASHWOOD_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_STAIRS);
    public static final DeferredItem<BlockItem> ASHWOOD_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_SLAB);
    public static final DeferredItem<BlockItem> ASHWOOD_FENCE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_FENCE);

    public static final DeferredItem<BlockItem> STRIPPED_ASHWOOD_LOG_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.STRIPPED_ASHWOOD_LOG);
    public static final DeferredItem<BlockItem> STRIPPED_ASHWOOD_WOOD_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.STRIPPED_ASHWOOD_WOOD);
    public static final DeferredItem<BlockItem> ASHWOOD_FENCE_GATE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_FENCE_GATE);
    public static final DeferredItem<BlockItem> ASHWOOD_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_DOOR);
    public static final DeferredItem<BlockItem> GOTHIC_GREAT_GATE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.GOTHIC_GREAT_GATE);
    public static final DeferredItem<BlockItem> ASHWOOD_GREAT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_GREAT_DOOR);
    public static final DeferredItem<BlockItem> SPRUCE_GREAT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SPRUCE_GREAT_DOOR);
    public static final DeferredItem<BlockItem> OAK_GREAT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.OAK_GREAT_DOOR);
    public static final DeferredItem<BlockItem> BIRCH_GREAT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BIRCH_GREAT_DOOR);
    public static final DeferredItem<BlockItem> JUNGLE_GREAT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.JUNGLE_GREAT_DOOR);
    public static final DeferredItem<BlockItem> ACACIA_GREAT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ACACIA_GREAT_DOOR);
    public static final DeferredItem<BlockItem> DARK_OAK_GREAT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DARK_OAK_GREAT_DOOR);
    public static final DeferredItem<BlockItem> MANGROVE_GREAT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MANGROVE_GREAT_DOOR);
    public static final DeferredItem<BlockItem> CHERRY_GREAT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CHERRY_GREAT_DOOR);
    public static final DeferredItem<BlockItem> BAMBOO_GREAT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BAMBOO_GREAT_DOOR);
    public static final DeferredItem<BlockItem> CRIMSON_GREAT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CRIMSON_GREAT_DOOR);
    public static final DeferredItem<BlockItem> WARPED_GREAT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.WARPED_GREAT_DOOR);
    public static final DeferredItem<BlockItem> HAUNTED_GREAT_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_GREAT_DOOR);
    public static final DeferredItem<BlockItem> ASHWOOD_TRAPDOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_TRAPDOOR);
    public static final DeferredItem<BlockItem> ASHWOOD_PRESSURE_PLATE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_PRESSURE_PLATE);
    public static final DeferredItem<BlockItem> ASHWOOD_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ASHWOOD_BUTTON);
    // Signs place either the standing or the wall block depending on the clicked face, and stack to 16 like vanilla's.
    public static final DeferredItem<SignItem> ASHWOOD_SIGN_ITEM = ITEMS.registerItem("ashwood_sign",
            props -> new SignItem(props.stacksTo(16), ModBlocks.ASHWOOD_SIGN.get(), ModBlocks.ASHWOOD_WALL_SIGN.get()));
    public static final DeferredItem<HangingSignItem> ASHWOOD_HANGING_SIGN_ITEM = ITEMS.registerItem("ashwood_hanging_sign",
            props -> new HangingSignItem(ModBlocks.ASHWOOD_HANGING_SIGN.get(), ModBlocks.ASHWOOD_WALL_HANGING_SIGN.get(), props.stacksTo(16)));

    // Briarwood: the same set as Ashwood.
    public static final DeferredItem<BlockItem> BRIARWOOD_LOG_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_LOG);
    public static final DeferredItem<BlockItem> BRIARWOOD_WOOD_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_WOOD);
    public static final DeferredItem<BlockItem> BRIARWOOD_PLANKS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_PLANKS);
    public static final DeferredItem<BlockItem> BRIARWOOD_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_LEAVES);
    public static final DeferredItem<BlockItem> BRIARWOOD_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_SAPLING);
    public static final DeferredItem<BlockItem> BRIARWOOD_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_STAIRS);
    public static final DeferredItem<BlockItem> BRIARWOOD_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_SLAB);
    public static final DeferredItem<BlockItem> BRIARWOOD_FENCE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_FENCE);
    public static final DeferredItem<BlockItem> STRIPPED_BRIARWOOD_LOG_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.STRIPPED_BRIARWOOD_LOG);
    public static final DeferredItem<BlockItem> STRIPPED_BRIARWOOD_WOOD_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.STRIPPED_BRIARWOOD_WOOD);
    public static final DeferredItem<BlockItem> BRIARWOOD_FENCE_GATE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_FENCE_GATE);
    public static final DeferredItem<BlockItem> BRIARWOOD_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_DOOR);
    public static final DeferredItem<BlockItem> BRIARWOOD_TRAPDOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_TRAPDOOR);
    public static final DeferredItem<BlockItem> BRIARWOOD_PRESSURE_PLATE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_PRESSURE_PLATE);
    public static final DeferredItem<BlockItem> BRIARWOOD_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_BUTTON);
    public static final DeferredItem<SignItem> BRIARWOOD_SIGN_ITEM = ITEMS.registerItem("briarwood_sign",
            props -> new SignItem(props.stacksTo(16), ModBlocks.BRIARWOOD_SIGN.get(), ModBlocks.BRIARWOOD_WALL_SIGN.get()));
    public static final DeferredItem<HangingSignItem> BRIARWOOD_HANGING_SIGN_ITEM = ITEMS.registerItem("briarwood_hanging_sign",
            props -> new HangingSignItem(ModBlocks.BRIARWOOD_HANGING_SIGN.get(), ModBlocks.BRIARWOOD_WALL_HANGING_SIGN.get(), props.stacksTo(16)));

    // Haunted wood set (see ModBlocks); HAUNTED_LOG_ITEM / HAUNTED_LEAVES_ITEM are defined with the Carnal Heap blocks.
    public static final DeferredItem<BlockItem> STRIPPED_HAUNTED_LOG_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.STRIPPED_HAUNTED_LOG, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> HAUNTED_WOOD_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_WOOD, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> STRIPPED_HAUNTED_WOOD_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.STRIPPED_HAUNTED_WOOD, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> HAUNTED_PLANKS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_PLANKS, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> HAUNTED_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_STAIRS, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> HAUNTED_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_SLAB, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> HAUNTED_FENCE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_FENCE, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> HAUNTED_FENCE_GATE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_FENCE_GATE, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> HAUNTED_DOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_DOOR, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> HAUNTED_TRAPDOOR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_TRAPDOOR, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> HAUNTED_PRESSURE_PLATE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_PRESSURE_PLATE, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> HAUNTED_BUTTON_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_BUTTON, new Item.Properties().fireResistant());
    public static final DeferredItem<SignItem> HAUNTED_SIGN_ITEM = ITEMS.registerItem("haunted_sign",
            props -> new SignItem(props.stacksTo(16).fireResistant(), ModBlocks.HAUNTED_SIGN.get(), ModBlocks.HAUNTED_WALL_SIGN.get()));
    public static final DeferredItem<HangingSignItem> HAUNTED_HANGING_SIGN_ITEM = ITEMS.registerItem("haunted_hanging_sign",
            props -> new HangingSignItem(ModBlocks.HAUNTED_HANGING_SIGN.get(), ModBlocks.HAUNTED_WALL_HANGING_SIGN.get(), props.stacksTo(16).fireResistant()));

    // The Haunted boat sails on lava as well as water and never burns.
    public static final DeferredItem<Item> HAUNTED_BOAT = ITEMS.registerItem("haunted_boat",
            props -> new dev.zsskayr.merlins_inferno.item.HauntedBoatItem(props.stacksTo(1).fireResistant()));

    public static final DeferredItem<BlockItem> ROWANWOOD_LOG_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ROWANWOOD_LOG);
    public static final DeferredItem<BlockItem> ROWANWOOD_WOOD_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ROWANWOOD_WOOD);
    public static final DeferredItem<BlockItem> YMIR_TOUCHED_LOG_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.YMIR_TOUCHED_LOG);
    public static final DeferredItem<BlockItem> YMIR_TOUCHED_WOOD_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.YMIR_TOUCHED_WOOD);
    public static final DeferredItem<BlockItem> ROWANWOOD_LEAVES_ITEM =ITEMS.registerSimpleBlockItem(ModBlocks.ROWANWOOD_LEAVES);

    // --- Lyrium geode blocks (see ModBlocks). The cluster drops Raw Lyrium. ---
    public static final DeferredItem<BlockItem> LYRIUM_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.LYRIUM_BLOCK);
    public static final DeferredItem<BlockItem> LYRIUM_CLUSTER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.LYRIUM_CLUSTER);
    public static final DeferredItem<BlockItem> RED_LYRIUM_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.RED_LYRIUM_BLOCK);
    public static final DeferredItem<BlockItem> RED_LYRIUM_CLUSTER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.RED_LYRIUM_CLUSTER);

    // --- Sacred Church blocks (creative/admin only in practice: the altar is unbreakable). ---
    public static final DeferredItem<BlockItem> SACRED_ALTAR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SACRED_ALTAR);
    // --- Late Circle 3, Celestial route: the Virtue Altar and the Gracious Halo it feeds (no recipes yet: see the Ecos note). ---
    public static final DeferredItem<BlockItem> VIRTUE_ALTAR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.VIRTUE_ALTAR);
    public static final DeferredItem<BlockItem> DIVINE_ALTAR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DIVINE_ALTAR);
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.GraciousHaloItem> GRACIOUS_HALO = ITEMS.registerItem("gracious_halo",
            props -> new dev.zsskayr.merlins_inferno.item.GraciousHaloItem(props
                    .component(ModDataComponents.HALO_CHARGE.get(), dev.zsskayr.merlins_inferno.item.GraciousHaloItem.MAX_CHARGE)));
    public static final DeferredItem<BlockItem> CORRUPTED_OBSIDIAN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CORRUPTED_OBSIDIAN);
    public static final DeferredItem<BlockItem> PETRIFIED_SKULL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PETRIFIED_SKULL);
    public static final DeferredItem<BlockItem> WITHERED_OBSIDIAN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.WITHERED_OBSIDIAN);
    public static final DeferredItem<BlockItem> PURIFIED_OBSIDIAN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PURIFIED_OBSIDIAN);
    public static final DeferredItem<BlockItem> MOSSY_OBSIDIAN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_OBSIDIAN);

    // --- Hell Forge ingredients + the block itself (see ModBlocks). ---

    // Dropped by Nether mobs at a modest rarity - see data/merlins_inferno/loot_modifiers.
    public static final DeferredItem<Item> INFERNAL_ESSENCE = ITEMS.registerSimpleItem("infernal_essence", new Item.Properties());
    public static final DeferredItem<BlockItem> COMPRESSED_NETHERRACK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.COMPRESSED_NETHERRACK);
    public static final DeferredItem<BlockItem> COMPRESSED_NETHERRACK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.COMPRESSED_NETHERRACK_STAIRS);
    public static final DeferredItem<BlockItem> COMPRESSED_NETHERRACK_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.COMPRESSED_NETHERRACK_SLAB);
    public static final DeferredItem<BlockItem> COMPRESSED_NETHERRACK_WALL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.COMPRESSED_NETHERRACK_WALL);
    public static final DeferredItem<BlockItem> BLIGHTSTONE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTONE);
    public static final DeferredItem<BlockItem> BLIGHTSTONE_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTONE_STAIRS);
    public static final DeferredItem<BlockItem> BLIGHTSTONE_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTONE_SLAB);
    public static final DeferredItem<BlockItem> BLIGHTSTONE_WALL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTONE_WALL);
    public static final DeferredItem<BlockItem> BLIGHTSTONE_BRICKS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTONE_BRICKS);
    public static final DeferredItem<BlockItem> BLIGHTSTONE_BRICK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTONE_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> BLIGHTSTONE_BRICK_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTONE_BRICK_SLAB);
    public static final DeferredItem<BlockItem> BLIGHTSTONE_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTONE_BRICK_WALL);
    public static final DeferredItem<BlockItem> POLISHED_BLIGHTSTONE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POLISHED_BLIGHTSTONE);
    public static final DeferredItem<BlockItem> POLISHED_BLIGHTSTONE_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POLISHED_BLIGHTSTONE_STAIRS);
    public static final DeferredItem<BlockItem> POLISHED_BLIGHTSTONE_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POLISHED_BLIGHTSTONE_SLAB);
    public static final DeferredItem<BlockItem> POLISHED_BLIGHTSTONE_WALL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POLISHED_BLIGHTSTONE_WALL);
    public static final DeferredItem<BlockItem> CHISELED_POLISHED_BLIGHTSTONE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CHISELED_POLISHED_BLIGHTSTONE);
    public static final DeferredItem<BlockItem> BLIGHTSTONE_SMALL_BRICKS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTONE_SMALL_BRICKS);
    public static final DeferredItem<BlockItem> BLIGHTSTONE_SMALL_BRICK_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTONE_SMALL_BRICK_STAIRS);
    public static final DeferredItem<BlockItem> BLIGHTSTONE_SMALL_BRICK_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTONE_SMALL_BRICK_SLAB);
    public static final DeferredItem<BlockItem> BLIGHTSTONE_SMALL_BRICK_WALL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTONE_SMALL_BRICK_WALL);
    public static final DeferredItem<BlockItem> CRACKED_BLIGHTSTONE_BRICKS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CRACKED_BLIGHTSTONE_BRICKS);
    public static final DeferredItem<BlockItem> CARMITE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CARMITE);
    public static final DeferredItem<BlockItem> CARMITE_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CARMITE_STAIRS);
    public static final DeferredItem<BlockItem> CARMITE_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CARMITE_SLAB);
    public static final DeferredItem<BlockItem> CARMITE_WALL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CARMITE_WALL);
    public static final DeferredItem<BlockItem> COBBLED_CARMITE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.COBBLED_CARMITE);
    public static final DeferredItem<BlockItem> COBBLED_CARMITE_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.COBBLED_CARMITE_STAIRS);
    public static final DeferredItem<BlockItem> COBBLED_CARMITE_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.COBBLED_CARMITE_SLAB);
    public static final DeferredItem<BlockItem> COBBLED_CARMITE_WALL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.COBBLED_CARMITE_WALL);
    public static final DeferredItem<BlockItem> CARMITE_BRICKS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CARMITE_BRICKS);
    public static final DeferredItem<BlockItem> CARMITE_BRICKS_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CARMITE_BRICKS_STAIRS);
    public static final DeferredItem<BlockItem> CARMITE_BRICKS_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CARMITE_BRICKS_SLAB);
    public static final DeferredItem<BlockItem> CARMITE_BRICKS_WALL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CARMITE_BRICKS_WALL);
    public static final DeferredItem<BlockItem> POLISHED_CARMITE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POLISHED_CARMITE);
    public static final DeferredItem<BlockItem> POLISHED_CARMITE_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POLISHED_CARMITE_STAIRS);
    public static final DeferredItem<BlockItem> POLISHED_CARMITE_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POLISHED_CARMITE_SLAB);
    public static final DeferredItem<BlockItem> POLISHED_CARMITE_WALL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POLISHED_CARMITE_WALL);
    public static final DeferredItem<BlockItem> CERAMITE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CERAMITE);
    public static final DeferredItem<BlockItem> CERAMITE_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CERAMITE_STAIRS);
    public static final DeferredItem<BlockItem> CERAMITE_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CERAMITE_SLAB);
    public static final DeferredItem<BlockItem> CHISELED_CERAMITE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CHISELED_CERAMITE);
    public static final DeferredItem<BlockItem> CHISELED_CERAMITE_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CHISELED_CERAMITE_STAIRS);
    public static final DeferredItem<BlockItem> CHISELED_CERAMITE_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CHISELED_CERAMITE_SLAB);
    public static final DeferredItem<BlockItem> TILED_CERAMITE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.TILED_CERAMITE);
    public static final DeferredItem<Item> CARMITE_POWDER = ITEMS.registerSimpleItem("carmite_powder", new Item.Properties());
    public static final DeferredItem<Item> CERAMITE_POWDER = ITEMS.registerSimpleItem("ceramite_powder", new Item.Properties());
    public static final DeferredItem<BlockItem> ARGANITE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ARGANITE);
    public static final DeferredItem<BlockItem> MOSSY_ARGANITE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_ARGANITE);
    public static final DeferredItem<BlockItem> CASCADE_GRASS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CASCADE_GRASS);
    public static final DeferredItem<BlockItem> PINK_GRASS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PINK_GRASS);
    public static final DeferredItem<BlockItem> TALL_PINK_GRASS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.TALL_PINK_GRASS);
    public static final DeferredItem<BlockItem> WILD_GRASS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.WILD_GRASS);
    public static final DeferredItem<DoubleHighBlockItem> TALL_WILD_GRASS_ITEM = ITEMS.registerItem("tall_wild_grass",
            props -> new DoubleHighBlockItem(ModBlocks.TALL_WILD_GRASS.get(), props));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.block.flora.FloraItem> WILDFLOWERS_ITEM = ITEMS.registerItem("wildflowers",
            props -> new dev.zsskayr.merlins_inferno.block.flora.FloraItem(props, ModBlocks.WILDFLOWERS.get(), ModBlocks.TALL_WILDFLOWERS.get()));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.block.flora.FloraItem> WILD_FERN_ITEM = ITEMS.registerItem("wild_fern",
            props -> new dev.zsskayr.merlins_inferno.block.flora.FloraItem(props, ModBlocks.WILD_FERN.get()));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.block.flora.FloraItem> REEDS_ITEM = ITEMS.registerItem("reeds",
            props -> new dev.zsskayr.merlins_inferno.block.flora.FloraItem(props, ModBlocks.REEDS.get()));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.block.flora.FloraItem> WILD_SHRUB_ITEM = ITEMS.registerItem("wild_shrub",
            props -> new dev.zsskayr.merlins_inferno.block.flora.FloraItem(props, ModBlocks.WILD_SHRUB.get()));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.block.flora.FloraItem> RIVER_WEED_ITEM = ITEMS.registerItem("river_weed",
            props -> new dev.zsskayr.merlins_inferno.block.flora.FloraItem(props, ModBlocks.RIVER_WEED.get(), ModBlocks.TALL_RIVER_WEED.get()));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.block.flora.WaterLilyBlock.LilyItem> WATER_LILY_ITEM = ITEMS.registerItem("water_lily",
            props -> new dev.zsskayr.merlins_inferno.block.flora.WaterLilyBlock.LilyItem(props, ModBlocks.WATER_LILY.get()));
    public static final DeferredItem<BlockItem> HANGING_VERDANT_VINE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HANGING_VERDANT_VINE);
    public static final DeferredItem<BlockItem> CASCADE_BLOSSOM_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CASCADE_BLOSSOM);
    public static final DeferredItem<BlockItem> SUN_FLOWER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SUN_FLOWER);
    public static final DeferredItem<BlockItem> ARGANITE_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ARGANITE_STAIRS);
    public static final DeferredItem<BlockItem> ARGANITE_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ARGANITE_SLAB);
    public static final DeferredItem<BlockItem> ARGANITE_WALL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ARGANITE_WALL);
    public static final DeferredItem<BlockItem> ARGANITE_BRICKS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ARGANITE_BRICKS);
    public static final DeferredItem<BlockItem> ARGANITE_BRICKS_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ARGANITE_BRICKS_STAIRS);
    public static final DeferredItem<BlockItem> ARGANITE_BRICKS_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ARGANITE_BRICKS_SLAB);
    public static final DeferredItem<BlockItem> ARGANITE_BRICKS_WALL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ARGANITE_BRICKS_WALL);
    public static final DeferredItem<BlockItem> QUARTZITE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.QUARTZITE);
    public static final DeferredItem<BlockItem> PORCELAIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PORCELAIN);
    public static final DeferredItem<BlockItem> PORCELAIN_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PORCELAIN_STAIRS);
    public static final DeferredItem<BlockItem> PORCELAIN_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PORCELAIN_SLAB);
    public static final DeferredItem<BlockItem> POLISHED_PORCELAIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POLISHED_PORCELAIN);
    public static final DeferredItem<BlockItem> POLISHED_PORCELAIN_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POLISHED_PORCELAIN_STAIRS);
    public static final DeferredItem<BlockItem> POLISHED_PORCELAIN_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POLISHED_PORCELAIN_SLAB);
    public static final DeferredItem<BlockItem> TILED_PORCELAIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.TILED_PORCELAIN);
    public static final DeferredItem<BlockItem> QUARTZ_CLUSTER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.QUARTZ_CLUSTER);
    public static final DeferredItem<Item> ARGANITE_DUST = ITEMS.registerSimpleItem("arganite_dust", new Item.Properties());
    public static final DeferredItem<Item> CALCITE_DUST = ITEMS.registerSimpleItem("calcite_dust", new Item.Properties());
    public static final DeferredItem<Item> QUARTZ_DUST = ITEMS.registerSimpleItem("quartz_dust", new Item.Properties());
    public static final DeferredItem<Item> PORCELAIN_DUST = ITEMS.registerSimpleItem("porcelain_dust", new Item.Properties());
    public static final DeferredItem<Item> POLISHED_PORCELAIN_DUST = ITEMS.registerSimpleItem("polished_porcelain_dust", new Item.Properties());
    public static final DeferredItem<Item> TILED_PORCELAIN_DUST = ITEMS.registerSimpleItem("tiled_porcelain_dust", new Item.Properties());
    public static final DeferredItem<BlockItem> MOUTH_BLOCK_ITEM =ITEMS.registerSimpleBlockItem(ModBlocks.MOUTH_BLOCK);
    public static final DeferredItem<BlockItem> MIRE_SOIL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MIRE_SOIL);
    public static final DeferredItem<BlockItem> QUICKSILT_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.QUICKSILT);
    public static final DeferredItem<BlockItem> FLESH_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.FLESH_BLOCK);
    public static final DeferredItem<BlockItem> HAUNTED_LOG_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_LOG, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> HAUNTED_SHELF_SHROOM_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_SHELF_SHROOM);
    public static final DeferredItem<BlockItem> HAUNTED_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_LEAVES, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> HAUNTED_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAUNTED_SAPLING, new Item.Properties().fireResistant());
    public static final DeferredItem<Item> MONAZITE = ITEMS.registerSimpleItem("monazite", new Item.Properties());
    public static final DeferredItem<BlockItem> PALM_SAPLING_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PALM_SAPLING);
    public static final DeferredItem<BlockItem> PALM_LEAVES_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.PALM_LEAVES);
    public static final DeferredItem<Item> RARE_EARTH_ELEMENT = ITEMS.registerSimpleItem("rare_earth_element", new Item.Properties());
    public static final DeferredItem<BlockItem> MONAZITE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MONAZITE_BLOCK);
    public static final DeferredItem<BlockItem> MONAZITE_SAND_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MONAZITE_SAND);
    public static final DeferredItem<BlockItem> CEMENT_POWDER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CEMENT_POWDER);
    public static final DeferredItem<BlockItem> CEMENT_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CEMENT);
    public static final DeferredItem<BlockItem> TARMAC_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.TARMAC);
    public static final DeferredItem<BlockItem> TARMAC_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.TARMAC_SLAB);
    public static final DeferredItem<BlockItem> TARMAC_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.TARMAC_STAIRS);
    public static final DeferredItem<BlockItem> POLISHED_TARMAC_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POLISHED_TARMAC);
    public static final java.util.List<DeferredItem<BlockItem>> COLORED_CEMENT_ITEMS =
            ModBlocks.COLORED_CEMENT.values().stream().map(ITEMS::registerSimpleBlockItem).toList();
    public static final DeferredItem<BlockItem> GRAVE_SAND_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.GRAVE_SAND);
    public static final DeferredItem<BlockItem> GRAVE_SANDSTONE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.GRAVE_SANDSTONE);
    public static final DeferredItem<BlockItem> CRYPT_GLASS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CRYPT_GLASS);
    public static final DeferredItem<BlockItem> RUNIC_GATE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.RUNIC_GATE);
    public static final DeferredItem<BlockItem> MUNDANE_GATE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MUNDANE_GATE);
    public static final DeferredItem<BlockItem> DEVIL_GATE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DEVIL_GATE);
    public static final DeferredItem<BlockItem> ANGEL_GATE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ANGEL_GATE);
    public static final DeferredItem<BlockItem> FAERIC_GATE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.FAERIC_GATE);
    public static final DeferredItem<BlockItem> HELLGLASS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HELLGLASS, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> CRYPT_GLASS_PANE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CRYPT_GLASS_PANE);
    public static final DeferredItem<BlockItem> GOTHIC_IRON_BARS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.GOTHIC_IRON_BARS);
    public static final DeferredItem<BlockItem> GOTHIC_GATE_ITEM = ITEMS.register("gothic_gate",
            () -> new net.minecraft.world.item.DoubleHighBlockItem(ModBlocks.GOTHIC_GATE.get(), new Item.Properties()));
    public static final DeferredItem<BlockItem> HELLGLASS_PANE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HELLGLASS_PANE, new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> CHURCH_CANDELABRE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CHURCH_CANDELABRE);
    public static final DeferredItem<BlockItem> SMALL_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SMALL_TOMB);
    public static final DeferredItem<BlockItem> MOSSY_SMALL_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_SMALL_TOMB);
    public static final DeferredItem<BlockItem> DARK_SMALL_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DARK_SMALL_TOMB);
    public static final DeferredItem<BlockItem> MOSSY_DARK_SMALL_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_DARK_SMALL_TOMB);
    public static final DeferredItem<BlockItem> STANDARD_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.STANDARD_TOMB);
    public static final DeferredItem<BlockItem> MOSSY_STANDARD_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_STANDARD_TOMB);
    public static final DeferredItem<BlockItem> DARK_STANDARD_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DARK_STANDARD_TOMB);
    public static final DeferredItem<BlockItem> MOSSY_DARK_STANDARD_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_DARK_STANDARD_TOMB);
    public static final DeferredItem<BlockItem> GRAND_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.GRAND_TOMB);
    public static final DeferredItem<BlockItem> MOSSY_GRAND_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_GRAND_TOMB);
    public static final DeferredItem<BlockItem> DARK_GRAND_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DARK_GRAND_TOMB);
    public static final DeferredItem<BlockItem> MOSSY_DARK_GRAND_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_DARK_GRAND_TOMB);
    public static final DeferredItem<BlockItem> MONUMENTAL_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MONUMENTAL_TOMB);
    public static final DeferredItem<BlockItem> MOSSY_MONUMENTAL_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_MONUMENTAL_TOMB);
    public static final DeferredItem<BlockItem> DARK_MONUMENTAL_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DARK_MONUMENTAL_TOMB);
    public static final DeferredItem<BlockItem> MOSSY_DARK_MONUMENTAL_TOMB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_DARK_MONUMENTAL_TOMB);
    public static final java.util.List<DeferredItem<BlockItem>> TOMB_ITEMS = java.util.List.of(SMALL_TOMB_ITEM, MOSSY_SMALL_TOMB_ITEM, DARK_SMALL_TOMB_ITEM, MOSSY_DARK_SMALL_TOMB_ITEM, STANDARD_TOMB_ITEM, MOSSY_STANDARD_TOMB_ITEM, DARK_STANDARD_TOMB_ITEM, MOSSY_DARK_STANDARD_TOMB_ITEM, GRAND_TOMB_ITEM, MOSSY_GRAND_TOMB_ITEM, DARK_GRAND_TOMB_ITEM, MOSSY_DARK_GRAND_TOMB_ITEM, MONUMENTAL_TOMB_ITEM, MOSSY_MONUMENTAL_TOMB_ITEM, DARK_MONUMENTAL_TOMB_ITEM, MOSSY_DARK_MONUMENTAL_TOMB_ITEM);
    public static final DeferredItem<BlockItem> STANDARD_SARCOPHAGUS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.STANDARD_SARCOPHAGUS);
    public static final DeferredItem<BlockItem> MOSSY_STANDARD_SARCOPHAGUS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_STANDARD_SARCOPHAGUS);
    public static final DeferredItem<BlockItem> DARK_STANDARD_SARCOPHAGUS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DARK_STANDARD_SARCOPHAGUS);
    public static final DeferredItem<BlockItem> MOSSY_DARK_STANDARD_SARCOPHAGUS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_DARK_STANDARD_SARCOPHAGUS);
    public static final DeferredItem<BlockItem> GRAND_SARCOPHAGUS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.GRAND_SARCOPHAGUS);
    public static final DeferredItem<BlockItem> MOSSY_GRAND_SARCOPHAGUS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_GRAND_SARCOPHAGUS);
    public static final DeferredItem<BlockItem> DARK_GRAND_SARCOPHAGUS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DARK_GRAND_SARCOPHAGUS);
    public static final DeferredItem<BlockItem> MOSSY_DARK_GRAND_SARCOPHAGUS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_DARK_GRAND_SARCOPHAGUS);
    public static final DeferredItem<BlockItem> MONUMENTAL_SARCOPHAGUS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MONUMENTAL_SARCOPHAGUS);
    public static final DeferredItem<BlockItem> MOSSY_MONUMENTAL_SARCOPHAGUS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_MONUMENTAL_SARCOPHAGUS);
    public static final DeferredItem<BlockItem> DARK_MONUMENTAL_SARCOPHAGUS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DARK_MONUMENTAL_SARCOPHAGUS);
    public static final DeferredItem<BlockItem> MOSSY_DARK_MONUMENTAL_SARCOPHAGUS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MOSSY_DARK_MONUMENTAL_SARCOPHAGUS);
    public static final DeferredItem<BlockItem> SPRUCE_COFFIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SPRUCE_COFFIN);
    public static final DeferredItem<BlockItem> DARK_OAK_COFFIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DARK_OAK_COFFIN);
    public static final DeferredItem<BlockItem> BRIARWOOD_COFFIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_COFFIN);
    public static final DeferredItem<BlockItem> ROTTEN_COFFIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ROTTEN_COFFIN);
    public static final DeferredItem<BlockItem> SPRUCE_GRATED_COFFIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SPRUCE_GRATED_COFFIN);
    public static final DeferredItem<BlockItem> DARK_OAK_GRATED_COFFIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DARK_OAK_GRATED_COFFIN);
    public static final DeferredItem<BlockItem> BRIARWOOD_GRATED_COFFIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_GRATED_COFFIN);
    public static final DeferredItem<BlockItem> ROTTEN_GRATED_COFFIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ROTTEN_GRATED_COFFIN);
    public static final DeferredItem<BlockItem> SPRUCE_PLAIN_COFFIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SPRUCE_PLAIN_COFFIN);
    public static final DeferredItem<BlockItem> DARK_OAK_PLAIN_COFFIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DARK_OAK_PLAIN_COFFIN);
    public static final DeferredItem<BlockItem> BRIARWOOD_PLAIN_COFFIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BRIARWOOD_PLAIN_COFFIN);
    public static final DeferredItem<BlockItem> ROTTEN_PLAIN_COFFIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ROTTEN_PLAIN_COFFIN);
    public static final java.util.List<DeferredItem<BlockItem>> COFFIN_ITEMS = java.util.List.of(
            SPRUCE_COFFIN_ITEM, DARK_OAK_COFFIN_ITEM, BRIARWOOD_COFFIN_ITEM, ROTTEN_COFFIN_ITEM,
            SPRUCE_GRATED_COFFIN_ITEM, DARK_OAK_GRATED_COFFIN_ITEM, BRIARWOOD_GRATED_COFFIN_ITEM, ROTTEN_GRATED_COFFIN_ITEM,
            SPRUCE_PLAIN_COFFIN_ITEM, DARK_OAK_PLAIN_COFFIN_ITEM, BRIARWOOD_PLAIN_COFFIN_ITEM, ROTTEN_PLAIN_COFFIN_ITEM);
    public static final java.util.List<DeferredItem<BlockItem>> SARCOPHAGUS_ITEMS = java.util.List.of(STANDARD_SARCOPHAGUS_ITEM, MOSSY_STANDARD_SARCOPHAGUS_ITEM, DARK_STANDARD_SARCOPHAGUS_ITEM, MOSSY_DARK_STANDARD_SARCOPHAGUS_ITEM, GRAND_SARCOPHAGUS_ITEM, MOSSY_GRAND_SARCOPHAGUS_ITEM, DARK_GRAND_SARCOPHAGUS_ITEM, MOSSY_DARK_GRAND_SARCOPHAGUS_ITEM, MONUMENTAL_SARCOPHAGUS_ITEM, MOSSY_MONUMENTAL_SARCOPHAGUS_ITEM, DARK_MONUMENTAL_SARCOPHAGUS_ITEM, MOSSY_DARK_MONUMENTAL_SARCOPHAGUS_ITEM);
    // Rare result of feeding the Mouth Block (see MouthBlock); the heart of the Hell Sight.
    public static final DeferredItem<Item> WEEPING_EYE = ITEMS.registerSimpleItem("weeping_eye", new Item.Properties().rarity(Rarity.UNCOMMON).fireResistant());
    public static final DeferredItem<BlockItem> CHARRED_FLESH_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CHARRED_FLESH);
    public static final DeferredItem<BlockItem> POROUS_FLESH_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.POROUS_FLESH);
    public static final DeferredItem<BlockItem> VISCERA_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.VISCERA);
    public static final DeferredItem<BlockItem> TENDONS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.TENDONS);
    public static final DeferredItem<BlockItem> HAIR_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HAIR);
    public static final DeferredItem<BlockItem> SMALL_EYEBULB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SMALL_EYEBULB);
    public static final DeferredItem<BlockItem> SKIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SKIN);
    public static final DeferredItem<BlockItem> NERVES_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.NERVES);
    public static final DeferredItem<BlockItem> HEART_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HEART);
    public static final DeferredItem<BlockItem> CAPILLARIES_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.CAPILLARIES);
    public static final DeferredItem<BlockItem> ARTERIES_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ARTERIES);
    public static final DeferredItem<DoubleHighBlockItem> EYEBULB_ITEM = ITEMS.registerItem("eyebulb",
            props -> new DoubleHighBlockItem(ModBlocks.EYEBULB.get(), props));
    public static final DeferredItem<BlockItem> FLESH_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.FLESH_SLAB);
    public static final DeferredItem<BlockItem> ORNATED_CARPET_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ORNATED_CARPET);
    public static final DeferredItem<BlockItem> FLESH_CARPET_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.FLESH_CARPET);
    public static final DeferredItem<BlockItem> RED_CHAIN_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.RED_CHAIN);
    public static final DeferredItem<BlockItem> BLACK_NYLIUM_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLACK_NYLIUM);
    public static final DeferredItem<BlockItem> BLIGHTSTONE_NYLIUM_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTONE_NYLIUM);
    public static final DeferredItem<BlockItem> LUST_FLOWER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.LUST_FLOWER);
    public static final DeferredItem<DoubleHighBlockItem> TALL_CRIMSON_ROOTS_ITEM = ITEMS.registerItem("tall_crimson_roots",
            props -> new DoubleHighBlockItem(ModBlocks.TALL_CRIMSON_ROOTS.get(), props));
    public static final DeferredItem<DoubleHighBlockItem> TALL_BLACK_GRASS_ITEM = ITEMS.registerItem("tall_black_grass",
            props -> new DoubleHighBlockItem(ModBlocks.TALL_BLACK_GRASS.get(), props));
    public static final DeferredItem<BlockItem> HELL_FORGE_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HELL_FORGE_CONTROLLER);
    public static final DeferredItem<BlockItem> DEMONIC_CORE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DEMONIC_CORE);
    public static final DeferredItem<BlockItem> MAGMATIC_CORE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MAGMATIC_CORE);
    public static final DeferredItem<BlockItem> HELL_FORGE_VAULT_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HELL_FORGE_VAULT);
    public static final DeferredItem<BlockItem> BLIGHTED_HELL_FORGE_VAULT_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTED_HELL_FORGE_VAULT);
    public static final DeferredItem<BlockItem> HELL_FORGE_SPEED_CATALYST_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HELL_FORGE_SPEED_CATALYST);
    public static final DeferredItem<BlockItem> HELL_FORGE_YIELD_CATALYST_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.HELL_FORGE_YIELD_CATALYST);
    public static final DeferredItem<BlockItem> BLIGHTED_HELLFORGE_CONTROLLER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTED_HELLFORGE_CONTROLLER);
    public static final DeferredItem<BlockItem> BLIGHTED_CORE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTED_CORE);
    public static final DeferredItem<BlockItem> RAW_BLIGHTSTEEL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.RAW_BLIGHTSTEEL);
    public static final DeferredItem<BlockItem> BLIGHTSTEEL_CASING_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTSTEEL_CASING);
    public static final DeferredItem<BlockItem> BLIGHTED_STABILIZER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTED_STABILIZER);
    public static final DeferredItem<BlockItem> BLIGHTED_BELLOWS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTED_BELLOWS);
    public static final DeferredItem<BlockItem> BLIGHTED_ECONOMIZER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTED_ECONOMIZER);
    public static final DeferredItem<BlockItem> BLIGHTED_WARD_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLIGHTED_WARD);
    public static final DeferredItem<Item> DUSK_DROSS = ITEMS.registerSimpleItem("dusk_dross");
    public static final DeferredItem<Item> FORGED_SCRAP = ITEMS.registerSimpleItem("forged_scrap");
    /** Right-click a Hell Forge Vault to cycle its mode: input, output, fuel. */
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.ForgeWrenchItem> FORGE_WRENCH = ITEMS.registerItem("forge_wrench",
            dev.zsskayr.merlins_inferno.item.ForgeWrenchItem::new, new Item.Properties().stacksTo(1));

    // Testing/admin convenience - the Druid otherwise only ever appears via natural spawning in
    // the Hallowed Grove (see ModBiomeProvider). Background/highlight colors: mossy forest green
    // with a warm bark-gold spot pattern, matching the "nature guardian" theme.
    public static final DeferredItem<DeferredSpawnEggItem> IMP_SPAWN_EGG = ITEMS.registerItem("imp_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.IMP, 0xA8231B, 0xF2C230, props));
    public static final DeferredItem<DeferredSpawnEggItem> STARVED_SPAWN_EGG = ITEMS.registerItem("starved_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.STARVED, 0x2A1A16, 0xFF5A1F, props));
    public static final DeferredItem<DeferredSpawnEggItem> GRYMN_SPAWN_EGG = ITEMS.registerItem("grymn_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.GRYMN, 0x1C1626, 0x8FE0D0, props));
    public static final DeferredItem<DeferredSpawnEggItem> DULLAHAN_SPAWN_EGG = ITEMS.registerItem("dullahan_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.DULLAHAN, 0x1B1F2B, 0xD8D2BC, props));
    public static final DeferredItem<DeferredSpawnEggItem> ELIAS_SPAWN_EGG = ITEMS.registerItem("elias_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.ELIAS, 0xD9D2BC, 0x6FE3F5, props));
    public static final DeferredItem<DeferredSpawnEggItem> SACRED_CULTIST_SPAWN_EGG = ITEMS.registerItem("sacred_cultist_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.SACRED_CULTIST, 0x6B5A48, 0xE8D9A8, props));
    public static final DeferredItem<DeferredSpawnEggItem> CINDER_SPAWN_EGG = ITEMS.registerItem("cinder_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.CINDER, 0xA0967B, 0xE85A17, props));
    public static final DeferredItem<DeferredSpawnEggItem> TEMPLAR_SPAWN_EGG = ITEMS.registerItem("templar_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.TEMPLAR, 0xB8BCC4, 0x2E5FA8, props));
    public static final DeferredItem<DeferredSpawnEggItem> SACRED_PRIEST_SPAWN_EGG = ITEMS.registerItem("sacred_priest_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.SACRED_PRIEST, 0xF2EEDC, 0xC9A227, props));
    public static final DeferredItem<DeferredSpawnEggItem> ANDRAS_SPAWN_EGG = ITEMS.registerItem("andras_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.ANDRAS, 0x5A0E0E, 0xC9A227, props));
    public static final DeferredItem<DeferredSpawnEggItem> OSTARA_SPAWN_EGG = ITEMS.registerItem("ostara_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.OSTARA, 0x5FA85F, 0xF2B8D0, props));
    public static final DeferredItem<DeferredSpawnEggItem> CIRCE_SPAWN_EGG = ITEMS.registerItem("circe_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.CIRCE, 0x5B2150, 0x8C8580, props));
    public static final DeferredItem<DeferredSpawnEggItem> GROVE_WOLF_SPAWN_EGG = ITEMS.registerItem("grove_wolf_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.GROVE_WOLF, 0x7D7A80, 0x5B2150, props));
    public static final DeferredItem<DeferredSpawnEggItem> GROVE_PIG_SPAWN_EGG = ITEMS.registerItem("grove_pig_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.GROVE_PIG, 0xF0A5A2, 0x5B2150, props));
    public static final DeferredItem<DeferredSpawnEggItem> DRUID_SPAWN_EGG = ITEMS.registerItem("druid_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.DRUID, 0x4A6B3D, 0xC9A66B, props));
    /** One saddle for every mount of the mod; it was the Hyde Saddle, and saddles saved under that name still load. */
    public static final DeferredItem<Item> MONSTER_SADDLE =
            ITEMS.registerSimpleItem("monster_saddle", new Item.Properties().stacksTo(1));
    /** Two seats, for a wyvern that has the back for them. */
    public static final DeferredItem<Item> GREAT_MONSTER_SADDLE =
            ITEMS.registerSimpleItem("great_monster_saddle", new Item.Properties().stacksTo(1));
    static {
        ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "hyde_saddle"),
                MONSTER_SADDLE.getId());
        for (String look : new String[]{"", "mossy_", "murky_", "pale_", "dark_"}) { // as their blocks, see ModBlocks
            ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, look + "river_pebbles"),
                    net.minecraft.resources.ResourceLocation.withDefaultNamespace("gravel"));
        }
    }
    /** A day of growth for a tamed Hyde, fed by hand (see HydeEntity#mobInteract). */
    public static final DeferredItem<Item> HYDE_KIBBLE =
            ITEMS.registerSimpleItem("hyde_kibble", new Item.Properties().stacksTo(16));
    /** The Krandal's: some days of growth at a mouthful, for an animal that grows for a thousand of them. */
    public static final DeferredItem<Item> KRANDAL_KIBBLE =
            ITEMS.registerSimpleItem("krandal_kibble", new Item.Properties().stacksTo(16));
    /** The Courser's: grain, apple and honey, days of growth at a mouthful. */
    public static final DeferredItem<Item> COURSER_KIBBLE =
            ITEMS.registerSimpleItem("courser_kibble", new Item.Properties().stacksTo(16));
    /** The wyverns', all four of them: see WyvernParts for what it is worth. */
    public static final DeferredItem<Item> WYVERN_KIBBLE =
            ITEMS.registerSimpleItem("wyvern_kibble", new Item.Properties().stacksTo(16));

    // --- What a wyvern leaves: scales, shed by the tamed or off the slain; the rest only off the slain. See entity.wyvern.WyvernParts. ---
    public static final DeferredItem<Item> SOLSTICE_SCALE = ITEMS.registerSimpleItem("solstice_scale", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> TEMPEST_SCALE = ITEMS.registerSimpleItem("tempest_scale", new Item.Properties());
    public static final DeferredItem<Item> VERDANT_SCALE = ITEMS.registerSimpleItem("verdant_scale", new Item.Properties());
    public static final DeferredItem<Item> BOREAL_SCALE = ITEMS.registerSimpleItem("boreal_scale", new Item.Properties());
    public static final DeferredItem<Item> WYVERN_HORN = ITEMS.registerSimpleItem("wyvern_horn", new Item.Properties());
    public static final DeferredItem<Item> WYVERN_TALON = ITEMS.registerSimpleItem("wyvern_talon", new Item.Properties());
    public static final DeferredItem<Item> WYVERN_MEMBRANE = ITEMS.registerSimpleItem("wyvern_membrane", new Item.Properties());
    // One thing made of each kind: see item.wyvern.
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.wyvern.EmberFlaskItem> EMBER_FLASK =
            ITEMS.registerItem("ember_flask", dev.zsskayr.merlins_inferno.item.wyvern.EmberFlaskItem::new, new Item.Properties().stacksTo(1).fireResistant());
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.wyvern.GaleFanItem> GALE_FAN =
            ITEMS.registerItem("gale_fan", dev.zsskayr.merlins_inferno.item.wyvern.GaleFanItem::new, new Item.Properties().stacksTo(1));
    /** The Winter's Orb, once the Frost Lantern: see {@link dev.zsskayr.merlins_inferno.item.wyvern.FrostLantern}. */
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.wyvern.FrostLantern> FROST_LANTERN =
            ITEMS.registerItem("frost_lantern", dev.zsskayr.merlins_inferno.item.wyvern.FrostLantern::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.wyvern.MossMantleItem> MOSS_MANTLE =
            ITEMS.registerItem("moss_mantle", dev.zsskayr.merlins_inferno.item.wyvern.MossMantleItem::new, new Item.Properties().stacksTo(1));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.wyvern.VerdantVineItem> VERDANT_VINE =
            ITEMS.registerItem("verdant_vine", dev.zsskayr.merlins_inferno.item.wyvern.VerdantVineItem::new, new Item.Properties().stacksTo(1));

    // What reads the blood of a mount: the lens one, once; the glasses any, while they are worn.
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.CollectorsLensItem> COLLECTORS_LENS =
            ITEMS.registerItem("collectors_lens", dev.zsskayr.merlins_inferno.item.CollectorsLensItem::new, new Item.Properties().stacksTo(16));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.CollectorsGlassesItem> COLLECTORS_GLASSES =
            ITEMS.registerItem("collectors_glasses", dev.zsskayr.merlins_inferno.item.CollectorsGlassesItem::new, new Item.Properties().stacksTo(1));

    /** A rare cut off big game: a whole meal once cooked, and what mends a mount best raw (see MealMend). */
    public static final DeferredItem<Item> PRIME_CUT = ITEMS.registerSimpleItem("prime_cut",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.25F).build()));
    public static final DeferredItem<Item> COOKED_PRIME_CUT = ITEMS.registerSimpleItem("cooked_prime_cut",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(14).saturationModifier(9F / 14F).build()));

    /** The other two ways a cut is prepared: frozen feeds a player like a raw one, seasoned like a cooked one. */
    public static final DeferredItem<Item> FROZEN_PRIME_CUT = ITEMS.registerSimpleItem("frozen_prime_cut",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(4).saturationModifier(0.25F).build()));
    public static final DeferredItem<Item> SEASONED_PRIME_CUT = ITEMS.registerSimpleItem("seasoned_prime_cut",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(14).saturationModifier(9F / 14F).build()));

    // Hyde armor: one item covers the whole creature. The numbers live in item.CreatureArmor.
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.CreatureArmorItem> DEMONBLOOD_HYDE_ARMOR =
            ITEMS.registerItem("demonblood_hyde_armor", props -> new dev.zsskayr.merlins_inferno.item.CreatureArmorItem(
                    dev.zsskayr.merlins_inferno.item.CreatureArmor.DEMONBLOOD_HYDE, props));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.CreatureArmorItem> EBONY_HYDE_ARMOR =
            ITEMS.registerItem("ebony_hyde_armor", props -> new dev.zsskayr.merlins_inferno.item.CreatureArmorItem(
                    dev.zsskayr.merlins_inferno.item.CreatureArmor.EBONY_HYDE, props));

    public static final DeferredItem<DeferredSpawnEggItem> KRANDAL_SPAWN_EGG = ITEMS.registerItem("krandal_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.KRANDAL, 0x2A3A34, 0x58D6C0, props));

    /** One for each breed of the Courser, whatever land it is used in. */
    public static final DeferredItem<DeferredSpawnEggItem> SPRING_COURSER_SPAWN_EGG = courserEgg("spring", 0x8A6A43, 0x55602F);
    public static final DeferredItem<DeferredSpawnEggItem> SUMMER_COURSER_SPAWN_EGG = courserEgg("summer", 0xC4924E, 0x96441F);
    public static final DeferredItem<DeferredSpawnEggItem> AUTUMN_COURSER_SPAWN_EGG = courserEgg("autumn", 0x4E392C, 0x9C8468);
    public static final DeferredItem<DeferredSpawnEggItem> WINTER_COURSER_SPAWN_EGG = courserEgg("winter", 0x7F8A92, 0x3A4856);
    static { ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "courser_spawn_egg"), SPRING_COURSER_SPAWN_EGG.getId()); }
    private static DeferredItem<DeferredSpawnEggItem> courserEgg(String breed, int back, int spots) {
        net.minecraft.nbt.CompoundTag one = new net.minecraft.nbt.CompoundTag();
        one.putString("id", Merlins_inferno.MODID + ":courser");
        one.putString(dev.zsskayr.merlins_inferno.entity.courser.CourserEntity.BREED, breed);
        return ITEMS.registerItem(breed + "_courser_spawn_egg", props -> new DeferredSpawnEggItem(ModEntityTypes.COURSER, back, spots,
                props.component(net.minecraft.core.component.DataComponents.ENTITY_DATA, net.minecraft.world.item.component.CustomData.of(one))));
    }

    public static final DeferredItem<DeferredSpawnEggItem> SOLSTICE_WYVERN_SPAWN_EGG = ITEMS.registerItem("solstice_wyvern_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.SOLSTICE_WYVERN, 0xB98A4E, 0xF07A24, props));
    public static final DeferredItem<DeferredSpawnEggItem> TEMPEST_WYVERN_SPAWN_EGG = ITEMS.registerItem("tempest_wyvern_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.TEMPEST_WYVERN, 0x9C3B20, 0xDCAE74, props));
    public static final DeferredItem<DeferredSpawnEggItem> BOREAL_WYVERN_SPAWN_EGG = ITEMS.registerItem("boreal_wyvern_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.BOREAL_WYVERN, 0x56606C, 0xE5DCC6, props));
    public static final DeferredItem<DeferredSpawnEggItem> VERDANT_WYVERN_SPAWN_EGG = ITEMS.registerItem("verdant_wyvern_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.VERDANT_WYVERN, 0x3F5A3C, 0x884A48, props));

    public static final DeferredItem<DeferredSpawnEggItem> HYDE_SPAWN_EGG = ITEMS.registerItem("hyde_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.HYDE, 0x302C38, 0xD65942, props));

    // --- Circle 1 -> 2: the three boss key items (one per route) and the Pandora Box they are offered to.
    // Each route boss drops its Soul as the key: Andras the Soul of Avarice, Ostara the Soul of Spring, Elias the Soul of Vigil.
    // Placed with the Nether Star in the Pandora Box (see menu.PandoraBoxMenu). ---
    public static final DeferredItem<Item> SOUL_OF_SPRING = ITEMS.registerSimpleItem("soul_of_spring",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> SOUL_OF_THE_WILD = ITEMS.registerSimpleItem("soul_of_the_wild",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> SOUL_OF_VIGIL = ITEMS.registerSimpleItem("soul_of_vigil",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> SOUL_OF_SORROW = ITEMS.registerSimpleItem("soul_of_sorrow",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.SoulVesselItem> SOUL_VESSEL = ITEMS.registerItem("soul_vessel",
            props -> new dev.zsskayr.merlins_inferno.item.SoulVesselItem(props.stacksTo(1).rarity(Rarity.UNCOMMON).fireResistant()));

    public static final DeferredItem<SoulOfServingItem> SOUL_OF_SERVING = ITEMS.registerItem("soul_of_serving",
            SoulOfServingItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    /** Creative tab only: no recipe, no loot. */
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.BeastEditorItem> BEAST_EDITOR = ITEMS.registerItem("beast_editor",
            dev.zsskayr.merlins_inferno.item.BeastEditorItem::new, new Item.Properties().stacksTo(1).rarity(Rarity.EPIC).fireResistant());
    public static final DeferredItem<Item> GRACE_OF_REVELATION = ITEMS.registerSimpleItem("grace_of_revelation",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> GRACE_OF_DEVOTION = ITEMS.registerSimpleItem("grace_of_devotion",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> GRACE_OF_RUIN = ITEMS.registerSimpleItem("grace_of_ruin",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> GRACE_OF_SEVERANCE = ITEMS.registerSimpleItem("grace_of_severance",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    public static final DeferredItem<Item> GRACE_OF_SILENCE = ITEMS.registerSimpleItem("grace_of_silence",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant());
    /** Ostara's fruit, no longer a key: an enchanted golden apple's blessings for twenty minutes. */
    public static final DeferredItem<Item> EVES_SECRET = ITEMS.registerSimpleItem("eves_secret",
            new Item.Properties().stacksTo(1).rarity(Rarity.RARE).fireResistant().food(new FoodProperties.Builder().nutrition(8).saturationModifier(1.2F).alwaysEdible()
                    .effect(() -> new MobEffectInstance(MobEffects.REGENERATION, 24000, 1), 1.0F)
                    .effect(() -> new MobEffectInstance(MobEffects.ABSORPTION, 24000, 3), 1.0F)
                    .effect(() -> new MobEffectInstance(MobEffects.DAMAGE_RESISTANCE, 24000, 0), 1.0F)
                    .effect(() -> new MobEffectInstance(MobEffects.FIRE_RESISTANCE, 24000, 0), 1.0F)
                    .build()));
    /** Drinkable: ten minutes of immunity to Poison. */
    public static final DeferredItem<AntidoteItem> ANTIDOTE = ITEMS.registerItem("antidote",
            props -> new AntidoteItem(props.stacksTo(16).rarity(Rarity.UNCOMMON)));
    // Wards against Red Lyrium's Demonified (mark.DemonifiedWard): the amulet anywhere in the inventory or a Curios slot, the elixir for five minutes.
    // Salamander Bracelet: Cinder teeth wrapped in Devil Flesh, bound with the Primordial Ember (drop of the first Circle 2 boss, no source yet).
    public static final DeferredItem<Item> CINDER_TOOTH = ITEMS.registerSimpleItem("cinder_tooth", new Item.Properties().fireResistant());
    public static final DeferredItem<Item> PRIMORDIAL_EMBER = ITEMS.registerSimpleItem("primordial_ember",
            new Item.Properties().fireResistant().rarity(Rarity.EPIC));
    public static final DeferredItem<Item> SALAMANDER_BRACELET = ITEMS.registerSimpleItem("salamander_bracelet",
            new Item.Properties().stacksTo(1).fireResistant().rarity(Rarity.RARE));
    public static final DeferredItem<Item> WARDING_AMULET = ITEMS.registerSimpleItem("warding_amulet",
            new Item.Properties().stacksTo(1).rarity(Rarity.UNCOMMON));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.WardingElixirItem> WARDING_ELIXIR = ITEMS.registerItem("warding_elixir",
            props -> new dev.zsskayr.merlins_inferno.item.WardingElixirItem(props.stacksTo(16).rarity(Rarity.UNCOMMON)));
    // Found in the Sacred Church's chest. Survives death (see event.PandoraHandler).
    public static final DeferredItem<PandoraBoxItem> PANDORA_BOX = ITEMS.registerItem("pandora_box",
            props -> new PandoraBoxItem(ModBlocks.PANDORA_BOX.get(), props.stacksTo(1).rarity(Rarity.EPIC).fireResistant()));
    // Forged in the opened Pandora Box (Circle 2 only). Their portals are future content (Circle 2 dimensions).
    public static final DeferredItem<OblivionKeyItem> OBLIVION_KEY = ITEMS.registerItem("oblivion_key",
            props -> new OblivionKeyItem(props.durability(3).setNoRepair().rarity(Rarity.RARE).fireResistant()));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.ElysiumKeyItem> ELYSIUM_KEY = ITEMS.registerItem("elysium_key",
            props -> new dev.zsskayr.merlins_inferno.item.ElysiumKeyItem(props.durability(3).setNoRepair().rarity(Rarity.RARE).fireResistant()));
    /** Lights an Evergarden portal in a Mossy Obsidian frame. It was {@code forest_key} while its portal did not exist; saves keep working through the alias. */
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.EvergardenKeyItem> EVERGARDEN_KEY = ITEMS.registerItem("evergarden_key",
            props -> new dev.zsskayr.merlins_inferno.item.EvergardenKeyItem(props.durability(3).setNoRepair().rarity(Rarity.RARE).fireResistant()));

    static {
        ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "forest_key"),
                net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "evergarden_key"));
    }

    // --- Marks (item.MarkItem): cursed, soulbound power that binds to its bearer; the Curios slot is "mark". ---
    /** 6% from Cain. What it does lives in the Mark handlers; it is cured only by a Scroll of Splitter. */
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.MarkItem> MARK_OF_THE_DAMNED = ITEMS.registerItem("mark_of_the_damned",
            props -> new dev.zsskayr.merlins_inferno.item.MarkItem(props.rarity(Rarity.EPIC)));
    /** The Celestial route's Mark, a rare reward of Mikhael (mark.prophet). */
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.MarkItem> MARK_OF_THE_PROPHET = ITEMS.registerItem("mark_of_the_prophet",
            props -> new dev.zsskayr.merlins_inferno.item.MarkItem(props.rarity(Rarity.EPIC)));
    /** The only cure for a Mark: a Cleric's expensive trade, or rarely the Sacred Priest's drop. */
    public static final DeferredItem<BlockItem> INFERNAL_COVENANT_STONE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.INFERNAL_COVENANT_STONE);
    public static final DeferredItem<BlockItem> MUNDANE_COVENANT_STONE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.MUNDANE_COVENANT_STONE);
    public static final DeferredItem<BlockItem> ANGELIC_COVENANT_STONE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ANGELIC_COVENANT_STONE);
    /** Breaks the reader's Covenant (covenant.Covenants). */
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.ScrollOfForsakenOathItem> SCROLL_OF_FORSAKEN_OATH = ITEMS.registerItem("scroll_of_forsaken_oath",
            props -> new dev.zsskayr.merlins_inferno.item.ScrollOfForsakenOathItem(props.stacksTo(1).rarity(Rarity.RARE)));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.ScrollOfSplitterItem> SCROLL_OF_SPLITTER = ITEMS.registerItem("scroll_of_splitter",
            props -> new dev.zsskayr.merlins_inferno.item.ScrollOfSplitterItem(props.stacksTo(1).rarity(Rarity.RARE)));

    // --- Runes: crafting reagents, no use yet. Which rune is which is meant to be shuffled per world (planned). ---
    public static final DeferredItem<Item> RUNE_KAUNAN = ITEMS.registerSimpleItem("rune_kaunan", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RUNE_SOWILO = ITEMS.registerSimpleItem("rune_sowilo", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RUNE_LAGUZ = ITEMS.registerSimpleItem("rune_laguz", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RUNE_YNGVI = ITEMS.registerSimpleItem("rune_yngvi", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RUNE_GYFU = ITEMS.registerSimpleItem("rune_gyfu", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RUNE_RAIDO = ITEMS.registerSimpleItem("rune_raido", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RUNE_ISAZ = ITEMS.registerSimpleItem("rune_isaz", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RUNE_MANNAZ = ITEMS.registerSimpleItem("rune_mannaz", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RUNE_NAUDIZ = ITEMS.registerSimpleItem("rune_naudiz", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RUNE_BERKANAN = ITEMS.registerSimpleItem("rune_berkanan", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RUNE_ODAL = ITEMS.registerSimpleItem("rune_odal", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RUNE_TIWAZ = ITEMS.registerSimpleItem("rune_tiwaz", new Item.Properties().rarity(Rarity.UNCOMMON));
    public static final DeferredItem<Item> RUNE_SKULL = ITEMS.registerSimpleItem("rune_skull", new Item.Properties().rarity(Rarity.UNCOMMON));

    // --- Circle 1 legendary swords (one per route, equal power): the Hollow Relic (very rare boss/miniboss drop, one use) is the crafting core of each. ---
    public static final DeferredItem<SwordItem> HOLLOW_RELIC = ITEMS.registerItem("hollow_relic",
            props -> new SwordItem(ModTiers.HOLLOW_RELIC, props.rarity(Rarity.UNCOMMON).attributes(SwordItem.createAttributes(ModTiers.HOLLOW_RELIC, 3, -2.4F))));
    /** An axe, not a sword: heavy and slow, burns what it hits, and bullies the weak - see DebtCollectorHandler. */
    public static final DeferredItem<AxeItem> DEBT_COLLECTOR = ITEMS.registerItem("debt_collector",
            props -> new AxeItem(ModTiers.LEGENDARY, props.rarity(Rarity.EPIC).fireResistant().attributes(AxeItem.createAttributes(ModTiers.LEGENDARY, 7.0F, -3.0F))) {
                @Override
                public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
                    target.igniteForSeconds(6);
                    return super.hurtEnemy(stack, target, attacker);
                }

                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    tooltip.add(Component.translatable("item.merlins_inferno.debt_collector.tooltip.fire").withStyle(ChatFormatting.GOLD));
                    tooltip.add(Component.translatable("item.merlins_inferno.debt_collector.tooltip.evil").withStyle(ChatFormatting.DARK_RED));
                    tooltip.add(Component.translatable("item.merlins_inferno.debt_collector.tooltip.weak").withStyle(ChatFormatting.DARK_RED));
                }
            });
    /** A dagger, not a sword: quick, light hits that poison what they cut. */
    public static final DeferredItem<SwordItem> EDENS_THORN = ITEMS.registerItem("edens_thorn",
            props -> new SwordItem(ModTiers.LEGENDARY, props.rarity(Rarity.EPIC).attributes(SwordItem.createAttributes(ModTiers.LEGENDARY, -2, -1.0F))) {
                @Override
                public boolean hurtEnemy(ItemStack stack, LivingEntity target, LivingEntity attacker) {
                    target.addEffect(new MobEffectInstance(MobEffects.POISON, 100, 1), attacker);
                    return super.hurtEnemy(stack, target, attacker);
                }

                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    tooltip.add(Component.translatable("item.merlins_inferno.edens_thorn.tooltip").withStyle(ChatFormatting.DARK_GREEN));
                }
            });
    /** Sanctified II on every hit and 1.5x damage to anything stronger than the wielder (VigilsSorrowHandler); Holy I built in (InnateEnchantments). */
    public static final DeferredItem<SwordItem> VIGILS_SORROW = ITEMS.registerItem("vigils_sorrow",
            props -> new SwordItem(ModTiers.LEGENDARY, props.rarity(Rarity.EPIC).attributes(SwordItem.createAttributes(ModTiers.LEGENDARY, 3, -2.6F))) {
                @Override
                public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> tooltip, TooltipFlag flag) {
                    super.appendHoverText(stack, context, tooltip, flag);
                    tooltip.add(Component.translatable("item.merlins_inferno.vigils_sorrow.tooltip.sanctified").withStyle(ChatFormatting.GOLD));
                    tooltip.add(Component.translatable("item.merlins_inferno.vigils_sorrow.tooltip.strong").withStyle(ChatFormatting.YELLOW));
                }
            });

    // --- Circle 2, Celestial route: Luminite, the gem of fallen meteors (see event.MeteorHandler) and, very rarely, of untouched Lyrium
    // geodes (LyriumBlock). Tools and armor are crafted straight from the gem, like diamond; the sword and axe come out already
    // carrying Holy. Tools use the Lyrium Rod as the handle, like Seraphium's.
    // ModTiers.LUMINITE / ModArmorMaterials.LUMINITE; the armor's set bonus is event.SkyboundHandler. ---
    public static final DeferredItem<Item> LUMINITE_GEM = ITEMS.registerSimpleItem("luminite_gem", new Item.Properties());
    public static final DeferredItem<BlockItem> LUMINITE_CLUSTER_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.LUMINITE_CLUSTER);
    public static final DeferredItem<BlockItem> LUMINITE_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.LUMINITE_BLOCK);

    // Meteorite: the rock of fallen meteors, and what it smelts and cuts into.
    public static final DeferredItem<BlockItem> METEORITE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.METEORITE);
    public static final DeferredItem<BlockItem> SMOOTH_METEORITE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SMOOTH_METEORITE);
    public static final DeferredItem<BlockItem> SMOOTH_METEORITE_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SMOOTH_METEORITE_STAIRS);
    public static final DeferredItem<BlockItem> SMOOTH_METEORITE_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SMOOTH_METEORITE_SLAB);
    public static final DeferredItem<BlockItem> SMOOTH_METEORITE_WALL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.SMOOTH_METEORITE_WALL);
    public static final DeferredItem<BlockItem> METEORITE_BRICKS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.METEORITE_BRICKS);
    public static final DeferredItem<BlockItem> METEORITE_BRICKS_STAIRS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.METEORITE_BRICKS_STAIRS);
    public static final DeferredItem<BlockItem> METEORITE_BRICKS_SLAB_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.METEORITE_BRICKS_SLAB);
    public static final DeferredItem<BlockItem> METEORITE_BRICKS_WALL_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.METEORITE_BRICKS_WALL);

    public static final DeferredItem<SwordItem> LUMINITE_SWORD = ITEMS.registerItem("luminite_sword",
            props -> new SwordItem(ModTiers.LUMINITE, props.attributes(SwordItem.createAttributes(ModTiers.LUMINITE, 3, -2.2F))));
    public static final DeferredItem<AxeItem> LUMINITE_AXE = ITEMS.registerItem("luminite_axe",
            props -> new AxeItem(ModTiers.LUMINITE, props.attributes(AxeItem.createAttributes(ModTiers.LUMINITE, 5.5F, -3.0F))));
    public static final DeferredItem<ShovelItem> LUMINITE_SHOVEL = ITEMS.registerItem("luminite_shovel",
            props -> new ShovelItem(ModTiers.LUMINITE, props.attributes(ShovelItem.createAttributes(ModTiers.LUMINITE, 1.5F, -3.0F))));
    public static final DeferredItem<PickaxeItem> LUMINITE_PICKAXE = ITEMS.registerItem("luminite_pickaxe",
            props -> new PickaxeItem(ModTiers.LUMINITE, props.attributes(PickaxeItem.createAttributes(ModTiers.LUMINITE, 1.0F, -2.8F))));
    public static final DeferredItem<HoeItem> LUMINITE_HOE = ITEMS.registerItem("luminite_hoe",
            props -> new HoeItem(ModTiers.LUMINITE, props.attributes(HoeItem.createAttributes(ModTiers.LUMINITE, -4.5F, 0.0F))));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.MaterialBowItem> LUMINITE_BOW = ITEMS.registerItem("luminite_bow",
            props -> new dev.zsskayr.merlins_inferno.item.MaterialBowItem(props.durability(2200), 2.5D, LUMINITE_GEM));

    public static final DeferredItem<ArmorItem> LUMINITE_HELMET = ITEMS.registerItem("luminite_helmet",
            props -> new dev.zsskayr.merlins_inferno.item.LuminiteArmorItem(ModArmorMaterials.LUMINITE, ArmorItem.Type.HELMET, props.durability(ArmorItem.Type.HELMET.getDurability(160))));
    public static final DeferredItem<ArmorItem> LUMINITE_CHESTPLATE = ITEMS.registerItem("luminite_chestplate",
            props -> new dev.zsskayr.merlins_inferno.item.LuminiteArmorItem(ModArmorMaterials.LUMINITE, ArmorItem.Type.CHESTPLATE, props.durability(ArmorItem.Type.CHESTPLATE.getDurability(160))));
    public static final DeferredItem<ArmorItem> LUMINITE_LEGGINGS = ITEMS.registerItem("luminite_leggings",
            props -> new dev.zsskayr.merlins_inferno.item.LuminiteArmorItem(ModArmorMaterials.LUMINITE, ArmorItem.Type.LEGGINGS, props.durability(ArmorItem.Type.LEGGINGS.getDurability(160))));
    public static final DeferredItem<ArmorItem> LUMINITE_BOOTS = ITEMS.registerItem("luminite_boots",
            props -> new dev.zsskayr.merlins_inferno.item.LuminiteArmorItem(ModArmorMaterials.LUMINITE, ArmorItem.Type.BOOTS, props.durability(ArmorItem.Type.BOOTS.getDurability(160))));

    /** Points at the nearest unclaimed meteor of this world - see StarSeekerItem. */
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.StarSeekerItem> STAR_SEEKER = ITEMS.registerItem("star_seeker",
            props -> new dev.zsskayr.merlins_inferno.item.StarSeekerItem(props.stacksTo(1).rarity(Rarity.UNCOMMON)));

    // --- Circle 2: Ebony (Cain, the Flesh Golem and the Ebony Debris of Oblivion) and the Dark Coven. The scrap comes from
    // Ebony Debris, rarely from Ancient Debris, and from Oblivion's bosses; the Hell Forge turns it into the bar (one to one).
    // Tools use Withered Bone as the handle, like the other sets; see ModTiers.EBONY / ModArmorMaterials.EBONY. ---
    public static final DeferredItem<Item> EBONY_SCRAP = ITEMS.registerSimpleItem("ebony_scrap", new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> EBONY_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.EBONY_BLOCK, new Item.Properties().fireResistant());
    public static final DeferredItem<Item> EBONY_BAR = ITEMS.registerSimpleItem("ebony_bar", new Item.Properties().fireResistant());
    public static final DeferredItem<BlockItem> BLACK_STEM_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLACK_STEM);
    public static final DeferredItem<BlockItem> BLACK_WART_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLACK_WART_BLOCK);
    public static final DeferredItem<BlockItem> BLACK_FUNGUS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLACK_FUNGUS);
    public static final DeferredItem<BlockItem> BLACK_GRASS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLACK_GRASS);
    public static final DeferredItem<BlockItem> BLACK_VINES_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLACK_VINES);
    public static final DeferredItem<BlockItem> OBLIVION_SHROOMLIGHT_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.OBLIVION_SHROOMLIGHT);
    // Dropped by Soul Shroomlight (2-4); four make one back.
    public static final DeferredItem<Item> SOUL_SPORE = ITEMS.registerSimpleItem("soul_spore", new Item.Properties());
    public static final DeferredItem<BlockItem> BLACK_SPROUTS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLACK_SPROUTS);
    public static final DeferredItem<BlockItem> BLACK_ROOTS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.BLACK_ROOTS);
    public static final DeferredItem<BlockItem> EBONY_DEBRIS_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.EBONY_DEBRIS, new Item.Properties().fireResistant());

    public static final DeferredItem<SwordItem> EBONY_SWORD = ITEMS.registerItem("ebony_sword",
            props -> new SwordItem(ModTiers.EBONY, props.fireResistant().attributes(SwordItem.createAttributes(ModTiers.EBONY, 3, -2.6F))));
    public static final DeferredItem<AxeItem> EBONY_AXE = ITEMS.registerItem("ebony_axe",
            props -> new AxeItem(ModTiers.EBONY, props.fireResistant().attributes(AxeItem.createAttributes(ModTiers.EBONY, 5.0F, -3.2F))));
    public static final DeferredItem<ShovelItem> EBONY_SHOVEL = ITEMS.registerItem("ebony_shovel",
            props -> new ShovelItem(ModTiers.EBONY, props.fireResistant().attributes(ShovelItem.createAttributes(ModTiers.EBONY, 1.5F, -3.0F))));
    public static final DeferredItem<PickaxeItem> EBONY_PICKAXE = ITEMS.registerItem("ebony_pickaxe",
            props -> new PickaxeItem(ModTiers.EBONY, props.fireResistant().attributes(PickaxeItem.createAttributes(ModTiers.EBONY, 1.0F, -2.8F))));
    public static final DeferredItem<HoeItem> EBONY_HOE = ITEMS.registerItem("ebony_hoe",
            props -> new HoeItem(ModTiers.EBONY, props.fireResistant().attributes(HoeItem.createAttributes(ModTiers.EBONY, -4.0F, 0.0F))));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.MaterialBowItem> EBONY_BOW = ITEMS.registerItem("ebony_bow",
            props -> new dev.zsskayr.merlins_inferno.item.MaterialBowItem(props.durability(2400).fireResistant(), 3.0D, EBONY_BAR));

    public static final DeferredItem<ArmorItem> EBONY_HELMET = ITEMS.registerItem("ebony_helmet",
            props -> new dev.zsskayr.merlins_inferno.item.EbonyArmorItem(ModArmorMaterials.EBONY, ArmorItem.Type.HELMET, props.fireResistant().durability(ArmorItem.Type.HELMET.getDurability(180))));
    public static final DeferredItem<ArmorItem> EBONY_CHESTPLATE = ITEMS.registerItem("ebony_chestplate",
            props -> new dev.zsskayr.merlins_inferno.item.EbonyArmorItem(ModArmorMaterials.EBONY, ArmorItem.Type.CHESTPLATE, props.fireResistant().durability(ArmorItem.Type.CHESTPLATE.getDurability(180))));
    public static final DeferredItem<ArmorItem> EBONY_LEGGINGS = ITEMS.registerItem("ebony_leggings",
            props -> new dev.zsskayr.merlins_inferno.item.EbonyArmorItem(ModArmorMaterials.EBONY, ArmorItem.Type.LEGGINGS, props.fireResistant().durability(ArmorItem.Type.LEGGINGS.getDurability(180))));
    public static final DeferredItem<ArmorItem> EBONY_BOOTS = ITEMS.registerItem("ebony_boots",
            props -> new dev.zsskayr.merlins_inferno.item.EbonyArmorItem(ModArmorMaterials.EBONY, ArmorItem.Type.BOOTS, props.fireResistant().durability(ArmorItem.Type.BOOTS.getDurability(180))));

    // --- Circle 2: Eldren, the Mundane route's metal (see ModBlocks.ELDREN_ORE). Material and gear share one name: Eldren (the ids were "paragonium_*" up to v0.0.26-alpha).
    // No recipe makes the ingot: it will come from trades, so for now none of this is reachable in survival. Tools only, no armor yet.
    // The strongest ordinary set of the Circle, above Ebony: see ModTiers.ELDREN. ---
    public static final DeferredItem<BlockItem> ELDREN_ORE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ELDREN_ORE);
    public static final DeferredItem<BlockItem> DEEPSLATE_ELDREN_ORE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DEEPSLATE_ELDREN_ORE);
    public static final DeferredItem<BlockItem> RAW_ELDREN_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.RAW_ELDREN_BLOCK);
    public static final DeferredItem<BlockItem> ELDREN_BLOCK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ELDREN_BLOCK);
    public static final DeferredItem<Item> RAW_ELDREN = ITEMS.registerSimpleItem("raw_eldren", new Item.Properties());
    public static final DeferredItem<Item> ELDREN_SCRAP = ITEMS.registerSimpleItem("eldren_scrap", new Item.Properties());
    public static final DeferredItem<Item> ELDREN_NUGGET = ITEMS.registerSimpleItem("eldren_nugget", new Item.Properties());
    public static final DeferredItem<Item> ELDREN_INGOT = ITEMS.registerSimpleItem("eldren_ingot", new Item.Properties());

    public static final DeferredItem<SwordItem> ELDREN_SWORD = ITEMS.registerItem("eldren_sword",
            props -> new SwordItem(ModTiers.ELDREN, props.attributes(SwordItem.createAttributes(ModTiers.ELDREN, 3, -2.4F))));
    public static final DeferredItem<AxeItem> ELDREN_AXE = ITEMS.registerItem("eldren_axe",
            props -> new AxeItem(ModTiers.ELDREN, props.attributes(AxeItem.createAttributes(ModTiers.ELDREN, 5.0F, -3.1F))));
    public static final DeferredItem<ShovelItem> ELDREN_SHOVEL = ITEMS.registerItem("eldren_shovel",
            props -> new ShovelItem(ModTiers.ELDREN, props.attributes(ShovelItem.createAttributes(ModTiers.ELDREN, 1.5F, -3.0F))));
    public static final DeferredItem<PickaxeItem> ELDREN_PICKAXE = ITEMS.registerItem("eldren_pickaxe",
            props -> new PickaxeItem(ModTiers.ELDREN, props.attributes(PickaxeItem.createAttributes(ModTiers.ELDREN, 1.0F, -2.8F))));
    public static final DeferredItem<HoeItem> ELDREN_HOE = ITEMS.registerItem("eldren_hoe",
            props -> new HoeItem(ModTiers.ELDREN, props.attributes(HoeItem.createAttributes(ModTiers.ELDREN, -4.0F, 0.0F))));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.MaterialBowItem> ELDREN_BOW = ITEMS.registerItem("eldren_bow",
            props -> new dev.zsskayr.merlins_inferno.item.MaterialBowItem(props.durability(2600), 3.25D, ELDREN_INGOT));

    public static final DeferredItem<ArmorItem> ELDREN_HELMET = ITEMS.registerItem("eldren_helmet",
            props -> new dev.zsskayr.merlins_inferno.item.EldrenArmorItem(ModArmorMaterials.ELDREN, ArmorItem.Type.HELMET, props.durability(ArmorItem.Type.HELMET.getDurability(190))));
    public static final DeferredItem<ArmorItem> ELDREN_CHESTPLATE = ITEMS.registerItem("eldren_chestplate",
            props -> new dev.zsskayr.merlins_inferno.item.EldrenArmorItem(ModArmorMaterials.ELDREN, ArmorItem.Type.CHESTPLATE, props.durability(ArmorItem.Type.CHESTPLATE.getDurability(190))));
    public static final DeferredItem<ArmorItem> ELDREN_LEGGINGS = ITEMS.registerItem("eldren_leggings",
            props -> new dev.zsskayr.merlins_inferno.item.EldrenArmorItem(ModArmorMaterials.ELDREN, ArmorItem.Type.LEGGINGS, props.durability(ArmorItem.Type.LEGGINGS.getDurability(190))));
    public static final DeferredItem<ArmorItem> ELDREN_BOOTS = ITEMS.registerItem("eldren_boots",
            props -> new dev.zsskayr.merlins_inferno.item.EldrenArmorItem(ModArmorMaterials.ELDREN, ArmorItem.Type.BOOTS, props.durability(ArmorItem.Type.BOOTS.getDurability(190))));

    // The Dark Coven, stages I to VII: see item.DarkCovenItem. The LEGENDARY sword of Circle 2, Infernal route (craftable; later stages by smithing),
    // separate from the ordinary Ebony Sword; the stages are raised at a smithing table.
    public static final DeferredItem<DarkCovenItem> DARK_COVEN_I = registerDarkCoven("dark_coven", 0);
    public static final DeferredItem<DarkCovenItem> DARK_COVEN_II = registerDarkCoven("dark_coven_2", 1);
    public static final DeferredItem<DarkCovenItem> DARK_COVEN_III = registerDarkCoven("dark_coven_3", 2);
    public static final DeferredItem<DarkCovenItem> DARK_COVEN_IV = registerDarkCoven("dark_coven_4", 3);
    public static final DeferredItem<DarkCovenItem> DARK_COVEN_V = registerDarkCoven("dark_coven_5", 4);
    public static final DeferredItem<DarkCovenItem> DARK_COVEN_VI = registerDarkCoven("dark_coven_6", 5);
    public static final DeferredItem<DarkCovenItem> DARK_COVEN_VII = registerDarkCoven("dark_coven_7", 6);

    /** Stage I hits for 36 and every stage adds 2, to 48 at stage VII: 1 (hand) + 28 + 2 per stage + the LEGENDARY tier's 7. */
    private static DeferredItem<DarkCovenItem> registerDarkCoven(String name, int stage) {
        return ITEMS.registerItem(name, props -> new DarkCovenItem(stage, props.rarity(Rarity.EPIC).fireResistant()
                .attributes(SwordItem.createAttributes(ModTiers.LEGENDARY, 28 + 2 * stage, -2.4F))));
    }

    // --- Circle 3, Angelical route: Zaeldris, the lance of light and the strongest weapon in the mod (see item.ZaeldrisItem).
    // Hits for 120: 1 (hand) + 87 + the MYTHIC tier's 32. A lance's slower swing than the swords. ---
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.ZaeldrisItem> ZAELDRIS = ITEMS.registerItem("zaeldris",
            props -> new dev.zsskayr.merlins_inferno.item.ZaeldrisItem(ModTiers.MYTHIC, props.rarity(Rarity.EPIC).fireResistant()
                    .attributes(SwordItem.createAttributes(ModTiers.MYTHIC, 87, -2.8F))));

    // --- Circle 1, Infernal route: Gehenna, the demon's warhammer (see item.GehennaItem and its Unique in
    // event.GehennaHandler). Hits for 20 in Circle 1: 1 (hand) - 13 + the MYTHIC tier's 32 - above every C1 legendary
    // (Debt Collector 15) and slow like a hammer. Its one upgrade comes in Circle 2. ---
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.GehennaItem> GEHENNA = ITEMS.registerItem("gehenna",
            props -> new dev.zsskayr.merlins_inferno.item.GehennaItem(ModTiers.MYTHIC, props.rarity(Rarity.EPIC).fireResistant()
                    .attributes(SwordItem.createAttributes(ModTiers.MYTHIC, -13, -3.1F))));

    /** Gehenna's one upgrade, in Circle 2 (item.GehennaItem starts the ritual): 55 = 1 + 22 + the MYTHIC tier's 32, still a slow hammer. Same Unique. */
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.GehennaItem> GEHENNA_SINNED = ITEMS.registerItem("gehenna_sinned",
            props -> new dev.zsskayr.merlins_inferno.item.GehennaItem(ModTiers.MYTHIC, props.rarity(Rarity.EPIC).fireResistant()
                    .attributes(SwordItem.createAttributes(ModTiers.MYTHIC, 22, -3.1F))));

    // --- Circle 2, Mundane route: Excalibur, the fae-forged sword of the dragon's mouth. Creative-only until the mundane
    // route's dimension exists. Hits for 64 in Circle 2: 1 (hand) + 31 + the MYTHIC tier's 32 - above the Dark Coven VII
    // (48; ~82 with its Strength and a Mark of Cain, vs ~83 for this with the same Mark). In Circle 3 it becomes
    // EXCALIBUR_TRUE (see item.ExcaliburItem): 96 = 1 + 63 + 32, under Zaeldris' 120. Its own ability comes later. ---
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.ExcaliburItem> EXCALIBUR = ITEMS.registerItem("excalibur",
            props -> new dev.zsskayr.merlins_inferno.item.ExcaliburItem(ModTiers.MYTHIC, props.rarity(Rarity.EPIC).fireResistant()
                    .attributes(SwordItem.createAttributes(ModTiers.MYTHIC, 31, -2.4F))));
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.ExcaliburItem> EXCALIBUR_TRUE = ITEMS.registerItem("excalibur_true",
            props -> new dev.zsskayr.merlins_inferno.item.ExcaliburItem(ModTiers.MYTHIC, props.rarity(Rarity.EPIC).fireResistant()
                    .attributes(SwordItem.createAttributes(ModTiers.MYTHIC, 63, -2.4F))));
    /** Display only: the sword floating in the awakening ritual, turning from worn to true (entity.ExcaliburAwakening). */
    public static final DeferredItem<Item> EXCALIBUR_AWAKENING = ITEMS.registerSimpleItem("excalibur_awakening",
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    /** Display only: Gehenna floating in its awakening ritual (entity.ExcaliburAwakening). */
    public static final DeferredItem<Item> GEHENNA_AWAKENING = ITEMS.registerSimpleItem("gehenna_awakening",
            new Item.Properties().stacksTo(1).rarity(Rarity.EPIC));
    /** The outline holding Excalibur's slot while it is out of the inventory for its awakening (item.ExcaliburSlotItem). */
    public static final DeferredItem<dev.zsskayr.merlins_inferno.item.ExcaliburSlotItem> EXCALIBUR_SLOT = ITEMS.registerItem("excalibur_slot",
            props -> new dev.zsskayr.merlins_inferno.item.ExcaliburSlotItem(props.stacksTo(1).rarity(Rarity.EPIC)));

    public static final DeferredItem<DeferredSpawnEggItem> CAIN_SPAWN_EGG = ITEMS.registerItem("cain_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.CAIN, 0x282732, 0xAE4955, props));
    public static final DeferredItem<DeferredSpawnEggItem> FLESH_GOLEM_SPAWN_EGG = ITEMS.registerItem("flesh_golem_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.FLESH_GOLEM, 0x6B2A2A, 0xC9A66B, props));
    public static final DeferredItem<DeferredSpawnEggItem> GEVRIEL_SPAWN_EGG = ITEMS.registerItem("gevriel_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.GEVRIEL, 0xF2EEDC, 0xE0B84A, props));
    public static final DeferredItem<DeferredSpawnEggItem> MIKHAEL_SPAWN_EGG = ITEMS.registerItem("mikhael_spawn_egg",
            props -> new DeferredSpawnEggItem(ModEntityTypes.MIKHAEL, 0xDCE3F0, 0x5A6F9E, props));

    // --- Circle 2 Celestial route: what Gevri'el and Mîkha'el always drop (handoff RC-C2). Placeholder art. ---
    /** Gevri'el's drop; meant to raise him again at an altar (the altar is future content). Not needed for Circle III. */
    public static final DeferredItem<Item> HALO_OF_THE_MESSENGER = ITEMS.registerSimpleItem("halo_of_the_messenger",
            new Item.Properties().stacksTo(1).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC));
    /** Mîkha'el's drop; meant to raise him again at an altar (the altar is future content). Not needed for Circle III. */
    public static final DeferredItem<Item> HALO_OF_THE_UNANSWERED = ITEMS.registerSimpleItem("halo_of_the_unanswered",
            new Item.Properties().stacksTo(1).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC));
    /** The Celestial route's item for the Pandora Box's Circle II -> III gate (as The Weight of Truth is the Infernal one's). */
    public static final DeferredItem<Item> BROKEN_TRUMPET = ITEMS.registerSimpleItem("broken_trumpet",
            new Item.Properties().stacksTo(1).fireResistant().rarity(net.minecraft.world.item.Rarity.EPIC));
    /** Only crafts the celestial gates' key, which opens El'ysium. Name and id are placeholders (TBD in the handoff). */
    public static final DeferredItem<Item> CELESTIAL_KEY_FRAGMENT = ITEMS.registerSimpleItem("celestial_key_fragment",
            new Item.Properties().fireResistant().rarity(net.minecraft.world.item.Rarity.RARE));

    // --- Edenweed: Raw edenweed (found on the bush; eating it raw is weak) -> Drying Rack -> Dried Edenweed -> boiled
    // into a Minor Sight Potion, giving the Druidic Trance. ---
    public static final DeferredItem<Item> RAW_EDENWEED = ITEMS.registerSimpleItem("raw_edenweed",
            new Item.Properties().food(new FoodProperties.Builder().nutrition(1).saturationModifier(0.1F).alwaysEdible()
                    .effect(() -> new MobEffectInstance(ModEffects.DRUIDIC_TRANCE, 400, 0), 1.0F)
                    .effect(() -> new MobEffectInstance(MobEffects.CONFUSION, 160, 0), 1.0F)
                    .build()));
    public static final DeferredItem<Item> DRIED_EDENWEED = ITEMS.registerSimpleItem("dried_edenweed", new Item.Properties());
    public static final DeferredItem<MinorSightPotionItem> MINOR_SIGHT_POTION = ITEMS.registerItem("minor_sight_potion",
            props -> new MinorSightPotionItem(props.stacksTo(16)));
    public static final DeferredItem<BlockItem> BENCH = ITEMS.registerSimpleBlockItem(ModBlocks.BENCH);

    public static final DeferredItem<BlockItem> DRYING_RACK_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.DRYING_RACK);
    public static final DeferredItem<BlockItem> ARTIFICERS_TABLE_ITEM = ITEMS.registerSimpleBlockItem(ModBlocks.ARTIFICERS_TABLE);

    /** Points at the nearest boss/miniboss instead of world spawn - see ChampionSeekerItem and ModTags.EntityTypes.BOSS_COMPASS_TARGETS. */
    public static final DeferredItem<ChampionSeekerItem> CHAMPION_SEEKER = ITEMS.registerItem("champion_seeker",
            props -> new ChampionSeekerItem(props.stacksTo(1).rarity(Rarity.UNCOMMON)));

    // --- Debug-only tooling. No recipe, never added to the creative tab (see
    // ModCreativeModeTabs) - /give merlins_inferno:debug_cursed-nullifier is the only way to get
    // one. Not meant to represent a "real" item tier: Tiers.WOOD has a +0 attack damage bonus, so
    // a base damage of 999 lands the ATTACK_DAMAGE attribute at exactly 999, which combined with
    // every entity's own base 1.0 unarmed damage shows as 1000 in-game. Unbreakable so it never
    // needs repairing mid-test. ---
    public static final DeferredItem<SwordItem> DEBUG_CURSED_NULLIFIER = ITEMS.registerItem("debug_cursed-nullifier",
            props -> new SwordItem(Tiers.WOOD, props
                    .attributes(SwordItem.createAttributes(Tiers.WOOD, 999, -2.4F))
                    .component(DataComponents.UNBREAKABLE, new Unbreakable(true))));

    private ModItems() {
    }

    public static void register(IEventBus modEventBus) {
        // The Star Seeker was the Skyfall Compass up to v0.0.16-alpha: keep the ones already in players' worlds.
        ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "skyfall_compass"), STAR_SEEKER.getId());
        // The Sylvan gear was named Rowanwood up to v0.0.26-alpha (the tree itself keeps that name).
        ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "rowanwood_bar"), SYLVAN_INGOT.getId());
        for (String part : new String[]{"scrap", "sword", "axe", "shovel", "pickaxe", "hoe", "bow", "helmet", "chestplate", "leggings", "boots"}) {
            ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "rowanwood_" + part),
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "sylvan_" + part));
        }
        // The Eldren material was named Paragonium until then: keep the ones already in players' worlds.
        for (String id : new String[]{"ore", "block", "ingot"}) {
            ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "paragonium_" + id),
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "eldren_" + id));
        }
        ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "raw_paragonium"), RAW_ELDREN.getId());
        ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "raw_paragonium_block"), RAW_ELDREN_BLOCK_ITEM.getId());
        // Eldren was named Paragon until v0.0.26-alpha. These go away when the Circle 3 Paragon takes the old ids.
        for (String id : new String[]{"paragon_ore", "deepslate_paragon_ore", "raw_paragon", "raw_paragon_block", "paragon_block",
                "paragon_scrap", "paragon_nugget", "paragon_ingot", "paragon_sword", "paragon_axe", "paragon_shovel", "paragon_pickaxe",
                "paragon_hoe", "paragon_bow", "paragon_helmet", "paragon_chestplate", "paragon_leggings", "paragon_boots"}) {
            ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, id),
                    net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, id.replace("paragon", "eldren")));
        }
        // The Church Tombstone gave way to the Gloommire tombs.
        ITEMS.addAlias(net.minecraft.resources.ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "church_tombstone"), SMALL_TOMB_ITEM.getId());
        WitchlightCollection.bootstrap();
        dev.zsskayr.merlins_inferno.nest.NestContent.bootstrap();
        ITEMS.register(modEventBus);
    }
}
