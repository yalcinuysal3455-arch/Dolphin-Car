package me.aap.fermata.ui.dolphin;

import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RadialGradient;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Shader;

import androidx.annotation.NonNull;
import androidx.core.graphics.ColorUtils;

/**
 * Minimalist, katmanlı manzara ana ekran arka planı (özgün vektör çizim, telifsiz, ölçeklenir).
 * Stiller: 0 = serin dağlar, 1 = sıcak gün batımı + göl, 2 = şehir silueti, 3 = araba/yol.
 * Dağlar/Şehir/Araba renkleri seçili Dolphin temasından türetilir; gün batımı sıcak sabit palettir.
 * {@link OceanDrawable}'ı genişletir ki ana ekran aynı alana yerleştirebilsin; statiktir (animasyon yok).
 */
class ScenicDrawable extends OceanDrawable {
	static final int STYLE_MOUNTAINS = 0;
	static final int STYLE_SUNSET = 1;
	static final int STYLE_CITY = 2;
	static final int STYLE_CAR = 3;
	private final int style;
	private final Paint sky = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint p = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint sunPaint = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path back = new Path();
	private final Path mid = new Path();
	private final Path front = new Path();
	private final Path peak = new Path();
	private final Path trees = new Path();
	private final Path win = new Path();
	private final Path road = new Path();
	private final Path car = new Path();
	private final Path cabin = new Path();
	private int w, h;
	private static final float[] BACK = {0.50f, 0.40f, 0.46f, 0.35f, 0.43f, 0.37f, 0.49f, 0.41f, 0.52f};
	private static final float[] MID = {0.64f, 0.54f, 0.60f, 0.47f, 0.57f, 0.50f, 0.62f, 0.52f, 0.66f};
	private static final float[] FRONT = {0.80f, 0.73f, 0.81f, 0.75f, 0.84f, 0.77f, 0.80f, 0.74f, 0.82f};
	// Gün batımı stili için ısı tonlu tepe çizgileri (göl ile uyumlu, daha yüksek merkez zirve).
	private static final float[] W_BACK = {0.56f, 0.47f, 0.52f, 0.40f, 0.30f, 0.41f, 0.53f, 0.47f, 0.57f};
	private static final float[] W_MID = {0.66f, 0.58f, 0.62f, 0.54f, 0.48f, 0.55f, 0.63f, 0.57f, 0.67f};
	// Şehir: bina üst y oranları (arka = daha alçak/kısa, ön = daha yüksek).
	private static final float[] CITY_BACK = {0.44f, 0.37f, 0.47f, 0.33f, 0.41f, 0.36f, 0.45f, 0.39f, 0.48f, 0.35f, 0.43f, 0.38f};
	private static final float[] CITY_FRONT = {0.54f, 0.45f, 0.58f, 0.40f, 0.50f, 0.47f, 0.56f, 0.42f, 0.52f, 0.48f, 0.60f, 0.44f, 0.55f};

	ScenicDrawable(int style) {
		this.style = style;
	}

	@Override
	void start() {
		invalidateSelf();
	}

	@Override
	void stop() {
	}

	@Override
	protected void onBoundsChange(@NonNull Rect b) {
		w = b.width();
		h = b.height();
		if ((w <= 0) || (h <= 0)) return;
		switch (style) {
			case STYLE_SUNSET -> buildSunset();
			case STYLE_CITY -> buildCity();
			case STYLE_CAR -> buildCar();
			default -> buildMountains();
		}
	}

