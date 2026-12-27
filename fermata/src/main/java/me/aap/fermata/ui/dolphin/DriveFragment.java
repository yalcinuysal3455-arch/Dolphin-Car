package me.aap.fermata.ui.dolphin;

import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.Manifest;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.pm.PackageManager;
import android.location.Location;
import android.net.Uri;
import android.os.Build;
import android.text.format.DateFormat;
import android.view.GestureDetector;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.RenderProcessGoneDetail;
import android.webkit.WebResourceRequest;
import android.webkit.WebResourceResponse;
import android.webkit.WebView;
import android.webkit.WebViewClient;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import org.json.JSONObject;

import java.io.IOException;
import java.util.Date;
import java.util.Locale;

import me.aap.fermata.R;
import me.aap.fermata.drive.DriveTracker;
import me.aap.fermata.drive.Navigator;
import me.aap.fermata.drive.Route;
import me.aap.fermata.drive.Weather;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.activity.MainActivityPrefs;
import me.aap.utils.log.Log;

/** The driving screen: 3D map, speedometer, trip information and the player bar. */
public class DriveFragment extends ImmersiveFragment implements DriveTracker.Listener,
		Navigator.Listener {
	private static final String HOST = "drive.dolphin.invalid";
	private NowPlaying now;
	private Kit k;
	@Nullable
	private WebView map;
	private SpeedView speed;
	private DiscView disc;
	private TextView clock, weather, status, title, subtitle, duration, distance, average;
	private TextView tripTitle, durationName, distanceName, averageName, turnDistance, turnText;
	private TextView altitude, altitudeName;
	private ImageView play, center;
	private View turnCard;
	private TurnView turn;
	private TextView bigSpeed;
	private CompassView compass;
	private String mapState = "";
	private GaugeWaves gaugeWaves;
	private WaveLevel waveLevel;
	private int driveStyle;

	@Override
	public int getFragmentId() {
		return R.id.drive_fragment;
	}

	@Override
	public CharSequence getTitle() {
		return getResources().getString(R.string.dd_drive);
	}

	@Override
	public boolean onBackPressed() {
		getActivityDelegate().showFragment(R.id.home_fragment);
		return true;
	}

	@Override
	protected void onShow() {
		if (now != null) now.stop();
		now = new NowPlaying(getActivityDelegate(), this::refresh);
		DriveTracker t = DriveTracker.get();
		t.acquire(this);
		t.addListener(this);
		Navigator.get().addListener(this);
		if (map != null) map.onResume();
		if (gaugeWaves != null) {
			gaugeWaves.start();
			startAudio();
		}
		getActivityDelegate().keepScreenOn(true);
		now.start();
		onDriveChanged(t);
		onRouteChanged();
	}

	/** Çalan sese uyumlu dalgalar için ses seviyesini okur (RECORD_AUDIO ister; izin yoksa boşta hareket). */
	private void startAudio() {
		Context ctx = getActivityDelegate().getContext();
		if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO)
				== PackageManager.PERMISSION_GRANTED) {
			if (waveLevel == null) waveLevel = new WaveLevel();
			waveLevel.start(l -> {
				if (gaugeWaves != null) gaugeWaves.setLevel(l);
			});
		}
	}

	@Override
	protected void onHide() {
		if (now != null) now.stop();
		Navigator.get().removeListener(this);
		DriveTracker t = DriveTracker.get();
		t.removeListener(this);
		t.release(this);
		if (map != null) map.onPause();
		if (gaugeWaves != null) gaugeWaves.stop();
		if (waveLevel != null) {
			waveLevel.release();
			waveLevel = null;
		}
		getActivityDelegate().keepScreenOn(false);
	}

	@Override
	public void onDestroyView() {
		super.onDestroyView();
		destroyMap();
	}

	private void destroyMap() {
		WebView m = map;
		map = null;
		if (m == null) return;
		if (m.getParent() instanceof ViewGroup p) p.removeView(m);
		m.destroy();
	}

	@Override
	public void onDriveChanged(DriveTracker t) {
		if (!isActive()) return;
		Context ctx = requireContext();
		if (speed != null) speed.setSpeed(t.getSpeed(), t.hasSignal());
		if (bigSpeed != null) bigSpeed.setText(t.hasSignal() ? String.valueOf(t.getSpeed()) : "–");
		if (compass != null) compass.setBearing(t.getBearing(), t.hasSignal());
		if (altitude != null) altitude.setText(t.hasAltitude() ? (t.getAltitude() + " m") : "–");
		if (Navigator.get().getRoute() == null) {
			if (duration != null) duration.setText(TripText.duration(ctx, t));
			if (distance != null) distance.setText(TripText.distance(t) + " km");
			if (average != null) average.setText(t.getAverageSpeed() + " " + getString(R.string.dd_kmh));
		}
		Location l = t.getLocation();
		if ((l == null) || (map == null)) return;
		map.evaluateJavascript(String.format(Locale.US,
				"window.Drive&&Drive.update(%.6f,%.6f,%.1f,%d)", l.getLatitude(), l.getLongitude(),
				t.getBearing(), t.getSpeed()), null);
	}

	@Override
	public void onRouteChanged() {
		if (turnCard == null) return;
		Navigator n = Navigator.get();
		Route r = n.getRoute();
		pushRoute(!n.isRerouted());
		if (tripTitle != null) tripTitle.setText((r == null) ? R.string.dd_trip : R.string.dd_nav_route);
		if (durationName != null) durationName.setText((r == null) ? R.string.dd_duration : R.string.dd_nav_eta);
		if (distanceName != null) distanceName.setText((r == null) ? R.string.dd_distance : R.string.dd_nav_left);
		if (averageName != null) averageName.setText((r == null) ? R.string.dd_average : R.string.dd_duration);
		turnCard.setVisibility((r != null) || n.isBusy() ? View.VISIBLE : View.GONE);
		if (r != null) {
			onRouteProgress();
			return;
		}
		if (speed != null) speed.setLimit(0);
		if (turn != null) turn.set(8, 0);
		if (turnDistance != null) turnDistance.setVisibility(View.GONE);
		if (turnText != null) turnText.setText(R.string.dd_nav_searching);
		onDriveChanged(DriveTracker.get());
	}

	@Override
	public void onRouteProgress() {
		Navigator n = Navigator.get();
		Route r = n.getRoute();
		if ((r == null) || (turnCard == null)) return;
		int i = r.getNextStep();
		Route.Step s = r.steps.get(i);
		if (turn != null) turn.set(s.type, s.exit);
		if (turnDistance != null) {
			turnDistance.setVisibility(View.VISIBLE);
			turnDistance.setText(Navigator.distance(r.getDistanceTo(i)));
		}
		Navigator.Place p = n.getPlace();
		if (turnText != null) turnText.setText((s.isDestination() && (p != null)) ? p.name :
				s.street.isEmpty() ? s.text : s.street);
		double sec = r.getRemainingSeconds();
		if (duration != null) duration.setText(DateFormat.getTimeFormat(requireContext())
				.format(new Date(System.currentTimeMillis() + (long) (sec * 1000))));
		if (distance != null) distance.setText(Navigator.distance(r.getRemaining()));
		if (average != null) average.setText(Navigator.duration(sec));
		if (speed != null) speed.setLimit(r.getLimit());
		if (map != null) {
			map.evaluateJavascript("window.Drive&&Drive.progress(" + r.getSegment() + ")", null);
		}
	}

	private void pushRoute(boolean overview) {
		if (map == null) return;
		Route r = Navigator.get().getRoute();
		map.evaluateJavascript("window.Drive&&Drive.route(" +
				JSONObject.quote((r == null) ? "" : r.shape) + ',' + overview + ')', null);
	}

	private void refresh() {
		if (!isActive() || (now == null)) return;
		Context ctx = requireContext();
		DriveTracker t = DriveTracker.get();
		t.acquire(this);
		if (clock != null) clock.setText(DateFormat.getTimeFormat(ctx).format(new Date()));
		Weather w = Weather.get();
		if (weather != null) weather.setText((w == null) ? "" : w.getIcon() + " " + w.temperature + "°");
		if ((speed != null) && !t.hasSignal()) speed.setSpeed(0, false);
		refreshStatus(ctx, t);

		if (disc != null) {
			disc.setArt(now.art, now.icon);
			disc.setState(now.getProgress(), now.playing);
		}
		if (gaugeWaves != null) gaugeWaves.setPlaying(now.playing);
		if (play != null) play.setImageResource(now.playing ? R.drawable.pause : R.drawable.play);
		String name = (now.item == null) ? getString(R.string.dd_idle) : now.title.toString();
		if ((title != null) && !name.contentEquals(title.getText())) title.setText(name);
		String sub = now.subtitle.toString();
		if (now.duration > 0) {
			sub = NowPlaying.time(now.position) + " / " + NowPlaying.time(now.duration) +
					(sub.isEmpty() ? "" : "  ·  " + sub);
		}
		if (subtitle != null) {
			subtitle.setText(sub);
			subtitle.setVisibility(sub.isEmpty() ? View.GONE : View.VISIBLE);
		}
	}

	private void refreshStatus(Context ctx, DriveTracker t) {
		if (status == null) return;
		boolean car = getActivityDelegate().isCarActivityNotMirror();
		int msg = 0;
		if (!DriveTracker.hasPermission(ctx)) {
			msg = car ? R.string.dd_allow_location_phone : R.string.dd_allow_location;
		} else if (!car && !hasBackgroundPermission(ctx)) {
			msg = R.string.dd_allow_background;
		} else if (!t.hasSignal()) {
			msg = R.string.dd_no_gps;
		} else if ("offline".equals(mapState)) {
			msg = R.string.dd_map_offline;
		} else if ("nogl".equals(mapState)) {
			msg = R.string.dd_map_nogl;
		}
		status.setVisibility((msg == 0) ? View.GONE : View.VISIBLE);
		if (msg != 0) status.setText(msg);
	}

	private static boolean hasBackgroundPermission(Context ctx) {
		return (Build.VERSION.SDK_INT < Build.VERSION_CODES.Q) || (ContextCompat.checkSelfPermission(ctx,
				Manifest.permission.ACCESS_BACKGROUND_LOCATION) == PackageManager.PERMISSION_GRANTED);
	}

	private void requestPermission() {
		MainActivityDelegate a = getActivityDelegate();
		if (a.isCarActivityNotMirror()) return;
		Context ctx = requireContext();
		if (!DriveTracker.hasPermission(ctx)) {
			a.getAppActivity().checkPermissions(Manifest.permission.ACCESS_COARSE_LOCATION,
					Manifest.permission.ACCESS_FINE_LOCATION).onFailure(Log::e);
		} else if (!hasBackgroundPermission(ctx)) {
			a.getAppActivity().checkPermissions(Manifest.permission.ACCESS_BACKGROUND_LOCATION)
					.onFailure(Log::e);
		}
	}

	private static final int DRIVE_STYLES = 5;

	@Override
	protected void build(FrameLayout root, int w, int h) {
		boolean wide = w >= h * 1.25f;
		k = new Kit(root.getContext(), wide ? Math.min(w / 800f, h / 400f) : w / 400f);
		root.setBackgroundColor(Kit.DEEP);
		resetViews();
		driveStyle = getActivityDelegate().getPrefs().getIntPref(MainActivityPrefs.DOLPHIN_DRIVE_STYLE);
		if ((driveStyle < 0) || (driveStyle >= DRIVE_STYLES)) driveStyle = 0;
		setupSwipe(root);
		switch (driveStyle) {
			case 1 -> buildGauge(root, w, h, wide);
			case 2 -> buildMinimal(root, w, h, wide);
			case 3 -> buildMedia(root, w, h, wide);
			case 4 -> buildCompass(root, w, h, wide);
			default -> buildMap(root, w, h, wide);
		}
	}

	/** Stil değişiminde eski görünümlere erişmemek için tüm görünüm alanlarını sıfırla. */
	private void resetViews() {
		destroyMap();
		gaugeWaves = null;
		speed = null;
		bigSpeed = null;
		compass = null;
		disc = null;
		play = null;
		center = null;
		turnCard = null;
		turn = null;
		clock = weather = status = title = subtitle = duration = distance = average = null;
		tripTitle = durationName = distanceName = averageName = turnDistance = turnText = null;
		altitude = altitudeName = null;
	}

	/** Yatay kaydırma sürüş stilleri arasında geçiş yaptırır (sola = sonraki, sağa = önceki). */
	private void setupSwipe(FrameLayout root) {
		final GestureDetector g = new GestureDetector(root.getContext(),
				new GestureDetector.SimpleOnGestureListener() {
					@Override
					public boolean onFling(MotionEvent e1, MotionEvent e2, float vx, float vy) {
						if ((e1 == null) || (e2 == null)) return false;
						if ((Math.abs(vx) > Math.abs(vy) * 1.5f) && (Math.abs(vx) > 900)) {
							cycleDriveStyle(vx < 0 ? 1 : -1);
							return true;
						}
						return false;
					}
				});
		root.setOnTouchListener((v, ev) -> {
			g.onTouchEvent(ev);
			return false;
		});
	}

	private void toggleDriveStyle() {
		cycleDriveStyle(1);
	}

	private void cycleDriveStyle(int dir) {
		MainActivityDelegate a = getActivityDelegate();
		int s = a.getPrefs().getIntPref(MainActivityPrefs.DOLPHIN_DRIVE_STYLE);
		s = (((s + dir) % DRIVE_STYLES) + DRIVE_STYLES) % DRIVE_STYLES;
		a.getPrefs().applyIntPref(MainActivityPrefs.DOLPHIN_DRIVE_STYLE, s);
		rebuild();
	}

	/** Konum/GPS uyarısı için ortak durum satırı (tıklayınca izin ister). */
	private TextView statusView() {
		TextView s = k.text(14, Kit.TEXT, true);
		k.clickable(s, 0xE67A3B12, 18, v -> requestPermission());
		s.setGravity(Gravity.CENTER);
		s.setPadding(k.px(16), 0, k.px(16), 0);
		s.setVisibility(View.GONE);
		return s;
	}

	/** "Kadran" teması: harita yok, koyu arka plan + kadranın etrafından geçen müzik dalgaları. */
	private void buildGauge(FrameLayout root, int w, int h, boolean wide) {
		gaugeWaves = new GaugeWaves(root.getContext());
		root.addView(gaugeWaves, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));

		root.addView(topBar(), at(MATCH_PARENT, k.px(64), Gravity.TOP, 0, 0));

		status = k.text(14, Kit.TEXT, true);
		k.clickable(status, 0xE67A3B12, 18, v -> requestPermission());
		status.setGravity(Gravity.CENTER);
		status.setPadding(k.px(16), 0, k.px(16), 0);
		status.setVisibility(View.GONE);
		root.addView(status, at(WRAP_CONTENT, k.px(36), Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, 70));

		turnCard = turnCard();
		if (wide) {
			root.addView(turnCard, at(k.px(330), k.px(88), Gravity.TOP | Gravity.START, 14, 66));
		} else {
			root.addView(turnCard, at(MATCH_PARENT, k.px(88), Gravity.TOP, 14, 108));
		}

		int gaugeSize = wide ? k.px(248) : k.px(236);
		float topM = wide ? 78 : 96;
		speed = new SpeedView(root.getContext(), getString(R.string.dd_kmh));
		root.addView(speed, at(gaugeSize, gaugeSize, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, topM));
		gaugeWaves.setGauge(k.px(topM) + gaugeSize / 2f, gaugeSize / 2f);

		if (wide) {
			root.addView(trip(), at(k.px(172), WRAP_CONTENT, Gravity.CENTER_VERTICAL | Gravity.END, 16, 0));
			FrameLayout.LayoutParams lp = at(MATCH_PARENT, k.px(74), Gravity.BOTTOM, 0, 20);
			lp.leftMargin = k.px(16);
			lp.rightMargin = k.px(16);
			root.addView(player(), lp);
		} else {
			root.addView(player(), at(MATCH_PARENT, k.px(74), Gravity.BOTTOM, 14, 18));
			root.addView(trip(), at(k.px(168), WRAP_CONTENT, Gravity.BOTTOM | Gravity.END, 14, 104));
		}
		onRouteChanged();
	}

	/** "Harita" teması: 3B harita arka planı (özgün sürüş ekranı). */
	private void buildMap(FrameLayout root, int w, int h, boolean wide) {
		try {
			map = createMap(root.getContext());
			root.addView(map, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
		} catch (Exception ex) {
			// The WebView may be missing or being updated
			Log.e(ex, "Failed to create the map");
			mapState = "nogl";
		}

		root.addView(topBar(), at(MATCH_PARENT, k.px(64), Gravity.TOP, 0, 0));

		status = k.text(14, Kit.TEXT, true);
		k.clickable(status, 0xE67A3B12, 18, v -> requestPermission());
		status.setGravity(Gravity.CENTER);
		status.setPadding(k.px(16), 0, k.px(16), 0);
		status.setVisibility(View.GONE);
		root.addView(status, at(WRAP_CONTENT, k.px(36), Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, wide ? 14 : 66));

		TextView osm = k.text(9, 0xAAFFFFFF, false);
		osm.setText("© OpenStreetMap · OpenMapTiles · OpenFreeMap");

		turnCard = turnCard();
		if (wide) {
			root.addView(turnCard, at(k.px(330), k.px(88), Gravity.TOP | Gravity.START, 14, 66));
		} else {
			root.addView(turnCard, at(MATCH_PARENT, k.px(88), Gravity.TOP, 14, 108));
		}

		speed = new SpeedView(root.getContext(), getString(R.string.dd_kmh));

		if (wide) {
			root.addView(osm, at(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM | Gravity.END, 18, 4));
			root.addView(speed, at(k.px(230), k.px(230), Gravity.BOTTOM | Gravity.START, 14, 14));
			root.addView(trip(), at(k.px(168), WRAP_CONTENT, Gravity.BOTTOM | Gravity.END, 16, 104));
			FrameLayout.LayoutParams lp = at(MATCH_PARENT, k.px(74), Gravity.BOTTOM, 0, 20);
			lp.leftMargin = k.px(256);
			lp.rightMargin = k.px(16);
			root.addView(player(), lp);
		} else {
			root.addView(osm, at(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL, 0, 3));
			root.addView(player(), at(MATCH_PARENT, k.px(74), Gravity.BOTTOM, 14, 18));
			root.addView(speed, at(k.px(184), k.px(184), Gravity.BOTTOM | Gravity.START, 12, 104));
			root.addView(trip(), at(k.px(168), WRAP_CONTENT, Gravity.BOTTOM | Gravity.END, 14, 104));
		}
		onRouteChanged();
	}

	/** "Hız" teması: sade koyu zemin, kocaman hız; altta oynatıcı, üstte dönüş kartı. */
	private void buildMinimal(FrameLayout root, int w, int h, boolean wide) {
		gaugeWaves = new GaugeWaves(root.getContext());
		gaugeWaves.setMode(GaugeWaves.MODE_HEARTBEAT);
		root.addView(gaugeWaves, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
		gaugeWaves.setGauge(h * 0.5f, Math.min(w, h) * 0.24f);

		root.addView(topBar(), at(MATCH_PARENT, k.px(64), Gravity.TOP, 0, 0));
		status = statusView();
		root.addView(status, at(WRAP_CONTENT, k.px(36), Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, 70));

		LinearLayout col = new LinearLayout(requireContext());
		col.setOrientation(LinearLayout.VERTICAL);
		col.setGravity(Gravity.CENTER);
		bigSpeed = k.text(wide ? 120 : 96, Kit.TEXT, true);
		bigSpeed.setGravity(Gravity.CENTER);
		bigSpeed.setText("–");
		col.addView(bigSpeed, new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
		TextView unit = k.text(20, Kit.CYAN, true);
		unit.setText(R.string.dd_kmh);
		unit.setGravity(Gravity.CENTER);
		unit.setLetterSpacing(0.2f);
		col.addView(unit, new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
		LinearLayout altRow = new LinearLayout(requireContext());
		altRow.setGravity(Gravity.CENTER);
		TextView altL = k.text(13, Kit.DIM, false);
		altL.setText(R.string.dd_altitude);
		altL.setPadding(0, 0, k.px(7), 0);
		altitude = k.text(13, Kit.TEXT, true);
		altitude.setText("–");
		altRow.addView(altL);
		altRow.addView(altitude);
		LinearLayout.LayoutParams arlp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
		arlp.topMargin = k.px(10);
		col.addView(altRow, arlp);
		root.addView(col, at(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER, 0, 0));

		turnCard = turnCard();
		if (wide) root.addView(turnCard, at(k.px(330), k.px(88), Gravity.TOP | Gravity.START, 14, 66));
		else root.addView(turnCard, at(MATCH_PARENT, k.px(88), Gravity.TOP, 14, 108));

		root.addView(player(), at(MATCH_PARENT, k.px(74), Gravity.BOTTOM, 14, 18));
		onRouteChanged();
	}

	/** "Medya" teması: büyük çalan-şimdi kartı öne çıkar; köşede küçük hız; altta/üstte yol. */
	private void buildMedia(FrameLayout root, int w, int h, boolean wide) {
		gaugeWaves = new GaugeWaves(root.getContext());
		gaugeWaves.setMode(GaugeWaves.MODE_BURST);
		root.addView(gaugeWaves, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
		gaugeWaves.setGauge(h * 0.42f, (wide ? k.px(186) : k.px(200)) / 2f);

		root.addView(topBar(), at(MATCH_PARENT, k.px(64), Gravity.TOP, 0, 0));
		status = statusView();
		root.addView(status, at(WRAP_CONTENT, k.px(36), Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, 70));

		LinearLayout col = new LinearLayout(requireContext());
		col.setOrientation(LinearLayout.VERTICAL);
		col.setGravity(Gravity.CENTER_HORIZONTAL);
		int discSize = wide ? k.px(186) : k.px(200);
		disc = new DiscView(requireContext());
		k.clickable(disc, 0, 200, v -> openPlayer());
		LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(discSize, discSize);
		dlp.bottomMargin = k.px(12);
		col.addView(disc, dlp);
		title = k.marquee(22, Kit.TEXT, true);
		title.setGravity(Gravity.CENTER);
		col.addView(title, new LinearLayout.LayoutParams(wide ? k.px(430) : MATCH_PARENT, WRAP_CONTENT));
		subtitle = k.marquee(14, Kit.DIM, false);
		subtitle.setGravity(Gravity.CENTER);
		subtitle.setPadding(0, k.px(4), 0, 0);
		col.addView(subtitle, new LinearLayout.LayoutParams(wide ? k.px(430) : MATCH_PARENT, WRAP_CONTENT));

		LinearLayout ctrls = new LinearLayout(requireContext());
		ctrls.setGravity(Gravity.CENTER_VERTICAL);
		LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
		clp.topMargin = k.px(14);
		add(ctrls, k.button(R.drawable.prev, Kit.TEXT, Kit.GLASS, 26, 13, getString(R.string.dd_prev),
				v -> now.skip(false)), 52, 0);
		play = k.button(R.drawable.play, Kit.DEEP, Kit.CYAN, 30, 16, getString(R.string.dd_play_pause),
				v -> now.playPause());
		add(ctrls, play, 64, 14);
		add(ctrls, k.button(R.drawable.next, Kit.TEXT, Kit.GLASS, 26, 13, getString(R.string.dd_next),
				v -> now.skip(true)), 52, 14);
		col.addView(ctrls, clp);
		root.addView(col, at(MATCH_PARENT, WRAP_CONTENT, Gravity.CENTER, 0, 0));

		LinearLayout sp = new LinearLayout(requireContext());
		sp.setGravity(Gravity.CENTER_VERTICAL);
		sp.setBackground(k.panel(20));
		sp.setPadding(k.px(14), k.px(6), k.px(14), k.px(6));
		bigSpeed = k.text(38, Kit.TEXT, true);
		bigSpeed.setText("–");
		sp.addView(bigSpeed);
		TextView u = k.text(12, Kit.CYAN, true);
		u.setText(R.string.dd_kmh);
		u.setPadding(k.px(6), 0, 0, 0);
		sp.addView(u);
		root.addView(sp, at(WRAP_CONTENT, WRAP_CONTENT, Gravity.BOTTOM | Gravity.START, 16, 18));

		turnCard = turnCard();
		if (wide) root.addView(turnCard, at(k.px(330), k.px(88), Gravity.TOP | Gravity.END, 14, 66));
		else root.addView(turnCard, at(MATCH_PARENT, k.px(88), Gravity.TOP, 14, 108));
		onRouteChanged();
	}

	/** "Pusula" teması: büyük pusula + yön; yanda yolculuk; altta oynatıcı. */
	private void buildCompass(FrameLayout root, int w, int h, boolean wide) {
		int size = wide ? k.px(240) : k.px(236);
		float topM = wide ? 76 : 96;
		gaugeWaves = new GaugeWaves(root.getContext());
		gaugeWaves.setMode(GaugeWaves.MODE_WAVES);
		root.addView(gaugeWaves, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
		gaugeWaves.setGauge(k.px(topM) + size / 2f, size / 2f);

		root.addView(topBar(), at(MATCH_PARENT, k.px(64), Gravity.TOP, 0, 0));
		status = statusView();
		root.addView(status, at(WRAP_CONTENT, k.px(36), Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, wide ? 14 : 70));

		compass = new CompassView(requireContext());
		root.addView(compass, at(size, size, Gravity.TOP | Gravity.CENTER_HORIZONTAL, 0, topM));

		turnCard = turnCard();
		if (wide) root.addView(turnCard, at(k.px(330), k.px(88), Gravity.TOP | Gravity.START, 14, 66));
		else root.addView(turnCard, at(MATCH_PARENT, k.px(88), Gravity.TOP, 14, 108));

		if (wide) {
			root.addView(trip(), at(k.px(172), WRAP_CONTENT, Gravity.CENTER_VERTICAL | Gravity.END, 16, 0));
			FrameLayout.LayoutParams lp = at(MATCH_PARENT, k.px(74), Gravity.BOTTOM, 0, 20);
			lp.leftMargin = k.px(16);
			lp.rightMargin = k.px(16);
			root.addView(player(), lp);
		} else {
			root.addView(player(), at(MATCH_PARENT, k.px(74), Gravity.BOTTOM, 14, 18));
			root.addView(trip(), at(k.px(168), WRAP_CONTENT, Gravity.BOTTOM | Gravity.END, 14, 104));
		}
		onRouteChanged();
	}

	private FrameLayout.LayoutParams at(int w, int h, int gravity, float mx, float my) {
		FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h, gravity);
		lp.setMargins(k.px(mx), k.px(my), k.px(mx), k.px(my));
		return lp;
	}

	private View topBar() {
		MainActivityDelegate a = getActivityDelegate();
		LinearLayout bar = new LinearLayout(requireContext());
		bar.setGravity(Gravity.CENTER_VERTICAL);
		bar.setPadding(k.px(14), k.px(8), k.px(14), 0);
		add(bar, k.button(R.drawable.dd_home, Kit.TEXT, Kit.GLASS, 23, 11, getString(R.string.dd_home),
				v -> a.showFragment(R.id.home_fragment)), 46, 0);
		clock = k.text(26, Kit.TEXT, true);
		clock.setEllipsize(null);
		clock.setPadding(k.px(12), 0, k.px(12), 0);
		bar.addView(clock);
		weather = k.text(18, Kit.TEXT, true);
		bar.addView(weather, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
		center = k.button(R.drawable.dd_target, Kit.CYAN, Kit.GLASS, 23, 11,
				getString(R.string.dd_map_center), v -> {
					if (map != null) map.evaluateJavascript("window.Drive&&Drive.center()", null);
				});
		center.setVisibility(View.GONE);
		add(bar, center, 46, 0);
		add(bar, k.button(R.drawable.dd_theme, Kit.TEXT, Kit.GLASS, 23, 11,
				getString(R.string.dd_drive_style), v -> toggleDriveStyle()), 46, 10);
		add(bar, k.button(R.drawable.dd_search, Kit.TEXT, Kit.GLASS, 23, 12,
				getString(R.string.dd_nav_where), v -> Destinations.ask(a)), 46, 10);
		add(bar, k.button(R.drawable.dd_mic, Kit.DEEP, Kit.CYAN, 23, 11, getString(R.string.dd_ask),
				v -> a.startVoiceAssistant()), 46, 10);
		return bar;
	}

	private View turnCard() {
		LinearLayout p = new LinearLayout(requireContext());
		p.setGravity(Gravity.CENTER_VERTICAL);
		p.setPadding(k.px(12), 0, k.px(10), 0);
		p.setBackground(k.panel(24));
		turn = new TurnView(requireContext());
		p.addView(turn, new LinearLayout.LayoutParams(k.px(62), k.px(66)));
		LinearLayout c = new LinearLayout(requireContext());
		c.setOrientation(LinearLayout.VERTICAL);
		turnDistance = k.text(29, Kit.MINT, true);
		turnText = k.text(15, Kit.TEXT, true);
		turnText.setSingleLine(false);
		turnText.setMaxLines(2);
		turnText.setPadding(0, k.px(3), 0, 0);
		c.addView(turnDistance);
		c.addView(turnText);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
		lp.setMargins(k.px(12), 0, k.px(6), 0);
		p.addView(c, lp);
		add(p, k.button(R.drawable.dd_close, Kit.TEXT, Kit.TILE, 21, 11,
				getString(R.string.dd_nav_stop), v -> Navigator.get().stop()), 42, 0);
		return p;
	}

	private View trip() {
		LinearLayout p = new LinearLayout(requireContext());
		p.setOrientation(LinearLayout.VERTICAL);
		k.clickable(p, Kit.PANEL, 22, null);
		p.setClickable(false);
		p.setPadding(k.px(14), k.px(10), k.px(14), k.px(10));
		TextView t = tripTitle = k.text(12, Kit.CYAN, true);
		t.setLetterSpacing(0.1f);
		p.addView(t);
		durationName = k.text(12.5f, Kit.DIM, false);
		distanceName = k.text(12.5f, Kit.DIM, false);
		averageName = k.text(12.5f, Kit.DIM, false);
		duration = line(p, durationName);
		distance = line(p, distanceName);
		average = line(p, averageName);
		altitudeName = k.text(12.5f, Kit.DIM, false);
		altitudeName.setText(R.string.dd_altitude);
		altitude = line(p, altitudeName);
		p.setContentDescription(getString(R.string.dd_reset));
		p.setOnLongClickListener(v -> {
			MainActivityDelegate a = getActivityDelegate();
			a.createDialogBuilder().setTitle(R.drawable.dd_speed, R.string.dd_reset)
					.setNegativeButton(android.R.string.cancel, null)
					.setPositiveButton(android.R.string.ok, (d, i) -> DriveTracker.get().resetTrip()).show();
			return true;
		});
		return p;
	}

	private TextView line(LinearLayout p, TextView n) {
		LinearLayout l = new LinearLayout(requireContext());
		l.setGravity(Gravity.CENTER_VERTICAL);
		l.addView(n, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
		TextView v = k.text(15.5f, Kit.TEXT, true);
		l.addView(v);
		p.addView(l, new LinearLayout.LayoutParams(MATCH_PARENT, k.px(27)));
		return v;
	}

	private View player() {
		LinearLayout p = new LinearLayout(requireContext());
		p.setGravity(Gravity.CENTER_VERTICAL);
		p.setPadding(k.px(8), 0, k.px(14), 0);
		p.setBackground(k.panel(37));
		disc = new DiscView(requireContext());
		k.clickable(disc, 0, 31, v -> openPlayer());
		p.addView(disc, new LinearLayout.LayoutParams(k.px(62), k.px(62)));
		LinearLayout c = new LinearLayout(requireContext());
		c.setOrientation(LinearLayout.VERTICAL);
		title = k.marquee(17, Kit.TEXT, true);
		subtitle = k.marquee(12.5f, Kit.DIM, false);
		subtitle.setPadding(0, k.px(4), 0, 0);
		c.addView(title, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
		c.addView(subtitle, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
		c.setOnClickListener(v -> openPlayer());
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
		lp.setMargins(k.px(12), 0, k.px(8), 0);
		p.addView(c, lp);
		add(p, k.button(R.drawable.prev, Kit.TEXT, 0, 23, 12, getString(R.string.dd_prev),
				v -> now.skip(false)), 46, 0);
		play = k.button(R.drawable.play, Kit.DEEP, Kit.CYAN, 27, 15, getString(R.string.dd_play_pause),
				v -> now.playPause());
		add(p, play, 54, 6);
		add(p, k.button(R.drawable.next, Kit.TEXT, 0, 23, 12, getString(R.string.dd_next),
				v -> now.skip(true)), 46, 6);
		return p;
	}

	private void openPlayer() {
		MainActivityDelegate a = getActivityDelegate();
		if ((now == null) || (now.item == null)) a.showFragment(R.id.folders_fragment);
		else a.showFragment(R.id.player_fragment);
	}

	private void add(LinearLayout row, View v, float size, float left) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(k.px(size), k.px(size));
		lp.setMargins(k.px(left), 0, 0, 0);
		row.addView(v, lp);
	}

	@SuppressLint({"SetJavaScriptEnabled", "AddJavascriptInterface"})
	private WebView createMap(Context ctx) {
		WebView v = new WebView(ctx);
		mapState = "";
		v.setBackgroundColor(Kit.DEEP);
		v.setFocusable(false);
		v.getSettings().setJavaScriptEnabled(true);
		v.getSettings().setDomStorageEnabled(true);
		v.addJavascriptInterface(new MapHost(v), "Host");
		v.setWebViewClient(new MapClient(ctx.getApplicationContext()));
		v.loadUrl("https://" + HOST + "/index.html?" + Kit.mapTheme());
		return v;
	}

	private final class MapHost {
		private final WebView view;

		MapHost(WebView view) {
			this.view = view;
		}

		@JavascriptInterface
		public void onMapState(String state) {
			view.post(() -> {
				if (map != view) return;
				switch (state) {
					case "free" -> center.setVisibility(View.VISIBLE);
					case "follow" -> center.setVisibility(View.GONE);
					default -> mapState = state;
				}
				if (!isActive() || !"ready".equals(state)) return;
				onDriveChanged(DriveTracker.get());
				pushRoute(false);
				onRouteProgress();
			});
		}
	}

	private final class MapClient extends WebViewClient {
		private final Context app;

		MapClient(Context app) {
			this.app = app;
		}

		@Nullable
		@Override
		public WebResourceResponse shouldInterceptRequest(WebView view, WebResourceRequest r) {
			Uri u = r.getUrl();
			if (!HOST.equals(u.getHost())) return null;
			String name = u.getLastPathSegment();
			if (name == null) name = "";
			String type = name.endsWith(".js") ? "text/javascript" : name.endsWith(".css") ? "text/css" :
					"text/html";
			try {
				return new WebResourceResponse(type, "utf-8", app.getAssets().open("drive/" + name));
			} catch (IOException ex) {
				return new WebResourceResponse("text/plain", "utf-8", 404, "Not found", null, null);
			}
		}

		@Override
		public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest r) {
			return true;
		}

		@Override
		public boolean onRenderProcessGone(WebView view, @NonNull RenderProcessGoneDetail detail) {
			Log.e("The map process is gone");
			if (map == view) {
				destroyMap();
				mapState = "nogl";
			}
			return true;
		}
	}
}
