package com.gaksmc.bagis;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.font.TextRenderer;
import net.minecraft.client.gui.DrawContext;
import net.minecraft.client.sound.PositionedSoundInstance;
import net.minecraft.sound.SoundEvent;
import net.minecraft.sound.SoundEvents;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;
import java.util.concurrent.ConcurrentLinkedQueue;

/**
 * Bağış kuyruğu + seviye efektleri + bağış kartı.
 * Seviyeler: 0 küçük, 1 sarı, 2 mor, 3 kara delik, 4 maksimum efekt, 5 nükleer.
 */
final class AlertManager {
    record Alert(String name, long amount, int tier) {
    }

    private static final class Shock {
        float cx, cy, age, speed, life, flat = 1f;
        int rgb;
    }

    static final int CARD_H = 82;

    private static final ConcurrentLinkedQueue<Alert> QUEUE = new ConcurrentLinkedQueue<>();
    private static final Fx.Particles ps = new Fx.Particles();
    private static final List<Shock> shocks = new ArrayList<>();
    private static final boolean[] fired = new boolean[24];
    private static final float[] acc = new float[12];

    private static Alert cur;
    private static float t;
    private static long last;
    private static int cardW, cardX, cardY;

    private static final float[] DURATION = {4.5f, 7f, 8f, 10f, 11f, 17f};
    private static final String[] TITLES = {"BAĞIŞ", "BAĞIŞ", "SÜPER BAĞIŞ", "MEGA BAĞIŞ", "EFSANE BAĞIŞ", "NÜKLEER BAĞIŞ"};
    private static final String[] ROMAN = {"", "I", "II", "III", "IV", "V"};

    private static final int[] GOLD = {0xFFD34D, 0xFFC21A, 0xFFE88A, 0xFFB300};
    private static final int[] GOLD_L = {0xFFFFFF, 0xFFF3B0, 0xFFE070};
    private static final int[] PURP = {0xB05CFF, 0x8A3DFF, 0xE07BFF, 0xFF5CE1, 0xFFFFFF};
    private static final int[] FIRE = {0xFF5A1F, 0xFF8A1F, 0xFFC03A, 0xFFE28A, 0x8A8A8A};
    private static final int[] DISK = {0xFFB347, 0xFF6A00, 0xFFE08A, 0xB05CFF, 0xFFFFFF};
    private static final int[] WHITES = {0xFFFFFF, 0xDDE6FF, 0xFFF3B0};

    // --- nükleer sahne sabitleri ---
    private static final float[] NL = {1.0f, 1.5f, 2.0f};        // füze fırlatma zamanları
    private static final float FLIGHT = 2.2f;                     // uçuş süresi
    private static final float[][] NT = {{-0.40f, -0.20f}, {0.32f, 0.18f}, {0.0f, -0.02f}}; // hedefler (gezegen yarıçapına göre)
    private static final float[] NSX = {0.18f, 0.84f, 0.50f};     // füze başlangıç x (ekran genişliğine göre)
    private static final float[][] CONT = {
            {-0.30f, -0.10f, 0.28f}, {-0.05f, 0.10f, 0.18f}, {0.28f, -0.28f, 0.22f}, {0.35f, 0.20f, 0.16f},
            {-0.45f, 0.35f, 0.14f}, {0.05f, -0.50f, 0.12f}, {-0.10f, 0.55f, 0.10f}, {0.0f, -0.84f, 0.10f}, {0.0f, 0.84f, 0.10f}};
    private static final float[][] CAPD = {
            {0f, 0f, 1.0f}, {-0.7f, 0.15f, 0.7f}, {0.7f, 0.15f, 0.7f}, {-0.4f, -0.35f, 0.65f}, {0.4f, -0.35f, 0.65f},
            {0f, -0.55f, 0.6f}, {-1.05f, 0.4f, 0.45f}, {1.05f, 0.4f, 0.45f}, {0f, 0.45f, 0.7f}};
    private static final float[][] STARS = new float[90][3];
    private static final float[] BUILD = new float[40];

    static {
        Random r = new Random(3);
        for (float[] s : STARS) {
            s[0] = r.nextFloat();
            s[1] = r.nextFloat();
            s[2] = r.nextFloat() * 6.28f;
        }
        Random b = new Random(11);
        for (int i = 0; i < BUILD.length; i++) BUILD[i] = b.nextFloat();
    }

    private AlertManager() {
    }

    // ------------------------------------------------------------------ API

    static int tierOf(long amount) {
        long[] th = GaksBagis.CONFIG.tiers;
        int tier = 0;
        for (int i = 0; i < th.length && i < 5; i++) {
            if (amount >= th[i]) tier = i + 1;
        }
        return tier;
    }

