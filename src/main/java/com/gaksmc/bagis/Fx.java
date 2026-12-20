package com.gaksmc.bagis;

import net.minecraft.client.gui.DrawContext;

import java.util.ArrayList;
import java.util.Random;

/** Çizim yardımcıları + parçacık sistemi. Her şey DrawContext.fill ile çizilir (piksel stili). */
final class Fx {
    static final Random R = new Random();

    private Fx() {
    }

    // ---------- matematik / renk ----------

    static float clamp01(float v) {
        return v < 0f ? 0f : Math.min(v, 1f);
    }

    static float lerp(float a, float b, float f) {
        return a + (b - a) * f;
    }

    static float ease(float x) {
        x = clamp01(x);
        return x * x * (3f - 2f * x);
    }

    static float easeOutBack(float x) {
        x = clamp01(x);
        float c1 = 1.70158f;
        float c3 = c1 + 1f;
        float u = x - 1f;
        return 1f + c3 * u * u * u + c1 * u * u;
    }

    static int argb(float alpha, int rgb) {
        int a = (int) (clamp01(alpha) * 255f + 0.5f);
        return (a << 24) | (rgb & 0xFFFFFF);
    }

    static int mix(int c1, int c2, float f) {
        f = clamp01(f);
        int r = (int) lerp((c1 >> 16) & 255, (c2 >> 16) & 255, f);
        int g = (int) lerp((c1 >> 8) & 255, (c2 >> 8) & 255, f);
        int b = (int) lerp(c1 & 255, c2 & 255, f);
        return (r << 16) | (g << 8) | b;
    }

    static int hsv(float h, float s, float v) {
        h = h - (float) Math.floor(h);
        float hh = h * 6f;
        int i = (int) hh;
        float f = hh - i;
        float p = v * (1f - s);
        float q = v * (1f - s * f);
        float t = v * (1f - s * (1f - f));
        float r, g, b;
        switch (i % 6) {
            case 0 -> { r = v; g = t; b = p; }
            case 1 -> { r = q; g = v; b = p; }
            case 2 -> { r = p; g = v; b = t; }
            case 3 -> { r = p; g = q; b = v; }
            case 4 -> { r = t; g = p; b = v; }
            default -> { r = v; g = p; b = q; }
        }
        return ((int) (r * 255f) << 16) | ((int) (g * 255f) << 8) | (int) (b * 255f);
    }

    // ---------- şekiller ----------

    static void rect(DrawContext c, int x, int y, int w, int h, int rgb, float a) {
        if (a <= 0.004f || w <= 0 || h <= 0) return;
        c.fill(x, y, x + w, y + h, argb(a, rgb));
    }

    static void disc(DrawContext c, float cx, float cy, float r, int rgb, float a) {
        if (r < 1f || a <= 0.004f) return;
        int col = argb(a, rgb);
        int ir = (int) Math.ceil(r);
        int icy = Math.round(cy);
        for (int dy = -ir; dy <= ir; dy++) {
            float h = (float) Math.sqrt(Math.max(0f, r * r - (float) dy * dy));
            int x1 = Math.round(cx - h);
            int x2 = Math.round(cx + h);
            if (x2 > x1) c.fill(x1, icy + dy, x2, icy + dy + 1, col);
        }
    }

    static void ellipse(DrawContext c, float cx, float cy, float rx, float ry, int rgb, float a) {
        if (rx < 1f || ry < 1f || a <= 0.004f) return;
        int col = argb(a, rgb);
        int iry = (int) Math.ceil(ry);
        int icy = Math.round(cy);
        for (int dy = -iry; dy <= iry; dy++) {
            float k = (float) dy / ry;
            float h = rx * (float) Math.sqrt(Math.max(0f, 1f - k * k));
            int x1 = Math.round(cx - h);
            int x2 = Math.round(cx + h);
            if (x2 > x1) c.fill(x1, icy + dy, x2, icy + dy + 1, col);
        }
    }

    static void ring(DrawContext c, float cx, float cy, float r, int thick, int rgb, float a) {
        ellipseRing(c, cx, cy, r, r, thick, rgb, a);
    }

    static void ellipseRing(DrawContext c, float cx, float cy, float rx, float ry, int thick, int rgb, float a) {
        if (rx < 2f || a <= 0.004f) return;
        int col = argb(a, rgb);
        int steps = Math.max(24, Math.min(900, (int) (Math.max(rx, ry) * 2.2f)));
        int th = Math.max(thick, (int) Math.ceil(2.0 * Math.PI * Math.max(rx, ry) / steps));
        for (int i = 0; i < steps; i++) {
            double ang = 2.0 * Math.PI * i / steps;
            int x = Math.round(cx + (float) Math.cos(ang) * rx);
            int y = Math.round(cy + (float) Math.sin(ang) * ry);
            c.fill(x, y, x + th, y + th, col);
        }
    }

