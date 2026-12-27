package me.aap.fermata.drive;

import static android.content.pm.PackageManager.PERMISSION_GRANTED;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.location.Location;
import android.location.LocationListener;
import android.location.LocationManager;
import android.os.Build;
import android.os.Bundle;
import android.os.Looper;
import android.os.SystemClock;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

import me.aap.utils.app.App;
import me.aap.utils.log.Log;

/**
 * Tracks the vehicle speed and the trip statistics using the phone's GPS. All methods must be
 * called on the main thread.
 */
public class DriveTracker implements LocationListener {
	/** A new trip starts if the car has not been moving for this time. */
	private static final long TRIP_GAP = 60 * 60 * 1000L;
	private static final long SIGNAL_TIMEOUT = 6000;
	private static final float MAX_ACCURACY = 40;
	private static final float MIN_SPEED = 1f;
	@SuppressLint("StaticFieldLeak")
	private static DriveTracker instance;
	private final Context ctx;
	private final SharedPreferences prefs;
	private final List<Listener> listeners = new ArrayList<>();
	private final List<Object> users = new ArrayList<>();
	private boolean started;
	@Nullable
	private Location last;
	@Nullable
	private Location lastCounted;
	private long lastFixTime;
	private long lastGpsTime;
	private long lastSaveTime;
	private long lastCarSaveTime;
	private float bearing;
	private float speed;

	private double distance;
	private long movingTime;
	private long tripStamp;
	private float maxSpeed;

	public interface Listener {
		void onDriveChanged(DriveTracker t);
	}

	private DriveTracker(Context ctx) {
		this.ctx = ctx;
		prefs = ctx.getSharedPreferences("drive", Context.MODE_PRIVATE);
		tripStamp = prefs.getLong("stamp", 0);
		distance = prefs.getFloat("distance", 0);
		movingTime = prefs.getLong("time", 0);
		maxSpeed = prefs.getFloat("max", 0);
	}

	@NonNull
	public static DriveTracker get() {
		if (instance == null) instance = new DriveTracker(App.get());
		return instance;
	}

	public static boolean hasPermission(Context ctx) {
		return ContextCompat.checkSelfPermission(ctx, Manifest.permission.ACCESS_FINE_LOCATION) ==
				PERMISSION_GRANTED;
	}

	/** Keeps the tracker running until the same user is passed to {@link #release(Object)}. */
	public void acquire(Object user) {
		if (!users.contains(user)) users.add(user);
		start();
	}

	public void release(Object user) {
		users.remove(user);
		if (users.isEmpty()) stop();
	}

	public void addListener(Listener l) {
		if (!listeners.contains(l)) listeners.add(l);
	}

	public void removeListener(Listener l) {
		listeners.remove(l);
	}

