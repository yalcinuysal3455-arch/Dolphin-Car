package me.aap.fermata.ui.dolphin;

import static android.content.ContentResolver.SCHEME_ANDROID_RESOURCE;

import android.graphics.Bitmap;
import android.net.Uri;
import android.os.Handler;
import android.os.Looper;
import android.support.v4.media.MediaDescriptionCompat;

import androidx.annotation.Nullable;

import java.util.Objects;

import me.aap.fermata.R;
import me.aap.fermata.media.engine.MediaEngine;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.fermata.media.service.FermataServiceUiBinder;
import me.aap.fermata.ui.activity.MainActivityDelegate;

/** Watches the player while the screen is visible. */
class NowPlaying {
	private final MainActivityDelegate activity;
	private final Runnable listener;
	private final Handler handler = new Handler(Looper.getMainLooper());
	private final Runnable tick = this::tick;
	private boolean started;
	@Nullable
	PlayableItem item;
	@Nullable
	Bitmap art;
	int icon = R.drawable.dd_music;
	CharSequence title = "";
	CharSequence subtitle = "";
	boolean playing;
	long position;
	long duration;

	NowPlaying(MainActivityDelegate activity, Runnable listener) {
		this.activity = activity;
		this.listener = listener;
	}

	void start() {
		if (started) return;
		started = true;
		tick();
	}

	void stop() {
		started = false;
		handler.removeCallbacks(tick);
	}

	float getProgress() {
		return (duration > 0) ? (float) position / duration : 0;
	}

	void playPause() {
		activity.getMediaServiceBinder().onPlayPauseButtonClick();
		refreshSoon();
	}

	void skip(boolean next) {
		activity.getMediaServiceBinder().onPrevNextButtonClick(next);
		refreshSoon();
	}

	private void refreshSoon() {
		handler.removeCallbacks(tick);
		handler.postDelayed(tick, 200);
	}

	private void tick() {
		if (!started) return;
		handler.removeCallbacks(tick);
		handler.postDelayed(tick, 1000);
		FermataServiceUiBinder b = activity.getMediaServiceBinder();
		PlayableItem i = b.getMediaSessionCallback().getCurrentItem();
		if (i == null) i = b.getCurrentItem();
		playing = b.isPlaying();
		if (!Objects.equals(i, item)) setItem(i);

		MediaEngine eng = b.getCurrentEngine();
		if ((eng != null) && (item != null) && (eng.getSource() == item)) {
			eng.getPosition().main().onSuccess(p -> position = p);
			eng.getDuration().main().onSuccess(d -> duration = d);
		}

		listener.run();
	}

	private void setItem(@Nullable PlayableItem i) {
		item = i;
		art = null;
		position = duration = 0;
		title = (i == null) ? "" : i.getName();
		subtitle = "";
		icon = ((i != null) && i.isVideo()) ? R.drawable.video : R.drawable.dd_music;
		if (i == null) return;

		i.getMediaDescription().main().onSuccess(md -> {
			if (item == i) setDescription(i, md);
		});
	}

	private void setDescription(PlayableItem i, MediaDescriptionCompat md) {
		if (md.getTitle() != null) title = md.getTitle();
		if (md.getSubtitle() != null) subtitle = md.getSubtitle();
		if (started) listener.run();
		Uri uri = md.getIconUri();
		if ((uri == null) || SCHEME_ANDROID_RESOURCE.equals(uri.getScheme())) return;
		i.getLib().getBitmap(uri.toString(), true, true).main().onSuccess(bm -> {
			if ((item != i) || (bm == null)) return;
			art = bm;
			if (started) listener.run();
		});
	}

	static String time(long ms) {
		long s = ms / 1000;
		return (s >= 3600) ? String.format(java.util.Locale.US, "%d:%02d:%02d", s / 3600, s / 60 % 60,
				s % 60) : String.format(java.util.Locale.US, "%02d:%02d", s / 60, s % 60);
	}
}
