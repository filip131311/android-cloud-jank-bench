package com.argent.jankbench;

import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Build;
import android.os.Bundle;
import android.util.Log;
import android.view.Choreographer;
import android.view.View;
import android.view.WindowManager;

import java.util.Arrays;
import java.util.Locale;
import java.util.Random;

/**
 * Self-running rendering benchmark. Three stages of rising load, each drawn
 * purely as a function of elapsed time, so two devices show the same scene at
 * the same moment and any difference on screen is dropped frames.
 */
public class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        getWindow().addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
        setContentView(new BenchView(this));
    }

    static class BenchView extends View implements Choreographer.FrameCallback {
        static final String[] NAMES = {"Light", "Medium", "Heavy"};
        static final int[] LAYERS = {30, 120, 360};
        static final double COUNTDOWN = 2.0, STAGE = 7.0;
        static final int MAX_LAYERS = 360, GRAPH = 90, TRAIL = 28;
        static final int[] HUES = {0xFF4F8CFF, 0xFF22C7A9, 0xFFF5A524, 0xFFE5484D, 0xFFA78BFA, 0xFFE8EAED};

        final Paint[] blob = new Paint[HUES.length];
        final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
        final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        final float[] px = new float[MAX_LAYERS], py = new float[MAX_LAYERS], ax = new float[MAX_LAYERS],
                ay = new float[MAX_LAYERS], wx = new float[MAX_LAYERS], wy = new float[MAX_LAYERS],
                ph = new float[MAX_LAYERS], rad = new float[MAX_LAYERS];
        final float[][] samples = new float[3][4096];
        final int[] count = new int[3];
        final float[] graph = new float[GRAPH];
        final float[] trail = new float[TRAIL];
        int graphHead, trailHead;
        long start, last;
        double t;
        float fps, worst;
        int winFrames;
        long winStart;
        boolean done;
        final float refresh;
        float d;

        BenchView(Context c) {
            super(c);
            d = getResources().getDisplayMetrics().density;
            refresh = c.getDisplay() != null ? c.getDisplay().getRefreshRate() : 60f;
            for (int i = 0; i < HUES.length; i++) {
                Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
                int col = HUES[i];
                p.setShader(new RadialGradient(0, 0, 1f,
                        new int[]{(col & 0x00FFFFFF) | 0xC0000000, (col & 0x00FFFFFF) | 0x40000000, col & 0x00FFFFFF},
                        new float[]{0f, 0.6f, 1f}, Shader.TileMode.CLAMP));
                blob[i] = p;
            }
            Random r = new Random(7);
            for (int i = 0; i < MAX_LAYERS; i++) {
                px[i] = r.nextFloat(); py[i] = r.nextFloat();
                ax[i] = 0.10f + 0.30f * r.nextFloat(); ay[i] = 0.08f + 0.22f * r.nextFloat();
                wx[i] = 0.5f + 1.6f * r.nextFloat(); wy[i] = 0.5f + 1.6f * r.nextFloat();
                ph[i] = 6.28f * r.nextFloat(); rad[i] = 0.09f + 0.13f * r.nextFloat();
            }
            text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
            Choreographer.getInstance().postFrameCallback(this);
        }

        int stage() {
            if (t < COUNTDOWN) return -1;
            int s = (int) ((t - COUNTDOWN) / STAGE);
            return s > 2 ? 3 : s;
        }

        @Override
        public void doFrame(long now) {
            if (start == 0) { start = now; winStart = now; }
            t = (now - start) / 1e9;
            int s = stage();
            if (last != 0 && s >= 0 && s < 3) {
                float ms = (now - last) / 1e6f;
                if (count[s] < samples[s].length) samples[s][count[s]++] = ms;
                graph[graphHead] = ms; graphHead = (graphHead + 1) % GRAPH;
                if (ms > worst) worst = ms;
            }
            winFrames++;
            if (now - winStart >= 500_000_000L) {
                fps = winFrames * 1e9f / (now - winStart);
                winFrames = 0; winStart = now;
            }
            last = now;
            if (s == 3 && !done) { done = true; report(); }
            invalidate();
            if (!done) Choreographer.getInstance().postFrameCallback(this);
        }

        float[] stats(int s) {
            int n = count[s];
            if (n == 0) return new float[]{0, 0, 0, 0, 0};
            float[] a = Arrays.copyOf(samples[s], n);
            float sum = 0; int stutter = 0;
            for (float v : a) { sum += v; if (v > 50f) stutter++; }
            Arrays.sort(a);
            float p99 = a[Math.min(n - 1, (int) (0.99f * n))];
            return new float[]{1000f * n / sum, 1000f / p99, stutter, a[n - 1], n};
        }

        void report() {
            StringBuilder sb = new StringBuilder("{\"model\":\"" + Build.MODEL + "\",\"refresh\":" + refresh + ",\"stages\":[");
            for (int s = 0; s < 3; s++) {
                float[] v = stats(s);
                sb.append(String.format(Locale.US,
                        "%s{\"name\":\"%s\",\"layers\":%d,\"avg_fps\":%.1f,\"low1_fps\":%.1f,\"stutters\":%d,\"worst_ms\":%.1f,\"frames\":%d}",
                        s == 0 ? "" : ",", NAMES[s], LAYERS[s], v[0], v[1], (int) v[2], v[3], (int) v[4]));
            }
            Log.i("JankBench", "RESULT " + sb.append("]}"));
        }

        int tone(float ms) {
            return ms <= 18f ? 0xFF22C7A9 : ms <= 35f ? 0xFF4F8CFF : ms <= 67f ? 0xFFF5A524 : 0xFFE5484D;
        }

        void label(Canvas c, String s, float x, float y, float sp, int col, Paint.Align al) {
            text.setTextSize(sp * d); text.setColor(col); text.setTextAlign(al);
            c.drawText(s, x, y, text);
        }

        @Override
        protected void onDraw(Canvas c) {
            int w = getWidth(), h = getHeight();
            c.drawColor(0xFF0B0E11);
            int s = stage();
            float m = 20 * d;

            if (s >= 0 && s < 3) {
                int n = LAYERS[s];
                float tt = (float) t;
                for (int i = 0; i < n; i++) {
                    float x = (px[i] + ax[i] * (float) Math.sin(wx[i] * tt + ph[i])) * w;
                    float y = (py[i] + ay[i] * (float) Math.cos(wy[i] * tt + ph[i])) * h;
                    float r = rad[i] * w;
                    c.save(); c.translate(x, y); c.scale(r, r);
                    c.drawCircle(0, 0, 1f, blob[i % blob.length]);
                    c.restore();
                }
            }

            // Header panel
            fill.setColor(0xE60B0E11);
            c.drawRect(0, 0, w, 236 * d, fill);
            label(c, "JANK BENCH", m, 44 * d, 13, 0xFF8B949E, Paint.Align.LEFT);
            label(c, String.format(Locale.US, "%.1fs", Math.max(0, t - COUNTDOWN)), w - m, 44 * d, 13, 0xFF8B949E, Paint.Align.RIGHT);

            if (s == -1) {
                label(c, "Starting in " + (int) Math.ceil(COUNTDOWN - t), m, 110 * d, 34, Color.WHITE, Paint.Align.LEFT);
                label(c, Build.MODEL + "  ·  " + Math.round(refresh) + " Hz display", m, 140 * d, 13, 0xFF8B949E, Paint.Align.LEFT);
                return;
            }
            if (s == 3) { summary(c, w, m); return; }

            label(c, String.format(Locale.US, "%.0f", fps), m, 118 * d, 64, tone(fps > 0 ? 1000f / fps : 0), Paint.Align.LEFT);
            label(c, "FPS", m + 96 * d + (fps >= 100 ? 36 * d : 0), 118 * d, 16, 0xFF8B949E, Paint.Align.LEFT);
            label(c, "Stage " + (s + 1) + "/3 · " + NAMES[s], w - m, 92 * d, 17, Color.WHITE, Paint.Align.RIGHT);
            label(c, LAYERS[s] + " blended layers", w - m, 114 * d, 13, 0xFF8B949E, Paint.Align.RIGHT);
            label(c, String.format(Locale.US, "worst frame %.0f ms", worst), w - m, 134 * d, 13, 0xFF8B949E, Paint.Align.RIGHT);

            // Frame-time graph: one bar per frame, 100 ms full scale.
            float gx = m, gw = w - 2 * m, gb = 200 * d, gh = 50 * d, bw = gw / GRAPH;
            fill.setColor(0x33FFFFFF);
            c.drawRect(gx, gb - gh * 0.333f, gx + gw, gb - gh * 0.333f + 1, fill);
            c.drawRect(gx, gb - gh * 0.167f, gx + gw, gb - gh * 0.167f + 1, fill);
            for (int i = 0; i < GRAPH; i++) {
                float ms = graph[(graphHead + i) % GRAPH];
                if (ms <= 0) continue;
                fill.setColor(tone(ms));
                float bh = Math.min(1f, ms / 100f) * gh;
                c.drawRect(gx + i * bw, gb - bh, gx + (i + 1) * bw - 1, gb, fill);
            }
            label(c, "frame time, one bar per frame (lines: 60 and 30 fps)", m, 224 * d, 11, 0xFF8B949E, Paint.Align.LEFT);

            // Metronome: constant-speed marker; evenly spaced ghosts = smooth.
            float my = h - 70 * d, tw = w - 2 * m;
            double cyc = (t * 0.45) % 2.0;
            float pos = (float) (cyc < 1 ? cyc : 2 - cyc);
            trail[trailHead] = pos; trailHead = (trailHead + 1) % TRAIL;
            fill.setColor(0xE60B0E11);
            c.drawRect(0, my - 44 * d, w, h, fill);
            label(c, "even gaps = smooth · wide gaps = dropped frames", m, my - 24 * d, 11, 0xFF8B949E, Paint.Align.LEFT);
            fill.setColor(0x22FFFFFF);
            c.drawRect(m, my + 10 * d, m + tw, my + 12 * d, fill);
            for (int i = 0; i < TRAIL; i++) {
                float p = trail[(trailHead + i) % TRAIL];
                int a = (int) (255f * (i + 1) / TRAIL);
                fill.setColor((a << 24) | 0xFFFFFF);
                float x = m + p * tw;
                boolean head = i == TRAIL - 1;
                c.drawRect(x - (head ? 3 : 1) * d, my - (head ? 6 : 0) * d, x + (head ? 3 : 1) * d, my + 22 * d + (head ? 6 * d : 0), fill);
            }
        }

        void summary(Canvas c, int w, float m) {
            fill.setColor(0xFF0B0E11);
            c.drawRect(0, 0, w, getHeight(), fill);
            label(c, "JANK BENCH", m, 44 * d, 13, 0xFF8B949E, Paint.Align.LEFT);
            label(c, "Result", m, 104 * d, 34, Color.WHITE, Paint.Align.LEFT);
            label(c, Build.MODEL + "  ·  " + Math.round(refresh) + " Hz display", m, 130 * d, 13, 0xFF8B949E, Paint.Align.LEFT);
            float y = 190 * d;
            for (int s = 0; s < 3; s++) {
                float[] v = stats(s);
                label(c, NAMES[s] + " · " + LAYERS[s] + " layers", m, y, 14, 0xFF8B949E, Paint.Align.LEFT);
                label(c, String.format(Locale.US, "%.1f", v[0]), m, y + 52 * d, 44, tone(v[0] > 0 ? 1000f / v[0] : 999), Paint.Align.LEFT);
                label(c, "avg fps", m + 4 * d, y + 74 * d, 12, 0xFF8B949E, Paint.Align.LEFT);
                label(c, String.format(Locale.US, "%.1f", v[1]), w - m, y + 34 * d, 20, Color.WHITE, Paint.Align.RIGHT);
                label(c, "1% low fps", w - m, y + 50 * d, 11, 0xFF8B949E, Paint.Align.RIGHT);
                label(c, String.format(Locale.US, "%d stutters >50 ms · worst %.0f ms", (int) v[2], v[3]), w - m, y + 74 * d, 11, 0xFF8B949E, Paint.Align.RIGHT);
                fill.setColor(0x22FFFFFF);
                c.drawRect(m, y + 92 * d, w - m, y + 92 * d + 1, fill);
                y += 124 * d;
            }
        }
    }
}