	@SuppressLint("MissingPermission")
	private void start() {
		if (started || !hasPermission(ctx)) return;
		LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
		if (lm == null) return;

		try {
			// Not startForegroundService(): the app would crash if the location type is not allowed
			ctx.startService(new Intent(ctx, DriveService.class));
		} catch (Exception ex) {
			// The location is still available while the app is on the car or the phone screen
			Log.w(ex, "Failed to start the drive service");
		}

		try {
			if (last == null) last = lastKnown(lm);
			if (!lm.getAllProviders().contains(LocationManager.GPS_PROVIDER)) return;
			lm.requestLocationUpdates(LocationManager.GPS_PROVIDER, 1000, 0, this,
					Looper.getMainLooper());
			started = true;
			// Less accurate, but available indoors and when the GPS signal is weak
			if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) &&
					lm.getAllProviders().contains(LocationManager.FUSED_PROVIDER)) {
				lm.requestLocationUpdates(LocationManager.FUSED_PROVIDER, 1000, 0, this,
						Looper.getMainLooper());
			}
		} catch (Exception ex) {
			Log.e(ex, "Failed to request location updates");
		}
	}

	private void stop() {
		if (started) {
			started = false;
			LocationManager lm = (LocationManager) ctx.getSystemService(Context.LOCATION_SERVICE);
			if (lm != null) lm.removeUpdates(this);
			lastCounted = null;
			lastFixTime = 0;
			save();
		}
		ctx.stopService(new Intent(ctx, DriveService.class));
	}

	@Nullable
	@SuppressLint("MissingPermission")
	private static Location lastKnown(LocationManager lm) {
		Location best = null;
		for (String p : lm.getProviders(true)) {
			Location l = lm.getLastKnownLocation(p);
			if ((l != null) && ((best == null) || (l.getTime() > best.getTime()))) best = l;
		}
		return best;
	}

	@Override
	public void onLocationChanged(@NonNull Location l) {
		long now = SystemClock.elapsedRealtime();
		if (LocationManager.GPS_PROVIDER.equals(l.getProvider())) lastGpsTime = now;
		else if ((lastGpsTime != 0) && ((now - lastGpsTime) < SIGNAL_TIMEOUT)) return;
		boolean accurate = !l.hasAccuracy() || (l.getAccuracy() <= MAX_ACCURACY);
		Location prev = lastCounted;
		lastFixTime = now;
		last = l;

		if (accurate) {
			long dt = (prev == null) ? 0 : (l.getElapsedRealtimeNanos() - prev.getElapsedRealtimeNanos())
					/ 1000000;
			float d = (prev == null) ? 0 : prev.distanceTo(l);
			if (l.hasSpeed()) speed = l.getSpeed();
			else speed = (dt > 0) ? (d * 1000 / dt) : 0;
			// A parked car "moves" a bit because of the GPS noise
			if (speed < MIN_SPEED) speed = 0;

			if (speed > 0) {
				if (l.hasBearing()) bearing = l.getBearing();
				checkNewTrip();
				// Ignore the jumps after the signal has been lost for a long time, e.g. on a ferry
				if ((dt > 0) && (dt < 10 * 60 * 1000L)) {
					distance += d;
					movingTime += dt;
				}
				maxSpeed = Math.max(maxSpeed, speed);
				tripStamp = System.currentTimeMillis();
				if ((now - lastSaveTime) > 15000) save();
			}

			lastCounted = l;
			// Aracın son konumunu sakla (park yeri = sinyal kesilmeden önceki son konum)
			if ((now - lastCarSaveTime) > 10000) {
				lastCarSaveTime = now;
				prefs.edit().putFloat("car_lat", (float) l.getLatitude())
						.putFloat("car_lon", (float) l.getLongitude())
						.putLong("car_time", System.currentTimeMillis()).apply();
			}
		}

		notifyListeners();
	}

	/** Aracın en son bilinen (park) konumu: {enlem, boylam} veya null. */
	@Nullable
	public double[] getCarLocation() {
		if (!prefs.contains("car_lat")) return null;
		return new double[]{prefs.getFloat("car_lat", 0), prefs.getFloat("car_lon", 0)};
	}

	/** Aracın konumunun kaydedildiği zaman (epoch ms) veya 0. */
	public long getCarLocationTime() {
		return prefs.getLong("car_time", 0);
	}

	private void checkNewTrip() {
		if ((tripStamp == 0) || ((System.currentTimeMillis() - tripStamp) > TRIP_GAP)) clearTrip();
	}

	private void clearTrip() {
		distance = 0;
		movingTime = 0;
		maxSpeed = 0;
		tripStamp = System.currentTimeMillis();
	}

	public void resetTrip() {
		clearTrip();
		save();
		notifyListeners();
	}

	private void save() {
		lastSaveTime = SystemClock.elapsedRealtime();
		prefs.edit().putLong("stamp", tripStamp).putFloat("distance", (float) distance)
				.putLong("time", movingTime).putFloat("max", maxSpeed).apply();
	}

	private void notifyListeners() {
		for (Listener l : new ArrayList<>(listeners)) l.onDriveChanged(this);
	}

	public boolean hasSignal() {
		return started && (lastFixTime != 0) &&
				((SystemClock.elapsedRealtime() - lastFixTime) < SIGNAL_TIMEOUT);
	}

	/** The last known location, may be old. */
	@Nullable
	public Location getLocation() {
		return last;
	}

	public float getBearing() {
		return bearing;
	}

	/** GPS rakımı var mı (deniz seviyesine göre yükseklik). */
	public boolean hasAltitude() {
		return hasSignal() && (last != null) && last.hasAltitude();
	}

	/** Rakım (metre), deniz seviyesine göre; {@link #hasAltitude()} yanlışsa anlamsız. */
	public int getAltitude() {
		return (last == null) ? 0 : (int) Math.round(last.getAltitude());
	}

	/** Speed in km/h. */
	public int getSpeed() {
		return hasSignal() ? Math.round(speed * 3.6f) : 0;
	}

	/** Distance in km. */
	public double getDistance() {
		return distance / 1000;
	}

	public int getMinutes() {
		return (int) (movingTime / 60000);
	}

	public int getAverageSpeed() {
		return (movingTime < 10000) ? 0 : (int) Math.round(distance * 3600 / movingTime);
	}

	public int getMaxSpeed() {
		return Math.round(maxSpeed * 3.6f);
	}

	@Override
	public void onProviderEnabled(@NonNull String provider) {
	}

	@Override
	public void onProviderDisabled(@NonNull String provider) {
		notifyListeners();
	}

	@Override
	@SuppressWarnings("deprecation")
	public void onStatusChanged(String provider, int status, Bundle extras) {
	}
}
