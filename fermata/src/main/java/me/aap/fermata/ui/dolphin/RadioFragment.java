package me.aap.fermata.ui.dolphin;

import static android.content.pm.PackageManager.PERMISSION_GRANTED;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.Manifest;
import android.content.Context;
import android.graphics.drawable.GradientDrawable;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;

import me.aap.fermata.R;
import me.aap.fermata.media.lib.MediaLib;
import me.aap.fermata.media.lib.MediaLib.Item;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.fermata.media.lib.RadioItem;
import me.aap.fermata.media.lib.RadioRoot;
import me.aap.utils.async.FutureSupplier;

/**
 * Dolphin: internet radyosu ekranı. Solda (yatayda) / üstte (dikeyde) çalan istasyon paneli (büyük
 * radyo rozeti, isim, CANLI, önceki/oynat/sonraki + favori). Diğer tarafta arama kutusu,
 * Tümü/Favoriler sekmeleri, Ana Sayfa düğmesi ve kaydırılabilir istasyon listesi. Radyo medya
 * oturumu üzerinden çalındığından ana ekran/sürüş ön izlemelerinde TV/Medya gibi görünür.
 */
public class RadioFragment extends ImmersiveFragment {
	private static final String PREFS = "dolphin_radio";
	private static final String PREF_FAV = "fav";
	private Kit k;
	private NowPlaying now;
	private GaugeWaves waves;
	private WaveLevel waveLevel;
	private final List<RadioItem> all = new ArrayList<>();
	private LinearLayout listBox;
	private TextView nowName, liveBadge, tabAll, tabFav;
	private ImageView play, favBtn;
	private String query = "";
	private boolean favTab;
	private String shownCurId = "\u0000";

	@Override
	public int getFragmentId() {
		return R.id.radio_fragment;
	}

	@Override
	public CharSequence getTitle() {
		return getResources().getString(R.string.dd_radio);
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
		if (waves != null) {
			waves.start();
			startAudio();
		}
		now.start();
	}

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
		loadStations();

		waves = new GaugeWaves(root.getContext());
		waves.setMode(GaugeWaves.MODE_WAVES);
		root.addView(waves, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
		waves.setGauge(h * 0.5f, Math.min(w, h) * 0.28f);

		root.addView(topBar(), at(MATCH_PARENT, k.px(56), Gravity.TOP, 0, 0));

		LinearLayout content = new LinearLayout(requireContext());
		content.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
		content.setGravity(Gravity.CENTER);
		content.setPadding(k.px(16), k.px(64), k.px(16), k.px(16));

		content.addView(nowPanel(wide), lin(wide ? 0 : MATCH_PARENT,
				wide ? MATCH_PARENT : WRAP_CONTENT, wide ? 1f : 0));
		content.addView(listPanel(wide), lin(wide ? 0 : MATCH_PARENT,
				wide ? MATCH_PARENT : 0, wide ? 1.15f : 1f));

		root.addView(content, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
		refresh();
	}

	private void resetViews() {
		listBox = null;
		nowName = liveBadge = tabAll = tabFav = null;
		play = favBtn = null;
	}

	private void loadStations() {
		all.clear();
		MediaLib lib = getActivityDelegate().getLib();
		if (lib == null) return;
		// listChildren() completed() döndüğü için onSuccess hemen ana iş parçacığında çalışır.
		FutureSupplier<List<Item>> f = RadioRoot.get(lib).getUnsortedChildren();
		f.main().onSuccess(children -> {
			all.clear();
			for (Item it : children) if (it instanceof RadioItem) all.add((RadioItem) it);
		});
	}

	private View topBar() {
		LinearLayout bar = new LinearLayout(requireContext());
		bar.setGravity(Gravity.CENTER_VERTICAL);
		bar.setPadding(k.px(14), k.px(8), k.px(14), 0);
		addSq(bar, k.button(R.drawable.dd_home, Kit.TEXT, Kit.GLASS, 23, 11,
				getString(R.string.dd_home), v -> getActivityDelegate().showFragment(R.id.home_fragment)),
				44, 0);
		TextView t = k.text(16, Kit.TEXT, true);
		t.setText(R.string.dd_radio);
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f);
		lp.setMarginStart(k.px(12));
		bar.addView(t, lp);
		return bar;
	}

