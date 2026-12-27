package me.aap.fermata.drive;

import android.location.Location;
import android.net.Uri;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import me.aap.fermata.R;
import me.aap.utils.app.App;
import me.aap.utils.log.Log;

/**
 * Finds a place, builds the route and follows it. Uses the free OpenStreetMap services: Nominatim
 * and Photon for the search and Valhalla for the routes.
 */
public final class Navigator implements DriveTracker.Listener {
	private static final String ROUTER = "https://valhalla1.openstreetmap.de/";
	private static final long REROUTE_INTERVAL = 15000;
	private static Navigator instance;
	private final List<Listener> listeners = new ArrayList<>();
	private final Guide guide = new Guide();
	private int request;
	private boolean busy;
	private boolean rerouted;
	@Nullable
	private Route route;
	@Nullable
	private Place place;
	private int step;
	/** 0 - nothing has been said about the step, 1 - announced, 2 - said right before the maneuver. */
	private int said;
	private int offRoute;
	private long lastReroute;

	public interface Listener {
		/** The route has been built, changed or finished. */
		void onRouteChanged();

		/** The position on the route has been changed. */
		void onRouteProgress();
	}

	public interface Callback {
		/** @param error 0 or the string resource */
		void onRoute(int error);
	}

	public static final class Place {
		public final String name;
		public final double lat;
		public final double lon;

		public Place(String name, double lat, double lon) {
			this.name = name;
			this.lat = lat;
			this.lon = lon;
		}
	}

	/** The error to be shown to the user. */
	private static final class RouteException extends IOException {
		final int msg;

		RouteException(int msg) {
			super("Failed to build the route");
			this.msg = msg;
		}
	}

	private Navigator() {
	}

	@NonNull
	public static Navigator get() {
		if (instance == null) instance = new Navigator();
		return instance;
	}

	public void addListener(Listener l) {
		if (!listeners.contains(l)) listeners.add(l);
	}

	public void removeListener(Listener l) {
		listeners.remove(l);
	}

	@Nullable
	public Route getRoute() {
		return route;
	}

	@Nullable
	public Place getPlace() {
		return place;
	}

	/** The route has been changed while driving. */
	public boolean isRerouted() {
		return rerouted;
	}

	/** The route is being built. */
	public boolean isBusy() {
		return busy;
	}

	/**
	 * @param query the address or the name of the place
	 * @param tag   the OpenStreetMap tag to look for the nearest place or null
	 */
	public void go(String query, @Nullable String tag, Callback cb) {
		int r = ++request;
		busy = true;
		DriveTracker t = DriveTracker.get();
		t.acquire(this);
		guide.start();
		notifyChanged();
		waitLocation(r, 0, query, tag, cb);
	}

	/** Navigates to a known place (coordinates), e.g. the parked car. */
	public void goPlace(Place destination, Callback cb) {
		int r = ++request;
		busy = true;
		DriveTracker t = DriveTracker.get();
		t.acquire(this);
		guide.start();
		notifyChanged();
		waitLocationPlace(r, 0, destination, cb);
	}

	private void waitLocationPlace(int r, int attempt, Place dest, Callback cb) {
		if (r != request) return;
		Location l = DriveTracker.get().getLocation();
		if (l == null) {
			if (attempt < 10) {
				App.get().getHandler()
						.postDelayed(() -> waitLocationPlace(r, attempt + 1, dest, cb), 1000);
			} else {
				failed(r, new RouteException(R.string.dd_no_gps), cb);
			}
			return;
		}
		double lat = l.getLatitude();
		double lon = l.getLongitude();
		App.get().execute(() -> load(dest, lat, lon, -1)).main().onCompletion((rt, err) -> {
			if (r != request) return;
			if (rt == null) {
				failed(r, err, cb);
				return;
			}
			place = dest;
			rerouted = false;
			setRoute(rt);
			guide.say(App.get().getString(R.string.dd_nav_start, place.name, distance(route.getLength()),
					duration(route.getRemainingSeconds())));
			cb.onRoute(0);
		});
	}