    static void push(String name, long amount) {
        QUEUE.add(new Alert(name, amount, tierOf(amount)));
    }

    static void clear() {
        QUEUE.clear();
        cur = null;
        ps.clear();
        shocks.clear();
        Fx.Particles.holeR = 0f;
    }

    static String fmt(long n) {
        String s = Long.toString(n);
        if (!GaksBagis.CONFIG.groupDigits) return s;
        StringBuilder sb = new StringBuilder();
        int cnt = 0;
        for (int i = s.length() - 1; i >= 0; i--) {
            sb.append(s.charAt(i));
            if (++cnt % 3 == 0 && i > 0) sb.append('.');
        }
        return sb.reverse().toString();
    }

    // ------------------------------------------------------------------ yardımcılar

    private static boolean once(int idx, float at) {
        if (!fired[idx] && t >= at) {
            fired[idx] = true;
            return true;
        }
        return false;
    }

    private static int n(int i, float rate, float dt) {
        acc[i] += rate * dt;
        int k = (int) acc[i];
        acc[i] -= k;
        return k;
    }

    private static int pick(int[] a) {
        return a[Fx.R.nextInt(a.length)];
    }

    private static float rf(float a, float b) {
        return a + (b - a) * Fx.R.nextFloat();
    }

    private static void snd(SoundEvent ev, float pitch, float vol) {
        if (!GaksBagis.CONFIG.sound) return;
        MinecraftClient mc = MinecraftClient.getInstance();
        mc.getSoundManager().play(PositionedSoundInstance.master(ev, pitch, vol));
    }

    private static void burst(float cx, float cy, int count, float minS, float maxS, int[] cols, float life, float grav, float size) {
        for (int i = 0; i < count; i++) {
            double ang = Fx.R.nextDouble() * Math.PI * 2.0;
            float sp = rf(minS, maxS);
            Fx.P p = ps.add(cx, cy, (float) Math.cos(ang) * sp, (float) Math.sin(ang) * sp,
                    rf(life * 0.6f, life), rf(size * 0.7f, size * 1.4f), pick(cols));
            p.ay = grav;
            p.drag = 1.4f;
            if (Fx.R.nextFloat() < 0.25f) p.shape = 1;
        }
    }

    private static void shock(float cx, float cy, float speed, float life, int rgb, float flat) {
        Shock s = new Shock();
        s.cx = cx;
        s.cy = cy;
        s.speed = speed;
        s.life = life;
        s.rgb = rgb;
        s.flat = flat;
        shocks.add(s);
    }

    private static void drawShocks(DrawContext c, float dt) {
        for (int i = shocks.size() - 1; i >= 0; i--) {
            Shock s = shocks.get(i);
            s.age += dt;
            if (s.age >= s.life) {
                shocks.remove(i);
                continue;
            }
            float r = s.age * s.speed;
            float a = 1f - s.age / s.life;
            if (s.flat >= 0.99f) Fx.ring(c, s.cx, s.cy, r, 3, s.rgb, a);
            else Fx.ellipseRing(c, s.cx, s.cy, r, r * s.flat, 3, s.rgb, a);
        }
    }

    private static int accent(int tier) {
        return switch (tier) {
            case 0 -> 0x5EEAD4;
            case 1 -> 0xFFC83D;
            case 2 -> 0xB05CFF;
            case 3 -> 0xFF9F43;
            case 4 -> Fx.hsv(t * 0.4f, 0.7f, 1f);
            default -> 0xFF4D1F;
        };
    }

    // ------------------------------------------------------------------ ana döngü

