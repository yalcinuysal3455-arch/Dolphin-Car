package me.aap.fermata.ui.dolphin;

import android.content.Context;

import java.util.Locale;

import me.aap.fermata.R;
import me.aap.fermata.drive.DriveTracker;

final class TripText {
	private TripText() {
	}

	static String duration(Context ctx, DriveTracker t) {
		int m = t.getMinutes();
		return (m < 60) ? ctx.getString(R.string.dd_min, m) :
				ctx.getString(R.string.dd_hour_min, m / 60, m % 60);
	}

	static String distance(DriveTracker t) {
		double d = t.getDistance();
		return String.format(Locale.getDefault(), (d < 100) ? "%.1f" : "%.0f", d);
	}
}
