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

	/** "Arabam Nerede": kayıtlı park konumuna rota kurar. */
	public static void goToCar(MainActivityDelegate a) {
		double[] c = DriveTracker.get().getCarLocation();
		if (c == null) {
			a.getAssistant().say(a.getString(R.string.dd_no_car));
			return;
		}
		String label = a.getString(R.string.dd_my_car);
		if (a.getPrefs().getIntPref(MainActivityPrefs.DOLPHIN_NAVIGATION) == 1) {
			boolean ok = start(a, Uri.parse("google.navigation:q=" + c[0] + "," + c[1])) ||
					start(a, Uri.parse("geo:" + c[0] + "," + c[1] + "?q=" + c[0] + "," + c[1] +
							"(" + Uri.encode(label) + ")"));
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
		if (a.getPrefs().getIntPref(MainActivityPrefs.DOLPHIN_NAVIGATION) == 1) {
			boolean ok = (tag == null) ? openRoute(a, query) : openNearest(a, query);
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

	private static boolean openRoute(MainActivityDelegate a, String destination) {
		return start(a, Uri.parse("google.navigation:q=" + Uri.encode(destination))) ||
				start(a, Uri.parse("geo:0,0?q=" + Uri.encode(destination)));
	}

	private static boolean openNearest(MainActivityDelegate a, String query) {
		// The list of the places can't be used on the car screen: go to the best match there
		if (a.isCarActivityNotMirror()) return openRoute(a, query);
		return start(a, Uri.parse("geo:0,0?q=" + Uri.encode(query)));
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
