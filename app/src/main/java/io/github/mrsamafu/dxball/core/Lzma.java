package io.github.mrsamafu.dxball.core;

import java.io.IOException;
import java.util.Arrays;

/** Unpacks LZMA and LZMA2 data, the two methods of ordinary .7z archives, from one array into another. */
final class Lzma {
    private static final int STATES = 12;
    private static final int LENGTHS = 2 + 16 * 8 + 16 * 8 + 256;

    private final byte[] in;
    private int pos;
    private int end;
    private final byte[] out;
    private int done;
    /** Where the dictionary starts: nothing before it may be copied. */
    private int base;

    private int range;
    private int code;

    private int lc;
    private int lp;
    private int pb;
    private int state;
    private int rep0;
    private int rep1;
    private int rep2;
    private int rep3;
    private final short[] isMatch = new short[STATES * 16];
    private final short[] isRep = new short[STATES];
    private final short[] isRep0 = new short[STATES];
    private final short[] isRep1 = new short[STATES];
    private final short[] isRep2 = new short[STATES];
    private final short[] isRep0Long = new short[STATES * 16];
    private final short[] slots = new short[4 * 64];
    private final short[] special = new short[128];
    private final short[] align = new short[16];
    private final short[] matchLength = new short[LENGTHS];
    private final short[] repLength = new short[LENGTHS];
    private short[] literals;

    private Lzma(byte[] in, int from, int length, int size) {
        this.in = in;
        pos = from;
        end = from + length;
        out = new byte[size];
    }

    static byte[] lzma(byte[] in, int from, int length, byte[] properties, int size) throws IOException {
        if (properties.length < 5) throw damaged();
        Lzma z = new Lzma(in, from, length, size);
        z.properties(properties[0] & 255);
        z.reset();
        z.startRange();
        z.run(size);
        return z.out;
    }

    static byte[] lzma2(byte[] in, int from, int length, int size) throws IOException {
        Lzma z = new Lzma(in, from, length, size);
        while (z.done < size) {
            int control = z.next();
            if (control == 0) throw damaged();
            if (control == 1) z.base = z.done;
            if (control < 0x80) {
                if (control > 2) throw damaged();
                int n = (z.next() << 8 | z.next()) + 1;
                if (n > z.end - z.pos || n > size - z.done) throw damaged();
                System.arraycopy(in, z.pos, z.out, z.done, n);
                z.pos += n;
                z.done += n;
                continue;
            }
            int n = ((control & 31) << 16 | z.next() << 8 | z.next()) + 1;
            int packed = (z.next() << 8 | z.next()) + 1;
            int reset = control >> 5 & 3;
            if (reset == 3) z.base = z.done;
            if (reset >= 2) z.properties(z.next());
            if (z.literals == null || n > size - z.done || packed > z.end - z.pos) throw damaged();
            if (reset >= 1) z.reset();
            int all = z.end;
            z.end = z.pos + packed;
            int after = z.end;
            z.startRange();
            z.run(z.done + n);
            z.pos = after;
            z.end = all;
        }
        return z.out;
    }

    private static IOException damaged() {
        return new IOException("damaged archive");
    }

    private int next() throws IOException {
        if (pos >= end) throw damaged();
        return in[pos++] & 255;
    }

    private void properties(int p) throws IOException {
        if (p >= 9 * 5 * 5) throw damaged();
        lc = p % 9;
        lp = p / 9 % 5;
        pb = p / 45;
        literals = new short[0x300 << lc + lp];
    }

    private void reset() {
        state = rep0 = rep1 = rep2 = rep3 = 0;
        short[][] all = {isMatch, isRep, isRep0, isRep1, isRep2, isRep0Long, slots, special, align, matchLength,
            repLength, literals};
        for (short[] a : all) Arrays.fill(a, (short) 1024);
    }

    private void startRange() throws IOException {
        next();
        range = -1;
        code = 0;
        for (int i = 0; i < 4; i++) code = code << 8 | next();
    }

