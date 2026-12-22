package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import dev.zsskayr.merlins_inferno.Merlins_inferno;
import dev.zsskayr.merlins_inferno.client.covenant.CovenantScreen;
import dev.zsskayr.merlins_inferno.client.paper.PaperArt;
import dev.zsskayr.merlins_inferno.event.RouteHome.Route;
import net.minecraft.resources.ResourceLocation;

/** The roads' emblems, as the Covenant draws them, each in its own ink. */
public final class Seals {
    private Seals() {}

    public static ResourceLocation emblem(String route) {
        return ResourceLocation.fromNamespaceAndPath(Merlins_inferno.MODID, "textures/gui/covenant/emblem_" + route + ".png");
    }

    public static int ink(String route) {
        for (Route r : Route.values()) if (r.id.equals(route)) return CovenantScreen.ink(r);
        return PaperArt.MUTED;
    }

    public static void emblem(PaperArt a, String route, int cx, int cy, int size) {
        emblem(a, route, cx, cy, size, ink(route));
    }

    /** The road emblems are 17x17 colour art: drawn as they are in their own ink, darkened by any other tint. */
    public static void emblem(PaperArt a, String route, int cx, int cy, int size, int color) {
        if (route.equals("none")) {
            a.icon(emblem(route), cx, cy, size, color);
            return;
        }
        a.icon(emblem(route), cx, cy, size, color == ink(route) ? 0xffffffff : color, 17);
    }
}
