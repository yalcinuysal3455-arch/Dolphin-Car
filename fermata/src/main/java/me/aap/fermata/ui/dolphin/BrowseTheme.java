package me.aap.fermata.ui.dolphin;

import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.graphics.drawable.StateListDrawable;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;

import androidx.core.widget.ImageViewCompat;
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
			R.style.Dolphin5, R.style.Dolphin6, R.style.Dolphin7, R.style.Dolphin8, R.style.Dolphin9,
			R.style.Dolphin10, R.style.Dolphin11, R.style.Dolphin12, R.style.Dolphin13,
			R.style.Dolphin14, R.style.Dolphin15,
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

		// Araç çubuğu ŞEFFAF: altındaki temalı degrade görünür → tüm ekranlarda tutarlı arka plan
		// (eskiden kuruluş anındaki temanın koyu rengini tutup "mor kalıyor" sorununa yol açıyordu).
		View tb = a.findViewById(R.id.tool_bar);
		if (tb != null) tb.setBackgroundColor(0x00000000);

		View cp = a.findViewById(R.id.control_panel);
		if (cp != null) cp.setBackgroundColor(ColorUtils.setAlphaComponent(Kit.NAVY, 0xB3));

		View nb = a.findViewById(R.id.nav_bar);
		if (nb instanceof NavBarView bar) styleNavBar(bar);

		// Menü/popup pencereleri (kalıcı OverlayMenuView'ler) kuruluş anında renk alıp tema
		// değişiminde ESKİ kaldığından, zeminlerini Kit temasından yeniden boyuyoruz.
		int[] menus = {R.id.tool_menu, R.id.context_menu, R.id.control_menu, R.id.nav_menu_view};
		for (int id : menus) {
			View m = a.findViewById(id);
			if (m == null) continue;
			float d = m.getResources().getDisplayMetrics().density;
			GradientDrawable g = new GradientDrawable();
			g.setColor(Kit.PANEL);
			g.setCornerRadius(16 * d);
			g.setStroke(Math.max(1, Math.round(d)), Kit.EDGE);
			m.setBackground(g);
		}
	}

	/**
	 * Medya/klasör liste öğesinin (MediaItemView) zeminini Kit renklerinden DOĞRUDAN boyar. Varsayılan
	 * {@code @drawable/media_item_bg} tema attr'lerini (colorSecondary vb.) kullanır; araçtaki inflation
	 * context'i overlay'i almadığından liste "ilk temada" (navy) kalıyordu. Burada Kit temasından
	 * (DOLPHIN_THEME) boyayarak listeyi de senkronluyoruz.
	 */
	public static void styleMediaItem(View v) {
		MainActivityDelegate a = null;
		try {
			a = MainActivityDelegate.get(v.getContext());
		} catch (Throwable ignore) {}
		if (a != null) {
			if (!isDolphin(a)) return;            // telefon + Dolphin dışı tema: varsayılanı koru
			Kit.setTheme(themeIndex(a));
		} else if (Kit.theme < 0) {
			return;                               // araç host context'i ama Kit teması henüz yok
		}
		float d = v.getResources().getDisplayMetrics().density;
		float r = 14 * d;
		int sw = Math.max(1, Math.round(1.5f * d));
		GradientDrawable normal = roundRect(Kit.PANEL, Kit.EDGE, r, sw);
		int selFill = ColorUtils.blendARGB(Kit.PANEL, Kit.CYAN, 0.20f);
		GradientDrawable selected = roundRect(selFill, Kit.CYAN, r, sw);
		StateListDrawable content = new StateListDrawable();
		content.addState(new int[]{android.R.attr.state_selected}, selected);
		content.addState(new int[]{android.R.attr.state_focused}, selected);
		content.addState(new int[]{android.R.attr.state_activated}, selected);
		content.addState(new int[]{android.R.attr.state_pressed}, selected);
		content.addState(new int[]{}, normal);
		GradientDrawable mask = roundRect(0xFFFFFFFF, 0, r, 0);
		v.setBackground(new RippleDrawable(
				ColorStateList.valueOf(ColorUtils.setAlphaComponent(Kit.CYAN, 0x55)), content, mask));
	}

	private static GradientDrawable roundRect(int fill, int stroke, float radius, int strokeWidth) {
		GradientDrawable g = new GradientDrawable();
		g.setColor(fill);
		g.setCornerRadius(radius);
		if (strokeWidth > 0) g.setStroke(strokeWidth, stroke);
		return g;
	}

	/** Alt barı tek başına (nav yeniden kurulumundan sonra) Kit temasıyla yeniden stiller. */
	public static void restyleNavBar(NavBarView bar) {
		if (currentTint(bar.getContext()) == 0) return;
		styleNavBar(bar);
	}

	/**
	 * NavButtonView ikonları OLUŞTURULURKEN navBar.getTint() ile boyandığından, FermataNavBarView'in
	 * getTint() override'ı bunu çağırır: Dolphin'de temanın aksan rengini (CYAN) döndürür, böylece
	 * düğmeler daha doğarken doğru renkte olur. Dolphin değilse 0 döner → çağıran varsayılana düşer.
	 */
	public static int navTint(android.content.Context ctx) {
		return currentTint(ctx);
	}

	/**
	 * Geçerli Dolphin aksan rengini verir; context çözülemese bile Kit teması uygulanmışsa (Kit.theme
	 * >= 0, ki araç modunda her zaman öyle) onun CYAN'ını döndürür. Dolphin değilse 0.
	 */
	private static int currentTint(android.content.Context ctx) {
		try {
			MainActivityDelegate a = MainActivityDelegate.get(ctx);
			if ((a != null) && isDolphin(a)) {
				Kit.setTheme(themeIndex(a));
				return Kit.CYAN;
			}
		} catch (Throwable ignore) {
		}
		// Yedek: context'ten delegate çözülemedi (araç host bağlamı) — tema uygulanmışsa onu kullan.
		return (Kit.theme >= 0) ? Kit.CYAN : 0;
	}

	/** Tek bir nav düğmesini (eklenme anında) Kit temasıyla boyar — zamanlamadan bağımsız. */
	public static void styleNavChild(NavBarView bar, View child) {
		if (child == null) return;
		int t = currentTint(bar.getContext());
		if (t == 0) return;
		bar.setBackgroundColor(0x00000000);
		ColorStateList tint = ColorStateList.valueOf(t);
		if (child instanceof NavButtonView b) {
			ImageView icon = b.getIcon();
			if (icon != null) {
				ImageViewCompat.setImageTintList(icon, tint);
				icon.setImageTintMode(android.graphics.PorterDuff.Mode.SRC_IN);
				icon.setAlpha(1f);
			}
			styleNavText(b);
		} else {
			tintIcons(child, tint);
		}
	}

	private static void styleNavBar(NavBarView bar) {
		// Dolphin: alt menü barı TAMAMEN şeffaf (ikon arkası şeffaf) — modern görünüm; seçili öğe
		// nav_button_bg ile yuvarlak yumuşak vurgu alır, ikonlar temanın aksan rengiyle boyanır.
		bar.setBackgroundColor(0x00000000);
		ColorStateList tint = ColorStateList.valueOf(Kit.CYAN);
		for (int i = 0, n = bar.getChildCount(); i < n; i++) {
			View c = bar.getChildAt(i);
			if (c instanceof NavButtonView b) {
				ImageView icon = b.getIcon();
				if (icon != null) {
					// ImageViewCompat ile boya (AppCompatImageView düz setImageTintList'i yok sayar →
					// ikonlar varsayılan beyaz tint'te kalıyordu) ve tam opak yap (parlak "glow" his).
					ImageViewCompat.setImageTintList(icon, tint);
					icon.setImageTintMode(android.graphics.PorterDuff.Mode.SRC_IN);
					icon.setAlpha(1f);
				}
				styleNavText(b);
			} else {
				tintIcons(c, tint);
			}
		}
	}

	private static void styleNavText(ViewGroup b) {
		for (int i = 0, n = b.getChildCount(); i < n; i++) {
			if (b.getChildAt(i) instanceof TextView t) {
				t.setTextColor(Kit.TEXT);
				t.setAlpha(1f);
			}
		}
	}

	private static void tintIcons(View v, ColorStateList tint) {
		if (v instanceof ImageView i) {
			ImageViewCompat.setImageTintList(i, tint);
			i.setAlpha(1f);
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
