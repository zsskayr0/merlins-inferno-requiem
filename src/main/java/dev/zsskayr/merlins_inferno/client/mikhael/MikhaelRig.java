package dev.zsskayr.merlins_inferno.client.mikhael;

import java.io.IOException;
import java.io.Reader;

import javax.annotation.Nullable;

import com.mojang.logging.LogUtils;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.packs.resources.ResourceManager;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.combat.clip.ClipSet;
import dev.zsskayr.merlins_inferno.client.combat.clip.Skeleton;
import dev.zsskayr.merlins_inferno.entity.celestial.mikhael.MikhaelClips;

/**
 * Mikha'el's bones and clips as the fight reads them: the same two files GeckoLib draws from, read a second time into
 * {@link Skeleton} and {@link ClipSet} so a clip can be sampled at the exact tick of the server's move.
 */
public final class MikhaelRig {
    public static final ResourceLocation MODEL = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "geo/mikhael.geo.json");
    public static final ResourceLocation TEXTURE = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/entity/mikhael/mikhael.png");
    public static final ResourceLocation ANIMATION = ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "animations/mikhael.animation.json");

    private static final org.slf4j.Logger LOGGER = LogUtils.getLogger();
    private static volatile MikhaelRig current;

    public final Skeleton skeleton;
    public final ClipSet clips;
    public final int neck, head, halo, strikeRight, strikeLeft, soleRight, soleLeft;
    public final int[] wingTips;

    private MikhaelRig(Skeleton skeleton, ClipSet clips) {
        this.skeleton = skeleton;
        this.clips = clips;
        this.neck = skeleton.index("neck");
        this.head = skeleton.index("head");
        this.halo = skeleton.index("gracious_halo");
        this.strikeRight = skeleton.index("strike_R");
        this.strikeLeft = skeleton.index("strike_L");
        this.soleRight = skeleton.index("sole_R");
        this.soleLeft = skeleton.index("sole_L");
        this.wingTips = new int[] {skeleton.index("wing_tip_upper_R"), skeleton.index("wing_tip_upper_L"),
                skeleton.index("wing_tip_lower_R"), skeleton.index("wing_tip_lower_L")};
    }

    /** Reads the rig again; the renderer does so whenever the game's resources are (re)loaded. */
    static void load(ResourceManager resources) {
        try (Reader geometry = resources.openAsReader(MODEL); Reader animation = resources.openAsReader(ANIMATION)) {
            Skeleton skeleton = Skeleton.read(geometry);
            current = new MikhaelRig(skeleton, ClipSet.read(animation, MikhaelClips.PREFIX, skeleton));
        } catch (IOException | RuntimeException e) {
            current = null;
            LOGGER.error("Mikha'el's clips could not be read; he will stand in his rest pose", e);
        }
    }

    @Nullable
    static MikhaelRig get() {
        return current;
    }
}
