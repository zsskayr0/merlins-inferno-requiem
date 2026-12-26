package dev.zsskayr.merlins_inferno.client;

import dev.zsskayr.merlins_inferno.mixin.GameRendererAccessor;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;

/** The world behind a screen that stands in it: it steps back, but stays to be seen all round. */
final class ScreenDusk {
    private ScreenDusk() {}

    static void draw(GuiGraphics g, int width, int height, float share, float partial) {
        var minecraft = Minecraft.getInstance();
        float radius = minecraft.options.getMenuBackgroundBlurriness() * PandoraOpening.part(share, .25F, 1);
        var blur = ((GameRendererAccessor) minecraft.gameRenderer).merlins_inferno$blur();
        if (blur != null && radius >= 1) {
            g.flush();
            blur.setUniform("Radius", radius);
            blur.process(partial);
            minecraft.getMainRenderTarget().bindWrite(false);
        }
        g.fill(0, 0, width, height, Math.round(255 * .55F * share) << 24);
    }
}
