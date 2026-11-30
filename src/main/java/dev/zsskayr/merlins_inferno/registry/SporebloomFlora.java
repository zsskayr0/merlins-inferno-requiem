package dev.zsskayr.merlins_inferno.registry;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.block.SporebloomFruitBlock;
import net.minecraft.core.Holder;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.RandomSource;
import net.minecraft.util.StringRepresentable;
import net.minecraft.world.effect.MobEffect;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.food.FoodProperties;
import net.minecraft.world.item.CreativeModeTab;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.grower.TreeGrower;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.neoforged.neoforge.registries.DeferredBlock;
import net.neoforged.neoforge.registries.DeferredItem;

import java.util.Optional;
import java.util.function.Supplier;

/** One productive host, edible fruit and sporeling per species. The brown pair shares a cap. */
public enum SporebloomFlora implements StringRepresentable {
    REDCAP("red", "redcap_bloom", 18, 1, 0.1F, MobEffects.SATURATION, 1),
    AMBER("orange", "ambercap", 17, 3, 0.6F, null, 0),
    SUN("yellow", "sunspore", 15, 1, 0.2F, MobEffects.REGENERATION, 80),
    MOSS("green", "mosscap", 9, 1, 0.2F, MobEffects.REGENERATION, 55),
    ROSE("pink", "rosecap", 8, 1, 0.2F, MobEffects.NIGHT_VISION, 500),
    WHITE("white", "whitecap", 8, 1, 0.2F, MobEffects.JUMP, 200),
    GENTLE("brown", "gentlebrown", 10, 1, 0.2F, MobEffects.REGENERATION, 100),
    FALSE("brown", "falsebrown", 8, 1, 0.2F, MobEffects.POISON, 100),
    VIOLET("purple", "violet_rotcap", 4, 1, 0.1F, MobEffects.POISON, 100),
    BLUE("blue", "blueveil", 3, 1, 0.1F, MobEffects.MOVEMENT_SLOWDOWN, 160);

    private static final SporebloomFlora[] SPECIES = values();
    public static final com.mojang.serialization.Codec<SporebloomFlora> CODEC = StringRepresentable.fromEnum(SporebloomFlora::values);
    public final String color;
    public final String id;
    private final int weight;
    private final Supplier<? extends Block> cap;
    public final DeferredBlock<SaplingBlock> sporeling;
    public final DeferredBlock<SporebloomFruitBlock> fruit;
    public final DeferredItem<Item> food;

    SporebloomFlora(String color, String id, int weight, int nutrition, float saturation,
                    Holder<MobEffect> effect, int duration) {
        this.color = color;
        this.id = id;
        this.weight = weight;
        cap = switch (color) {
            case "red" -> () -> Blocks.RED_MUSHROOM_BLOCK;
            case "brown" -> () -> Blocks.BROWN_MUSHROOM_BLOCK;
            default -> registerCap(color);
        };
        String seed = id + "_sporeling";
        var grower = new TreeGrower(Merlins_inferno.MODID + ":" + seed, Optional.empty(),
                Optional.of(ResourceKey.create(Registries.CONFIGURED_FEATURE, location("evergarden/" + seed))),
                Optional.empty());
        sporeling = ModBlocks.BLOCKS.registerBlock(seed, props -> new SaplingBlock(grower, props),
                BlockBehaviour.Properties.ofFullCopy(Blocks.OAK_SAPLING));
        ModItems.ITEMS.registerSimpleBlockItem(sporeling);
        fruit = ModBlocks.BLOCKS.registerBlock(id + "_cluster", props -> new SporebloomFruitBlock(this, props),
                BlockBehaviour.Properties.ofFullCopy(Blocks.COCOA));
        var meal = new FoodProperties.Builder().nutrition(nutrition).saturationModifier(saturation).alwaysEdible();
        if (effect != null) meal.effect(() -> new MobEffectInstance(effect, duration), 1F);
        if (id.equals("violet_rotcap")) meal.effect(() -> new MobEffectInstance(MobEffects.HUNGER, 160), 1F);
        food = ModItems.ITEMS.registerSimpleItem(id, new Item.Properties().food(meal.build()));
    }

    private static DeferredBlock<HugeMushroomBlock> registerCap(String color) {
        var block = ModBlocks.BLOCKS.registerBlock(color + "_mushroom_block", HugeMushroomBlock::new,
                BlockBehaviour.Properties.ofFullCopy(Blocks.RED_MUSHROOM_BLOCK));
        ModItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    public static final DeferredBlock<Block> FLECK = detail("mushroom_fleck");
    public static final DeferredBlock<Block> PORES = detail("mushroom_pores");

    private static DeferredBlock<Block> detail(String id) {
        var block = ModBlocks.BLOCKS.registerBlock(id, Block::new, BlockBehaviour.Properties.ofFullCopy(Blocks.MUSHROOM_STEM));
        ModItems.ITEMS.registerSimpleBlockItem(block);
        return block;
    }

    public static void register() {
        // Loading the enum declares each entry on the shared deferred registers before bus registration.
    }

    public Block cap() { return cap.get(); }

    @Override
    public String getSerializedName() { return id; }

    public static ResourceLocation location(String path) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, path);
    }

    public static SporebloomFlora pick(RandomSource random) {
        int roll = random.nextInt(100);
        for (var species : SPECIES) {
            roll -= species.weight;
            if (roll < 0) return species;
        }
        throw new IllegalStateException("Sporebloom weights must sum to 100");
    }

    public static void display(CreativeModeTab.Output output) {
        for (var species : SPECIES) {
            if (species.cap instanceof DeferredBlock<?>) output.accept(species.cap());
            output.accept(species.sporeling.get());
            output.accept(species.food.get());
        }
        output.accept(FLECK.get());
        output.accept(PORES.get());
    }
}
