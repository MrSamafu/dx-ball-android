package io.github.mrsamafu.dxball.core;

/** Mixes the sounds that are playing into 16-bit mono. */
public final class Mixer {
    private static final int VOICES = 16;
    private final int rate;
    private final Sound[] sound = new Sound[VOICES];
    private final double[] at = new double[VOICES];
    private int next;

    public Mixer(int rate) {
        this.rate = rate;
    }

    public synchronized void play(Sound s) {
        if (s == null || s.samples.length == 0) return;
        int v = -1;
        for (int i = 0; i < VOICES; i++) {
            // The same sound twice in one mixing step would only be louder.
            if (sound[i] == s && at[i] == 0) return;
            if (sound[i] == null && v < 0) v = i;
        }
        if (v < 0) {
            v = next;
            next = (next + 1) % VOICES;
        }
        sound[v] = s;
        at[v] = 0;
    }

    public synchronized void stop() {
        for (int i = 0; i < VOICES; i++) sound[i] = null;
    }

    public synchronized void mix(short[] out) {
        for (int i = 0; i < out.length; i++) {
            double sum = 0;
            for (int v = 0; v < VOICES; v++) {
                Sound s = sound[v];
                if (s == null) continue;
                int p = (int) at[v];
                if (p >= s.samples.length) {
                    sound[v] = null;
                    continue;
                }
                int a = s.samples[p];
                int b = p + 1 < s.samples.length ? s.samples[p + 1] : 0;
                sum += a + (b - a) * (at[v] - p);
                at[v] += (double) s.rate / rate;
            }
            sum *= 0.6;
            out[i] = (short) Math.max(-32768, Math.min(32767, sum));
        }
    }
}
