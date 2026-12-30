package io.github.mrsamafu.dxball.core;

import static org.junit.Assert.assertArrayEquals;
import static org.junit.Assert.assertEquals;
import static org.junit.Assert.assertFalse;
import static org.junit.Assert.assertNotNull;
import static org.junit.Assert.assertTrue;
import static org.junit.Assert.fail;

import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.FileOutputStream;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import org.junit.Before;
import org.junit.Rule;
import org.junit.Test;
import org.junit.rules.TemporaryFolder;

/** Runs on made-up files, since the files of the game cannot be in the repository. */
public class EngineTest {
    @Rule public final TemporaryFolder folder = new TemporaryFolder();
    private final List<String> heard = new ArrayList<>();
    private final Host host = new Host() {
        @Override public void sound(String name) { heard.add(name); }
        @Override public void music(boolean on) {}
        @Override public void askName() {}
        @Override public void saveScores(byte[] table) {}
        @Override public void chooseFiles() {}
        @Override public void leave() {}
    };
    private byte[] boards;

    @Before
    public void files() throws Exception {
        boards = new byte[800];
        boards[0] = 1;
        boards[400] = 1;
        for (String n : new String[] {"Intro", "MAINMENU", "Highscor", "Mbbkgrnd"}) write(n + ".pcx", pcx(640, 480));
        write("Bigbolt.pcx", pcx(160, 480));
        write("Mball2.sbk", bank(Bricks.SPRITES_NEEDED, 9, 9));
        for (String n : new String[] {"Mainmenu", "Candy", "Chisel2", "Sfont", "Sysfont", "Thefont"}) {
            write(n + ".sbk", bank(60, 5, 7));
        }
    }

    private void write(String name, byte[] d) throws Exception {
        try (FileOutputStream o = new FileOutputStream(new File(folder.getRoot(), name))) {
            o.write(d);
        }
    }

    private static ByteBuffer le(int n) {
        return ByteBuffer.allocate(n).order(ByteOrder.LITTLE_ENDIAN);
    }

    private static byte[] pcx(int w, int h) {
        ByteArrayOutputStream o = new ByteArrayOutputStream();
        ByteBuffer head = le(128);
        head.put(0, (byte) 10).put(1, (byte) 5).put(2, (byte) 1).put(3, (byte) 8).put(65, (byte) 1);
        head.putShort(8, (short) (w - 1)).putShort(10, (short) (h - 1)).putShort(66, (short) w);
        o.write(head.array(), 0, 128);
        for (int y = 0; y < h; y++) {
            for (int x = 0; x < w; x += 40) {
                o.write(0xC0 | 40);
                o.write(200);
            }
        }
        o.write(12);
        for (int i = 0; i < 768; i++) o.write(i);
        return o.toByteArray();
    }

    private static byte[] bank(int n, int w, int h) {
        ByteBuffer b = le(4 + n * (13 + w * h));
        b.putInt(n);
        for (int i = 0; i < n; i++) {
            b.putInt(w).putInt(h).put((byte) (i + 48)).putInt(-1);
            for (int k = 0; k < w * h; k++) b.put((byte) (k / w + 1));
        }
        return b.array();
    }

    private Play play() throws Exception {
        write("Default.bds", boards);
        Play p = new Play(new GameData(folder.getRoot()), host, new Random(3), 0);
        for (int i = 0; i < 40; i++) p.step();
        return p;
    }

    private static int cell(int row, int col) {
        return row * 20 + col;
    }

    /** Sends a ball straight at a cell from below. */
    private static void shootAt(Play p, int row, int col) {
        Play.Ball b = p.balls.get(0);
        b.held = -1;
        b.x = Play.LEFT + col * Play.CELL_W + 10;
        b.y = Play.TOP + (row + 1) * Play.CELL_H + 6;
        b.vx = 1;
        b.vy = -4;
        for (int i = 0; i < 3; i++) p.step();
    }

    @Test
    public void readsPicturesAndSprites() throws Exception {
        Picture p = Picture.readPcx("x", pcx(640, 480));
        assertEquals(640 * 480, p.pixels.length);
        assertEquals((byte) 200, p.pixels[1234]);
        assertEquals(0x030405, p.palette[1]);
        SpriteBank b = SpriteBank.read("x", bank(3, 4, 5));
        assertEquals(3, b.size());
        assertEquals("the file holds the bottom row first", 5, b.get(0).pixels[0]);
        assertNotNull(b.glyph('1'));
    }

