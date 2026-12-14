package dev.zsskayr.merlins_inferno.block.tomb;

import javax.annotation.Nullable;

import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;

/**
 * The cell grid of each tomb and sarcophagus size: columns run to the side, depth runs back from the front, rows run up.
 * The geometry tables come from the generated {@link FuneraryShapes}.
 */
public enum FuneraryLayout {
    TOMB_SMALL(1, 1, 1, 0, FuneraryShapes.TOMB_SMALL, FuneraryShapes.TOMB_SMALL_CELLS, FuneraryShapes.TOMB_SMALL_PLAQUES,
            FuneraryShapes.TOMB_SMALL_OPEN, FuneraryShapes.TOMB_SMALL_KEYS, FuneraryShapes.TOMB_SMALL_SOCKETS, FuneraryShapes.TOMB_SMALL_LIDS, FuneraryShapes.TOMB_SMALL_LID_CELLS, FuneraryShapes.TOMB_SMALL_FILL, FuneraryShapes.TOMB_SMALL_BURIAL_DY),
    TOMB_STANDARD(1, 1, 2, 0, FuneraryShapes.TOMB_STANDARD, FuneraryShapes.TOMB_STANDARD_CELLS, FuneraryShapes.TOMB_STANDARD_PLAQUES,
            FuneraryShapes.TOMB_STANDARD_OPEN, FuneraryShapes.TOMB_STANDARD_KEYS, FuneraryShapes.TOMB_STANDARD_SOCKETS, FuneraryShapes.TOMB_STANDARD_LIDS, FuneraryShapes.TOMB_STANDARD_LID_CELLS, FuneraryShapes.TOMB_STANDARD_FILL, FuneraryShapes.TOMB_STANDARD_BURIAL_DY),
    TOMB_GRAND(2, 1, 2, 0, FuneraryShapes.TOMB_GRAND, FuneraryShapes.TOMB_GRAND_CELLS, FuneraryShapes.TOMB_GRAND_PLAQUES,
            FuneraryShapes.TOMB_GRAND_OPEN, FuneraryShapes.TOMB_GRAND_KEYS, FuneraryShapes.TOMB_GRAND_SOCKETS, FuneraryShapes.TOMB_GRAND_LIDS, FuneraryShapes.TOMB_GRAND_LID_CELLS, FuneraryShapes.TOMB_GRAND_FILL, FuneraryShapes.TOMB_GRAND_BURIAL_DY),
    TOMB_MONUMENTAL(2, 1, 3, 0, FuneraryShapes.TOMB_MONUMENTAL, FuneraryShapes.TOMB_MONUMENTAL_CELLS,
            FuneraryShapes.TOMB_MONUMENTAL_PLAQUES,
            FuneraryShapes.TOMB_MONUMENTAL_OPEN, FuneraryShapes.TOMB_MONUMENTAL_KEYS, FuneraryShapes.TOMB_MONUMENTAL_SOCKETS, FuneraryShapes.TOMB_MONUMENTAL_LIDS, FuneraryShapes.TOMB_MONUMENTAL_LID_CELLS, FuneraryShapes.TOMB_MONUMENTAL_FILL, FuneraryShapes.TOMB_MONUMENTAL_BURIAL_DY),
    SARCOPHAGUS_STANDARD(1, 2, 1, 27, FuneraryShapes.SARCOPHAGUS_STANDARD, FuneraryShapes.SARCOPHAGUS_STANDARD_CELLS,
            FuneraryShapes.SARCOPHAGUS_STANDARD_PLAQUES,
            FuneraryShapes.SARCOPHAGUS_STANDARD_OPEN, FuneraryShapes.SARCOPHAGUS_STANDARD_KEYS, FuneraryShapes.SARCOPHAGUS_STANDARD_SOCKETS, FuneraryShapes.SARCOPHAGUS_STANDARD_LIDS, FuneraryShapes.SARCOPHAGUS_STANDARD_LID_CELLS, FuneraryShapes.SARCOPHAGUS_STANDARD_FILL, FuneraryShapes.SARCOPHAGUS_STANDARD_BURIAL_DY),
    SARCOPHAGUS_GRAND(2, 3, 2, 54, FuneraryShapes.SARCOPHAGUS_GRAND, FuneraryShapes.SARCOPHAGUS_GRAND_CELLS,
            FuneraryShapes.SARCOPHAGUS_GRAND_PLAQUES,
            FuneraryShapes.SARCOPHAGUS_GRAND_OPEN, FuneraryShapes.SARCOPHAGUS_GRAND_KEYS, FuneraryShapes.SARCOPHAGUS_GRAND_SOCKETS, FuneraryShapes.SARCOPHAGUS_GRAND_LIDS, FuneraryShapes.SARCOPHAGUS_GRAND_LID_CELLS, FuneraryShapes.SARCOPHAGUS_GRAND_FILL, FuneraryShapes.SARCOPHAGUS_GRAND_BURIAL_DY),
    /** The vanilla chest screens stop at six rows, so the royal sarcophagus holds as much as the grand one. */
    SARCOPHAGUS_MONUMENTAL(3, 4, 3, 54, FuneraryShapes.SARCOPHAGUS_MONUMENTAL, FuneraryShapes.SARCOPHAGUS_MONUMENTAL_CELLS,
            FuneraryShapes.SARCOPHAGUS_MONUMENTAL_PLAQUES,
            FuneraryShapes.SARCOPHAGUS_MONUMENTAL_OPEN, FuneraryShapes.SARCOPHAGUS_MONUMENTAL_KEYS, FuneraryShapes.SARCOPHAGUS_MONUMENTAL_SOCKETS, FuneraryShapes.SARCOPHAGUS_MONUMENTAL_LIDS, FuneraryShapes.SARCOPHAGUS_MONUMENTAL_LID_CELLS, FuneraryShapes.SARCOPHAGUS_MONUMENTAL_FILL, FuneraryShapes.SARCOPHAGUS_MONUMENTAL_BURIAL_DY),
    /** The six-sided wooden coffin of the graveyards: one block wide, two long, sunk into soil when soil surrounds it. */
    COFFIN_STANDARD(1, 2, 1, 27, FuneraryShapes.COFFIN_STANDARD, FuneraryShapes.COFFIN_STANDARD_CELLS,
            FuneraryShapes.COFFIN_STANDARD_PLAQUES,
            FuneraryShapes.COFFIN_STANDARD_OPEN, FuneraryShapes.COFFIN_STANDARD_KEYS, FuneraryShapes.COFFIN_STANDARD_SOCKETS, FuneraryShapes.COFFIN_STANDARD_LIDS, FuneraryShapes.COFFIN_STANDARD_LID_CELLS, FuneraryShapes.COFFIN_STANDARD_FILL, FuneraryShapes.COFFIN_STANDARD_BURIAL_DY),
    /** The same coffin with a little iron grille over the face instead of the panel and plate. */
    COFFIN_GRATED(1, 2, 1, 27, FuneraryShapes.COFFIN_GRATED, FuneraryShapes.COFFIN_GRATED_CELLS,
            FuneraryShapes.COFFIN_GRATED_PLAQUES,
            FuneraryShapes.COFFIN_GRATED_OPEN, FuneraryShapes.COFFIN_GRATED_KEYS, FuneraryShapes.COFFIN_GRATED_SOCKETS, FuneraryShapes.COFFIN_GRATED_LIDS, FuneraryShapes.COFFIN_GRATED_LID_CELLS, FuneraryShapes.COFFIN_GRATED_FILL, FuneraryShapes.COFFIN_GRATED_BURIAL_DY),
    /** A plain straight wooden box, shaped like the standard sarcophagus. */
    COFFIN_PLAIN(1, 2, 1, 27, FuneraryShapes.COFFIN_PLAIN, FuneraryShapes.COFFIN_PLAIN_CELLS,
            FuneraryShapes.COFFIN_PLAIN_PLAQUES,
            FuneraryShapes.COFFIN_PLAIN_OPEN, FuneraryShapes.COFFIN_PLAIN_KEYS, FuneraryShapes.COFFIN_PLAIN_SOCKETS, FuneraryShapes.COFFIN_PLAIN_LIDS, FuneraryShapes.COFFIN_PLAIN_LID_CELLS, FuneraryShapes.COFFIN_PLAIN_FILL, FuneraryShapes.COFFIN_PLAIN_BURIAL_DY);

