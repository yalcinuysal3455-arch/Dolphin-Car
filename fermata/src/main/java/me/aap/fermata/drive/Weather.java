package me.aap.fermata.drive;

import android.location.Location;
import android.os.SystemClock;

import androidx.annotation.Nullable;

import org.json.JSONObject;

import java.io.ByteArrayOutputStream;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.util.Locale;

import me.aap.utils.app.App;
import me.aap.utils.log.Log;

/** The current weather from open-meteo.com. Only a rounded location (~1 km) is sent. */
public class Weather {
	private static final long TTL = 20 * 60 * 1000L;
	private static final long RETRY = 60 * 1000L;
	private static Weather current;
	private static long nextUpdate;
	private static boolean loading;
	public final int temperature;
	public final int code;
	public final boolean day;
	public final int apparent;
	public final int humidity;
	public final int wind;
	/** Günlük tahmin (bugünden itibaren): en yüksek/en düşük sıcaklık ve hava kodu. */
	public final int[] dayMax;
	public final int[] dayMin;
	public final int[] dayCode;

	private Weather(int temperature, int code, boolean day, int apparent, int humidity, int wind,
									int[] dayMax, int[] dayMin, int[] dayCode) {
		this.temperature = temperature;
		this.code = code;
		this.day = day;
		this.apparent = apparent;
		this.humidity = humidity;
		this.wind = wind;
		this.dayMax = dayMax;
		this.dayMin = dayMin;
		this.dayCode = dayCode;
	}

	/** Returns the last known weather and refreshes it in background, if required. */
	@Nullable
	public static Weather get() {
		Location l = DriveTracker.get().getLocation();
		if ((l != null) && !loading && (SystemClock.elapsedRealtime() >= nextUpdate)) {
			loading = true;
			double lat = l.getLatitude();
			double lon = l.getLongitude();
			App.get().execute(() -> load(lat, lon)).main().onCompletion((w, err) -> {
				loading = false;
				if (w != null) current = w;
				else if (err != null) Log.w(err, "Failed to load weather");
				nextUpdate = SystemClock.elapsedRealtime() + ((w != null) ? TTL : RETRY);
			});
		}
		return current;
	}

	private static Weather load(double lat, double lon) throws Exception {
		URL url = new URL(String.format(Locale.US, "https://api.open-meteo.com/v1/forecast?" +
				"latitude=%.2f&longitude=%.2f&current=temperature_2m,weather_code,is_day," +
				"apparent_temperature,relative_humidity_2m,wind_speed_10m&" +
				"daily=weather_code,temperature_2m_max,temperature_2m_min&forecast_days=4&timezone=auto",
				lat, lon));
		HttpURLConnection c = (HttpURLConnection) url.openConnection();
		c.setConnectTimeout(10000);
		c.setReadTimeout(10000);
		try (InputStream in = c.getInputStream()) {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buf = new byte[4096];
			for (int i = in.read(buf); i > 0; i = in.read(buf)) out.write(buf, 0, i);
			JSONObject root = new JSONObject(out.toString("UTF-8"));
			JSONObject o = root.getJSONObject("current");
			int[] dMax = new int[0], dMin = new int[0], dCode = new int[0];
			JSONObject daily = root.optJSONObject("daily");
			if (daily != null) {
				org.json.JSONArray am = daily.optJSONArray("temperature_2m_max");
				org.json.JSONArray an = daily.optJSONArray("temperature_2m_min");
				org.json.JSONArray ac = daily.optJSONArray("weather_code");
				if ((am != null) && (an != null) && (ac != null)) {
					int n = Math.min(am.length(), Math.min(an.length(), ac.length()));
					dMax = new int[n];
					dMin = new int[n];
					dCode = new int[n];
					for (int i = 0; i < n; i++) {
						dMax[i] = (int) Math.round(am.getDouble(i));
						dMin[i] = (int) Math.round(an.getDouble(i));
						dCode[i] = ac.getInt(i);
					}
				}
			}
			return new Weather((int) Math.round(o.getDouble("temperature_2m")),
					o.getInt("weather_code"), o.optInt("is_day", 1) == 1,
					(int) Math.round(o.optDouble("apparent_temperature", o.getDouble("temperature_2m"))),
					(int) Math.round(o.optDouble("relative_humidity_2m", 0)),
					(int) Math.round(o.optDouble("wind_speed_10m", 0)),
					dMax, dMin, dCode);
		} finally {
			c.disconnect();
		}
	}

	public String getIcon() {
		return iconFor(code, day);
	}

	public static String iconFor(int code, boolean day) {
		if (code == 0) return day ? "☀️" : "🌙";
		if (code <= 2) return day ? "⛅" : "☁️";
		if (code == 3) return "☁️";
		if (code <= 48) return "🌫️";
		if (code <= 67) return "🌧️";
		if (code <= 77) return "🌨️";
		if (code <= 82) return "🌧️";
		if (code <= 86) return "🌨️";
		return "⛈️";
	}

	/** Index of the description in R.array.dd_weather. */
	public int getDescription() {
		return descriptionFor(code);
	}

	public static int descriptionFor(int code) {
		if (code <= 1) return 0;
		if (code <= 3) return 1;
		if (code <= 48) return 2;
		if ((code >= 71 && code <= 77) || code == 85 || code == 86) return 4;
		if (code >= 95) return 5;
		return 3;
	}
}
