package io.github.mrsamafu.dxball.core;

import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Random;

/** One game: boards, balls, paddle, bonuses and score. Advances one frame at a time, 60 frames per second. */
public final class Play {
    static final int LEFT = 20;
    static final int RIGHT = 620;
    static final int TOP = 50;
    static final int CELL_W = 30;
    static final int CELL_H = 15;
    static final int PADDLE_Y = 450;
    static final int PADDLE_BOTTOM = 464;
    private static final int[] PADDLE_W = {36, 73, 146, 218, 292};
    private static final int NORMAL = 1;
    private static final int COLS = GameData.COLUMNS;
    private static final int ROWS = GameData.ROWS;

    private static final int MINUTE = 60 * 60;
    private static final double GRAVITY = 0.043;
    private static final int DROP_ONE_IN = 6;
    /** Where the main stroke of the lightning picture ends, from its left edge. */
    private static final int BOLT_STEM = 85;

    // Bonus numbers follow the sprites, from Bricks.BONUS on.
    static final int EXTRA_LIFE = 0;
    static final int LEVEL_WARP = 1;
    static final int ZAP = 2;
    static final int SLOW = 3;
    static final int MULTIPLY = 4;
    static final int THRU = 5;
    static final int SET_OFF = 6;
    static final int FIRE = 7;
    static final int SHOOT = 8;
    static final int GRAB = 9;
    static final int EXPAND = 10;
    static final int SHRINK = 11;
    static final int SPLIT = 12;
    static final int KILL = 13;
    static final int FAST = 15;
    static final int SUPER_SHRINK = 16;
    static final int FALLING = 17;
    static final int SMALL_BALL = 18;
    private static final int[] DROPS = {
        EXTRA_LIFE, LEVEL_WARP, ZAP, SLOW, MULTIPLY, THRU, SET_OFF, FIRE, SHOOT, GRAB, EXPAND, SHRINK, SPLIT, KILL,
        FAST, SUPER_SHRINK, FALLING, SMALL_BALL,
    };

    enum Phase { ENTER, RUN, DYING, CLEARED, OVER, WON }

    static final class Ball {
        int x;
        int y;
        int vx;
        int vy;
        int zone;
        /** While held, the offset from the paddle's left edge; otherwise -1. */
        int held = -1;
    }

    static final class Falling {
        int kind;
        double x;
        double y;
        double vx;
        double vy;
    }

    static final class Shot {
        int x;
        int y;
    }

    static final class Crumb {
        double x;
        double y;
        double vx;
        double vy;
        int colour;
        int life;
    }

    /** A cell that crumbles or blows up, drawn over the board. */
    static final class Burst {
        int cell;
        int age;
        boolean blast;
    }

    private static final class Fuse {
        int cell;
        int delay;
    }

    private final GameData data;
    private final Host host;
    private final Random random;

    final int[] grid = new int[ROWS * COLS];
    final List<Ball> balls = new ArrayList<>();
    final List<Falling> bonuses = new ArrayList<>();
    final List<Shot> shots = new ArrayList<>();
    final List<Crumb> crumbs = new ArrayList<>();
    final List<Burst> bursts = new ArrayList<>();
    private final List<Fuse> fuses = new ArrayList<>();

    Phase phase = Phase.ENTER;
    int phaseAge;
    int board;
    int score;
    int lives = 2;
    int size = NORMAL;
    int speed = Bounce.START;
    boolean grab;
    boolean gun;
    boolean thru;
    boolean fire;
    boolean small;
    boolean falling;
    int frame;
    private int mouse = 320;
    int paddleX;
    private int paddleHits;
    private int speedAge;
    private int quietAge;
    private int reload;
    private boolean leftGun;
    int boltAge = -1;
    int boltX;

    public Play(GameData data, Host host, Random random, int firstBoard) {
        this.data = data;
        this.host = host;
        this.random = random;
        load(firstBoard);
    }