    static void render(DrawContext c) {
        MinecraftClient mc = MinecraftClient.getInstance();
        long now = System.nanoTime();
        float dt = last == 0L ? 0f : Math.min(0.08f, (now - last) / 1_000_000_000f);
        last = now;

        if (cur == null) {
            cur = QUEUE.poll();
            if (cur == null) {
                last = 0L;
                return;
            }
            begin();
            dt = 0f;
        }
        if (!GaksBagis.CONFIG.enabled) {
            clear();
            return;
        }

        t += dt;
        int sw = c.getScaledWindowWidth();
        int sh = c.getScaledWindowHeight();
        cardW = Math.min(sw - 16, 280);
        cardX = (sw - cardW) / 2;
        cardY = 44;

        int tier = cur.tier();
        float dur = DURATION[tier];
        float env = Fx.clamp01(Math.min(t / 0.4f, (dur - t) / 0.8f));
        float cardStart = tier == 5 ? 10.0f : 0.25f;
        Fx.Particles.holeR = 0f;

        switch (tier) {
            case 0 -> fx0(dt);
            case 1 -> fx1(c, sw, sh, dt, env);
            case 2 -> fx2(c, sw, sh, dt, env);
            case 3 -> fx3(c, sw, sh, dt, dur, env);
            case 4 -> fx4(c, sw, sh, dt, env);
            default -> fx5(c, sw, sh, dt, env);
        }

        // kart açılış sesi
        if (once(2, cardStart)) {
            switch (tier) {
                case 0 -> snd(SoundEvents.ENTITY_EXPERIENCE_ORB_PICKUP, 1.0f, 1f);
                case 1 -> snd(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.0f, 1f);
                case 2 -> {
                    snd(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.25f, 1f);
                    snd(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.0f, 0.8f);
                }
                case 3 -> {
                    snd(SoundEvents.BLOCK_END_PORTAL_SPAWN, 1.0f, 0.5f);
                    snd(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.9f, 0.9f);
                }
                case 4 -> {
                    snd(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1.1f, 1f);
                    snd(SoundEvents.ENTITY_PLAYER_LEVELUP, 1.4f, 1f);
                }
                default -> {
                    snd(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 0.7f, 1f);
                    snd(SoundEvents.ENTITY_PLAYER_LEVELUP, 0.7f, 1f);
                }
            }
        }

        ps.update(dt);
        ps.draw(c);
        drawShocks(c, dt);
        if (tier == 5) postNuke(c, sw, sh);
        drawCard(c, mc, cardStart, dur);

        if (t >= dur) {
            cur = null;
            ps.clear();
            shocks.clear();
            Fx.Particles.holeR = 0f;
        }
    }

    private static void begin() {
        t = 0f;
        java.util.Arrays.fill(fired, false);
        java.util.Arrays.fill(acc, 0f);
        ps.clear();
        shocks.clear();
        Fx.Particles.holeR = 0f;
    }

    // ------------------------------------------------------------------ seviye 0: küçük

    private static void fx0(float dt) {
        for (int i = n(0, 6f, dt); i > 0; i--) {
            Fx.P p = ps.add(cardX + rf(0, cardW), cardY + rf(0, CARD_H), rf(-8, 8), rf(-20, -6), rf(0.5f, 0.9f), 2f, pick(WHITES));
            p.shape = 1;
        }
    }

    // ------------------------------------------------------------------ seviye 1: sarı

    private static void fx1(DrawContext c, int sw, int sh, float dt, float env) {
        float cx = sw / 2f;
        float cy = cardY + CARD_H / 2f;
        Fx.rays(c, cx, cy, 16, 26f, Math.max(sw, sh) * 0.6f, t * 0.15f, 0xFFC83D, 0.17f * env);

        if (once(0, 0.2f)) {
            burst(cx, cy, 70, 60, 200, GOLD, 1.3f, 70f, 2.5f);
            shock(cx, cy, 260f, 1.0f, 0xFFC83D, 1f);
        }
        for (int i = n(0, 26f, dt); i > 0; i--) {
            ps.add(rf(0, sw), -4, rf(-8, 8), rf(45, 95), 6f, rf(2f, 3.5f), pick(GOLD));
        }
        for (int i = n(1, 12f, dt); i > 0; i--) {
            Fx.P p = ps.add(cardX + rf(0, cardW), cardY + rf(-10, CARD_H), 0f, rf(-10, 5), rf(0.5f, 0.9f), 2f, pick(GOLD_L));
            p.shape = 1;
        }
    }

    // ------------------------------------------------------------------ seviye 2: mor

    private static void fx2(DrawContext c, int sw, int sh, float dt, float env) {
        float cx = sw / 2f;
        float cy = cardY + CARD_H / 2f;
        float far = Math.max(sw, sh) * 0.65f;
        Fx.rays(c, cx, cy, 22, 26f, far, t * 0.2f, 0xB05CFF, 0.20f * env);
        Fx.rays(c, cx, cy, 22, 26f, far, -t * 0.13f + 0.1f, 0xFF5CE1, 0.12f * env);
        Fx.edgeGlow(c, sw, sh, 0x8A3DFF, 0.30f * env);

        if (once(0, 0.2f)) {
            burst(cx, cy, 140, 70, 240, PURP, 1.5f, 60f, 2.5f);
            shock(cx, cy, 320f, 1.2f, 0xB05CFF, 1f);
        }
        if (once(1, 0.45f)) shock(cx, cy, 380f, 1.2f, 0xFF5CE1, 1f);

        for (int i = n(0, 50f, dt); i > 0; i--) {
            ps.add(rf(0, sw), -4, rf(-10, 10), rf(50, 110), 6f, rf(2f, 4f), pick(PURP));
        }
        for (int i = n(1, 28f, dt); i > 0; i--) {
            ps.add(rf(0, sw), sh + 4, rf(-10, 10), -rf(40, 110), 6f, rf(2f, 4f), pick(PURP));
        }
        for (int i = n(2, 20f, dt); i > 0; i--) {
            Fx.P p = ps.add(rf(0, sw), rf(0, sh), 0f, rf(-8, 4), rf(0.5f, 1.0f), 2f, pick(PURP));
            p.shape = 1;
        }
    }

