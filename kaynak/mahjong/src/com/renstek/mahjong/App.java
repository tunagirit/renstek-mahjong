package com.renstek.mahjong;

import android.app.Activity;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Shader;
import android.os.SystemClock;
import android.view.KeyEvent;
import android.view.MotionEvent;
import renstek.core.Feel;
import renstek.core.Shell;

/** Mahjong'un ekranları (Karo tasarımı). Kuralları Board ve Game bilir. */
final class App extends Shell {
    static final String VERSION = "0.1.2";
    private static final int LAYOUT = 10, DAILY = 11, STUCK = 12;
    private static final int PLAN = 100, LEVEL = 101, DAY = 102, RESUME = 103, TOOL = 104, RESTART = 105, PIECE = 106, AGAIN = 107, STAT = 108, ZOOM = 109;
    private static final int UNDO = 0, REDO = 1, SHUFFLE = 2, HINT = 3;
    private static final String[] SLOT = {"oyun.txt", "gunluk0.txt", "gunluk1.txt"};
    private static final int TIMER = 5, FREE = 6, BLIND = 7;
    private static final String[] SETTING = {"mode", "dark", "language", "sound", "haptic", "timer", "free", "blind"};
    private static final int[] REWARD = {15, 25, 40, 60};
    private static final int SET = 0, TABLE = 1;
    private static final String[] GOODS = {"set", "table", "accent"};
    private static final int[] DEAR = {0, 300, 300, 400, 400, 500, 500, 600, 600, 800, 1000, 1500};
    private static final int[][] PRICE = {DEAR, DEAR, DEAR};
    /** Zemin renkleri; son altısı desenlidir. */
    private static final int[] FELT = {0, 0xFF1E5A46, 0xFF1E2A4A, 0xFF5A1F2B, 0xFF6B432A, 0xFFD9C9A8, 0xFF1F4E56, 0xFF23486B, 0xFF4A2A4F, 0xFF4A5230, 0xFF39414D, 0xFFC9D6D0};
    private static final int BADGES = 10, LEVELS = 4;
    private static final float PARTY_TIME = 2.2f;

    private final Path again = path("M 19 3.500 L 19 8 L 14.500 8 M 19 8 C 15 2 4 3 4 12 C 4 21 17 23 20 14"),
            mixer = path("M 3 7 L 7 7 C 13 7 11 17 17 17 L 21 17 M 3 17 L 7 17 C 9 17 10 15.800 10.800 14.300 M 13.200 9.700 C 14 8.200 15 7 17 7 L 21 7 M 18.500 4 L 21.500 7 L 18.500 10 M 18.500 14 L 21.500 17 L 18.500 20"),
            die = path("M 7.500 3.500 L 16.500 3.500 C 20.500 3.500 20.500 3.500 20.500 7.500 L 20.500 16.500 C 20.500 20.500 20.500 20.500 16.500 20.500 L 7.500 20.500 C 3.500 20.500 3.500 20.500 3.500 16.500 L 3.500 7.500 C 3.500 3.500 3.500 3.500 7.500 3.500 Z O 8.500 8.500 0.600 O 15.500 8.500 0.600 O 12 12 0.600 O 8.500 15.500 0.600 O 15.500 15.500 0.600"),
            stone = path("M 6 3 L 18 3 L 18 21 L 6 21 Z M 12 7 L 12 17 M 9 9.500 L 15 9.500 L 15 13 L 9 13 Z"), desk = path("M 3 6 L 21 6 L 21 18 L 3 18 Z M 3 14 L 21 14"),
            lens = path("M 15.500 15.500 L 21 21 O 10.500 10.500 7 M 7.500 10.500 L 13.500 10.500"), plus = path("M 10.500 7.500 L 10.500 13.500");

