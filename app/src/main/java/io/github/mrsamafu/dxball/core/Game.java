package io.github.mrsamafu.dxball.core;

import java.util.Random;

/** The whole game: title, menu, play and high scores. Call {@link #step} 60 times per second, then {@link #draw}. */
public final class Game {
    enum Mode { TITLE, MENU, PLAY, NAME, SCORES }

    private static final int FADE = 24;
    /** The lines of the title picture that hold the two colour bars. */
    private static final int BAR_1 = 337;
    private static final int BAR_2 = 363;
    private static final int BAR_H = 15;

    private static final String SCROLLER = "WELCOME TO THIS UNOFFICIAL ANDROID ENGINE FOR DX-BALL.     "
            + "PICTURES, SOUNDS, MUSIC AND BOARDS COME FROM YOUR OWN COPY OF THE GAME.     "
            + "DX-BALL WAS MADE BY MICHAEL P. WELCH, WITH 3D GRAPHICS BY SEUMAS MCNALLY.     TAP TO START...";
    private static final String[] TITLE = {
        "ENGINE:", "UNOFFICIAL, OPEN SOURCE",
        "", "",
        "AUTHOR OF DX-BALL:", "MICHAEL P. WELCH",
        "3D GFX:", "SEUMAS McNALLY",
        "", "",
        "GAME FILES:", "YOUR OWN COPY",
    };
    private static final String[][] MESSAGES = {
        {"TAP TO PLAY", "GOOD LUCK"},
        {"SLIDE TO MOVE", "TAP TO SHOOT"},
        {"BLUE IS GOOD", "RED IS BAD"},
        {"DX-BALL", "BY MICHAEL WELCH"},
    };
    /** "DX-BALL" in dots, five rows high. */
    private static final String[] FLAG = {
        "####..#...#......####...###..#....#....",
        "#...#..#.#.......#...#.#...#.#....#....",
        "#...#...#...###..####..#####.#....#....",
        "#...#..#.#.......#...#.#...#.#....#....",
        "####..#...#......####..#...#.####.####.",
    };

    private final GameData data;
    private final Host host;
    private final Random random;
    private final Scores scores;

    private Mode mode = Mode.TITLE;
    private int age;
    private Mode next;
    private int leaving;
    private Play play;
    private boolean paused;
    private int lastScore;
    private int mark = -1;
    private boolean soundOn;
    private boolean musicOn;

    public Game(GameData data, Host host, byte[] savedScores, boolean soundOn, boolean musicOn, long seed) {
        this.data = data;
        this.host = host;
        this.soundOn = soundOn;
        this.musicOn = musicOn;
        random = new Random(seed);
        scores = new Scores(savedScores != null ? savedScores : data.scores);
        host.music(musicOn);
    }

    public boolean soundOn() {
        return soundOn;
    }

    public boolean musicOn() {
        return musicOn;
    }

    private void go(Mode m) {
        if (next != null) return;
        next = m;
        leaving = 0;
    }

    private void open(Mode m) {
        mode = m;
        age = 0;
        next = null;
        if (m == Mode.PLAY) {
            play = new Play(data, quiet, random, 0);
            paused = false;
        } else if (m == Mode.NAME) {
            host.askName();
        } else if (m == Mode.MENU) {
            mark = -1;
        }
    }

    /** Passes the sounds of play on, unless they are switched off. */
    private final Host quiet = new Host() {
        @Override public void sound(String name) {
            if (soundOn) host.sound(name);
        }

        @Override public void music(boolean on) {}

        @Override public void askName() {}

        @Override public void saveScores(byte[] table) {}

        @Override public void chooseFiles() {}

        @Override public void leave() {}
    };

    public void step() {
        if (paused) return;
        age++;
        if (next != null && ++leaving >= FADE) open(next);
        if (mode != Mode.PLAY) return;
        play.step();
        if (play.phase == Play.Phase.OVER || play.phase == Play.Phase.WON) {
            lastScore = play.score;
            open(scores.enters(lastScore) ? Mode.NAME : Mode.SCORES);
        }
    }

    // ---- input, in screen pixels ----

    /** True while a slide should move the paddle. */
    public boolean playing() {
        return mode == Mode.PLAY && !paused;
    }

    public boolean gun() {
        return playing() && play.gun();
    }

    public int pointer() {
        return play == null ? Screen.WIDTH / 2 : play.pointer();
    }

    public void pointer(int x) {
        if (playing()) play.pointer(x);
    }

