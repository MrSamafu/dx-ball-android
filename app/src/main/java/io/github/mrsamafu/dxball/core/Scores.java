package io.github.mrsamafu.dxball.core;

import java.nio.charset.StandardCharsets;

/** Fifteen best scores, kept in the layout of score.dat: 40 bytes of name ended by a zero, then the score. */
public final class Scores {
    static final int LINES = 15;
    static final int NAME = 28;
    private static final int LINE_BYTES = 44;

    final String[] names = new String[LINES];
    final int[] points = new int[LINES];

    /** Reads a table; a missing or odd one gives an empty table. */
    public Scores(byte[] d) {
        for (int i = 0; i < LINES; i++) {
            names[i] = "";
            int p = i * LINE_BYTES;
            if (d == null || d.length < p + LINE_BYTES) continue;
            int n = 0;
            while (n < 40 && d[p + n] != 0) n++;
            names[i] = new String(d, p, n, StandardCharsets.ISO_8859_1);
            points[i] = Math.max(0, Sound.le32(d, p + 40));
        }
    }

    boolean enters(int score) {
        return score > points[LINES - 1];
    }

    /** Returns the line that the score took. */
    int add(String name, int score) {
        int at = LINES - 1;
        while (at > 0 && score > points[at - 1]) {
            names[at] = names[at - 1];
            points[at] = points[at - 1];
            at--;
        }
        names[at] = clean(name);
        points[at] = score;
        return at;
    }

    /** Keeps what the game's font can draw. */
    static String clean(String name) {
        String flat = java.text.Normalizer.normalize(name == null ? "" : name, java.text.Normalizer.Form.NFD);
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < flat.length() && b.length() < NAME; i++) {
            char c = flat.charAt(i);
            if (c >= 32 && c < 127) b.append(c);
        }
        return b.toString().trim();
    }

    byte[] toBytes() {
        byte[] d = new byte[LINES * LINE_BYTES];
        for (int i = 0; i < LINES; i++) {
            byte[] n = names[i].getBytes(StandardCharsets.ISO_8859_1);
            System.arraycopy(n, 0, d, i * LINE_BYTES, Math.min(39, n.length));
            for (int k = 0; k < 4; k++) d[i * LINE_BYTES + 40 + k] = (byte) (points[i] >> 8 * k);
        }
        return d;
    }
}