	private View nowPanel(boolean wide) {
		LinearLayout col = new LinearLayout(requireContext());
		col.setOrientation(LinearLayout.VERTICAL);
		col.setGravity(Gravity.CENTER);
		if (!wide) col.setPadding(0, 0, 0, k.px(10));

		int badge = wide ? k.px(150) : k.px(130);
		FrameLayout disc = new FrameLayout(requireContext());
		GradientDrawable circle = new GradientDrawable();
		circle.setShape(GradientDrawable.OVAL);
		circle.setColor(Kit.alpha(Kit.CYAN, 0x22));
		circle.setStroke(Math.max(1, k.px(2)), Kit.alpha(Kit.CYAN, 0xAA));
		disc.setBackground(circle);
		ImageView ic = k.icon(R.drawable.dd_radio, Kit.CYAN, 0);
		FrameLayout.LayoutParams ilp = new FrameLayout.LayoutParams(badge / 2, badge / 2, Gravity.CENTER);
		disc.addView(ic, ilp);
		LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(badge, badge);
		dlp.bottomMargin = k.px(12);
		col.addView(disc, dlp);

		liveBadge = k.text(11, Kit.TEXT, true);
		liveBadge.setText(R.string.dd_radio_live);
		liveBadge.setAllCaps(true);
		liveBadge.setGravity(Gravity.CENTER);
		liveBadge.setPadding(k.px(12), k.px(4), k.px(12), k.px(4));
		GradientDrawable lb = new GradientDrawable();
		lb.setColor(Kit.alpha(Kit.CORAL, 0x33));
		lb.setCornerRadius(k.px(10));
		lb.setStroke(Math.max(1, k.px(1)), Kit.CORAL);
		liveBadge.setBackground(lb);
		liveBadge.setTextColor(Kit.CORAL);
		liveBadge.setVisibility(View.INVISIBLE);
		LinearLayout.LayoutParams lblp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
		lblp.bottomMargin = k.px(10);
		col.addView(liveBadge, lblp);

		nowName = k.marquee(20, Kit.TEXT, true);
		nowName.setGravity(Gravity.CENTER);
		nowName.setText(R.string.dd_radio);
		col.addView(nowName, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

		LinearLayout ctrls = new LinearLayout(requireContext());
		ctrls.setGravity(Gravity.CENTER_VERTICAL);
		LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
		clp.topMargin = k.px(16);
		int boxFill = Kit.alpha(Kit.DEEP, 0xD8);
		int edge = Kit.alpha(Kit.CYAN, 0xB0);
		add(ctrls, k.frameButton(R.drawable.prev, Kit.TEXT, boxFill, 18, 15, edge, 2,
				getString(R.string.dd_prev), v -> {
					if (now != null) now.skip(false);
				}), 62, 56, 0);
		play = k.frameButton(R.drawable.play, Kit.DEEP, Kit.CYAN, 20, 18, Kit.alpha(Kit.TEXT, 0x66), 2,
				getString(R.string.dd_play_pause), v -> {
					if (now != null) now.playPause();
				});
		add(ctrls, play, 84, 64, 10);
		add(ctrls, k.frameButton(R.drawable.next, Kit.TEXT, boxFill, 18, 15, edge, 2,
				getString(R.string.dd_next), v -> {
					if (now != null) now.skip(true);
				}), 62, 56, 10);
		favBtn = k.frameButton(R.drawable.favorite, Kit.TEXT, boxFill, 18, 14, edge, 2,
				getString(R.string.favorites), v -> toggleFav(currentStation()));
		add(ctrls, favBtn, 54, 52, 10);
		col.addView(ctrls, clp);
		return col;
	}

	private View listPanel(boolean wide) {
		LinearLayout p = new LinearLayout(requireContext());
		p.setOrientation(LinearLayout.VERTICAL);
		p.setBackground(k.panel(22));
		p.setPadding(k.px(16), k.px(14), k.px(16), k.px(14));

		// Arama kutusu.
		EditText search = new EditText(requireContext());
		search.setHint(R.string.dd_radio_search);
		search.setSingleLine(true);
		search.setTextColor(Kit.TEXT);
		search.setHintTextColor(Kit.DIM);
		search.setTextSize(15);
		search.setPadding(k.px(14), k.px(10), k.px(14), k.px(10));
		GradientDrawable sbg = new GradientDrawable();
		sbg.setColor(Kit.TILE);
		sbg.setCornerRadius(k.px(12));
		sbg.setStroke(Math.max(1, k.px(1)), Kit.EDGE);
		search.setBackground(sbg);
		search.addTextChangedListener(new TextWatcher() {
			public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
			public void onTextChanged(CharSequence s, int a, int b, int c) {}
			public void afterTextChanged(Editable e) {
				query = e.toString();
				buildList();
			}
		});
		p.addView(search, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

		// Sekmeler: Tümü / Favoriler + Ana Sayfa düğmesi.
		LinearLayout tabs = new LinearLayout(requireContext());
		tabs.setOrientation(LinearLayout.HORIZONTAL);
		tabs.setGravity(Gravity.CENTER_VERTICAL);
		LinearLayout.LayoutParams tp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		tp.topMargin = k.px(10);
		tabAll = chip(R.string.dd_radio_all, () -> {
			favTab = false;
			updateTabs();
			buildList();
		});
		tabFav = chip(R.string.favorites, () -> {
			favTab = true;
			updateTabs();
			buildList();
		});
		LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
		clp.setMarginEnd(k.px(8));
		tabs.addView(tabAll, clp);
		tabs.addView(tabFav, clp);
		View spacer = new View(requireContext());
		tabs.addView(spacer, new LinearLayout.LayoutParams(0, 1, 1f));
		addSq(tabs, k.button(R.drawable.dd_home, Kit.TEXT, Kit.GLASS, 22, 10,
				getString(R.string.dd_home), v -> getActivityDelegate().showFragment(R.id.home_fragment)),
				42, 0);
		p.addView(tabs, tp);

		// İstasyon listesi (kaydırılabilir).
		listBox = new LinearLayout(requireContext());
		listBox.setOrientation(LinearLayout.VERTICAL);
		ScrollView sv = new ScrollView(requireContext());
		sv.setFillViewport(true);
		sv.addView(listBox, new FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
		LinearLayout.LayoutParams svlp = new LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f);
		svlp.topMargin = k.px(10);
		p.addView(sv, svlp);

		updateTabs();
		buildList();
		return p;
	}

	private TextView chip(int label, Runnable onClick) {
		TextView t = k.text(13, Kit.DIM, true);
		t.setText(label);
		t.setAllCaps(true);
		t.setGravity(Gravity.CENTER);
		t.setPadding(k.px(16), k.px(9), k.px(16), k.px(9));
		t.setFocusable(true);
		t.setOnClickListener(v -> onClick.run());
		return t;
	}

	private void updateTabs() {
		if ((tabAll == null) || (tabFav == null)) return;
		styleChip(tabAll, !favTab);
		styleChip(tabFav, favTab);
	}

	private void styleChip(TextView t, boolean on) {
		GradientDrawable d = new GradientDrawable();
		d.setColor(on ? Kit.alpha(Kit.CYAN, 0x33) : Kit.TILE);
		d.setCornerRadius(k.px(13));
		d.setStroke(Math.max(1, k.px(1.5f)), on ? Kit.CYAN : Kit.EDGE);
		t.setBackground(d);
		t.setTextColor(on ? Kit.CYAN : Kit.DIM);
	}

	private void buildList() {
		if (listBox == null) return;
		String curId = currentStationId();
		shownCurId = (curId == null) ? "" : curId;
		listBox.removeAllViews();
		Set<String> favs = favs();
		String q = query.trim().toLowerCase(Locale.getDefault());
		int shown = 0;
		for (RadioItem st : all) {
			if (favTab && !favs.contains(st.getId())) continue;
			if (!q.isEmpty() && !st.getName().toLowerCase(Locale.getDefault()).contains(q)) continue;
			addStationRow(st, favs.contains(st.getId()), st.getId().equals(curId));
			shown++;
		}
		if (shown == 0) {
			TextView empty = k.text(14, Kit.DIM, false);
			empty.setText(favTab ? R.string.dd_radio_empty : R.string.dd_radio_search);
			empty.setSingleLine(false);
			empty.setGravity(Gravity.CENTER);
			empty.setPadding(k.px(10), k.px(24), k.px(10), k.px(24));
			listBox.addView(empty, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));
		}
	}

	private void addStationRow(RadioItem st, boolean fav, boolean playing) {
		LinearLayout row = new LinearLayout(requireContext());
		row.setOrientation(LinearLayout.HORIZONTAL);
		row.setGravity(Gravity.CENTER_VERTICAL);
		row.setPadding(k.px(10), k.px(10), k.px(8), k.px(10));
		k.clickable(row, playing ? Kit.alpha(Kit.CYAN, 0x26) : Kit.TILE, 12,
				v -> getActivityDelegate().getMediaServiceBinder().playItem(st));

		ImageView ic = k.icon(R.drawable.dd_radio, playing ? Kit.CYAN : Kit.TEXT, 0);
		LinearLayout.LayoutParams iclp = new LinearLayout.LayoutParams(k.px(24), k.px(24));
		iclp.setMarginEnd(k.px(12));
		row.addView(ic, iclp);

		TextView name = k.text(16, playing ? Kit.CYAN : Kit.TEXT, playing);
		name.setSingleLine(true);
		row.addView(name, new LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f));
		name.setText(st.getName());

		ImageView star = k.icon(fav ? R.drawable.favorite_filled : R.drawable.favorite,
				fav ? Kit.CYAN : Kit.DIM, 0);
		k.clickable(star, 0, 0, v -> toggleFav(st));
		LinearLayout.LayoutParams slp = new LinearLayout.LayoutParams(k.px(26), k.px(26));
		slp.setMarginStart(k.px(8));
		row.addView(star, slp);

		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
		lp.topMargin = k.px(6);
		listBox.addView(row, lp);
	}