	private void waitLocation(int r, int attempt, String query, @Nullable String tag, Callback cb) {
		if (r != request) return;
		Location l = DriveTracker.get().getLocation();
		if (l == null) {
			if (attempt < 10) {
				App.get().getHandler()
						.postDelayed(() -> waitLocation(r, attempt + 1, query, tag, cb), 1000);
			} else {
				failed(r, new RouteException(R.string.dd_no_gps), cb);
			}
			return;
		}

		double lat = l.getLatitude();
		double lon = l.getLongitude();
		App.get().execute(() -> {
			Place p = (tag == null) ? find(query, lat, lon) : findNearest(tag, query, lat, lon);
			return new Object[]{p, load(p, lat, lon, -1)};
		}).main().onCompletion((o, err) -> {
			if (r != request) return;
			if (o == null) {
				failed(r, err, cb);
				return;
			}
			place = (Place) o[0];
			rerouted = false;
			setRoute((Route) o[1]);
			guide.say(App.get().getString(R.string.dd_nav_start, place.name, distance(route.getLength()),
					duration(route.getRemainingSeconds())));
			cb.onRoute(0);
		});
	}

	private void failed(int r, @Nullable Throwable err, Callback cb) {
		if (r != request) return;
		if (err != null) Log.w(err, "Failed to build the route");
		busy = false;
		if (route == null) release();
		notifyChanged();
		cb.onRoute((err instanceof RouteException e) ? e.msg : R.string.dd_nav_network);
	}

	private void setRoute(Route r) {
		route = r;
		busy = false;
		step = -1;
		said = 0;
		offRoute = 0;
		lastReroute = SystemClock.elapsedRealtime();
		DriveTracker t = DriveTracker.get();
		t.addListener(this);
		Location l = t.getLocation();
		if (l != null) r.update(l.getLatitude(), l.getLongitude());
		notifyChanged();
		loadLimits(r);
	}

	public void stop() {
		request++;
		busy = false;
		route = null;
		place = null;
		release();
		notifyChanged();
	}

	private void release() {
		guide.stop();
		DriveTracker t = DriveTracker.get();
		t.removeListener(this);
		t.release(this);
	}

	@Override
	public void onDriveChanged(DriveTracker t) {
		Route r = route;
		Location l = t.getLocation();
		if ((r == null) || (l == null)) return;
		double d = r.update(l.getLatitude(), l.getLongitude());
		float accuracy = l.hasAccuracy() ? l.getAccuracy() : 20;

		if (d > Math.max(40, accuracy * 1.5f)) {
			if (t.getSpeed() > 5) offRoute++;
			if (offRoute >= 3) reroute(t, l);
		} else {
			offRoute = 0;
			announce(r, t.getSpeed() / 3.6);
		}

		if (route != null) for (Listener i : new ArrayList<>(listeners)) i.onRouteProgress();
	}

	private void announce(Route r, double speed) {
		int n = r.getNextStep();
		double d = r.getDistanceTo(n);
		Route.Step s = r.steps.get(n);

		if (s.isDestination() && (r.getRemaining() < 30)) {
			guide.say(App.get().getString(R.string.dd_nav_arrived));
			route = null;
			place = null;
			// Let the last message be spoken
			int q = ++request;
			App.get().getHandler().postDelayed(() -> {
				if ((q == request) && (route == null) && !busy) release();
			}, 8000);
			notifyChanged();
			return;
		}

		if (n != step) {
			step = n;
			said = 0;
		}

		double near = Math.max(35, speed * 6);
		double far = Math.max(250, speed * 25);
		if ((said < 2) && (d <= near)) {
			said = 2;
			guide.say(s.text);
		} else if ((said == 0) && (d <= far)) {
			said = 1;
			// The next message would be too close
			if (d > near * 1.8) {
				guide.say(App.get().getString(R.string.dd_nav_in, spokenDistance(d), s.alert));
			}
		}
	}