    private void load(int n) {
        board = n;
        for (int i = 0; i < grid.length; i++) grid[i] = data.boards[n][i];
        bursts.clear();
        fuses.clear();
        quietAge = 0;
        newPaddle();
        enter(Phase.ENTER);
        if (!unfinished()) enter(Phase.CLEARED);
    }

    private void enter(Phase p) {
        phase = p;
        phaseAge = 0;
    }

    private void newPaddle() {
        size = NORMAL;
        speed = Bounce.START;
        paddleHits = 0;
        speedAge = 0;
        grab = gun = thru = fire = small = falling = false;
        balls.clear();
        bonuses.clear();
        shots.clear();
        crumbs.clear();
        boltAge = -1;
        placePaddle();
        Ball b = new Ball();
        b.held = paddleWidth() / 2;
        balls.add(b);
        carry(b);
    }

    int paddleWidth() {
        return PADDLE_W[size];
    }

    int ballSize() {
        return small ? 5 : 9;
    }

    /** Moves the paddle's centre, in screen pixels. */
    public void pointer(int x) {
        int half = PADDLE_W[size] / 2;
        mouse = Math.max(LEFT + half, Math.min(RIGHT - PADDLE_W[size] + half, x));
    }

    public int pointer() {
        return mouse;
    }

    private void placePaddle() {
        pointer(mouse);
        paddleX = mouse - paddleWidth() / 2;
    }

    private void carry(Ball b) {
        b.x = Math.max(LEFT, Math.min(RIGHT - ballSize(), paddleX + b.held));
        b.y = PADDLE_Y - ballSize();
    }

    public boolean running() {
        return phase == Phase.RUN || phase == Phase.ENTER;
    }

    /** The mouse button: lets go of held balls, or shoots. */
    public void click() {
        if (!running()) return;
        boolean released = false;
        for (Ball b : balls) {
            if (b.held < 0) continue;
            b.held = -1;
            aim(b);
            released = true;
        }
        if (!released && gun) shoot();
    }

    public boolean gun() {
        return gun;
    }

    private void shoot() {
        if (reload > 0) return;
        reload = 10;
        int inset = Math.min(12, paddleWidth() / 5);
        // Both barrels fire, one slightly ahead of the other.
        int[] xs = {paddleX + inset, paddleX + paddleWidth() - inset - 4};
        for (int i = 0; i < 2; i++) {
            Shot s = new Shot();
            s.x = xs[i];
            s.y = 424 + ((i == 0) == leftGun ? 0 : 12);
            shots.add(s);
        }
        leftGun = !leftGun;
        host.sound("gunfire.wav");
    }

    public void step() {
        frame++;
        phaseAge++;
        if (reload > 0) reload--;
        animate();
        switch (phase) {
            case ENTER:
                placePaddle();
                for (Ball b : balls) if (b.held >= 0) carry(b);
                if (phaseAge >= 30) enter(Phase.RUN);
                break;
            case RUN:
                run();
                break;
            case DYING:
                if (phaseAge < 135) break;
                if (lives == 0) {
                    enter(Phase.OVER);
                } else {
                    lives--;
                    newPaddle();
                    enter(Phase.ENTER);
                }
                break;
            case CLEARED:
                if (phaseAge < 60) break;
                if (board + 1 < data.boards.length) load(board + 1);
                else enter(Phase.WON);
                break;
            default:
                break;
        }
    }

    private void run() {
        placePaddle();
        burnFuses();
        for (Iterator<Ball> it = balls.iterator(); it.hasNext(); ) {
            Ball b = it.next();
            if (b.held >= 0) carry(b);
            else if (!move(b)) it.remove();
        }
        // Splitting balls while they move would change the list, so bonuses come after.
        moveShots();
        if (moveBonuses()) return;
        if (balls.isEmpty()) {
            host.sound("byeball.wav");
            die();
            return;
        }
        if (++speedAge >= MINUTE) faster();
        lightning();
        if (!unfinished() && fuses.isEmpty()) enter(Phase.CLEARED);
    }

