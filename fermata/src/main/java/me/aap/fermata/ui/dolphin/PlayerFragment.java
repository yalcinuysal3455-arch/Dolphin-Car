package me.aap.fermata.ui.dolphin;

import static android.content.pm.PackageManager.PERMISSION_GRANTED;
import static android.support.v4.media.session.PlaybackStateCompat.REPEAT_MODE_ALL;
import static android.support.v4.media.session.PlaybackStateCompat.REPEAT_MODE_NONE;
import static android.support.v4.media.session.PlaybackStateCompat.SHUFFLE_MODE_ALL;
import static android.support.v4.media.session.PlaybackStateCompat.SHUFFLE_MODE_NONE;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.Manifest;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.List;

import me.aap.fermata.R;
import me.aap.fermata.media.lib.MediaLib;
import me.aap.fermata.media.lib.MediaLib.BrowsableItem;
import me.aap.fermata.media.lib.MediaLib.Item;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.utils.async.FutureSupplier;

/**
 * Dolphin: tam ekran medya oynatıcı. Büyük disk (kapak/ilerleme), başlık, süre, oynat/önceki/sonraki,
 * karışık/tekrar düğmeleri ve yanda kaydırılabilir "Sıradaki" listesi (sıradaki TÜM parçalar).
 * Arka planda çalan sese duyarlı dalga efekti bulunur. Medya tarayıcıdaki boş orta alanı doldurur.
 */
public class PlayerFragment extends ImmersiveFragment {
	/** Sıradaki listesinde gösterilecek en fazla parça (tekrar modunda sonsuz döngüyü önler). */
	private static final int MAX_UP_NEXT = 200;
	private Kit k;
	private NowPlaying now;
	private DiscView disc;
	private GaugeWaves waves;
	private WaveLevel waveLevel;
	private TextView title, subtitle;
	private ImageView play, shuffleBtn, repeatBtn;
	private ProgressBar progress;
	private LinearLayout upList, browseList;
	private View upBox, browseBox;
	private TextView tabNext, tabBrowse;
	private final ArrayDeque<BrowsableItem> browseStack = new ArrayDeque<>();
	private BrowsableItem browseCurrent;
	private boolean browseLoaded;
	private String upNextFor;

	@Override
	public int getFragmentId() {
		return R.id.player_fragment;
	}

	@Override
	public CharSequence getTitle() {
		return getResources().getString(R.string.dd_now_playing);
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
		getActivityDelegate().keepScreenOn(true);
		upNextFor = null;
		if (waves != null) {
			waves.start();
			startAudio();
		}
		now.start();
	}

