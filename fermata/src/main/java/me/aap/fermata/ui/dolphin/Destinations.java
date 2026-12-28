package me.aap.fermata.ui.dolphin;

import static android.content.Intent.FLAG_ACTIVITY_NEW_TASK;

import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.location.Address;
import android.location.Geocoder;
import android.location.Location;
import android.net.Uri;

import androidx.annotation.Nullable;

import java.util.List;
import java.util.Locale;

import me.aap.fermata.R;
import me.aap.fermata.drive.DriveTracker;
import me.aap.fermata.drive.Navigator;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.activity.MainActivityPrefs;
import me.aap.utils.app.App;
import me.aap.utils.log.Log;
import me.aap.utils.ui.UiUtils;

/** Starts the navigation on the driving screen or in the installed navigation app. */
public final class Destinations {
	private static final String HOME = "home_address";
	private static final String WORK = "work_address";
	private static final String[][] TAGS = {
			{"amenity:charging_station", "şarj", "charging"},
			{"amenity:fuel", "benzin", "petrol", "yakıt", "mazot", "lpg", "fuel", "gas station"},
			{"amenity:car_wash", "yıkama", "car wash"},
			{"amenity:parking", "otopark", "park yeri", "parking"},
			{"amenity:cafe", "kafe", "kahve", "cafe", "coffee"},
			{"amenity:restaurant", "restoran", "lokanta", "yemek", "restaurant"},
			{"amenity:pharmacy", "eczane", "pharmacy"},
			{"amenity:hospital", "hastane", "hospital"},
			{"amenity:police", "polis", "karakol", "police"},
			{"amenity:atm", "atm", "bankamatik"},
			{"amenity:toilets", "tuvalet", "toilet"},
			{"highway:services", "dinlenme tesisi", "mola yeri", "rest area"},
			{"shop:tyres", "lastik", "tyre"},
			{"shop:car_repair", "tamirci", "oto servis", "oto sanayi", "car repair"},
			{"shop:supermarket", "market"},
			{"tourism:hotel", "otel", "hotel"},
	};

	private Destinations() {
	}

	private static SharedPreferences prefs(Context ctx) {
		return ctx.getApplicationContext().getSharedPreferences("drive", Context.MODE_PRIVATE);
	}

	public static String getAddress(Context ctx, boolean home) {
		return prefs(ctx).getString(home ? HOME : WORK, "");
	}

	public static void setAddress(Context ctx, boolean home, String address) {
		prefs(ctx).edit().putString(home ? HOME : WORK, address.trim()).apply();
	}

	/** Navigates to the saved address or offers to set it. */
	static void goSaved(MainActivityDelegate a, boolean home) {
		String addr = getAddress(a.getContext(), home);
		if (addr.isEmpty()) menu(a, home);
		else navigate(a, addr);
	}

	/** Ev/İş için: adres gir veya mevcut konumu kullan seçenekleri. */
	static void menu(MainActivityDelegate a, boolean home) {
		a.getContextMenu().show(b -> {
			b.setTitle(a.getString(home ? R.string.dd_home_address : R.string.dd_work_address));
			b.addItem(UiUtils.getArrayItemId(0), a.getString(R.string.dd_enter_address))
					.setHandler(m -> {
						edit(a, home);
						return true;
					});
			b.addItem(UiUtils.getArrayItemId(1), a.getString(R.string.dd_use_current))
					.setHandler(m -> {
						useCurrentLocation(a, home);
						return true;
					});
		});
	}

	static void edit(MainActivityDelegate a, boolean home) {
		Context ctx = a.getContext();
		UiUtils.queryText(ctx, home ? R.string.dd_home_address : R.string.dd_work_address,
				home ? R.drawable.dd_home : R.drawable.dd_work, getAddress(ctx, home)).onSuccess(s -> {
			if (s != null) setAddress(ctx, home, s);
		});
	}

	/** Mevcut GPS konumunu Ev/İş adresi olarak kaydeder (adrese çevirip saklar). */
	static void useCurrentLocation(MainActivityDelegate a, boolean home) {
		Context ctx = a.getContext();
		Location l = DriveTracker.get().getLocation();
		if (l == null) {
			a.getAssistant().say(ctx.getString(R.string.dd_no_gps));
			return;
		}
		double lat = l.getLatitude();
		double lon = l.getLongitude();
		App.get().execute(() -> {
			try {
				Geocoder g = new Geocoder(ctx, Locale.getDefault());
				List<Address> list = g.getFromLocation(lat, lon, 1);
				if ((list != null) && !list.isEmpty()) {
					Address ad = list.get(0);
					if (ad.getMaxAddressLineIndex() >= 0) {
						String line = ad.getAddressLine(0);
						if ((line != null) && !line.isEmpty()) return line;
					}
				}
			} catch (Exception ex) {
				Log.w(ex, "Reverse geocoding failed");
			}
			return String.format(Locale.US, "%.5f, %.5f", lat, lon);
		}).main().onSuccess(addr -> {
			setAddress(ctx, home, addr);
			a.getAssistant().show(ctx.getString(R.string.dd_loc_saved, addr));
		});
	}