    private int bit(short[] probs, int i) throws IOException {
        int p = probs[i];
        int bound = (range >>> 11) * p;
        int b;
        if (Integer.compareUnsigned(code, bound) < 0) {
            range = bound;
            probs[i] = (short) (p + (2048 - p >> 5));
            b = 0;
        } else {
            range -= bound;
            code -= bound;
            probs[i] = (short) (p - (p >> 5));
            b = 1;
        }
        normalize();
        return b;
    }

    private void normalize() throws IOException {
        if ((range & 0xff000000) != 0) return;
        range <<= 8;
        code = code << 8 | next();
    }

    private int tree(short[] probs, int from, int bits) throws IOException {
        int m = 1;
        for (int i = 0; i < bits; i++) m = m << 1 | bit(probs, from + m);
        return m - (1 << bits);
    }

    private int reverseTree(short[] probs, int from, int bits) throws IOException {
        int m = 1;
        int v = 0;
        for (int i = 0; i < bits; i++) {
            int b = bit(probs, from + m);
            m = m << 1 | b;
            v |= b << i;
        }
        return v;
    }

    private int length(short[] probs, int posState) throws IOException {
        if (bit(probs, 0) == 0) return tree(probs, 2 + posState * 8, 3);
        if (bit(probs, 1) == 0) return 8 + tree(probs, 2 + 128 + posState * 8, 3);
        return 16 + tree(probs, 2 + 256, 8);
    }

    private void literal() throws IOException {
        int before = done > base ? out[done - 1] & 255 : 0;
        int from = 0x300 * (((done - base & (1 << lp) - 1) << lc) + (before >> 8 - lc));
        int m = 1;
        if (state >= 7) {
            int match = out[done - rep0 - 1] & 255;
            while (m < 256) {
                int guess = match >> 7 & 1;
                match <<= 1;
                int b = bit(literals, from + (1 + guess << 8) + m);
                m = m << 1 | b;
                if (b != guess) break;
            }
        }
        while (m < 256) m = m << 1 | bit(literals, from + m);
        out[done++] = (byte) m;
        state = state < 4 ? 0 : state < 10 ? state - 3 : state - 6;
    }

    private int distance(int length) throws IOException {
        int slot = tree(slots, Math.min(length, 3) * 64, 6);
        if (slot < 4) return slot;
        int bits = (slot >> 1) - 1;
        int d = (2 | slot & 1) << bits;
        if (slot < 14) return d + reverseTree(special, d - slot, bits);
        int direct = 0;
        for (int i = 4; i < bits; i++) {
            range >>>= 1;
            direct <<= 1;
            if (Integer.compareUnsigned(code, range) >= 0) {
                code -= range;
                direct |= 1;
            }
            normalize();
        }
        return d + (direct << 4) + reverseTree(align, 0, 4);
    }

    private void run(int until) throws IOException {
        while (done < until) {
            int posState = done - base & (1 << pb) - 1;
            if (bit(isMatch, state * 16 + posState) == 0) {
                literal();
                continue;
            }
            int n;
            if (bit(isRep, state) == 0) {
                rep3 = rep2;
                rep2 = rep1;
                rep1 = rep0;
                n = length(matchLength, posState);
                state = state < 7 ? 7 : 10;
                rep0 = distance(n);
            } else {
                if (bit(isRep0, state) == 0) {
                    if (bit(isRep0Long, state * 16 + posState) == 0) {
                        state = state < 7 ? 9 : 11;
                        copy(1, until);
                        continue;
                    }
                } else {
                    int d;
                    if (bit(isRep1, state) == 0) {
                        d = rep1;
                    } else {
                        if (bit(isRep2, state) == 0) {
                            d = rep2;
                        } else {
                            d = rep3;
                            rep3 = rep2;
                        }
                        rep2 = rep1;
                    }
                    rep1 = rep0;
                    rep0 = d;
                }
                n = length(repLength, posState);
                state = state < 7 ? 8 : 11;
            }
            copy(n + 2, until);
        }
    }

    private void copy(int n, int until) throws IOException {
        // A negative distance is an end mark, or more than any array holds.
        if (rep0 < 0 || rep0 >= done - base || n > until - done) throw damaged();
        for (int i = 0; i < n; i++, done++) out[done] = out[done - rep0 - 1];
    }
}
