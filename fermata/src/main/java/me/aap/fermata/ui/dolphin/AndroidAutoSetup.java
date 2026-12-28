package me.aap.fermata.ui.dolphin;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.content.Context;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.provider.Settings;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import me.aap.fermata.R;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.utils.ui.UiUtils;
import me.aap.utils.ui.fragment.GenericFragment;

/**
 * Meşru "Android Auto kurulumu" rehber ekranı: AA'nın ve uygulamanın kurulum durumunu SADECE OKUYUP
 * gösterir (hiçbir taklit yok) ve kullanıcıyı doğru AA ayarlarına yönlendirir. Kurulum kaynağını
 * değiştirmez; yalnızca Geliştirici modu + Bilinmeyen kaynaklar + Başlatıcıyı özelleştir adımlarını anlatır.
 */
public final class AndroidAutoSetup {
	private static final String AA_PKG = "com.google.android.projection.gearhead";
	private static final String PLAY_PKG = "com.android.vending";

	private AndroidAutoSetup() {}

	public static void open(MainActivityDelegate a) {
		if (!(a.showFragment(me.aap.utils.R.id.generic_fragment) instanceof GenericFragment f)) return;
		f.setTitle(a.getContext().getString(R.string.dd_aa_title));
		f.setContentProvider(g -> build(a, g));
	}

	private static void build(MainActivityDelegate a, ViewGroup g) {
		Context ctx = g.getContext();
		g.removeAllViews();
		ScrollView sc = new ScrollView(ctx);
		sc.setFillViewport(true);
		LinearLayout col = new LinearLayout(ctx);
		col.setOrientation(LinearLayout.VERTICAL);
		int pad = dp(ctx, 16);
		col.setPadding(pad, pad, pad, dp(ctx, 32));
		sc.addView(col, new ViewGroup.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
		g.addView(sc, new LinearLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));

		col.addView(title(ctx, ctx.getString(R.string.dd_aa_title), 22));
		col.addView(body(ctx, ctx.getString(R.string.dd_aa_intro)));

		// --- Durum kartı (sadece okuma) ---
		PackageManager pm = ctx.getPackageManager();
		LinearLayout card = card(ctx);
		String aaVer = aaVersion(pm);
		statusRow(card, ctx, ctx.getString(R.string.dd_aa_installed),
				(aaVer != null) ? ctx.getString(R.string.dd_aa_version, aaVer)
						: ctx.getString(R.string.dd_aa_missing),
				(aaVer != null) ? Kit.MINT : Kit.CORAL, aaVer != null);
		String installer = installer(pm, ctx.getPackageName());
		boolean fromPlay = PLAY_PKG.equals(installer);
		statusRow(card, ctx, ctx.getString(R.string.dd_aa_source),
				fromPlay ? ctx.getString(R.string.dd_aa_source_play)
						: ctx.getString(R.string.dd_aa_source_file),
				fromPlay ? Kit.MINT : Kit.CYAN, fromPlay);
		statusRow(card, ctx, ctx.getString(R.string.dd_aa_app),
				ctx.getString(R.string.dd_aa_app_dsc), Kit.CYAN, false);
		col.addView(card);

		// --- Butonlar ---
		LinearLayout btns = new LinearLayout(ctx);
		btns.setOrientation(LinearLayout.HORIZONTAL);
		btns.addView(button(ctx, ctx.getString(R.string.dd_aa_open), true, v -> openAaSettings(ctx)),
				btnLp(ctx));
		btns.addView(button(ctx, ctx.getString(R.string.dd_aa_recheck), false, v -> {
			build(a, g);
			android.widget.Toast.makeText(ctx, R.string.dd_aa_rechecked,
					android.widget.Toast.LENGTH_SHORT).show();
		}), btnLp(ctx));
		LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		blp.topMargin = dp(ctx, 12);
		col.addView(btns, blp);

		// --- Adımlar (izin verilmişse ✓, üzerine basınca ilgili ayara götürür) ---
		col.addView(title(ctx, ctx.getString(R.string.dd_aa_steps), 18));
		step(col, ctx, R.string.dd_aa_s1_t, R.string.dd_aa_s1_d, (aaVer != null), v -> openAaSettings(ctx));
		step(col, ctx, R.string.dd_aa_s2_t, R.string.dd_aa_s2_d, devModeOn(ctx), v -> openDevSettings(ctx));
		step(col, ctx, R.string.dd_aa_s3_t, R.string.dd_aa_s3_d, null, v -> openAaSettings(ctx));
		step(col, ctx, R.string.dd_aa_s4_t, R.string.dd_aa_s4_d, null, v -> openAaSettings(ctx));
		step(col, ctx, R.string.dd_aa_s5_t, R.string.dd_aa_s5_d, null, null);

		// --- Hâlâ görünmüyorsa ---
		col.addView(title(ctx, ctx.getString(R.string.dd_aa_still), 18));
		col.addView(body(ctx, ctx.getString(R.string.dd_aa_still_d)));

		TextView note = body(ctx, ctx.getString(R.string.dd_aa_fs_note));
		note.setTextColor(Kit.MINT);
		col.addView(note);

		LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		rlp.topMargin = dp(ctx, 16);
		col.addView(button(ctx, ctx.getString(R.string.dd_aa_restart), false, v -> restart(ctx)), rlp);
	}

