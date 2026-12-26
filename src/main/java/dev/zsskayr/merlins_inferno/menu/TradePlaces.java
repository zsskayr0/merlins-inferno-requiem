package dev.zsskayr.merlins_inferno.menu;

/** Where things lie on the trades' screen, from the corner of the offers' sheet and at the size the player has set for the screen. */
public final class TradePlaces {
    /** The offers' sheet, and the least and the most room both sheets take with the trader between them. */
    public static final int OFFERS_W = 218, HEIGHT = 320, WIDTH = 600, WIDEST = 688;
    /** The inventory's sheet when both are as close as they may be; where the window is wide enough it is drawn farther right. */
    public static final int BAG_W = 194, BAG_H = 146, BAG_X = WIDTH - BAG_W, BAG_Y = 87;
    public static final int FIRST_X = 31, SECOND_X = 54, RESULT_X = 108, DEAL_Y = 262, SLOTS_X = BAG_X + 17, SLOTS_Y = BAG_Y + 46, HOTBAR_Y = SLOTS_Y + 60;

    private TradePlaces() {}
}
