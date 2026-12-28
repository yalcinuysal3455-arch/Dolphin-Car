package me.aap.fermata.ui.dolphin;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.text.TextUtils;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.appcompat.widget.AppCompatImageView;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.core.graphics.ColorUtils;

/**
 * Builds the views of the Dolphin screens. All sizes are in design units: the screen is always
 * the same number of units wide, so the layout looks the same on any head unit.
 */
public final class Kit {
	/** Deep background, background, accent, second accent, map hue shift, map saturation (%). */
	private static final int[][] THEMES = {
			{0xFF050A16, 0xFF0B1730, 0xFF38BDF8, 0xFF2DD4BF, 0, 100},
			{0xFF12060F, 0xFF2C1230, 0xFFFF8A5B, 0xFFFFC857, 85, 80},
			{0xFF03110F, 0xFF082B2A, 0xFF34D399, 0xFFA78BFA, -50, 90},
			{0xFF08090A, 0xFF1C1E22, 0xFFE5E9F0, 0xFF9FB3C8, 0, 12},
			{0xFF0B0614, 0xFF241433, 0xFFA78BFA, 0xFFF472B6, 40, 85},
			{0xFF140A0C, 0xFF301622, 0xFFFB7185, 0xFFFBBF24, 120, 85},
			{0xFF04120C, 0xFF0A2A1C, 0xFF10B981, 0xFF6EE7B7, -40, 95},
			{0xFF130708, 0xFF2B1014, 0xFFF43F5E, 0xFFFBBF24, 150, 80},
			{0xFF060C12, 0xFF0E2233, 0xFF22D3EE, 0xFFBAE6FD, 10, 70},
			// Dolphin: ek temalar (isim sırası dd_themes dizisiyle BİREBİR aynı olmalı)
			{0xFF04121A, 0xFF0A2733, 0xFFFF6F61, 0xFF2DD4BF, -10, 85},  // Mercan
			{0xFF140F05, 0xFF2E2410, 0xFFFFC857, 0xFFFF9E40, 95, 90},   // Altın
			{0xFF0A0612, 0xFF1A0B2E, 0xFFFF3DDE, 0xFF22D3EE, 30, 100},  // Neon
			{0xFF06100A, 0xFF11271A, 0xFF4ADE80, 0xFFFACC15, -60, 80},  // Orman
			{0xFF02060F, 0xFF0A1428, 0xFF60A5FA, 0xFF818CF8, 5, 60},    // Gece Mavisi
			{0xFF12040A, 0xFF2A0C1A, 0xFFE11D48, 0xFFFB7185, 160, 75},  // Şarap
			{0xFF03120F, 0xFF07322B, 0xFF2DD4BF, 0xFF67E8F9, -30, 85},  // Turkuaz
	};
	static final int CORAL = 0xFFFF7A6B;
	static final int TEXT = 0xFFF2F6FF;
	public static int NAVY;
	/** The accent color of the theme. */
	public static int CYAN;
	static int DEEP, GLASS, PANEL, EDGE, MINT, DIM, TILE, ASK;
	static int theme = -1;

	static {
		setTheme(0);
	}

	static void setTheme(int t) {
		if ((t < 0) || (t >= THEMES.length)) t = 0;
		if (t == theme) return;
		int[] c = THEMES[t];
		theme = t;
		DEEP = c[0];
		NAVY = c[1];
		CYAN = c[2];
		MINT = c[3];
		GLASS = alpha(ColorUtils.blendARGB(NAVY, CYAN, 0.04f), 0xB3);
		PANEL = alpha(NAVY, 0xF2);
		EDGE = alpha(CYAN, 0x33);
		DIM = ColorUtils.blendARGB(ColorUtils.blendARGB(NAVY, 0xFFFFFFFF, 0.6f), CYAN, 0.12f);
		TILE = alpha(ColorUtils.blendARGB(NAVY, CYAN, 0.35f), 0x55);
		ASK = ColorUtils.blendARGB(NAVY, CYAN, 0.2f);
	}

	static int alpha(int color, int alpha) {
		return ColorUtils.setAlphaComponent(color, alpha);
	}

	static String mapTheme() {
		int[] c = THEMES[theme];
		return "h=" + c[4] + "&s=" + c[5] + "&a=" + String.format("%06x", c[2] & 0xFFFFFF) + "&b=" +
				String.format("%06x", c[3] & 0xFFFFFF);
	}