    private boolean unfinished() {
        for (int g : grid) if (Bricks.mustBreak(g)) return true;
        return false;
    }

    private void die() {
        host.sound("padexplo.wav");
        balls.clear();
        bonuses.clear();
        shots.clear();
        enter(Phase.DYING);
    }

    // ---- balls ----

    private void aim(Ball b) {
        int off = b.x + ballSize() / 2 - (paddleX + paddleWidth() / 2);
        b.zone = Bounce.zone(off, paddleWidth());
        b.vx = Bounce.x(speed, b.zone, off < 0);
        b.vy = -Bounce.y(speed, b.zone);
    }

    /** Gives balls in flight the current speed without turning them. */
    private void respeed() {
        for (Ball b : balls) {
            if (b.held >= 0) continue;
            boolean up = b.vy < 0;
            b.vx = Bounce.x(speed, b.zone, b.vx < 0);
            b.vy = up ? -Bounce.y(speed, b.zone) : Bounce.y(speed, b.zone);
        }
    }

    private void faster() {
        paddleHits = 0;
        speedAge = 0;
        if (speed < Bounce.MAX) speed++;
    }

    /** Returns false once the ball is lost. */
    private boolean move(Ball b) {
        int d = ballSize();
        int vx = b.vx;
        int vy = b.vy;
        b.x += vx;
        if (b.x < LEFT || b.x > RIGHT - d) {
            b.x = b.x < LEFT ? LEFT : RIGHT - d;
            b.vx = -b.vx;
            host.sound("bassdrum.wav");
        } else {
            int cell = struck(b.x, b.y, d, vx, 0);
            if (cell >= 0 && strike(b, cell, vx, vy)) {
                int left = LEFT + cell % COLS * CELL_W;
                b.x = vx > 0 ? left - d : left + CELL_W;
                b.vx = -b.vx;
            }
        }
        b.y += vy;
        if (b.y < 0) {
            b.y = 0;
            b.vy = -b.vy;
            host.sound("bassdrum.wav");
        } else {
            int cell = struck(b.x, b.y, d, 0, vy);
            if (cell >= 0 && strike(b, cell, vx, vy)) {
                int top = TOP + cell / COLS * CELL_H;
                b.y = vy > 0 ? top - d : top + CELL_H;
                b.vy = -b.vy;
            }
        }
        if (b.vy > 0 && b.y + d >= PADDLE_Y && b.y < PADDLE_BOTTOM && b.x + d > paddleX
                && b.x < paddleX + paddleWidth()) {
            hitPaddle(b);
        }
        return b.y < Screen.HEIGHT;
    }

    private void hitPaddle(Ball b) {
        if (b.y + ballSize() - b.vy <= PADDLE_Y) b.y = PADDLE_Y - ballSize();
        aim(b);
        host.sound("boing.wav");
        if (b.zone == 3) host.sound("swordswi.wav");
        if (falling) lower();
        if (++paddleHits >= 30) faster();
        if (grab) {
            b.held = b.x - paddleX;
            host.sound("humm.wav");
        }
    }

    /** The brick that a square of side d overlaps most, on the side it moves to; -1 without one. */
    private int struck(int x, int y, int d, int vx, int vy) {
        int c0 = Math.max(0, Math.floorDiv(x - LEFT, CELL_W));
        int c1 = Math.min(COLS - 1, Math.floorDiv(x + d - 1 - LEFT, CELL_W));
        int r0 = Math.max(0, Math.floorDiv(y - TOP, CELL_H));
        int r1 = Math.min(ROWS - 1, Math.floorDiv(y + d - 1 - TOP, CELL_H));
        int best = -1;
        int most = 0;
        for (int r = r0; r <= r1; r++) {
            for (int c = c0; c <= c1; c++) {
                if (grid[r * COLS + c] == Bricks.NONE) continue;
                int left = LEFT + c * CELL_W;
                int top = TOP + r * CELL_H;
                int over = vy != 0 ? Math.min(x + d, left + CELL_W) - Math.max(x, left)
                        : Math.min(y + d, top + CELL_H) - Math.max(y, top);
                if (over > most) {
                    most = over;
                    best = r * COLS + c;
                }
            }
        }
        return best;
    }

