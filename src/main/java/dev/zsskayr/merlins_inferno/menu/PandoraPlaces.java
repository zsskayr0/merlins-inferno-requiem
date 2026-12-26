package dev.zsskayr.merlins_inferno.menu;

/** Where the slots of the Box's screen lie, on its canvas of {@link #WIDTH} by {@link #HEIGHT}, at the size the player has set for the screen. */
public final class PandoraPlaces {
    public static final int WIDTH = 660, HEIGHT = 350;
    /** The middle of the circle and of the canvas, and how far from it the offerings lie. */
    public static final int CENTER_X = WIDTH / 2, CENTER_Y = 177, ARM = 68;
    /** The paper of the inventory, close to the sheet; where the window is wide enough it is drawn farther right. On it the first slot and the row at the hand. */
    public static final int BAG_X = 464, BAG_Y = 24, SLOTS_X = 17, SLOTS_Y = 46, HOTBAR_Y = SLOTS_Y + 60;

    private PandoraPlaces() {}

    /** The middle of an offering, the first at the top; the fourth is the catalyst's. */
    public static int x(int index) { return CENTER_X + (index == 3 ? 0 : (int) Math.round(ARM * Math.cos(angle(index)))); }
    public static int y(int index) { return CENTER_Y + (index == 3 ? 0 : (int) Math.round(ARM * Math.sin(angle(index)))); }
    private static double angle(int index) { return index * 2 * Math.PI / 3 - Math.PI / 2; }
}
