package dev.zsskayr.merlins_inferno.client;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Plain parchment-style page for an Infernal Lore Fragment: title on top, passage below. */
public class LoreFragmentScreen extends Screen {
    private static final int PAGE_WIDTH = 220;
    private static final int PADDING = 14;
    private final Component text;

    private LoreFragmentScreen(Component title, Component text) {
        super(title);
        this.text = text;
    }

    public static void open(ItemStack stack) {
        Minecraft.getInstance().setScreen(new LoreFragmentScreen(
                stack.getHoverName(), Component.translatable(stack.getDescriptionId() + ".text")));
    }

    @Override
    public void render(GuiGraphics g, int mouseX, int mouseY, float partialTick) {
        super.render(g, mouseX, mouseY, partialTick);
        List<FormattedCharSequence> lines = font.split(text, PAGE_WIDTH - PADDING * 2);
        int height = PADDING * 2 + 16 + lines.size() * (font.lineHeight + 1);
        int x = (width - PAGE_WIDTH) / 2;
        int y = (height > this.height ? 4 : (this.height - height) / 2);
        g.fill(x - 2, y - 2, x + PAGE_WIDTH + 2, y + height + 2, 0xFF3A0E08);
        g.fill(x, y, x + PAGE_WIDTH, y + height, 0xFFD9C7A3);
        g.drawCenteredString(font, title, width / 2, y + PADDING, 0xFF5A1208);
        int lineY = y + PADDING + 16;
        for (FormattedCharSequence line : lines) {
            g.drawString(font, line, x + PADDING, lineY, 0xFF2B1A12, false);
            lineY += font.lineHeight + 1;
        }
    }

    @Override
    public boolean isPauseScreen() {
        return false;
    }
}
