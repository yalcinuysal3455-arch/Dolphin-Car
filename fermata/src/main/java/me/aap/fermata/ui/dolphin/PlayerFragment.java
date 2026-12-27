package me.aap.fermata.ui.dolphin;

import static android.support.v4.media.session.PlaybackStateCompat.REPEAT_MODE_ALL;
import static android.support.v4.media.session.PlaybackStateCompat.REPEAT_MODE_NONE;
import static android.support.v4.media.session.PlaybackStateCompat.SHUFFLE_MODE_ALL;
import static android.support.v4.media.session.PlaybackStateCompat.SHUFFLE_MODE_NONE;
import static android.view.ViewGroup.LayoutParams.MATCH_PARENT;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ProgressBar;
import android.widget.TextView;

import me.aap.fermata.R;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.fermata.ui.activity.MainActivityDelegate;

/**
 * Dolphin: tam ekran medya oynatıcı. Büyük disk (kapak/ilerleme), başlık, süre, oynat/önceki/sonraki,
 * karışık/tekrar düğmeleri ve yanda "Sıradaki" parçalar. Medya tarayıcıdaki boş orta alanı doldurur.
 */
public class PlayerFragment extends ImmersiveFragment {
	private Kit k;
	private NowPlaying now;
	private DiscView disc;
	private TextView title, subtitle;
	private ImageView play, shuffleBtn, repeatBtn;
	private ProgressBar progress;
	private TextView[] upRows = new TextView[0];
	private PlayableItem[] upItems = new PlayableItem[0];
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
		now.start();
	}

	@Override
	protected void onHide() {
		if (now != null) now.stop();
		getActivityDelegate().keepScreenOn(false);
	}

	@Override
	protected void build(FrameLayout root, int w, int h) {
		boolean wide = w >= h * 1.25f;
		k = new Kit(root.getContext(), wide ? Math.min(w / 800f, h / 400f) : w / 400f);
		root.setBackgroundColor(Kit.DEEP);
		resetViews();

		root.addView(topBar(), at(MATCH_PARENT, k.px(56), Gravity.TOP, 0, 0));

		LinearLayout content = new LinearLayout(requireContext());
		content.setOrientation(wide ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
		content.setGravity(Gravity.CENTER);
		content.setPadding(k.px(16), k.px(64), k.px(16), k.px(16));

		content.addView(playerColumn(wide), lin(wide ? 0 : MATCH_PARENT,
				wide ? MATCH_PARENT : WRAP_CONTENT, wide ? 1.3f : 0));
		content.addView(upNextPanel(wide), lin(wide ? 0 : MATCH_PARENT,
				wide ? MATCH_PARENT : WRAP_CONTENT, wide ? 1f : 0));

		root.addView(content, new FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT));
	}

	private void resetViews() {
		disc = null;
		title = subtitle = null;
		play = shuffleBtn = repeatBtn = null;
		progress = null;
		upRows = new TextView[0];
		upItems = new PlayableItem[0];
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

		int discSize = wide ? k.px(190) : k.px(210);
		disc = new DiscView(requireContext());
		LinearLayout.LayoutParams dlp = new LinearLayout.LayoutParams(discSize, discSize);
		dlp.bottomMargin = k.px(14);
		col.addView(disc, dlp);

		title = k.marquee(22, Kit.TEXT, true);
		title.setGravity(Gravity.CENTER);
		col.addView(title, new LinearLayout.LayoutParams(wide ? k.px(430) : MATCH_PARENT, WRAP_CONTENT));

		subtitle = k.marquee(14, Kit.DIM, false);
		subtitle.setGravity(Gravity.CENTER);
		subtitle.setPadding(0, k.px(4), 0, 0);
		col.addView(subtitle, new LinearLayout.LayoutParams(wide ? k.px(430) : MATCH_PARENT, WRAP_CONTENT));

		progress = new ProgressBar(requireContext(), null, android.R.attr.progressBarStyleHorizontal);
		progress.setMax(1000);
		progress.setProgressTintList(ColorStateList.valueOf(Kit.CYAN));
		progress.setProgressBackgroundTintList(ColorStateList.valueOf(Kit.TILE));
		LinearLayout.LayoutParams plp =
				new LinearLayout.LayoutParams(wide ? k.px(360) : k.px(300), WRAP_CONTENT);
		plp.topMargin = k.px(14);
		plp.bottomMargin = k.px(6);
		col.addView(progress, plp);

		LinearLayout ctrls = new LinearLayout(requireContext());
		ctrls.setGravity(Gravity.CENTER_VERTICAL);
		LinearLayout.LayoutParams clp = new LinearLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
		clp.topMargin = k.px(8);
		shuffleBtn = k.button(R.drawable.shuffle, Kit.TEXT, Kit.GLASS, 22, 12,
				getString(R.string.dd_shuffle), v -> toggleShuffle());
		add(ctrls, shuffleBtn, 46, 0);
		add(ctrls, k.button(R.drawable.prev, Kit.TEXT, Kit.GLASS, 26, 13,
				getString(R.string.dd_prev), v -> now.skip(false)), 52, 14);
		play = k.button(R.drawable.play, Kit.DEEP, Kit.CYAN, 30, 16,
				getString(R.string.dd_play_pause), v -> now.playPause());
		add(ctrls, play, 64, 14);
		add(ctrls, k.button(R.drawable.next, Kit.TEXT, Kit.GLASS, 26, 13,
				getString(R.string.dd_next), v -> now.skip(true)), 52, 14);
		repeatBtn = k.button(R.drawable.repeat, Kit.TEXT, Kit.GLASS, 22, 12,
				getString(R.string.dd_repeat), v -> toggleRepeat());
		add(ctrls, repeatBtn, 46, 14);
		col.addView(ctrls, clp);
		return col;
	}

	private View upNextPanel(boolean wide) {
		LinearLayout p = new LinearLayout(requireContext());
		p.setOrientation(LinearLayout.VERTICAL);
		p.setBackground(k.panel(22));
		p.setPadding(k.px(16), k.px(14), k.px(16), k.px(14));

		TextView head = k.text(13, Kit.DIM, true);
		head.setText(R.string.dd_up_next);
		head.setAllCaps(true);
		p.addView(head, new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT));

		int n = wide ? 5 : 3;
		upRows = new TextView[n];
		upItems = new PlayableItem[n];
		for (int i = 0; i < n; i++) {
			TextView row = k.text(15, Kit.TEXT, false);
			row.setPadding(k.px(8), k.px(10), k.px(8), k.px(10));
			final int idx = i;
			k.clickable(row, Kit.TILE, 12, v -> {
				PlayableItem it = (idx < upItems.length) ? upItems[idx] : null;
				if (it != null) getActivityDelegate().getMediaServiceBinder().playItem(it);
			});
			row.setVisibility(View.GONE);
			LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT);
			lp.topMargin = k.px(6);
			p.addView(row, lp);
			upRows[i] = row;
		}
		return p;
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
			if (now.item != null) fetchNext(now.item, 0, id);
		}
	}

	private void clearUpNext() {
		for (int i = 0; i < upRows.length; i++) {
			upItems[i] = null;
			if (upRows[i] != null) upRows[i].setVisibility(View.GONE);
		}
	}

	private void fetchNext(PlayableItem from, int idx, String forId) {
		if ((from == null) || (idx >= upRows.length)) return;
		from.getNextPlayable().main().onSuccess(n -> {
			if (!isActive() || (n == null)) return;
			if ((now == null) || (now.item == null) || !now.item.getId().equals(forId)) return;
			if (idx >= upRows.length) return;
			upItems[idx] = n;
			upRows[idx].setText((idx + 1) + ".  " + n.getName());
			upRows[idx].setVisibility(View.VISIBLE);
			fetchNext(n, idx + 1, forId);
		});
	}

	private FrameLayout.LayoutParams at(int w, int h, int gravity, float mx, float my) {
		FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(w, h, gravity);
		lp.setMargins(k.px(mx), k.px(my), k.px(mx), k.px(my));
		return lp;
	}

	private void add(LinearLayout row, View v, float size, float left) {
		LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(k.px(size), k.px(size));
		lp.setMargins(k.px(left), 0, 0, 0);
		row.addView(v, lp);
	}
}
