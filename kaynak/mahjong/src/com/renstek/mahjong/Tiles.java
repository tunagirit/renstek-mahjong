package com.renstek.mahjong;

import android.content.res.AssetManager;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import java.util.HashMap;

/** Taşların çizimi: 42 yüz, 12 taş seti. Her taş kalınlığıyla birlikte bir kez çizilip resim olarak saklanır. */
final class Tiles {
    static final int SETS = 12;
    private static final int KARO = 0, CLASSIC = 1, CONTRAST = 2, LARGE = 3, OUTLINE = 4, PASTEL = 5, PIXEL = 6, ELEGANT = 7, WOOD = 8, JADE = 9, NIGHT = 10, BAND = 11;
    private static final int WHITE = 0xFFFFFFFF, BLACK = 0xFF1B1B1D;
    private static final String NUMBERS = "一二三四五六七八九", HONORS = "東南西北中發", LETTERS = "ESWN";
    // Satır satır kaç çubuk ve kaç daire olduğu
    private static final int[][] STICKS = {{1}, {1, 1}, {1, 2}, {2, 2}, {2, 1, 2}, {3, 3}, {1, 3, 3}, {4, 4}, {3, 3, 3}}, DOTS = {{1}, {1, 1}, {1, 1, 1}, {2, 2}, {2, 1, 2}, {2, 2, 2}, {3, 2, 2}, {2, 2, 2, 2}, {3, 3, 3}};
    /** Setin yüzü, yan yüzün üstü ve altı, yazı; sonra çubuk, daire ve kırmızı. 0: koddan hesaplanır. */
    private static final int[][] LOOK = {{WHITE, 0xFFD9D9DF, 0, BLACK, 0xFF23834A, 0xFF1F6FD0, 0xFFCF1F2E}, {0xFFFFFAEC, 0xFFE4D9BC, 0xFF1F7A4D, 0xFF1F2A44, 0xFF1E7A43, 0xFF1E4F9A, 0xFFC02328},
            {WHITE, 0xFFC9C9CF, 0xFF1B1B1D, 0xFF000000, 0xFF00652E, 0xFF0A3FB4, 0xFFC80016}, {WHITE, 0xFFD9D9DF, 0xFF8A8D99, BLACK, 0xFF1F7F44, 0xFF1F66C4, 0xFFC8202E},
            {WHITE, 0xFFD9D9DF, 0xFFB9BCC8, BLACK, 0xFF23834A, 0xFF1F6FD0, 0xFFCF1F2E}, {0, 0xFFD3D6E4, 0xFFA9AFCB, 0xFF2E3A66, 0xFF1F6B3D, 0xFF2D5DA8, 0xFFB3203A},
            {0xFFF4F4E4, 0xFFC9C9B0, 0xFF4B4E68, 0xFF26273A, 0xFF1F8A3C, 0xFF2457C8, 0xFFD02840}, {0xFFFCF6EA, 0xFFE6D6B4, 0xFFB08A3C, 0xFF3A2C1A, 0xFF3F6B4A, 0xFF34548A, 0xFF9C2F35},
            {0xFFC58F57, 0xFF9D6B3B, 0xFF6F4726, 0xFF3B2212, 0xFF2F4A1E, 0xFF223B5E, 0xFF7E1A16}, {0xFF9FD3B4, 0xFF6FAF8C, 0xFF3E7F61, 0xFF123A2A, 0xFF0D5A34, 0xFF114A74, 0xFF8F1B2A},
            {0xFF2C2E38, 0xFF1D1E26, 0xFF0F1015, 0xFFF1F1F3, 0xFF6FD694, 0xFF7DB5FF, 0xFFFF7C84}, {WHITE, 0xFFD9D9DF, 0xFF70748A, BLACK, 0xFF23834A, 0xFF1F6FD0, 0xFFCF1F2E}};
    private static final int[] PASTEL_FACE = {0xFFDCF0DF, 0xFFDDE8FA, 0xFFFBE0E3, 0xFFFFF0D6, 0xFFEDE2F7};
    private static final Path SPROUT = App.path("M 12 22 L 12 10 M 12 12 C 12 6 8 4 3 4 C 3 10 7 12 12 12 Z M 12 15 C 12 9 16 7 21 7 C 21 13 17 15 12 15 Z"),
            LEAF = App.path("M 12 2 L 14.500 7 L 19 5.500 L 18 10.500 L 22 13 L 17 15 L 17.500 18.500 L 12 17 L 6.500 18.500 L 7 15 L 2 13 L 6 10.500 L 5 5.500 L 9.500 7 Z");

