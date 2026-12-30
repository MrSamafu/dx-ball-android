package io.github.mrsamafu.dxball.core;

import java.io.IOException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.zip.CRC32;

/** Reads small .7z archives, the form in which DX-Ball is often found: stored, LZMA or LZMA2, without a password. */
public final class SevenZip {
    /** The archive may be fine, but it needs a method that this class does not have. */
    public static final class UnsupportedException extends IOException {
        public UnsupportedException(String why) {
            super(why);
        }
    }

    private static final int MAX_UNPACKED = 64 << 20;
    private static final int MAX_ITEMS = 10000;
    private static final int COPY = 0;
    private static final int LZMA2 = 0x21;
    private static final int LZMA = 0x030101;

    /** Files that were packed together, one after the other. */
    private static final class Block {
        int method;
        byte[] properties = new byte[0];
        int from;
        int packed;
        int size;
        Integer crc;
        int[] sizes;
        Integer[] crcs;
    }

    private final byte[] all;
    private byte[] d;
    private int pos;

    private SevenZip(byte[] all) {
        this.all = all;
        d = all;
    }

    public static boolean isSevenZip(byte[] d) {
        return d.length > 32 && d[0] == '7' && d[1] == 'z' && (d[2] & 255) == 0xbc && (d[3] & 255) == 0xaf
                && d[4] == 0x27 && d[5] == 0x1c;
    }

    /** Every file of the archive, by its path inside. */
    public static Map<String, byte[]> read(byte[] archive) throws IOException {
        if (!isSevenZip(archive)) throw new IOException("not a 7z archive");
        try {
            return new SevenZip(archive).files();
        } catch (IndexOutOfBoundsException | NegativeArraySizeException e) {
            throw new IOException("damaged archive", e);
        }
    }

    private Map<String, byte[]> files() throws IOException {
        pos = 12;
        long offset = int64();
        long size = int64();
        int crc = int32();
        if (offset < 0 || size <= 0 || offset > all.length || size > all.length - 32 - offset) throw damaged();
        d = new byte[(int) size];
        System.arraycopy(all, 32 + (int) offset, d, 0, d.length);
        check(d, 0, d.length, crc);
        pos = 0;
        int type = next();
        for (int depth = 0; type == 0x17; depth++) {
            List<Block> b = streams();
            if (depth > 3 || b.size() != 1) throw damaged();
            d = unpack(b.get(0));
            pos = 0;
            type = next();
        }
        if (type != 1) throw damaged();

        List<Block> blocks = new ArrayList<>();
        Map<String, byte[]> out = new LinkedHashMap<>();
        for (int id; (id = next()) != 0; ) {
            if (id == 4) blocks = streams();
            else if (id == 5) return named(blocks);
            else throw new UnsupportedException("unknown part " + id);
        }
        return out;
    }

    private Map<String, byte[]> named(List<Block> blocks) throws IOException {
        int n = count();
        String[] names = new String[n];
        boolean[] empty = new boolean[n];
        for (int id; (id = next()) != 0; ) {
            int size = number();
            int after = pos + size;
            if (id == 0x0e) {
                empty = bits(n);
            } else if (id == 0x11) {
                if (next() != 0) throw new UnsupportedException("names elsewhere");
                for (int i = 0; i < n; i++) {
                    StringBuilder s = new StringBuilder();
                    for (int c; (c = next() | next() << 8) != 0; ) s.append((char) c);
                    names[i] = s.toString();
                }
            }
            pos = after;
        }
        Map<String, byte[]> out = new LinkedHashMap<>();
        int total = 0;
        int file = 0;
        for (Block b : blocks) {
            total += b.size;
            if (total < 0 || total > MAX_UNPACKED) throw new UnsupportedException("too large");
            byte[] data = unpack(b);
            int at = 0;
            for (int i = 0; i < b.sizes.length; i++) {
                while (empty[file]) file++;
                byte[] f = new byte[b.sizes[i]];
                System.arraycopy(data, at, f, 0, f.length);
                check(f, 0, f.length, b.crcs[i]);
                if (names[file] != null) out.put(names[file], f);
                at += f.length;
                file++;
            }
        }
        return out;
    }

    private byte[] unpack(Block b) throws IOException {
        if (b.size > MAX_UNPACKED) throw new UnsupportedException("too large");
        if (b.from < 0 || b.packed < 0 || b.packed > all.length - b.from) throw damaged();
        byte[] out;
        if (b.method == LZMA) {
            out = Lzma.lzma(all, b.from, b.packed, b.properties, b.size);
        } else if (b.method == LZMA2) {
            out = Lzma.lzma2(all, b.from, b.packed, b.size);
        } else if (b.method == COPY) {
            if (b.size > b.packed) throw damaged();
            out = new byte[b.size];
            System.arraycopy(all, b.from, out, 0, b.size);
        } else {
            throw new UnsupportedException("method " + Integer.toHexString(b.method));
        }
        check(out, 0, out.length, b.crc);
        return out;
    }

    // ---- the list of packed blocks ----

