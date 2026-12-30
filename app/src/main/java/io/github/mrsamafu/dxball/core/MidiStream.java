package io.github.mrsamafu.dxball.core;

import java.io.ByteArrayOutputStream;

/**
 * Turns an MDS file (RIFF "MIDS", the MIDI stream format of Windows) into a standard MIDI file, which Android can play.
 * The "fmt " chunk holds the time format, the buffer size and flags. The "data" chunk holds a block count, then for
 * each block its start time, its byte length and its events: delta time, stream id (absent when flag 1 is set), event.
 */
public final class MidiStream {
    private MidiStream() {}

    public static byte[] toMidiFile(String name, byte[] d) throws DataException {
        if (d.length < 12 || d[0] != 'R' || d[1] != 'I' || d[8] != 'M' || d[9] != 'I' || d[10] != 'D' || d[11] != 'S') {
            throw new DataException(name, "not a MIDI stream");
        }
        int division = 0;
        int flags = 0;
        int p = 12;
        while (p + 8 <= d.length) {
            boolean fmt = d[p] == 'f' && d[p + 1] == 'm';
            boolean data = d[p] == 'd' && d[p + 1] == 'a';
            int len = Sound.le32(d, p + 4);
            p += 8;
            if (len < 0 || len > d.length - p) len = d.length - p;
            if (fmt && len >= 12) {
                division = Sound.le32(d, p);
                flags = Sound.le32(d, p + 8);
            } else if (data) {
                if (division <= 0 || division > 0x7FFF) throw new DataException(name, "unknown time format");
                return convert(d, p, p + len, division, (flags & 1) != 0);
            }
            p += len + (len & 1);
        }
        throw new DataException(name, "no music data");
    }

    private static byte[] convert(byte[] d, int p, int end, int division, boolean noStreamId) {
        ByteArrayOutputStream t = new ByteArrayOutputStream(d.length);
        int blocks = p + 4 <= end ? Sound.le32(d, p) : 0;
        p += 4;
        int step = noStreamId ? 8 : 12;
        int pending = 0;
        for (int b = 0; b < blocks && p + 8 <= end; b++) {
            int len = Sound.le32(d, p + 4);
            p += 8;
            int stop = len < 0 || len > end - p ? end : p + len;
            while (p + step <= stop) {
                pending += Sound.le32(d, p);
                int e = Sound.le32(d, p + step - 4);
                p += step;
                int kind = e >>> 24;
                if ((kind & 0x80) != 0) { // long event: skip its padded data
                    p += ((e & 0xFFFFFF) + 3) & ~3;
                } else if (kind == 1) { // tempo
                    varLen(t, pending);
                    pending = 0;
                    t.write(0xFF);
                    t.write(0x51);
                    t.write(3);
                    t.write(e >> 16);
                    t.write(e >> 8);
                    t.write(e);
                } else if (kind == 0) {
                    int status = e & 0xFF;
                    if (status < 0x80 || status >= 0xF0) continue;
                    varLen(t, pending);
                    pending = 0;
                    t.write(status);
                    t.write(e >> 8 & 0x7F);
                    int top = status & 0xF0;
                    if (top != 0xC0 && top != 0xD0) t.write(e >> 16 & 0x7F);
                }
            }
            p = stop;
        }
        varLen(t, pending);
        t.write(0xFF);
        t.write(0x2F);
        t.write(0);
        byte[] track = t.toByteArray();
        ByteArrayOutputStream o = new ByteArrayOutputStream(track.length + 22);
        be(o, 0x4D546864, 4);
        be(o, 6, 4);
        be(o, 0, 2);
        be(o, 1, 2);
        be(o, division, 2);
        be(o, 0x4D54726B, 4);
        be(o, track.length, 4);
        o.write(track, 0, track.length);
        return o.toByteArray();
    }

    private static void be(ByteArrayOutputStream o, int v, int bytes) {
        for (int i = bytes - 1; i >= 0; i--) o.write(v >> (8 * i));
    }

    private static void varLen(ByteArrayOutputStream o, int v) {
        for (int s = 21; s > 0; s -= 7) if (v >>> s != 0) o.write(v >>> s & 0x7F | 0x80);
        o.write(v & 0x7F);
    }
}
