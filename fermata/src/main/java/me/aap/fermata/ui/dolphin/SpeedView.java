package me.aap.fermata.ui.dolphin;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.SweepGradient;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.core.graphics.ColorUtils;

/**
 * Gerçekçi analog hız kadranı: krom çerçeve, tik işaretleri + sayılar (0–240), hıza göre hareket eden
 * ibre, kırmızı bölge (redline) ve merkez göbek. Araçta koyu görünmesi için yazılım katmanına çizer.
 */
class SpeedView extends View {
	private static final int MAX = 240;          // km/h üst sınır
	private static final int MAJOR = 40;         // büyük tik/sayı aralığı
	private static final int MINOR = 10;         // küçük tik aralığı
	private static final int REDLINE = 200;      // kırmızı bölge başlangıcı
	private static final float START = 140;       // 0 km/h açısı (derece)
	private static final float SWEEP = 260;       // toplam yay
	private final Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path needle = new Path();
	private final String unitText;
	private ValueAnimator animator;
	private float shown;
	private int speed;
	private boolean signal;
	private int limit;

	SpeedView(Context ctx, String unitText) {
		super(ctx);
		this.unitText = unitText;
		tick.setStrokeCap(Paint.Cap.ROUND);
		text.setTextAlign(Paint.Align.CENTER);
		// Araçta (AA projeksiyon yüzeyi) donanım katmanı opak koyu dolguyu açık gösterebiliyor;
		// yazılım katmanı şeffaf zeminli bitmap'e çizer, böylece telefondaki gibi koyu görünür.
		setLayerType(LAYER_TYPE_SOFTWARE, null);
	}

	void setSpeed(int speed, boolean signal) {
		if ((this.speed == speed) && (this.signal == signal)) return;
		this.speed = speed;
		this.signal = signal;
		if (animator != null) animator.cancel();
		animator = ValueAnimator.ofFloat(shown, Math.min(speed, MAX));
		animator.setDuration(600);
		animator.setInterpolator(new LinearInterpolator());
		animator.addUpdateListener(a -> {
			shown = (float) a.getAnimatedValue();
			invalidate();
		});
		animator.start();
	}

	/** Speed limit, 0 - unknown. */
	void setLimit(int limit) {
		if (this.limit == limit) return;
		this.limit = limit;
		invalidate();
	}

	@Override
	protected void onDetachedFromWindow() {
		super.onDetachedFromWindow();
		if (animator != null) animator.cancel();
	}

	private static float angle(float v) {
		return START + SWEEP * (v / MAX);
	}

