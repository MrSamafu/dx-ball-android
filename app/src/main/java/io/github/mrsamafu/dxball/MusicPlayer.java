package io.github.mrsamafu.dxball;

import android.media.AudioAttributes;
import android.media.MediaPlayer;
import android.util.Log;
import io.github.mrsamafu.dxball.core.GameData;
import io.github.mrsamafu.dxball.core.MidiStream;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;

/** Plays the music of the player's copy, one piece after the other. Used from the main thread only. */
final class MusicPlayer {
    private final File cache;
    private final List<File> pieces = new ArrayList<>();
    private int next;
    private int failures;
    private MediaPlayer player;
    private boolean on;
    private boolean paused;

    MusicPlayer(File gameFiles, File cacheDir) {
        cache = new File(cacheDir, "music.mid");
        File[] list = gameFiles.listFiles();
        if (list != null) {
            for (File f : list) if (f.getName().toLowerCase(Locale.ROOT).endsWith(".mds")) pieces.add(f);
        }
        Collections.shuffle(pieces);
    }

    void set(boolean want) {
        on = want;
        failures = 0;
        if (!on) release();
        else if (player == null && !paused) play();
    }

    void pause() {
        paused = true;
        if (player != null) player.pause();
    }

    void resume() {
        paused = false;
        if (!on) return;
        if (player == null) play();
        else player.start();
    }

    private void play() {
        release();
        if (pieces.isEmpty() || failures >= pieces.size()) return;
        File piece = pieces.get(next++ % pieces.size());
        try {
            byte[] midi = MidiStream.toMidiFile(piece.getName(), GameData.read(piece));
            try (OutputStream out = new FileOutputStream(cache)) {
                out.write(midi);
            }
            MediaPlayer p = new MediaPlayer();
            player = p;
            p.setAudioAttributes(new AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME)
                    .setContentType(AudioAttributes.CONTENT_TYPE_MUSIC).build());
            p.setDataSource(cache.getPath());
            p.setVolume(0.5f, 0.5f);
            p.setOnCompletionListener(new MediaPlayer.OnCompletionListener() {
                @Override public void onCompletion(MediaPlayer m) {
                    play();
                }
            });
            p.setOnErrorListener(new MediaPlayer.OnErrorListener() {
                @Override public boolean onError(MediaPlayer m, int what, int extra) {
                    failures++;
                    play();
                    return true;
                }
            });
            p.prepare();
            p.start();
        } catch (IOException | IllegalStateException e) {
            Log.w("DXBall", "Cannot play " + piece.getName(), e);
            failures++;
            play();
        }
    }

    void release() {
        if (player != null) player.release();
        player = null;
    }
}
