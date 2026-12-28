package dev.zsskayr.merlins_inferno.hyde;

import static org.junit.jupiter.api.Assertions.*;

import com.mojang.serialization.JsonOps;
import dev.zsskayr.merlins_inferno.entity.hyde.FurColours;
import dev.zsskayr.merlins_inferno.entity.hyde.HydeCoat;
import dev.zsskayr.merlins_inferno.entity.hyde.HydePhenotype;
import dev.zsskayr.merlins_inferno.entity.krandal.ScuteColours;
import dev.zsskayr.merlins_inferno.entity.wyvern.ScaleColours;
import dev.zsskayr.merlins_inferno.upgrade.ArmorUpgrade;
import dev.zsskayr.merlins_inferno.upgrade.UpgradeMaterial;
import java.util.Arrays;
import java.util.List;
import org.junit.jupiter.api.Test;

class FurColoursTest {
    @Test void aTuftIsOfItsCoat() {
        assertNull(FurColours.of(HydeCoat.of(HydePhenotype.BASALT)), "stacks with tufts from before");
        assertEquals(new FurColours(0x16141C, 0x2B2830, 0x48454C, 0x716C6D, 0x716C6D), FurColours.PLAIN);
        assertEquals(new FurColours(0x150E15, 0x43201D, 0x8C4127, 0xC8743F, 0xD9C09D), FurColours.of(HydeCoat.of(HydePhenotype.RUSSET)));
        assertNotEquals(FurColours.of(HydeCoat.of(HydePhenotype.RUSSET)), FurColours.of(HydeCoat.of(HydePhenotype.RUSSET).with(60)));
    }
    @Test void aPeltTakesWhatMostTuftsHave() {
        FurColours russet = FurColours.of(HydeCoat.of(HydePhenotype.RUSSET)), pale = new FurColours(russet.shadow(), russet.under(), russet.coat(), russet.light(), 0xFFFFFF);
        FurColours moss = FurColours.of(HydeCoat.of(HydePhenotype.MOSS)), pelt = FurColours.pelt(russet);
        assertEquals(russet.light(), pelt.tips());
        assertEquals(pelt, FurColours.pelt(pale), "the belly is not seen on a pelt");
        assertNull(FurColours.pelt(FurColours.PLAIN));
        assertEquals(pelt, FurColours.most(Arrays.asList(moss, russet, pale, null)));
        assertEquals(FurColours.pelt(moss), FurColours.most(Arrays.asList(moss, russet, pale, moss)), "as many of each: the first");
        assertNull(FurColours.most(Arrays.asList(null, moss, null, russet)));
        assertNull(FurColours.most(List.of()));
    }
    @Test void calledByItsCoat() {
        for (HydePhenotype coat : HydePhenotype.values()) for (int shade : new int[]{-100, -35, 0, 20, 100}) {
            FurColours fur = FurColours.of(HydeCoat.of(coat).with(shade)) instanceof FurColours own ? own : FurColours.PLAIN;
            assertEquals(coat.translationKey(), fur.name(), coat + " " + shade);
            if (FurColours.pelt(fur) instanceof FurColours pelt) assertEquals(coat.translationKey(), pelt.name());
        }
        assertEquals(List.of("dye.merlins_inferno.charcoal", "dye.merlins_inferno.ash"), new ScaleColours(0x3B393D, 0x8A8882).names());
        assertEquals(List.of("dye.merlins_inferno.jet"), new ScaleColours(0x232127, 0x232127).names());
        assertEquals(List.of("pigment.merlins_inferno.melanistic"), new ScaleColours(0x212224, 0x343539).names());
        assertEquals(List.of("phenotype.merlins_inferno.krandal.blight"), ScuteColours.PLAIN.names());
        assertEquals(List.of("dye.merlins_inferno.moss", "dye.merlins_inferno.bone"), new ScuteColours(0x58602F, 0xCBBD9D).names());
        assertEquals(List.of(), new ArmorUpgrade(UpgradeMaterial.TEMPEST, List.of()).names());
        assertEquals(List.of("phenotype.merlins_inferno.hyde.basalt"), new ArmorUpgrade(UpgradeMaterial.HYDE, List.of()).names());
    }
    @Test void saved() {
        for (HydePhenotype coat : HydePhenotype.values()) if (FurColours.of(HydeCoat.of(coat)) instanceof FurColours fur)
            assertEquals(fur, FurColours.CODEC.parse(JsonOps.INSTANCE, FurColours.CODEC.encodeStart(JsonOps.INSTANCE, fur).getOrThrow()).getOrThrow());
        for (UpgradeMaterial material : UpgradeMaterial.values()) for (List<Integer> colours : List.of(List.<Integer>of(), material.plain)) {
            ArmorUpgrade upgrade = new ArmorUpgrade(material, colours);
            assertEquals(upgrade, ArmorUpgrade.CODEC.parse(JsonOps.INSTANCE, ArmorUpgrade.CODEC.encodeStart(JsonOps.INSTANCE, upgrade).getOrThrow()).getOrThrow());
            assertEquals(material.plain, upgrade.shown());
        }
        assertEquals(List.of(), new ArmorUpgrade(UpgradeMaterial.HYDE, List.of(1, 2)).colours(), "as many as it has, or none");
    }
}
