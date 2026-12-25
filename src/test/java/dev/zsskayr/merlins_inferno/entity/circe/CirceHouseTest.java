package dev.zsskayr.merlins_inferno.entity.circe;

import static org.junit.jupiter.api.Assertions.*;

import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import net.minecraft.SharedConstants;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtAccounter;
import net.minecraft.nbt.NbtIo;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Mirror;
import net.minecraft.world.level.block.Rotation;
import net.minecraft.world.level.levelgen.structure.templatesystem.StructureTemplate;
import net.minecraft.world.phys.Vec3;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class CirceHouseTest {
    private static CompoundTag template;

    @BeforeAll static void boot() throws Exception {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
        template = NbtIo.readCompressed(Path.of("src/main/resources/data/merlins_inferno/structure/circe_house.nbt"), NbtAccounter.unlimitedHeap());
    }

    /** The mod's ashwood is made of the same block classes as spruce. A misspelt state would silently become another. */
    @Test void everyBlockStateExists() {
        List<String> wrong = new ArrayList<>();
        for (Tag one : template.getList("palette", Tag.TAG_COMPOUND)) {
            CompoundTag state = (CompoundTag) one;
            String name = state.getString("Name").replace("merlins_inferno:stripped_ashwood", "minecraft:stripped_spruce").replace("merlins_inferno:ashwood", "minecraft:spruce");
            Block block = BuiltInRegistries.BLOCK.getOptional(ResourceLocation.parse(name)).orElse(null);
            if (block == null) { wrong.add(name); continue; }
            CompoundTag properties = state.getCompound("Properties");
            for (String key : properties.getAllKeys()) {
                var property = block.getStateDefinition().getProperty(key);
                if (property == null || property.getValue(properties.getString(key)).isEmpty()) wrong.add(name + " " + key + "=" + properties.getString(key));
            }
        }
        assertEquals(List.of(), wrong);
    }

    /** Where the template's blocks land and where the people are put must agree, whichever way the house is turned. */
    @Test void cellsFollowTheTemplate() {
        BlockPos corner = new BlockPos(100, 70, -40), pivot = new BlockPos(27, 0, 27);
        for (Rotation rotation : Rotation.values()) {
            CirceHouse house = new CirceHouse(corner.offset(pivot), rotation);
            for (int[] c : new int[][] {{-1, 0, 8}, {1, 2, 4}, {15, 1, 9}, {-9, 8, -1}}) {
                BlockPos pasted = StructureTemplate.transform(new BlockPos(c[0] + 28, c[1], c[2] + 19), Mirror.NONE, rotation, pivot).offset(corner);
                assertEquals(pasted, house.cell(c[0], c[1], c[2]), rotation.name());
                assertTrue(house.point(c[0] + .5, c[1], c[2] + .5).distanceTo(Vec3.atBottomCenterOf(pasted)) < 1e-6, rotation.name());
            }
            assertEquals(house, CirceHouse.load(house.save()));
        }
    }

    @Test void theChestsAreWhereTheirContentsGo() {
        Map<BlockPos, String> blocks = new HashMap<>();
        for (Tag one : template.getList("blocks", Tag.TAG_COMPOUND)) {
            CompoundTag block = (CompoundTag) one;
            var at = block.getList("pos", Tag.TAG_INT);
            blocks.put(new BlockPos(at.getInt(0) - 28, at.getInt(1), at.getInt(2) - 19), template.getList("palette", Tag.TAG_COMPOUND).getCompound(block.getInt("state")).getString("Name"));
        }
        for (BlockPos chest : List.of(new BlockPos(1, 2, 4), new BlockPos(2, 8, -3), new BlockPos(-9, 8, -1))) assertEquals("minecraft:chest", blocks.get(chest));
        assertTrue(Files.exists(Path.of("src/main/resources/data/merlins_inferno/loot_table/chests/circe_house.json")));
    }

    @Test void sheIsBackAtTheThirdDawn() {
        long day = 24000, fell = 10, at = 10 * day + 15000; // killed on the evening of day 10
        assertFalse(CirceReturns.due(fell, at, 13 * day - 1, 13 * day - 1));
        assertTrue(CirceReturns.due(fell, at, 13 * day, 13 * day));
        assertTrue(CirceReturns.due(fell, at, 13 * day, at + 5000), "slept through the nights");
        assertFalse(CirceReturns.due(fell, at, 0, at + 2 * day), "the clock was set back");
        assertTrue(CirceReturns.due(fell, at, 0, at + 3 * day), "the sun stands still");
    }

    @Test void theFallenAreKeptWithTheWorld() {
        CompoundTag fall = new CirceHouse(new BlockPos(-300, 71, 4000), Rotation.CLOCKWISE_90).save();
        fall.putLong("Day", 7);
        fall.putLong("Age", 170000);
        var list = new net.minecraft.nbt.ListTag();
        list.add(fall);
        CompoundTag tag = new CompoundTag();
        tag.put("Fallen", list);
        assertEquals(tag, CirceReturns.load(tag, null).save(new CompoundTag(), null));
    }
}
