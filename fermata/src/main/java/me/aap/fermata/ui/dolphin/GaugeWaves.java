package me.aap.fermata.ui.dolphin;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Shader;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.view.View;

import androidx.core.graphics.ColorUtils;

/**
 * Sürüş ekranının "kadran" teması için arka plan: koyu radyal degrade üzerinde, analog kadranın
 * etrafından dolaşan, çalan müziğe göre kabaran dalga halkaları. Ses seviyesi {@link #setLevel} ile
 * verilir; ses yoksa dalgalar hafifçe nefes alıp verir.
 */
class GaugeWaves extends View {
	private final Paint bg = new Paint();
	private final Paint ring = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path path = new Path();
	private final Handler handler = new Handler(Looper.getMainLooper());
	private final Runnable frame = this::onFrame;
	/** Dalgalanma (eşmerkezli loblu halkalar). */
	static final int MODE_WAVES = 0;
	/** Işık patlaması (merkezden çıkan ışınlar + yumuşak hale). */
	static final int MODE_BURST = 1;
	/** Kalp atışı (dışa doğru genişleyip sönen nabız halkaları). */
	static final int MODE_HEARTBEAT = 2;
	private int mode = MODE_WAVES;
	private int w, h;
	private float phase, level, shown;
	private boolean playing, running;
	private long lastFrame;
	private float cx, cy, baseR;

	GaugeWaves(Context ctx) {
		super(ctx);
		ring.setStyle(Paint.Style.STROKE);
		ring.setStrokeCap(Paint.Cap.ROUND);
		ring.setStrokeJoin(Paint.Join.ROUND);
	}

	void setMode(int m) {
		mode = m;
	}

	/** Kadranın merkez-Y'sini (px) ve yarıçapını (px) bildirir; cx her zaman genişliğin ortasıdır. */
	void setGauge(float centerY, float radius) {
		this.cy = centerY;
		this.baseR = radius;
		if (w > 0) buildBg();
		invalidate();
	}

	void start() {
		if (running) return;
		running = true;
		lastFrame = 0;
		handler.post(frame);
	}

	void stop() {
		running = false;
		handler.removeCallbacks(frame);
	}

	void setLevel(float l) {
		level = (l < 0) ? 0 : Math.min(1, l);
	}

	void setPlaying(boolean p) {
		playing = p;
	}

	@Override
	protected void onDetachedFromWindow() {
		super.onDetachedFromWindow();
		stop();
	}

	@Override
	protected void onSizeChanged(int nw, int nh, int ow, int oh) {
		w = nw;
		h = nh;
		cx = w / 2f;
		if (cy <= 0) cy = h * 0.44f;
		if (baseR <= 0) baseR = Math.min(w, h) * 0.30f;
		buildBg();
	}

	private void buildBg() {
		if ((w <= 0) || (h <= 0)) return;
		bg.setShader(new RadialGradient(cx, cy, Math.max(w, h) * 0.75f,
				new int[]{ColorUtils.blendARGB(Kit.NAVY, Kit.CYAN, 0.07f), Kit.NAVY, Kit.DEEP},
				new float[]{0f, 0.45f, 1f}, Shader.TileMode.CLAMP));
	}

	private void onFrame() {
		if (!running) return;
		long now = SystemClock.uptimeMillis();
		float dt = (lastFrame == 0) ? 0.016f : Math.min(0.05f, (now - lastFrame) / 1000f);
		lastFrame = now;
		float idle = playing ? 0.14f + 0.08f * (float) Math.sin(phase * 0.7) : 0.04f;
		float target = Math.max(level, idle);
		shown += (target - shown) * Math.min(1f, dt * 6f);
		phase += dt * (0.5f + 1.4f * shown);
		invalidate();
		handler.postDelayed(frame, 33);
	}