    private final Tiles tiles;
    private final Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG), cloth = new Paint(Paint.ANTI_ALIAS_FLAG);
    /** Desenler: zemin boyu ve mağaza satırı için küçüğü. */
    private final Shader[] weave = new Shader[24];
    private int weaveSize;
    /** Zeminin rengi ve üstündeki yazılar. */
    private int felt, onFelt, dimFelt;
    private boolean darkFelt;
    private int plainStrip;

    private final Game[] slots = new Game[3];
    private int slot, layout, statLayout;
    private Game game;
    private boolean dirty;
    private int wonCoins, wonBadges;
    private boolean wonBest;

    private int sel = -1, hintA = -1, hintB = -1;
    /** Kalkan çift: yerleri, çeşitleri ve ilerlemesi. */
    private final int[] goneAt = new int[2], goneKind = new int[2];
    private float gone = 1, mixing = 1, intro = 9, party = 99, shake;
    private int shaken = -1;
    private byte[] old;

    // Tahtanın bu karedeki yeri: taşın eni, boyu, kalınlığı ve sol üst köşe
    private float bl, bt, br, bb, tw, th, td, ox, oy;
    private float zoom = 1, panX, panY;
    private boolean wide;
    private float head, panel;

    // Parmak
    private boolean holding, moved, pinching;
    private float downX, downY, lastX, lastY, spread;
    private long emptyTap;

    private final Runnable saver = new Runnable() {
        public void run() {
            if (!dirty || game == null) return;
            dirty = false;
            store.later(SLOT[slot], game.save());
        }
    };

    App(Activity a) {
        super(a, "mahjong", VERSION, new int[] {R.raw.dugme, R.raw.kart, R.raw.not, R.raw.hata, R.raw.tamam, R.raw.bitti, R.raw.dagit}, SETTING,
                new int[] {0, 0, 0, 1, 1, 1, 1, 0}, new int[] {3, 2, -1, 0, 0, 0, 0, 5}, new int[] {3, 2, 3});
        tiles = new Tiles(a.getAssets(), bold);
        sells(GOODS, PRICE, new Path[] {stone, desk, drop});
        for (int i = 0; i < 3; i++) slots[i] = Game.load(store.load(SLOT[i]));
        layout = statLayout = store.num("layout", 0);
        slot = store.num("slot", 0);
        style();
    }

    // --- görünüm ---

    protected void style() {
        super.style();
        plainStrip = strip;
        dress();
    }

    private void dress() {
        int table = look(TABLE);
        felt = table == 0 ? bg : FELT[table];
        darkFelt = table == 0 ? !light : lum(felt) < 128;
        onFelt = darkFelt ? 0xFFF1F1F3 : 0xFF1B1B1D;
        dimFelt = table == 0 ? muted : mix(felt, onFelt, .72f);
        tiles.accent = accent;
        tiles.blind = set[BLIND];
        tiles.dark = !light;
        // Renkli zeminde çubuk zeminin koyusudur
        boolean green = screen == GAME && table != 0;
        strip = green ? mix(felt, 0xFF000000, darkFelt ? .3f : .1f) : plainStrip;
        barInk = green ? onFelt : ink;
        bars(screen == GAME ? felt : bg, screen == GAME ? !darkFelt : light);
    }

    /** Zemini boyar; desen küçük bir resmin tekrarıdır. */
    private void carpet(int table, float l, float t, float r, float b, float rad) {
        if (table < 6) {
            box(l, t, r, b, rad, table == 0 ? screen == GAME ? bg : mix(bg, tile, .5f) : FELT[table]);
            return;
        }
        boolean small = r - l < 60 * dp;
        int z = Math.round((small ? 19 : 44) * dp), key = table + (small ? 12 : 0);
        if (weaveSize != Math.round(44 * dp)) {
            weaveSize = Math.round(44 * dp);
            for (int i = 0; i < 24; i++) weave[i] = null;
        }
        if (weave[key] == null) {
            Bitmap m = Bitmap.createBitmap(z, z, Bitmap.Config.ARGB_8888);
            Canvas c = new Canvas(m);
            int base = FELT[table];
            c.drawColor(base);
            Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
            p.setColor(mix(base, lum(base) < 128 ? 0xFFFFFFFF : 0xFF000000, .1f));
            float u = z / 4f;
            if (table == 6) for (int i = 0; i < 8; i++) c.drawCircle(u * (i % 2 * 2 + (i / 2 % 2) + .5f), u * (i / 2 + .5f), u * .22f, p);
            else {
                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(z * .045f);
                Path s = new Path();
                if (table == 7) for (int i = 0; i < 2; i++) {
                    // Dalga, resmin iki yanında aynı yükseklikte biter
                    s.moveTo(0, u * (i * 2 + 1));
                    s.cubicTo(u, u * (i * 2), u, u * (i * 2), 2 * u, u * (i * 2 + 1));
                    s.cubicTo(3 * u, u * (i * 2 + 2), 3 * u, u * (i * 2 + 2), 4 * u, u * (i * 2 + 1));
                } else if (table == 8) {
                    for (int i = 0; i < 2; i++) {
                        float k = i == 0 ? 2 * u : u;
                        s.moveTo(2 * u, 2 * u - k);
                        s.lineTo(2 * u + k, 2 * u);
                        s.lineTo(2 * u, 2 * u + k);
                        s.lineTo(2 * u - k, 2 * u);
                        s.close();
                    }
                } else if (table == 9) {
                    s.moveTo(0, z);
                    s.lineTo(2 * u, 0);
                    s.lineTo(z, z);
                    s.moveTo(0, z);
                    s.lineTo(z, z);
                } else if (table == 10) {
                    s.addCircle(2 * u, 2 * u, 1.4f * u, Path.Direction.CW);
                    for (int i = 0; i < 4; i++) s.addCircle(i % 2 * z, i / 2 * z, .8f * u, Path.Direction.CW);
                } else for (int i = -1; i < 4; i++) {
                    s.moveTo(u * (i * 2 - 1), z + u);
                    s.lineTo(u * (i * 2 + 5), -u);
                }
                c.drawPath(s, p);
            }
            weave[key] = new BitmapShader(m, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT);
        }
        cloth.setShader(weave[key]);
        rect.set(l, t, r, b);
        canvas.drawRoundRect(rect, rad, rad, cloth);
    }

    protected void shown() {
        dress();
        endHint();
        sel = -1;
        holding = false;
        gone = mixing = 1;
        intro = 9;
        party = 99;
        zoom = 1;
        panX = panY = 0;
    }

    private String name(int l) {
        return t("layout" + l);
    }

    private String badge(int i) {
        switch (i) {
            case 1: return t("badgeN", "10", "");
            case 2: return t("badgeN", "50", "");
            case 3: return t("badgeN", "100", "");
            case 5: return t("shuffle") + ": 0";
            case 6: return t("hint") + ": 0";
            case 7: return t("level3");
            case 9: return name(0) + " < 5:00";
            default: return t("badge" + i);
        }
    }

    // --- oyun akışı ---

    protected boolean ticking() {
        return game != null && !game.done;
    }

    protected int time() {
        return game.time;
    }

    protected void passed(long ms) {
        game.time += ms;
        dirty = true;
    }

    private void changed() {
        dirty = true;
        handler.removeCallbacks(saver);
        handler.postDelayed(saver, 250);
    }

    protected void save() {
        handler.removeCallbacks(saver);
        if (!dirty || game == null) return;
        dirty = false;
        store.save(SLOT[slot], game.save());
    }

    protected void discard() {
        handler.removeCallbacks(saver);
        dirty = false;
        store.save(SLOT[slot], "");
        slots[slot] = game = null;
        show(HOME);
    }

    private int resumable() {
        for (int k = 0; k < 3; k++) {
            int s = (slot + k) % 3;
            if (slots[s] != null && !slots[s].done) return s;
        }
        return -1;
    }

    private void enterGame(int s, Game g, boolean fresh) {
        save();
        stopClock();
        slot = s;
        slots[s] = game = g;
        store.put("slot", s);
        changed();
        show(GAME);
        if (fresh) {
            intro = 0;
            feel.play(Feel.DEAL);
        } else watch();
    }

    private void fresh(int level) {
        store.add("s" + layout + level, 1);
        enterGame(0, new Game(layout, level, System.currentTimeMillis() & 0xFFFFFFF), true);
    }

    /** Günün iki bulmacası: biri Kaplumbağa, öteki her gün sıradaki diziliş. */
    private static int daily(int i) {
        return i == 0 ? 0 : 1 + Integer.parseInt(today(0)) % 100 % (Board.LAYOUTS - 1);
    }

    private void tap(int i) {
        endHint();
        Board b = game.board;
        if (!b.free(i)) {
            shaken = i;
            shake = 1;
            feel.play(Feel.NOTE);
            return;
        }
        if (sel == i) {
            sel = -1;
            feel.play(Feel.NOTE);
            return;
        }
        if (sel < 0 || !b.pair(sel, i)) {
            sel = i;
            feel.play(Feel.NOTE);
            return;
        }
        goneAt[0] = sel;
        goneAt[1] = i;
        goneKind[0] = b.kind[sel];
        goneKind[1] = b.kind[i];
        gone = 0;
        sel = -1;
        game.play(goneAt[0], i);
        changed();
        if (game.done) win();
        else {
            feel.play(Feel.PLACE);
            watch();
        }
    }

    /** Çift kalmadıysa biraz sonra haber verir. */
    private void watch() {
        if (game.done || game.board.move() >= 0) return;
        final Game g = game;
        handler.postDelayed(new Runnable() {
            public void run() {
                if (screen == GAME && sheet == NONE && game == g && !g.done && g.board.move() < 0) open(STUCK);
            }
        }, 600);
    }

    private void win() {
        sync();
        feel.play(Feel.WIN);
        int l = game.board.layout, v = game.level;
        String id = "" + l + v;
        boolean day = game.day.length() > 0;
        wonCoins = REWARD[v] * (day ? 2 : 1);
        int best = store.num("b" + id, 0);
        wonBest = best == 0 || game.time < best;
        if (wonBest) store.put("b" + id, game.time);
        store.add("w" + id, 1);
        store.add("t" + id, game.time);
        if (day) {
            String last = store.text("lastDay");
            if (!last.equals(game.day) && game.day.equals(today(0))) {
                store.put("streak", last.equals(today(1)) ? store.num("streak", 0) + 1 : 1);
                store.text("lastDay", game.day);
            }
        }
        int all = 0, types = 0;
        for (int i = 0; i < Board.LAYOUTS; i++) {
            int w = wins(i);
            all += w;
            if (w > 0) types++;
        }
        boolean[] got = {all >= 1, all >= 10, all >= 50, all >= 100, types == Board.LAYOUTS, game.shuffles() == 0, game.hints == 0, v == 3,
                store.num("streak", 0) >= 7, l == 0 && game.time < 300000};
        int have = store.num("badges", 0);
        wonBadges = 0;
        for (int i = 0; i < BADGES; i++) if (got[i] && (have >> i & 1) == 0) wonBadges |= 1 << i;
        store.put("badges", have | wonBadges);
        wonCoins += 50 * bits(wonBadges);
        store.add("coins", wonCoins);
        dirty = true;
        save();
        restartClock();
        party = -.3f;
    }

    private static int bits(int m) {
        int n = 0;
        for (; m != 0; m &= m - 1) n++;
        return n;
    }

    private int wins(int l) {
        int w = 0;
        for (int v = 0; v < LEVELS; v++) w += store.num("w" + l + v, 0);
        return w;
    }

    private void tool(int i) {
        if (game.done) return;
        endHint();
        if (i == HINT) {
            int m = game.hint(150);
            if (m < 0) {
                open(STUCK);
                return;
            }
            sel = -1;
            hintA = m >> 8;
            hintB = m & 255;
            game.hints++;
            feel.play(Feel.TICK);
        } else if (i == SHUFFLE) {
            old = Board.copy(game.board.kind);
            game.shuffle((int) SystemClock.uptimeMillis());
            mixing = 0;
            feel.play(Feel.DEAL);
        } else {
            if (i == UNDO ? !game.canUndo() : !game.canRedo()) return;
            byte[] was = Board.copy(game.board.kind);
            if ((i == UNDO ? game.undo() : game.redo()) < 0) {
                old = was;
                mixing = 0;
            }
            feel.play(Feel.NOTE);
        }
        if (i != HINT) {
            sel = -1;
            gone = 1;
            watch();
        }
        changed();
        if (game.done) win();
    }

    private void endHint() {
        hintA = hintB = -1;
    }

    protected boolean undoStep() {
        if (party < PARTY_TIME) {
            endParty();
            return true;
        }
        if (hintA < 0 && sel < 0) return false;
        endHint();
        sel = -1;
        return true;
    }

    // --- tahtanın yerleşimi ---

    /** Dizilişin taş eni cinsinden kapladığı yer: sol, üst, sağ, alt. */
    private static float[] extent(int layout) {
        int[] s = Board.spots(layout);
        float[] e = {99, 99, -99, -99};
        for (int i = 0; i < s.length; i += 3) {
            float x = s[i] / 2f - s[i + 2] * .1f, y = s[i + 1] / 2f * 1.33f - s[i + 2] * .1f;
            e[0] = Math.min(e[0], x);
            e[1] = Math.min(e[1], y);
            e[2] = Math.max(e[2], x + 1.1f);
            e[3] = Math.max(e[3], y + 1.43f);
        }
        return e;
    }

    private void arrange() {
        float w = x1 - x0, h = y1 - y0;
        // Yatık telefonda yükseklik taşlara kalır, yazılar yana geçer
        wide = side;
        boolean one = w >= 600 * dp;
        head = (h < 500 * dp ? 38 : 52) * dp + (one ? 0 : (h < 500 * dp ? 20 : 28) * dp);
        panel = wide ? Math.max(112 * dp, Math.min(160 * dp, w * .18f)) : 0;
        bl = x0;
        br = x1 - panel;
        bt = y0 + (wide ? 0 : head);
        bb = y1;
        float[] e = extent(game.board.layout);
        float fit = Math.min((br - bl - 16 * dp) / (e[2] - e[0]), (bb - bt - 20 * dp) / (e[3] - e[1]));
        fit = Math.min(fit, 92 * dp);
        tw = Math.round(fit * zoom);
        th = Tiles.height((int) tw);
        td = Tiles.depth((int) tw);
        float full = (e[2] - e[0]) * tw, tall = (e[3] - e[1]) * tw;
        // Tahta ekrandan büyükse yalnızca kenarına kadar kayar
        float mx = Math.max(0, (full - (br - bl)) / 2 + 24 * dp), my = Math.max(0, (tall - (bb - bt)) / 2 + 24 * dp);
        if (zoom <= 1.01f) mx = my = 0;
        panX = Math.max(-mx, Math.min(mx, panX));
        panY = Math.max(-my, Math.min(my, panY));
        ox = Math.round((bl + br - full) / 2 - e[0] * tw + panX);
        oy = Math.round((bt + bb - tall) / 2 - e[1] * tw + panY);
    }

    private float px(int i) {
        int[] s = game.board.spot;
        return ox + s[i * 3] * tw / 2 - s[i * 3 + 2] * td;
    }

    private float py(int i) {
        int[] s = game.board.spot;
        return oy + s[i * 3 + 1] * th / 2 - s[i * 3 + 2] * td;
    }

    /** Yakınlaştırırken (x, y) altındaki yer parmağın altında kalır. */
    private void zoomTo(float z, float x, float y) {
        z = Math.max(1, Math.min(3, z));
        float k = z / zoom, cx = (bl + br) / 2, cy = (bt + bb) / 2;
        panX = (panX + cx - x) * k + x - cx;
        panY = (panY + cy - y) * k + y - cy;
        zoom = z;
        invalidate();
    }

    // --- dokunma ---

    protected boolean silent(int id) {
        return super.silent(id) || id == TOOL || id == PIECE || id == LEVEL || id == RESTART;
    }

    private boolean inGame() {
        return screen == GAME && sheet == NONE && game != null;
    }

    public boolean onTouchEvent(MotionEvent e) {
        int a = e.getAction() & 255;
        float x = e.getX(), y = e.getY();
        if (!holding) {
            if (a == MotionEvent.ACTION_DOWN && inGame()) {
                if (party < PARTY_TIME) {
                    if (party > .3f) endParty();
                    return true;
                }
                if (!game.done && x >= bl && x < br && y >= bt && y < bb && !(wide && x > br)) {
                    feel.wake();
                    keys = false;
                    holding = true;
                    moved = pinching = false;
                    downX = lastX = x;
                    downY = lastY = y;
                    return true;
                }
            }
            return super.onTouchEvent(e);
        }
        if (!inGame()) {
            holding = false;
            return true;
        }
        if (fingers(e) > 1) {
            float dx = finger(e, 1, false) - finger(e, 0, false), dy = finger(e, 1, true) - finger(e, 0, true);
            float s = Math.max(20 * dp, (float) Math.sqrt(dx * dx + dy * dy)), mx = finger(e, 0, false) + dx / 2, my = finger(e, 0, true) + dy / 2;
            if (pinching && a == MotionEvent.ACTION_MOVE) {
                panX += mx - lastX;
                panY += my - lastY;
                zoomTo(zoom * s / spread, mx, my);
            }
            // Parmak eklenince ya da kalkınca ölçü yeniden başlar
            pinching = a == MotionEvent.ACTION_MOVE;
            moved = true;
            spread = s;
            lastX = mx;
            lastY = my;
            return true;
        }
        if (pinching) {
            pinching = false;
            lastX = x;
            lastY = y;
        }
        if (a == MotionEvent.ACTION_MOVE) {
            if (!moved && Math.abs(x - downX) + Math.abs(y - downY) > 12 * dp) {
                moved = true;
                lastX = x;
                lastY = y;
            }
            if (moved && zoom > 1) {
                panX += x - lastX;
                panY += y - lastY;
                lastX = x;
                lastY = y;
                invalidate();
            }
        } else if (a == MotionEvent.ACTION_UP) {
            holding = false;
            if (!moved) {
                int i = find(x, y);
                if (i >= 0) tap(i);
                else {
                    // Boş yere çift dokunuş yakınlaştırır ya da sığdırır
                    long now = SystemClock.uptimeMillis();
                    if (now - emptyTap < 350) zoomTo(zoom > 1.05f ? 1 : 2, x, y);
                    emptyTap = now;
                    endHint();
                    sel = -1;
                }
            }
            invalidate();
        } else if (a == MotionEvent.ACTION_CANCEL) holding = false;
        return true;
    }

    /** Dokunulan taş. Parmak kapalı bir taşa ya da boşluğa denk geldiyse çok yakınındaki serbest taş seçilir. */
    private int find(float x, float y) {
        Board b = game.board;
        int hit = -1, near = -1;
        float least = 9 * dp;
        for (int i = b.n - 1; i >= 0; i--) {
            if (b.kind[i] < 0) continue;
            float l = px(i), t = py(i), dx = Math.max(0, Math.max(l - x, x - l - tw)), dy = Math.max(0, Math.max(t - y, y - t - th)), d = Math.max(dx, dy);
            if (d == 0 && hit < 0) hit = i;
            if (d < least && b.free(i)) {
                least = d;
                near = i;
            }
        }
        return hit >= 0 && b.free(hit) ? hit : near >= 0 ? near : hit;
    }

    protected boolean key(int code, KeyEvent e) {
        if (code == KeyEvent.KEYCODE_BACK) return goBack();
        if (!inGame()) return false;
        if (party < PARTY_TIME) {
            endParty();
            return true;
        }
        switch (code) {
            case KeyEvent.KEYCODE_Z: tool(UNDO); return true;
            case KeyEvent.KEYCODE_Y: tool(REDO); return true;
            case KeyEvent.KEYCODE_H: tool(HINT); return true;
            case KeyEvent.KEYCODE_S: tool(SHUFFLE); return true;
            case KeyEvent.KEYCODE_SPACE: click(ZOOM, 0); return true;
            default: return false;
        }
    }

    protected void action(int id, int a) {
        switch (id) {
            case PLAN:
                // Zar: şu ankinden başka bir diziliş
                if (a < 0) a = (layout + 1 + (int) (Math.random() * (Board.LAYOUTS - 1))) % Board.LAYOUTS;
                layout = statLayout = a;
                store.put("layout", a);
                break;
            case LEVEL: fresh(a); break;
            case DAY: {
                Game g = slots[a + 1];
                String d = today(0);
                if (g != null && g.day.equals(d)) enterGame(a + 1, g, false);
                else {
                    int l = daily(a);
                    g = new Game(l, 1 + a, Long.parseLong(d) + a);
                    g.day = d;
                    store.add("s" + l + (1 + a), 1);
                    enterGame(a + 1, g, true);
                }
                break;
            }
            case RESUME: enterGame(a, slots[a], false); break;
            case TOOL:
                if (sheet == STUCK) closeSheet();
                tool(a);
                break;
            case RESTART:
                game.restart();
                sheet = NONE;
                sel = -1;
                endHint();
                stopClock();
                changed();
                restartClock();
                intro = 0;
                feel.play(Feel.DEAL);
                break;
            case AGAIN:
                show(HOME);
                open(LAYOUT);
                break;
            case PIECE:
                // Yalnızca klavyeden gelir
                if (!game.done) tap(a);
                break;
            case STAT: statLayout = a; break;
            case ZOOM: zoomTo(zoom > 1.05f ? 1 : 2, (bl + br) / 2, (bt + bb) / 2); break;
        }
    }

    // --- çizim ---

    protected void drawScreen(int s) {
        tiles.fresh();
        if (s == HOME) home();
        else if (s == GAME) table();
        else if (s == STATS) stats();
        else how();
    }

    /** Ana ekran ve mağazadaki küçük yığın: altta üç, üstte iki, tepede bir taş. */
    private void pile(float x, float y, int w, int set) {
        int[] k = {20, 4, 13, 34, 31, 27, 11, 32, 1, 39};
        int h = Tiles.height(w), d = Tiles.depth(w);
        float l = x - w * 2, t = y - h;
        for (int i = 0; i < 8; i++) canvas.drawBitmap(tiles.get(k[i], set, w), l + i % 4 * w, t + i / 4 * h, pen);
        canvas.drawBitmap(tiles.get(k[8], set, w), x - w - d, y - h / 2f - d, pen);
        canvas.drawBitmap(tiles.get(k[9], set, w), x - d, y - h / 2f - d, pen);
    }

    private void home() {
        float w = x1 - x0, h = y1 - y0;
        boolean wide = w > h * 1.05f;
        float cw = Math.min(420 * dp, (wide ? w / 2 : w) - 40 * dp);
        float mid = wide ? x0 + w * .75f : x0 + w / 2, l = mid - cw / 2, r = mid + cw / 2;
        int res = resumable();
        float bh = Math.min(58 * dp, h * .1f + 14 * dp), step = bh + 10 * dp;
        float bottom = y1, top = bottom - (wide ? Math.max(12 * dp, (h - step * 3) / 2) : 20 * dp) - step * (res >= 0 ? 3 : 2) + 10 * dp;
        float ax = wide ? x0 + w * .27f : mid, ah = wide ? h : top - y0, u = Math.min(Math.min(64 * dp, ah / 4.6f), (wide ? w / 2 : w) / 5.4f);
        float ay = y0 + (ah - u * 3.75f) / 2;
        canvas.save();
        if (rtl) canvas.scale(-1, 1, ax, 0);
        pile(ax, ay + u * 1.33f, Math.round(u), worn[SET]);
        canvas.restore();
        text("Mahjong", ax, ay + u * 3.45f, Math.min(50 * dp, u * .82f), ink, CENTER, title, wide ? w / 2 - 40 * dp : cw);
        button(l, top, r, top + bh, t("play"), null, SHEET, LAYOUT, true);
        if (res >= 0) button(l, top + step, r, top + step + bh, t("resume"), (cw < 300 * dp ? "" : name(slots[res].board.layout) + ", ") + clock(slots[res].time), RESUME, res, false);
        float y = top + step * (res >= 0 ? 2 : 1);
        int n = 0;
        for (int i = 1; i < 3; i++) if (slots[i] != null && slots[i].done && slots[i].day.equals(today(0))) n++;
        button(l, y, r, y + bh, t("daily"), n + "/2", SHEET, DAILY, false);
    }

    private void table() {
        if (game == null) return;
        carpet(worn[TABLE], -getWidth(), 0, 2 * getWidth(), getHeight(), 0);
        arrange();
        Board b = game.board;
        canvas.save();
        canvas.clipRect(bl, zoom > 1 ? bt : 0, br, bb);
        gone = run(gone, .26f);
        mixing = run(mixing, .4f);
        if (intro < 9) {
            intro += dt;
            more();
            if (intro > 1.1f) intro = 9;
        }
        if (shake > 0) {
            shake = Math.max(0, shake - dt / .3f);
            more();
        }
        int w = (int) tw, veil = darkFelt ? 0x66000000 : 0x3C3A3A48;
        float r = tw * .14f;
        for (int i = 0; i < b.n; i++) {
            int k = mixing < .5f ? old[i] : b.kind[i];
            if (k < 0) continue;
            float x = px(i), y = py(i), alpha = 1;
            if (x > br || y > bb || x + tw + td < bl || y + th + td < 0) continue;
            if (intro < 9) {
                // Taşlar alttan başlayarak yerine iner
                float e = Math.max(0, Math.min(1, (intro - .7f * i / b.n) / .35f));
                if (e <= 0) continue;
                alpha = e;
                y -= (1 - ease(e)) * 46 * dp;
            }
            if (i == shaken && shake > 0) x += Math.sin(shake * 18) * shake * 4 * dp;
            if (i == sel) {
                x -= td * .5f;
                y -= td * .5f;
            }
            Bitmap m = tiles.held(k, worn[SET], w);
            // Alttaki katın üstüne düşen yumuşak gölge
            if (b.spot[i * 3 + 2] > 0 || i == sel) box(x + td, y + td, x + tw + td * 1.7f, y + th + td * 1.7f, r, 0x26000000);
            if (alpha < 1) pen.setAlpha((int) (255 * alpha));
            if (mixing < 1) {
                canvas.save();
                canvas.scale(Math.max(.03f, Math.abs(1 - 2 * mixing)), 1, x + tw / 2, 0);
                canvas.drawBitmap(m, x, y, pen);
                canvas.restore();
            } else canvas.drawBitmap(m, x, y, pen);
            if (alpha < 1) pen.setAlpha(255);
            if (mixing < 1 || intro < 9) continue;
            if (set[FREE] == 1 && !b.free(i)) box(x, y, x + tw, y + th, r, veil);
            if (i == sel || i == hintA || i == hintB) frame(x, y, x + tw, y + th, r, Math.max(2.5f * dp, tw * .08f), accent);
        }
        if (gone < 1) for (int i = 0; i < 2; i++) {
            // Kalkan çift büyüyerek silinir
            Bitmap m = tiles.held(goneKind[i], worn[SET], w);
            float x = px(goneAt[i]) + tw / 2, y = py(goneAt[i]) + th / 2, s = 1 + .35f * ease(gone);
            canvas.save();
            canvas.translate(x, y - ease(gone) * 10 * dp);
            canvas.scale(s, s);
            pen.setAlpha((int) (255 * (1 - gone)));
            canvas.drawBitmap(m, -tw / 2, -th / 2, pen);
            pen.setAlpha(255);
            canvas.restore();
        }
        canvas.restore();
        header();
        if (party < PARTY_TIME) {
            party += dt;
            more();
            if (party > 0) celebrate(party);
            if (party >= PARTY_TIME) endParty();
        }
        // Klavye ve trackball odağı için; dokunma bunları kullanmaz
        for (int i = 0; i < b.n; i++) if (b.free(i)) hit(px(i), py(i), px(i) + tw, py(i) + th, PIECE, i, false);
        zoomKey();
    }

    private float lensX, lensY;

    private void zoomKey() {
        icon(lens, lensX, lensY, 24 * dp, zoom > 1.05f ? mix(accent, onFelt, .25f) : onFelt);
        if (zoom <= 1.05f) icon(plus, lensX, lensY, 24 * dp, onFelt);
        hit(lensX - 24 * dp, lensY - 22 * dp, lensX + 24 * dp, lensY + 22 * dp, ZOOM, 0, false);
    }

    private void endParty() {
        party = 99;
        open(WON);
    }

    /** Kazanınca taşlar ortadan dalga dalga dağılır. */
    private void celebrate(float t) {
        float W = br - bl, H = bb - bt, cx = (bl + br) / 2, cy = bt + H * .45f;
        int w = Math.round(Math.min(46 * dp, W / 8));
        for (int i = 0; i < 48; i++) {
            float u = (t - i / 12 * .28f) / 1.25f;
            if (u <= 0 || u >= 1) continue;
            double a = (i % 12 + i / 12 * .5) * Math.PI / 6;
            float far = ease(u) * Math.min(W, H) * (.32f + .1f * (i / 12)), s = Math.min(1, u * 5) * (u > .7f ? Math.max(.01f, (1 - u) / .3f) : 1);
            Bitmap b = tiles.get((i * 5 + 3) % Board.KINDS, worn[SET], w);
            canvas.save();
            canvas.translate(cx + far * (float) Math.cos(a), cy + far * (float) Math.sin(a) + u * u * H * .1f);
            canvas.rotate((i % 2 == 0 ? 1 : -1) * 50 * u);
            canvas.scale(s, s);
            canvas.drawBitmap(b, -b.getWidth() / 2f, -b.getHeight() / 2f, pen);
            canvas.restore();
        }
    }

    private void header() {
        sync();
        String title = name(game.board.layout), level = t("level" + game.level), left = t("tiles") + " " + game.board.count(), time = set[TIMER] == 1 ? clock(game.time) : "";
        if (wide) {
            float l = br + 8 * dp, r = x1 - 8 * dp, y = y0 + 30 * dp;
            mirror((l + r) / 2);
            text(title, l, y, 19 * dp, onFelt, LEFT, bold, r - l);
            text(level, l, y + 32 * dp, 15 * dp, onFelt, LEFT, normal, r - l);
            text(left, l, y + 57 * dp, 15 * dp, dimFelt, LEFT, normal, r - l);
            if (time.length() > 0) text(time, l, y + 82 * dp, 15 * dp, dimFelt, LEFT, normal, r - l);
            unmirror();
            lensX = rtl ? r - 14 * dp : l + 14 * dp;
            lensY = bb - 30 * dp;
            return;
        }
        float a = x0 + 18 * dp, z = x1 - 18 * dp, y;
        lensX = rtl ? a + 12 * dp : z - 12 * dp;
        mirror((a + z) / 2);
        if (x1 - x0 >= 600 * dp) {
            y = y0 + head / 2;
            float w = (z - a) * .5f;
            text(title + ", " + level, a, y, 21 * dp, onFelt, LEFT, bold, w);
            text(left + (time.length() > 0 ? "   " + time : ""), z - 44 * dp, y, 16 * dp, dimFelt, RIGHT, normal, w - 60 * dp);
        } else {
            float top = head * .65f;
            y = y0 + top * .56f;
            text(title + ", " + level, a, y, (top > 45 * dp ? 21 : 19) * dp, onFelt, LEFT, bold, z - a - 44 * dp);
            text(left, a, y0 + top + (head - top) / 2 - 3 * dp, 14 * dp, dimFelt, LEFT, normal, (z - a) * .6f);
            text(time, z, y0 + top + (head - top) / 2 - 3 * dp, 14 * dp, dimFelt, RIGHT, normal, 0);
        }
        unmirror();
        lensY = y;
    }

    protected void tools() {
        boolean on = game != null && !game.done;
        slot(1, 6, undo, on && game.canUndo(), false, TOOL, UNDO);
        slot(2, 6, redo, on && game.canRedo(), false, TOOL, REDO);
        slot(3, 6, mixer, on, false, TOOL, SHUFFLE);
        slot(4, 6, bulb, on, hintA >= 0, TOOL, HINT);
        slot(5, 6, dots, true, false, SHEET, MENU);
    }

    /** Dizilişin küçük resmi: üst katlar koyulaşır. */
    private void mini(int l, float x, float y, float w, float h, int base, int top) {
        float[] e = extent(l);
        float u = Math.min(w / (e[2] - e[0]), h / (e[3] - e[1]));
        float ax = x - (e[2] - e[0]) * u / 2 - e[0] * u, ay = y - (e[3] - e[1]) * u / 2 - e[1] * u, gap = Math.max(.6f, u * .09f);
        int[] s = Board.spots(l);
        for (int i = 0; i < s.length; i += 3) {
            int z = s[i + 2];
            float a = ax + (s[i] / 2f - z * .1f) * u, b = ay + (s[i + 1] / 2f * 1.33f - z * .1f) * u;
            paint.setColor(mix(base, top, Math.min(1, .25f + z * .22f)));
            canvas.drawRect(a + gap, b + gap, a + u, b + u * 1.33f, paint);
        }
    }

    // --- paneller ---

    /** Alçak ekranda seviye düğmeleri tek sırada durur. */
    private boolean tight(float full) {
        return full < 420 * dp;
    }

    protected float sheetHeight(float full) {
        switch (sheet) {
            case LAYOUT: return Math.min(full, (tight(full) ? 40 + 2 * 84 + 10 + 52 : 44 + 2 * 92 + 12 + 2 * 66) * dp);
            case MENU: return 44 * dp + rows(4, full - 44 * dp);
            case DAILY: return 44 * dp + rows(2, full - 44 * dp);
            case STUCK: return 44 * dp + rows(3, full - 44 * dp);
            default: {
                float extra = (146 + 26 * bits(wonBadges)) * dp;
                return extra + rows(2, full - extra);
            }
        }
    }

    protected void drawSheet(float l, float y, float r, float h) {
        float full = y1 - y0 - 60 * dp;
        if (sheet == LAYOUT) {
            plans(l, y, r, h, tight(full));
            return;
        }
        if (sheet == WON) {
            float extra = (146 + 26 * bits(wonBadges)) * dp, c = (l + r) / 2, bh = row(2, full - extra);
            String id = "" + game.board.layout + game.level;
            text(t("won"), c, y + 18 * dp, 30 * dp, ink, CENTER, bold, r - l);
            figures(new String[] {clock(game.time), clock(store.num("b" + id, 0)), "+" + wonCoins}, new String[] {t("time"), t(wonBest ? "newBest" : "best"), t("coins")},
                    2, wonBest ? 1 : -1, l, y + 68 * dp, r);
            float yy = y + 126 * dp;
            for (int i = 0; i < BADGES; i++) if ((wonBadges >> i & 1) != 0) {
                text(t("badgeWon", badge(i), ""), c, yy, 16 * dp, mine, CENTER, normal, r - l);
                yy += 26 * dp;
            }
            y += extra;
            button(l, y, r, y + bh, t("again"), null, AGAIN, 0, true);
            button(l, y + bh + 10 * dp, r, y + 2 * bh + 10 * dp, t("home"), null, GO, HOME, false);
            return;
        }
        heading(t(sheet == MENU ? "menu" : sheet == DAILY ? "daily" : "stuck"), l, y, r);
        y += 44 * dp;
        int n = sheet == MENU ? 4 : sheet == DAILY ? 2 : 3;
        float bh = row(n, full - 44 * dp), step = bh + 10 * dp;
        if (sheet == MENU) {
            button(l, y, r, y + bh, t("again"), "", AGAIN, 0, false);
            button(l, y + step, r, y + step + bh, t("restart"), "", RESTART, 0, false);
            button(l, y + step * 2, r, y + step * 2 + bh, t("how"), "", GO, HOW, false);
            button(l, y + step * 3, r, y + step * 3 + bh, t("delete"), "", SHEET, SURE, false);
        } else if (sheet == STUCK) {
            button(l, y, r, y + bh, t("shuffle"), null, TOOL, SHUFFLE, true);
            button(l, y + step, r, y + step + bh, t("undo"), null, TOOL, UNDO, false);
            button(l, y + step * 2, r, y + step * 2 + bh, t("restart"), null, RESTART, 0, false);
        } else for (int i = 0; i < 2; i++, y += step) {
            Game g = slots[i + 1];
            boolean now = g != null && g.day.equals(today(0)), over = now && g.done;
            button(l, y, r, y + bh, name(now ? g.board.layout : daily(i)), now ? clock(g.time) : t("level" + (1 + i)), over ? SWALLOW : DAY, i, false);
            if (over) icon(check, r - 84 * dp, y + bh / 2, 24 * dp, mine);
        }
    }

    /** Diziliş seçimi; seviyeye dokununca oyun başlar. */
    private void plans(float l, float y, float r, float h, boolean tight) {
        float u = dp * Math.min(1, h / ((tight ? 270 : 372) * dp)), cell = (tight ? 84 : 92) * u, w = (r - l + 8 * u) / 4;
        float s = 48 * u, x = r - s;
        box(x, y - 7 * u, r, y + 35 * u, 13 * u, pressed(PLAN, -1) ? mix(tile, ink, .1f) : tile);
        icon(die, r - s / 2, y + 14 * u, 25 * u, mine);
        hit(x - 6 * u, y - 14 * u, r + 6 * u, y + 38 * u, PLAN, -1, false);
        float side = text(name(layout), x - 12 * u, y + 14 * u, 16 * u, mine, RIGHT, bold, (r - l - s) * .5f);
        text(t("layout"), l + 4 * u, y + 14 * u, 20 * u, ink, LEFT, bold, x - l - side - 28 * u);
        y += (tight ? 40 : 44) * u;
        for (int i = 0; i < Board.LAYOUTS; i++) {
            float a = l + i % 4 * w, t = y + i / 4 * cell;
            boolean on = i == layout;
            box(a, t, a + w - 8 * u, t + cell - 8 * u, 14 * u, pressed(PLAN, i) ? mix(tile, ink, .1f) : tile);
            if (on) frame(a, t, a + w - 8 * u, t + cell - 8 * u, 14 * u, 2.5f * u, accent);
            mini(i, a + (w - 8 * u) / 2, t + cell / 2 - 4 * u, w - 30 * u, cell - 28 * u, tile, on ? accent : ink);
            hit(a - 4 * u, t - 4 * u, a + w - 4 * u, t + cell - 4 * u, PLAN, i, false);
        }
        y += 2 * cell + (tight ? 2 : 4) * u;
        int cols = tight ? 4 : 2;
        float bw = (r - l + 10 * u) / cols, bh = (tight ? 52 : 56) * u;
        for (int i = 0; i < LEVELS; i++) {
            float a = l + i % cols * bw, t = y + i / cols * (bh + 10 * u);
            button(a, t, a + bw - 10 * u, t + bh, t("level" + i), null, LEVEL, i, false);
        }
    }

    // --- sayfalar ---

    private void stats() {
        float l = column(520), rr = x0 + x1 - l, y = page(60 * dp), w = rr - l;
        int started = 0, won = 0;
        for (int i = 0; i < Board.LAYOUTS; i++) {
            won += wins(i);
            for (int v = 0; v < LEVELS; v++) started += store.num("s" + i + v, 0);
        }
        String last = store.text("lastDay");
        int streak = last.equals(today(0)) || last.equals(today(1)) ? store.num("streak", 0) : 0;
        box(l, y, rr, y + 84 * dp, 16 * dp, tile);
        figures(new String[] {"" + started, "" + won, "" + streak, "" + store.num("coins", 0)}, new String[] {t("played"), t("solved"), t("streak"), t("coins")}, 3, -1, l, y + 32 * dp, rr);
        y += 96 * dp;
        float iw = w / Board.LAYOUTS;
        for (int i = 0; i < Board.LAYOUTS; i++) {
            boolean on = i == statLayout;
            if (on) box(l + iw * i + dp, y, l + iw * (i + 1) - dp, y + 44 * dp, 12 * dp, accent);
            mini(i, l + iw * (i + .5f), y + 22 * dp, iw - 12 * dp, 30 * dp, on ? accent : bg, on ? onAccent : ink);
            hit(l + iw * i, y, l + iw * (i + 1), y + 44 * dp, STAT, i, false);
        }
        y += 54 * dp;
        float rh = 44 * dp;
        box(l, y, rr, y + rh * (LEVELS + 1), 16 * dp, tile);
        float[] col = {l + 16 * dp, l + w * .55f, l + w * .76f, rr - 16 * dp};
        text(name(statLayout), col[0], y + rh / 2, 17 * dp, mine, LEFT, bold, w * .31f);
        String[] head = {t("solved"), t("best"), t("average")};
        for (int i = 0; i < 3; i++) text(head[i], col[i + 1], y + rh / 2, 13 * dp, muted, RIGHT, normal, w * .18f);
        for (int v = 0; v < LEVELS; v++) {
            float m = y + rh * (v + 1.5f);
            String id = "" + statLayout + v;
            int c = store.num("w" + id, 0);
            rule(l, y + rh * (v + 1), rr);
            text(t("level" + v), col[0], m, 17 * dp, ink, LEFT, normal, w * .34f);
            text("" + c, col[1], m, 17 * dp, ink, RIGHT, normal, 0);
            text(c == 0 ? "-" : clock(store.num("b" + id, 0)), col[2], m, 17 * dp, ink, RIGHT, normal, 0);
            text(c == 0 ? "-" : clock(store.num("t" + id, 0) / c), col[3], m, 17 * dp, ink, RIGHT, normal, 0);
        }
        y += rh * (LEVELS + 1) + 24 * dp;
        int have = store.num("badges", 0);
        text(t("badges"), l + 4 * dp, y, 20 * dp, ink, LEFT, bold, 0);
        text(bits(have) + "/" + BADGES, rr - 4 * dp, y, 15 * dp, muted, RIGHT, normal, 0);
        y += 20 * dp;
        box(l, y, rr, y + 46 * dp * BADGES, 16 * dp, tile);
        for (int i = 0; i < BADGES; i++, y += 46 * dp) {
            boolean got = (have >> i & 1) != 0;
            float m = y + 23 * dp;
            box(l + 14 * dp, m - 13 * dp, l + 40 * dp, m + 13 * dp, 8 * dp, got ? accent : mix(tile, line, .7f));
            if (got) icon(check, l + 27 * dp, m, 18 * dp, onAccent);
            text(badge(i), l + 54 * dp, m, 17 * dp, got ? ink : muted, LEFT, normal, w - 70 * dp);
        }
        endPage(y, t("stats"));
    }

    protected void swatch(int g, int i, float x, float y) {
        if (g == SET) {
            int w = Math.round(33 * dp);
            canvas.drawBitmap(tiles.get(13, i, w), x - w * .56f, y - w * .73f, pen);
            return;
        }
        float s = 19 * dp;
        carpet(i, x - s, y - s, x + s, y + s, 10 * dp);
        frame(x - s, y - s, x + s, y + s, 10 * dp, dp, line);
    }

    protected void sample(float l, float t, float r, float b) {
        tiles.accent = accent;
        tiles.fresh();
        carpet(look(TABLE), l, t, r, b, 16 * dp);
        float w = Math.min((b - t) * .8f / 2.8f, (r - l) / 8.5f);
        canvas.save();
        if (rtl) canvas.scale(-1, 1, (l + r) / 2, 0);
        int set = look(SET), z = Math.round(w), h = Tiles.height(z), d = Tiles.depth(z);
        int[] k = {0, 9, 18, 31, 34, 38, 27, 5, 16, 22, 33, 32, 41, 36};
        float x = (l + r - z * 7 - d) / 2, y = (t + b - 2 * h - d) / 2;
        for (int i = 0; i < 14; i++) canvas.drawBitmap(tiles.get(k[i], set, z), Math.round(x) + i % 7 * z, Math.round(y) + i / 7 * h, pen);
        canvas.restore();
    }

    private void how() {
        float l = column(520), rr = x0 + x1 - l, y = page(60 * dp), w = rr - l - 32 * dp;
        String s = t("howText");
        float h = paragraph(s, 0, 0, w, 16 * dp, 0, false) + 58 * dp;
        box(l, y, rr, y + h, 16 * dp, tile);
        text(t("howPlay"), l + 16 * dp, y + 26 * dp, 18 * dp, ink, LEFT, bold, w);
        paragraph(s, l + 16 * dp, y + 44 * dp, w, 16 * dp, ink, true);
        y += h + 10 * dp;
        // Birbiriyle eşleşen çiçekler ve mevsimler
        for (int g = 0; g < 2; g++) {
            int z = Math.round(Math.min(52 * dp, w / 5));
            box(l, y, rr, y + 1.46f * z + 28 * dp, 16 * dp, tile);
            for (int i = 0; i < 4; i++) canvas.drawBitmap(tiles.get(34 + g * 4 + i, worn[SET], z), Math.round((l + rr) / 2 + (i - 2) * 1.25f * z + .06f * z), Math.round(y + 14 * dp), pen);
            y += 1.46f * z + 38 * dp;
        }
        endPage(y, t("how"));
    }
}
