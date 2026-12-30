package io.github.mrsamafu.dxball.core;

import java.awt.image.BufferedImage;
import java.io.File;
import java.util.Map;
import java.util.Random;
import java.util.TreeMap;
import javax.imageio.ImageIO;

/** Desktop check: plays the game by itself from a DX-Ball folder and saves pictures. Usage: Preview folder output. */
public final class Preview {
    private static final Map<String, Integer> HEARD = new TreeMap<>();
    private static byte[] saved;

    public static void main(String[] a) throws Exception {
        GameData data = new GameData(new File(a[0]));
        File out = new File(a[1]);
        out.mkdirs();
        Host host = new Host() {
            @Override public void sound(String name) {
                HEARD.merge(name + (data.sounds.containsKey(name) ? "" : " (missing)"), 1, Integer::sum);
            }
            @Override public void music(boolean on) {}
            @Override public void askName() {}
            @Override public void saveScores(byte[] table) { saved = table; }
            @Override public void chooseFiles() {}
            @Override public void leave() {}
        };
        Screen s = new Screen();
        Game g = new Game(data, host, null, true, true, 7);
        run(g, 200);
        shot(g, s, out, "1-title");
        g.click(0, 0);
        run(g, 100);
        shot(g, s, out, "2-menu");
        g.click(320, 200);
        run(g, 60);
        shot(g, s, out, "3-start");

        // Every bonus on a busy board, one after the other.
        for (int kind = 0; kind <= Play.SMALL_BALL; kind++) {
            if (kind == Play.KILL || kind == 14) continue;
            Play p = new Play(data, host, new Random(kind), 10);
            auto(p, 60, null);
            p.apply(kind);
            auto(p, 200, null);
            BufferedImage img = picture(p, s, data);
            ImageIO.write(img, "png", new File(out, "bonus-" + (kind < 10 ? "0" : "") + kind + ".png"));
        }

        // Whole games: every board must be winnable, and nothing may throw.
        Random r = new Random(1);
        for (int b = 0; b < data.boards.length; b++) {
            Play p = new Play(data, host, new Random(b), b);
            int frames = 0;
            while (p.board == b && p.phase != Play.Phase.WON && frames < 60 * 60 * 40) {
                p.lives = 5;
                auto(p, 60, r);
                frames += 60;
            }
            System.out.printf("board %d: %s in %d s, score %d%n", b + 1,
                    p.board != b || p.phase == Play.Phase.WON ? "won" : "NOT WON", frames / 60, p.score);
        }

        // Lose, then enter a name.
        int guard = 0;
        while (saved == null && guard++ < 20000) {
            g.pointer(60);
            g.click(0, 0);
            run(g, 1);
            if (guard % 50 == 0) g.nameEntered("Zo\u00e9 !");
            if (guard == 60) shot(g, s, out, "4-play");
        }
        run(g, 80);
        shot(g, s, out, "5-scores");
        System.out.println("sounds " + HEARD);
    }

    private static void run(Game g, int n) {
        for (int i = 0; i < n; i++) g.step();
    }

    /** Follows the lowest ball, off centre by a changing amount. */
    static void auto(Play p, int n, Random r) {
        for (int i = 0; i < n; i++) {
            Play.Ball low = null;
            for (Play.Ball b : p.balls) if (b.vy > 0 && (low == null || b.y > low.y)) low = b;
            if (low != null) {
                double off = Math.sin(p.frame / 97.0 + (r == null ? 0 : r.nextDouble() * 0.2)) * 0.45;
                p.pointer(low.x + 4 - (int) (off * p.paddleWidth()));
            }
            if (p.frame % 20 == 0) p.click();
            p.step();
        }
    }

    private static BufferedImage picture(Play p, Screen s, GameData d) {
        p.draw(s);
        System.arraycopy(d.field.palette, 0, s.palette, 0, 256);
        java.util.Arrays.fill(s.copper, 0);
        return toImage(s);
    }

    private static void shot(Game g, Screen s, File dir, String name) throws Exception {
        g.draw(s);
        ImageIO.write(toImage(s), "png", new File(dir, name + ".png"));
    }

    private static BufferedImage toImage(Screen s) {
        BufferedImage img = new BufferedImage(Screen.WIDTH, Screen.HEIGHT, BufferedImage.TYPE_INT_RGB);
        int[] rgb = new int[Screen.WIDTH * Screen.HEIGHT];
        s.toRgb(rgb);
        img.setRGB(0, 0, Screen.WIDTH, Screen.HEIGHT, rgb, 0, Screen.WIDTH);
        return img;
    }
}