    private final AssetManager assets;
    private final Typeface bold;
    private Typeface china, pixel, elegant;
    private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG), flat = new Paint();
    private final RectF rect = new RectF();
    private final Rect bounds = new Rect();
    private final Matrix matrix = new Matrix();
    private final Path scaled = new Path();
    private final HashMap made = new HashMap();
    private String look = "";
    private int size;
    private Canvas g;
    /** Yüzün eni yüze bölünmüş: bütün ölçüler 100 x 133 kutudadır. */
    private float u;
    private int style, face, ink;
    private int[] c;

    int accent, blind;
    boolean dark;

    Tiles(AssetManager a, Typeface bold) {
        assets = a;
        this.bold = bold;
    }

    static int height(int w) {
        return Math.round(w * 1.33f);
    }

    /** Taşın kalınlığı; üst kat bu kadar sola ve yukarı kayar. */
    static int depth(int w) {
        return Math.max(2, Math.round(w * .1f));
    }

    private final Bitmap[] hand = new Bitmap[Board.KINDS];
    private int handSet = -1, handWidth;

    void fresh() {
        String s = accent + "," + blind + "," + dark;
        if (s.equals(look) && size < 6000000) return;
        look = s;
        size = 0;
        made.clear();
        handSet = -1;
    }

    /** Oyundaki taş; her karede metinle aranmaz. */
    Bitmap held(int kind, int set, int w) {
        if (set != handSet || w != handWidth) {
            for (int i = 0; i < hand.length; i++) hand[i] = null;
            handSet = set;
            handWidth = w;
        }
        if (hand[kind] == null) hand[kind] = draw(kind, set, w);
        return hand[kind];
    }

    Bitmap get(int kind, int set, int w) {
        String key = kind + " " + set + " " + w;
        Bitmap b = (Bitmap) made.get(key);
        if (b == null) {
            b = draw(kind, set, w);
            size += b.getWidth() * b.getHeight();
            made.put(key, b);
        }
        return b;
    }

    // --- parçalar ---

    private void fill(int color) {
        p.setStyle(Paint.Style.FILL);
        p.setColor(color);
    }

    private void line(float w, int color) {
        p.setStyle(Paint.Style.STROKE);
        p.setStrokeWidth(w * u);
        p.setStrokeCap(Paint.Cap.ROUND);
        p.setStrokeJoin(Paint.Join.ROUND);
        p.setColor(color);
    }

    private void box(float l, float t, float r, float b, float rad) {
        rect.set(l * u, t * u, r * u, b * u);
        g.drawRoundRect(rect, rad * u, rad * u, p);
    }

    private void disc(float x, float y, float r, int color) {
        fill(color);
        g.drawCircle(x * u, y * u, r * u, p);
    }

    private void shape(Path s, float x, float y, float z, float w, int color) {
        matrix.setScale(z * u / 24, z * u / 24);
        matrix.postTranslate((x - z / 2) * u, (y - z / 2) * u);
        s.transform(matrix, scaled);
        if (w > 0) line(w, color);
        else fill(color);
        g.drawPath(scaled, p);
    }

    /** Harfi ya da rakamı (x, y) ortasına, tam z yüksekliğinde çizer. */
    private void glyph(String s, float x, float y, float z, int color, Typeface f) {
        p.setTypeface(f);
        p.setTextSize(100);
        p.getTextBounds(s, 0, s.length(), bounds);
        float k = z * u / Math.max(20, Math.max(bounds.height(), bounds.width() * .9f)) * 100;
        p.setTextSize(k);
        // Karmaşık Çince harflerin kenar çizgileri iç içe geçer; onlar hep dolu çizilir
        fill(color);
        g.drawText(s, x * u - (bounds.left + bounds.right) / 200f * k, y * u - (bounds.top + bounds.bottom) / 200f * k, p);
    }

    private Typeface china() {
        return china != null ? china : (china = Typeface.createFromAsset(assets, "tas.ttf"));
    }

    private Typeface digits() {
        if (style == PIXEL) return pixel != null ? pixel : (pixel = Typeface.createFromAsset(assets, "piksel.ttf"));
        if (style == ELEGANT) return elegant != null ? elegant : (elegant = Typeface.createFromAsset(assets, "zarif.ttf"));
        return bold;
    }

    // --- taş ---

    private Bitmap draw(int kind, int set, int w) {
        int h = height(w), d = depth(w);
        Bitmap b = Bitmap.createBitmap(w + d, h + d, Bitmap.Config.ARGB_8888);
        g = new Canvas(b);
        style = set;
        c = LOOK[set];
        face = c[0];
        ink = c[3];
        if (set == PASTEL) face = PASTEL_FACE[kind < 27 ? kind / 9 : kind < 34 ? 3 : 4];
        int upper = c[1], low = c[2] == 0 ? accent : c[2];
        if (set == KARO && dark) {
            face = 0xFF41434E;
            upper = 0xFF2A2B33;
            ink = 0xFFF1F1F3;
        }
        float r = w * (set == PIXEL ? 0 : set == CONTRAST || set == WOOD ? .09f : .14f);
        // Yan yüz: altta setin sırt rengi, üstte yüzün koyusu
        p.setStyle(Paint.Style.FILL);
        for (int i = d; i > 0; i--) {
            p.setColor(i == d ? App.mix(low, 0xFF000000, .25f) : i > d * .45f ? low : upper);
            rect.set(i, i, w + i, h + i);
            g.drawRoundRect(rect, r, r, p);
        }
        float e = Math.max(1, w * .022f);
        rect.set(0, 0, w, h);
        p.setColor(App.mix(face, App.lum(face) < 90 ? WHITE : 0xFF000000, set == CONTRAST ? .75f : .2f));
        g.drawRoundRect(rect, r, r, p);
        rect.set(e, e, w - e, h - e);
        p.setColor(face);
        g.drawRoundRect(rect, r - e * .6f, r - e * .6f, p);
        if (set == PIXEL) {
            // Küçük çizilir, kareler büyütülür
            Canvas big = g;
            int n = 30;
            Bitmap small = Bitmap.createBitmap(n, height(n), Bitmap.Config.ARGB_8888);
            g = new Canvas(small);
            u = n / 100f;
            p.setAntiAlias(false);
            art(kind);
            p.setAntiAlias(true);
            rect.set(0, 0, w, h);
            big.drawBitmap(small, null, rect, flat);
            small.recycle();
        } else {
            u = w / 100f;
            art(kind);
        }
        return b;
    }

    /** Takım rengi: 0 çubuk, 1 daire, 2 kırmızı. Renk körü modunda kırmızı ile yeşil birbirine kalmaz. */
    private int tint(int i) {
        if (blind == 4) return ink;
        int v = c[4 + i];
        if (style == KARO && dark) v = LOOK[NIGHT][4 + i];
        if (blind == 1 || blind == 2) v = i == 0 ? App.lum(face) < 90 ? 0xFF56B4E9 : 0xFF0072B2 : i == 1 ? ink : App.lum(face) < 90 ? 0xFFF0A030 : 0xFFB04A00;
        if (blind == 3 && i == 1) v = ink;
        return v;
    }

    private void art(int k) {
        int green = tint(0), blue = tint(1), red = tint(2);
        if (style == ELEGANT) {
            line(1.6f, 0xFFB08A3C);
            box(6, 6, 94, 127, 9);
        }
        if (style == BAND) {
            int v = k < 9 ? green : k < 18 ? blue : k < 27 ? red : k < 34 ? ink : 0xFFB0781E;
            fill(v);
            g.save();
            g.clipRect(0, 112 * u, 100 * u, 133 * u);
            box(2.2f, 60, 97.8f, 130.800f, 13);
            g.restore();
            g.save();
            g.scale(.88f, .88f, 50 * u, 0);
            g.translate(0, 2 * u);
            face(k, green, blue, red);
            g.restore();
        } else face(k, green, blue, red);
        p.setStyle(Paint.Style.FILL);
    }

    private void face(int k, int green, int blue, int red) {
        boolean big = style == LARGE || style == PIXEL || style == ELEGANT;
        if (k < 27 && big) {
            int s = k / 9, v = s == 0 ? green : s == 1 ? blue : red;
            glyph("" + (k % 9 + 1), 50, 47, 60, v, digits());
            if (s == 0) for (int i = 0; i < 3; i++) stick(30 + i * 20, 103, 10, 30, v);
            else if (s == 1) for (int i = 0; i < 2; i++) dot(34 + i * 32, 103, 13, v);
            else glyph("萬", 50, 103, 34, v, china());
        } else if (k == 0) {
            // Tek çubuk iri çizilir
            for (int i = 0; i < 3; i++) stick(50, 30 + i * 36.5f, 22, 34, i == 1 ? red : green);
        } else if (k < 9) {
            int[] row = STICKS[k];
            float h = Math.min(44, 106f / row.length - 4);
            for (int i = 0; i < row.length; i++) for (int j = 0; j < row[i]; j++) {
                float gap = row[i] == 4 ? 20 : 25;
                // 5, 7 ve 9'da ortadaki çubuk kırmızıdır
                boolean odd = k == 4 && i == 1 || k == 6 && i == 0 || k == 8 && j == 1;
                stick(50 + (j - (row[i] - 1) / 2f) * gap, 66.5f + (i - (row.length - 1) / 2f) * (h + 5), 12, h, odd ? red : k == 7 && i == 1 ? blue : green);
            }
        } else if (k == 9) {
            dot(50, 66.5f, 34, blue);
            for (int i = 0; i < 8; i++) {
                double a = i * Math.PI / 4;
                disc(50 + 20 * (float) Math.cos(a), 66.5f + 20 * (float) Math.sin(a), 4.500f, green);
            }
            disc(50, 66.5f, 9, red);
        } else if (k < 18) {
            int n = k - 9;
            int[] row = DOTS[n];
            float z = row.length == 4 ? 13 : 14.500f, step = row.length == 4 ? 29 : row.length == 2 ? 50 : 36;
            for (int i = 0; i < row.length; i++) for (int j = 0; j < row[i]; j++) {
                float x = n == 2 ? 24 + i * 26 : n == 6 && i == 0 ? 22 + j * 28 : 50 + (j - (row[i] - 1) / 2f) * (row[i] == 3 ? 29 : 38);
                float y = 66.5f + (i - (row.length - 1) / 2f) * step + (n == 6 && i == 0 ? (j - 1) * 9 : 0);
                int v = n == 1 || n == 3 ? i == 0 ? green : blue : n == 7 ? blue : i == 0 ? blue : i == 1 ? red : green;
                dot(x, y, z, n == 6 && i > 0 ? red : v);
            }
        } else if (k < 27) {
            if (style == KARO || style == CONTRAST || style == PASTEL) glyph("" + (k - 17), 50, 38, 48, ink, bold);
            else {
                glyph(NUMBERS.substring(k - 18, k - 17), 54, 36, 46, style == BAND || style == NIGHT ? ink : blue, china());
                glyph("" + (k - 17), 15, 17, 15, App.mix(face, ink, .7f), bold);
            }
            glyph("萬", 50, 94, 50, red, china());
        } else if (k < 31) {
            glyph(HONORS.substring(k - 27, k - 26), 50, 72, 72, k == 27 ? blue : k == 28 ? red : k == 29 ? green : ink, china());
            if (style != PIXEL) glyph(LETTERS.substring(k - 27, k - 26), 15, 18, 16, App.mix(face, ink, .7f), bold);
        } else if (k < 33) glyph(HONORS.substring(k - 27, k - 26), 50, 66.5f, 80, k == 31 ? red : green, china());
        else if (k == 33) {
            line(7, blue);
            box(19, 23, 81, 110, 7);
            line(2.500f, blue);
            box(30, 34, 70, 99, 4);
        } else if (k < 38) flower(k - 34);
        else season(k - 38);
    }

    private void stick(float x, float y, float w, float h, int v) {
        if (style == OUTLINE) {
            line(3.4f, v);
            box(x - w / 2 + 1, y - h / 2 + 1, x + w / 2 - 1, y + h / 2 - 1, 4);
            g.drawLine((x - w / 2) * u, y * u, (x + w / 2) * u, y * u, p);
            return;
        }
        fill(v);
        box(x - w / 2, y - h / 2, x + w / 2, y - 1.300f, 4);
        box(x - w / 2, y + 1.300f, x + w / 2, y + h / 2, 4);
        // Boğumlar
        line(2.400f, v);
        g.drawLine((x - w * .3f) * u, y * u, (x + w * .3f) * u, y * u, p);
    }

    private void dot(float x, float y, float r, int v) {
        if (style == OUTLINE) {
            line(3.4f, v);
            g.drawCircle(x * u, y * u, (r - 2) * u, p);
            g.drawCircle(x * u, y * u, r * .35f * u, p);
            return;
        }
        disc(x, y, r, v);
        disc(x, y, r * .62f, face);
        disc(x, y, r * .34f, v);
    }

    private static final int[] PETALS = {5, 6, 8, 4}, BLOOM = {0xFFE0607E, 0xFF8D5BD0, 0xFFE08A1E, 0xFF2E8FD0};

    private void flower(int i) {
        int v = blind == 4 ? ink : BLOOM[i], n = PETALS[i];
        float far = 21, r = n == 8 ? 11 : n == 4 ? 18 : 15;
        for (int k = 0; k < n; k++) {
            double a = k * 2 * Math.PI / n - Math.PI / 2;
            float x = 50 + far * (float) Math.cos(a), y = 66 + far * (float) Math.sin(a);
            if (style == OUTLINE) {
                line(3.4f, v);
                g.drawCircle(x * u, y * u, r * u, p);
            } else disc(x, y, r, v);
        }
        disc(50, 66, 11, face);
        disc(50, 66, 7.500f, blind == 4 ? ink : 0xFFF0B429);
        mark(i);
    }

    private void season(int i) {
        int v = blind == 4 ? ink : i == 0 ? 0xFF3F9A4E : i == 1 ? 0xFFE8912A : i == 2 ? 0xFFC2532A : 0xFF3A93D8;
        boolean thin = style == OUTLINE;
        if (i == 0) {
            shape(SPROUT, 50, 68, 70, 6, v);
            if (!thin) shape(SPROUT, 50, 68, 70, 0, v);
        } else if (i == 1) {
            if (thin) {
                line(3.4f, v);
                g.drawCircle(50 * u, 68 * u, 15 * u, p);
            } else disc(50, 68, 17, v);
            line(thin ? 3.4f : 6, v);
            for (int k = 0; k < 8; k++) ray(k * Math.PI / 4, 25, 34);
        } else if (i == 2) {
            shape(LEAF, 50, 62, 72, thin ? 3.4f : 0, v);
            line(thin ? 3.4f : 6, v);
            g.drawLine(50 * u, 80 * u, 50 * u, 102 * u, p);
        } else {
            line(thin ? 3.4f : 6, v);
            for (int k = 0; k < 6; k++) {
                double a = k * Math.PI / 3 + Math.PI / 6;
                ray(a, 0, 33);
                for (int s = -1; s < 2; s += 2) {
                    float x = 50 + 20 * (float) Math.cos(a), y = 68 + 20 * (float) Math.sin(a);
                    g.drawLine(x * u, y * u, (x + 11 * (float) Math.cos(a + s * .9)) * u, (y + 11 * (float) Math.sin(a + s * .9)) * u, p);
                }
            }
        }
        mark(i);
    }

    private void mark(int i) {
        if (style != PIXEL) glyph("" + (i + 1), 15, 18, 16, App.mix(face, ink, .7f), bold);
    }

    private void ray(double a, float from, float to) {
        float x = (float) Math.cos(a), y = (float) Math.sin(a);
        g.drawLine((50 + x * from) * u, (68 + y * from) * u, (50 + x * to) * u, (68 + y * to) * u, p);
    }
}
