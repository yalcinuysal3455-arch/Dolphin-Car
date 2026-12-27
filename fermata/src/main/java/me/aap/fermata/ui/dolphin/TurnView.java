package me.aap.fermata.ui.dolphin;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Typeface;
import android.view.View;

import androidx.annotation.NonNull;

/** Draws the arrow of the next maneuver. */
final class TurnView extends View {
	private final Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
	private final Path path = new Path();
	private int type = 8;
	private int exit;

	TurnView(Context ctx) {
		super(ctx);
		line.setStyle(Paint.Style.STROKE);
		line.setStrokeCap(Paint.Cap.ROUND);
		line.setStrokeJoin(Paint.Join.ROUND);
		fill.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
		fill.setTextAlign(Paint.Align.CENTER);
	}

	void set(int type, int exit) {
		if ((type == this.type) && (exit == this.exit)) return;
		this.type = type;
		this.exit = exit;
		invalidate();
	}

	/** Clockwise from the straight direction. */
	private static int angle(int type) {
		return switch (type) {
			case 9, 18, 20, 23, 37 -> 45;
			case 10 -> 90;
			case 11 -> 135;
			case 16, 19, 21, 24, 38 -> -45;
			case 15 -> -90;
			case 14 -> -135;
			default -> 0;
		};
	}

	@Override
	protected void onDraw(@NonNull Canvas c) {
		float s = Math.min(getWidth(), getHeight()) / 100f;
		c.translate((getWidth() - 100 * s) / 2, (getHeight() - 100 * s) / 2);
		c.scale(s, s);
		line.setStrokeWidth(11);
		line.setColor(Kit.TEXT);
		fill.setColor(Kit.TEXT);
		path.rewind();

		if ((type >= 4) && (type <= 6)) {
			// Destination
			path.addCircle(50, 38, 26, Path.Direction.CW);
			path.moveTo(28, 52);
			path.lineTo(50, 92);
			path.lineTo(72, 52);
			path.close();
			c.drawPath(path, fill);
			fill.setColor(Kit.NAVY);
			c.drawCircle(50, 38, 10, fill);
		} else if ((type == 26) || (type == 27)) {
			c.drawCircle(50, 42, 24, line);
			c.drawLine(50, 66, 50, 92, line);
			fill.setTextSize(30);
			if (exit > 0) c.drawText(String.valueOf(exit), 50, 53, fill);
		} else if ((type == 12) || (type == 13)) {
			if (type == 12) c.scale(-1, 1, 50, 50);
			path.moveTo(70, 90);
			path.lineTo(70, 42);
			path.cubicTo(70, 10, 32, 10, 32, 42);
			path.lineTo(32, 66);
			c.drawPath(path, line);
			head(c, 32, 78, 180);
		} else {
			int a = angle(type);
			double r = Math.toRadians(a);
			float len = (a == 0) ? 32 : 30;
			float x0 = 50 - (float) Math.sin(r) * 14;
			float y0 = (a == 0) ? 50 : (Math.abs(a) > 90) ? 34 : 46;
			float x = x0 + (float) Math.sin(r) * len;
			float y = y0 - (float) Math.cos(r) * len;
			path.moveTo(x0, 90);
			path.lineTo(x0, y0);
			path.lineTo(x, y);
			c.drawPath(path, line);
			head(c, x + (float) Math.sin(r) * 10, y - (float) Math.cos(r) * 10, a);
		}
	}

	private void head(Canvas c, float x, float y, int angle) {
		c.save();
		c.translate(x, y);
		c.rotate(angle);
		path.rewind();
		path.moveTo(0, -6);
		path.lineTo(19, 18);
		path.lineTo(-19, 18);
		path.close();
		c.drawPath(path, fill);
		c.restore();
	}
}