    private static final String[] STONES = {"stone", "mossy_stone", "dark_stone", "mossy_dark_stone"};
    private static final String[] WOODS = {"spruce", "dark_oak", "briarwood", "rotten"};

    public final int cols;
    public final int depth;
    public final int rows;
    /** Inventory size; 0 for tombs, which hold nothing. */
    public final int slots;
    /** [variant][col][depth][row][box] = {x1, y1, z1, x2, y2, z2}, cell-local, facing north. */
    final double[][][][][][] shapes;
    /** [variant][col][depth][row]: false where the grid is empty (above a lid, between obelisks). */
    private final boolean[][][][] cells;
    private final double[][][] plaques;
    /** Like {@link #shapes} with the lid off the rim; empty for variants without a lid. */
    final double[][][][][][] openShapes;
    private final String[] keys;
    private final double[][][] sockets;
    private final FuneraryLid[] lids;
    private final int[][][] lidCells;
    /** The soil of a buried coffin [burial level][depth][box], cell-local; empty for layouts that never bury. */
    private final double[][][][] fill;
    /** Where the bottom of the monument sits in its cells (pixels) at each burial level. */
    private final int[] burialDy;
    /** Whether this layout sinks into the soil around it ({@code buried} and {@code soil} properties). */
    public final boolean burial;
    /** Whether any variant has candle sockets ({@code lit} property) or a sealed lid ({@code open} property). */
    public final boolean hasSockets;
    public final boolean hasLids;