    private List<Block> streams() throws IOException {
        List<Block> blocks = new ArrayList<>();
        int[] packed = new int[0];
        int from = 0;
        boolean split = false;
        for (int id; (id = next()) != 0; ) {
            if (id == 6) {
                from = 32 + number();
                packed = new int[count()];
                for (int part; (part = next()) != 0; ) {
                    if (part == 9) for (int i = 0; i < packed.length; i++) packed[i] = number();
                    else if (part == 0x0a) digests(packed.length);
                    else throw damaged();
                }
            } else if (id == 7) {
                if (next() != 0x0b) throw damaged();
                int n = count();
                if (next() != 0) throw new UnsupportedException("blocks elsewhere");
                for (int i = 0; i < n; i++) blocks.add(block());
                if (next() != 0x0c) throw damaged();
                for (Block b : blocks) b.size = number();
                for (int part; (part = next()) != 0; ) {
                    if (part != 0x0a) throw damaged();
                    Integer[] crcs = digests(n);
                    for (int i = 0; i < n; i++) blocks.get(i).crc = crcs[i];
                }
            } else if (id == 8) {
                split(blocks);
                split = true;
            } else {
                throw damaged();
            }
        }
        if (packed.length != blocks.size()) throw damaged();
        for (int i = 0; i < packed.length; i++) {
            Block b = blocks.get(i);
            b.from = from;
            b.packed = packed[i];
            from += packed[i];
            if (!split) whole(b);
        }
        return blocks;
    }

    private static void whole(Block b) {
        b.sizes = new int[] {b.size};
        b.crcs = new Integer[] {b.crc};
    }

    private Block block() throws IOException {
        if (count() != 1) throw new UnsupportedException("several methods");
        int flags = next();
        if ((flags & 0xf0 & ~0x20) != 0) throw new UnsupportedException("several streams");
        Block b = new Block();
        for (int i = flags & 15; i > 0; i--) b.method = b.method << 8 | next();
        if ((flags & 0x20) != 0) {
            b.properties = new byte[count()];
            for (int i = 0; i < b.properties.length; i++) b.properties[i] = (byte) next();
        }
        return b;
    }

    private void split(List<Block> blocks) throws IOException {
        for (Block b : blocks) whole(b);
        int id = next();
        if (id == 0x0d) {
            for (Block b : blocks) {
                int n = count();
                if (n == 1) continue;
                b.sizes = new int[n];
                b.crcs = new Integer[n];
            }
            id = next();
        }
        for (Block b : blocks) {
            if (b.sizes.length < 2) continue;
            if (id != 9) throw damaged();
            int left = b.size;
            for (int i = 0; i < b.sizes.length - 1; i++) {
                b.sizes[i] = number();
                left -= b.sizes[i];
            }
            if (left < 0) throw damaged();
            b.sizes[b.sizes.length - 1] = left;
        }
        if (id == 9) id = next();
        for (; id != 0; id = next()) {
            if (id != 0x0a) throw damaged();
            int unknown = 0;
            for (Block b : blocks) for (Integer c : b.crcs) if (c == null) unknown++;
            Integer[] crcs = digests(unknown);
            int k = 0;
            for (Block b : blocks) {
                for (int i = 0; i < b.crcs.length; i++) if (b.crcs[i] == null) b.crcs[i] = crcs[k++];
            }
        }
    }

    private Integer[] digests(int n) throws IOException {
        boolean[] known = new boolean[n];
        if (next() != 0) java.util.Arrays.fill(known, true);
        else known = bits(n);
        Integer[] out = new Integer[n];
        for (int i = 0; i < n; i++) if (known[i]) out[i] = int32();
        return out;
    }

    // ---- small parts ----

    private boolean[] bits(int n) {
        boolean[] out = new boolean[n];
        int b = 0;
        for (int i = 0; i < n; i++) {
            if ((i & 7) == 0) b = next();
            out[i] = (b & 0x80 >> (i & 7)) != 0;
        }
        return out;
    }

    private int next() {
        return d[pos++] & 255;
    }

    private int int32() {
        return next() | next() << 8 | next() << 16 | next() << 24;
    }

    private long int64() {
        return int32() & 0xffffffffL | (long) int32() << 32;
    }

    /** A number whose first byte tells how many bytes follow. */
    private int number() throws IOException {
        int first = next();
        long v = 0;
        int i = 0;
        int mask = 0x80;
        for (; i < 8 && (first & mask) != 0; i++, mask >>= 1) v |= (long) next() << 8 * i;
        if (i < 8) v |= (long) (first & mask - 1) << 8 * i;
        if (v < 0 || v > Integer.MAX_VALUE - 64) throw damaged();
        return (int) v;
    }

    private int count() throws IOException {
        int n = number();
        if (n > MAX_ITEMS) throw new UnsupportedException("too many files");
        return n;
    }

    private static void check(byte[] b, int from, int length, Integer crc) throws IOException {
        if (crc == null) return;
        CRC32 c = new CRC32();
        c.update(b, from, length);
        if ((int) c.getValue() != crc) throw damaged();
    }

    private static IOException damaged() {
        return new IOException("damaged archive");
    }
}
