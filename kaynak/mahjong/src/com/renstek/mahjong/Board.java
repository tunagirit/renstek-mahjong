package com.renstek.mahjong;

import java.util.Random;

/**
 * Dizilişler ve tahta kuralları. Yerler yarım taş birimindedir: taş 2x2 yer kaplar, z katıdır.
 * Taşın üstü boşsa ve solu ya da sağı açıksa serbesttir. Android'den bağımsız.
 */
final class Board {
    static final int LAYOUTS = 8, KINDS = 42, GROUPS = 36;
    /** Seviyeye göre bir çeşitten kaç taş olduğu; eşler çoğaldıkça çift bulmak kolaylaşır. */
    private static final int[] COPIES = {10, 6, 4, 4};

    /** Her kat: soldan ve üstten kayma, sonra satırlar. */
    private static final String[][] PLAN = {
            // Kaplumbağa, 144
            {"2 0 ############/..########../.##########./############/############/.##########./..########../############", "0 7 #", "26 7 ##"},
            // Piramit, 120
            {"0 0 ########/########/########/########/########/########/########/########"},
            // Kale, 104
            {"0 0 ###.##.###/##########/##########/###....###/###....###/##########/##########/###.##.###"},
            // Kelebek, 114
            {"0 0 ##.......##/####...####/#####.#####/###########/###########/#####.#####/####...####/##.......##"},
            // Baklava, 140
            {"0 0 ....##..../...####.../..######../.########./##########/##########/.########./..######../...####.../....##...."},
            // Halka, 136
            {"0 0 ..######../.########./##########/###....###/###....###/###....###/###....###/##########/.########./..######.."},
            // Yıldız, 112
            {"0 0 .....#...../....###..../###########/.#########./..#######../.#########./###########/....###..../.....#....."},
            // Köprü, 72
            {"0 0 ####....####/############/############/####....####"}};
    private static final String[][][] UPPER = {
            {{"8 2 ######/######/######/######/######/######"}, {"10 4 ####/####/####/####"}, {"12 6 ##/##"}, {"13 7 #"}},
            {{"2 2 ######/######/######/######/######/######"}, {"4 4 ####/####/####/####"}, {"6 6 ##/##"}},
            {{"1 1 ##.....##/##.....##/........./........./........./##.....##/##.....##", "8 2 ##/##/../../##/##"}, {"2 2 #......#/......../......../......../......../#......#", "8 3 ##/../../../##"}, {"2 2 #......#/......../......../......../......../#......#"}},
            {{"2 2 ##.....##/###...###/###.#.###/###.#.###/###...###/##.....##"}, {"3 5 ##....##/##....##/##....##"}, {"4 7 #.....#"}},
            {{"2 2 ...##.../..####../.######./########/########/.######./..####../...##..."}, {"4 4 ..##../.####./######/######/.####./..##.."}, {"6 6 .##./####/####/.##."}, {"8 8 ##/##"}},
            {{"2 2 .######./########/##....##/##....##/##....##/##....##/########/.######."}, {"3 3 .#####./#.....#/#.....#/#.....#/#.....#/#.....#/.#####."}},
            {{"2 2 ....#..../.#######./.#######./..#####../.#######./.#######./....#...."}, {"6 6 #####/#####/#####"}, {"8 7 ###/###"}, {"10 8 #"}},
            {{"0 2 ############/############"}, {"2 3 ##.####.##"}}};

    /** Diziliş başına yerler: x, y, z üçlüleri; alttan üste ve çizim sırasında. */
    private static final int[][] SPOTS = new int[LAYOUTS][];

    static int[] spots(int layout) {
        if (SPOTS[layout] == null) {
            int[] r = new int[3 * 160];
            int n = read(PLAN[layout], 0, r, 0);
            for (int z = 0; z < UPPER[layout].length; z++) n = read(UPPER[layout][z], z + 1, r, n);
            int[] s = new int[n * 3];
            System.arraycopy(r, 0, s, 0, n * 3);
            // Sağdaki ve alttaki taş, komşusunun yan yüzünü örter: kat içinde x + y sırası
            for (int i = 1; i < n; i++) for (int j = i; j > 0 && order(s, j) < order(s, j - 1); j--) for (int k = 0; k < 3; k++) {
                int t = s[j * 3 + k];
                s[j * 3 + k] = s[j * 3 - 3 + k];
                s[j * 3 - 3 + k] = t;
            }
            SPOTS[layout] = s;
        }
        return SPOTS[layout];
    }

    private static int order(int[] s, int i) {
        return s[i * 3 + 2] * 10000 + (s[i * 3] + s[i * 3 + 1]) * 100 + s[i * 3];
    }

