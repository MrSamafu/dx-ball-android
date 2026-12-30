package io.github.mrsamafu.dxball;

import android.media.AudioAttributes;
import android.media.AudioFormat;
import android.media.AudioTrack;
import android.os.Build;
import android.os.Process;
import io.github.mrsamafu.dxball.core.Mixer;

/** Feeds the mixer to the speaker from its own thread. */
final class SoundOutput {
    private static final int RATE = 44100;
    private static final int CHUNK = 441;

    final Mixer mixer = new Mixer(RATE);
    private volatile Thread thread;

    void start() {
        if (thread != null) return;
        Thread t = new Thread(new Runnable() {
            @Override public void run() {
                feed();
            }
        }, "sound");
        thread = t;
        t.start();
    }

    void stop() {
        thread = null;
        mixer.stop();
    }

    private void feed() {
        Process.setThreadPriority(Process.THREAD_PRIORITY_URGENT_AUDIO);
        AudioFormat format = new AudioFormat.Builder().setSampleRate(RATE)
                .setEncoding(AudioFormat.ENCODING_PCM_16BIT).setChannelMask(AudioFormat.CHANNEL_OUT_MONO).build();
        AudioAttributes use = new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build();
        int least = AudioTrack.getMinBufferSize(RATE, AudioFormat.CHANNEL_OUT_MONO, AudioFormat.ENCODING_PCM_16BIT);
        AudioTrack track;
        try {
            if (Build.VERSION.SDK_INT >= 26) {
                track = new AudioTrack.Builder().setAudioAttributes(use).setAudioFormat(format)
                        .setBufferSizeInBytes(Math.max(least, CHUNK * 4))
                        .setPerformanceMode(AudioTrack.PERFORMANCE_MODE_LOW_LATENCY).build();
            } else {
                track = new AudioTrack.Builder().setAudioAttributes(use).setAudioFormat(format)
                        .setBufferSizeInBytes(Math.max(least, CHUNK * 4)).build();
            }
            track.play();
        } catch (RuntimeException e) {
            return; // No sound device: the game goes on in silence.
        }
        short[] buf = new short[CHUNK];
        while (thread == Thread.currentThread()) {
            mixer.mix(buf);
            if (track.write(buf, 0, buf.length) < 0) break;
        }
        track.release();
    }
}
