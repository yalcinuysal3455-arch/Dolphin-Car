package me.aap.fermata.drive;

import android.app.Notification;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.app.Service;
import android.content.Intent;
import android.content.pm.ServiceInfo;
import android.os.Build;
import android.os.IBinder;

import androidx.annotation.Nullable;
import androidx.core.app.NotificationCompat;
import androidx.core.app.ServiceCompat;

import me.aap.fermata.R;
import me.aap.fermata.ui.activity.MainActivity;
import me.aap.utils.log.Log;

/** Keeps the location available while Android Auto is active and the phone screen is off. */
public class DriveService extends Service {
	private static final String CHANNEL = "drive";
	private static final int ID = 7301;

	@Override
	public int onStartCommand(Intent intent, int flags, int startId) {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
			NotificationManager nm = getSystemService(NotificationManager.class);
			nm.createNotificationChannel(new NotificationChannel(CHANNEL, getString(R.string.dd_drive),
					NotificationManager.IMPORTANCE_LOW));
		}

		Notification n = new NotificationCompat.Builder(this, CHANNEL)
				.setSmallIcon(R.drawable.dd_speed)
				.setContentTitle(getString(R.string.dd_drive_active))
				.setContentIntent(PendingIntent.getActivity(this, 1, new Intent(this, MainActivity.class),
						PendingIntent.FLAG_IMMUTABLE))
				.setOngoing(true).build();

		try {
			ServiceCompat.startForeground(this, ID, n, (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) ?
					ServiceInfo.FOREGROUND_SERVICE_TYPE_LOCATION : 0);
		} catch (Exception ex) {
			Log.w(ex, "Location service is not allowed now");
			stopSelf();
		}

		return START_NOT_STICKY;
	}

	@Nullable
	@Override
	public IBinder onBind(Intent intent) {
		return null;
	}
}
