package io.github.mrsamafu.dxball;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.ActivityNotFoundException;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.text.InputFilter;
import android.text.InputType;
import android.util.Log;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowInsets;
import android.view.WindowInsetsController;
import android.view.WindowManager;
import android.view.inputmethod.EditorInfo;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import io.github.mrsamafu.dxball.core.DataException;
import io.github.mrsamafu.dxball.core.Game;
import io.github.mrsamafu.dxball.core.GameData;
import io.github.mrsamafu.dxball.core.Host;
import io.github.mrsamafu.dxball.core.SevenZip;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.OutputStream;

/** Shows the import screen until the player has given a DX-Ball copy, then the game. */
public class MainActivity extends Activity implements Host {
    /** A page of another site where players can get DX-Ball. The player starts the download there. */
    private static final String DOWNLOAD_PAGE = "https://www.abandonware-france.org/telechargement/18855/";
    private static final int PICK_FOLDER = 1;
    private static final int PICK_FILE = 2;

    private final SoundOutput sound = new SoundOutput();
    private File gameFiles;
    private File scoreFile;
    private SharedPreferences prefs;
    private GameData data;
    private Game game;
    private GameView view;
    private MusicPlayer music;
    private DownloadPage web;
    private AlertDialog nameDialog;
    private boolean working;
    private boolean visible;

    @Override
    protected void onCreate(Bundle state) {
        super.onCreate(state);
        gameFiles = new File(getFilesDir(), "dxball");
        scoreFile = new File(getFilesDir(), "score.dat");
        prefs = getSharedPreferences("options", MODE_PRIVATE);
        if (Build.VERSION.SDK_INT >= 28) {
            WindowManager.LayoutParams lp = getWindow().getAttributes();
            lp.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES;
            getWindow().setAttributes(lp);
        }
        if (Build.VERSION.SDK_INT >= 33) {
            BackGesture.register(this);
        }
        if (!gameFiles.exists()) {
            showImport(null);
            return;
        }
        load(new Loader() {
            @Override public GameData load() throws IOException {
                return new GameData(gameFiles);
            }
        });
    }

    // ---- the player's copy ----

    private interface Loader {
        GameData load() throws IOException;
    }

    private void load(final Loader loader) {
        if (working) return;
        working = true;
        showText(getString(R.string.reading));
        new Thread(new Runnable() {
            @Override public void run() {
                GameData found = null;
                String problem = null;
                try {
                    found = loader.load();
                } catch (DataException e) {
                    problem = getString(R.string.bad_copy, e.file);
                    Log.w("DXBall", e);
                } catch (Download.FailedException e) {
                    problem = getString(R.string.download_failed);
                    Log.w("DXBall", e);
                } catch (SevenZip.UnsupportedException e) {
                    problem = getString(R.string.bad_archive);
                    Log.w("DXBall", e);
                } catch (IOException | RuntimeException | OutOfMemoryError e) {
                    problem = getString(R.string.cannot_read);
                    Log.w("DXBall", e);
                }
                loaded(found, problem);
            }
        }, "import").start();
    }

