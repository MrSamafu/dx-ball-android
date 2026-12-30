package io.github.mrsamafu.dxball.core;

/** The brick codes of a BDS board, and the numbers of the sprites that the engine draws. */
public final class Bricks {
    public static final int NONE = 0;
    /** Never breaks under the ball. A board is won without it. */
    public static final int SOLID = 2;
    /** Three hits: 3, then 4, then 5, then gone. */
    public static final int METAL = 3;
    public static final int METAL_LAST = 5;
    /** What an invisible brick turns into once found. */
    public static final int FOUND = 6;
    public static final int INVISIBLE = 7;
    public static final int EXPLOSIVE = 8;
    /** Turns into {@link #SOLID} at the first hit. */
    public static final int GOLD = 21;
    public static final int PLAIN_GOLD = 20;
    public static final int LAST = 22;

    static final int SPRITES_NEEDED = 165;
    static final int BALL = 0;
    static final int CRUMBLE = 18;
    static final int BLAST = 21;
    static final int LIFE = 30;
    static final int BULLET = 31;
    static final int BONUS = 34;
    static final int SMALL_BALL = 54;
    static final int FIRE_BALL = 60;
    static final int PADDLE = 63;
    static final int GRAB_PADDLE = 83;
    static final int GUN_PADDLE = 103;
    static final int ARC = 123;
    static final int PADDLE_BLAST = 143;
    static final int PADDLE_BLAST_FRAMES = 22;

    private Bricks() {}

    /** The sprite of a brick, or -1 when nothing is drawn. */
    static int sprite(int brick) {
        if (brick == NONE || brick == INVISIBLE) return -1;
        if (brick <= FOUND) return brick + 1;
        return brick < 18 ? brick : brick + 37;
    }

    static boolean mustBreak(int brick) {
        return brick != NONE && brick != SOLID;
    }
}
