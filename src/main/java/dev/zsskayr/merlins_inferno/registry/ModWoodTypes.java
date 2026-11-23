package dev.zsskayr.merlins_inferno.registry;

import net.minecraft.world.level.block.state.properties.BlockSetType;
import net.minecraft.world.level.block.state.properties.WoodType;

import dev.zsskayr.merlins_inferno.Merlins_inferno;

/**
 * The {@link BlockSetType}/{@link WoodType} pair behind Ashwood's doors, trapdoors, buttons,
 * pressure plates, fence gates and signs. Both live in vanilla's own (non-deferred) registries,
 * so they're registered eagerly in a static initializer - it has to have run before any of those
 * blocks is constructed, which {@link ModBlocks}' field initializers guarantee by referencing
 * these fields.
 * <p>
 * The name carries the mod's namespace on purpose: {@code Sheets} builds the sign textures'
 * location from it ({@code textures/entity/signs/ashwood.png} and
 * {@code textures/entity/signs/hanging/ashwood.png} under this mod's own assets) - a bare
 * "ashwood" would look under {@code minecraft} instead.
 */
public final class ModWoodTypes {
    public static final BlockSetType ASHWOOD_SET = BlockSetType.register(new BlockSetType(Merlins_inferno.MODID + ":ashwood"));
    public static final WoodType ASHWOOD = WoodType.register(new WoodType(Merlins_inferno.MODID + ":ashwood", ASHWOOD_SET));

    public static final BlockSetType BRIARWOOD_SET = BlockSetType.register(new BlockSetType(Merlins_inferno.MODID + ":briarwood"));
    public static final WoodType BRIARWOOD = WoodType.register(new WoodType(Merlins_inferno.MODID + ":briarwood", BRIARWOOD_SET));
    public static final BlockSetType HAUNTED_SET = BlockSetType.register(new BlockSetType(Merlins_inferno.MODID + ":haunted"));
    public static final WoodType HAUNTED = WoodType.register(new WoodType(Merlins_inferno.MODID + ":haunted", HAUNTED_SET));

    /** Black iron that opens by hand, with the clang of an iron door. */
    public static final BlockSetType GOTHIC_IRON_SET = BlockSetType.register(new BlockSetType(Merlins_inferno.MODID + ":gothic_iron", true, true, true,
            BlockSetType.PressurePlateSensitivity.EVERYTHING, net.minecraft.world.level.block.SoundType.METAL,
            net.minecraft.sounds.SoundEvents.IRON_DOOR_CLOSE, net.minecraft.sounds.SoundEvents.IRON_DOOR_OPEN,
            net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_CLOSE, net.minecraft.sounds.SoundEvents.IRON_TRAPDOOR_OPEN,
            net.minecraft.sounds.SoundEvents.METAL_PRESSURE_PLATE_CLICK_OFF, net.minecraft.sounds.SoundEvents.METAL_PRESSURE_PLATE_CLICK_ON,
            net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_OFF, net.minecraft.sounds.SoundEvents.STONE_BUTTON_CLICK_ON));

    private ModWoodTypes() {
    }
}