    /** Merkezden dışarı doğru ışınlar (noktalardan oluşur, uca doğru sönümlenir). */
    static void rays(DrawContext c, float cx, float cy, int count, float r0, float r1, float rot, int rgb, float a) {
        if (a <= 0.004f) return;
        for (int i = 0; i < count; i++) {
            double ang = rot + 2.0 * Math.PI * i / count;
            float dx = (float) Math.cos(ang);
            float dy = (float) Math.sin(ang);
            for (float d = r0; d < r1; d += 4f) {
                float fade = 1f - (d - r0) / (r1 - r0);
                float al = a * fade;
                if (al <= 0.004f) continue;
                int x = Math.round(cx + dx * d);
                int y = Math.round(cy + dy * d);
                c.fill(x, y, x + 3, y + 3, argb(al, rgb));
            }
        }
    }

    /** Ekran kenarlarında içe doğru sönen parlama çerçevesi. */
    static void edgeGlow(DrawContext c, int sw, int sh, int rgb, float a) {
        if (a <= 0.004f) return;
        for (int i = 0; i < 7; i++) {
            float al = a * (1f - i / 7f) * 0.55f;
            int th = 4;
            int o = i * th;
            rect(c, 0, o, sw, th, rgb, al);
            rect(c, 0, sh - o - th, sw, th, rgb, al);
            rect(c, o, 0, th, sh, rgb, al);
            rect(c, sw - o - th, 0, th, sh, rgb, al);
        }
    }

    // ---------- parçacıklar ----------

    static final class P {
        float x, y, vx, vy, ax, ay, drag, life, max, size;
        int rgb;
        int shape; // 0 kare, 1 artı (parıltı)
        boolean orbit;
        float ox, oy, ang, rad, rad0, angVel, radVel, flat, kill;
    }

    static final class Particles {
        static float holeX, holeY, holeR;
        private static final int CAP = 2200;
        private final ArrayList<P> list = new ArrayList<>();

        P add(float x, float y, float vx, float vy, float life, float size, int rgb) {
            P p = new P();
            if (list.size() >= CAP) return p; // sığmıyorsa atılır (eklenmez)
            p.x = x;
            p.y = y;
            p.vx = vx;
            p.vy = vy;
            p.life = life;
            p.max = life;
            p.size = size;
            p.rgb = rgb;
            list.add(p);
            return p;
        }

        P orbit(float ox, float oy, float ang, float rad, float angVel, float radVel, float flat,
                float kill, float size, int rgb) {
            P p = new P();
            if (list.size() >= CAP) return p;
            p.orbit = true;
            p.ox = ox;
            p.oy = oy;
            p.ang = ang;
            p.rad = rad;
            p.rad0 = rad;
            p.angVel = angVel;
            p.radVel = radVel;
            p.flat = flat;
            p.kill = kill;
            p.size = size;
            p.rgb = rgb;
            p.life = 30f;
            p.max = 30f;
            p.x = ox + (float) Math.cos(ang) * rad;
            p.y = oy + (float) Math.sin(ang) * rad * flat;
            list.add(p);
            return p;
        }

        void clear() {
            list.clear();
        }

        void update(float dt) {
            for (int i = list.size() - 1; i >= 0; i--) {
                P p = list.get(i);
                p.life -= dt;
                boolean dead = p.life <= 0f;
                if (!dead) {
                    if (p.orbit) {
                        p.rad -= p.radVel * dt;
                        if (p.rad <= p.kill) {
                            dead = true;
                        } else {
                            float spd = p.angVel * (float) Math.pow(p.rad0 / Math.max(p.rad, 1f), 0.7);
                            p.ang += spd * dt;
                            p.x = p.ox + (float) Math.cos(p.ang) * p.rad;
                            p.y = p.oy + (float) Math.sin(p.ang) * p.rad * p.flat;
                        }
                    } else {
                        p.vx += p.ax * dt;
                        p.vy += p.ay * dt;
                        if (p.drag > 0f) {
                            float k = Math.max(0f, 1f - p.drag * dt);
                            p.vx *= k;
                            p.vy *= k;
                        }
                        p.x += p.vx * dt;
                        p.y += p.vy * dt;
                    }
                }
                if (dead) {
                    int last = list.size() - 1;
                    list.set(i, list.get(last));
                    list.remove(last);
                }
            }
        }

        void draw(DrawContext c) {
            for (P p : list) {
                if (p.orbit && holeR > 0f && p.y < holeY) {
                    float dx = p.x - holeX;
                    float dy = p.y - holeY;
                    if (dx * dx + dy * dy < holeR * holeR) continue; // deliğin arkasında kalan kısım
                }
                float a = Math.min(1f, p.life / 0.4f) * Math.min(1f, (p.max - p.life) / 0.1f);
                if (p.shape == 1) a *= 0.6f + 0.4f * (float) Math.sin(p.life * 30f);
                if (a <= 0.02f) continue;
                int s = Math.max(1, Math.round(p.size));
                int x = Math.round(p.x);
                int y = Math.round(p.y);
                int col = argb(a, p.rgb);
                if (p.shape == 1) {
                    c.fill(x - s, y, x + 2 * s, y + s, col);
                    c.fill(x, y - s, x + s, y + 2 * s, col);
                } else {
                    c.fill(x, y, x + s, y + s, col);
                }
            }
        }
    }
}
