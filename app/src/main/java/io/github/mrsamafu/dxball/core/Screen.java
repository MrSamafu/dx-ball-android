package io.github.mrsamafu.dxball.core;

import java.util.Arrays;

/** The 640 x 480 picture in 256 colours that the game draws, as on the PC. */
public final class Screen {
    public static final int WIDTH = 640;
    public static final int HEIGHT = 480;

    public final byte[] pixels = new byte[WIDTH * HEIGHT];
    /** The colours in use, as 0xRRGGBB, after cycling and fading. */
    public final int[] palette = new int[256];
    /** The colour that replaces colour 0 on each line (0 leaves it black). */
    public final int[] copper = new int[HEIGHT];

    public void clear() {
        Arrays.fill(pixels, (byte) 0);
    }

    public void picture(Picture p) {
        System.arraycopy(p.pixels, 0, pixels, 0, pixels.length);
    }

    /** Copies part of a picture; colour 0 is transparent. */
    public void part(Picture p, int sx, int sy, int w, int h, int dx, int dy) {
        blit(p.pixels, p.width, sx, sy, w, h, dx, dy, 0, WIDTH);
    }

    public void sprite(SpriteBank.Sprite s, int x, int y) {
        blit(s.pixels, s.width, 0, 0, s.width, s.height, x, y, 0, WIDTH);
    }

    public void sprite(SpriteBank.Sprite s, int x, int y, int left, int right) {
        blit(s.pixels, s.width, 0, 0, s.width, s.height, x, y, left, right);
    }

    private void blit(byte[] src, int stride, int sx, int sy, int w, int h, int dx, int dy, int left, int right) {
        int x0 = Math.max(0, left - dx);
        int x1 = Math.min(w, right - dx);
        for (int y = Math.max(0, -dy); y < h && dy + y < HEIGHT; y++) {
            int s = (sy + y) * stride + sx;
            int d = (dy + y) * WIDTH + dx;
            for (int x = x0; x < x1; x++) {
                byte c = src[s + x];
                if (c != 0) pixels[d + x] = c;
            }
        }
    }

    public void dot(int x, int y, int colour) {
        if (x >= 0 && y >= 0 && x < WIDTH && y < HEIGHT) pixels[y * WIDTH + x] = (byte) colour;
    }

    public void box(int x, int y, int w, int h, int colour) {
        for (int i = 0; i < w; i++) {
            dot(x + i, y, colour);
            dot(x + i, y + h - 1, colour);
        }
        for (int i = 0; i < h; i++) {
            dot(x, y + i, colour);
            dot(x + w - 1, y + i, colour);
        }
    }

    /** The width of a glyph; characters that the font lacks count as a space. */
    static int advance(SpriteBank font, char c, int gap, int space) {
        SpriteBank.Sprite s = c == ' ' ? null : font.glyph(c);
        return s == null ? space : s.width + gap;
    }

    public static int textWidth(SpriteBank font, String text, int gap, int space) {
        int w = 0;
        for (int i = 0; i < text.length(); i++) w += advance(font, text.charAt(i), gap, space);
        return w;
    }

    /** Draws text whose baseline is at y + the height of "A". */
    public void text(SpriteBank font, String text, int x, int y, int gap, int space) {
        SpriteBank.Sprite ref = font.glyph('A');
        int line = ref == null ? 0 : ref.height;
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            SpriteBank.Sprite s = c == ' ' ? null : font.glyph(c);
            if (s != null) sprite(s, x, glyphTop(c, s, y, line));
            x += advance(font, c, gap, space);
        }
    }

    /** Glyphs hold no baseline, so tall marks hang from the top, letters stand on the line and tails go below it. */
    static int glyphTop(char c, SpriteBank.Sprite s, int y, int line) {
        if ("'`\"^*".indexOf(c) >= 0) return y;
        if (c == '-' || c == '~' || c == '=' || c == '+') return y + (line - s.height) / 2;
        int below = "gjpqy".indexOf(c) >= 0 ? Math.min(3, Math.max(1, s.height / 4)) : 0;
        if (c == ',' || c == ';') below = Math.max(1, s.height / 3);
        if ("()[]{}|/\\$Q_".indexOf(c) >= 0) below = Math.max(0, (s.height - line + 1) / 2);
        return y + line - s.height + below;
    }

    /** Turns the picture into 0xFFRRGGBB pixels. */
    public void toRgb(int[] out) {
        int[] pal = new int[256];
        for (int i = 0; i < 256; i++) pal[i] = 0xFF000000 | palette[i];
        for (int y = 0, i = 0; y < HEIGHT; y++) {
            pal[0] = 0xFF000000 | copper[y];
            for (int x = 0; x < WIDTH; x++, i++) out[i] = pal[pixels[i] & 255];
        }
    }
}
