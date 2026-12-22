package dev.zsskayr.merlins_inferno.client.grimmorium.layout;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;

/** What the pointer is over on the page drawn this frame: an item to show, an entry to open, a word to explain. */
public final class Hover {
    public ItemStack stack = ItemStack.EMPTY;
    public ResourceLocation link;
    public String tip;
    /** A lesson step to turn to, by its number, or -1. */
    public int step = -1;
    /** Something on the page that answers the mouse itself: a multiblock to turn, its buttons. */
    public Widget widget;

    public void clear() {
        stack = ItemStack.EMPTY;
        link = null;
        tip = null;
        step = -1;
        widget = null;
    }

    /** A part of a page that takes clicks, drags and the wheel while the pointer is over it. */
    public interface Widget {
        /** A click where the pointer was last drawn over it; true when it took the click. */
        boolean click();

        /** The mouse moved this far, in the sheet's measure, with the button held since a click it took. */
        default void drag(double dx, double dy) {}

        /** The wheel turned; true when it took the turn. */
        default boolean scroll(double by) { return false; }
    }
}
