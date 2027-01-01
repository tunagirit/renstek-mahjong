package com.renstek.mahjong;

import java.util.Random;

/** Dizilişler, çözülebilir dağıtım, karıştırma, geri alma ve kayıt. */
final class GameTest {
    static void check(boolean b, String s) {
        if (!b) throw new AssertionError(s);
    }

    /** Dağıtımın gerçekten çözüldüğünü, kurallara uyarak bulunan bir yolla gösterir. */
    static boolean solved(Board b, Random r, int tries) {
        for (int i = 0; i < tries; i++) if (b.playout(r, null) == 0) return true;
        return false;
    }

    public static void main(String[] a) {
        Random r = new Random(5);
        for (int l = 0; l < Board.LAYOUTS; l++) {
            int[] s = Board.spots(l);
            int n = s.length / 3, w = 0, h = 0, z = 0;
            check(n % 2 == 0 && n <= 144, "taş sayısı " + l + " " + n);
            for (int i = 0; i < n; i++) {
                w = Math.max(w, s[i * 3] + 2);
                h = Math.max(h, s[i * 3 + 1] + 2);
                z = Math.max(z, s[i * 3 + 2] + 1);
                int held = 0;
                for (int j = 0; j < n; j++) {
                    int x = Math.abs(s[j * 3] - s[i * 3]), y = Math.abs(s[j * 3 + 1] - s[i * 3 + 1]), d = s[i * 3 + 2] - s[j * 3 + 2];
                    check(i == j || d != 0 || x >= 2 || y >= 2, "çakışan taş " + l);
                    if (d == 1 && x < 2 && y < 2) held += (2 - x) * (2 - y);
                }
                check(s[i * 3 + 2] == 0 || held == 4, "havada duran taş " + l + ": " + s[i * 3] + "," + s[i * 3 + 1] + "," + s[i * 3 + 2]);
            }
            StringBuffer line = new StringBuffer("diziliş " + l + ": " + n + " taş, " + w / 2f + "x" + h / 2f + ", " + z + " kat; rastgele çözülme %");
            for (int v = 0; v < 4; v++) {
                int ok = 0, all = 0, found = 0;
                for (int k = 0; k < 25; k++) {
                    Board b = new Board(l);
                    b.deal(v, k);
                    check(b.count() == n, "eksik taş");
                    int[] c = new int[Board.GROUPS];
                    for (int i = 0; i < n; i++) c[Board.group(b.kind[i])]++;
                    for (int i = 0; i < c.length; i++) check(c[i] % 2 == 0, "tek taş");
                    for (int i = 0; i < 30; i++, all++) if (b.playout(r, null) == 0) ok++;
                    check(solved(b, r, 3000) || solved(b, r, 60000), "çözülemeyen tahta " + l + " " + v + " " + k);
                    found++;
                }
                line.append(" ").append(ok * 100 / all).append("(").append(found).append("/25)");
            }
            System.out.println(line);
            // Rastgele oyun: tıkanınca karıştır; her oyun biter
            for (int k = 0; k < 40; k++) {
                Game g = new Game(l, k % 4, k + 100);
                byte[] start = Board.copy(g.board.kind);
                int shuffles = 0;
                while (!g.done) {
                    int m = g.board.move();
                    if (m < 0 || r.nextInt(30) == 0) {
                        check(shuffles++ < 60, "bitmeyen oyun");
                        int left = g.board.count();
                        g.shuffle(r.nextInt());
                        check(g.board.count() == left && g.board.move() >= 0, "karıştırma");
                        m = g.board.move();
                    }
                    check(g.play(m >> 8, m & 255), "hamle");
                    if (r.nextInt(8) == 0 && g.canUndo()) {
                        byte[] now = Board.copy(g.board.kind);
                        g.undo();
                        g.redo();
                        check(java.util.Arrays.equals(now, g.board.kind), "ileri al");
                    }
                    if (r.nextInt(40) == 0) {
                        if (g.canUndo()) g.undo();
                        Game c = Game.load(g.save());
                        check(c != null && java.util.Arrays.equals(c.board.kind, g.board.kind) && c.canRedo() == g.canRedo() && c.save().equals(g.save()), "kayıt");
                    }
                }
                g.restart();
                check(java.util.Arrays.equals(start, g.board.kind), "yeniden başlat");
            }
        }
        check(Game.load("") == null && Game.load("1 9 9 9") == null, "bozuk kayıt");
        long t = System.currentTimeMillis();
        for (int i = 0; i < 20; i++) new Game(0, 3, i);
        System.out.println("uzman dağıtımı " + (System.currentTimeMillis() - t) / 20 + " ms");
    }
}