    @Nullable
    final IntegerProperty col;
    @Nullable
    final IntegerProperty depthProperty;
    @Nullable
    final IntegerProperty row;
    @Nullable
    final IntegerProperty variant;

    FuneraryLayout(int cols, int depth, int rows, int slots, double[][][][][][] shapes, boolean[][][][] cells, double[][][] plaques,
            double[][][][][][] openShapes, String[] keys, double[][][] sockets, double[][] lids, int[][][] lidCells, double[][][][] fill,
            int[] burialDy) {
        this.cols = cols;
        this.depth = depth;
        this.rows = rows;
        this.slots = slots;
        this.shapes = shapes;
        this.cells = cells;
        this.plaques = plaques;
        this.openShapes = openShapes;
        this.keys = keys;
        this.sockets = sockets;
        this.lidCells = lidCells;
        this.fill = fill;
        this.burialDy = burialDy;
        this.burial = fill.length > 0;
        this.lids = new FuneraryLid[lids.length];
        boolean anySocket = false;
        boolean anyLid = false;
        for (int v = 0; v < lids.length; v++) {
            this.lids[v] = lids[v].length == 0 ? null : new FuneraryLid(lids[v]);
            anyLid |= lids[v].length > 0;
            anySocket |= sockets[v].length > 0;
        }
        this.hasSockets = anySocket;
        this.hasLids = anyLid;
        this.col = cols > 1 ? IntegerProperty.create("col", 0, cols - 1) : null;
        this.depthProperty = depth > 1 ? IntegerProperty.create("depth", 0, depth - 1) : null;
        this.row = rows > 1 ? IntegerProperty.create("row", 0, rows - 1) : null;
        this.variant = shapes.length > 1 ? IntegerProperty.create("variant", 0, shapes.length - 1) : null;
    }

    public int variants() {
        return this.shapes.length;
    }

    public boolean isSingleBlock() {
        return this.cols == 1 && this.depth == 1 && this.rows == 1;
    }

    /** Whether a cell is part of this variant; cells outside the grid are not. */
    public boolean occupied(int variant, int col, int depth, int row) {
        return col >= 0 && col < this.cols && depth >= 0 && depth < this.depth && row >= 0 && row < this.rows
                && this.cells[variant][col][depth][row];
    }

    /** The blank epitaph plaques of a variant (empty when its inscription, if any, is carved into the texture). */
    public double[][] plaques(int variant) {
        return this.plaques[variant];
    }

    /** The geometry name of a variant: its model folder. */
    public String key(int variant) {
        return this.keys[variant];
    }

    /** Candle sockets of a variant: {x, y, z} in pixels from the origin cell, facing north. */
    public double[][] sockets(int variant) {
        return this.sockets[variant];
    }

    /** The sealed lid of a variant, or null when it lies open (broken, desecrated). */
    @Nullable
    public FuneraryLid lid(int variant) {
        return this.lids[variant];
    }

    /** {col, depth, row} of the cells holding a piece of the lid, in model order (unflipped). */
    public int[][] lidCells(int variant) {
        return this.lidCells[variant];
    }

    /** The soil boxes of a buried cell, cell-local; empty when not buried. */
    public double[][] fill(int level, int depth) {
        return level <= 0 || level >= this.fill.length ? new double[0][] : this.fill[level][depth];
    }

    /** Pixels the monument is raised in its cells at this burial level (0 when it never buries). */
    public int burialDy(int level) {
        return level < 0 || level >= this.burialDy.length ? 0 : this.burialDy[level];
    }

    /** The models folder: tomb, sarcophagus or coffin. */
    public String family() {
        return name().startsWith("COFFIN") ? "coffin" : name().startsWith("SARCOPHAGUS") ? "sarcophagus" : "tomb";
    }

    /** The material folders of this layout's models: stone finishes, or woods for the coffin. */
    public String[] materials() {
        return name().startsWith("COFFIN") ? WOODS : STONES;
    }

    void define(StateDefinition.Builder<Block, BlockState> builder) {
        builder.add(FuneraryBlock.FACING);
        if (this.burial) {
            builder.add(FuneraryBlock.BURIED, FuneraryBlock.SOIL);
        }
        if (this.hasSockets) {
            builder.add(FuneraryBlock.LIT);
        }
        if (this.hasLids) {
            builder.add(FuneraryBlock.OPEN);
        }
        if (this.variant != null) {
            builder.add(this.variant);
        }
        if (this.col != null) {
            builder.add(this.col, FuneraryBlock.FLIPPED);
        }
        if (this.depthProperty != null) {
            builder.add(this.depthProperty);
        }
        if (this.row != null) {
            builder.add(this.row);
        }
    }
}