    /** The ball meets a brick. Returns whether the ball bounces off it. */
    private boolean strike(Ball b, int cell, int vx, int vy) {
        if (thru) {
            if (grid[cell] == Bricks.EXPLOSIVE) hit(cell, vx, vy);
            else destroy(cell, vx, vy);
            return false;
        }
        if (fire) {
            score += 10;
            blowUp(cell, true);
            return true;
        }
        hit(cell, vx, vy);
        return true;
    }

    // ---- bricks ----

    private void hit(int cell, int vx, int vy) {
        int g = grid[cell];
        if (g == Bricks.SOLID) {
            host.sound("ao-laser.wav");
            return;
        }
        quietAge = 0;
        if (g >= Bricks.METAL && g < Bricks.METAL_LAST) {
            grid[cell]++;
            score += 10;
            host.sound("effect.wav");
        } else if (g == Bricks.INVISIBLE) {
            grid[cell] = Bricks.FOUND;
            score += 10;
            host.sound("glass.wav");
        } else if (g == Bricks.GOLD) {
            grid[cell] = Bricks.SOLID;
            score += 10;
            host.sound("glass.wav");
        } else if (g == Bricks.EXPLOSIVE) {
            score += 10;
            blowUp(cell, true);
        } else {
            destroy(cell, vx, vy);
        }
    }

    private void destroy(int cell, int vx, int vy) {
        quietAge = 0;
        score += 10;
        crumble(cell);
        grid[cell] = Bricks.NONE;
        burst(cell, false);
        if (random.nextInt(DROP_ONE_IN) == 0 && bonuses.size() < 3) {
            drop(cell, vx, vy);
            host.sound("bang.wav");
        } else {
            host.sound("wowpulse.wav");
        }
    }

    private void burst(int cell, boolean blast) {
        Burst u = new Burst();
        u.cell = cell;
        u.blast = blast;
        bursts.add(u);
    }

    /** A blast clears its own cell at once and its eight neighbours two frames later. */
    private void blowUp(int cell, boolean spread) {
        int g = grid[cell];
        if (g == Bricks.NONE) return;
        quietAge = 0;
        score += 4;
        grid[cell] = Bricks.NONE;
        burst(cell, true);
        String[] bangs = {"xplosht1.wav", "xploshor.wav", "tank.wav"};
        host.sound(bangs[random.nextInt(bangs.length)]);
        if (spread) light(cell);
    }

    private void light(int cell) {
        int r = cell / COLS;
        int c = cell % COLS;
        for (int y = Math.max(0, r - 1); y <= Math.min(ROWS - 1, r + 1); y++) {
            for (int x = Math.max(0, c - 1); x <= Math.min(COLS - 1, c + 1); x++) {
                int n = y * COLS + x;
                if (grid[n] == Bricks.NONE) continue;
                Fuse f = new Fuse();
                f.cell = n;
                f.delay = 2;
                fuses.add(f);
            }
        }
    }

    private void burnFuses() {
        List<Integer> due = new ArrayList<>();
        for (Iterator<Fuse> it = fuses.iterator(); it.hasNext(); ) {
            Fuse f = it.next();
            if (--f.delay > 0) continue;
            it.remove();
            due.add(f.cell);
        }
        for (int cell : due) {
            int g = grid[cell];
            if (g == Bricks.NONE) continue;
            quietAge = 0;
            grid[cell] = Bricks.NONE;
            score += 4;
            burst(cell, true);
            if (g == Bricks.EXPLOSIVE) {
                light(cell);
                host.sound("xploshor.wav");
            }
            if (random.nextInt(40) == 0 && bonuses.size() < 3) drop(cell, 0, -2);
        }
    }

