package dev.zsskayr.merlins_inferno.menu;

/** Where everything of the Hell Forge's screen lies, on its canvas of {@link #WIDTH} by {@link #HEIGHT}, at the size the player has set for the screen. */
public final class ForgePlaces {
    public static final int WIDTH = 650, HEIGHT = 350;
    /** The sheet with the scale. */
    public static final int X = 91, Y = 15, W = 352, H = 320;
    /** The scale: its axis, its far end, its top and its foot. */
    public static final int LEFT = X + 62, RIGHT = X + W - 66, TOP = Y + 82, FOOT = Y + 262;
    /** What goes in over the scale, what comes out under it, and the row of the other slots. */
    public static final int IN_Y = Y + 57, OUT_Y = FOOT + 12, ROW_Y = FOOT + 13;
    /** The fuel's column. */
    public static final int FUEL_X = X + W - 42;
    public static final int FUEL_SLOT_X = FUEL_X + 1, DROSS_X = X + 17, SCRAP_X = X + 36, MELT_X = X + W - 106;
    /** The right hand column: the forge itself, and the inventory's sheet with its first slot. */
    public static final int SIDE_X = 452, SIDE_W = 190, BAG_Y = 192, BAG_H = 143, SLOTS_X = SIDE_X + 15, SLOTS_Y = BAG_Y + 43, HOTBAR_Y = SLOTS_Y + 59;

    private ForgePlaces() {}

    public static float step(int channels) { return (RIGHT - LEFT) / (float) Math.max(1, channels); }
    /** The middle of a channel's column. */
    public static float middle(int channel, int channels) { return LEFT + step(channels) * (channel + .5F); }
    public static int slotX(int channel, int channels) { return Math.round(middle(channel, channels)) - 8; }
}