    // ------------------------------------------------------------------ seviye 3: kara delik

    private static void fx3(DrawContext c, int sw, int sh, float dt, float dur, float env) {
        float hx = sw / 2f;
        float hy = sh * 0.60f;
        float grow = Fx.ease(t / 1.8f);
        float shrink = Fx.clamp01((dur - t) / 1.2f);
        float R = Math.min(sw, sh) * 0.11f * grow * shrink;

        Fx.rect(c, 0, 0, sw, sh, 0x050010, 0.50f * env);
        Fx.edgeGlow(c, sw, sh, 0x7A3CFF, 0.35f * env);

        if (R > 2f) {
            for (int k = 5; k >= 1; k--) Fx.disc(c, hx, hy, R + k * 7f, 0x6A2CFF, 0.07f * env);
            Fx.disc(c, hx, hy, R, 0x000000, 1f);
            Fx.ring(c, hx, hy, R + 1f, 2, 0xFFB347, 0.95f * env);
            Fx.ring(c, hx, hy, R + 3f, 2, 0xFF6A00, 0.50f * env);
        }
        Fx.Particles.holeX = hx;
        Fx.Particles.holeY = hy;
        Fx.Particles.holeR = R;

        if (once(0, 0.2f)) shock(hx, hy, 300f, 1.4f, 0x8A3DFF, 0.55f);

        if (R > 6f && t < dur - 1.0f) {
            for (int i = n(0, 110f, dt); i > 0; i--) {
                float rad0 = R * rf(2.0f, 5.0f);
                if (Fx.R.nextFloat() < 0.25f) rad0 = Math.max(sw, sh) * rf(0.25f, 0.5f);
                ps.orbit(hx, hy, rf(0f, 6.283f), rad0, rf(1.0f, 1.6f), rad0 * rf(0.30f, 0.50f),
                        0.38f, R * 0.55f, rf(1.5f, 2.6f), pick(DISK));
            }
        }
        for (int i = n(1, 8f, dt); i > 0; i--) {
            Fx.P p = ps.add(rf(0, sw), rf(0, sh), 0f, rf(-6, 4), rf(0.6f, 1.1f), 2f, pick(PURP));
            p.shape = 1;
        }
    }

    // ------------------------------------------------------------------ seviye 4: maksimum

    private static void fx4(DrawContext c, int sw, int sh, float dt, float env) {
        float cx = sw / 2f;
        float cy = cardY + CARD_H / 2f;
        float hue = t * 0.35f;
        float far = Math.max(sw, sh) * 0.7f;

        Fx.edgeGlow(c, sw, sh, Fx.hsv(hue, 0.8f, 1f), 0.45f * env);
        Fx.rays(c, cx, cy, 28, 26f, far, t * 0.25f, Fx.hsv(hue, 0.8f, 1f), 0.20f * env);
        Fx.rays(c, cx, cy, 28, 26f, far, -t * 0.18f, Fx.hsv(hue + 0.5f, 0.8f, 1f), 0.16f * env);

        float flash = Math.max(0f, 0.65f - t * 1.3f);
        if (flash > 0f) Fx.rect(c, 0, 0, sw, sh, 0xFFFFFF, flash);

        if (once(0, 0.2f)) {
            burst(cx, cy, 200, 80, 300, new int[]{0xFF4D4D, 0xFFD34D, 0x4DFF88, 0x4DB8FF, 0xB05CFF, 0xFFFFFF}, 1.6f, 80f, 2.8f);
        }

        // konfeti yağmuru
        for (int i = n(0, 140f, dt); i > 0; i--) {
            ps.add(rf(0, sw), -4, rf(-40, 40), rf(60, 160), 5f, rf(2f, 4f), Fx.hsv(Fx.R.nextFloat(), 0.85f, 1f));
        }
        // alttan yükselen kıvılcımlar
        for (int i = n(1, 60f, dt); i > 0; i--) {
            ps.add(rf(0, sw), sh + 4, rf(-15, 15), -rf(60, 150), 3f, rf(2f, 3f), Fx.hsv(Fx.R.nextFloat(), 0.6f, 1f));
        }
        // parıltılar
        for (int i = n(2, 40f, dt); i > 0; i--) {
            Fx.P p = ps.add(rf(0, sw), rf(0, sh), 0f, 0f, rf(0.4f, 0.8f), 2f, pick(WHITES));
            p.shape = 1;
        }
        // havai fişekler
        for (int i = n(3, 2.6f, dt); i > 0; i--) {
            float fx = rf(sw * 0.12f, sw * 0.88f);
            float fy = rf(sh * 0.15f, sh * 0.65f);
            int col = Fx.hsv(Fx.R.nextFloat(), 0.85f, 1f);
            burst(fx, fy, 55, 35, 130, new int[]{col, 0xFFFFFF, col}, 1.5f, 90f, 2.5f);
            if (Fx.R.nextFloat() < 0.3f) snd(SoundEvents.ENTITY_FIREWORK_ROCKET_BLAST, rf(0.9f, 1.2f), 0.7f);
        }
        // şok dalgaları
        for (int i = n(4, 1.1f, dt); i > 0; i--) {
            shock(cx, cy, 300f, 1.1f, Fx.hsv(hue, 0.8f, 1f), 1f);
        }
    }

