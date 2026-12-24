package dev.zsskayr.merlins_inferno.compat;

import java.util.List;
import java.util.Set;

import net.neoforged.fml.loading.LoadingModList;
import org.objectweb.asm.tree.ClassNode;
import org.spongepowered.asm.mixin.extensibility.IMixinConfigPlugin;
import org.spongepowered.asm.mixin.extensibility.IMixinInfo;

/** Skips the compat mixins whose mod is not installed, so their missing targets do not warn at every launch. */
public final class MixinPlugin implements IMixinConfigPlugin {
    private static boolean present(String modId) {
        LoadingModList mods = LoadingModList.get();
        return mods == null || mods.getModFileById(modId) != null; // unknown this early: let Mixin decide
    }

    @Override
    public boolean shouldApplyMixin(String targetClassName, String mixinClassName) {
        String name = mixinClassName.substring(mixinClassName.lastIndexOf('.') + 1);
        if (name.startsWith("Ae2")) return present("ae2");
        if (name.startsWith("EpicFight")) return present("epicfight");
        if (name.startsWith("Emi")) return present("emi");
        if (name.equals("IrisFloraWindMixin")) return present("iris") && FloraWindTarget.fits(targetClassName);
        if (name.startsWith("Iris")) return present("iris");
        return true;
    }

    @Override public void onLoad(String mixinPackage) {}
    @Override public String getRefMapperConfig() { return null; }
    @Override public void acceptTargets(Set<String> myTargets, Set<String> otherTargets) {}
    @Override public List<String> getMixins() { return null; }
    @Override public void preApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
    @Override public void postApply(String targetClassName, ClassNode targetClass, String mixinClassName, IMixinInfo mixinInfo) {}
}