	/** Seçili harita sağlayıcısı: 0 - Dolphin (uygulama içi), 1 - Google, 2 - Yandex, 3 - Waze. */
	private static int provider(MainActivityDelegate a) {
		return a.getPrefs().getIntPref(MainActivityPrefs.DOLPHIN_NAVIGATION);
	}

	/** "Harita" kartı: seçili harita uygulamasını (varsa mevcut konumla) açar. */
	public static void openMap(MainActivityDelegate a) {
		int p = provider(a);
		// p==0: uygulama içi Dolphin haritası (Sürüş kartıyla aynı). p>=1: telefondaki gibi seçili dış
		// uygulamayı AÇ (Google/Yandex/Waze) — araçta da. Navigasyon niyetleri araçta çalıştığından
		// uygulamayı doğrudan başlatıcı intent'iyle açıyoruz; mevcut konum varsa haritada o noktayı gösterir.
		if (p == 0) {
			a.showFragment(R.id.drive_fragment);
			return;
		}
		Location l = DriveTracker.get().getLocation();
		// Araçta (Android Auto) başlatıcı (launcher) intent'i ekrana YANSIMIYOR — uygulama telefonda
		// açılıyor, DHU/araç ekranında hiçbir şey görünmüyor. Bu yüzden araçta startApp'i atlayıp doğrudan
		// AA'nın projekte ettiği ACTION_VIEW (geo:/navi/scheme) niyetini kullanıyoruz. Telefonda ise eskisi
		// gibi uygulamayı başlatıcı intent'iyle tam açıyoruz.
		boolean car = a.isCarActivityNotMirror();
		boolean ok;
		switch (p) {
			case 2:
				ok = (!car && startApp(a, "ru.yandex.yandexmaps")) || start(a, Uri.parse("yandexmaps://")) ||
						(!car && start(a, Uri.parse("https://yandex.com/maps/")));
				break;
			case 3:
				ok = (!car && startApp(a, "com.waze")) || start(a, Uri.parse("waze://")) ||
						(!car && start(a, Uri.parse("https://waze.com/ul")));
				break;
			default:
				String g = (l != null) ? ("geo:" + l.getLatitude() + "," + l.getLongitude() + "?q=" +
						l.getLatitude() + "," + l.getLongitude()) : null;
				ok = (!car && startApp(a, "com.google.android.apps.maps")) ||
						((g != null) && start(a, Uri.parse(g))) ||
						(!car && start(a, Uri.parse("https://maps.google.com/")));
		}
		// Hiçbiri açılamadıysa en azından uygulama içi haritayı göster.
		if (!ok) a.showFragment(R.id.drive_fragment);
	}

	/** Bir uygulamayı başlatıcı intent'iyle açar (telefon ikonuna basar gibi); yoksa false. */
	private static boolean startApp(MainActivityDelegate a, String pkg) {
		try {
			Intent i = a.getContext().getPackageManager().getLaunchIntentForPackage(pkg);
			if (i == null) return false;
			i.addFlags(FLAG_ACTIVITY_NEW_TASK);
			Context ctx = a.isCarActivityNotMirror() ? a.getContext().getApplicationContext() :
					a.getContext();
			ctx.startActivity(i);
			return true;
		} catch (Exception ex) {
			Log.w(ex, "Failed to launch " + pkg);
			return false;
		}
	}