    private void crumble(int cell) {
        int sprite = Bricks.sprite(grid[cell]);
        if (sprite < 0) return;
        SpriteBank.Sprite s = data.sprites.get(sprite);
        for (int i = 0; i < 10; i++) {
            Crumb c = new Crumb();
            int px = random.nextInt(s.width);
            int py = random.nextInt(s.height);
            c.x = LEFT + cell % COLS * CELL_W + px;
            c.y = TOP + cell / COLS * CELL_H + py;
            c.vx = random.nextDouble() * 4 - 2;
            c.vy = random.nextDouble() * -2;
            c.colour = s.pixels[py * s.width + px];
            c.life = 60 + random.nextInt(60);
            crumbs.add(c);
        }
    }

    /** Falling bricks: each touch of the paddle brings the board down one row, until its last row is full. */
    private void lower() {
        for (int c = 0; c < COLS; c++) if (grid[(ROWS - 1) * COLS + c] != Bricks.NONE) return;
        System.arraycopy(grid, 0, grid, COLS, grid.length - COLS);
        for (int c = 0; c < COLS; c++) grid[c] = Bricks.NONE;
        for (Fuse f : fuses) f.cell += COLS;
        for (Iterator<Fuse> it = fuses.iterator(); it.hasNext(); ) if (it.next().cell >= grid.length) it.remove();
        host.sound("orchblas.wav");
    }

    /**
     * After a minute without a broken brick, lightning takes the last brick; when more are left, the solid bricks that
     * may be in the way become breakable.
     */
    private void lightning() {
        if (boltAge >= 0 && ++boltAge > 40) boltAge = -1;
        quietAge++;
        int left = 0;
        int last = -1;
        for (int i = 0; i < grid.length; i++) {
            if (!Bricks.mustBreak(grid[i])) continue;
            left++;
            last = i;
        }
        if (left == 1 && quietAge == MINUTE - 180) host.sound("voltage.wav");
        if (quietAge < MINUTE) return;
        quietAge = 0;
        if (left == 1) {
            boltX = LEFT + last % COLS * CELL_W + CELL_W / 2;
            boltAge = 0;
            crumble(last);
            grid[last] = Bricks.NONE;
            burst(last, true);
            score += 10;
            host.sound("thudclap.wav");
        } else {
            for (int i = 0; i < grid.length; i++) if (grid[i] == Bricks.SOLID) grid[i] = Bricks.PLAIN_GOLD;
        }
    }

    // ---- shots ----

    private void moveShots() {
        for (Iterator<Shot> it = shots.iterator(); it.hasNext(); ) {
            Shot s = it.next();
            s.y -= 7;
            int cell = struck(s.x, s.y, 4, 0, -1);
            if (cell >= 0) {
                if (grid[cell] == Bricks.SOLID) host.sound("ricochet.wav");
                else hit(cell, 0, -2);
                it.remove();
            } else if (s.y < -13) {
                it.remove();
            }
        }
    }

    // ---- bonuses ----

    private void drop(int cell, int vx, int vy) {
        Falling f = new Falling();
        f.kind = DROPS[random.nextInt(DROPS.length)];
        f.x = LEFT + cell % COLS * CELL_W - 1;
        f.y = TOP + cell / COLS * CELL_H - 7;
        f.vx = vx;
        f.vy = vy / 2.0;
        bonuses.add(f);
    }

    /** Returns true when a bonus ended the turn or the board. */
    private boolean moveBonuses() {
        for (int i = 0; i < bonuses.size(); i++) {
            Falling f = bonuses.get(i);
            f.vy += GRAVITY;
            f.x += f.vx;
            f.y += f.vy;
            if (f.x < LEFT || f.x > RIGHT - 32) {
                f.x = f.x < LEFT ? LEFT : RIGHT - 32;
                f.vx = -f.vx;
            }
            if (f.y < 0) {
                f.y = 0;
                f.vy = Math.abs(f.vy);
            }
            boolean caught = f.y + 30 >= PADDLE_Y && f.y < PADDLE_BOTTOM && f.x + 32 > paddleX
                    && f.x < paddleX + paddleWidth();
            if (!caught && f.y < Screen.HEIGHT) continue;
            bonuses.remove(i--);
            if (caught) {
                apply(f.kind);
                if (phase != Phase.RUN) return true;
            }
        }
        return false;
    }