    @Test
    public void damagedFilesAreRefused() {
        Random r = new Random(5);
        byte[][] good = {pcx(80, 20), bank(4, 6, 6), wav(), mids()};
        for (int round = 0; round < 4000; round++) {
            int kind = round % 4;
            byte[] d = java.util.Arrays.copyOf(good[kind], r.nextInt(good[kind].length + 1));
            for (int i = 0; i < 3 && d.length > 0; i++) d[r.nextInt(Math.min(d.length, 150))] = (byte) r.nextInt();
            try {
                if (kind == 0) Picture.readPcx("x", d);
                else if (kind == 1) SpriteBank.read("x", d);
                else if (kind == 2) Sound.readWav("x", d);
                else MidiStream.toMidiFile("x", d);
            } catch (DataException expected) {
                // The only failure allowed.
            }
        }
    }

    @Test
    public void namesTheMissingFile() throws Exception {
        try {
            new GameData(folder.getRoot());
            fail();
        } catch (DataException e) {
            assertEquals("default.bds", e.file);
        }
    }

    private static byte[] wav() {
        ByteBuffer b = le(48);
        b.put("RIFF".getBytes()).putInt(40).put("WAVEfmt ".getBytes()).putInt(16);
        b.putShort((short) 1).putShort((short) 1).putInt(8000).putInt(8000).putShort((short) 1).putShort((short) 8);
        b.put("data".getBytes()).putInt(4).put(new byte[] {(byte) 128, (byte) 255, 0, (byte) 128});
        return b.array();
    }

    private static byte[] deflated(byte[] d) {
        java.util.zip.Deflater z = new java.util.zip.Deflater(9, true);
        z.setInput(d);
        z.finish();
        byte[] buf = new byte[d.length + 100];
        int n = z.deflate(buf);
        z.end();
        java.util.zip.CRC32 crc = new java.util.zip.CRC32();
        crc.update(d);
        return le(n + 4).put(buf, 0, n).putInt((int) crc.getValue()).array();
    }

    /** A made-up setup program with the layout that Installer describes. */
    private static byte[] installer(String[] paths, byte[][] files) {
        ByteBuffer script = le(4000);
        ByteBuffer body = le(100000);
        script.put(new byte[40]);
        for (int i = 0; i < files.length; i++) {
            byte[] z = deflated(files[i]);
            script.putInt(body.position()).putInt(body.position() + z.length).putInt(0x6d5b2590);
            script.putInt(files[i].length).put(new byte[24]).put(paths[i].getBytes()).put(new byte[6]);
            body.put(z);
        }
        byte[] s = deflated(java.util.Arrays.copyOf(script.array(), script.position()));
        ByteBuffer out = le(500 + s.length + body.position());
        out.put((byte) 'M').put((byte) 'Z').position(500);
        return out.put(s).put(body.array(), 0, body.position()).array();
    }

    @Test
    public void takesFilesOutOfTheInstaller() {
        byte[] boards = new byte[800];
        for (int i = 0; i < 800; i++) boards[i] = (byte) (i * 7 % 22);
        byte[] exe = installer(new String[] {"%MAINDIR%\\Default.bds", "%MAINDIR%\\Boing.wav", "%MAINDIR%\\Readme.txt"},
                new byte[][] {boards, wav(), new byte[90]});
        java.util.Map<String, byte[]> got = Installer.extract(exe);
        assertEquals(2, got.size());
        assertArrayEquals(boards, got.get("default.bds"));
        assertArrayEquals(wav(), got.get("boing.wav"));

        Random r = new Random(9);
        for (int i = 0; i < 300; i++) {
            byte[] bad = java.util.Arrays.copyOf(exe, 100 + r.nextInt(exe.length - 100));
            for (int k = 0; k < 4; k++) bad[2 + r.nextInt(bad.length - 2)] = (byte) r.nextInt();
            byte[] b = Installer.extract(bad).get("default.bds");
            if (b != null) assertArrayEquals(boards, b);
        }
        assertTrue(Installer.extract(new byte[0]).isEmpty());
    }

