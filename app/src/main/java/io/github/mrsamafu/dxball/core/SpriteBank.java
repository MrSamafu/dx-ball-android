package io.github.mrsamafu.dxball.core;

import java.util.ArrayList;
import java.util.List;

/**
 * An SBK file: a 32-bit sprite count, then for each sprite its width, its height, a character code (one byte), four
 * unused bytes, and the pixels, bottom row first. Pixel 0 is transparent.
 */
public final class SpriteBank {
    public static final class Sprite {
        public final int width;
        public final int height;
        /** The character that this sprite draws in a font bank, or 0. */
        public final int code;
        /** Top row first. */
        public final byte[] pixels;

        Sprite(int width, int height, int code, byte[] pixels) {
            this.width = width;
            this.height = height;
            this.code = code;
            this.pixels = pixels;
        }
    }

    private final Sprite[] sprites;
    private final Sprite[] byCode = new Sprite[256];

    private SpriteBank(List<Sprite> list) {
        sprites = list.toArray(new Sprite[0]);
        for (Sprite s : sprites) if (s.code != 0 && byCode[s.code] == null) byCode[s.code] = s;
    }

    public static SpriteBank read(String name, byte[] d) throws DataException {
        int n = d.length < 4 ? -1 : i32(d, 0);
        if (n <= 0 || n > 4096) throw new DataException(name, "not a sprite bank");
        List<Sprite> list = new ArrayList<>(n);
        int p = 4;
        for (int i = 0; i < n; i++) {
            if (p + 13 > d.length) throw new DataException(name, "sprite bank is cut short");
            int w = i32(d, p);
            int h = i32(d, p + 4);
            int code = d[p + 8] & 255;
            p += 13;
            if (w <= 0 || h <= 0 || w > 2048 || h > 2048 || p + w * h > d.length) {
                throw new DataException(name, "bad sprite size");
            }
            byte[] px = new byte[w * h];
            for (int y = 0; y < h; y++) System.arraycopy(d, p + (h - 1 - y) * w, px, y * w, w);
            p += w * h;
            list.add(new Sprite(w, h, code, px));
        }
        return new SpriteBank(list);
    }

    public int size() {
        return sprites.length;
    }

    public Sprite get(int i) {
        return sprites[i];
    }

    /** The sprite for a character, falling back to the other letter case, or null. */
    public Sprite glyph(char c) {
        if (c > 255) return null;
        Sprite s = byCode[c];
        if (s == null) s = byCode[Character.toUpperCase(c) & 255];
        return s;
    }

    private static int i32(byte[] d, int p) {
        return (d[p] & 255) | (d[p + 1] & 255) << 8 | (d[p + 2] & 255) << 16 | d[p + 3] << 24;
    }
}
