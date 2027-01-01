package com.renstek.mahjong;

import java.util.Random;

/** Bir oyunun durumu: dağıtım, hamle geçmişi, kayıt. Android'den bağımsız. */
final class Game {
    final Board board;
    final int level;
    final long seed;
    /** Günlük bulmacada tarih (20270101), yoksa boş. */
    String day = "";
    int time, hints, undos;
    boolean done;
    // Hamleler sırayla: a << 8 | b, karıştırmada -1 - tohum; at'ten sonrası ileri alınabilir
    private int[] log = new int[128];
    /** Hamleden önceki taşlar; geri alınca konur. */
    private byte[][] before = new byte[128][];
    private int size, at;

    Game(int layout, int level, long seed) {
        this.level = level;
        this.seed = seed;
        board = new Board(layout);
        board.deal(level, seed);
    }

    boolean play(int a, int b) {
        if (!board.pair(a, b)) return false;
        keep(a << 8 | b);
        return true;
    }

    void shuffle(int seed) {
        keep(-1 - (seed & 0xFFFFFF));
    }

    private void keep(int op) {
        if (at == log.length) {
            int[] n = new int[at * 2];
            byte[][] m = new byte[at * 2][];
            System.arraycopy(log, 0, n, 0, at);
            System.arraycopy(before, 0, m, 0, at);
            log = n;
            before = m;
        }
        log[at] = op;
        perform();
        size = at;
    }

    private void perform() {
        before[at] = Board.copy(board.kind);
        int op = log[at++];
        if (op < 0) board.shuffle(-1 - op);
        else board.kind[op >> 8] = board.kind[op & 255] = -1;
        done = board.count() == 0;
    }

    boolean canUndo() {
        return at > 0 && !done;
    }

    boolean canRedo() {
        return at < size;
    }

    /** Geri alınan hamle; karıştırmaysa eksi. */
    int undo() {
        System.arraycopy(before[--at], 0, board.kind, 0, board.n);
        undos++;
        return log[at];
    }

    int redo() {
        perform();
        return log[at - 1];
    }

    /** Kaç kez karıştırıldığı. */
    int shuffles() {
        int k = 0;
        for (int i = 0; i < at; i++) if (log[i] < 0) k++;
        return k;
    }

    void restart() {
        if (at > 0) System.arraycopy(before[0], 0, board.kind, 0, board.n);
        at = size = time = hints = undos = 0;
        done = false;
    }

    /** İpucu: tahtayı sonuna kadar götüren bir yolun ilk çifti; süre yetmezse oynanabilir bir çift, hiç yoksa -1. */
    int hint(int millis) {
        int any = board.move();
        if (any < 0) return -1;
        Random r = new Random(at * 31 + seed);
        int[] first = new int[1];
        int best = any, least = 999;
        long end = System.currentTimeMillis() + millis;
        do {
            int left = board.playout(r, first);
            if (left < least) {
                least = left;
                best = first[0];
            }
        } while (least > 0 && System.currentTimeMillis() < end);
        return best;
    }

    String save() {
        StringBuffer s = new StringBuffer("1 ");
        s.append(board.layout).append(' ').append(level).append(' ').append(seed).append(' ').append(day.length() == 0 ? "-" : day).append(' ').append(time).append(' ')
                .append(hints).append(' ').append(undos).append(' ').append(at);
        for (int i = 0; i < size; i++) s.append(' ').append(log[i]);
        return s.toString();
    }

    /** Bozuk kayıtta null. */
    static Game load(String s) {
        try {
            String[] p = s.split(" ");
            if (!p[0].equals("1")) return null;
            Game g = new Game(Integer.parseInt(p[1]), Integer.parseInt(p[2]), Long.parseLong(p[3]));
            g.day = p[4].equals("-") ? "" : p[4];
            int at = Integer.parseInt(p[8]), n = p.length - 9;
            if (at < 0 || at > n) return null;
            for (int i = 0; i < n; i++) {
                int op = Integer.parseInt(p[9 + i]);
                if (op >= 0 && !g.board.pair(op >> 8, op & 255)) return null;
                g.keep(op);
            }
            while (g.at > at) g.undo();
            g.time = Integer.parseInt(p[5]);
            g.hints = Integer.parseInt(p[6]);
            g.undos = Integer.parseInt(p[7]);
            g.done = g.board.count() == 0;
            return g;
        } catch (RuntimeException e) {
            return null;
        }
    }
}