	// ---- Serin dağlar (temaya uyumlu) ----
	private void buildMountains() {
		int top = ColorUtils.blendARGB(Kit.DEEP, Kit.CYAN, 0.16f);
		int horizon = ColorUtils.blendARGB(Kit.NAVY, Kit.CYAN, 0.34f);
		sky.setShader(new LinearGradient(0, 0, 0, h * 0.72f, new int[]{top, Kit.NAVY, horizon},
				new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
		int sun = ColorUtils.blendARGB(Kit.CYAN, 0xFFFFFFFF, 0.55f);
		sunPaint.setShader(new RadialGradient(w * 0.5f, h * 0.60f, Math.max(w, h) * 0.16f,
				new int[]{sun, Kit.alpha(sun, 0x00)}, new float[]{0.55f, 1f}, Shader.TileMode.CLAMP));
		ridge(back, BACK, 1f);
		ridge(mid, MID, 1f);
		ridge(front, FRONT, 1f);
		buildTrees(0.82f);
	}

	// ---- Sıcak gün batımı + göl ----
	private void buildSunset() {
		// Üst kısım artık daha koyu (duman moru → sıcak) ki tepedeki başlık/saat/"Dolphin'e sor" yazıları
		// parlaklıkta kaybolmasın; sıcak gün batımı tonu alt yarıda korunur.
		sky.setShader(new LinearGradient(0, 0, 0, h * 0.60f,
				new int[]{0xFF7A5A70, 0xFFD98E78, 0xFFEFB08C}, new float[]{0f, 0.52f, 1f}, Shader.TileMode.CLAMP));
		// Güneş parıltısı daha alçak ve daha soluk (başlık alanının altında).
		int sun = 0xFFFFE8CE;
		sunPaint.setShader(new RadialGradient(w * 0.5f, h * 0.42f, Math.max(w, h) * 0.11f,
				new int[]{Kit.alpha(sun, 0xCC), 0x00FFE8CE}, new float[]{0.4f, 1f}, Shader.TileMode.CLAMP));
		ridge(back, W_BACK, 1f);
		ridge(mid, W_MID, 1f);
		// Merkez kar zirvesi — daha alçak apeks (0.24h) ve daha az beyaz ki üstte parlak leke olmasın.
		peak.reset();
		peak.moveTo(w * 0.5f, h * 0.24f);
		peak.lineTo(w * 0.70f, h * 0.56f);
		peak.lineTo(w * 0.30f, h * 0.56f);
		peak.close();
		buildTrees(0.74f);
	}

	// ---- Şehir silueti (temaya uyumlu) ----
	private void buildCity() {
		int top = ColorUtils.blendARGB(Kit.DEEP, 0xFF000000, 0.18f);
		int horizon = ColorUtils.blendARGB(Kit.NAVY, Kit.CYAN, 0.42f);
		sky.setShader(new LinearGradient(0, 0, 0, h * 0.70f, new int[]{top, Kit.NAVY, horizon},
				new float[]{0f, 0.5f, 1f}, Shader.TileMode.CLAMP));
		int moon = ColorUtils.blendARGB(Kit.CYAN, 0xFFFFFFFF, 0.60f);
		sunPaint.setShader(new RadialGradient(w * 0.76f, h * 0.22f, Math.max(w, h) * 0.09f,
				new int[]{moon, Kit.alpha(moon, 0x00)}, new float[]{0.45f, 1f}, Shader.TileMode.CLAMP));
		// Arka bina sırası (kısa, geniş).
		back.reset();
		buildBuildings(back, null, CITY_BACK, h * 0.62f, 0f);
		// Ön bina sırası (yüksek) + pencereler.
		front.reset();
		win.reset();
		buildBuildings(front, win, CITY_FRONT, h * 0.70f, 1f);
	}

	/** Dikdörtgen bina sırası; winOut != null ise ön binalara ışıklı pencere kareleri ekler. */
	private void buildBuildings(Path out, Path winOut, float[] tops, float base, float winDensity) {
		int n = tops.length;
		float gap = w * 0.006f;
		float bw = (w - gap * (n + 1)) / n;
		for (int i = 0; i < n; i++) {
			float left = gap + i * (bw + gap);
			float right = left + bw;
			float topY = h * tops[i];
			out.addRect(left, topY, right, base, Path.Direction.CW);
			if (winOut == null || winDensity <= 0f) continue;
			// Işıklı pencere ızgarası.
			float ww = bw * 0.16f, wh = h * 0.012f;
			float stepX = bw * 0.30f, stepY = h * 0.034f;
			float startX = left + bw * 0.14f;
			for (float y = topY + h * 0.03f; y < base - wh; y += stepY) {
				for (float x = startX; x + ww < right - bw * 0.05f; x += stepX) {
					// Seyrek, düzensiz yanan pencereler.
					if (((int) (x + y)) % 7 < 4) winOut.addRect(x, y, x + ww, y + wh, Path.Direction.CW);
				}
			}
		}
	}

	// ---- Araba / yol (temaya uyumlu, gece sürüş) ----
	private void buildCar() {
		int top = ColorUtils.blendARGB(Kit.DEEP, 0xFF000000, 0.22f);
		int horizon = ColorUtils.blendARGB(Kit.NAVY, Kit.CYAN, 0.30f);
		sky.setShader(new LinearGradient(0, 0, 0, h * 0.56f, new int[]{top, Kit.NAVY, horizon},
				new float[]{0f, 0.55f, 1f}, Shader.TileMode.CLAMP));
		int glow = ColorUtils.blendARGB(Kit.CYAN, 0xFFFFFFFF, 0.45f);
		sunPaint.setShader(new RadialGradient(w * 0.5f, h * 0.50f, Math.max(w, h) * 0.13f,
				new int[]{Kit.alpha(glow, 0xAA), Kit.alpha(glow, 0x00)}, new float[]{0.3f, 1f}, Shader.TileMode.CLAMP));
		// Ufuktan alta açılan yol.
		float hy = h * 0.52f;
		road.reset();
		road.moveTo(w * 0.47f, hy);
		road.lineTo(w * 0.53f, hy);
		road.lineTo(w * 0.92f, h);
		road.lineTo(w * 0.08f, h);
		road.close();
		// Ufuk çizgisinde alçak uzak siluet (tepe/şehir).
		ridge(back, new float[]{0.50f, 0.47f, 0.51f, 0.46f, 0.49f, 0.45f, 0.50f, 0.47f, 0.51f}, 1f);
		// Araba arkadan silueti (yolun üzerinde, merkezde).
		float cx = w * 0.5f, cw = w * 0.095f;
		float bodyTop = h * 0.60f, bodyBot = h * 0.69f;
		car.reset();
		car.addRoundRect(new RectF(cx - cw, bodyTop, cx + cw, bodyBot),
				w * 0.012f, w * 0.012f, Path.Direction.CW);
		// Kabin (daha dar, gövdenin üstünde).
		cabin.reset();
		float ch = h * 0.045f;
		cabin.moveTo(cx - cw * 0.72f, bodyTop);
		cabin.lineTo(cx - cw * 0.52f, bodyTop - ch);
		cabin.lineTo(cx + cw * 0.52f, bodyTop - ch);
		cabin.lineTo(cx + cw * 0.72f, bodyTop);
		cabin.close();
	}

	private void ridge(Path path, float[] pts, float scale) {
		path.reset();
		path.moveTo(0, h * pts[0] * scale);
		int n = pts.length - 1;
		for (int i = 1; i <= n; i++) path.lineTo(w * i / (float) n, h * pts[i] * scale);
		path.lineTo(w, h);
		path.lineTo(0, h);
		path.close();
	}

	private void buildTrees(float baseFrac) {
		trees.reset();
		float baseY = h * baseFrac;
		float fh = h * 0.06f;
		float fw = w * 0.012f;
		int count = Math.max(10, w / Math.max(1, (int) (fw * 3.4f)));
		for (int i = 0; i < count; i++) {
			float cx = (i + 0.5f) * w / count;
			float jitter = ((i % 3) - 1) * fh * 0.18f;
			float tipY = baseY - fh - jitter;
			trees.moveTo(cx - fw, baseY);
			trees.lineTo(cx, tipY);
			trees.lineTo(cx + fw, baseY);
			trees.close();
		}
	}

	@Override
	public void draw(@NonNull Canvas c) {
		if ((w <= 0) || (h <= 0)) return;
		switch (style) {
			case STYLE_SUNSET -> drawSunset(c);
			case STYLE_CITY -> drawCity(c);
			case STYLE_CAR -> drawCar(c);
			default -> drawMountains(c);
		}
	}

	private void drawMountains(Canvas c) {
		c.drawRect(getBounds(), sky);
		c.drawCircle(w * 0.5f, h * 0.60f, Math.max(w, h) * 0.16f, sunPaint);
		p.setShader(null);
		p.setColor(ColorUtils.blendARGB(Kit.NAVY, Kit.CYAN, 0.24f));
		c.drawPath(back, p);
		p.setColor(ColorUtils.blendARGB(Kit.NAVY, Kit.DEEP, 0.45f));
		c.drawPath(mid, p);
		p.setColor(Kit.DEEP);
		c.drawPath(front, p);
		p.setColor(Kit.alpha(ColorUtils.blendARGB(Kit.NAVY, 0xFFFFFFFF, 0.25f), 0x22));
		c.drawRect(0, h * 0.70f, w, h * 0.80f, p);
		p.setColor(ColorUtils.blendARGB(Kit.DEEP, 0xFF000000, 0.35f));
		c.drawPath(trees, p);
		scrim(c, 0.60f);
	}

	private void drawSunset(Canvas c) {
		c.drawRect(getBounds(), sky);
		c.drawCircle(w * 0.5f, h * 0.42f, Math.max(w, h) * 0.11f, sunPaint);
		p.setShader(null);
		// Arka tepeler (sıcak), merkez kar zirvesi, orta tepeler (koyu).
		p.setColor(0xFFCE8C73);
		c.drawPath(back, p);
		p.setColor(0xFFE4CFC2);
		c.drawPath(peak, p);
		p.setColor(0xFF6E5A6A);
		c.drawPath(mid, p);
		// Göl (ufuktan alta degrade) + ince sis.
		p.setShader(new LinearGradient(0, h * 0.66f, 0, h,
				new int[]{0xFFC9D6DE, 0xFF8FA6B6}, null, Shader.TileMode.CLAMP));
		c.drawRect(0, h * 0.72f, w, h, p);
		p.setShader(null);
		p.setColor(0x33FFFFFF);
		c.drawRect(0, h * 0.70f, w, h * 0.76f, p);
		// Ön ağaç siluetleri (koyu).
		p.setColor(0xFF2B2436);
		c.drawPath(trees, p);
		topScrim(c, 0.30f, 0x8C);
		scrim(c, 0.74f);
	}

	private void drawCity(Canvas c) {
		c.drawRect(getBounds(), sky);
		c.drawCircle(w * 0.76f, h * 0.22f, Math.max(w, h) * 0.09f, sunPaint);
		p.setShader(null);
		// Arka binalar (daha açık), ön binalar (koyu) + ışıklı pencereler.
		p.setColor(ColorUtils.blendARGB(Kit.NAVY, Kit.CYAN, 0.18f));
		c.drawPath(back, p);
		p.setColor(ColorUtils.blendARGB(Kit.DEEP, 0xFF000000, 0.15f));
		c.drawPath(front, p);
		p.setColor(Kit.alpha(ColorUtils.blendARGB(Kit.CYAN, 0xFFFFF4C8, 0.55f), 0xCC));
		c.drawPath(win, p);
		// Zemin + hafif ışık yansıması.
		p.setColor(ColorUtils.blendARGB(Kit.DEEP, 0xFF000000, 0.30f));
		c.drawRect(0, h * 0.70f, w, h, p);
		p.setShader(new LinearGradient(0, h * 0.70f, 0, h * 0.80f,
				new int[]{Kit.alpha(Kit.CYAN, 0x30), Kit.alpha(Kit.CYAN, 0x00)}, null, Shader.TileMode.CLAMP));
		c.drawRect(0, h * 0.70f, w, h * 0.80f, p);
		p.setShader(null);
		topScrim(c, 0.26f, 0x80);
		scrim(c, 0.72f);
	}

	private void drawCar(Canvas c) {
		c.drawRect(getBounds(), sky);
		c.drawCircle(w * 0.5f, h * 0.50f, Math.max(w, h) * 0.13f, sunPaint);
		p.setShader(null);
		// Uzak siluet.
		p.setColor(ColorUtils.blendARGB(Kit.NAVY, Kit.DEEP, 0.55f));
		c.drawPath(back, p);
		// Yol (asfalt).
		p.setColor(ColorUtils.blendARGB(Kit.DEEP, 0xFF000000, 0.40f));
		c.drawPath(road, p);
		// Orta şerit çizgileri (ufka doğru küçülen kısa çizgiler).
		p.setColor(Kit.alpha(ColorUtils.blendARGB(Kit.CYAN, 0xFFFFF4C8, 0.5f), 0xDD));
		float hy = h * 0.52f;
		for (int i = 0; i < 5; i++) {
			float t0 = i / 5f, t1 = t0 + 0.07f;
			float y0 = hy + (h - hy) * t0, y1 = hy + (h - hy) * t1;
			float wTop = 0.004f + 0.012f * t0, wBot = 0.004f + 0.012f * t1;
			Path dash = new Path();
			dash.moveTo(w * (0.5f - wTop), y0);
			dash.lineTo(w * (0.5f + wTop), y0);
			dash.lineTo(w * (0.5f + wBot), y1);
			dash.lineTo(w * (0.5f - wBot), y1);
			dash.close();
			c.drawPath(dash, p);
		}
		// Araba gövdesi + kabin (koyu siluet) + arka farlar.
		float cx = w * 0.5f, cw = w * 0.095f;
		float bodyTop = h * 0.60f;
		p.setColor(ColorUtils.blendARGB(Kit.DEEP, 0xFF000000, 0.25f));
		c.drawPath(cabin, p);
		c.drawPath(car, p);
		// Arka cam (hafif).
		p.setColor(Kit.alpha(ColorUtils.blendARGB(Kit.NAVY, Kit.CYAN, 0.3f), 0x66));
		c.drawRect(cx - cw * 0.5f, bodyTop - h * 0.035f, cx + cw * 0.5f, bodyTop - h * 0.006f, p);
		// İki arka far (kırmızı).
		p.setColor(0xFFE7574B);
		float ly = bodyTop + h * 0.025f, lh = h * 0.014f, lw = cw * 0.28f;
		c.drawRect(cx - cw * 0.82f, ly, cx - cw * 0.82f + lw, ly + lh, p);
		c.drawRect(cx + cw * 0.82f - lw, ly, cx + cw * 0.82f, ly + lh, p);
		topScrim(c, 0.26f, 0x80);
		scrim(c, 0.70f);
	}

	/** Kartların okunması için alt kısmı hafifçe koyulaştır. */
	private void scrim(Canvas c, float from) {
		p.setShader(new LinearGradient(0, h * from, 0, h,
				new int[]{Kit.alpha(Kit.DEEP, 0x00), Kit.alpha(Kit.DEEP, 0x6E)}, null, Shader.TileMode.CLAMP));
		c.drawRect(0, h * from, w, h, p);
		p.setShader(null);
	}

	/** Üstteki başlık/saat yazılarının okunması için üst kısmı koyulaştır (parlak gökyüzünde şart). */
	private void topScrim(Canvas c, float to, int alpha) {
		p.setShader(new LinearGradient(0, 0, 0, h * to,
				new int[]{(alpha << 24), 0x00000000}, null, Shader.TileMode.CLAMP));
		c.drawRect(0, 0, w, h * to, p);
		p.setShader(null);
	}
}