    public void click(int x, int y) {
        switch (mode) {
            case TITLE:
            case SCORES:
                if (age > 10) go(Mode.MENU);
                break;
            case MENU:
                int option = option(x, y);
                if (option == 0) {
                    soundOn = !soundOn;
                    if (soundOn) host.sound("boing.wav");
                } else if (option == 1) {
                    musicOn = !musicOn;
                    host.music(musicOn);
                } else if (option == 2) {
                    go(Mode.SCORES);
                } else if (option == 3) {
                    host.chooseFiles();
                } else {
                    go(Mode.PLAY);
                }
                break;
            case PLAY:
                if (paused) paused = false;
                else play.click();
                break;
            default:
                if (next == null) host.askName();
                break;
        }
    }

    /** The back key: pauses, then leaves the game that is paused, then the menu. */
    public void back() {
        if (mode == Mode.PLAY) {
            if (paused) {
                paused = false;
                go(Mode.MENU);
            } else {
                paused = true;
            }
        } else if (mode == Mode.MENU || mode == Mode.TITLE) {
            host.leave();
        } else if (mode == Mode.SCORES) {
            go(Mode.MENU);
        }
    }

    public void pause() {
        if (mode == Mode.PLAY) paused = true;
    }

    public void nameEntered(String name) {
        if (mode != Mode.NAME || next != null) return;
        String n = Scores.clean(name);
        mark = scores.add(n.isEmpty() ? "PLAYER" : n, lastScore);
        host.saveScores(scores.toBytes());
        go(Mode.SCORES);
    }

    // ---- picture ----

    public void draw(Screen s) {
        java.util.Arrays.fill(s.copper, 0);
        double light = Math.min(1, age / (double) FADE);
        double grey = 0;
        if (next != null) light *= 1 - Math.min(1, leaving / (double) FADE);
        int[] pal;
        switch (mode) {
            case TITLE:
                drawTitle(s);
                pal = data.intro.palette.clone();
                break;
            case MENU:
                drawMenu(s);
                pal = data.menu.palette.clone();
                for (int i = 0; i < 16; i++) pal[48 + i] = data.menu.palette[48 + (i - age & 15)];
                break;
            case PLAY:
                play.draw(s);
                pal = data.field.palette.clone();
                for (int i = 0; i < 8; i++) pal[224 + i] = data.field.palette[224 + (i + play.frame / 2 & 7)];
                int t = play.phaseAge;
                if (play.phase == Play.Phase.ENTER) {
                    light *= Math.min(1, t / 30.0);
                } else if (play.phase == Play.Phase.DYING) {
                    grey = Math.min(1, t / 30.0);
                    if (t > 90) light *= Math.max(0, 1 - (t - 90) / 40.0);
                } else if (play.phase == Play.Phase.CLEARED) {
                    if (t > 20) light *= Math.max(0, 1 - (t - 20) / 38.0);
                } else if (play.phase != Play.Phase.RUN) {
                    light = 0;
                }
                if (paused) {
                    light *= 0.45;
                    drawCentred(s, data.bigFont, "PAUSE", 380, 1, 15);
                    drawCentred(s, data.systemFont, "Tap to go on.  Back again: menu.", 420, 1, 6);
                }
                break;
            case NAME:
                s.picture(data.highScore);
                pal = data.highScore.palette.clone();
                drawCentred(s, data.systemFont, "You have a high score!  " + lastScore, 160, 1, 6);
                s.text(data.systemFont, "Enter your name", 70, 190, 1, 6);
                if (age / 20 % 2 == 0) s.text(data.systemFont, "_", 70, 220, 1, 6);
                break;
            default:
                drawScores(s);
                pal = data.highScore.palette.clone();
                break;
        }
        for (int i = 1; i < 256; i++) s.palette[i] = shade(pal[i], light, grey);
        s.palette[0] = 0;
        for (int i = 0; i < s.copper.length; i++) s.copper[i] = shade(s.copper[i], light, 0);
    }

    private static int shade(int rgb, double light, double grey) {
        int r = rgb >> 16 & 255;
        int g = rgb >> 8 & 255;
        int b = rgb & 255;
        double m = (r + g + b) / 3.0;
        r = (int) ((r + (m - r) * grey) * light);
        g = (int) ((g + (m - g) * grey) * light);
        b = (int) ((b + (m - b) * grey) * light);
        return r << 16 | g << 8 | b;
    }

    private static void drawCentred(Screen s, SpriteBank font, String text, int y, int gap, int space) {
        s.text(font, text, (Screen.WIDTH - Screen.textWidth(font, text, gap, space)) / 2, y, gap, space);
    }