	private android.content.SharedPreferences prefs() {
		return requireContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
	}

	private Set<String> favs() {
		return new HashSet<>(prefs().getStringSet(PREF_FAV, new HashSet<>()));
	}

	private void toggleFav(RadioItem st) {
		if (st == null) return;
		Set<String> f = favs();
		if (!f.remove(st.getId())) f.add(st.getId());
		prefs().edit().putStringSet(PREF_FAV, f).apply();
		buildList();
		updateFavBtn();
	}

	private String currentStationId() {
		RadioItem st = currentStation();
		return (st == null) ? null : st.getId();
	}

	private RadioItem currentStation() {
		if ((now == null) || (now.item == null)) return null;
		String id = now.item.getId();
		for (RadioItem st : all) if (st.getId().equals(id)) return st;
		return null;
	}

	private void updateFavBtn() {
		if (favBtn == null) return;
		RadioItem st = currentStation();
		boolean fav = (st != null) && favs().contains(st.getId());
		favBtn.setImageResource(fav ? R.drawable.favorite_filled : R.drawable.favorite);
		favBtn.setImageTintList(android.content.res.ColorStateList.valueOf(fav ? Kit.CYAN : Kit.TEXT));
	}

	private void refresh() {
		if (!isActive() || (now == null)) return;
		if (waves != null) waves.setPlaying(now.playing);
		if (play != null) play.setImageResource(now.playing ? R.drawable.pause : R.drawable.play);

		RadioItem st = currentStation();
		boolean onRadio = (st != null);
		if (nowName != null)
			nowName.setText(onRadio ? st.getName() : getString(R.string.dd_radio));
		if (liveBadge != null)
			liveBadge.setVisibility((onRadio && now.playing) ? View.VISIBLE : View.INVISIBLE);
		updateFavBtn();
		// Listeyi her tik'te değil, yalnızca çalan istasyon değişince yeniden kur (vurgu güncellensin).
		String curId = (currentStationId() == null) ? "" : currentStationId();
		if (!curId.equals(shownCurId)) buildList();
	}

	// -- yardımcılar (PlayerFragment ile aynı) --

	private LinearLayout.LayoutParams lin(int w, int h, float weight) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(w, h);
		lp.weight = weight;
		return lp;
	}

	private FrameLayout.LayoutParams at(int w, int h, int gravity, float mx, float my) {
		FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h, gravity);
		lp.setMargins(k.px(mx), k.px(my), k.px(mx), k.px(my));
		return lp;
	}

	private void addSq(LinearLayout row, View v, float size, float left) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(k.px(size), k.px(size));
		lp.setMargins(k.px(left), 0, 0, 0);
		row.addView(v, lp);
	}

	private void add(LinearLayout row, View v, float w, float h, float left) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(k.px(w), k.px(h));
		lp.setMargins(k.px(left), 0, 0, 0);
		row.addView(v, lp);
	}
}
