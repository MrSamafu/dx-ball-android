package io.github.mrsamafu.dxball;

import android.annotation.SuppressLint;
import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Rect;
import android.os.Build;
import android.os.Handler;
import android.os.HandlerThread;
import android.view.Choreographer;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.Surface;
import android.view.SurfaceHolder;
import android.view.SurfaceView;
import io.github.mrsamafu.dxball.core.Game;
import io.github.mrsamafu.dxball.core.Screen;

/** Runs the game at 60 frames per second and turns touches into the mouse that DX-Ball expects. */
@SuppressLint("ViewConstructor")
final class GameView extends SurfaceView implements SurfaceHolder.Callback, Choreographer.FrameCallback {
    private static final double STEP = 1e9 / 60;
    private static final int TAP_MS = 220;
    /** How far the paddle goes for a finger that moves one screen pixel of the game. */
    private static final float REACH = 1.4f;

    private final Game game;
    private final Screen screen = new Screen();
    private final int[] rgb = new int[Screen.WIDTH * Screen.HEIGHT];
    private final Bitmap bitmap = Bitmap.createBitmap(Screen.WIDTH, Screen.HEIGHT, Bitmap.Config.ARGB_8888);
    private final Paint paint = new Paint(Paint.FILTER_BITMAP_FLAG);
    private final Rect place = new Rect(0, 0, Screen.WIDTH, Screen.HEIGHT);

    private HandlerThread thread;
    private Handler handler;
    private boolean ready;
    private boolean resumed;
    private volatile boolean looping;
    private long last;
    private double owed;

    // Touch state, guarded by the game's lock.
    private int finger = -1;
    private float lastX;
    private float paddle;
    private float travel;
    private boolean held;

    GameView(Context context, Game game) {
        super(context);
        this.game = game;
        setFocusable(true);
        getHolder().addCallback(this);
    }

    // ---- frames ----

    void resume() {
        resumed = true;
        update();
    }

    void pause() {
        resumed = false;
        synchronized (game) {
            game.pause();
            held = false;
            finger = -1;
        }
        update();
    }

    private void update() {
        boolean run = ready && resumed;
        if (run == looping) return;
        looping = run;
        if (run) {
            thread = new HandlerThread("game");
            thread.start();
            handler = new Handler(thread.getLooper());
            handler.post(new Runnable() {
                @Override public void run() {
                    last = 0;
                    owed = 0;
                    Choreographer.getInstance().postFrameCallback(GameView.this);
                }
            });
        } else {
            // The surface must not be drawn on once this returns.
            thread.quit();
            try {
                thread.join();
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    @Override
    public void doFrame(long now) {
        if (!looping) return;
        Choreographer.getInstance().postFrameCallback(this);
        double passed = last == 0 ? STEP : now - last;
        last = now;
        // On a 60 Hz screen, small timing errors must not skip or double a step.
        if (Math.abs(passed - STEP) < STEP * 0.08) passed = STEP;
        owed = Math.min(owed + passed, STEP * 5);
        if (owed < STEP * 0.99) return;
        synchronized (game) {
            while (owed >= STEP * 0.99) {
                owed -= STEP;
                if (held && game.gun()) game.click(0, 0);
                game.step();
            }
            game.draw(screen);
        }
        screen.toRgb(rgb);
        bitmap.setPixels(rgb, 0, Screen.WIDTH, 0, 0, Screen.WIDTH, Screen.HEIGHT);
        SurfaceHolder holder = getHolder();
        Canvas canvas = Build.VERSION.SDK_INT >= 26 ? holder.lockHardwareCanvas() : holder.lockCanvas();
        if (canvas == null) return;
        try {
            canvas.drawColor(Color.BLACK);
            canvas.drawBitmap(bitmap, null, place, paint);
        } finally {
            holder.unlockCanvasAndPost(canvas);
        }
    }

    @Override
    public void surfaceCreated(SurfaceHolder holder) {}

    @Override
    public void surfaceChanged(SurfaceHolder holder, int format, int width, int height) {
        ready = false;
        update();
        float scale = Math.min(width / (float) Screen.WIDTH, height / (float) Screen.HEIGHT);
        int w = Math.round(Screen.WIDTH * scale);
        int h = Math.round(Screen.HEIGHT * scale);
        place.set((width - w) / 2, (height - h) / 2, (width - w) / 2 + w, (height - h) / 2 + h);
        if (Build.VERSION.SDK_INT >= 30) {
            holder.getSurface().setFrameRate(60, Surface.FRAME_RATE_COMPATIBILITY_DEFAULT);
        }
        ready = true;
        update();
    }

    @Override
    public void surfaceDestroyed(SurfaceHolder holder) {
        ready = false;
        update();
    }

    // ---- input ----

    private float gameX(float x) {
        return (x - place.left) * Screen.WIDTH / place.width();
    }

    private float gameY(float y) {
        return (y - place.top) * Screen.HEIGHT / place.height();
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        synchronized (game) {
            int action = e.getActionMasked();
            if (e.isFromSource(InputDevice.SOURCE_MOUSE)) {
                game.pointer(Math.round(gameX(e.getX())));
                held = action == MotionEvent.ACTION_DOWN || held && action == MotionEvent.ACTION_MOVE;
                if (action == MotionEvent.ACTION_DOWN) click(e);
                return true;
            }
            switch (action) {
                case MotionEvent.ACTION_DOWN:
                    take(e, 0);
                    travel = 0;
                    held = true;
                    break;
                case MotionEvent.ACTION_POINTER_DOWN:
                    // A second finger is the mouse button.
                    if (game.playing()) game.click(0, 0);
                    break;
                case MotionEvent.ACTION_MOVE:
                    int i = e.findPointerIndex(finger);
                    if (i < 0) break;
                    float x = gameX(e.getX(i));
                    travel += Math.abs(x - lastX);
                    if (game.playing()) {
                        paddle += (x - lastX) * REACH;
                        game.pointer(Math.round(paddle));
                        // At a wall the paddle stops, and turns back as soon as the finger does.
                        if (Math.abs(game.pointer() - paddle) > 1) paddle = game.pointer();
                    }
                    lastX = x;
                    break;
                case MotionEvent.ACTION_POINTER_UP:
                    if (e.getPointerId(e.getActionIndex()) == finger) take(e, e.getActionIndex() == 0 ? 1 : 0);
                    break;
                case MotionEvent.ACTION_UP:
                    held = false;
                    finger = -1;
                    if (e.getEventTime() - e.getDownTime() < TAP_MS && travel < 12 || !game.playing()) click(e);
                    break;
                case MotionEvent.ACTION_CANCEL:
                    held = false;
                    finger = -1;
                    break;
                default:
                    break;
            }
        }
        return true;
    }

    private void take(MotionEvent e, int index) {
        finger = e.getPointerId(index);
        lastX = gameX(e.getX(index));
        paddle = game.pointer();
    }

    private void click(MotionEvent e) {
        game.click(Math.round(gameX(e.getX())), Math.round(gameY(e.getY())));
    }

    @Override
    public boolean onHoverEvent(MotionEvent e) {
        synchronized (game) {
            game.pointer(Math.round(gameX(e.getX())));
        }
        return true;
    }
}