    private static int read(String[] parts, int z, int[] r, int n) {
        for (int p = 0; p < parts.length; p++) {
            String[] w = parts[p].split(" ");
            int ox = Integer.parseInt(w[0]), x = ox, y = Integer.parseInt(w[1]);
            for (int i = 0; i < w[2].length(); i++) {
                char c = w[2].charAt(i);
                if (c == '/') {
                    x = ox;
                    y += 2;
                    continue;
                }
                if (c == '#') {
                    r[n * 3] = x;
                    r[n * 3 + 1] = y;
                    r[n++ * 3 + 2] = z;
                }
                x += 2;
            }
        }
        return n;
    }

    final int layout, n;
    /** Taşın çeşidi; boş yerde -1. */
    final byte[] kind;
    final int[] spot;
    // Komşular: hangi taşlar solunda, sağında ve üstünde
    private final int[][] left, right, above;

    Board(int layout) {
        this.layout = layout;
        spot = spots(layout);
        n = spot.length / 3;
        kind = new byte[n];
        left = new int[n][];
        right = new int[n][];
        above = new int[n][];
        for (int i = 0; i < n; i++) {
            left[i] = near(i, -2, 0);
            right[i] = near(i, 2, 0);
            above[i] = near(i, 0, 1);
        }
    }

    private int[] near(int i, int dx, int dz) {
        int[] r = new int[4];
        int k = 0;
        for (int j = 0; j < n; j++) {
            int x = spot[j * 3] - spot[i * 3], y = spot[j * 3 + 1] - spot[i * 3 + 1], z = spot[j * 3 + 2] - spot[i * 3 + 2];
            if (z == dz && y > -2 && y < 2 && (dz == 1 ? x > -2 && x < 2 : x == dx)) r[k++] = j;
        }
        int[] s = new int[k];
        System.arraycopy(r, 0, s, 0, k);
        return s;
    }

    private boolean any(int[] s) {
        for (int i = 0; i < s.length; i++) if (kind[s[i]] >= 0) return true;
        return false;
    }

    boolean free(int i) {
        return kind[i] >= 0 && !any(above[i]) && !(any(left[i]) && any(right[i]));
    }

    /** Çiçekler kendi aralarında, mevsimler kendi aralarında eşleşir. */
    static int group(int kind) {
        return kind < 34 ? kind : kind < 38 ? 34 : 35;
    }

    boolean pair(int a, int b) {
        return a != b && free(a) && free(b) && group(kind[a]) == group(kind[b]);
    }

    int count() {
        int c = 0;
        for (int i = 0; i < n; i++) if (kind[i] >= 0) c++;
        return c;
    }

    private final int[] open = new int[160];

    private int opened() {
        int k = 0;
        for (int i = 0; i < n; i++) if (free(i)) open[k++] = i;
        return k;
    }

    /** Oynanabilir bir çift: a << 8 | b; yoksa -1. */
    int move() {
        int k = opened();
        for (int i = 0; i < k; i++) for (int j = i + 1; j < k; j++) if (group(kind[open[i]]) == group(kind[open[j]])) return open[i] << 8 | open[j];
        return -1;
    }

    /** Seviyeye göre dağıtır. Aynı numara hep aynı tahtayı verir. */
    void deal(int level, long seed) {
        Random r = new Random(seed * 31 + level * 7 + layout);
        // Birkaç çözülebilir dağıtımdan seviyeye uyanı: kolayda rastgele oynayınca en çok, uzmanda en az çözüleni
        byte[] best = null;
        int mark = 0, tries = level == 1 ? 5 : level == 2 ? 1 : 12;
        for (int t = 0; t < tries; t++) {
            for (int i = 0; i < n; i++) kind[i] = 0;
            fill(tiles(n, Math.min(GROUPS, n / COPIES[level]), r), r);
            if (tries == 1) return;
            int m = 0;
            for (int k = 0; k < 6; k++) m += 200 - playout(r, null);
            if (level == 3) m = -m;
            if (best == null || m > mark) {
                mark = m;
                best = copy(kind);
            }
        }
        System.arraycopy(best, 0, kind, 0, n);
    }

    static byte[] copy(byte[] b) {
        byte[] r = new byte[b.length];
        System.arraycopy(b, 0, r, 0, b.length);
        return r;
    }

    /** Yan yana duran her iki taş eş olacak şekilde karışık taş takımı. */
    private static byte[] tiles(int n, int variety, Random r) {
        int[] g = new int[GROUPS];
        for (int i = 0; i < GROUPS; i++) {
            int j = r.nextInt(i + 1);
            g[i] = g[j];
            g[j] = i;
        }
        byte[] t = new byte[n];
        for (int i = 0; i < n / 2; i++) {
            int a = g[i % variety], lap = i / variety;
            if (a < 34) t[i * 2] = t[i * 2 + 1] = (byte) a;
            else {
                t[i * 2] = (byte) (34 + (a - 34) * 4 + lap * 2 % 4);
                t[i * 2 + 1] = (byte) (t[i * 2] + 1);
            }
        }
        return t;
    }