	private void reroute(DriveTracker t, Location l) {
		long now = SystemClock.elapsedRealtime();
		Place p = place;
		if (busy || (p == null) || ((now - lastReroute) < REROUTE_INTERVAL)) return;
		lastReroute = now;
		busy = true;
		int r = ++request;
		double lat = l.getLatitude();
		double lon = l.getLongitude();
		int heading = Math.round(t.getBearing());
		App.get().execute(() -> load(p, lat, lon, heading)).main().onCompletion((n, err) -> {
			if (r != request) return;
			busy = false;
			if (n != null) {
				rerouted = true;
				Log.i("The route has been rebuilt: ", Math.round(n.getLength()), " m");
				setRoute(n);
			} else if (err != null) Log.w(err, "Failed to rebuild the route");
		});
	}

	private void loadLimits(Route r) {
		// The service doesn't accept long traces
		if (r.getLength() > 190000) return;
		App.get().execute(() -> {
			JSONObject q = new JSONObject().put("encoded_polyline", r.shape).put("shape_match", "edge_walk")
					.put("costing", "auto").put("filters", new JSONObject().put("action", "include")
							.put("attributes", new JSONArray().put("edge.speed_limit")
									.put("edge.begin_shape_index").put("edge.end_shape_index")));
			return new JSONObject(request(ROUTER + "trace_attributes", q.toString())).getJSONArray("edges");
		}).main().onCompletion((a, err) -> {
			if (a == null) {
				if (err != null) Log.w(err, "Failed to load the speed limits");
				return;
			}
			for (int i = 0; i < a.length(); i++) {
				JSONObject e = a.optJSONObject(i);
				int limit = (e == null) ? 0 : e.optInt("speed_limit", 0);
				if ((limit > 0) && (limit <= 150)) {
					r.setLimit(e.optInt("begin_shape_index"), e.optInt("end_shape_index"), limit);
				}
			}
		});
	}

	private static Place find(String query, double lat, double lon) throws Exception {
		String lang = Locale.getDefault().getLanguage();
		String url = String.format(Locale.US, "https://nominatim.openstreetmap.org/search?format=jsonv2" +
						"&limit=1&accept-language=%s&viewbox=%.1f,%.1f,%.1f,%.1f&q=", lang, lon - 0.6, lat + 0.5,
				lon + 0.6, lat - 0.5) + Uri.encode(query);
		IOException failed = null;
		try {
			JSONArray a = new JSONArray(request(url, null));
			if (a.length() > 0) {
				JSONObject o = a.getJSONObject(0);
				String name = o.optString("name");
				if (name.isEmpty()) name = query;
				return new Place(name, o.getDouble("lat"), o.getDouble("lon"));
			}
		} catch (IOException ex) {
			Log.w(ex, "The address search failed");
			failed = ex;
		}
		Place p = photon(String.format(Locale.US,
				"https://photon.komoot.io/api/?limit=1&lat=%.2f&lon=%.2f&q=", lat, lon) + Uri.encode(query),
				query);
		if (p != null) return p;
		throw (failed != null) ? failed : new RouteException(R.string.dd_nav_not_found);
	}

	private static Place findNearest(String tag, String name, double lat, double lon) throws Exception {
		Place p = photon(String.format(Locale.US, "https://photon.komoot.io/reverse?limit=1&radius=30" +
				"&lat=%.4f&lon=%.4f&osm_tag=", lat, lon) + Uri.encode(tag), name);
		if (p == null) throw new RouteException(R.string.dd_nav_not_found);
		return p;
	}

	@Nullable
	private static Place photon(String url, String defaultName) throws Exception {
		JSONArray a = new JSONObject(request(url, null)).getJSONArray("features");
		if (a.length() == 0) return null;
		JSONObject o = a.getJSONObject(0);
		JSONArray c = o.getJSONObject("geometry").getJSONArray("coordinates");
		return new Place(o.getJSONObject("properties").optString("name", defaultName), c.getDouble(1),
				c.getDouble(0));
	}

