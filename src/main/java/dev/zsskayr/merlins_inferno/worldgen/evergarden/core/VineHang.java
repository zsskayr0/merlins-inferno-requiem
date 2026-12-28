package dev.zsskayr.merlins_inferno.worldgen.evergarden.core;

/** How long a wild Verdant Vine is under a branch: its end stays over the heads of those who pass, but in reach of a hand. */
public final class VineHang {
    /** Free blocks from the ground to the branch, at least and at most. */
    public static final int LOW = 3, HIGH = 8;
    /** Free blocks under the end of the vine. */
    static final int CLEAR = 2, REACH = 4;
    static final int LONGEST = 4;

    private VineHang() {}

    /** Blocks of vine for that many free blocks under a branch, by a roll from 0 to 1; none where it cannot hang. */
    public static int length(int free, float roll) {
        if (free < LOW || free > HIGH) return 0;
        int least = Math.max(1, free - REACH), most = Math.min(LONGEST, free - CLEAR);
        return Math.min(most, least + (int) (roll * (most - least + 1)));
    }
}