    // ------------------------------------------------------------------ seviye 5: nükleer

    private static void fx5(DrawContext c, int sw, int sh, float dt, float env) {
        float sa = Fx.clamp01(Math.min(t / 0.6f, (10.5f - t) / 1.0f)); // sahne opaklığı
        float cx = sw / 2f;
        float cy = sh * 0.52f;
        float R0 = Math.min(sw, sh) * 0.26f;
        float R = R0 * Fx.ease(t / 1.2f);

        // ---- olay zamanları ----
        if (once(8, 0.9f)) snd(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.5f, 0.6f);
        for (int i = 0; i < 3; i++) {
            float ti = NL[i] + FLIGHT;
            if (once(9 + i, ti)) {
                float px = cx + NT[i][0] * R0;
                float py = cy + NT[i][1] * R0;
                burst(px, py, i == 2 ? 120 : 60, 50, 220, FIRE, 1.4f, 60f, 2.5f);
                shock(px, py, i == 2 ? 420f : 200f, 1.0f, 0xFFD27A, 1f);
                if (i == 2) {
                    shock(cx, cy, 520f, 1.6f, 0xFFFFFF, 1f);
                    shock(cx, cy, 300f, 1.2f, 0xFF7A1A, 1f);
                    snd(SoundEvents.ENTITY_WITHER_SPAWN, 0.5f, 1f);
                }
                snd(SoundEvents.ENTITY_LIGHTNING_BOLT_THUNDER, 0.6f - i * 0.1f, 1f);
            }
        }
        if (once(12, 5.2f)) snd(SoundEvents.ENTITY_ENDER_DRAGON_GROWL, 0.5f, 0.8f);

        if (t < 5.2f) {
            // ---- uzay + dünya + füzeler ----
            Fx.rect(c, 0, 0, sw, sh, 0x02030A, sa);
            for (float[] s : STARS) {
                float tw = 0.4f + 0.6f * (float) Math.sin(t * 2f + s[2]);
                Fx.rect(c, (int) (s[0] * sw), (int) (s[1] * sh), 2, 2, 0xFFFFFF, Math.max(0f, tw) * sa);
            }

            float shake = Fx.clamp01((t - 4.2f) / 0.8f);
            float ex = cx + (Fx.R.nextFloat() - 0.5f) * 6f * shake;
            float ey = cy + (Fx.R.nextFloat() - 0.5f) * 6f * shake;
            if (R > 2f) drawEarth(c, ex, ey, R, sa);

            // çarpma izleri (parlayan ateş topları)
            for (int i = 0; i < 3; i++) {
                float age = t - (NL[i] + FLIGHT);
                if (age < 0f) continue;
                float px = cx + NT[i][0] * R0;
                float py = cy + NT[i][1] * R0;
                float r = R0 * 0.2f * Fx.ease(age / 0.5f);
                Fx.disc(c, px, py, r, 0xFF5A1F, 0.85f * Math.max(0.35f, 1f - age / 3f));
                Fx.disc(c, px, py, r * 0.5f, 0xFFD27A, Math.max(0f, 1f - age / 1.2f));
            }

            // füzeler
            for (int i = 0; i < 3; i++) {
                float f = (t - NL[i]) / FLIGHT;
                if (f < 0f || f >= 1f) continue;
                float sx = sw * NSX[i];
                float sy = -20f;
                float tx = cx + NT[i][0] * R0;
                float ty = cy + NT[i][1] * R0;
                float e = f * f;
                float mx = Fx.lerp(sx, tx, e);
                float my = Fx.lerp(sy, ty, e);
                float dx = tx - sx;
                float dy = ty - sy;
                float len = (float) Math.sqrt(dx * dx + dy * dy);
                dx /= len;
                dy /= len;

                Fx.disc(c, mx, my, 7f, 0xFF8A1F, 0.45f * sa);
                for (int k = 0; k < 8; k++) {
                    int col = k == 0 ? 0xFF3B30 : (k > 5 ? 0x9CA3AF : 0xE5E7EB);
                    Fx.rect(c, Math.round(mx - dx * k * 2.2f) - 1, Math.round(my - dy * k * 2.2f) - 1, 3, 3, col, sa);
                }
                for (int k = n(4 + i, 90f, dt); k > 0; k--) {
                    ps.add(mx - dx * 18f + rf(-2, 2), my - dy * 18f + rf(-2, 2), -dx * 25f + rf(-15, 15), -dy * 25f + rf(-15, 15),
                            rf(0.4f, 0.8f), rf(2f, 3.5f), pick(FIRE));
                }
            }

            // uyarı yazısı
            if (t > 0.7f && t < 4.2f) {
                float blink = 0.6f + 0.4f * (float) Math.sin(t * 12f);
                Fx.edgeGlow(c, sw, sh, 0xFF1F1F, 0.5f * blink * sa);
                String w1 = "!!! UYARI !!!";
                String w2 = "NÜKLEER FÜZELER YAKLAŞIYOR";
                int s1 = 3;
                int s2 = Math.max(1, Math.min(2, (sw - 20) / Math.max(1, PixelFont.width(w2, 1))));
                PixelFont.draw(c, w1, (sw - PixelFont.width(w1, s1)) / 2, 18, s1, Fx.argb(blink * sa, 0xFF3B30));
                PixelFont.draw(c, w2, (sw - PixelFont.width(w2, s2)) / 2, 18 + 7 * s1 + 12, s2, Fx.argb(blink * sa, 0xFFB4A8));
            }
        } else if (t < 10.5f) {
            drawScene(c, sw, sh, dt, sa);
        }

        // ---- kart aşaması: ateş efektleri ----
        if (t >= 10.0f) {
            float ccy = cardY + CARD_H / 2f;
            Fx.edgeGlow(c, sw, sh, 0xFF5A1F, 0.40f * env);
            Fx.rays(c, cx, ccy, 20, 26f, Math.max(sw, sh) * 0.65f, t * 0.18f, 0xFF7A1A, 0.18f * env);
            if (once(13, 10.0f)) {
                burst(cx, ccy, 150, 70, 260, FIRE, 1.5f, 60f, 2.6f);
                shock(cx, ccy, 340f, 1.2f, 0xFF7A1A, 1f);
            }
            for (int i = n(7, 80f, dt); i > 0; i--) {
                ps.add(rf(0, sw), sh + 4, rf(-15, 15), -rf(50, 140), 3f, rf(2f, 3.5f), pick(FIRE));
            }
        }
    }

