package com.renstek.mahjong;

import java.util.Random;

/** Sayfa görüntüleri için yarım kalmış oyun yazar: diziliş seviye kalan-taş. */
final class Kayit {
    public static void main(String[] a) {
        int left = Integer.parseInt(a[2]);
        Game g = new Game(Integer.parseInt(a[0]), Integer.parseInt(a[1]), 7);
        int[] first = new int[1];
        for (int t = 0; ; t++) {
            Random r = new Random(t);
            g.restart();
            while (g.board.count() > left && g.board.move() >= 0) {
                g.board.playout(r, first);
                g.play(first[0] >> 8, first[0] & 255);
            }
            if (g.board.count() == left) break;
        }
        g.time = 83000;
        System.out.print(g.save());
    }
}
