package dev.zsskayr.merlins_inferno.entity.creature;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import net.minecraft.SharedConstants;
import net.minecraft.core.RegistryAccess;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.Bootstrap;
import net.neoforged.fml.loading.LoadingModList;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

class MountNewsTest {
    @BeforeAll static void boot() {
        LoadingModList.of(List.of(), List.of(), List.of(), List.of(), Map.of());
        SharedConstants.tryDetectVersion();
        Bootstrap.bootStrap();
    }
    @Test void theNewestAreKeptAndComeBackAsTheyWere() {
        UUID one = new UUID(0, 1);
        var news = new MountNews();
        for (int i = 0; i < MountNews.MOST + 5; i++) news.adds(one, i, Component.translatable("message.merlins_inferno.ties.friends", "Hades", "" + i));
        var read = MountNews.load(news.save(new CompoundTag(), RegistryAccess.EMPTY), RegistryAccess.EMPTY).of(one);
        assertEquals(MountNews.MOST, read.size());
        assertEquals(MountNews.MOST + 4, read.getFirst().day());
        assertEquals(news.of(one), read);
        assertTrue(news.of(new UUID(0, 2)).isEmpty());
    }
}