    /** Dolu yerlere taşları, sırayla kaldırılabilecek çiftler halinde yerleştirir. Böylece tahta hep çözülür. */
    private void fill(byte[] t, Random r) {
        byte[] was = copy(kind), made = new byte[n];
        for (int i = t.length / 2 - 1; i > 0; i--) {
            int j = r.nextInt(i + 1);
            for (int k = 0; k < 2; k++) {
                byte x = t[i * 2 + k];
                t[i * 2 + k] = t[j * 2 + k];
                t[j * 2 + k] = x;
            }
        }
        for (int attempt = 0; ; attempt++) {
            // Üst üste kalan iki taş hiçbir dağıtımla çözülmez: kalanlar tabana iner
            if (attempt == 60) {
                spread(t.length, r);
                was = copy(kind);
            }
            for (int i = 0; i < n; i++) made[i] = -1;
            System.arraycopy(was, 0, kind, 0, n);
            int p = 0;
            for (; p < t.length; p += 2) {
                int k = opened();
                if (k < 2) break;
                // Yüksekteki taşlar önce kalksın ki sonda tek bir kule kalmasın
                int a = tall(k, r, -1), b = tall(k, r, a);
                made[a] = t[p];
                made[b] = t[p + 1];
                kind[a] = kind[b] = -1;
            }
            if (p == t.length) break;
        }
        System.arraycopy(made, 0, kind, 0, n);
    }

    private int tall(int k, Random r, int not) {
        int best = -1, mark = -1;
        for (int c = 0; c < 2; c++) {
            int i;
            do i = open[r.nextInt(k)]; while (i == not);
            if (spot[i * 3 + 2] > mark) {
                mark = spot[i * 3 + 2];
                best = i;
            }
        }
        return best;
    }

    /** count taşı en alt katlara rastgele dağıtır. */
    private void spread(int count, Random r) {
        for (int i = 0; i < n; i++) kind[i] = -1;
        int from = 0;
        while (count > 0) {
            int to = from;
            while (to < n && spot[to * 3 + 2] == spot[from * 3 + 2]) to++;
            int room = to - from;
            for (int i = from; i < to && count > 0; i++) if (room - (i - from) <= count || r.nextInt(room - (i - from)) < count) {
                kind[i] = 0;
                count--;
            }
            from = to;
        }
    }

    /** Kalan taşları çözülebilir biçimde yeniden karar. */
    void shuffle(long seed) {
        Random r = new Random(seed * 77 + 5);
        byte[] t = new byte[count()];
        int k = 0;
        // Eşler yan yana gelsin
        for (int g = 0; g < GROUPS; g++) for (int i = 0; i < n; i++) if (kind[i] >= 0 && group(kind[i]) == g) t[k++] = kind[i];
        fill(t, r);
    }

    /**
     * Sona kadar rastgele oynar, kalan taş sayısını döndürür; tahta değişmez. Dört eşi de açık olan çeşit
     * hemen kalkar, çünkü bunun zararı olmaz. first doluysa ilk hamle oraya yazılır.
     */
    int playout(Random r, int[] first) {
        byte[] keep = copy(kind);
        int left = count(), moves = 0;
        int[] total = new int[GROUPS];
        for (int i = 0; i < n; i++) if (kind[i] >= 0) total[group(kind[i])]++;
        int[] seen = new int[GROUPS];
        while (left > 0) {
            int k = opened(), ways = 0, a = -1, b = -1;
            for (int g = 0; g < GROUPS; g++) seen[g] = 0;
            for (int i = 0; i < k; i++) seen[group(kind[open[i]])]++;
            int pick = -1;
            for (int g = 0; g < GROUPS && pick < 0; g++) if (seen[g] > 1 && seen[g] == total[g]) pick = g;
            if (pick < 0) for (int g = 0; g < GROUPS; g++) if (seen[g] > 1 && r.nextInt(++ways) == 0) pick = g;
            if (pick < 0) break;
            int skip = seen[pick] > 2 ? r.nextInt(seen[pick] - 1) : 0;
            for (int i = 0; i < k; i++) if (group(kind[open[i]]) == pick && skip-- <= 0) {
                if (a < 0) a = open[i];
                else {
                    b = open[i];
                    break;
                }
            }
            if (moves++ == 0 && first != null) first[0] = a << 8 | b;
            kind[a] = kind[b] = -1;
            total[pick] -= 2;
            left -= 2;
        }
        System.arraycopy(keep, 0, kind, 0, n);
        return left;
    }
}
