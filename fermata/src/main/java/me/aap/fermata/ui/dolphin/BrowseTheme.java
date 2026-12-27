package me.aap.fermata.ui.dolphin;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.annotation.StyleRes;
import androidx.core.graphics.ColorUtils;

import me.aap.fermata.FermataApplication;
import me.aap.fermata.R;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.activity.MainActivityPrefs;
import me.aap.utils.ui.view.NavBarView;
import me.aap.utils.ui.view.NavButtonView;

/**
 * Gözat (Medya/Klasörler/Ayarlar vb.) ekranlarının seçili Dolphin renk temasını (DOLPHIN_THEME)
 * izlemesini sağlar. Ana ekran {@link Kit} renklerini doğrudan kullanır; gözat ekranları ise
 * uygulamanın XML temasından beslenir. Bu sınıf, seçilen temaya karşılık gelen bir renk
 * "overlay" stilini çalışma anında uygulama temasına bindirir (yeni açılan listeler/menüler
 * doğru renkte oluşur) ve kalıcı çerçeveyi (arka plan, araç çubuğu, gezinme çubuğu, kontrol
 * paneli) Kit renklerinden yeniden boyar.
 */
public final class BrowseTheme {
	@StyleRes
	private static final int[] OVERLAYS = {
			R.style.Dolphin0, R.style.Dolphin1, R.style.Dolphin2, R.style.Dolphin3, R.style.Dolphin4,
			R.style.Dolphin5, R.style.Dolphin6, R.style.Dolphin7, R.style.Dolphin8,
	};

	private BrowseTheme() {}

	/** Dolphin teması etkin mi (ana veya AA teması THEME_DOLPHIN)? */
	public static boolean isDolphin(MainActivityDelegate a) {
		boolean auto;
		try {
			auto = a.getAppActivity().isCarActivity() || FermataApplication.get().isMirroringMode();
		} catch (Throwable t) {
			auto = false;
		}
		return a.getPrefs().getThemePref(auto) == MainActivityPrefs.THEME_DOLPHIN;
	}

	private static int themeIndex(MainActivityDelegate a) {
		int n = a.getPrefs().getIntPref(MainActivityPrefs.DOLPHIN_THEME);
		if ((n < 0) || (n >= OVERLAYS.length)) n = 0;
		return n;
	}

	/**
	 * İçerik görünümü oluşturulmadan ÖNCE çağrılır: seçili temanın renk overlay'ini uygulama
	 * temasına bindirir, böylece bütün gözat görünümleri doğru renklerle inflate olur.
	 */
	public static void applyOverlay(MainActivityDelegate a) {
		if (!isDolphin(a)) return;
		int n = themeIndex(a);
		Kit.setTheme(n);
		try {
			a.getAppActivity().getTheme().applyStyle(OVERLAYS[n], true);
		} catch (Throwable ignore) {}
	}

	/**
	 * Kalıcı çerçeveyi (gövde arka planı, araç çubuğu, gezinme çubuğu, kontrol paneli) Kit
	 * renklerinden boyar. Hem ilk kurulumda hem de kullanıcı temayı canlı değiştirdiğinde çağrılır.
	 */
	public static void styleChrome(MainActivityDelegate a) {
		if (!isDolphin(a)) return;
		Kit.setTheme(themeIndex(a));

		// Tek, sürekli bir degrade tüm ekranın arkasına konur; çubuklar ve gövde yarı saydam/şeffaf
		// olduğu için degrade araç çubuğunun, gezinme çubuğunun ve kontrol panelinin ardından da görünür.
		View root = a.findViewById(R.id.main_activity);
		if (root != null) root.setBackground(backgroundDrawable());

		View body = a.getBody();
		if (body != null) body.setBackgroundColor(0x00000000);

		View tb = a.findViewById(R.id.tool_bar);
		if (tb != null) tb.setBackgroundColor(ColorUtils.setAlphaComponent(Kit.NAVY, 0x99));

		View cp = a.findViewById(R.id.control_panel);
		if (cp != null) cp.setBackgroundColor(ColorUtils.setAlphaComponent(Kit.NAVY, 0xB3));

		View nb = a.findViewById(R.id.nav_bar);
		if (nb instanceof NavBarView bar) styleNavBar(bar);
	}

	private static void styleNavBar(NavBarView bar) {
		// Seçili temanın rengiyle uyumlu, yarı saydam zemin: arkadaki degrade görünür.
		bar.setBackgroundColor(ColorUtils.setAlphaComponent(Kit.NAVY, 0x99));
		ColorStateList tint = ColorStateList.valueOf(Kit.CYAN);
		for (int i = 0, n = bar.getChildCount(); i < n; i++) {
			View c = bar.getChildAt(i);
			if (c instanceof NavButtonView b) {
				ImageView icon = b.getIcon();
				if (icon != null) icon.setImageTintList(tint);
				styleNavText(b);
			} else {
				tintIcons(c, tint);
			}
		}
	}

	private static void styleNavText(ViewGroup b) {
		for (int i = 0, n = b.getChildCount(); i < n; i++) {
			if (b.getChildAt(i) instanceof TextView t) t.setTextColor(Kit.TEXT);
		}
	}

	private static void tintIcons(View v, ColorStateList tint) {
		if (v instanceof ImageView i) {
			i.setImageTintList(tint);
		} else if (v instanceof ViewGroup g) {
			for (int i = 0, n = g.getChildCount(); i < n; i++) tintIcons(g.getChildAt(i), tint);
		}
	}

	/** Ana ekranın okyanus hissine yakın, Kit renklerinden türetilmiş gövde arka planı. */
	private static Drawable backgroundDrawable() {
		int top = ColorUtils.blendARGB(Kit.NAVY, Kit.CYAN, 0.06f);
		GradientDrawable base = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
				new int[]{top, Kit.NAVY, Kit.DEEP});
		base.setGradientType(GradientDrawable.LINEAR_GRADIENT);

		GradientDrawable glow = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,
				new int[]{ColorUtils.setAlphaComponent(Kit.CYAN, 0x2E),
						ColorUtils.setAlphaComponent(Kit.CYAN, 0x00)});
		glow.setGradientType(GradientDrawable.RADIAL_GRADIENT);
		glow.setGradientCenter(0.72f, 0.24f);
		glow.setGradientRadius(900f);

		return new LayerDrawable(new Drawable[]{base, glow});
	}
}