	private static Route load(Place p, double lat, double lon, int heading) throws Exception {
		JSONObject from = new JSONObject().put("lat", lat).put("lon", lon);
		if (heading >= 0) from.put("heading", heading % 360).put("heading_tolerance", 60);
		String lang = Locale.getDefault().toLanguageTag();
		if (lang.startsWith("tr")) lang = "tr-TR";
		JSONObject q = new JSONObject().put("locations", new JSONArray().put(from)
						.put(new JSONObject().put("lat", p.lat).put("lon", p.lon))).put("costing", "auto")
				.put("units", "kilometers").put("language", lang);
		String resp;
		try {
			resp = request(ROUTER + "route", q.toString());
		} catch (FileNotFoundException ex) {
			// No road
			throw new RouteException(R.string.dd_nav_no_route);
		}
		JSONObject leg = new JSONObject(resp).getJSONObject("trip").getJSONArray("legs").getJSONObject(0);
		JSONArray m = leg.getJSONArray("maneuvers");
		List<Route.Step> steps = new ArrayList<>(m.length());
		for (int i = 0; i < m.length(); i++) {
			JSONObject o = m.getJSONObject(i);
			JSONArray names = o.optJSONArray("street_names");
			String text = o.getString("instruction");
			steps.add(new Route.Step(o.getInt("type"), o.getInt("begin_shape_index"), o.getDouble("time"),
					o.optInt("roundabout_exit_count"), (names == null) ? "" : names.optString(0), text,
					o.optString("verbal_transition_alert_instruction", text)));
		}
		return new Route(leg.getString("shape"), steps);
	}

	private static String request(String url, @Nullable String body) throws IOException {
		HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
		c.setConnectTimeout(10000);
		c.setReadTimeout(15000);
		c.setRequestProperty("User-Agent", "DolphinCar/1");
		try {
			if (body != null) {
				c.setDoOutput(true);
				c.setRequestProperty("Content-Type", "application/json");
				c.getOutputStream().write(body.getBytes(StandardCharsets.UTF_8));
			}
			int code = c.getResponseCode();
			if (code == 400 || code == 404) throw new FileNotFoundException("HTTP " + code);
			if (code != 200) throw new IOException("HTTP " + code);
			try (InputStream in = c.getInputStream()) {
				ByteArrayOutputStream out = new ByteArrayOutputStream();
				byte[] buf = new byte[8192];
				for (int i = in.read(buf); i > 0; i = in.read(buf)) out.write(buf, 0, i);
				return out.toString("UTF-8");
			}
		} finally {
			c.disconnect();
		}
	}

	/** Rounded, for the screen. */
	public static String distance(double m) {
		if (m < 1000) return (Math.round(m / 10) * 10) + " m";
		return String.format(Locale.getDefault(), (m < 100000) ? "%.1f km" : "%.0f km", m / 1000);
	}

	private static String spokenDistance(double m) {
		if (m < 950) {
			return App.get().getString(R.string.dd_nav_meters, Math.max(50, Math.round(m / 50) * 50));
		}
		double km = Math.round(m / 500) / 2.0;
		String s = (km == Math.rint(km)) ? String.valueOf((int) km) :
				String.format(Locale.getDefault(), "%.1f", km);
		return App.get().getString(R.string.dd_nav_km, s);
	}

	public static String duration(double seconds) {
		int m = (int) Math.max(1, Math.round(seconds / 60));
		return (m < 60) ? App.get().getString(R.string.dd_min, m) :
				App.get().getString(R.string.dd_hour_min, m / 60, m % 60);
	}

	private void notifyChanged() {
		for (Listener l : new ArrayList<>(listeners)) l.onRouteChanged();
	}
}
