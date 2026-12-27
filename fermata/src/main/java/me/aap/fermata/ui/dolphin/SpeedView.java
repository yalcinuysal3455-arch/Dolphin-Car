package me.aap.fermata.ui.dolphin;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Typeface;
import android.view.View;
import android.view.animation.LinearInterpolator;

import androidx.core.graphics.ColorUtils;

/** Speedometer made of ticks. The color changes from mint to coral. */
class SpeedView extends View {
	private static final int MAX = 180;
	private static final int TICKS = 45;
	private static final float START = 140;
	private static final float SWEEP = 260;
	private final Paint tick = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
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
		// Araçta (AA projeksiyon yüzeyi) donanım katmanı, opak koyu dolguyu beyaz/krem gösterebiliyor;
		// yazılım katmanı şeffaf zeminli bitmap'e çizer, böylece telefondaki gibi koyu görünür.
		setLayerType(LAYER_TYPE_SOFTWARE, null);
	}

	void setSpeed(int speed, boolean signal) {
		if ((this.speed == speed) && (this.signal == signal)) return;
		this.speed = speed;
		this.signal = signal;
		if (animator != null) animator.cancel();
		animator = ValueAnimator.ofFloat(shown, speed);
		animator.setDuration(800);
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

	@Override
	protected void onDraw(Canvas c) {
		float cx = getWidth() / 2f;
		float cy = getHeight() / 2f;
		float r = Math.min(cx, cy) * 0.96f;
		tick.setStyle(Paint.Style.FILL);
		// Daima TAM OPAK koyu zemin — araçta (gündüz modu / farklı pencere zemini) yarı saydam
		// dolgu beyaza dönüşebiliyordu; opak koyu renkle her zaman telefondaki gibi koyu görünür.
		tick.setColor(ColorUtils.setAlphaComponent(
				ColorUtils.blendARGB(Kit.DEEP, Kit.NAVY, 0.5f), 0xFF));
		c.drawCircle(cx, cy, r, tick);
		tick.setStrokeWidth(r * 0.035f);

		for (int i = 0; i <= TICKS; i++) {
			float f = (float) i / TICKS;
			double a = Math.toRadians(START + SWEEP * f);
			boolean on = signal && (shown > 0.5f) && (f * MAX <= shown);
			boolean big = (i % 5) == 0;
			tick.setColor(on ? color(f) : (big ? 0x66A9C4EA : 0x33A9C4EA));
			float r1 = r * (big ? 0.80f : 0.85f);
			float r2 = r * 0.93f;
			float cos = (float) Math.cos(a);
			float sin = (float) Math.sin(a);
			c.drawLine(cx + r1 * cos, cy + r1 * sin, cx + r2 * cos, cy + r2 * sin, tick);
		}

		boolean over = (limit > 0) && signal && (shown > limit * 1.05f);
		if (over) {
			tick.setStyle(Paint.Style.STROKE);
			tick.setColor(Kit.CORAL);
			c.drawCircle(cx, cy, r * 0.98f, tick);
			tick.setStyle(Paint.Style.FILL);
		}
		text.setColor(over ? Kit.CORAL : Kit.TEXT);
		text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
		text.setTextSize(r * 0.68f);
		c.drawText(signal ? String.valueOf(Math.round(shown)) : "–", cx, cy + r * 0.20f, text);
		text.setColor(Kit.DIM);
		text.setTextSize(r * 0.17f);
		c.drawText(unitText, cx, cy + r * 0.42f, text);
		if (limit <= 0) return;
		float ly = cy + r * 0.72f;
		tick.setColor(0xFFE5232B);
		c.drawCircle(cx, ly, r * 0.24f, tick);
		tick.setColor(0xFFFFFFFF);
		c.drawCircle(cx, ly, r * 0.185f, tick);
		text.setColor(0xFF101418);
		text.setTextSize(r * ((limit < 100) ? 0.22f : 0.17f));
		c.drawText(String.valueOf(limit), cx, ly + r * ((limit < 100) ? 0.08f : 0.06f), text);
	}

	private static int color(float f) {
		if (f < 0.5f) {
			return ColorUtils.blendARGB(Kit.MINT, Kit.CYAN, f * 2);
		}
		return ColorUtils.blendARGB(Kit.CYAN, Kit.CORAL, (f - 0.5f) * 2);
	}
}
