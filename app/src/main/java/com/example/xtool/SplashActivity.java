package com.example.xtool;

import android.app.Activity;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.Typeface;
import android.os.Bundle;
import android.view.View;
import java.util.Random;

public class SplashActivity extends Activity {

    private static final long DURATION = 3200;

    private static final int RED = 0xFFE53935;
    private static final int GOLD = 0xFFFFC83D;
    private static final int GRAY = 0xFF9AA4B2;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        getWindow().setStatusBarColor(Color.BLACK);
        getWindow().setNavigationBarColor(Color.BLACK);
        setContentView(new SplashView(this));
    }

    private void goNext() {
        startActivity(new Intent(this, MainActivity.class));
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out);
        finish();
    }

    private class SplashView extends View {

        private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint bg = new Paint();
        private final Bitmap logo;
        private final Rect src;
        private final RectF dst = new RectF();
        private final RectF bar = new RectF();
        private final Path clip = new Path();

        private static final int N = 52;
        private final float[] px = new float[N];
        private final float[] py = new float[N];
        private final float[] ps = new float[N];
        private final float[] pz = new float[N];
        private final float[] pf = new float[N];
        private final int[] pc = new int[N];

        private long startTime = 0;
        private boolean finished = false;

        SplashView(Context ctx) {
            super(ctx);
            logo = BitmapFactory.decodeResource(getResources(), R.drawable.logo);
            src = logo == null ? new Rect() : new Rect(0, 0, logo.getWidth(), logo.getHeight());
            Random r = new Random(7);
            int[] cols = {RED, GOLD, 0xFF29B6F6, 0xFFFFFFFF};
            for (int i = 0; i < N; i++) {
                px[i] = r.nextFloat();
                py[i] = r.nextFloat();
                ps[i] = 0.02f + r.nextFloat() * 0.06f;
                pz[i] = 1.2f + r.nextFloat() * 2.8f;
                pf[i] = r.nextFloat() * 6.28f;
                pc[i] = cols[r.nextInt(cols.length)];
            }
        }

        private float dp(float v) {
            return v * getResources().getDisplayMetrics().density;
        }

        private float clamp(float v) {
            return Math.max(0f, Math.min(1f, v));
        }

        private float easeOutBack(float x) {
            float c1 = 1.70158f;
            float c3 = c1 + 1f;
            return 1f + c3 * (float) Math.pow(x - 1f, 3) + c1 * (float) Math.pow(x - 1f, 2);
        }

        @Override
        protected void onSizeChanged(int w, int h, int ow, int oh) {
            bg.setShader(new LinearGradient(0, 0, 0, h,
                    new int[]{0xFF22050F, 0xFF0B0209, 0xFF000000},
                    new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
        }

        @Override
        protected void onDraw(Canvas c) {
            long now = System.currentTimeMillis();
            if (startTime == 0) startTime = now;
            float t = (now - startTime) / 1000f;
            float lin = Math.min(1f, (now - startTime) / (float) DURATION);
            float eased = lin < 0.5f
                    ? 2f * lin * lin
                    : 1f - (float) Math.pow(-2f * lin + 2f, 2) / 2f;
            int w = getWidth();
            int h = getHeight();

            c.drawRect(0, 0, w, h, bg);

            float size = Math.min(w * 0.64f, h * 0.34f);
            float cx = w / 2f;
            float cy = h * 0.36f;

            p.setShader(null);
            p.setLetterSpacing(0f);
            p.setStyle(Paint.Style.FILL);

            // floating particles
            for (int i = 0; i < N; i++) {
                float y = ((py[i] - t * ps[i]) % 1f + 1f) % 1f;
                float x = px[i] + (float) Math.sin(t * 0.8f + pf[i]) * 0.015f;
                float tw = 0.35f + 0.65f * (0.5f + 0.5f * (float) Math.sin(t * 2f + pf[i] * 3f));
                p.setColor(pc[i]);
                p.setAlpha((int) (150 * tw));
                c.drawCircle(x * w, y * h, dp(pz[i]), p);
            }

            // soft red glow behind the logo
            float pulse = 1f + 0.05f * (float) Math.sin(t * 3f);
            for (int k = 0; k < 9; k++) {
                p.setColor(RED);
                p.setAlpha(16 - k);
                c.drawCircle(cx, cy, size * (0.62f + 0.07f * k) * pulse, p);
            }

            // expanding rings
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(1.5f));
            for (int i = 0; i < 3; i++) {
                float ph = ((t * 0.45f) + i / 3f) % 1f;
                p.setColor(i % 2 == 0 ? GOLD : RED);
                p.setAlpha((int) ((1f - ph) * 110));
                c.drawCircle(cx, cy, size * (0.55f + ph * 0.75f), p);
            }

            // orbiting sparks
            p.setStyle(Paint.Style.FILL);
            for (int k = 0; k < 3; k++) {
                float a = t * 1.3f + k * 2.0944f;
                float ox = cx + (float) Math.cos(a) * size * 0.74f;
                float oy = cy + (float) Math.sin(a) * size * 0.74f;
                p.setColor(GOLD);
                p.setAlpha(60);
                c.drawCircle(ox, oy, dp(9), p);
                p.setAlpha(230);
                c.drawCircle(ox, oy, dp(4), p);
            }

            // logo (square with small rounded corners)
            float aIn = clamp(t / 0.5f);
            float s = easeOutBack(clamp(t / 0.9f));
            float half = size * s / 2f;
            dst.set(cx - half, cy - half, cx + half, cy + half);
            if (logo != null) {
                float rad = dp(34) * s;
                clip.reset();
                clip.addRoundRect(dst, rad, rad, Path.Direction.CW);
                c.save();
                c.clipPath(clip);
                p.setStyle(Paint.Style.FILL);
                p.setColor(Color.WHITE);
                p.setAlpha((int) (255 * aIn));
                p.setFilterBitmap(true);
                c.drawBitmap(logo, src, dst, p);

                float cyc = (t * 0.55f) % 1.6f;
                float bx = dst.left + (cyc - 0.3f) * size;
                p.setShader(new LinearGradient(bx, 0, bx + size * 0.28f, 0,
                        new int[]{0x00FFFFFF, 0x55FFFFFF, 0x00FFFFFF}, null, Shader.TileMode.CLAMP));
                p.setAlpha(255);
                c.drawRect(dst, p);
                p.setShader(null);
                c.restore();

                p.setStyle(Paint.Style.STROKE);
                p.setStrokeWidth(dp(2));
                p.setColor(GOLD);
                p.setAlpha((int) (200 * aIn));
                c.drawRoundRect(dst, rad, rad, p);
            }

            float ty0 = cy + size / 2f + dp(56);

            // title
            float ta = clamp((t - 0.5f) / 0.7f);
            p.setTypeface(Typeface.DEFAULT_BOLD);
            p.setTextAlign(Paint.Align.CENTER);
            p.setLetterSpacing(0.02f);
            p.setTextSize(dp(32));
            p.setStrokeJoin(Paint.Join.ROUND);
            float ty = ty0 + (1f - ta) * dp(16);
            p.setStyle(Paint.Style.STROKE);
            p.setStrokeWidth(dp(7));
            p.setColor(RED);
            p.setAlpha((int) (70 * ta));
            c.drawText("Twitter Future", cx, ty, p);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.WHITE);
            p.setAlpha((int) (255 * ta));
            c.drawText("Twitter Future", cx, ty, p);

            // subtitle
            float sa = clamp((t - 0.8f) / 0.7f);
            p.setTextAlign(Paint.Align.LEFT);
            p.setLetterSpacing(0.16f);
            float ts = dp(12);
            String a1 = "PRESENT BY ";
            String a2 = "FUTURE INCOME BOT";
            p.setTextSize(ts);
            float wA = p.measureText(a1);
            float wB = p.measureText(a2);
            float maxW = w * 0.92f;
            if (wA + wB > maxW) {
                ts = ts * maxW / (wA + wB);
                p.setTextSize(ts);
                wA = p.measureText(a1);
                wB = p.measureText(a2);
            }
            float x0 = (w - (wA + wB)) / 2f;
            float sy = ty0 + dp(34);
            p.setColor(GRAY);
            p.setAlpha((int) (255 * sa));
            c.drawText(a1, x0, sy, p);
            p.setColor(GOLD);
            p.setAlpha((int) (255 * sa));
            c.drawText(a2, x0 + wA, sy, p);

            // loading bar
            float ba = clamp((t - 1.0f) / 0.5f);
            float barW = w * 0.62f;
            float barH = dp(6);
            float bx0 = (w - barW) / 2f;
            float by = ty0 + dp(78);
            p.setLetterSpacing(0f);
            p.setStyle(Paint.Style.FILL);
            p.setColor(Color.WHITE);
            p.setAlpha((int) (40 * ba));
            bar.set(bx0, by, bx0 + barW, by + barH);
            c.drawRoundRect(bar, barH / 2f, barH / 2f, p);
            float fw = barW * eased;
            if (fw > 1f) {
                p.setShader(new LinearGradient(bx0, 0, bx0 + barW, 0, RED, GOLD, Shader.TileMode.CLAMP));
                p.setAlpha((int) (255 * ba));
                bar.set(bx0, by, bx0 + fw, by + barH);
                c.drawRoundRect(bar, barH / 2f, barH / 2f, p);
                p.setShader(null);
                p.setColor(GOLD);
                p.setAlpha((int) (120 * ba));
                c.drawCircle(bx0 + fw, by + barH / 2f, dp(7), p);
            }

            // loading text + percent
            p.setTextAlign(Paint.Align.CENTER);
            p.setLetterSpacing(0.28f);
            p.setTextSize(dp(11));
            p.setColor(GRAY);
            p.setAlpha((int) (255 * ba));
            c.drawText("LOADING MODULES", cx, by + dp(34), p);
            p.setLetterSpacing(0f);
            p.setTextSize(dp(24));
            p.setColor(GOLD);
            p.setAlpha((int) (255 * ba));
            c.drawText(((int) (eased * 100f)) + "%", cx, by + dp(66), p);

            if (!finished && (now - startTime) > DURATION + 350) {
                finished = true;
                post(new Runnable() {
                    @Override
                    public void run() {
                        goNext();
                    }
                });
                return;
            }
            postInvalidateOnAnimation();
        }
    }
  }