    private static void drawEarth(DrawContext c, float cx, float cy, float R, float sa) {
        Fx.disc(c, cx, cy, R + 10f, 0x5AA9FF, 0.10f * sa);
        Fx.disc(c, cx, cy, R + 5f, 0x7FC0FF, 0.16f * sa);
        Fx.disc(c, cx, cy, R, 0x1B5FB8, sa);
        Fx.disc(c, cx - R * 0.22f, cy - R * 0.22f, R * 0.6f, 0x3C8DE0, 0.30f * sa);
        for (int i = 0; i < CONT.length; i++) {
            float[] k = CONT[i];
            int col = i >= 7 ? 0xF2F7FF : 0x3AA64A;
            Fx.disc(c, cx + k[0] * R, cy + k[1] * R, k[2] * R, col, sa);
            if (i < 7) Fx.disc(c, cx + k[0] * R + k[2] * R * 0.15f, cy + k[1] * R + k[2] * R * 0.15f, k[2] * R * 0.6f, 0x2F8A3C, sa);
        }
        Fx.disc(c, cx - R * 0.15f, cy - R * 0.35f, R * 0.12f, 0xFFFFFF, 0.30f * sa);
        Fx.disc(c, cx + R * 0.30f, cy + R * 0.40f, R * 0.10f, 0xFFFFFF, 0.25f * sa);
    }