	@Override
	protected void onDraw(Canvas c) {
		float cx = getWidth() / 2f;
		float cy = getHeight() / 2f;
		float r = Math.min(cx, cy) * 0.98f;

		// 1) Krom çerçeve: sweep gradient ile fırçalanmış metal hissi.
		float bezelW = r * 0.085f;
		float bezelR = r - bezelW / 2f;
		tick.setShader(new SweepGradient(cx, cy, new int[]{
				0xFF2B2B2E, 0xFF8E9096, 0xFF3A3A3E, 0xFFB9BCC2, 0xFF3A3A3E, 0xFF8E9096, 0xFF2B2B2E}, null));
		tick.setStyle(Paint.Style.STROKE);
		tick.setStrokeWidth(bezelW);
		c.drawCircle(cx, cy, bezelR, tick);
		tick.setShader(null);

		// 2) Koyu kadran yüzü (daima tam opak).
		float face = r - bezelW;
		tick.setStyle(Paint.Style.FILL);
		tick.setColor(ColorUtils.setAlphaComponent(ColorUtils.blendARGB(Kit.DEEP, 0xFF05070C, 0.5f), 0xFF));
		c.drawCircle(cx, cy, face, tick);

		// 3) Kırmızı bölge yayı (redline: REDLINE..MAX) dış kenarda.
		tick.setStyle(Paint.Style.STROKE);
		tick.setStrokeCap(Paint.Cap.BUTT);
		tick.setStrokeWidth(r * 0.035f);
		tick.setColor(0xFFE0313B);
		float redStart = angle(REDLINE);
		float redSweep = SWEEP * (float) (MAX - REDLINE) / MAX;
		float arcR = face * 0.92f;
		c.drawArc(cx - arcR, cy - arcR, cx + arcR, cy + arcR, redStart, redSweep, false, tick);

		// 4) Tik işaretleri + sayılar.
		tick.setStrokeCap(Paint.Cap.ROUND);
		text.setColor(0xFFF2F6FF);
		text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
		text.setTextSize(face * 0.14f);
		for (int v = 0; v <= MAX; v += MINOR) {
			boolean major = (v % MAJOR) == 0;
			double a = Math.toRadians(angle(v));
			float cos = (float) Math.cos(a);
			float sin = (float) Math.sin(a);
			boolean red = v >= REDLINE;
			tick.setColor(red ? 0xFFE0313B : (major ? 0xFFDCE4F0 : 0x66A9C4EA));
			tick.setStrokeWidth(face * (major ? 0.028f : 0.016f));
			float r1 = face * (major ? 0.78f : 0.84f);
			float r2 = face * 0.90f;
			c.drawLine(cx + r1 * cos, cy + r1 * sin, cx + r2 * cos, cy + r2 * sin, tick);
			if (major) {
				float tr = face * 0.63f;
				c.drawText(String.valueOf(v), cx + tr * cos, cy + tr * sin + text.getTextSize() * 0.35f, text);
			}
		}

		// 5) Merkez: KM/H + küçük dijital hız (göbeğin altında).
		text.setColor(0xFFE0313B);
		text.setTextSize(face * 0.16f);
		c.drawText(unitText, cx, cy - face * 0.30f, text);
		text.setColor(signal ? 0xFFF2F6FF : Kit.DIM);
		text.setTextSize(face * 0.30f);
		c.drawText(signal ? String.valueOf(Math.round(shown)) : "–", cx, cy + face * 0.52f, text);

		// 6) İbre (ucu açık, arkası kırmızı karşı-ağırlık) — hıza göre döner.
		double na = Math.toRadians(angle(signal ? shown : 0));
		float cos = (float) Math.cos(na), sin = (float) Math.sin(na);
		float px = -sin, py = cos;               // dik yön
		float tipR = face * 0.80f, baseW = face * 0.045f, tailR = face * 0.16f;
		needle.reset();
		needle.moveTo(cx + tipR * cos, cy + tipR * sin);                 // uç
		needle.lineTo(cx + px * baseW, cy + py * baseW);                 // taban sol
		needle.lineTo(cx - px * baseW, cy - py * baseW);                 // taban sağ
		needle.close();
		fill.setStyle(Paint.Style.FILL);
		fill.setColor(0xFFF4F7FF);                // açık/beyaz ibre
		c.drawPath(needle, fill);
		// kırmızı karşı-ağırlık (kuyruk)
		needle.reset();
		needle.moveTo(cx - tailR * cos, cy - tailR * sin);
		needle.lineTo(cx + px * baseW, cy + py * baseW);
		needle.lineTo(cx - px * baseW, cy - py * baseW);
		needle.close();
		fill.setColor(0xFFE0313B);
		c.drawPath(needle, fill);

		// 7) Göbek: koyu merkez + krom halka.
		fill.setColor(0xFF15181E);
		c.drawCircle(cx, cy, face * 0.10f, fill);
		tick.setStyle(Paint.Style.STROKE);
		tick.setStrokeWidth(face * 0.02f);
		tick.setColor(0xFF9AA0A8);
		c.drawCircle(cx, cy, face * 0.10f, tick);

		// 8) Hız limiti rozeti (nav) — varsa alt-ortada.
		if (limit > 0) {
			float ly = cy + face * 0.70f;
			boolean over = signal && (shown > limit * 1.05f);
			fill.setColor(0xFFE5232B);
			c.drawCircle(cx, ly, face * 0.20f, fill);
			fill.setColor(0xFFFFFFFF);
			c.drawCircle(cx, ly, face * 0.155f, fill);
			text.setColor(over ? 0xFFE5232B : 0xFF101418);
			text.setTextSize(face * ((limit < 100) ? 0.18f : 0.14f));
			c.drawText(String.valueOf(limit), cx, ly + face * 0.06f, text);
		}
	}
}
