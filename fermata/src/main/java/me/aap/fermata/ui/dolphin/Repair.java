package me.aap.fermata.ui.dolphin;

import static android.content.pm.PackageManager.PERMISSION_GRANTED;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;

import androidx.core.content.ContextCompat;

import me.aap.fermata.R;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.utils.ui.UiUtils;

/**
 * Onarım menüsü: önce sistem izinleri (durum + ilgili sistem ayarına götürür),
 * sonra uygulama izinleri, sonunda tüm izinleri iste + uygulamayı yeniden başlat.
 * Hem ana ekrandan hem Ayarlar > Arayüz'den çağrılabilsin diye ayrı sınıf.
 */
public final class Repair {
	private Repair() {}

	public static void open(MainActivityDelegate a) {
		Context ctx = a.getContext();
		a.getContextMenu().show(b -> {
			b.setTitle(ctx.getString(R.string.dd_repair));
			int id = 0;

			// --- Sistem izinleri (önde) ---
			b.addItem(UiUtils.getArrayItemId(id++), ctx.getString(R.string.dd_rep_acc))
					.setChecked(accessibilityOn(ctx)).setHandler(m -> {
						openSys(a, Settings.ACTION_ACCESSIBILITY_SETTINGS, false);
						return true;
					});
			b.addItem(UiUtils.getArrayItemId(id++), ctx.getString(R.string.dd_rep_overlay))
					.setChecked(Settings.canDrawOverlays(ctx)).setHandler(m -> {
						openSys(a, Settings.ACTION_MANAGE_OVERLAY_PERMISSION, true);
						return true;
					});
			PowerManager pm = (PowerManager) ctx.getSystemService(Context.POWER_SERVICE);
			boolean batt = (pm != null) && pm.isIgnoringBatteryOptimizations(ctx.getPackageName());
			b.addItem(UiUtils.getArrayItemId(id++), ctx.getString(R.string.dd_rep_battery))
					.setChecked(batt).setHandler(m -> {
						openSys(a, Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, false);
						return true;
					});
			b.addItem(UiUtils.getArrayItemId(id++), ctx.getString(R.string.dd_rep_write))
					.setChecked(Settings.System.canWrite(ctx)).setHandler(m -> {
						openSys(a, Settings.ACTION_MANAGE_WRITE_SETTINGS, true);
						return true;
					});

			// --- Uygulama izinleri ---
			b.addItem(UiUtils.getArrayItemId(id++), ctx.getString(R.string.dd_rep_loc))
					.setChecked(granted(ctx, Manifest.permission.ACCESS_FINE_LOCATION)).setHandler(m -> {
						a.getAppActivity().checkPermissions(Manifest.permission.ACCESS_COARSE_LOCATION,
								Manifest.permission.ACCESS_FINE_LOCATION);
						return true;
					});
			b.addItem(UiUtils.getArrayItemId(id++), ctx.getString(R.string.dd_rep_mic))
					.setChecked(granted(ctx, Manifest.permission.RECORD_AUDIO)).setHandler(m -> {
						a.getAppActivity().checkPermissions(Manifest.permission.RECORD_AUDIO);
						return true;
					});
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
				b.addItem(UiUtils.getArrayItemId(id++), ctx.getString(R.string.dd_rep_notif))
						.setChecked(granted(ctx, Manifest.permission.POST_NOTIFICATIONS)).setHandler(m -> {
							a.getAppActivity().checkPermissions(Manifest.permission.POST_NOTIFICATIONS);
							return true;
						});
			}
			b.addItem(UiUtils.getArrayItemId(id++), ctx.getString(R.string.dd_rep_all)).setHandler(m -> {
				a.getAppActivity().checkPermissions(Manifest.permission.RECORD_AUDIO,
						Manifest.permission.ACCESS_COARSE_LOCATION, Manifest.permission.ACCESS_FINE_LOCATION);
				return true;
			});

			// --- Onarım ---
			b.addItem(UiUtils.getArrayItemId(id), ctx.getString(R.string.dd_rep_restart)).setHandler(m -> {
				restartApp(a);
				return true;
			});
		});
	}

	private static boolean granted(Context c, String p) {
		return ContextCompat.checkSelfPermission(c, p) == PERMISSION_GRANTED;
	}

	private static boolean accessibilityOn(Context c) {
		try {
			String s = Settings.Secure.getString(c.getContentResolver(),
					Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES);
			return (s != null) && s.contains(c.getPackageName());
		} catch (Throwable t) {
			return false;
		}
	}

	private static void openSys(MainActivityDelegate a, String action, boolean pkg) {
		Context ctx = a.getContext();
		try {
			Intent i = new Intent(action);
			if (pkg) i.setData(Uri.parse("package:" + ctx.getPackageName()));
			i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
			ctx.startActivity(i);
		} catch (Throwable t) {
			try {
				Intent i = new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS);
				i.setData(Uri.parse("package:" + ctx.getPackageName()));
				i.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
				ctx.startActivity(i);
			} catch (Throwable ignore) {}
		}
	}

	private static void restartApp(MainActivityDelegate a) {
		Context ctx = a.getContext();
		try {
			Intent i = ctx.getPackageManager().getLaunchIntentForPackage(ctx.getPackageName());
			if (i == null) {
				a.showFragment(R.id.home_fragment);
				return;
			}
			i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TASK | Intent.FLAG_ACTIVITY_NEW_TASK
					| Intent.FLAG_ACTIVITY_CLEAR_TOP);
			ctx.startActivity(i);
			Runtime.getRuntime().exit(0);
		} catch (Throwable t) {
			a.showFragment(R.id.home_fragment);
		}
	}
}