    private static void drawScene(DrawContext c, int sw, int sh, float dt, float sa) {
        int gy = (int) (sh * 0.84f);
        float cx = sw / 2f;

        // gökyüzü
        for (int y = 0; y < gy; y += 4) {
            float f = (float) y / gy;
            int col = f < 0.55f ? Fx.mix(0x1A0605, 0x8E2A0C, f / 0.55f) : Fx.mix(0x8E2A0C, 0xFFA03C, (f - 0.55f) / 0.45f);
            Fx.rect(c, 0, y, sw, 4, col, sa);
        }
        // zemin + yıkılan şehir silueti
        Fx.rect(c, 0, gy, sw, sh - gy, 0x0D0605, sa);
        float ruin = 1f - 0.7f * Fx.clamp01((t - 5.4f) / 1.5f);
        int bw = sw / BUILD.length + 1;
        for (int i = 0; i < BUILD.length; i++) {
            int h = (int) (sh * (0.02f + 0.05f * BUILD[i]) * ruin);
            Fx.rect(c, i * sw / BUILD.length, gy - h, bw, h, 0x1A0C0A, sa);
        }

        float age = t - 5.2f;
        float g = Fx.ease(age / 4.0f);

        // zemin şok dalgası + toz tabanı
        Fx.ellipseRing(c, cx, gy, age * sw * 0.35f, age * sw * 0.04f + 2f, 3, 0xFFE0A0, Math.max(0f, 1f - age / 2.2f) * sa);
        Fx.ellipse(c, cx, gy, sw * 0.12f * g + 4f, sh * 0.025f * g + 1f, 0x5A3B2E, 0.9f * sa);

        float capR = sh * 0.17f * g;
        float topY = gy - sh * 0.52f * g;
        float capCy = topY + capR * 0.1f;

        // gövde
        if (g > 0.02f) {
            float w0 = sw * 0.05f * (0.5f + 0.5f * g);
            int yTop = (int) capCy;
            for (int y = gy; y > yTop; y -= 2) {
                float f = (gy - y) / Math.max(1f, gy - capCy);
                float flare = 1f + 0.9f * (float) Math.pow(1f - f, 3);
                float w = w0 * flare * (0.8f + 0.2f * (float) Math.sin(y * 0.15f + t * 3f));
                int col = Fx.mix(0xFF7A1A, 0x5A4A44, Math.min(1f, f * 1.1f));
                Fx.rect(c, Math.round(cx - w / 2f), y, Math.round(w), 2, col, 0.95f * sa);
            }
        }
        // mantar başlığı
        if (capR > 3f) {
            for (float[] d : CAPD) {
                float dx = cx + d[0] * capR;
                float dy = capCy + d[1] * capR;
                float r = d[2] * capR;
                Fx.disc(c, dx, dy, r, 0x4A3B38, 0.96f * sa);
                Fx.disc(c, dx, dy + r * 0.05f, r * 0.8f, 0x8A4B2A, 0.95f * sa);
                Fx.disc(c, dx, dy + r * 0.10f, r * 0.55f, 0xE0661A, 0.90f * sa);
            }
            Fx.disc(c, cx, capCy + capR * 0.15f, capR * 0.45f, 0xFFB347, 0.90f * sa);
            Fx.disc(c, cx, capCy + capR * 0.15f, capR * 0.22f * (1f - 0.6f * g), 0xFFF1C0, 0.90f * sa);
        }

        // közler
        if (t > 5.3f) {
            for (int i = n(6, 70f, dt); i > 0; i--) {
                ps.add(rf(0, sw), gy + rf(0, sh - gy), rf(-10, 10), -rf(30, 110), rf(1.5f, 3f), rf(2f, 3.5f), pick(FIRE));
            }
        }
    }

    private static void postNuke(DrawContext c, int sw, int sh) {
        float f;
        if (t < 4.2f) f = 0f;
        else if (t < 5.1f) f = (float) Math.pow((t - 4.2f) / 0.9f, 2.0);
        else f = Fx.clamp01(1f - (t - 5.1f) / 1.1f);
        if (f > 0f) Fx.rect(c, 0, 0, sw, sh, 0xFFFFFF, f);
    }

    // ------------------------------------------------------------------ bağış kartı

