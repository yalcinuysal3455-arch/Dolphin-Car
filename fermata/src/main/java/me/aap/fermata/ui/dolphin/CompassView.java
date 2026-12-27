package me.aap.fermata.ui.dolphin;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

import androidx.annotation.NonNull;

/** Pusula: yön gülü + araç yönünü gösteren sabit tepe oku, ortada derece ve yön. */
final class CompassView extends View {
	private static final String[] DIRS = {"K", "KD", "D", "GD", "G", "GB", "B", "KB"};
	private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint text = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path path = new Path();
	private float bearing;
	private boolean signal;

	CompassView(Context ctx) {
		super(ctx);
		line.setStyle(Paint.Style.STROKE);
		line.setStrokeCap(Paint.Cap.ROUND);
		text.setTextAlign(Paint.Align.CENTER);
		text.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
		// Araçta donanım katmanı koyu dolguyu beyaz gösterebiliyor; yazılım katmanı doğru çizer.
		setLayerType(LAYER_TYPE_SOFTWARE, null);
	}

	void setBearing(float brg, boolean signal) {
		brg = ((brg % 360) + 360) % 360;
		if ((this.bearing == brg) && (this.signal == signal)) return;
		this.bearing = brg;
		this.signal = signal;
		invalidate();
	}

	@Override
	protected void onDraw(@NonNull Canvas c) {
		float cx = getWidth() / 2f, cy = getHeight() / 2f;
		float r = Math.min(cx, cy) * 0.96f;

		fill.setColor(Kit.DEEP); // tam opak koyu (araçta yarı saydam dolgu beyaza dönüyordu)
		c.drawCircle(cx, cy, r, fill);
		line.setStrokeWidth(r * 0.03f);
		line.setColor(0x33A9C4EA);
		c.drawCircle(cx, cy, r * 0.93f, line);

		// Dönen yön gülü (yalnızca sinyal varken döner)
		c.save();
		if (signal) c.rotate(-bearing, cx, cy);
		for (int i = 0; i < 72; i++) {
			double a = Math.toRadians(i * 5 - 90);
			boolean major = (i % 9) == 0;
			float r1 = r * (major ? 0.78f : 0.86f);
			float r2 = r * 0.92f;
			line.setStrokeWidth(r * (major ? 0.02f : 0.012f));
			line.setColor(major ? 0x99A9C4EA : 0x44A9C4EA);
			float cos = (float) Math.cos(a), sin = (float) Math.sin(a);
			c.drawLine(cx + r1 * cos, cy + r1 * sin, cx + r2 * cos, cy + r2 * sin, line);
		}
		path.rewind();
		path.moveTo(cx, cy - r * 0.92f);
		path.lineTo(cx - r * 0.055f, cy - r * 0.80f);
		path.lineTo(cx + r * 0.055f, cy - r * 0.80f);
		path.close();
		fill.setColor(Kit.CORAL);
		c.drawPath(path, fill);
		text.setTextSize(r * 0.12f);
		for (int i = 0; i < 4; i++) {
			double a = Math.toRadians(i * 90 - 90);
			float tx = cx + (float) Math.cos(a) * r * 0.63f;
			float ty = cy + (float) Math.sin(a) * r * 0.63f + r * 0.045f;
			text.setColor((i == 0) ? Kit.CORAL : Kit.DIM);
			c.drawText(DIRS[i * 2], tx, ty, text);
		}
		c.restore();

		// Sabit tepe oku (araç yönü yukarı bakar)
		path.rewind();
		path.moveTo(cx, cy - r * 0.34f);
		path.lineTo(cx - r * 0.15f, cy + r * 0.08f);
		path.lineTo(cx, cy);
		path.lineTo(cx + r * 0.15f, cy + r * 0.08f);
		path.close();
		fill.setColor(signal ? Kit.CYAN : 0x55A9C4EA);
		c.drawPath(path, fill);

		// Merkez: derece (yön harfleri gülde zaten var)
		text.setColor(Kit.TEXT);
		text.setTextSize(r * 0.22f);
		c.drawText(signal ? (Math.round(bearing) + "°") : "–", cx, cy + r * 0.42f, text);
	}
}
