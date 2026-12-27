package me.aap.fermata.ui.dolphin;

import android.content.Context;
import android.graphics.Canvas;
import android.view.Choreographer;

import androidx.annotation.NonNull;
import androidx.appcompat.widget.AppCompatTextView;

/**
 * Tek satır yazıyı donmadan, SÜREKLİ ve akıcı kaydırır. Android'in yerleşik "marquee" özelliği her
 * yeniden yerleşimde (ör. her saniye konum/süre güncellenince) baştan başladığı için "donuk donuk"
 * akar. Bu görünüm kaydırmayı Choreographer ile çizim anında yürütür; yerleşimden etkilenmez.
 */
public class MarqueeText extends AppCompatTextView implements Choreographer.FrameCallback {
	private static final float SPEED_DP_PER_SEC = 36f;
	private static final float GAP_DP = 56f;
	private final float speedPx;
	private final float gapPx;
	private float offset;
	private float textWidth = -1;
	private long lastFrameNanos;
	private boolean scheduled;

	public MarqueeText(Context ctx) {
		super(ctx);
		setSingleLine(true);
		setEllipsize(null);
		setHorizontallyScrolling(true);
		float d = getResources().getDisplayMetrics().density;
		speedPx = SPEED_DP_PER_SEC * d;
		gapPx = GAP_DP * d;
	}

	@Override
	public void setText(CharSequence text, BufferType type) {
		CharSequence old = getText();
		super.setText(text, type);
		String n = (text == null) ? "" : text.toString();
		if ((old == null) || !old.toString().contentEquals(n)) {
			offset = 0;
			textWidth = -1;
		}
	}

	private float textWidth() {
		if (textWidth < 0) textWidth = getPaint().measureText(getText().toString());
		return textWidth;
	}

	private int available() {
		return getWidth() - getPaddingLeft() - getPaddingRight();
	}

	@Override
	protected void onDraw(@NonNull Canvas c) {
		float tw = textWidth();
		int av = available();
		if ((av <= 0) || (tw <= av)) {
			offset = 0;
			stop();
			super.onDraw(c);
			return;
		}
		schedule();
		float y = getBaseline();
		float x = getPaddingLeft() - offset;
		getPaint().setColor(getCurrentTextColor());
		String s = getText().toString();
		c.drawText(s, x, y, getPaint());
		c.drawText(s, x + tw + gapPx, y, getPaint());
	}

	@Override
	public void doFrame(long nowNanos) {
		scheduled = false;
		if (lastFrameNanos != 0) {
			float dt = (nowNanos - lastFrameNanos) / 1_000_000_000f;
			offset += speedPx * dt;
			float period = textWidth() + gapPx;
			if (period > 0) while (offset >= period) offset -= period;
		}
		lastFrameNanos = nowNanos;
		invalidate();
	}

	private void schedule() {
		if (scheduled || !isAttachedToWindow()) return;
		scheduled = true;
		Choreographer.getInstance().postFrameCallback(this);
	}

	private void stop() {
		if (!scheduled && (lastFrameNanos == 0)) return;
		scheduled = false;
		lastFrameNanos = 0;
		Choreographer.getInstance().removeFrameCallback(this);
	}

	@Override
	protected void onDetachedFromWindow() {
		super.onDetachedFromWindow();
		stop();
	}
}
