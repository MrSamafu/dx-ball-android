package io.github.mrsamafu.dxball.core;

/** An 8-bit indexed picture with its palette, read from a PCX file. */
public final class Picture {
    public final int width;
    public final int height;
    public final byte[] pixels;
    /** 256 colours as 0xRRGGBB. */
    public final int[] palette;

    private Picture(int width, int height, byte[] pixels, int[] palette) {
        this.width = width;
        this.height = height;
        this.pixels = pixels;
        this.palette = palette;
    }

    public static Picture readPcx(String name, byte[] d) throws DataException {
        if (d.length < 128 + 769 || d[0] != 10 || d[2] != 1 || d[3] != 8 || d[65] != 1) {
            throw new DataException(name, "not an 8-bit PCX picture");
        }
        int w = u16(d, 8) - u16(d, 4) + 1;
        int h = u16(d, 10) - u16(d, 6) + 1;
        int stride = u16(d, 66);
        if (w <= 0 || h <= 0 || w > 2048 || h > 2048 || stride < w) {
            throw new DataException(name, "bad picture size");
        }
        byte[] out = new byte[w * h];
        int end = d.length - 769;
        int p = 128;
        for (int y = 0; y < h; y++) {
            int x = 0;
            while (x < stride) {
                if (p >= end) throw new DataException(name, "picture is cut short");
                int b = d[p++] & 255;
                int run = 1;
                if (b >= 0xC0) {
                    run = b & 63;
                    if (p >= end) throw new DataException(name, "picture is cut short");
                    b = d[p++] & 255;
                }
                while (run-- > 0 && x < stride) {
                    if (x < w) out[y * w + x] = (byte) b;
                    x++;
                }
            }
        }
        if (d[end] != 12) throw new DataException(name, "no 256-colour palette");
        int[] pal = new int[256];
        for (int i = 0; i < 256; i++) {
            int q = end + 1 + i * 3;
            pal[i] = (d[q] & 255) << 16 | (d[q + 1] & 255) << 8 | (d[q + 2] & 255);
        }
        return new Picture(w, h, out, pal);
    }

    /**
     * This picture in the colours of another palette, each replaced by the nearest one. Pixels of the colour in the
     * top-left corner become 0, which is transparent.
     */
    public Picture cutOut(int[] to) {
        byte[] map = new byte[256];
        for (int i = 0; i < 256; i++) {
            int best = 1;
            int least = Integer.MAX_VALUE;
            for (int j = 1; j < 256; j++) {
                int r = (palette[i] >> 16) - (to[j] >> 16);
                int g = (palette[i] >> 8 & 255) - (to[j] >> 8 & 255);
                int b = (palette[i] & 255) - (to[j] & 255);
                int far = r * r + g * g + b * b;
                if (far < least) {
                    least = far;
                    best = j;
                }
            }
            map[i] = (byte) best;
        }
        byte[] out = new byte[pixels.length];
        for (int i = 0; i < out.length; i++) out[i] = pixels[i] == pixels[0] ? 0 : map[pixels[i] & 255];
        return new Picture(width, height, out, to);
    }

    private static int u16(byte[] d, int p) {
        return (d[p] & 255) | (d[p + 1] & 255) << 8;
    }
}