	@Override
	protected void onDraw(Canvas c) {
		if ((w <= 0) || (h <= 0) || (baseR <= 0)) return;
		c.drawRect(0, 0, w, h, bg);
		switch (mode) {
			case MODE_BURST -> drawBurst(c);
			case MODE_HEARTBEAT -> drawHeartbeat(c);
			default -> drawWaves(c);
		}
	}

	/** Işık patlaması: merkezden çıkan, sese göre uzayıp parlayan ışınlar + yumuşak hale. */
	private void drawBurst(Canvas c) {
		float glowR = baseR * (1.15f + 0.5f * shown);
		ring.setStyle(Paint.Style.FILL);
		ring.setColor(Kit.alpha(Kit.CYAN, Math.round(0x26 * (0.4f + shown))));
		c.drawCircle(cx, cy, glowR, ring);
		ring.setStyle(Paint.Style.STROKE);
		int rays = 28;
		for (int i = 0; i < rays; i++) {
			double a = Math.toRadians(i * 360.0 / rays + phase * 18);
			float osc = 0.5f + 0.5f * (float) Math.sin(phase * 2.2 + i * 0.7);
			float len = baseR * (0.10f + (0.22f + 0.7f * shown) * osc);
			float r1 = baseR * 1.06f;
			float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
			int col = ColorUtils.blendARGB(Kit.CYAN, Kit.MINT, osc);
			ring.setColor(Kit.alpha(col, Math.min(0xFF, Math.round(0x30 + 0xB0 * Math.min(1f, shown + 0.2f) * osc))));
			ring.setStrokeWidth(Math.max(2f, baseR * 0.02f * (1f + shown)));
			c.drawLine(cx + r1 * cos, cy + r1 * sin, cx + (r1 + len) * cos, cy + (r1 + len) * sin, ring);
		}
	}

	/** Kalp atışı: dışa doğru genişleyip sönen nabız halkaları (sese göre daha güçlü). */
	private void drawHeartbeat(Canvas c) {
		for (int i = 0; i < 4; i++) {
			float ph = (phase * 0.45f + i * 0.25f) % 1f;
			float rr = baseR * (1.0f + 1.7f * ph);
			int col = ColorUtils.blendARGB(Kit.CYAN, Kit.MINT, i / 4f);
			int al = Math.round(0xC0 * (1f - ph) * (0.3f + 1.0f * Math.min(1f, shown + 0.1f)));
			ring.setColor(Kit.alpha(col, Math.min(0xFF, Math.max(0, al))));
			ring.setStrokeWidth(Math.max(2f, baseR * 0.03f * (1f - ph) * (1f + shown)));
			c.drawCircle(cx, cy, rr, ring);
		}
	}

	/** Dalgalanma: analog kadranın etrafından dolaşan loblu dalga halkaları. */
	private void drawWaves(Canvas c) {
		int rings = 3;
		for (int r = 0; r < rings; r++) {
			float rr = baseR * (1.10f + 0.16f * r);
			float amp = baseR * (0.05f + 0.03f * r) * (0.5f + 1.3f * shown);
			int lobes = 5 + r;
			double spin = phase * (0.5 + 0.25 * r) * ((r % 2 == 0) ? 1 : -1);
			path.reset();
			for (int d = 0; d <= 360; d += 6) {
				double a = Math.toRadians(d);
				float rad = rr + amp * (float) Math.sin(lobes * a + spin);
				float x = cx + rad * (float) Math.cos(a);
				float y = cy + rad * (float) Math.sin(a);
				if (d == 0) path.moveTo(x, y);
				else path.lineTo(x, y);
			}
			path.close();
			int col = ColorUtils.blendARGB(Kit.CYAN, Kit.MINT, r / (float) rings);
			int al = Math.round((0x30 + 0xA0 * Math.min(1f, 0.25f + shown)) * (1f - 0.22f * r));
			ring.setColor(Kit.alpha(col, Math.min(0xFF, Math.max(0, al))));
			ring.setStrokeWidth(Math.max(2f, baseR * 0.018f * (1f + 0.6f * shown)));
			c.drawPath(path, ring);
		}
	}
}
