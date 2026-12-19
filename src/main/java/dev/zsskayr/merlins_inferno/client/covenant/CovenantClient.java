package dev.zsskayr.merlins_inferno.client.covenant;

import net.minecraft.client.Minecraft;

import dev.zsskayr.merlins_inferno.covenant.CovenantRules;
import dev.zsskayr.merlins_inferno.event.RouteHome.Route;
import dev.zsskayr.merlins_inferno.network.CovenantScreenPayload;
import dev.zsskayr.merlins_inferno.network.CovenantSwornPayload;

/** Client side of the Covenant Stones: opens the oath's sheet and sets its seal. Shows what the server decided, nothing more. */
public final class CovenantClient {
    private CovenantClient() {
    }

    public static void open(CovenantScreenPayload payload) {
        Route[] routes = Route.values();
        CovenantRules.Verdict[] verdicts = CovenantRules.Verdict.values();
        if (payload.route() < 0 || payload.route() >= routes.length || payload.verdict() < 0 || payload.verdict() >= verdicts.length) return;
        Minecraft.getInstance().setScreen(new CovenantScreen(payload.pos(), routes[payload.route()], payload.circle(), verdicts[payload.verdict()], payload.tier()));
    }

    public static void sworn(CovenantSwornPayload payload) {
        Route[] routes = Route.values();
        if (payload.route() < 0 || payload.route() >= routes.length) return;
        Route route = routes[payload.route()];
        if (Minecraft.getInstance().screen instanceof CovenantScreen screen && screen.route() == route) screen.seal(payload.tier());
        else CovenantTitle.show(route, payload.tier(), payload.deepened());
    }
}
