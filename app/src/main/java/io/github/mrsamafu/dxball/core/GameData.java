package io.github.mrsamafu.dxball.core;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Everything the engine reads from the player's own DX-Ball folder. The engine ships none of it. */
public final class GameData {
    /** Without these files there is no game. */
    public static final String[] REQUIRED = {
        "default.bds", "mball2.sbk", "mbbkgrnd.pcx", "mainmenu.pcx", "mainmenu.sbk", "intro.pcx", "highscor.pcx",
        "bigbolt.pcx", "candy.sbk", "chisel2.sbk", "sysfont.sbk", "sfont.sbk", "thefont.sbk",
    };
    public static final int COLUMNS = 20;
    public static final int ROWS = 20;
    static final int BOARD_BYTES = COLUMNS * ROWS;

    public final Picture intro;
    public final Picture menu;
    public final Picture field;
    public final Picture highScore;
    public final Picture bolt;
    public final SpriteBank sprites;
    public final SpriteBank menuSprites;
    public final SpriteBank candy;
    public final SpriteBank chisel;
    public final SpriteBank systemFont;
    public final SpriteBank smallFont;
    public final SpriteBank bigFont;
    /** One array of 400 brick codes per board, row by row from the top. */
    public final byte[][] boards;
    /** By lower-case file name, such as "boing.wav". A missing or unreadable sound is left out. */
    public final Map<String, Sound> sounds = new HashMap<>();
    /** The high-score table that came with the copy, or null. */
    public final byte[] scores;

    public GameData(File dir) throws IOException {
        Map<String, File> files = new HashMap<>();
        File[] list = dir.listFiles();
        if (list != null) for (File f : list) files.put(f.getName().toLowerCase(Locale.ROOT), f);
        for (String name : REQUIRED) if (!files.containsKey(name)) throw new DataException(name, "file not found");

        intro = screen(files, "intro.pcx");
        menu = screen(files, "mainmenu.pcx");
        field = screen(files, "mbbkgrnd.pcx");
        highScore = screen(files, "highscor.pcx");
        Picture b = Picture.readPcx("bigbolt.pcx", read(files.get("bigbolt.pcx")));
        if (b.height < Screen.HEIGHT) throw new DataException("bigbolt.pcx", "bad picture size");
        bolt = b.cutOut(field.palette);
        sprites = bank(files, "mball2.sbk", Bricks.SPRITES_NEEDED);
        menuSprites = bank(files, "mainmenu.sbk", 2);
        candy = bank(files, "candy.sbk", 1);
        chisel = bank(files, "chisel2.sbk", 1);
        systemFont = bank(files, "sysfont.sbk", 1);
        smallFont = bank(files, "sfont.sbk", 1);
        bigFont = bank(files, "thefont.sbk", 1);
        boards = readBoards("default.bds", read(files.get("default.bds")));
        for (Map.Entry<String, File> e : files.entrySet()) {
            if (!e.getKey().endsWith(".wav")) continue;
            try {
                sounds.put(e.getKey(), Sound.readWav(e.getKey(), read(e.getValue())));
            } catch (DataException ignored) {
                // The game stays playable without one of its sounds.
            }
        }
        scores = files.containsKey("score.dat") ? read(files.get("score.dat")) : null;
    }

    /** Whether the engine has a use for this file name of a DX-Ball folder. */
    public static boolean wants(String fileName) {
        String n = fileName.toLowerCase(Locale.ROOT);
        for (String r : REQUIRED) if (r.equals(n)) return true;
        return n.equals("score.dat") || n.endsWith(".wav") || n.endsWith(".mds");
    }

    /** The name under which a file is kept, whatever the case it came in. */
    public static String key(String fileName) {
        return fileName.toLowerCase(Locale.ROOT);
    }

    static byte[][] readBoards(String name, byte[] d) throws DataException {
        int n = d.length / BOARD_BYTES;
        if (n == 0) throw new DataException(name, "no boards");
        byte[][] out = new byte[n][BOARD_BYTES];
        for (int b = 0; b < n; b++) {
            for (int i = 0; i < BOARD_BYTES; i++) {
                int v = d[b * BOARD_BYTES + i];
                out[b][i] = (byte) (v < 0 || v > Bricks.LAST ? 0 : v);
            }
        }
        return out;
    }

    private static Picture screen(Map<String, File> files, String name) throws IOException {
        Picture p = Picture.readPcx(name, read(files.get(name)));
        if (p.width != Screen.WIDTH || p.height != Screen.HEIGHT) throw new DataException(name, "not 640 x 480");
        return p;
    }

    private static SpriteBank bank(Map<String, File> files, String name, int atLeast) throws IOException {
        SpriteBank b = SpriteBank.read(name, read(files.get(name)));
        if (b.size() < atLeast) throw new DataException(name, "sprites are missing");
        return b;
    }

    public static byte[] read(File f) throws IOException {
        try (InputStream in = new FileInputStream(f)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream((int) Math.max(64, f.length()));
            byte[] buf = new byte[16384];
            for (int n; (n = in.read(buf)) > 0; ) out.write(buf, 0, n);
            return out.toByteArray();
        }
    }
}
