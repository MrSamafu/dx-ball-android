package io.github.mrsamafu.dxball.core;

/** A mono sound read from a PCM WAV file. */
public final class Sound {
    public final int rate;
    public final short[] samples;

    private Sound(int rate, short[] samples) {
        this.rate = rate;
        this.samples = samples;
    }

    public static Sound readWav(String name, byte[] d) throws DataException {
        if (d.length < 12 || tag(d, 0) != 0x52494646 || tag(d, 8) != 0x57415645) {
            throw new DataException(name, "not a WAV file");
        }
        int rate = 0;
        int channels = 0;
        int bits = 0;
        int p = 12;
        while (p + 8 <= d.length) {
            int id = tag(d, p);
            int len = le32(d, p + 4);
            p += 8;
            if (len < 0 || len > d.length - p) len = d.length - p;
            if (id == 0x666D7420 && len >= 16) {
                if ((d[p] & 255) != 1) throw new DataException(name, "compressed WAV");
                channels = d[p + 2] & 255;
                rate = le32(d, p + 4);
                bits = d[p + 14] & 255;
            } else if (id == 0x64617461) {
                if (channels < 1 || rate < 1000 || rate > 192000 || (bits != 8 && bits != 16)) {
                    throw new DataException(name, "unknown WAV format");
                }
                int step = channels * bits / 8;
                short[] out = new short[len / step];
                for (int i = 0; i < out.length; i++) {
                    int q = p + i * step;
                    out[i] = bits == 8 ? (short) (((d[q] & 255) - 128) << 8)
                            : (short) ((d[q] & 255) | d[q + 1] << 8);
                }
                return new Sound(rate, out);
            }
            p += len + (len & 1);
        }
        throw new DataException(name, "no sound data");
    }

    private static int tag(byte[] d, int p) {
        return d[p] << 24 | (d[p + 1] & 255) << 16 | (d[p + 2] & 255) << 8 | (d[p + 3] & 255);
    }

    static int le32(byte[] d, int p) {
        return (d[p] & 255) | (d[p + 1] & 255) << 8 | (d[p + 2] & 255) << 16 | d[p + 3] << 24;
    }
}