    void apply(int kind) {
        if (kind == KILL) {
            die();
            return;
        }
        score += 100;
        switch (kind) {
            case EXTRA_LIFE:
                lives++;
                host.sound("fanfare.wav");
                break;
            case LEVEL_WARP:
                host.sound("sweepdow.wav");
                enter(Phase.CLEARED);
                break;
            case ZAP:
                for (int i = 0; i < grid.length; i++) {
                    int g = grid[i];
                    if (g == Bricks.SOLID || g == Bricks.GOLD) grid[i] = Bricks.PLAIN_GOLD;
                    else if (g >= Bricks.METAL && g < Bricks.METAL_LAST) grid[i] = Bricks.METAL_LAST;
                    else if (g == Bricks.INVISIBLE) grid[i] = Bricks.FOUND;
                }
                host.sound("voltage.wav");
                break;
            case SLOW:
                speed = Bounce.MIN + 1;
                paddleHits = 0;
                speedAge = 0;
                respeed();
                host.sound("effect2.wav");
                break;
            case MULTIPLY:
                multiply();
                host.sound("effect2.wav");
                break;
            case THRU:
                thru = true;
                fire = false;
                host.sound("peow!.wav");
                break;
            case SET_OFF:
                for (int i = 0; i < grid.length; i++) if (grid[i] == Bricks.EXPLOSIVE) blowUp(i, true);
                break;
            case FIRE:
                fire = true;
                thru = false;
                host.sound("peow!.wav");
                break;
            case SHOOT:
                gun = true;
                grab = false;
                host.sound("saucer.wav");
                break;
            case GRAB:
                grab = true;
                gun = false;
                host.sound("humm.wav");
                break;
            case EXPAND:
                resize(size + 1);
                host.sound("effect2.wav");
                break;
            case SHRINK:
                resize(size - 1);
                host.sound("sweepdow.wav");
                break;
            case SPLIT:
                split();
                host.sound("effect2.wav");
                break;
            case FAST:
                speed = Bounce.MAX - 1;
                paddleHits = 0;
                speedAge = 0;
                respeed();
                host.sound("orchestr.wav");
                break;
            case SUPER_SHRINK:
                resize(0);
                host.sound("sweepdow.wav");
                break;
            case FALLING:
                falling = true;
                host.sound("orchestr.wav");
                break;
            case SMALL_BALL:
                small = true;
                fire = thru = false;
                host.sound("orchestr.wav");
                break;
            default:
                break;
        }
    }

    private void resize(int to) {
        int before = paddleWidth();
        size = Math.max(0, Math.min(PADDLE_W.length - 1, to));
        placePaddle();
        for (Ball b : balls) if (b.held >= 0) b.held = b.held * paddleWidth() / before;
    }

    private void split() {
        List<Ball> more = new ArrayList<>();
        for (Ball b : balls) {
            if (balls.size() + more.size() >= 64) break;
            Ball n = new Ball();
            n.x = b.x;
            n.y = b.y;
            if (b.held >= 0) {
                n.held = Math.max(0, Math.min(paddleWidth() - ballSize(), b.held + (b.held > 9 ? -9 : 9)));
            } else {
                n.zone = b.zone;
                n.vx = -b.vx;
                n.vy = b.vy;
            }
            more.add(n);
        }
        balls.addAll(more);
    }