	private static int dp(Context c, int v) {
		return UiUtils.toIntPx(c, v);
	}

	private static TextView title(Context c, String s, int sp) {
		TextView t = new TextView(c);
		t.setText(s);
		t.setTextColor(Kit.TEXT);
		t.setTextSize(sp);
		t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		lp.topMargin = dp(c, 16);
		t.setLayoutParams(lp);
		return t;
	}

	private static TextView body(Context c, String s) {
		TextView t = new TextView(c);
		t.setText(s);
		t.setTextColor(Kit.DIM);
		t.setTextSize(14);
		t.setLineSpacing(dp(c, 4), 1f);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		lp.topMargin = dp(c, 6);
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

	private static void statusRow(LinearLayout card, Context c, String titleTxt, String sub,
																int markColor, boolean ok) {
		LinearLayout row = new LinearLayout(c);
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		LinearLayout.LayoutParams rlp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		rlp.topMargin = dp(c, 8);
		rlp.bottomMargin = dp(c, 8);
		row.setLayoutParams(rlp);

		TextView mark = new TextView(c);
		mark.setText(ok ? "✓" : "•");
		mark.setTextColor(markColor);
		mark.setTextSize(18);
		mark.setWidth(dp(c, 28));
		mark.setGravity(Gravity.CENTER);
		row.addView(mark);

		LinearLayout txt = new LinearLayout(c);
		txt.setOrientation(LinearLayout.VERTICAL);
		TextView tt = new TextView(c);
		tt.setText(titleTxt);
		tt.setTextColor(Kit.TEXT);
		tt.setTextSize(15);
		tt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
		TextView st = new TextView(c);
		st.setText(sub);
		st.setTextColor(Kit.DIM);
		st.setTextSize(13);
		txt.addView(tt);
		txt.addView(st);
		row.addView(txt, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));
		card.addView(row);
	}

	private static void step(LinearLayout col, Context c, int t, int d, Boolean ok,
													 View.OnClickListener click) {
		LinearLayout row = new LinearLayout(c);
		row.setOrientation(LinearLayout.HORIZONTAL);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		lp.topMargin = dp(c, 12);
		row.setLayoutParams(lp);
		int p = dp(c, 10);
		row.setPadding(p, p, p, p);
		if (click != null) {
			GradientDrawable bg = new GradientDrawable();
			bg.setColor(Kit.GLASS);
			bg.setCornerRadius(dp(c, 12));
			bg.setStroke(Math.max(1, dp(c, 1)), Kit.EDGE);
			row.setBackground(bg);
			row.setClickable(true);
			row.setFocusable(true);
			row.setOnClickListener(click);
		}

		TextView mark = new TextView(c);
		boolean done = Boolean.TRUE.equals(ok);
		mark.setText(done ? "✓" : "•");
		mark.setTextColor(done ? Kit.MINT : Kit.CYAN);
		mark.setTextSize(18);
		mark.setWidth(dp(c, 28));
		mark.setGravity(Gravity.CENTER_HORIZONTAL);
		row.addView(mark);

		LinearLayout txt = new LinearLayout(c);
		txt.setOrientation(LinearLayout.VERTICAL);
		TextView tt = new TextView(c);
		tt.setText(c.getString(t));
		tt.setTextColor(Kit.TEXT);
		tt.setTextSize(15);
		tt.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
		txt.addView(tt);
		txt.addView(body(c, c.getString(d)));
		row.addView(txt, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));