    private static void drawCard(DrawContext c, MinecraftClient mc, float cardStart, float dur) {
        if (t < cardStart) return;
        TextRenderer tr = mc.textRenderer;
        int tier = cur.tier();

        float tin = Fx.clamp01((t - cardStart) / 0.55f);
        float tout = Fx.clamp01((t - (dur - 0.7f)) / 0.7f);
        final float a = Math.min(1f, tin * 3f) * (1f - tout);
        if (a <= 0.01f) return;
        final float ft = t;

        int off = (int) ((Fx.easeOutBack(tin) - 1f) * (CARD_H + 90)) - (int) (tout * 28f);
        int x0 = cardX;
        int y0 = cardY + off;
        int w = cardW;
        int h = CARD_H;
        int ac = accent(tier);

        // ---- üst başlık şeridi ----
        String title = TITLES[tier];
        int ts = 2;
        int tw = PixelFont.width(title, ts);
        int bw = tw + 28;
        int bh = 32;
        int bx = x0 + (w - bw) / 2;
        int by = y0 - 26;
        Fx.rect(c, bx - 2, by - 2, bw + 4, bh + 2, ac, a);
        Fx.rect(c, bx, by, bw, bh, 0x0E1018, 0.95f * a);
        for (int xx = bx + 4; xx < bx + bw - 4; xx += 8) {
            float tw2 = 0.4f + 0.6f * (float) Math.sin(ft * 6f + xx * 0.4f);
            Fx.rect(c, xx, by - 2, 2, 2, 0xFFFFFF, Math.max(0f, tw2) * a);
        }
        PixelFont.draw(c, title, bx + 14, by + 8, ts, Fx.argb(a, Fx.mix(ac, 0xFFFFFF, 0.55f)));

        // ---- kart ----
        Fx.rect(c, x0 - 2, y0 - 2, w + 4, h + 4, ac, a);
        Fx.rect(c, x0, y0, w, h, 0x10121A, 0.94f * a);
        Fx.rect(c, x0 + 3, y0 + 3, w - 6, 1, ac, 0.35f * a);

        // simge: gönderenin baş harfi
        int icx = x0 + 30;
        int icy = y0 + h / 2 - 3;
        Fx.disc(c, icx, icy, 21f, ac, a);
        Fx.disc(c, icx, icy, 17f, 0x161208, a);
        String ini = cur.name().isEmpty() ? "?" : cur.name().substring(0, 1);
        int iw = PixelFont.width(ini, 3);
        if (iw > 0) PixelFont.draw(c, ini, icx - iw / 2, icy - 10, 3, Fx.argb(a, Fx.mix(ac, 0xFFFFFF, 0.5f)));

        int tx = x0 + 58;
        c.drawTextWithShadow(tr, Text.literal("BAĞIŞ ALINDI"), tx, y0 + 8, Fx.argb(a, Fx.mix(ac, 0xFFFFFF, 0.3f)));

        if (tier >= 1) {
            String chip = "SEVİYE " + ROMAN[tier];
            int cw = tr.getWidth(chip);
            int chx = x0 + w - 8 - cw;
            Fx.rect(c, chx - 4, y0 + 5, cw + 8, 13, ac, 0.25f * a);
            c.drawTextWithShadow(tr, Text.literal(chip), chx, y0 + 8, Fx.argb(a, ac));
        }

        String nm = cur.name();
        c.drawTextWithShadow(tr, Text.literal(nm), tx, y0 + 21, Fx.argb(a, 0xFFFFFF));
        c.drawTextWithShadow(tr, Text.literal(" bağış attı"), tx + tr.getWidth(nm), y0 + 21, Fx.argb(a, 0xB8BDC9));

        // ---- büyük miktar ----
        String amt = fmt(cur.amount());
        int base = Math.max(1, PixelFont.width(amt, 1));
        int s = Math.max(1, Math.min(4, (w - 58 - 12) / base));
        int ay = y0 + 34;
        PixelFont.draw(c, amt, tx + s, ay + s, s, Fx.argb(0.55f * a, ac));
        if (tier == 4) {
            PixelFont.drawEach(c, amt, tx, ay, s, i -> Fx.argb(a, Fx.hsv(ft * 0.5f + i * 0.08f, 0.55f, 1f)));
        } else {
            int main = switch (tier) {
                case 1 -> 0xFFE08A;
                case 2 -> 0xEBD5FF;
                case 3 -> 0xFFD9A8;
                case 5 -> 0xFFD27A;
                default -> 0xFFFFFF;
            };
            PixelFont.draw(c, amt, tx, ay, s, Fx.argb(a, main));
        }

        // ---- kalan süre çubuğu ----
        float total = Math.max(0.1f, dur - 0.7f - cardStart);
        float remain = Fx.clamp01(1f - (t - cardStart) / total);
        int barW = w - 16;
        Fx.rect(c, x0 + 8, y0 + h - 9, barW, 3, 0x000000, 0.5f * a);
        Fx.rect(c, x0 + 8, y0 + h - 9, (int) (barW * remain), 3, ac, a);
    }
}
