package me.aap.fermata.auto;

import android.content.Context;
import android.hardware.display.DisplayManager;
import android.hardware.display.VirtualDisplay;
import android.os.SystemClock;
import android.view.InputDevice;
import android.view.MotionEvent;
import android.view.Surface;

import androidx.car.app.SurfaceContainer;

import me.aap.utils.log.Log;

/**
 * Dolphin: telefondan bağımsız araç ekranı. Araç yüzeyine bağlı kendi sanal ekranını
 * (DisplayManager, PRESENTATION|OWN_CONTENT_ONLY — MediaProjection/ekran yakalama YOK) oluşturur
 * ve {@link DolphinActivityHost} ile gerçek Dolphin Car arayüzünü o ekrandaki bir Presentation'da
 * barındırır. Aracın dokunmaları, OS'a enjeksiyon veya root gerektirmeden doğrudan pencereye
 * yönlendirilir. Telefonun gerçek ekranı kullanılmaz.
 */
public class IndependentDisplay {
	private static final int VIRTUAL_DISPLAY_FLAG_PRESENTATION = 1 << 1; // 2
	private static final int VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY = 1 << 3; // 8

	private VirtualDisplay vd;
	private DolphinActivityHost host;

	public boolean start(Context ctx, SurfaceContainer sc) {
		stop();
		try {
			Surface surface = sc.getSurface();
			if (surface == null) {
				Log.e("IndependentDisplay: surface null");
				return false;
			}
			var dm = (DisplayManager) ctx.getSystemService(Context.DISPLAY_SERVICE);
			if (dm == null) return false;
			vd = dm.createVirtualDisplay("DolphinCar", sc.getWidth(), sc.getHeight(), sc.getDpi(),
					surface, VIRTUAL_DISPLAY_FLAG_PRESENTATION | VIRTUAL_DISPLAY_FLAG_OWN_CONTENT_ONLY);
			if (vd == null) {
				Log.e("IndependentDisplay: createVirtualDisplay null");
				return false;
			}
			host = new DolphinActivityHost(ctx, vd.getDisplay());
			host.start();
			Log.i("IndependentDisplay: başladı, displayId=", vd.getDisplay().getDisplayId());
			return true;
		} catch (Throwable err) {
			Log.e(err, "IndependentDisplay: start başarısız");
			stop();
			return false;
		}
	}

	public boolean isRunning() {
		return host != null;
	}

	/** Tek dokunma (araçtan onClick). */
	public void tap(float x, float y) {
		if (host == null) return;
		long t = SystemClock.uptimeMillis();
		motion(t, t, MotionEvent.ACTION_DOWN, x, y);
		motion(t, t + 40, MotionEvent.ACTION_UP, x, y);
	}

	/** Ham dokunma olayı (kaydırma için DOWN/MOVE/UP dizisi). */
	public boolean motion(long downTime, long eventTime, int action, float x, float y) {
		if (host == null) return false;
		var ev = MotionEvent.obtain(downTime, eventTime, action, x, y, 0);
		ev.setSource(InputDevice.SOURCE_TOUCHSCREEN);
		try {
			return host.dispatchTouchEvent(ev);
		} finally {
			ev.recycle();
		}
	}

	public void goHome() {
		if (host != null) host.goHome();
	}

	public void goBack() {
		if (host != null) host.goBack();
	}

	public void stop() {
		if (host != null) {
			try {
				host.stop();
			} catch (Throwable ignore) {
			}
			host = null;
		}
		if (vd != null) {
			try {
				vd.release();
			} catch (Throwable ignore) {
			}
			vd = null;
		}
	}
}
