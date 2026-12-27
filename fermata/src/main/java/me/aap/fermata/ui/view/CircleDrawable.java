package me.aap.fermata.ui.view;

import android.graphics.Canvas;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;

import androidx.annotation.ColorInt;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

/**
 * A filled circle centered in the bounds. Draws an additional ring in the focused state, so that
 * the button is distinguishable when navigating with a rotary controller.
 */
class CircleDrawable extends Drawable {
	private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
	@ColorInt
	private final int fill;
	@ColorInt
	private final int ring;
	private final float ringWidth;
	private boolean focused;

	CircleDrawable(@ColorInt int fill, @ColorInt int ring, float ringWidth) {
		this.fill = fill;
		this.ring = ring;
		this.ringWidth = ringWidth;
	}

	@Override
	public void draw(@NonNull Canvas canvas) {
		Rect b = getBounds();
		float r = Math.min(b.width(), b.height()) / 2f;
		float cx = b.exactCenterX();
		float cy = b.exactCenterY();
		paint.setStyle(Paint.Style.FILL);
		paint.setColor(fill);
		canvas.drawCircle(cx, cy, r - 2 * ringWidth, paint);
		if (!focused) return;
		paint.setStyle(Paint.Style.STROKE);
		paint.setStrokeWidth(ringWidth);
		paint.setColor(ring);
		canvas.drawCircle(cx, cy, r - ringWidth / 2, paint);
	}

	@Override
	public boolean isStateful() {
		return true;
	}

	@Override
	protected boolean onStateChange(@NonNull int[] state) {
		boolean f = false;
		for (int s : state) {
			if (s == android.R.attr.state_focused) {
				f = true;
				break;
			}
		}
		if (f == focused) return false;
		focused = f;
		invalidateSelf();
		return true;
	}

	@Override
	public void setAlpha(int alpha) {
		paint.setAlpha(alpha);
	}

	@Override
	public void setColorFilter(@Nullable ColorFilter cf) {
		paint.setColorFilter(cf);
	}

	@Override
	public int getOpacity() {
		return PixelFormat.TRANSLUCENT;
	}
}
