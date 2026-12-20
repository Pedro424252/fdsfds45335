package com.gaksmc.bagis;

import net.minecraft.client.gui.DrawContext;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;
import java.util.function.IntUnaryOperator;

/** 5x7 piksel font. Türkçe harfler (İ Ğ Ş Ç Ü Ö) aksan çizilerek desteklenir. */
final class PixelFont {
    private static final Map<Character, String[]> G = new HashMap<>();
    private static final Locale TR = Locale.forLanguageTag("tr");

    private static void g(char ch, String... rows) {
        G.put(ch, rows);
    }

    static {
        g('A', ".###.", "#...#", "#...#", "#####", "#...#", "#...#", "#...#");
        g('B', "####.", "#...#", "#...#", "####.", "#...#", "#...#", "####.");
        g('C', ".###.", "#...#", "#....", "#....", "#....", "#...#", ".###.");
        g('D', "####.", "#...#", "#...#", "#...#", "#...#", "#...#", "####.");
        g('E', "#####", "#....", "#....", "####.", "#....", "#....", "#####");
        g('F', "#####", "#....", "#....", "####.", "#....", "#....", "#....");
        g('G', ".###.", "#...#", "#....", "#.###", "#...#", "#...#", ".###.");
        g('H', "#...#", "#...#", "#...#", "#####", "#...#", "#...#", "#...#");
        g('I', ".###.", "..#..", "..#..", "..#..", "..#..", "..#..", ".###.");
        g('J', "..###", "...#.", "...#.", "...#.", "...#.", "#..#.", ".##..");
        g('K', "#...#", "#..#.", "#.#..", "##...", "#.#..", "#..#.", "#...#");
        g('L', "#....", "#....", "#....", "#....", "#....", "#....", "#####");
        g('M', "#...#", "##.##", "#.#.#", "#.#.#", "#...#", "#...#", "#...#");
        g('N', "#...#", "##..#", "#.#.#", "#..##", "#...#", "#...#", "#...#");
        g('O', ".###.", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.");
        g('P', "####.", "#...#", "#...#", "####.", "#....", "#....", "#....");
        g('Q', ".###.", "#...#", "#...#", "#...#", "#.#.#", "#..#.", ".##.#");
        g('R', "####.", "#...#", "#...#", "####.", "#.#..", "#..#.", "#...#");
        g('S', ".####", "#....", "#....", ".###.", "....#", "....#", "####.");
        g('T', "#####", "..#..", "..#..", "..#..", "..#..", "..#..", "..#..");
        g('U', "#...#", "#...#", "#...#", "#...#", "#...#", "#...#", ".###.");
        g('V', "#...#", "#...#", "#...#", "#...#", "#...#", ".#.#.", "..#..");
        g('W', "#...#", "#...#", "#...#", "#.#.#", "#.#.#", "##.##", "#...#");
        g('X', "#...#", "#...#", ".#.#.", "..#..", ".#.#.", "#...#", "#...#");
        g('Y', "#...#", "#...#", ".#.#.", "..#..", "..#..", "..#..", "..#..");
        g('Z', "#####", "....#", "...#.", "..#..", ".#...", "#....", "#####");

        g('0', ".###.", "#...#", "#..##", "#.#.#", "##..#", "#...#", ".###.");
        g('1', "..#..", ".##..", "..#..", "..#..", "..#..", "..#..", ".###.");
        g('2', ".###.", "#...#", "....#", "...#.", "..#..", ".#...", "#####");
        g('3', "####.", "....#", "....#", ".###.", "....#", "....#", "####.");
        g('4', "...#.", "..##.", ".#.#.", "#..#.", "#####", "...#.", "...#.");
        g('5', "#####", "#....", "####.", "....#", "....#", "#...#", ".###.");
        g('6', ".###.", "#....", "#....", "####.", "#...#", "#...#", ".###.");
        g('7', "#####", "....#", "...#.", "..#..", ".#...", ".#...", ".#...");
        g('8', ".###.", "#...#", "#...#", ".###.", "#...#", "#...#", ".###.");
        g('9', ".###.", "#...#", "#...#", ".####", "....#", "....#", ".###.");

        g('.', "..", "..", "..", "..", "..", "##", "##");
        g(',', "..", "..", "..", "..", ".#", ".#", "#.");
        g('!', "##", "##", "##", "##", "##", "..", "##");
        g(':', "..", "##", "##", "..", "##", "##", "..");
        g('-', ".....", ".....", ".....", "#####", ".....", ".....", ".....");
        g('_', ".....", ".....", ".....", ".....", ".....", ".....", "#####");
        g('?', ".###.", "#...#", "....#", "...#.", "..#..", ".....", "..#..");
        g(' ', "...", "...", "...", "...", "...", "...", "...");
    }

    private PixelFont() {
    }

    private static String norm(String s) {
        return s.toUpperCase(TR);
    }

    private static char base(char ch) {
        switch (ch) {
            case 'İ': return 'I';
            case 'Ğ': return 'G';
            case 'Ş': return 'S';
            case 'Ç': return 'C';
            case 'Ü': return 'U';
            case 'Ö': return 'O';
            default: return ch;
        }
    }

    static int width(String s, int scale) {
        int w = 0;
        for (char ch : norm(s).toCharArray()) {
            String[] rows = G.get(base(ch));
            if (rows == null) continue;
            w += (rows[0].length() + 1) * scale;
        }
        return Math.max(0, w - scale);
    }

    static void draw(DrawContext c, String s, int x, int y, int scale, int color) {
        drawEach(c, s, x, y, scale, i -> color);
    }

    static void drawEach(DrawContext c, String s, int x, int y, int scale, IntUnaryOperator colorOf) {
        int cx = x;
        int idx = 0;
        for (char ch : norm(s).toCharArray()) {
            String[] rows = G.get(base(ch));
            if (rows == null) {
                idx++;
                continue;
            }
            int color = colorOf.applyAsInt(idx++);
            int w = rows[0].length();
            for (int r = 0; r < rows.length; r++) {
                String row = rows[r];
                int start = -1;
                for (int k = 0; k <= w; k++) {
                    boolean on = k < w && row.charAt(k) == '#';
                    if (on && start < 0) start = k;
                    if (!on && start >= 0) {
                        c.fill(cx + start * scale, y + r * scale, cx + k * scale, y + (r + 1) * scale, color);
                        start = -1;
                    }
                }
            }
            accents(c, ch, cx, y, scale, w, color);
            cx += (w + 1) * scale;
        }
    }

    private static void px(DrawContext c, int x0, int y0, int scale, int color, int col, int row) {
        c.fill(x0 + col * scale, y0 + row * scale, x0 + (col + 1) * scale, y0 + (row + 1) * scale, color);
    }

    private static void accents(DrawContext c, char ch, int x, int y, int scale, int w, int color) {
        int mid = w / 2;
        switch (ch) {
            case 'İ' -> px(c, x, y, scale, color, mid, -2);
            case 'Ğ' -> {
                px(c, x, y, scale, color, 1, -2);
                px(c, x, y, scale, color, 3, -2);
                px(c, x, y, scale, color, 2, -1);
            }
            case 'Ş', 'Ç' -> {
                px(c, x, y, scale, color, mid, 7);
                px(c, x, y, scale, color, mid - 1, 8);
            }
            case 'Ü', 'Ö' -> {
                px(c, x, y, scale, color, 1, -2);
                px(c, x, y, scale, color, 3, -2);
            }
            default -> {
            }
        }
    }
}