    private void drawTitle(Screen s) {
        s.clear();
        s.part(data.intro, 0, 20, Screen.WIDTH, 108, 0, 20);
        s.part(data.intro, 0, BAR_1, Screen.WIDTH, BAR_H, 0, 6);
        s.part(data.intro, 0, BAR_2, Screen.WIDTH, BAR_H, 0, 128);
        for (int i = 0; i < TITLE.length; i += 2) {
            s.text(data.candy, TITLE[i], 20, 172 + i * 14, 1, 10);
            s.text(data.candy, TITLE[i + 1], 300, 172 + i * 14, 1, 10);
        }
        // Two copper bars, one red and one blue, swinging behind the text.
        for (int bar = 0; bar < 2; bar++) {
            double p = age * 0.035 + bar * Math.PI;
            int mid = (int) (278 + Math.sin(p) * 90);
            boolean down = Math.cos(p) > 0;
            for (int k = 0; k < 64; k++) {
                int y = down ? mid + 32 - k : mid - 32 + k;
                int v = 170 * (64 - k) / 64;
                if (y >= 158 && y < 398) s.copper[y] |= bar == 0 ? v << 16 : v;
            }
        }
        int length = Screen.textWidth(data.chisel, SCROLLER, 2, 24);
        int x = 600 - age * 3 % (length + 560);
        for (int i = 0; i < SCROLLER.length(); i++) {
            char c = SCROLLER.charAt(i);
            SpriteBank.Sprite g = c == ' ' ? null : data.chisel.glyph(c);
            if (g != null && x > 40 - g.width && x < 600) {
                int y = 420 + (int) (Math.sin(x * 0.0165 + age * 0.05) * 18);
                s.sprite(g, x, Screen.glyphTop(c, g, y, 32), 40, 600);
            }
            x += Screen.advance(data.chisel, c, 2, 24);
        }
    }

    private void drawMenu(Screen s) {
        s.picture(data.menu);
        // The flag: a field of dots on a wave, with balls where the letters are.
        SpriteBank.Sprite ball = data.menuSprites.get(0);
        int dot = 0;
        for (int row = -1; row < FLAG.length + 1; row++) {
            for (int col = -1; col < FLAG[0].length(); col++) {
                double w = col * 0.35 - age * 0.07;
                int x = 129 + col * 10 + (int) (Math.cos(w + row * 0.4) * 4);
                int y = 48 + row * 10 + (int) (Math.sin(w) * 6);
                boolean on = row >= 0 && row < FLAG.length && col >= 0 && FLAG[row].charAt(col) == '#';
                if (on) s.sprite(ball, x - ball.width / 2, y - ball.height / 2, 103, 533);
                else if ((dot++ & 1) == 0) s.dot(x, y, 164);
            }
        }
        String[] m = MESSAGES[age / 300 % MESSAGES.length];
        drawCentred(s, data.bigFont, m[0], 176, 1, 18);
        drawCentred(s, data.bigFont, m[1], 216, 1, 18);
        String[] lines = {soundOn ? "SOUND: ON" : "SOUND: OFF", musicOn ? "MUSIC: ON" : "MUSIC: OFF", "SCORES", "GAME FILES"};
        for (int i = 0; i < OPTION_Y.length; i++) {
            s.box(OPTION_X, OPTION_Y[i], OPTION_W, OPTION_H, 164);
            int w = Screen.textWidth(data.systemFont, lines[i], 1, 6);
            s.text(data.systemFont, lines[i], OPTION_X + (OPTION_W - w) / 2, OPTION_Y[i] + 12, 1, 6);
        }
        s.text(data.smallFont, "DX-Ball is copyright (C) 1996-98 by Michael P. Welch. This engine is unofficial.", 4, 462, 1, 4);
    }

    private static final int OPTION_X = 384;
    private static final int[] OPTION_Y = {276, 322, 368, 414};
    private static final int OPTION_W = 108;
    private static final int OPTION_H = 34;

    private static int option(int x, int y) {
        for (int i = 0; i < OPTION_Y.length; i++) {
            if (x >= OPTION_X && x < OPTION_X + OPTION_W && y >= OPTION_Y[i] - 4 && y < OPTION_Y[i] + OPTION_H + 4) {
                return i;
            }
        }
        return -1;
    }

    private void drawScores(Screen s) {
        s.picture(data.highScore);
        for (int i = 0; i < Scores.LINES; i++) {
            int y = 158 + i * 20;
            s.text(data.systemFont, scores.names[i], i == mark ? 8 : 15, y + 1, 1, 6);
            String n = Integer.toString(scores.points[i]);
            s.text(data.systemFont, n, 630 - Screen.textWidth(data.systemFont, n, 1, 6), y + 1, 1, 6);
            if (i == mark) s.box(5, y - 5, 630, 20, 70);
        }
    }
}
