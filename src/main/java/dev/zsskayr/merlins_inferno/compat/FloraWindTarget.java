package dev.zsskayr.merlins_inferno.compat;

import java.io.IOException;
import java.io.InputStream;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

import org.objectweb.asm.ClassReader;
import org.objectweb.asm.tree.AbstractInsnNode;
import org.objectweb.asm.tree.ClassNode;
import org.objectweb.asm.tree.MethodInsnNode;
import org.objectweb.asm.tree.MethodNode;

/** Whether the installed Iris writes its terrain corners the way the flora's wind expects. If not, its mixin stays out and the flora stands still. */
public final class FloraWindTarget {
    private static final String COLOUR = "net/caffeinemc/mods/sodium/api/util/";

    private FloraWindTarget() {}

    public static boolean fits(String target) {
        try (InputStream in = FloraWindTarget.class.getClassLoader().getResourceAsStream(target.replace('.', '/') + ".class")) {
            return in != null && fits(in.readAllBytes());
        } catch (IOException e) {
            return false;
        }
    }

    public static boolean fits(byte[] bytes) {
        ClassNode node = new ClassNode();
        new ClassReader(bytes).accept(node, ClassReader.SKIP_DEBUG | ClassReader.SKIP_FRAMES);
        Set<String> ints = new HashSet<>();
        node.fields.forEach(field -> {
            if (field.desc.equals("I")) ints.add(field.name);
        });
        if (!ints.containsAll(List.of("blockIdOffset", "midUvOffset", "stride"))) return false;
        List<MethodNode> writes = node.methods.stream().filter(m -> m.name.equals("write")).toList();
        if (writes.size() != 1 || !writes.getFirst().desc.endsWith(")J")) return false;
        int tinted = 0, plain = 0;
        for (AbstractInsnNode at : writes.getFirst().instructions) {
            if (!(at instanceof MethodInsnNode call) || !call.desc.equals("(IF)I")) continue;
            if (call.owner.equals(COLOUR + "ColorABGR") && call.name.equals("withAlpha")) plain++;
            if (call.owner.equals(COLOUR + "ColorARGB") && call.name.equals("mulRGB")) tinted++;
        }
        return tinted == 1 && plain == 1;
    }
}
