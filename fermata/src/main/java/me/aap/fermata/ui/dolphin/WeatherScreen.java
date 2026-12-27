package me.aap.fermata.ui.dolphin;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.content.Context;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Locale;

import me.aap.fermata.R;
import me.aap.fermata.drive.Weather;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.utils.ui.UiUtils;
import me.aap.utils.ui.fragment.GenericFragment;

/** Hava durumu detay ekranı: büyük sıcaklık, hissedilen/nem/rüzgâr ve birkaç günlük tahmin. */
public final class WeatherScreen {
	private WeatherScreen() {}

	public static void open(MainActivityDelegate a) {
		Weather w = Weather.get();
		if (!(a.showFragment(me.aap.utils.R.id.generic_fragment) instanceof GenericFragment f)) return;
		f.setTitle(a.getContext().getString(R.string.dd_w_title));
		f.setContentProvider(g -> build(w, g));
	}

	private static void build(Weather w, ViewGroup g) {
		Context ctx = g.getContext();
		g.removeAllViews();
		ScrollView sc = new ScrollView(ctx);
		sc.setFillViewport(true);
		LinearLayout col = new LinearLayout(ctx);
		col.setOrientation(LinearLayout.VERTICAL);
		int pad = dp(ctx, 20);
		col.setPadding(pad, pad, pad, dp(ctx, 32));
		sc.addView(col, new ViewGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
		g.addView(sc, new LinearLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));

		if (w == null) {
			TextView none = new TextView(ctx);
			none.setText(ctx.getString(R.string.dd_a_weather_none));
			none.setTextColor(Kit.DIM);
			none.setTextSize(16);
			col.addView(none);
			return;
		}

		String[] desc = ctx.getResources().getStringArray(R.array.dd_weather);

		TextView head = new TextView(ctx);
		head.setText(w.getIcon() + "  " + w.temperature + "°");
		head.setTextColor(Kit.TEXT);
		head.setTextSize(46);
		head.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
		col.addView(head);

		int di = w.getDescription();
		TextView d = new TextView(ctx);
		d.setText((di >= 0 && di < desc.length) ? desc[di] : "");
		d.setTextColor(Kit.CYAN);
		d.setTextSize(18);
		LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		dlp.topMargin = dp(ctx, 2);
		d.setLayoutParams(dlp);
		col.addView(d);

		// --- Detay kartı ---
		LinearLayout card = card(ctx);
		infoRow(card, ctx, ctx.getString(R.string.dd_w_feels, w.apparent));
		infoRow(card, ctx, ctx.getString(R.string.dd_w_humidity, w.humidity));
		infoRow(card, ctx, ctx.getString(R.string.dd_w_wind, w.wind));
		col.addView(card);

		// --- Tahmin ---
		if (w.dayCode.length > 0) {
			col.addView(title(ctx, ctx.getString(R.string.dd_w_forecast)));
			LinearLayout fc = card(ctx);
			SimpleDateFormat df = new SimpleDateFormat("EEEE", Locale.getDefault());
			Calendar cal = Calendar.getInstance();
			for (int i = 0; i < w.dayCode.length; i++) {
				String name = (i == 0) ? ctx.getString(R.string.dd_w_today)
						: (i == 1) ? ctx.getString(R.string.dd_w_tomorrow)
						: df.format(cal.getTime());
				forecastRow(fc, ctx, name, Weather.iconFor(w.dayCode[i], true), w.dayMax[i], w.dayMin[i]);
				cal.add(Calendar.DAY_OF_YEAR, 1);
			}
			col.addView(fc);
		}
	}

	private static int dp(Context c, int v) {
		return UiUtils.toIntPx(c, v);
	}

	private static TextView title(Context c, String s) {
		TextView t = new TextView(c);
		t.setText(s);
		t.setTextColor(Kit.TEXT);
		t.setTextSize(18);
		t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		lp.topMargin = dp(c, 20);
		t.setLayoutParams(lp);
		return t;
	}

	private static LinearLayout card(Context c) {
		LinearLayout l = new LinearLayout(c);
		l.setOrientation(LinearLayout.VERTICAL);
		GradientDrawable d = new GradientDrawable();
		d.setColor(Kit.GLASS);
		d.setCornerRadius(dp(c, 16));
		d.setStroke(Math.max(1, dp(c, 1)), Kit.EDGE);
		l.setBackground(d);
		int p = dp(c, 14);
		l.setPadding(p, p, p, p);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		lp.topMargin = dp(c, 14);
		l.setLayoutParams(lp);
		return l;
	}

	private static void infoRow(LinearLayout card, Context c, String s) {
		TextView t = new TextView(c);
		t.setText(s);
		t.setTextColor(Kit.TEXT);
		t.setTextSize(16);
		int pv = dp(c, 8);
		t.setPadding(0, pv, 0, pv);
		card.addView(t);
	}

	private static void forecastRow(LinearLayout card, Context c, String name, String icon,
																	int max, int min) {
		LinearLayout row = new LinearLayout(c);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		int pv = dp(c, 8);
		row.setPadding(0, pv, 0, pv);

		TextView ic = new TextView(c);
		ic.setText(icon);
		ic.setTextSize(20);
		ic.setWidth(dp(c, 40));
		row.addView(ic);

		TextView nm = new TextView(c);
		nm.setText(name);
		nm.setTextColor(Kit.TEXT);
		nm.setTextSize(16);
		row.addView(nm, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));

		TextView mx = new TextView(c);
		mx.setText(max + "°");
		mx.setTextColor(Kit.TEXT);
		mx.setTextSize(16);
		mx.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
		row.addView(mx);

		TextView mn = new TextView(c);
		mn.setText("  " + min + "°");
		mn.setTextColor(Kit.DIM);
		mn.setTextSize(16);
		row.addView(mn);

		card.addView(row);
	}
}