    private void multiply() {
        int[] before = grid.clone();
        for (int i = 0; i < before.length; i++) {
            if (before[i] != Bricks.EXPLOSIVE) continue;
            int r = i / COLS;
            int c = i % COLS;
            if (r > 0) ignite(i - COLS);
            if (r < ROWS - 1) ignite(i + COLS);
            if (c > 0) ignite(i - 1);
            if (c < COLS - 1) ignite(i + 1);
        }
    }

    private void ignite(int cell) {
        if (grid[cell] != Bricks.NONE) grid[cell] = Bricks.EXPLOSIVE;
    }

    // ---- picture ----

    private void animate() {
        for (Iterator<Burst> it = bursts.iterator(); it.hasNext(); ) {
            Burst u = it.next();
            if (++u.age >= (u.blast ? 7 : 4)) it.remove();
        }
        for (Iterator<Crumb> it = crumbs.iterator(); it.hasNext(); ) {
            Crumb c = it.next();
            c.vy += 0.1;
            c.x += c.vx;
            c.y += c.vy;
            if (--c.life <= 0 || c.y >= Screen.HEIGHT || c.x < LEFT || c.x >= RIGHT) it.remove();
        }
    }

    void draw(Screen s) {
        s.picture(data.field);
        SpriteBank bank = data.sprites;
        for (int i = 0; i < grid.length; i++) {
            int sprite = Bricks.sprite(grid[i]);
            if (sprite >= 0) s.sprite(bank.get(sprite), LEFT + i % COLS * CELL_W, TOP + i / COLS * CELL_H);
        }
        for (Burst u : bursts) {
            int sprite = u.blast ? Bricks.BLAST + Math.min(6, u.age) : Bricks.CRUMBLE + Math.min(2, (u.age + 1) / 2);
            s.sprite(bank.get(sprite), LEFT + u.cell % COLS * CELL_W, TOP + u.cell / COLS * CELL_H);
        }
        for (Crumb c : crumbs) s.dot((int) c.x, (int) c.y, c.colour);
        for (Falling f : bonuses) s.sprite(bank.get(Bricks.BONUS + f.kind), (int) f.x, (int) f.y);
        for (Shot t : shots) s.sprite(bank.get(Bricks.BULLET), t.x, t.y);

        if (phase == Phase.DYING) {
            int n = phaseAge / 3;
            if (n < Bricks.PADDLE_BLAST_FRAMES) {
                SpriteBank.Sprite blast = bank.get(Bricks.PADDLE_BLAST + n);
                for (int x = paddleX + 18; x < paddleX + paddleWidth(); x += 37) {
                    s.sprite(blast, x - blast.width / 2, 457 - blast.height / 2);
                }
            }
        } else {
            boolean holds = grab;
            for (Ball b : balls) holds |= b.held >= 0;
            int step = frame / 4 % 4 + size * 4;
            int first = gun ? Bricks.GUN_PADDLE : holds ? Bricks.GRAB_PADDLE : Bricks.PADDLE;
            SpriteBank.Sprite p = bank.get(first + step);
            s.sprite(p, paddleX, PADDLE_BOTTOM - p.height);
            if (holds && !gun) {
                SpriteBank.Sprite a = bank.get(Bricks.ARC + step);
                s.sprite(a, paddleX, 451 - a.height);
            }
        }
        int ball = fire ? Bricks.FIRE_BALL : small ? Bricks.SMALL_BALL : Bricks.BALL;
        for (Ball b : balls) {
            // The fire ball looks the same at both sizes.
            int shift = fire && small ? -2 : 0;
            s.sprite(bank.get(ball), b.x + shift, b.y + shift);
        }
        if (boltAge >= 0 && boltAge / 3 % 2 == 0) {
            s.part(data.bolt, 0, 0, data.bolt.width, Screen.HEIGHT, boltX - BOLT_STEM, 0);
        }
        for (int i = 0; i < Math.min(lives, 12); i++) s.sprite(bank.get(Bricks.LIFE), 598 - 22 * i, 2);
        s.text(data.bigFont, Integer.toString(score), 30, 1, 0, 15);
    }
}
