package me.aap.fermata.ui.dolphin;

import static android.content.pm.PackageManager.PERMISSION_GRANTED;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.Manifest;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.net.Uri;
import android.os.Build;
import android.os.PowerManager;
import android.provider.Settings;
import android.graphics.Typeface;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.HorizontalScrollView;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.Date;
import java.util.List;

import me.aap.fermata.R;
import me.aap.fermata.addon.AddonManager;
import me.aap.fermata.drive.DriveTracker;
import me.aap.fermata.drive.Navigator;
import me.aap.fermata.drive.Route;
import me.aap.fermata.drive.Weather;
import me.aap.fermata.media.lib.MediaLib;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.activity.MainActivityPrefs;
import me.aap.utils.ui.UiUtils;

/** The start screen: the player disc, the road panel and the dock with the app sections. */
public class HomeFragment extends ImmersiveFragment implements DriveTracker.Listener,
		Navigator.Listener {
	public static final String YT_MUSIC_URL = "https://music.youtube.com/";
	public static final String YOUTUBE_URL = "https://m.youtube.com/";
	private NowPlaying now;
	private Kit k;
	private OceanDrawable ocean;
	private WaveLevel waveLevel;
	private DiscView disc;
	private TextView where;
	private TurnView turn;
	private ImageView search;
	private TextView clock, date, weather, state, title, subtitle, time, speed, trip;
	private ImageView play, fav;

	@Override
	public int getFragmentId() {
		return R.id.home_fragment;
	}

	@Override
	public CharSequence getTitle() {
		return getResources().getString(R.string.dd_home);
	}

	@Override
	protected void onShow() {
		MainActivityDelegate a = getActivityDelegate();
		if (now != null) now.stop();
		now = new NowPlaying(a, this::refresh);
		DriveTracker t = DriveTracker.get();
		t.acquire(this);
		t.addListener(this);
		Navigator.get().addListener(this);
		now.start();
		if (ocean != null) ocean.start();
		startAudio();
		onRouteChanged();
	}

	@Override
	protected void onHide() {
		if (now != null) now.stop();
		if (ocean != null) ocean.stop();
		if (waveLevel != null) {
			waveLevel.release();
			waveLevel = null;
		}
		DriveTracker t = DriveTracker.get();
		t.removeListener(this);
		t.release(this);
		Navigator.get().removeListener(this);
	}

	/** Çalan sese uyumlu dalgalar için ses seviyesini okumaya başlar (RECORD_AUDIO ister). */
	private void startAudio() {
		MainActivityDelegate a = getActivityDelegate();
		Context ctx = a.getContext();
		if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PERMISSION_GRANTED) {
			if (waveLevel == null) waveLevel = new WaveLevel();
			waveLevel.start(l -> {
				if (ocean != null) ocean.setLevel(l);
			});
			return;
		}
		// İzni yalnızca bir kez iste; reddedilirse dalgalar yine de hafifçe hareket eder
		SharedPreferences sp = ctx.getSharedPreferences("dolphin", Context.MODE_PRIVATE);
		if (!sp.getBoolean("asked_mic_wave", false)) {
			sp.edit().putBoolean("asked_mic_wave", true).apply();
			a.getAppActivity().checkPermissions(Manifest.permission.RECORD_AUDIO)
					.onSuccess(r -> startAudio());
		}
	}

	@Override
	public void onDriveChanged(DriveTracker t) {
		if (speed == null) return;
		speed.setText(t.hasSignal() ? String.valueOf(t.getSpeed()) : "–");
		trip.setText(TripText.distance(t) + " km  ·  " + TripText.duration(requireContext(), t));
	}

	@Override
	public void onRouteChanged() {
		if (where == null) return;
		Navigator n = Navigator.get();
		if (n.getRoute() != null) {
			onRouteProgress();
			return;
		}
		turn.setVisibility(View.GONE);
		search.setVisibility(View.VISIBLE);
		where.setText(n.isBusy() ? R.string.dd_nav_searching : R.string.dd_nav_where);
		where.setTextColor(Kit.DIM);
	}

	@Override
	public void onRouteProgress() {
		Route r = Navigator.get().getRoute();
		if ((r == null) || (where == null)) return;
		int i = r.getNextStep();
		Route.Step s = r.steps.get(i);
		search.setVisibility(View.GONE);
		turn.setVisibility(View.VISIBLE);
		turn.set(s.type, s.exit);
		where.setTextColor(Kit.TEXT);
		where.setText(Navigator.distance(r.getDistanceTo(i)) + "  ·  " +
				(s.street.isEmpty() ? s.text : s.street));
	}

	private void refresh() {
		if (!isActive() || (disc == null)) return;
		Context ctx = requireContext();
		Date d = new Date();
		clock.setText(DateFormat.getTimeFormat(ctx).format(d));
		date.setText(DateFormat.format("d MMMM EEEE", d));
		Weather w = Weather.get();
		weather.setText((w == null) ? "" : w.getIcon() + " " + w.temperature + "°");
		onDriveChanged(DriveTracker.get());

		if (ocean != null) ocean.setPlaying(now.playing);
		PlayableItem i = now.item;
		disc.setArt(now.art, now.icon);
		disc.setState(now.getProgress(), now.playing);
		play.setImageResource(now.playing ? R.drawable.pause : R.drawable.play);

		if (i == null) {
			state.setText("");
			setText(title, getString(R.string.dd_idle));
			setText(subtitle, getString(R.string.dd_idle_sub));
			time.setText("");
			fav.setVisibility(View.GONE);
			return;
		}

		state.setText(now.playing ? R.string.dd_playing : R.string.dd_last);
		state.setTextColor(now.playing ? Kit.MINT : Kit.DIM);
		setText(title, now.title);
		setText(subtitle, now.subtitle);
		time.setText((now.duration > 0) ?
				NowPlaying.time(now.position) + " / " + NowPlaying.time(now.duration) : "");
		fav.setVisibility(i.isExternal() ? View.GONE : View.VISIBLE);
		boolean f = i.isFavoriteItem();
		fav.setImageResource(f ? R.drawable.favorite_filled : R.drawable.favorite);
		fav.setImageTintList(ColorStateList.valueOf(f ? Kit.CORAL : Kit.TEXT));
	}

	private static void setText(TextView t, CharSequence s) {
		// Don't restart the marquee
		if (!s.toString().contentEquals(t.getText())) t.setText(s);
	}

	@Override
	protected void build(FrameLayout root, int w, int h) {
		ocean = new OceanDrawable();
		root.setBackground(ocean);
		ocean.start();
		if (w >= h * 1.25f) buildWide(root, w, h);
		else buildTall(root, w);
	}

	private void buildWide(FrameLayout root, int w, int h) {
		k = new Kit(root.getContext(), Math.min(w / 800f, h / 400f));
		LinearLayout main = column();
		main.setPadding(k.px(18), k.px(10), k.px(18), k.px(6));
		main.addView(topBar(true), new LinearLayout.LayoutParams(MATCH_PARENT, k.px(48)));

		LinearLayout mid = row();
		int size = Math.max(k.px(150), Math.min(k.px(236), h - k.px(48 + 104 + 16 + 12)));
		disc = new DiscView(k.ctx);
		k.clickable(disc, 0, 200, v -> openPlayer());
		mid.addView(disc, new LinearLayout.LayoutParams(size, size));
		LinearLayout info = info(false);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
		lp.setMargins(k.px(18), 0, k.px(16), 0);
		mid.addView(info, lp);
		mid.addView(roadPanel(4), new LinearLayout.LayoutParams(k.px(240), WRAP_CONTENT));
		main.addView(mid, new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1));

		HorizontalScrollView sv = new HorizontalScrollView(k.ctx);
		sv.setHorizontalScrollBarEnabled(false);
		sv.setFillViewport(true);
		LinearLayout dock = row();
		dock.setGravity(Gravity.CENTER);
		List<View> apps = apps();
		for (View v : apps) dock.addView(v, new LinearLayout.LayoutParams(k.px(92), k.px(100)));
		sv.addView(dock, new FrameLayout.LayoutParams(WRAP_CONTENT, MATCH_PARENT));
		main.addView(sv, new LinearLayout.LayoutParams(MATCH_PARENT, k.px(104)));
		root.addView(main, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
	}

	private void buildTall(FrameLayout root, int w) {
		k = new Kit(root.getContext(), w / 400f);
		LinearLayout main = column();
		main.setGravity(Gravity.CENTER_HORIZONTAL);
		main.setPadding(k.px(18), k.px(14), k.px(18), k.px(20));
		main.addView(topBar(false), new LinearLayout.LayoutParams(MATCH_PARENT, k.px(52)));
		disc = new DiscView(k.ctx);
		k.clickable(disc, 0, 200, v -> openPlayer());
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(k.px(216), k.px(216));
		lp.setMargins(0, k.px(10), 0, k.px(12));
		main.addView(disc, lp);
		main.addView(info(true), new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
		lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		lp.setMargins(0, k.px(18), 0, k.px(14));
		main.addView(roadPanel(6), lp);

		LinearLayout line = null;
		List<View> apps = apps();
		int n = (apps.size() + 3) / 4 * 4;
		for (int i = 0; i < n; i++) {
			if (i % 4 == 0) main.addView(line = row(), new LinearLayout.LayoutParams(MATCH_PARENT, k.px(98)));
			View v = (i < apps.size()) ? apps.get(i) : new View(k.ctx);
			line.addView(v, new LinearLayout.LayoutParams(0, MATCH_PARENT, 1));
		}

		ScrollView sv = new ScrollView(k.ctx);
		sv.setVerticalScrollBarEnabled(false);
		sv.addView(main, new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
		root.addView(sv, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
	}

	private LinearLayout topBar(boolean wide) {
		MainActivityDelegate a = getActivityDelegate();
		LinearLayout bar = row();
		clock = k.text(wide ? 30 : 28, Kit.TEXT, true);
		clock.setEllipsize(null);
		bar.addView(clock);
		LinearLayout c = column();
		date = k.text(wide ? 13 : 11, Kit.DIM, false);
		weather = k.text(wide ? 19 : 17, Kit.TEXT, true);
		weather.setPadding(0, k.px(2), 0, k.px(2));
		weather.setClickable(true);
		weather.setFocusable(true);
		weather.setOnClickListener(v -> WeatherScreen.open(getActivityDelegate()));
		c.addView(date);
		c.addView(weather);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
		lp.setMargins(k.px(12), 0, k.px(8), 0);
		bar.addView(c, lp);

		LinearLayout ask = row();
		ask.setGravity(Gravity.CENTER);
		k.clickable(ask, Kit.ASK, 24, v -> a.startVoiceAssistant());
		ask.addView(k.icon(R.drawable.dd_mic, Kit.CYAN, 0), new LinearLayout.LayoutParams(k.px(20), k.px(20)));
		TextView t = k.text(15, Kit.TEXT, true);
		t.setText(R.string.dd_ask);
		t.setPadding(k.px(8), 0, 0, 0);
		ask.addView(t);
		ask.setPadding(k.px(16), 0, k.px(18), 0);
		bar.addView(ask, new LinearLayout.LayoutParams(WRAP_CONTENT, k.px(42)));
		ImageView th = k.button(R.drawable.dd_theme, Kit.CYAN, Kit.GLASS, 21, 10,
				getString(R.string.dd_theme), v -> selectTheme());
		lp = new LinearLayout.LayoutParams(k.px(42), k.px(42));
		lp.setMargins(k.px(10), 0, 0, 0);
		bar.addView(th, lp);
		ImageView s = k.button(R.drawable.settings, Kit.TEXT, Kit.GLASS, 21, 10,
				getString(R.string.settings), v -> a.showFragment(R.id.settings_fragment));
		lp = new LinearLayout.LayoutParams(k.px(42), k.px(42));
		lp.setMargins(k.px(10), 0, 0, 0);
		bar.addView(s, lp);
		return bar;
	}

	private void selectTheme() {
		MainActivityDelegate a = getActivityDelegate();
		String[] names = getResources().getStringArray(R.array.dd_themes);
		a.getContextMenu().show(b -> {
			b.setTitle(getString(R.string.dd_theme));
			for (int i = 0; i < names.length; i++) {
				int t = i;
				b.addItem(UiUtils.getArrayItemId(i), names[i]).setChecked(i == Kit.theme).setHandler(m -> {
					a.getPrefs().applyIntPref(MainActivityPrefs.DOLPHIN_THEME, t);
					rebuild();
					return true;
				});
			}
		});
	}

	private LinearLayout info(boolean center) {
		int g = center ? Gravity.CENTER_HORIZONTAL : Gravity.START;
		LinearLayout c = column();
		c.setGravity(g);
		state = k.text(12, Kit.DIM, true);
		state.setLetterSpacing(0.12f);
		title = k.marquee(24, Kit.TEXT, true);
		title.setGravity(center ? Gravity.CENTER : (Gravity.CENTER_VERTICAL | Gravity.START));
		title.setPadding(0, k.px(6), 0, k.px(4));
		subtitle = k.text(14, Kit.DIM, false);
		time = k.text(13, Kit.DIM, false);
		time.setPadding(0, k.px(4), 0, 0);
		for (TextView t : new TextView[]{state, subtitle, time}) {
			LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
			lp.gravity = g;
			c.addView(t, lp);
		}
		// Başlık tam genişlikte olsun ki uzunsa akıcı kaysın (yerleşimden etkilenmeden).
		LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		c.addView(title, 1, tlp);

		LinearLayout b = row();
		add(b, k.button(R.drawable.prev, Kit.TEXT, Kit.GLASS, 24, 13, getString(R.string.dd_prev),
				v -> now.skip(false)), 48, 0);
		play = k.button(R.drawable.play, Kit.DEEP, Kit.CYAN, 31, 17, getString(R.string.dd_play_pause),
				v -> {
					if (now.item == null) getActivityDelegate().showFragment(R.id.folders_fragment);
					else now.playPause();
				});
		add(b, play, 62, 10);
		add(b, k.button(R.drawable.next, Kit.TEXT, Kit.GLASS, 24, 13, getString(R.string.dd_next),
				v -> now.skip(true)), 48, 10);
		fav = k.button(R.drawable.favorite, Kit.TEXT, 0, 24, 12, getString(R.string.favorites),
				v -> toggleFavorite());
		add(b, fav, 48, 10);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
		lp.setMargins(0, k.px(12), 0, 0);
		lp.gravity = g;
		c.addView(b, lp);
		return c;
	}

	private void add(LinearLayout row, View v, float size, float left) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(k.px(size), k.px(size));
		lp.setMargins(k.px(left), 0, 0, 0);
		row.addView(v, lp);
	}

	private LinearLayout roadPanel(int columns) {
		MainActivityDelegate a = getActivityDelegate();
		LinearLayout p = column();
		p.setBackground(k.glass(26));
		p.setPadding(k.px(10), k.px(8), k.px(10), k.px(8));

		LinearLayout head = row();
		k.clickable(head, 0, 18, v -> a.showFragment(R.id.drive_fragment));
		head.setContentDescription(getString(R.string.dd_drive));
		head.setPadding(k.px(8), k.px(2), k.px(8), k.px(2));
		speed = k.text(38, Kit.TEXT, true);
		speed.setEllipsize(null);
		head.addView(speed);
		LinearLayout c = column();
		TextView u = k.text(12, Kit.CYAN, true);
		u.setText(R.string.dd_kmh);
		trip = k.text(12, Kit.DIM, false);
		c.addView(u);
		c.addView(trip);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1);
		lp.setMargins(k.px(8), 0, 0, 0);
		head.addView(c, lp);
		head.addView(k.icon(R.drawable.dd_speed, Kit.CYAN, 2), new LinearLayout.LayoutParams(k.px(28), k.px(28)));
		p.addView(head, new LinearLayout.LayoutParams(MATCH_PARENT, k.px(50)));

		View home = place(R.drawable.dd_home, R.string.dd_to_home, v -> Destinations.goSaved(a, true));
		View work = place(R.drawable.dd_work, R.string.dd_to_work, v -> Destinations.goSaved(a, false));
		home.setOnLongClickListener(v -> {
			Destinations.menu(a, true);
			return true;
		});
		work.setOnLongClickListener(v -> {
			Destinations.menu(a, false);
			return true;
		});
		View car = place(R.drawable.dd_target, R.string.dd_where_car, v -> Destinations.goToCar(a));
		View[] places = {home, work, car,
				nearest(a, R.drawable.dd_fuel, R.string.dd_fuel, R.string.dd_q_fuel),
				nearest(a, R.drawable.dd_park, R.string.dd_park, R.string.dd_q_park),
				nearest(a, R.drawable.dd_bolt, R.string.dd_charge, R.string.dd_q_charge),
				nearest(a, R.drawable.dd_cafe, R.string.dd_cafe, R.string.dd_q_cafe)};
		LinearLayout line = row();
		k.clickable(line, Kit.ASK, 17, v -> {
			if (Navigator.get().getRoute() == null) Destinations.ask(a);
			else a.showFragment(R.id.drive_fragment);
		});
		line.setPadding(k.px(12), 0, k.px(12), 0);
		search = k.icon(R.drawable.dd_search, Kit.CYAN, 0);
		line.addView(search, new LinearLayout.LayoutParams(k.px(17), k.px(17)));
		turn = new TurnView(k.ctx);
		line.addView(turn, new LinearLayout.LayoutParams(k.px(24), k.px(24)));
		where = k.text(13, Kit.DIM, true);
		where.setPadding(k.px(9), 0, 0, 0);
		line.addView(where, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1));
		lp = new LinearLayout.LayoutParams(MATCH_PARENT, k.px(34));
		lp.setMargins(k.px(3), k.px(2), k.px(3), k.px(3));
		p.addView(line, lp);
		onRouteChanged();

		for (int i = 0; i < places.length; i++) {
			if (i % columns == 0) p.addView(line = row(), new LinearLayout.LayoutParams(MATCH_PARENT, k.px(58)));
			lp = new LinearLayout.LayoutParams(0, MATCH_PARENT, 1);
			lp.setMargins(k.px(3), k.px(3), k.px(3), k.px(3));
			line.addView(places[i], lp);
		}

		return p;
	}

	private View nearest(MainActivityDelegate a, @DrawableRes int icon, @StringRes int name,
											 @StringRes int query) {
		return place(icon, name, v -> Destinations.nearest(a, a.getString(query)));
	}

	private View place(@DrawableRes int icon, @StringRes int name, View.OnClickListener click) {
		LinearLayout c = column();
		c.setGravity(Gravity.CENTER);
		k.clickable(c, Kit.TILE, 16, click);
		c.addView(k.icon(icon, Kit.TEXT, 0), new LinearLayout.LayoutParams(k.px(22), k.px(22)));
		TextView t = k.text(11.5f, Kit.DIM, false);
		t.setText(name);
		t.setPadding(0, k.px(4), 0, 0);
		c.addView(t, new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT));
		return c;
	}

	private List<View> apps() {
		MainActivityDelegate a = getActivityDelegate();
		AddonManager m = AddonManager.get();
		List<View> l = new ArrayList<>();
		l.add(app(R.drawable.dd_route, R.string.dd_drive, R.id.drive_fragment));
		if (m.hasAddon(R.id.youtube_fragment)) {
			l.add(app(R.drawable.youtube, R.string.addon_name_youtube,
					v -> a.showFragment(R.id.youtube_fragment, YOUTUBE_URL)));
			l.add(app(R.drawable.dd_music, R.string.dd_yt_music,
					v -> a.showFragment(R.id.youtube_fragment, YT_MUSIC_URL)));
		}
		if (m.hasAddon(R.id.tv_fragment)) l.add(app(R.drawable.tv, R.string.addon_name_tv, R.id.tv_fragment));
		l.add(app(me.aap.utils.R.drawable.folder, R.string.dd_media, R.id.folders_fragment));
		l.add(app(R.drawable.favorite_filled, R.string.favorites, R.id.favorites_fragment));
		l.add(app(R.drawable.playlist, R.string.playlists, R.id.playlists_fragment));
		if (m.hasAddon(R.id.web_browser_fragment)) {
			l.add(app(R.drawable.web, R.string.addon_name_web_browser, R.id.web_browser_fragment));
		}
		return l;
	}

	private View app(@DrawableRes int icon, @StringRes int name, int fragment) {
		return app(icon, name, v -> getActivityDelegate().showFragment(fragment));
	}

	private View app(@DrawableRes int icon, @StringRes int name, View.OnClickListener click) {
		LinearLayout c = column();
		c.setGravity(Gravity.CENTER);
		k.clickable(c, 0, 24, click);
		ImageView i = k.icon(icon, Kit.CYAN, 14);
		i.setBackground(k.glass(30));
		c.addView(i, new LinearLayout.LayoutParams(k.px(58), k.px(58)));
		TextView t = k.text(13, Kit.TEXT, false);
		t.setText(name);
		t.setGravity(Gravity.CENTER);
		t.setPadding(0, k.px(6), 0, 0);
		c.addView(t, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
		return c;
	}

	private void openPlayer() {
		MainActivityDelegate a = getActivityDelegate();
		if ((now == null) || (now.item == null)) a.showFragment(R.id.folders_fragment);
		else a.showFragment(R.id.player_fragment);
	}

	private void toggleFavorite() {
		PlayableItem i = now.item;
		if (i == null) return;
		MediaLib.Favorites f = i.getLib().getFavorites();
		(i.isFavoriteItem() ? f.removeItem(i) : f.addItem(i)).main().thenRun(this::refresh);
	}

	private LinearLayout row() {
		LinearLayout l = new LinearLayout(requireContext());
		l.setGravity(Gravity.CENTER_VERTICAL);
		return l;
	}

	private LinearLayout column() {
		LinearLayout l = new LinearLayout(requireContext());
		l.setOrientation(LinearLayout.VERTICAL);
		return l;
	}
}