    /** Made with 7-Zip from two made-up text files: one archive with LZMA, one with LZMA2. */
    private static final String[] ARCHIVES = {
        "N3q8ryccAARqKDgvjgEAAAAAAAAiAAAAAAAAAOvdvtwANhpKHwigJgNNBp3v7YrmenW7INgAxE4hmDi6LkZ/1akdWUEQhptGnyg8"
            + "ZSmx3NnbNqsazu9DcpXP1JcyYjE7HcoV38zIjueUD2SxEBwBpuplYUoYcmOpIoNjueSwrfLFOha6STIfc+2nIcZBkQ14klyaN9/K"
            + "UGKLY7f1cYrlso3+ntPRH0477GV1/xpohdFzA/Mu0o1f8vruVz2f3i9cidseCEzmT6Pmvp6M/POBdQLvd74PIKAqEWbKbfNZ2M7t"
            + "4i6UjupySbsufqfqNT8Vg3QXb4fJzRdWZFL8YZOQrGGed2i7fVSNGrfuIqvEWzkENQWrOkNiVBLyY5dejl9t7deboQpXULQpghzH"
            + "B1kPlE52oLod62+0sAAAgTMHrg/VOF+jecZm2o4cYVMb/XIbU99njIZjrFkuHRmyiqwn8JGNdgaTPURoKXSw1Vl0MndZuoUSdMmb"
            + "z59ftuySAb/wIA942bm1sElW86QxxcU8aPBgAX4NG0iTEKUQ8S2V4A8dF22zSX0zt+yhAxwAABcGgRkBCXUABwsBAAEjAwEBBV0A"
            + "EAAADICaCgGl8w8+AAA=",
        "N3q8ryccAATq51lqbQEAAAAAAAAhAAAAAAAAAGK8sNvgFDMBGF0ANhpKHwigJgNNBp3v7YrmenW7INgAxE4hmDi6LkZ/1akdWUEQ"
            + "hptGnyg8ZSmx3NnbNqsazu9DcpXP1JcyYjE7HcoV38zIjueUD2SxEBwBpuplYUoYcmOpIoNjueSwrfLFOha6STIfc+2nIcZBkQ14"
            + "klyaN9/KUGKLY7f1cYrlso3+ntPRH0477GV1/xpohdFzA/Mu0o1f8vruVz2f3i9cidseCEzmT6Pmvp6M/POBdQLvd74PIKAqEWbK"
            + "bfNZ2M7t4i6UjupySbsufqfqNT8Vg3QXb4fJzRdWZFL8YZOQrGGed2i7fVSNGrfuIqvEWzkENQWrOkNiVBLyY5dejl9t7deboQpX"
            + "ULQpghzHB1kPlE52oLod62+0sAAAAIEzB64P1TiHWRck0/6zcCIIy/wDXki6hue0d61JlSl1raYuRq/xrqOY656db9RKODr/vSoC"
            + "eOCEutuHp09ayWKu51eJa6pfRrcAABcGgSABCU0ABwsBAAEjAwEBBV0AEAAADF4KASffOqMAAA==",
    };

    @Test
    public void readsSevenZipArchives() throws Exception {
        StringBuilder one = new StringBuilder();
        for (int i = 0; i < 200; i++) one.append("line ").append(i * i % 97).append(" of a made-up file\n");
        Random r = new Random(4);
        for (String a : ARCHIVES) {
            byte[] archive = java.util.Base64.getDecoder().decode(a);
            java.util.Map<String, byte[]> got = SevenZip.read(archive);
            assertEquals(one.toString(), new String(got.get("a/one.txt"), "US-ASCII"));
            assertEquals("second", new String(got.get("a/two.txt"), "US-ASCII"));
            for (int i = 0; i < 500; i++) {
                byte[] bad = java.util.Arrays.copyOf(archive, 1 + r.nextInt(archive.length));
                bad[r.nextInt(bad.length)] ^= 1 << r.nextInt(8);
                try {
                    SevenZip.read(bad);
                } catch (java.io.IOException expected) {
                    // Refused, which is right. Anything else would crash the import.
                }
            }
        }
    }

    @Test
    public void readsAndMixesSounds() throws Exception {
        Sound s = Sound.readWav("x", wav());
        assertArrayEquals(new short[] {0, 32512, -32768, 0}, s.samples);
        Mixer m = new Mixer(8000);
        m.play(s);
        short[] out = new short[6];
        m.mix(out);
        assertTrue(out[1] > 10000 && out[2] < -10000);
        assertEquals(0, out[5]);
    }

    private static byte[] mids() {
        ByteBuffer b = le(84);
        b.put("RIFF".getBytes()).putInt(76).put("MIDSfmt ".getBytes()).putInt(12).putInt(96).putInt(64).putInt(1);
        b.put("data".getBytes()).putInt(44).putInt(1).putInt(0).putInt(32);
        b.putInt(0).putInt(0x01000000 | 500000);
        b.putInt(0).putInt(0x00643C90);
        b.putInt(96).putInt(0x00003C90);
        b.putInt(0).putInt(0x000005C1);
        return b.array();
    }

    @Test
    public void turnsMusicIntoMidi() throws Exception {
        byte[] midi = MidiStream.toMidiFile("x", mids());
        javax.sound.midi.Sequence q = javax.sound.midi.MidiSystem.getSequence(new ByteArrayInputStream(midi));
        assertEquals(96, q.getResolution());
        assertEquals(5, q.getTracks()[0].size());
        assertEquals(500000, q.getMicrosecondLength());
    }