		if (click != null) {
			TextView chev = new TextView(c);
			chev.setText("›");
			chev.setTextColor(Kit.DIM);
			chev.setTextSize(22);
			chev.setPadding(dp(c, 8), 0, dp(c, 4), 0);
			chev.setGravity(Gravity.CENTER_VERTICAL);
			row.addView(chev);
		}
		col.addView(row);
	}

	private static boolean devModeOn(Context c) {
		try {
			return Settings.Global.getInt(c.getContentResolver(),
					Settings.Global.DEVELOPMENT_SETTINGS_ENABLED, 0) == 1;
		} catch (Throwable t) {
			return false;
		}
	}

	private static void openDevSettings(Context c) {
		try {
			Intent i = new Intent(Settings.ACTION_APPLICATION_DEVELOPMENT_SETTINGS);
			i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
			c.startActivity(i);
			return;
		} catch (Throwable ignore) {}
		try {
			Intent i = new Intent(Settings.ACTION_DEVICE_INFO_SETTINGS);
			i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
			c.startActivity(i);
		} catch (Throwable ignore) {}
	}

	private static TextView button(Context c, String s, boolean primary, View.OnClickListener click) {
		TextView t = new TextView(c);
		t.setText(s);
		t.setGravity(Gravity.CENTER);
		t.setTextColor(primary ? Kit.DEEP : Kit.TEXT);
		t.setTextSize(15);
		t.setTypeface(Typeface.create("sans-serif-medium", Typeface.NORMAL));
		int ph = dp(c, 16), pv = dp(c, 12);
		t.setPadding(ph, pv, ph, pv);
		GradientDrawable d = new GradientDrawable();
		d.setColor(primary ? Kit.CYAN : Kit.GLASS);
		d.setCornerRadius(dp(c, 12));
		if (!primary) d.setStroke(Math.max(1, dp(c, 1)), Kit.EDGE);
		t.setBackground(d);
		t.setClickable(true);
		t.setFocusable(true);
		t.setOnClickListener(click);
		return t;
	}

	private static LinearLayout.LayoutParams btnLp(Context c) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f);
		lp.leftMargin = dp(c, 4);
		lp.rightMargin = dp(c, 4);
		return lp;
	}

	private static String aaVersion(PackageManager pm) {
		try {
			return pm.getPackageInfo(AA_PKG, 0).versionName;
		} catch (Throwable t) {
			return null;
		}
	}

	private static String installer(PackageManager pm, String pkg) {
		try {
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R)
				return pm.getInstallSourceInfo(pkg).getInstallingPackageName();
			return pm.getInstallerPackageName(pkg);
		} catch (Throwable t) {
			return null;
		}
	}

	/**
	 * Android Auto'nun AYAR sayfasını açar — telefonda "Ayarlar → Bağlı Cihazlar → Android Auto"
	 * (Samsung) / "Ayarlar → Bağlı Cihazlar → Bağlantı tercihleri → Android Auto" (Xiaomi) yolunun
	 * açtığı ekranın ta kendisi. Bu ekran, AA paketindeki {@code DefaultSettingsActivity}'dir ve
	 * {@code com.android.settings.action.SETTINGS} eylemiyle dışa açıktır (cihazda doğrulandı).
	 * ESKİ HATA: {@code getLaunchIntentForPackage} modern AA'da başlatıcı olmadığından null dönüyor,
	 * ardından "Uygulamalar → Android Auto" (uygulama bilgisi) sayfasına düşüyordu — yanlış yer.
	 */
	private static void openAaSettings(Context c) {
		PackageManager pm = c.getPackageManager();
		// 1) AA ayar sayfası: eyleme göre (sınıf adı değişse de bulunur), AA paketine kısıtlı.
		if (start(c, pm, new Intent("com.android.settings.action.SETTINGS").setPackage(AA_PKG))) return;
		// 2) Bilinen ayar/kurulum aktivitelerini doğrudan dene.
		for (String cls : new String[]{
				"com.google.android.projection.gearhead.companion.settings.DefaultSettingsActivity",
				"com.google.android.projection.gearhead.frx.SetupActivity"}) {
			if (start(c, pm, new Intent().setClassName(AA_PKG, cls))) return;
		}
		// 3) AA'nın başlatıcısı (eski cihazlarda olabilir).
		Intent launch = pm.getLaunchIntentForPackage(AA_PKG);
		if ((launch != null) && start(c, pm, launch)) return;
		// 4) Son çare: uygulama bilgisi (eski davranış).
		start(c, pm, new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS)
				.setData(Uri.parse("package:" + AA_PKG)));
	}

	/** Çözülebiliyorsa intent'i başlatır; true döndürür. Çözülemezse dokunmaz (bir sonrakine düşülür). */
	private static boolean start(Context c, PackageManager pm, Intent i) {
		try {
			i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
			if (i.resolveActivity(pm) != null) {
				c.startActivity(i);
				return true;
			}
		} catch (Throwable ignore) {}
		return false;
	}

	/** Uygulamayı gerçekten yeniden başlatır: yeni görevi temiz başlatıp süreci sonlandırır. */
	private static void restart(Context c) {
		try {
			Intent i = c.getPackageManager().getLaunchIntentForPackage(c.getPackageName());
			if (i == null) return;
			i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK
					| Intent.FLAG_ACTIVITY_CLEAR_TOP);
			c.startActivity(i);
			Runtime.getRuntime().exit(0);
		} catch (Throwable ignore) {}
	}
}
