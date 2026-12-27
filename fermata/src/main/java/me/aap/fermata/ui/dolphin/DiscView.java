package me.aap.fermata.ui.dolphin;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.BitmapShader;
import android.graphics.Canvas;
import android.graphics.LinearGradient;
import android.graphics.Matrix;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Shader;
import android.graphics.drawable.Drawable;
import android.view.View;

import androidx.annotation.Nullable;
import androidx.appcompat.content.res.AppCompatResources;

/** Round artwork surrounded by the playback progress and "sonar" rings. */
class DiscView extends View {
	private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint art = new Paint(Paint.ANTI_ALIAS_FLAG | Paint.FILTER_BITMAP_FLAG);
	private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final RectF arc = new RectF();
	private final Matrix matrix = new Matrix();
	@Nullable
	private Bitmap bitmap;
	@Nullable
	private Drawable icon;
	private Shader ringShader;
	private float progress;
	private boolean playing;

	DiscView(Context ctx) {
		super(ctx);
		line.setStyle(Paint.Style.STROKE);
		line.setStrokeCap(Paint.Cap.ROUND);
	}

	void setArt(@Nullable Bitmap bm, int iconRes) {
		if (bm != bitmap) art.setShader(null);
		bitmap = bm;
		icon = AppCompatResources.getDrawable(getContext(), iconRes);
		if (icon != null) {
			icon = icon.mutate();
			icon.setTint(Kit.CYAN);
		}
		invalidate();
	}

	void setState(float progress, boolean playing) {
		if ((this.progress == progress) && (this.playing == playing)) return;
		this.progress = progress;
		this.playing = playing;
		invalidate();
	}

	@Override
	protected void onSizeChanged(int w, int h, int oldw, int oldh) {
		art.setShader(null);
		ringShader = new LinearGradient(0, 0, w, h, Kit.CYAN, Kit.MINT, Shader.TileMode.CLAMP);
	}

	@Override
	protected void onDraw(Canvas c) {
		float cx = getWidth() / 2f;
		float cy = getHeight() / 2f;
		float r = Math.min(cx, cy);
		float stroke = r * 0.055f;
		line.setShader(null);

		// Sonar
		line.setStrokeWidth(Math.max(1, r * 0.01f));
		line.setColor(playing ? Kit.alpha(Kit.CYAN, 0x55) : Kit.alpha(Kit.CYAN, 0x22));
		c.drawCircle(cx, cy, r * 0.985f, line);
		line.setColor(playing ? Kit.alpha(Kit.CYAN, 0x88) : Kit.alpha(Kit.CYAN, 0x33));
		c.drawCircle(cx, cy, r * 0.93f, line);

		float ring = r * 0.85f;
		line.setStrokeWidth(stroke);
		line.setColor(0x33FFFFFF);
		c.drawCircle(cx, cy, ring, line);
		if (progress > 0) {
			line.setColor(0xFFFFFFFF);
			line.setShader(ringShader);
			arc.set(cx - ring, cy - ring, cx + ring, cy + ring);
			c.drawArc(arc, -90, 360 * Math.min(1, progress), false, line);
			line.setShader(null);
		}

		float inner = r * 0.77f;
		fill.setColor(Kit.NAVY);
		c.drawCircle(cx, cy, inner, fill);

		if (bitmap != null) {
			if (art.getShader() == null) {
				float s = 2 * inner / Math.min(bitmap.getWidth(), bitmap.getHeight());
				matrix.setScale(s, s);
				matrix.postTranslate(cx - bitmap.getWidth() * s / 2, cy - bitmap.getHeight() * s / 2);
				BitmapShader sh = new BitmapShader(bitmap, Shader.TileMode.CLAMP, Shader.TileMode.CLAMP);
				sh.setLocalMatrix(matrix);
				art.setShader(sh);
			}
			c.drawCircle(cx, cy, inner, art);
		} else if (icon != null) {
			int s = (int) (inner * 0.45f);
			icon.setBounds((int) cx - s, (int) cy - s, (int) cx + s, (int) cy + s);
			icon.draw(c);
		}
	}
}