	/** "Arabam Nerede": kayıtlı park konumuna rota kurar. */
	public static void goToCar(MainActivityDelegate a) {
		double[] c = DriveTracker.get().getCarLocation();
		if (c == null) {
			a.getAssistant().say(a.getString(R.string.dd_no_car));
			return;
		}
		String label = a.getString(R.string.dd_my_car);
		int p = provider(a);
		if (p >= 1) {
			String ll = c[0] + "," + c[1];
			boolean ok;
			switch (p) {
				case 2:
					ok = start(a, Uri.parse("yandexnavi://build_route_on_map?lat_to=" + c[0] +
							"&lon_to=" + c[1])) ||
							start(a, Uri.parse("https://yandex.com/maps/?rtext=~" + ll + "&rtt=auto"));
					break;
				case 3:
					ok = start(a, Uri.parse("waze://?ll=" + ll + "&navigate=yes")) ||
							start(a, Uri.parse("https://waze.com/ul?ll=" + ll + "&navigate=yes"));
					break;
				default:
					ok = start(a, Uri.parse("google.navigation:q=" + ll)) ||
							start(a, Uri.parse("geo:" + ll + "?q=" + ll + "(" + Uri.encode(label) + ")"));
			}
			if (ok) a.getAssistant().show(a.getString(R.string.dd_a_nav, label));
			else a.getAssistant().say(a.getString(R.string.dd_a_nav_failed));
			return;
		}
		a.showFragment(R.id.drive_fragment);
		Navigator.get().goPlace(new Navigator.Place(label, c[0], c[1]), err -> {
			if (err != 0) a.getAssistant().say(a.getString(err));
		});
	}

	/** Asks for the destination. */
	static void ask(MainActivityDelegate a) {
		UiUtils.queryText(a.getContext(), R.string.dd_nav_where, R.drawable.dd_search, "").onSuccess(s -> {
			if ((s != null) && !s.trim().isEmpty()) navigate(a, s.trim());
		});
	}

	public static void navigate(MainActivityDelegate a, String destination) {
		go(a, destination, null);
	}

	public static void nearest(MainActivityDelegate a, String query) {
		go(a, query, tag(query));
	}

	private static void go(MainActivityDelegate a, String query, @Nullable String tag) {
		int p = provider(a);
		if (p >= 1) {
			boolean ok = (tag == null) ? openRoute(a, query, p) : openNearest(a, query, p);
			if (ok) a.getAssistant().show(a.getString(R.string.dd_a_nav, query));
			else a.getAssistant().say(a.getString(R.string.dd_a_nav_failed));
			return;
		}
		a.showFragment(R.id.drive_fragment);
		Navigator.get().go(query, tag, err -> {
			if (err != 0) a.getAssistant().say(a.getString(err));
		});
	}

	/** The OpenStreetMap tag of the place or null. */
	@Nullable
	static String tag(String query) {
		String q = query.toLowerCase(new Locale("tr", "TR"));
		for (String[] t : TAGS) {
			for (int i = 1; i < t.length; i++) if (q.contains(t[i])) return t[0];
		}
		return null;
	}

	private static boolean openRoute(MainActivityDelegate a, String destination, int p) {
		String e = Uri.encode(destination);
		switch (p) {
			case 2:
				return start(a, Uri.parse("yandexnavi://map_search?text=" + e)) ||
						start(a, Uri.parse("https://yandex.com/maps/?text=" + e + "&rtt=auto"));
			case 3:
				return start(a, Uri.parse("waze://?q=" + e + "&navigate=yes")) ||
						start(a, Uri.parse("https://waze.com/ul?q=" + e + "&navigate=yes"));
			default:
				return start(a, Uri.parse("google.navigation:q=" + e)) ||
						start(a, Uri.parse("geo:0,0?q=" + e));
		}
	}

	private static boolean openNearest(MainActivityDelegate a, String query, int p) {
		// The list of the places can't be used on the car screen: go to the best match there
		if (a.isCarActivityNotMirror()) return openRoute(a, query, p);
		String e = Uri.encode(query);
		switch (p) {
			case 2:
				return start(a, Uri.parse("yandexnavi://map_search?text=" + e)) ||
						start(a, Uri.parse("https://yandex.com/maps/?text=" + e));
			case 3:
				return start(a, Uri.parse("waze://?q=" + e)) ||
						start(a, Uri.parse("https://waze.com/ul?q=" + e));
			default:
				return start(a, Uri.parse("geo:0,0?q=" + e));
		}
	}

	private static boolean start(MainActivityDelegate a, Uri uri) {
		Intent i = new Intent(Intent.ACTION_VIEW, uri).addFlags(FLAG_ACTIVITY_NEW_TASK);
		// In the car the navigation started on the phone is projected by Android Auto
		Context ctx = a.isCarActivityNotMirror() ? a.getContext().getApplicationContext() :
				a.getContext();
		try {
			ctx.startActivity(i);
			return true;
		} catch (Exception ex) {
			Log.w(ex, "Failed to start navigation");
			return false;
		}
	}
}