    private void loaded(final GameData found, final String problem) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                working = false;
                if (isDestroyed()) return;
                if (found != null) startGame(found);
                else showImport(problem);
            }
        });
    }

    /** Shows the site inside the app, so that what the player downloads there is imported at once. */
    private void openDownloadPage() {
        stopGame();
        fullScreen(false);
        final DownloadPage page;
        try {
            page = new DownloadPage(this, DOWNLOAD_PAGE, new DownloadPage.Listener() {
                // Both close the web view, which must not happen inside its own call.
                @Override public void onDownload(final String url, final String referer, final String userAgent) {
                    getWindow().getDecorView().post(new Runnable() {
                        @Override public void run() {
                            download(url, referer, userAgent);
                        }
                    });
                }

                @Override public void onCrash() {
                    getWindow().getDecorView().post(new Runnable() {
                        @Override public void run() {
                            if (web != null) showImport(getString(R.string.download_failed));
                        }
                    });
                }
            });
        } catch (RuntimeException e) {
            // Some phones have no web view, or one that is being updated.
            Log.w("DXBall", e);
            openBrowser();
            return;
        }
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setBackgroundColor(Color.BLACK);
        box.setFitsSystemWindows(true);
        LinearLayout bar = new LinearLayout(this);
        bar.setGravity(Gravity.CENTER_VERTICAL);
        bar.setPadding(dp(12), 0, dp(12), 0);
        TextView help = new TextView(this);
        help.setText(R.string.download_help);
        help.setTextSize(14);
        help.setTextColor(Color.WHITE);
        bar.addView(help, new LinearLayout.LayoutParams(0, -2, 1));
        addBarButton(bar, R.string.browser, new View.OnClickListener() {
            @Override public void onClick(View v) {
                openBrowser();
            }
        });
        addBarButton(bar, R.string.close, new View.OnClickListener() {
            @Override public void onClick(View v) {
                showImport(null);
            }
        });
        box.addView(bar, new LinearLayout.LayoutParams(-1, -2));
        box.addView(page, new LinearLayout.LayoutParams(-1, 0, 1));
        setContentView(box);
        web = page;
    }

    private void addBarButton(LinearLayout bar, int text, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setOnClickListener(action);
        bar.addView(b, new LinearLayout.LayoutParams(-2, -2));
    }

    private void download(final String url, final String referer, final String userAgent) {
        if (web == null) return;
        final Download.Cookies cookies = DownloadPage.cookies();
        final Importer importer = new Importer(getContentResolver(), gameFiles);
        load(new Loader() {
            @Override public GameData load() throws IOException {
                return importer.run(Download.open(url, referer, userAgent, cookies));
            }
        });
    }

    private void openBrowser() {
        showImport(null);
        try {
            startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(DOWNLOAD_PAGE)));
        } catch (ActivityNotFoundException e) {
            showImport(getString(R.string.no_browser, DOWNLOAD_PAGE));
        }
    }

    private void pick(boolean folder) {
        Intent i;
        if (folder) {
            i = new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE);
        } else {
            i = new Intent(Intent.ACTION_OPEN_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE).setType("*/*");
        }
        try {
            startActivityForResult(i, folder ? PICK_FOLDER : PICK_FILE);
        } catch (ActivityNotFoundException e) {
            showImport(getString(R.string.no_picker));
        }
    }

    @Override
    protected void onActivityResult(final int request, int result, Intent intent) {
        super.onActivityResult(request, result, intent);
        final Uri uri = result == RESULT_OK && intent != null ? intent.getData() : null;
        if (uri == null) return;
        final Importer importer = new Importer(getContentResolver(), gameFiles);
        load(new Loader() {
            @Override public GameData load() throws IOException {
                return importer.run(uri, request == PICK_FOLDER);
            }
        });
    }

    // ---- screens ----

    private void startGame(GameData d) {
        stopGame();
        data = d;
        byte[] saved = null;
        try {
            if (scoreFile.exists()) saved = GameData.read(scoreFile);
        } catch (IOException e) {
            Log.w("DXBall", e);
        }
        music = new MusicPlayer(gameFiles, getCacheDir());
        if (!visible) music.pause();
        game = new Game(d, this, saved, prefs.getBoolean("sound", true), prefs.getBoolean("music", true),
                System.nanoTime());
        view = new GameView(this, game);
        view.setKeepScreenOn(true);
        setContentView(view);
        view.requestFocus();
        fullScreen(true);
        if (visible) {
            sound.start();
            view.resume();
        }
    }

    private void stopGame() {
        if (view != null) view.pause();
        if (music != null) music.release();
        if (web != null) {
            web.stopLoading();
            ((ViewGroup) web.getParent()).removeView(web);
            web.destroy();
            web = null;
        }
        if (nameDialog != null) nameDialog.dismiss();
        sound.stop();
        view = null;
        music = null;
        nameDialog = null;
        game = null;
    }

    private LinearLayout page() {
        fullScreen(false);
        LinearLayout box = new LinearLayout(this);
        box.setOrientation(LinearLayout.VERTICAL);
        box.setGravity(Gravity.CENTER_HORIZONTAL);
        int pad = dp(24);
        box.setPadding(pad, pad, pad, pad);
        ScrollView scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setBackgroundColor(Color.BLACK);
        scroll.setFitsSystemWindows(true);
        scroll.addView(box);
        setContentView(scroll);
        return box;
    }

    private void showText(String text) {
        stopGame();
        LinearLayout box = page();
        box.setGravity(Gravity.CENTER);
        addText(box, text, 18, Color.WHITE);
    }

    private void showImport(String problem) {
        stopGame();
        LinearLayout box = page();
        addText(box, getString(R.string.app_name), 26, Color.WHITE);
        if (problem != null) addText(box, problem, 16, Color.rgb(255, 150, 120));
        addText(box, getString(R.string.import_help), 16, Color.LTGRAY);
        addButton(box, R.string.download, new View.OnClickListener() {
            @Override public void onClick(View v) {
                openDownloadPage();
            }
        });
        addButton(box, R.string.choose_file, new View.OnClickListener() {
            @Override public void onClick(View v) {
                pick(false);
            }
        });
        addButton(box, R.string.choose_folder, new View.OnClickListener() {
            @Override public void onClick(View v) {
                pick(true);
            }
        });
        if (gameFiles.exists() && data != null) {
            addButton(box, R.string.keep_copy, new View.OnClickListener() {
                @Override public void onClick(View v) {
                    startGame(data);
                }
            });
        }
        addText(box, getString(R.string.legal), 13, Color.GRAY);
    }

    private void addText(LinearLayout box, String text, int size, int colour) {
        TextView t = new TextView(this);
        t.setText(text);
        t.setTextSize(size);
        t.setTextColor(colour);
        t.setGravity(Gravity.CENTER);
        t.setPadding(0, dp(6), 0, dp(6));
        t.setMaxWidth(dp(560));
        box.addView(t, new LinearLayout.LayoutParams(-2, -2));
    }

    private void addButton(LinearLayout box, int text, View.OnClickListener action) {
        Button b = new Button(this);
        b.setText(text);
        b.setAllCaps(false);
        b.setTextSize(17);
        b.setOnClickListener(action);
        box.addView(b, new LinearLayout.LayoutParams(dp(400), -2));
    }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }

    @SuppressWarnings("deprecation")
    private void fullScreen(boolean on) {
        View decor = getWindow().getDecorView();
        if (Build.VERSION.SDK_INT >= 30) {
            WindowInsetsController c = decor.getWindowInsetsController();
            if (c == null) return;
            if (on) {
                c.setSystemBarsBehavior(WindowInsetsController.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
                c.hide(WindowInsets.Type.systemBars());
            } else {
                c.show(WindowInsets.Type.systemBars());
            }
        } else {
            decor.setSystemUiVisibility(!on ? 0 : View.SYSTEM_UI_FLAG_IMMERSIVE_STICKY
                    | View.SYSTEM_UI_FLAG_FULLSCREEN | View.SYSTEM_UI_FLAG_HIDE_NAVIGATION
                    | View.SYSTEM_UI_FLAG_LAYOUT_STABLE | View.SYSTEM_UI_FLAG_LAYOUT_FULLSCREEN
                    | View.SYSTEM_UI_FLAG_LAYOUT_HIDE_NAVIGATION);
        }
    }

    // ---- life cycle ----

    @Override
    public void onWindowFocusChanged(boolean focus) {
        super.onWindowFocusChanged(focus);
        if (focus && view != null) fullScreen(true);
    }

    @Override
    protected void onResume() {
        super.onResume();
        visible = true;
        if (view == null) return;
        sound.start();
        music.resume();
        view.resume();
    }

    @Override
    protected void onPause() {
        visible = false;
        if (view != null) {
            view.pause();
            music.pause();
            sound.stop();
            synchronized (game) {
                prefs.edit().putBoolean("sound", game.soundOn()).putBoolean("music", game.musicOn()).apply();
            }
        }
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        stopGame();
        super.onDestroy();
    }

    void back() {
        if (web != null) {
            if (web.canGoBack()) web.goBack();
            else showImport(null);
            return;
        }
        if (game == null) {
            if (!working && data != null) startGame(data);
            else finish();
            return;
        }
        synchronized (game) {
            game.back();
        }
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        back();
    }

    // ---- what the engine asks for; it calls from its own thread ----

    @Override
    public void sound(String name) {
        sound.mixer.play(data.sounds.get(name));
    }

    @Override
    public void music(final boolean on) {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                if (music != null) music.set(on);
            }
        });
    }

    @Override
    public void askName() {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                showNameDialog();
            }
        });
    }

    private void showNameDialog() {
        if (game == null || nameDialog != null || isFinishing()) return;
        final EditText edit = new EditText(this);
        edit.setSingleLine();
        edit.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_WORDS);
        edit.setImeOptions(EditorInfo.IME_FLAG_NO_EXTRACT_UI | EditorInfo.IME_ACTION_DONE);
        edit.setFilters(new InputFilter[] {new InputFilter.LengthFilter(28)});
        edit.setText(prefs.getString("name", ""));
        edit.selectAll();
        nameDialog = new AlertDialog.Builder(this).setTitle(R.string.your_name).setView(edit)
                .setPositiveButton(android.R.string.ok, null).create();
        nameDialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                nameDialog = null;
                if (game == null) return;
                String name = edit.getText().toString();
                prefs.edit().putString("name", name).apply();
                synchronized (game) {
                    game.nameEntered(name);
                }
                fullScreen(true);
            }
        });
        edit.setOnEditorActionListener(new TextView.OnEditorActionListener() {
            @Override public boolean onEditorAction(TextView v, int action, KeyEvent event) {
                if (nameDialog != null) nameDialog.dismiss();
                return true;
            }
        });
        nameDialog.show();
    }

    @Override
    public void saveScores(byte[] table) {
        try (OutputStream out = new FileOutputStream(scoreFile)) {
            out.write(table);
        } catch (IOException e) {
            Log.w("DXBall", e);
        }
    }

    @Override
    public void chooseFiles() {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                showImport(null);
            }
        });
    }

    @Override
    public void leave() {
        runOnUiThread(new Runnable() {
            @Override public void run() {
                finish();
            }
        });
    }
}
