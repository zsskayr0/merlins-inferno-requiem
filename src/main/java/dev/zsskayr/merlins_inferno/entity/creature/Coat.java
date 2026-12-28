package dev.zsskayr.merlins_inferno.entity.creature;

import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/** The colours of one mount, whichever its kind: two genes for each part of it, of which one shows. */
public interface Coat {
    /** One colour that is in its genes and not to be seen: of which part, and what it is called, both as keys of the language; {@code rgb} is -1 for what is a pattern and no colour. */
    record Hidden(String part, String colour, int rgb) {
        public static final StreamCodec<ByteBuf, Hidden> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, Hidden::part, ByteBufCodecs.STRING_UTF8, Hidden::colour, ByteBufCodecs.INT, Hidden::rgb, Hidden::new);
    }
    Melanin melanin();
    default Pigment pigment() { return melanin().shown(); }
    /** What it may hand on that nobody sees: what lies under another colour, and all its colours in one that is white or black. By part, the dominant first. */
    List<Hidden> hides();

    /** For {@link #hides}: a part with its two genes. */
    static void hide(List<Hidden> all, Pigment pigment, Hidden shown, Hidden carried) {
        if (pigment != Pigment.OWN) all.add(shown);
        if (!carried.equals(shown)) all.add(carried);
    }
}