    @Test
    public void paddleSendsTheBallByWhereItLands() {
        assertEquals(1, Bounce.x(4, Bounce.zone(4, 73), false));
        assertEquals(3, Bounce.x(4, Bounce.zone(16, 73), false));
        assertEquals(-2, Bounce.x(4, Bounce.zone(-16, 73), true));
        assertEquals(4, Bounce.x(4, Bounce.zone(27, 73), false));
        assertEquals(-5, Bounce.x(4, Bounce.zone(-35, 73), true));
        assertEquals(2, Bounce.y(4, Bounce.zone(-35, 73)));
    }

    @Test
    public void bricksWearDown() throws Exception {
        boards[cell(5, 5)] = 3;
        boards[cell(5, 10)] = 21;
        boards[cell(5, 15)] = 7;
        Play p = play();
        shootAt(p, 5, 5);
        assertEquals(4, p.grid[cell(5, 5)]);
        shootAt(p, 5, 5);
        shootAt(p, 5, 5);
        assertEquals(0, p.grid[cell(5, 5)]);
        assertEquals(30, p.score);
        shootAt(p, 5, 10);
        assertEquals(Bricks.SOLID, p.grid[cell(5, 10)]);
        shootAt(p, 5, 10);
        assertEquals(Bricks.SOLID, p.grid[cell(5, 10)]);
        shootAt(p, 5, 15);
        assertEquals(Bricks.FOUND, p.grid[cell(5, 15)]);
        assertEquals(50, p.score);
    }

    @Test
    public void blastsSpreadToNeighboursAndChain() throws Exception {
        for (int c = 3; c < 9; c++) boards[cell(5, c)] = 9;
        boards[cell(5, 5)] = 8;
        boards[cell(5, 6)] = 8;
        Play p = play();
        shootAt(p, 5, 5);
        for (int i = 0; i < 8; i++) p.step();
        assertEquals("out of reach", 9, p.grid[cell(5, 3)]);
        assertEquals("out of reach", 9, p.grid[cell(5, 8)]);
        for (int c = 4; c < 8; c++) assertEquals(0, p.grid[cell(5, c)]);
        assertEquals(10 + 4 * 4, p.score);
    }

    @Test
    public void everyBonusWorks() throws Exception {
        for (int c = 0; c < 20; c++) boards[cell(3, c)] = (byte) (c + 1);
        for (int kind = 0; kind <= Play.SMALL_BALL; kind++) {
            Play p = play();
            p.click();
            p.apply(kind);
            Preview.auto(p, 600, null);
        }
        Play p = play();
        p.apply(Play.EXPAND);
        assertEquals(146, p.paddleWidth());
        p.apply(Play.SUPER_SHRINK);
        assertEquals(36, p.paddleWidth());
        p.apply(Play.SPLIT);
        assertEquals(2, p.balls.size());
        p.apply(Play.KILL);
        assertEquals(Play.Phase.DYING, p.phase);
    }

    @Test
    public void lightningTakesTheLastBrick() throws Exception {
        Play p = play();
        for (int i = 0; i < 60 * 59; i++) p.step();
        assertEquals(1, p.grid[0]);
        for (int i = 0; i < 200; i++) p.step();
        assertTrue(heard.contains("thudclap.wav"));
        assertEquals(1, p.board);
    }

    @Test
    public void losingEveryPaddleEndsInTheScoreTable() throws Exception {
        write("Default.bds", boards);
        Game g = new Game(new GameData(folder.getRoot()), host, null, true, false, 1);
        Screen s = new Screen();
        g.click(0, 0);
        for (int i = 0; i < 12; i++) g.step();
        g.click(0, 0);
        for (int i = 0; i < 60; i++) g.step();
        g.click(0, 0);
        for (int i = 0; i < 40; i++) g.step();
        assertTrue(g.playing());
        g.pointer(320);
        Scores table = new Scores(null);
        assertFalse(table.enters(0));
        table.add("\u00c9lo\u00efse", 50);
        table.add("Bob", 70);
        Scores again = new Scores(table.toBytes());
        assertEquals("Bob", again.names[0]);
        assertEquals("Eloise", again.names[1]);
        assertEquals(50, again.points[1]);
        for (int i = 0; i < 6000; i++) {
            if (i % 30 == 0) {
                g.click(0, 0);
                g.pointer(20);
            }
            g.step();
            if (i % 50 == 0) g.draw(s);
            g.nameEntered("x");
        }
        assertTrue(heard.contains("byeball.wav") && heard.contains("padexplo.wav"));
    }
}
