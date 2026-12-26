package dev.zsskayr.merlins_inferno.menu;

/** Where things lie on the page the recipe viewers show; the Box's own screen has {@link PandoraPlaces}. The fourth place is the middle. */
public final class PandoraLayout {
    public static final int WIDTH = 160, HEIGHT = 138;
    public static final int CENTER_X = 60, CENTER_Y = 62, ORBIT_RADIUS = 30, RESULT_X = 135;

    private PandoraLayout() {}

    public static int x(int index) { return CENTER_X + (index == 3 ? 0 : (int) Math.round(ORBIT_RADIUS * Math.sin(index * 2 * Math.PI / 3))); }
    public static int y(int index) { return CENTER_Y - (index == 3 ? 0 : (int) Math.round(ORBIT_RADIUS * Math.cos(index * 2 * Math.PI / 3))); }
}
