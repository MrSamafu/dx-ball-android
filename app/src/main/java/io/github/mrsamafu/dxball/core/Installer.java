package io.github.mrsamafu.dxball.core;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;
import java.util.zip.DataFormatException;
import java.util.zip.Inflater;

/**
 * Takes the files out of DX-Ball's own setup program, without running it.
 *
 * <p>It was made with the Wise installer: after the program come deflated files, one after the other, each followed by
 * its CRC-32. One of them is the setup script. For each file to install it holds where the packed file starts and ends,
 * a date, the full size, and the path to write.
 */
public final class Installer {
    /** Larger programs are not the DX-Ball installer, which is under 1 MB. */
    public static final int MAX_SIZE = 16 << 20;
    private static final int MAX_FILE = 4 << 20;
    private static final int MAX_TOTAL = 32 << 20;
    /** How far to look for the next packed file before giving up. */
    private static final int MAX_GAP = 512 << 10;
    /** A few bytes can look like a packed file by chance; the files of interest are longer. */
    private static final int MIN_FILE = 32;
    private static final int MAX_PATH_DISTANCE = 64;

    private static final class Packed {
        int length;
        byte[] data;
    }

    private Installer() {}

    public static boolean isProgram(byte[] d) {
        return d.length > 64 && d[0] == 'M' && d[1] == 'Z';
    }

    /** The files that the engine wants, by lower-case name. Empty when this is not an installer that we can read. */
    public static Map<String, byte[]> extract(byte[] d) {
        if (!isProgram(d)) return new HashMap<>();
        List<Packed> packed = unpack(d);
        for (Packed script : packed) {
            Map<String, byte[]> files = named(script.data, packed);
            if (files.containsKey("default.bds")) return files;
        }
        return new HashMap<>();
    }

    private static List<Packed> unpack(byte[] d) {
        List<Packed> out = new ArrayList<>();
        Inflater inflater = new Inflater(true);
        byte[] buf = new byte[16384];
        int total = 0;
        int from = 64;
        try {
            for (int at = from; at < d.length - 5 && at - from < MAX_GAP; ) {
                Packed p = unpackAt(d, at, inflater, buf);
                if (p == null) {
                    at++;
                    continue;
                }
                total += p.data.length;
                if (total > MAX_TOTAL) break;
                out.add(p);
                at += p.length;
                from = at;
            }
        } finally {
            inflater.end();
        }
        return out;
    }

    /** The packed file that starts here, or null when the data or its CRC say that there is none. */
    private static Packed unpackAt(byte[] d, int at, Inflater inflater, byte[] buf) {
        if ((d[at] >> 1 & 3) == 3) return null; // Not a block type of deflate.
        inflater.reset();
        inflater.setInput(d, at, d.length - at);
        ByteArrayOutputStream out = null;
        try {
            while (!inflater.finished()) {
                int n = inflater.inflate(buf);
                if (n == 0 && !inflater.finished()) return null;
                if (out == null) out = new ByteArrayOutputStream(Math.max(n, 64));
                out.write(buf, 0, n);
                if (out.size() > MAX_FILE) return null;
            }
        } catch (DataFormatException e) {
            return null;
        }
        int end = at + (int) inflater.getBytesRead();
        if (out.size() < MIN_FILE || end + 4 > d.length) return null;
        Packed p = new Packed();
        p.data = out.toByteArray();
        p.length = end + 4 - at;
        CRC32 crc = new CRC32();
        crc.update(p.data);
        return (int) crc.getValue() == int32(d, end) ? p : null;
    }

    /** Reads one unpacked file as if it were the setup script, and names the others from it. */
    private static Map<String, byte[]> named(byte[] script, List<Packed> packed) {
        Map<Long, Packed> bySizes = new HashMap<>();
        for (Packed p : packed) bySizes.put(sizes(p.length, p.data.length), p);
        Map<String, byte[]> out = new HashMap<>();
        for (int i = 0; i + 16 <= script.length; i++) {
            int length = int32(script, i + 4) - int32(script, i);
            if (length <= 0) continue;
            Packed p = bySizes.get(sizes(length, int32(script, i + 12)));
            if (p == null) continue;
            String name = path(script, i + 16);
            if (name != null && GameData.wants(name)) out.put(GameData.key(name), p.data);
        }
        return out;
    }

    private static long sizes(int packed, int full) {
        return (long) packed << 32 | full & 0xffffffffL;
    }

    /** The file name of the first path, such as "%MAINDIR%\Boing.wav", that starts soon after this place. */
    private static String path(byte[] d, int at) {
        int start = at;
        while (start < d.length && start - at < MAX_PATH_DISTANCE && d[start] != '%') start++;
        if (start >= d.length || d[start] != '%') return null;
        int end = start;
        int name = -1;
        for (; end < d.length && d[end] != 0; end++) {
            if (d[end] < ' ' || end - start > 260) return null;
            if (d[end] == '\\') name = end + 1;
        }
        if (name < 0 || name == end) return null;
        StringBuilder s = new StringBuilder();
        for (int i = name; i < end; i++) s.append((char) d[i]);
        return s.indexOf("/") >= 0 ? null : s.toString();
    }

    private static int int32(byte[] d, int i) {
        return d[i] & 255 | (d[i + 1] & 255) << 8 | (d[i + 2] & 255) << 16 | d[i + 3] << 24;
    }
}