	/** Çalan sese uyumlu dalgalar için ses seviyesini okur (RECORD_AUDIO ister; izin yoksa boşta hareket). */
	private void startAudio() {
		Context ctx = getActivityDelegate().getContext();
		if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.RECORD_AUDIO) == PERMISSION_GRANTED) {
			if (waveLevel == null) waveLevel = new WaveLevel();
			waveLevel.start(l -> {
				if (waves != null) waves.setLevel(l);
			});
		}
	}

	@Override
	protected void onHide() {
		if (now != null) now.stop();
		if (waves != null) waves.stop();
		if (waveLevel != null) {
			waveLevel.release();
			waveLevel = null;
		}
		getActivityDelegate().keepScreenOn(false);
	}

	@Override
	protected void build(FrameLayout root, int w, int h) {
		boolean wide = w >= h * 1.25f;
		k = new Kit(root.getContext(), wide ? Math.min(w / 800f, h / 400f) : w / 400f);
		resetViews();

		// Arka plan: koyu radyal degrade + çalan sese göre kabaran dalgalar.
		waves = new GaugeWaves(root.getContext());
		waves.setMode(GaugeWaves.MODE_WAVES);
		root.addView(waves, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
		waves.setGauge(h * 0.5f, Math.min(w, h) * 0.28f);

		root.addView(topBar(), at(MATCH_PARENT, k.px(56), Gravity.TOP, 0, 0));

		LinearLayout content = new LinearLayout(requireContext());
		content.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
		content.setGravity(Gravity.CENTER);
		content.setPadding(k.px(16), k.px(64), k.px(16), k.px(16));

		// Legacy tam ekran modunda gerçek dokunma kaydırması çalıştığı için "Sıradaki"yi ekran
		// ortasına hizalamaya gerek yok; sütunları dengeliyoruz ki oynatıcı butonları (daha büyük)
		// kırpılmadan sığsın.
		content.addView(playerColumn(wide), lin(wide ? 0 : MATCH_PARENT,
				wide ? MATCH_PARENT : WRAP_CONTENT, wide ? 1f : 0));
		// Dikeyde panel kalan tüm alanı alır (0+weight) ki liste kayabilsin ve oynatıcı taşmasın.
		content.addView(upNextPanel(wide), lin(wide ? 0 : MATCH_PARENT,
				wide ? MATCH_PARENT : 0, 1f));

		root.addView(content, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
	}

	private void resetViews() {
		disc = null;
		title = subtitle = null;
		play = shuffleBtn = repeatBtn = null;
		progress = null;
		upList = browseList = null;
		upBox = browseBox = null;
		tabNext = tabBrowse = null;
		browseStack.clear();
		browseCurrent = null;
		browseLoaded = false;
		upNextFor = null;
	}

	private LinearLayout.LayoutParams lin(int w, int h, float weight) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
		lp.weight = weight;
		return lp;
	}

	private View topBar() {
		LinearLayout bar = new LinearLayout(requireContext());
		bar.setGravity(Gravity.CENTER_VERTICAL);
		bar.setPadding(k.px(14), k.px(8), k.px(14), 0);
		add(bar, k.button(R.drawable.dd_home, Kit.TEXT, Kit.GLASS, 23, 11,
				getString(R.string.dd_home), v -> getActivityDelegate().showFragment(R.id.home_fragment)),
				44, 0);
		TextView t = k.text(16, Kit.TEXT, true);
		t.setText(R.string.dd_now_playing);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f);
		lp.setMarginStart(k.px(12));
		bar.addView(t, lp);
		return bar;
	}

	private View playerColumn(boolean wide) {
		LinearLayout col = new LinearLayout(requireContext());
		col.setOrientation(LinearLayout.VERTICAL);
		col.setGravity(Gravity.CENTER);

		int discSize = wide ? k.px(155) : k.px(210);
		disc = new DiscView(requireContext());
		// Diske tıklanınca çalan içeriğin kendi ekranına dön (video/radyo/TV); ses ise oynatıcıda kal.
		k.clickable(disc, 0, 200, v -> openCurrent());
		LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(discSize, discSize);
		dlp.bottomMargin = k.px(14);
		col.addView(disc, dlp);

		title = k.marquee(22, Kit.TEXT, true);
		title.setGravity(Gravity.CENTER);
		col.addView(title, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

		subtitle = k.marquee(14, Kit.DIM, false);
		subtitle.setGravity(Gravity.CENTER);
		subtitle.setPadding(0, k.px(4), 0, 0);
		col.addView(subtitle, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

		progress = new ProgressBar(requireContext(), null, android.R.attr.progressBarStyleHorizontal);
		progress.setMax(1000);
		progress.setProgressTintList(ColorStateList.valueOf(Kit.CYAN));
		progress.setProgressBackgroundTintList(ColorStateList.valueOf(Kit.TILE));
		LinearLayout.LayoutParams plp =
				new LinearLayout.LayoutParams(wide ? k.px(360) : k.px(300), WRAP_CONTENT);
		plp.topMargin = k.px(16);
		plp.bottomMargin = k.px(8);
		col.addView(progress, plp);

		// Kontroller: 5 buton, sütun genişliğine EŞİT yayılan hücrelerde (her biri ortalanmış, sabit
		// boyutlu). Böylece dikey ve yatay AYNI görünür: yatayda da tam genişlikte, eşit aralıklı,
		// büyük yuvarlak kareler (yarım sütun kalmış gibi sıkışmaz). Oynat butonu dolu aksan ve daha
		// geniş hücre.
		LinearLayout ctrls = new LinearLayout(requireContext());
		ctrls.setGravity(Gravity.CENTER_VERTICAL);
		LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		clp.topMargin = k.px(10);
		int boxFill = Kit.alpha(Kit.DEEP, 0xD8);
		int edge = Kit.alpha(Kit.CYAN, 0xB0);
		shuffleBtn = k.frameButton(R.drawable.shuffle, Kit.TEXT, boxFill, 18, 14, edge, 2,
				getString(R.string.dd_shuffle), v -> toggleShuffle());
		cell(ctrls, shuffleBtn, 1f, 54, 52);
		cell(ctrls, k.frameButton(R.drawable.prev, Kit.TEXT, boxFill, 18, 15, edge, 2,
				getString(R.string.dd_prev), v -> now.skip(false)), 1f, 62, 56);
		play = k.frameButton(R.drawable.play, Kit.DEEP, Kit.CYAN, 20, 18, Kit.alpha(Kit.TEXT, 0x66), 2,
				getString(R.string.dd_play_pause), v -> now.playPause());
		cell(ctrls, play, 1.3f, 84, 64);
		cell(ctrls, k.frameButton(R.drawable.next, Kit.TEXT, boxFill, 18, 15, edge, 2,
				getString(R.string.dd_next), v -> now.skip(true)), 1f, 62, 56);
		repeatBtn = k.frameButton(R.drawable.repeat, Kit.TEXT, boxFill, 18, 14, edge, 2,
				getString(R.string.dd_repeat), v -> toggleRepeat());
		cell(ctrls, repeatBtn, 1f, 54, 52);
		col.addView(ctrls, clp);
		return col;
	}

	private View upNextPanel(boolean wide) {
		LinearLayout p = new LinearLayout(requireContext());
		p.setOrientation(LinearLayout.VERTICAL);
		p.setBackground(k.panel(22));
		p.setPadding(k.px(16), k.px(14), k.px(16), k.px(14));

		// Üstte iki sekme: "Sıradaki" ve "Medya" (klasör gezgini) — sayfadan çıkmadan içerik seç.
		LinearLayout tabs = new LinearLayout(requireContext());
		tabs.setOrientation(LinearLayout.HORIZONTAL);
		tabNext = tab(R.string.dd_up_next, () -> setTab(false));
		tabBrowse = tab(R.string.dd_media, () -> setTab(true));
		LinearLayout.LayoutParams tlp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f);
		tlp.setMarginEnd(k.px(5));
		tabs.addView(tabNext, tlp);
		tlp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f);
		tlp.setMarginStart(k.px(5));
		tabs.addView(tabBrowse, tlp);
		p.addView(tabs, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

		// Sıradaki TÜM parçalar: kaydırılabilir liste.
		upList = new LinearLayout(requireContext());
		upList.setOrientation(LinearLayout.VERTICAL);
		upBox = scrollBox(upList);
		// Klasör gezgini listesi.
		browseList = new LinearLayout(requireContext());
		browseList.setOrientation(LinearLayout.VERTICAL);
		browseBox = scrollBox(browseList);

		LinearLayout.LayoutParams blp = new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f);
		blp.topMargin = k.px(8);
		p.addView(upBox, blp);
		blp = new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f);
		blp.topMargin = k.px(8);
		p.addView(browseBox, blp);
		setTab(false);
		return p;
	}

	private ScrollView scrollBox(LinearLayout content) {
		ScrollView sv = new ScrollView(requireContext());
		sv.setFillViewport(true);
		sv.setVerticalScrollBarEnabled(true);
		sv.addView(content, new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
		return sv;
	}

	private TextView tab(int label, Runnable onClick) {
		TextView t = k.text(13, Kit.DIM, true);
		t.setText(label);
		t.setAllCaps(true);
		t.setGravity(Gravity.CENTER);
		t.setPadding(k.px(14), k.px(9), k.px(14), k.px(9));
		t.setFocusable(true);
		t.setOnClickListener(v -> onClick.run());
		return t;
	}

	private Drawable chipBg(int fill, int stroke) {
		GradientDrawable d = new GradientDrawable();
		d.setColor(fill);
		d.setCornerRadius(k.px(13));
		d.setStroke(Math.max(1, k.px(1.5f)), stroke);
		return d;
	}

	private void setTab(boolean browse) {
		if ((tabNext == null) || (tabBrowse == null)) return;
		tabBrowse.setBackground(chipBg(browse ? Kit.alpha(Kit.CYAN, 0x33) : Kit.TILE,
				browse ? Kit.CYAN : Kit.EDGE));
		tabBrowse.setTextColor(browse ? Kit.CYAN : Kit.DIM);
		tabNext.setBackground(chipBg(!browse ? Kit.alpha(Kit.CYAN, 0x33) : Kit.TILE,
				!browse ? Kit.CYAN : Kit.EDGE));
		tabNext.setTextColor(!browse ? Kit.CYAN : Kit.DIM);
		if (upBox != null) upBox.setVisibility(browse ? View.GONE : View.VISIBLE);
		if (browseBox != null) browseBox.setVisibility(browse ? View.VISIBLE : View.GONE);
		if (browse && !browseLoaded) {
			browseLoaded = true;
			openRoot();
		}
	}

	/** Disk tıklaması: video/radyo/TV ise ilgili ekrana dön; ses ise zaten oynatıcıdayız. */
	private void openCurrent() {
		PlayableItem i = (now == null) ? null : now.item;
		if (i == null) return;
		String id = i.getId();
		if (id.startsWith("dolphinradio")) getActivityDelegate().showFragment(R.id.radio_fragment);
		else if (id.startsWith("tvm3u")) getActivityDelegate().showFragment(R.id.tv_fragment);
		else if (i.isVideo()) getActivityDelegate().showFragment(R.id.folders_fragment);
	}

	/** "DefaultFolders" kök adını kullanıcıya "Medya Klasörü" olarak göster. */
	private CharSequence folderName(CharSequence n) {
		return "DefaultFolders".contentEquals(n) ? getString(R.string.dd_media_folder) : n;
	}

	private void openRoot() {
		browseStack.clear();
		MediaLib lib = getActivityDelegate().getLib();
		if (lib == null) return;
		browseCurrent = lib.getFolders();
		loadBrowse();
	}

	private void enter(BrowsableItem b) {
		if (browseCurrent != null) browseStack.push(browseCurrent);
		browseCurrent = b;
		loadBrowse();
	}

	private void back() {
		if (browseStack.isEmpty()) return;
		browseCurrent = browseStack.pop();
		loadBrowse();
	}

	private void loadBrowse() {
		if ((browseList == null) || (browseCurrent == null)) return;
		browseList.removeAllViews();
		final BrowsableItem cur = browseCurrent;
		if (!browseStack.isEmpty()) {
			BrowsableItem parent = browseStack.peek();
			addBrowseRow("←  " + ((parent == null) ? "" : folderName(parent.getName())), Kit.CYAN, v -> back());
		}
		FutureSupplier<List<Item>> f = cur.getChildren();
		f.main().onSuccess(children -> {
			if (!isActive() || (browseCurrent != cur) || (browseList == null)) return;
			for (Item it : children) {
				if (it instanceof BrowsableItem) {
					BrowsableItem b = (BrowsableItem) it;
					addBrowseRow(folderName(it.getName()) + "   ›", Kit.TEXT, v -> enter(b));
				} else if (it instanceof PlayableItem) {
					PlayableItem pi = (PlayableItem) it;
					addBrowseRow(it.getName().toString(), Kit.TEXT, v ->
							getActivityDelegate().getMediaServiceBinder().playItem(pi));
				}
			}
		});
	}

	private void addBrowseRow(CharSequence label, int color, View.OnClickListener click) {
		TextView row = k.text(16, color, false);
		row.setPadding(k.px(10), k.px(11), k.px(10), k.px(11));
		row.setText(label);
		k.clickable(row, Kit.TILE, 12, click);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		lp.topMargin = k.px(6);
		browseList.addView(row, lp);
	}

	private void toggleShuffle() {
		PlayableItem it = (now == null) ? null : now.item;
		if ((it == null) || (it.getParent() == null)) return;
		boolean on = it.getParent().getPrefs().getShufflePref();
		getActivityDelegate().getMediaServiceBinder().getMediaSessionCallback()
				.onSetShuffleMode(on ? SHUFFLE_MODE_NONE : SHUFFLE_MODE_ALL);
		refresh();
	}

	private void toggleRepeat() {
		PlayableItem it = (now == null) ? null : now.item;
		if ((it == null) || (it.getParent() == null)) return;
		boolean on = it.getParent().getPrefs().getRepeatPref();
		getActivityDelegate().getMediaServiceBinder().getMediaSessionCallback()
				.onSetRepeatMode(on ? REPEAT_MODE_NONE : REPEAT_MODE_ALL);
		refresh();
	}

	private void refresh() {
		if (!isActive() || (now == null)) return;

		if (disc != null) {
			disc.setArt(now.art, now.icon);
			disc.setState(now.getProgress(), now.playing);
		}
		if (waves != null) waves.setPlaying(now.playing);
		if (play != null) play.setImageResource(now.playing ? R.drawable.pause : R.drawable.play);
		if (progress != null) progress.setProgress(Math.round(now.getProgress() * 1000));

		String name = (now.item == null) ? getString(R.string.dd_idle) : now.title.toString();
		if ((title != null) && !name.contentEquals(title.getText())) title.setText(name);
		if (subtitle != null) {
			String sub = now.subtitle.toString();
			if (now.duration > 0) {
				sub = NowPlaying.time(now.position) + " / " + NowPlaying.time(now.duration) +
						(sub.isEmpty() ? "" : "  ·  " + sub);
			}
			subtitle.setText(sub);
			subtitle.setVisibility(sub.isEmpty() ? View.GONE : View.VISIBLE);
		}

		boolean shuffle = false, repeat = false;
		if ((now.item != null) && (now.item.getParent() != null)) {
			var prefs = now.item.getParent().getPrefs();
			shuffle = prefs.getShufflePref();
			repeat = prefs.getRepeatPref();
		}
		if (shuffleBtn != null) {
			shuffleBtn.setImageResource(shuffle ? R.drawable.shuffle_filled : R.drawable.shuffle);
			shuffleBtn.setImageTintList(ColorStateList.valueOf(shuffle ? Kit.CYAN : Kit.TEXT));
		}
		if (repeatBtn != null) {
			repeatBtn.setImageResource(repeat ? R.drawable.repeat_filled : R.drawable.repeat);
			repeatBtn.setImageTintList(ColorStateList.valueOf(repeat ? Kit.CYAN : Kit.TEXT));
		}

		String id = (now.item == null) ? null : now.item.getId();
		if (((id == null) ? (upNextFor != null) : !id.equals(upNextFor))) {
			upNextFor = id;
			clearUpNext();
			if (now.item != null) {
				HashSet<String> seen = new HashSet<>();
				seen.add(id);
				fetchNext(now.item, 0, id, seen);
			}
		}
	}

	private void clearUpNext() {
		if (upList != null) upList.removeAllViews();
	}

	private void fetchNext(PlayableItem from, int idx, String forId, HashSet<String> seen) {
		if ((from == null) || (upList == null) || (idx >= MAX_UP_NEXT)) return;
		from.getNextPlayable().main().onSuccess(n -> {
			if (!isActive() || (n == null) || (upList == null)) return;
			if ((now == null) || (now.item == null) || !now.item.getId().equals(forId)) return;
			if (!seen.add(n.getId())) return; // tekrar modunda başa döndük: dur
			TextView row = k.text(16, Kit.TEXT, false);
			row.setPadding(k.px(10), k.px(11), k.px(10), k.px(11));
			row.setText((idx + 1) + ".  " + n.getName());
			k.clickable(row, Kit.TILE, 12, v ->
					getActivityDelegate().getMediaServiceBinder().playItem(n));
			LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
			lp.topMargin = k.px(6);
			upList.addView(row, lp);
			fetchNext(n, idx + 1, forId, seen);
		});
	}

	private FrameLayout.LayoutParams at(int w, int h, int gravity, float mx, float my) {
		FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h, gravity);
		lp.setMargins(k.px(mx), k.px(my), k.px(mx), k.px(my));
		return lp;
	}

	/** Kontrol butonunu, satırda EŞİT paya sahip bir hücreye ortalar (sabit boyut, taşmaz). */
	private void cell(LinearLayout row, View v, float weight, float w, float h) {
		FrameLayout c = new FrameLayout(requireContext());
		c.addView(v, new FrameLayout.LayoutParams(k.px(w), k.px(h), Gravity.CENTER));
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, weight);
		row.addView(c, lp);
	}

	private void add(LinearLayout row, View v, float size, float left) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(k.px(size), k.px(size));
		lp.setMargins(k.px(left), 0, 0, 0);
		row.addView(v, lp);
	}

	/** Geniş çip butonlar için (genişlik ≠ yükseklik). */
	private void add(LinearLayout row, View v, float w, float h, float left) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(k.px(w), k.px(h));
		lp.setMargins(k.px(left), 0, 0, 0);
		row.addView(v, lp);
	}
}