	final Context ctx;
	private final float unit;

	Kit(Context ctx, float unit) {
		this.ctx = ctx;
		this.unit = unit;
	}

	int px(float units) {
		return Math.round(units * unit);
	}

	TextView text(float size, int color, boolean bold) {
		TextView t = new AppCompatTextView(ctx);
		t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * unit);
		t.setTextColor(color);
		t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
		t.setIncludeFontPadding(false);
		t.setSingleLine(true);
		t.setEllipsize(TextUtils.TruncateAt.END);
		t.setGravity(Gravity.CENTER_VERTICAL);
		return t;
	}

	/** text() ile aynı biçimde ama donmadan sürekli kayan tek satır yazı. */
	MarqueeText marquee(float size, int color, boolean bold) {
		MarqueeText t = new MarqueeText(ctx);
		t.setTextSize(TypedValue.COMPLEX_UNIT_PX, size * unit);
		t.setTextColor(color);
		t.setTypeface(Typeface.create(bold ? "sans-serif-medium" : "sans-serif", Typeface.NORMAL));
		t.setIncludeFontPadding(false);
		t.setGravity(Gravity.CENTER_VERTICAL);
		return t;
	}

	ImageView icon(@DrawableRes int res, int color, float padding) {
		ImageView i = new AppCompatImageView(ctx);
		i.setImageResource(res);
		i.setImageTintList(ColorStateList.valueOf(color));
		i.setScaleType(ImageView.ScaleType.FIT_CENTER);
		int p = px(padding);
		i.setPadding(p, p, p, p);
		return i;
	}

	ImageView button(@DrawableRes int res, int color, int fill, float radius, float padding,
									 CharSequence description, View.OnClickListener click) {
		ImageView i = icon(res, color, padding);
		i.setContentDescription(description);
		clickable(i, fill, radius, click);
		return i;
	}

	/**
	 * Belirgin çerçeveli buton (oynatıcı kontrolleri için): oval köşeli dikdörtgen kutu, daha
	 * parlak/kalın kenarlık ve ortada taşmayan ikon. Normal button()'dan tek farkı kenarlık rengi
	 * (edge) ve kalınlığının (border) açıkça verilebilmesi — çerçeve net görünür.
	 */
	ImageView frameButton(@DrawableRes int res, int color, int fill, float radius, float padding,
												int edge, float border, CharSequence description,
												View.OnClickListener click) {
		ImageView i = icon(res, color, padding);
		i.setContentDescription(description);
		StateListDrawable s = new StateListDrawable();
		s.addState(new int[]{android.R.attr.state_focused},
				shape(ColorUtils.blendARGB(fill | 0xFF000000, CYAN, 0.35f), radius, TEXT, 2));
		s.addState(new int[0], shape(fill, radius, edge, border));
		i.setBackground(new RippleDrawable(ColorStateList.valueOf(alpha(CYAN, 0x55)), s,
				shape(-1, radius, 0, 0)));
		i.setFocusable(true);
		i.setOnClickListener(click);
		return i;
	}

	void clickable(View v, int fill, float radius, View.OnClickListener click) {
		v.setBackground(background(fill, radius));
		v.setFocusable(true);
		v.setOnClickListener(click);
	}

	Drawable glass(float radius) {
		return shape(GLASS, radius, EDGE, 1);
	}

	/** For the text above the map. */
	Drawable panel(float radius) {
		return shape(PANEL, radius, EDGE, 1);
	}

	private Drawable background(int fill, float radius) {
		StateListDrawable s = new StateListDrawable();
		// Rotary controllers move the focus, it must be clearly visible
		s.addState(new int[]{android.R.attr.state_focused},
				shape(ColorUtils.blendARGB(fill | 0xFF000000, CYAN, 0.35f), radius, TEXT, 2));
		s.addState(new int[0], (fill == 0) ? shape(0, radius, 0, 0) : shape(fill, radius, EDGE, 1));
		return new RippleDrawable(ColorStateList.valueOf(alpha(CYAN, 0x55)), s, shape(-1, radius, 0, 0));
	}

	private GradientDrawable shape(int fill, float radius, int stroke, float width) {
		GradientDrawable d = new GradientDrawable();
		d.setColor(fill);
		d.setCornerRadius(radius * unit);
		if (width > 0) d.setStroke(Math.max(1, px(width)), stroke);
		return d;
	}
}
