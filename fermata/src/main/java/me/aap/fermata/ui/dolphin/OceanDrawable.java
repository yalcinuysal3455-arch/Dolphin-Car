package me.aap.fermata.ui.dolphin;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * The night ocean: a dark gradient, a soft light and three layers of waves at the bottom.
 * The waves move continuously and swell with the music (see {@link #setLevel}).
 */
class OceanDrawable extends Drawable {
	private final int[] waves = {wave(0.25f, 0x30), wave(0.28f, 0x40), wave(0.12f, 0x80)};
	private final Paint sky = new Paint();
	private final Paint light = new Paint();
	private final Paint wave = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path[] paths = {new Path(), new Path(), new Path()};
	private final Path[] crest = {new Path(), new Path()};

	{
		line.setStyle(Paint.Style.STROKE);
		line.setStrokeCap(Paint.Cap.ROUND);
		line.setStrokeJoin(Paint.Join.ROUND);
	}
	private final Handler handler = new Handler(Looper.getMainLooper());
	private final Runnable frame = this::onFrame;
	private int w, h;
	private float phase;
	private float level;   // ham ses seviyesi 0..1 (anlık)
	private float shown;   // yumuşatılmış seviye
	private boolean playing;
	private boolean running;
	private long lastFrame;

	private static int wave(float accent, int alpha) {
		return Kit.alpha(androidx.core.graphics.ColorUtils.blendARGB(Kit.NAVY, Kit.CYAN, accent), alpha);
	}

	/** Animasyonu başlatır (ekran göründüğünde). */
	void start() {
		if (running) return;
		running = true;
		lastFrame = 0;
		handler.post(frame);
	}

	/** Animasyonu durdurur (ekran gizlendiğinde). */
	void stop() {
		running = false;
		handler.removeCallbacks(frame);
	}

	/** Anlık ses seviyesi 0..1; dalgalar buna göre kabarır. */
	void setLevel(float l) {
		level = (l < 0) ? 0 : Math.min(1, l);
	}

	void setPlaying(boolean p) {
		playing = p;
	}

	private void onFrame() {
		if (!running) return;
		long now = SystemClock.uptimeMillis();
		float dt = (lastFrame == 0) ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1000f);
		lastFrame = now;
		// Gerçek ses seviyesi yoksa, çalarken hafif bir nefes alıp verme hareketi
		float idle = playing ? 0.15f + 0.10f * (float) Math.sin(phase * 0.7) : 0f;
		float target = Math.max(level, idle);
		shown += (target - shown) * Math.min(1f, dt * 6f);
		phase += dt * (0.6f + 1.6f * shown);
		buildWaves();
		invalidateSelf();
		handler.postDelayed(frame, 33);
	}

	@Override
	protected void onBoundsChange(@NonNull Rect b) {
		w = b.width();
		h = b.height();
		if ((w <= 0) || (h <= 0)) return;
		sky.setShader(new LinearGradient(0, 0, 0, h, new int[]{Kit.DEEP, Kit.NAVY, Kit.DEEP},
				null, Shader.TileMode.CLAMP));
		light.setShader(new RadialGradient(w * 0.62f, h * 0.38f, Math.max(w, h) * 0.5f,
				Kit.alpha(Kit.CYAN, 0x30), 0, Shader.TileMode.CLAMP));
		buildWaves();
	}

	private void buildWaves() {
		if ((w <= 0) || (h <= 0)) return;
		float swell = 0.6f + 1.4f * shown;
		for (int i = 0; i < paths.length; i++) {
			Path p = paths[i];
			float base = h * (0.60f + 0.11f * i);
			float amp = h * (0.050f - 0.010f * i) * swell;
			double len = w * (0.62 - 0.12 * i);
			double off = phase * (1.0 + 0.3 * i) + i * 1.9;
			Path cr = (i < crest.length) ? crest[i] : null;
			if (cr != null) cr.reset();
			p.reset();
			p.moveTo(0, h);
			boolean first = true;
			for (int x = 0; x <= w + 8; x += 8) {
				float y = base + amp * (float) (Math.sin(2 * Math.PI * x / len + off) +
						0.35 * Math.sin(4 * Math.PI * x / len + off * 1.3));
				p.lineTo(x, y);
				if (cr != null) {
					if (first) { cr.moveTo(x, y); first = false; }
					else cr.lineTo(x, y);
				}
			}
			p.lineTo(w, h);
			p.close();
		}
	}

	@Override
	public void draw(@NonNull Canvas c) {
		c.drawRect(getBounds(), sky);
		c.drawRect(getBounds(), light);
		for (int i = 0; i < paths.length; i++) {
			wave.setColor(waves[i]);
			c.drawPath(paths[i], wave);
		}
		// Çalan müziğe göre parlaklaşan hareketli ışık çizgileri
		float glow = 0.18f + 0.82f * shown;
		line.setStrokeWidth(Math.max(1.5f, h * 0.007f * (0.7f + 0.6f * shown)));
		for (int i = 0; i < crest.length; i++) {
			int a = Math.min(0xFF, Math.round((0x28 + 0xC8 * glow) * (i == 0 ? 1f : 0.7f)));
			line.setColor(Kit.alpha(androidx.core.graphics.ColorUtils.blendARGB(
					Kit.CYAN, 0xFFFFFFFF, 0.25f * shown), a));
			c.drawPath(crest[i], line);
		}
	}

	@Override
	public void setAlpha(int alpha) {
	}

	@Override
	public void setColorFilter(@Nullable ColorFilter cf) {
	}

	@Override
	public int getOpacity() {
		return PixelFormat.OPAQUE;
	}
}
