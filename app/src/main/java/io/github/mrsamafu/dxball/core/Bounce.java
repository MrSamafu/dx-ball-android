package io.github.mrsamafu.dxball.core;

/**
 * Ball directions. The paddle sends the ball off in one of eight directions, four on each side, chosen by where the
 * ball lands. Speeds are whole pixels per frame, at 60 frames per second. The rows for speeds 4 and 5 were measured on
 * the running game, speed 6 partly; the others extend them.
 */
final class Bounce {
    static final int MIN = 2;
    static final int START = 4;
    static final int MAX = 8;

    /** [speed - 2][zone] = {right x, left x, y}. */
    private static final int[][][] TABLE = {
        {{1, 1, 2}, {1, 1, 2}, {2, 2, 2}, {3, 3, 1}},
        {{1, 1, 3}, {2, 2, 3}, {3, 3, 2}, {4, 4, 2}},
        {{1, 1, 4}, {3, 2, 4}, {4, 4, 3}, {5, 5, 2}},
        {{1, 1, 5}, {3, 3, 5}, {5, 5, 4}, {6, 6, 3}},
        {{2, 2, 6}, {4, 4, 6}, {6, 6, 5}, {7, 7, 3}},
        {{2, 2, 7}, {5, 4, 7}, {7, 7, 5}, {8, 8, 4}},
        {{2, 2, 8}, {5, 5, 8}, {8, 8, 6}, {10, 10, 4}},
    };

    private Bounce() {}

    /** The zone, 0 to 3, for a ball centre that is off pixels from the centre of a paddle. */
    static int zone(int off, int paddleWidth) {
        double r = Math.abs(off) / (paddleWidth / 2.0);
        return r < 0.30 ? 0 : r < 0.60 ? 1 : r < 0.86 ? 2 : 3;
    }

    static int x(int speed, int zone, boolean left) {
        int[] v = TABLE[speed - MIN][zone];
        return left ? -v[1] : v[0];
    }

    static int y(int speed, int zone) {
        return TABLE[speed - MIN][zone][2];
    }
}
