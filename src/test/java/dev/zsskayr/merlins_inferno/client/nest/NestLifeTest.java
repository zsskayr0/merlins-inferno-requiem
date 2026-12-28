package dev.zsskayr.merlins_inferno.client.nest;

import static org.junit.jupiter.api.Assertions.*;

import dev.zsskayr.merlins_inferno.entity.wyvern.WyvernSpecies;
import dev.zsskayr.merlins_inferno.nest.NestSize;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import net.minecraft.SharedConstants;
import net.minecraft.server.Bootstrap;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class NestLifeTest {
    @BeforeAll static void begins() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of()); // the loader with no mods: nothing of the game is run
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
    private static NestLife life(WyvernSpecies kind, NestSize size, double clock) {
        NestLife life = new NestLife(kind, size.across / 2.0);
        life.begin(clock, new double[]{1, 0, 0}, new double[]{0, 1, 0});
        return life;
    }
    private static void sound(NestLife life, double far, String when) {
        for (Air air : List.of(life.solid, life.light)) for (int i = 0; i < air.length; i++) {
            assertTrue(Float.isFinite(air.all[i]), when);
            if (i % Air.SIZE < 3) assertTrue(Math.abs(air.all[i]) < far, when + ": " + air.all[i]);
        }
        for (NestLife.Moving m : life.moving) assertTrue(Double.isFinite(m.x() + m.y() + m.z()) && m.wide() > 0 && m.wide() < 1.7, when + ": " + m);
    }
    private static NestLife.Place place(int x, int y, int z, boolean flower) { return new NestLife.Place(x, y, z, 63, flower ? Blocks.ALLIUM.defaultBlockState() : null); }

    @Test void everyBlockComesToItsPlaceWithoutAJump() {
        for (WyvernSpecies kind : WyvernSpecies.values()) for (boolean flower : new boolean[]{false, true}) for (int i = 0; i < 12; i++) {
            NestLife.Place at = place(i - 5, i % 4 - 1, 6 - i, flower);
            BlockState state = (flower ? Blocks.ALLIUM : Blocks.PACKED_ICE).defaultBlockState();
            NestLife.Moving last = null;
            for (double u = 0; u <= 1; u += 1 / 60.0) {
                NestLife life = life(kind, NestSize.MEDIUM, 40 + u * 1.5);
                life.comes(at, state, u, i);
                sound(life, 40, kind + " at " + u);
                assertTrue(life.moving.size() <= 1);
                if (!life.moving.isEmpty()) last = life.moving.getFirst();
            }
            NestLife life = life(kind, NestSize.MEDIUM, 42);
            life.comes(at, state, 1, i);
            last = life.moving.getFirst();
            assertEquals(at.x() + .5, last.x(), .01, kind.toString());
            assertEquals(at.y() + .5, last.y(), .01, kind.toString());
            assertEquals(at.z() + .5, last.z(), .01, kind.toString());
            assertEquals(1, last.wide(), .01, kind.toString());
            assertEquals(0, last.turn(), 1e-6);
            assertEquals(0, life.solid.faces(), kind + " leaves something lying about");
        }
    }
    @Test void aQuietNestHasLittleAboutIt() {
        for (WyvernSpecies kind : WyvernSpecies.values()) for (NestSize size : NestSize.values()) for (double t = 0; t < 60; t += 1.7) {
            NestLife life = life(kind, size, t);
            life.air(.38, 1, -1, true, 0);
            sound(life, 60, kind + " at rest");
            assertTrue(life.solid.faces() + life.light.faces() <= 70, kind + " " + (life.solid.faces() + life.light.faces()));
            life = life(kind, size, t);
            life.air(0, 0, -1, false, 0);
            assertEquals(0, life.solid.faces() + life.light.faces());
        }
    }
    @Test void theLastMomentIsOverWhenItIsOver() {
        for (WyvernSpecies kind : WyvernSpecies.values()) {
            List<NestLife.Place> places = new ArrayList<>();
            for (int x = -6; x <= 6; x++) for (int z = -6; z <= 6; z++) places.add(place(x, 0, z, (x + z) % 3 == 0));
            int most = 0;
            for (double f = 0; f < 5; f += .05) {
                NestLife life = life(kind, NestSize.MEDIUM, 100 + f);
                life.ends(f, places);
                life.air(1, 1, f, true, .5);
                sound(life, 90, kind + " ends at " + f);
                most = Math.max(most, life.solid.faces() + life.light.faces());
            }
            assertTrue(most > 60, kind + " " + most);
            NestLife life = life(kind, NestSize.MEDIUM, 105);
            life.ends(5, places);
            assertTrue(life.solid.faces() + life.light.faces() <= 6, kind + " " + life.solid.faces() + " " + life.light.faces());
        }
    }
    @Test void whatIsHandedOverEndsInTheNest() {
        for (List<ItemStack> of : List.of(List.of(new ItemStack(Items.OAK_LOG, 64)), List.of(new ItemStack(Items.STICK)), List.of(new ItemStack(Items.OAK_LOG), new ItemStack(Items.STONE)))) {
            int most = 0;
            for (double t = 0; t < 2.4; t += .05) {
                NestLife life = life(WyvernSpecies.VERDANT, NestSize.SMALL, t);
                life.given(of, new double[]{4, 1.5, 3}, t);
                sound(life, 20, "handed over");
                most = Math.max(most, life.moving.size());
            }
            assertTrue(most >= 1 && most <= 7, "" + most);
            NestLife life = life(WyvernSpecies.VERDANT, NestSize.SMALL, 2.4);
            life.given(of, new double[]{4, 1.5, 3}, 2.4);
            assertEquals(0, life.moving.size());
        }
    }
}
