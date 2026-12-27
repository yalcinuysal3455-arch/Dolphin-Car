package me.aap.fermata.ui.activity;

import static android.media.AudioAttributes.CONTENT_TYPE_SPEECH;
import static android.media.AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE;
import static android.view.ViewGroup.LayoutParams.WRAP_CONTENT;
import static androidx.constraintlayout.widget.ConstraintLayout.LayoutParams.PARENT_ID;
import static me.aap.fermata.media.pref.PlaybackControlPrefs.TIME_UNIT_SECOND;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.speech.SpeechRecognizer;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;
import android.text.format.DateFormat;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.IdRes;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;
import androidx.appcompat.widget.AppCompatTextView;
import androidx.constraintlayout.widget.ConstraintLayout;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.net.HttpURLConnection;
import java.net.URL;
import java.net.URLEncoder;
import java.util.ArrayList;
import java.util.Date;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

import me.aap.fermata.R;
import me.aap.fermata.addon.AddonManager;
import me.aap.fermata.drive.DriveTracker;
import me.aap.fermata.drive.Navigator;
import me.aap.fermata.drive.Route;
import me.aap.fermata.drive.Weather;
import me.aap.fermata.media.lib.MediaLib.PlayableItem;
import me.aap.fermata.media.service.MediaSessionCallback;
import me.aap.fermata.ui.dolphin.Destinations;
import me.aap.fermata.ui.dolphin.HomeFragment;
import me.aap.fermata.ui.dolphin.Kit;
import me.aap.utils.app.App;
import me.aap.utils.log.Log;

/** Executes the voice commands and answers: always shows the answer and speaks it if possible. */
public class Assistant {
	private static final Pattern VIDEO_ID = Pattern.compile("\"videoId\":\"([\\w-]{11})\"");
	private final MainActivityDelegate activity;
	private final VoiceCommandHandler handler;
	private final List<Runnable> afterSpeech = new ArrayList<>();
	@Nullable
	private TextToSpeech tts;
	private boolean ttsReady;
	@Nullable
	private String pendingSpeech;
	private boolean speaking;
	private int utterance;
	private boolean secondTry;
	@Nullable
	private TextView bubble;
	private final Runnable hideBubble = this::hideBubble;
	@Nullable
	private Object focusRequest;

	/** The recognizer error. */
	static final class SpeechException extends IOException {
		final int code;

		SpeechException(int code) {
			super("Speech recognition failed with error code " + code);
			this.code = code;
		}
	}

	Assistant(MainActivityDelegate activity) {
		this.activity = activity;
		handler = new VoiceCommandHandler(activity);
	}

	void updateWordSubst() {
		handler.updateWordSubst();
	}

	/** Loads the speech engine in advance, while the user is speaking. */
	void prepare() {
		stopSpeaking();
		if (tts != null) return;
		tts = new TextToSpeech(activity.getContext().getApplicationContext(),
				s -> App.get().run(() -> onTtsInit(s)));
	}

	private void onTtsInit(int status) {
		if (tts == null) return;
		Locale l = Locale.forLanguageTag(activity.getPrefs().getVoiceControlLang(activity));
		int r = (status == TextToSpeech.SUCCESS) ? tts.setLanguage(l) : TextToSpeech.ERROR;
		String s = pendingSpeech;
		pendingSpeech = null;

		if (r < TextToSpeech.LANG_AVAILABLE) {
			Log.w("Text to speech is not available for ", l, ": ", status, ", ", r);
			tts.shutdown();
			tts = null;
			speechDone();
			return;
		}

		tts.setAudioAttributes(attributes());
		tts.setOnUtteranceProgressListener(new UtteranceProgressListener() {
			@Override
			public void onStart(String id) {
			}

			@Override
			public void onDone(String id) {
				done(id);
			}

			@Override
			@SuppressWarnings("deprecation")
			public void onError(String id) {
				done(id);
			}

			private void done(String id) {
				App.get().run(() -> {
					if (id.equals(String.valueOf(utterance))) speechDone();
				});
			}
		});
		ttsReady = true;
		if (s != null) speak(s);
	}

	private static AudioAttributes attributes() {
		// Android Auto plays the guidance in the car while the music is playing
		return new AudioAttributes.Builder().setUsage(USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
				.setContentType(CONTENT_TYPE_SPEECH).build();
	}

	void destroy() {
		afterSpeech.clear();
		hideBubble();
		if (tts != null) {
			tts.stop();
			tts.shutdown();
			tts = null;
		}
		ttsReady = false;
		speechDone();
	}

	/** Runs the task when the answer has been spoken. */
	void afterSpeech(Runnable r) {
		if (speaking) afterSpeech.add(r);
		else r.run();
	}

	public void say(String text) {
		show(text);
		if (tts == null) return;
		speaking = true;
		if (ttsReady) speak(text);
		else pendingSpeech = text;
		int u = utterance;
		// The engine may never answer
		App.get().getHandler().postDelayed(() -> {
			if (speaking && (u == utterance || u + 1 == utterance)) stopSpeaking();
		}, 20000);
	}

	private void speak(String text) {
		if (tts == null) return;
		requestFocus();
		String id = String.valueOf(++utterance);
		if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, new Bundle(), id) != TextToSpeech.SUCCESS) {
			speechDone();
		}
	}

	private void stopSpeaking() {
		pendingSpeech = null;
		utterance++;
		if ((tts != null) && ttsReady) tts.stop();
		speechDone();
	}

	private void speechDone() {
		speaking = false;
		abandonFocus();
		List<Runnable> l = new ArrayList<>(afterSpeech);
		afterSpeech.clear();
		for (Runnable r : l) r.run();
	}

	private AudioManager audioManager() {
		return (AudioManager) App.get().getSystemService(Context.AUDIO_SERVICE);
	}

	private void requestFocus() {
		if ((Build.VERSION.SDK_INT < Build.VERSION_CODES.O) || (focusRequest != null)) return;
		AudioFocusRequest r = new AudioFocusRequest.Builder(
				AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attributes()).build();
		audioManager().requestAudioFocus(r);
		focusRequest = r;
	}

	private void abandonFocus() {
		if ((Build.VERSION.SDK_INT < Build.VERSION_CODES.O) || (focusRequest == null)) return;
		audioManager().abandonAudioFocusRequest((AudioFocusRequest) focusRequest);
		focusRequest = null;
	}

	/** Shows the message above the current screen, both on the phone and in the car. */
	public void show(String text) {
		View v = activity.findViewById(R.id.main_activity);
		if (!(v instanceof ViewGroup root)) return;
		TextView b = bubble;
		float dp = Math.min(root.getWidth(), root.getHeight()) / 400f;

		if (b == null) {
			b = bubble = new AppCompatTextView(activity.getContext());
			b.setTextColor(Color.WHITE);
			b.setGravity(Gravity.CENTER);
			b.setMaxLines(4);
			b.setElevation(100);
			b.setOnClickListener(x -> {
				stopSpeaking();
				hideBubble();
			});
		}

		GradientDrawable bg = new GradientDrawable();
		bg.setColor(Kit.NAVY);
		bg.setCornerRadius(24 * dp);
		bg.setStroke(Math.max(1, Math.round(1.5f * dp)), Kit.CYAN);
		b.setBackground(bg);
		b.setTextSize(android.util.TypedValue.COMPLEX_UNIT_PX, 17 * dp);
		b.setMaxWidth((int) (root.getWidth() * 0.8f));
		b.setPadding((int) (22 * dp), (int) (12 * dp), (int) (22 * dp), (int) (12 * dp));
		b.setText(text);
		if (b.getParent() == null) {
			ConstraintLayout.LayoutParams lp = new ConstraintLayout.LayoutParams(WRAP_CONTENT, WRAP_CONTENT);
			lp.startToStart = lp.endToEnd = lp.topToTop = PARENT_ID;
			lp.topMargin = (int) (70 * dp);
			root.addView(b, lp);
		}
		b.bringToFront();
		App.get().getHandler().removeCallbacks(hideBubble);
		App.get().getHandler().postDelayed(hideBubble, 4000 + 60L * text.length());
	}

	private void hideBubble() {
		App.get().getHandler().removeCallbacks(hideBubble);
		if ((bubble != null) && (bubble.getParent() instanceof ViewGroup p)) p.removeView(bubble);
	}

	void onError(Throwable err) {
		if (!(err instanceof SpeechException e)) return;
		switch (e.code) {
			case SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT,
					SpeechRecognizer.ERROR_RECOGNIZER_BUSY, SpeechRecognizer.ERROR_AUDIO ->
					notUnderstood(str(R.string.dd_a_no_match));
			case SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT,
					SpeechRecognizer.ERROR_SERVER -> say(str(R.string.dd_a_network));
			case SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> say(str(R.string.dd_a_permission));
			default -> say(str(R.string.dd_a_error, e.code));
		}
	}

	/** Handles the alternatives returned by the recognizer, the best one is the first. */
	void handle(List<String> phrases) {
		if ((phrases == null) || phrases.isEmpty()) {
			notUnderstood(str(R.string.dd_a_no_match));
			return;
		}

		String lang = activity.getPrefs().getVoiceControlLang(activity);

		if (!lang.startsWith("tr")) {
			if (handler.handle(phrases)) secondTry = false;
			else notUnderstood(str(R.string.dd_a_unknown, phrases.get(0)));
			return;
		}

		for (String p : phrases) {
			TurkishCommand c = TurkishCommand.parse(handler.substitute(p));
			if (c.type == TurkishCommand.Type.UNKNOWN) continue;
			Log.i("Voice command: ", c.type);
			secondTry = false;
			execute(c);
			return;
		}

		notUnderstood(str(R.string.dd_a_unknown, phrases.get(0)));
	}

	/** Listens once more, the driver should not have to touch the screen again. */
	private void notUnderstood(String msg) {
		say(msg);
		secondTry = !secondTry;
		if (secondTry) activity.listenAgain();
	}

	private void execute(TurkishCommand c) {
		MediaSessionCallback cb = activity.getMediaSessionCallback();

		switch (c.type) {
			case HELP -> say(str(R.string.dd_a_help));
			case TIME -> say(str(R.string.dd_a_time,
					DateFormat.getTimeFormat(activity.getContext()).format(new Date())));
			case DATE -> say(DateFormat.format("d MMMM yyyy EEEE", new Date()).toString());
			case SPEED -> {
				DriveTracker t = DriveTracker.get();
				say(t.hasSignal() ? str(R.string.dd_a_speed, t.getSpeed()) : str(R.string.dd_no_gps));
			}
			case TRIP -> trip();
			case WEATHER -> weather(0);
			case WHAT_PLAYING -> {
				PlayableItem i = cb.getCurrentItem();
				say((i == null) ? str(R.string.dd_a_not_playing) : str(R.string.dd_a_playing, i.getName()));
			}
			case VOLUME_UP -> volume(true);
			case VOLUME_DOWN -> volume(false);
			case NEXT -> {
				activity.keepPausedAfterSpeech();
				activity.getMediaServiceBinder().onPrevNextButtonClick(true);
			}
			case PREV -> {
				activity.keepPausedAfterSpeech();
				activity.getMediaServiceBinder().onPrevNextButtonClick(false);
			}
			case SEEK -> cb.rewindFastForward(c.seconds > 0, Math.abs(c.seconds), TIME_UNIT_SECOND, 1);
			case PAUSE -> {
				if (cb.isPlaying() || activity.keepPausedAfterSpeech()) cb.onPause();
				else say(str(R.string.dd_a_not_playing));
			}
			case PLAY -> {
				activity.keepPausedAfterSpeech();
				if (activity.hasCurrent()) cb.play();
				else say(str(R.string.dd_a_not_playing));
			}
			case PLAY_FAVORITES -> {
				activity.keepPausedAfterSpeech();
				activity.showFragment(R.id.favorites_fragment);
				handler.playFavorites(0);
			}
			case ADD_FAVORITE -> {
				PlayableItem i = cb.getCurrentItem();
				if (i == null) say(str(R.string.dd_a_not_playing));
				else i.getLib().getFavorites().addItem(i).main()
						.onSuccess(v -> say(str(R.string.dd_a_fav_added)));
			}
			case SHOW_HOME -> activity.showFragment(R.id.home_fragment);
			case SHOW_DRIVE -> activity.showFragment(R.id.drive_fragment);
			case SHOW_YT_MUSIC -> openAddon(R.id.youtube_fragment, R.string.dd_yt_music,
					HomeFragment.YT_MUSIC_URL);
			case SHOW_YOUTUBE -> openAddon(R.id.youtube_fragment, R.string.addon_name_youtube,
					HomeFragment.YOUTUBE_URL);
			case SHOW_TV -> openAddon(R.id.tv_fragment, R.string.addon_name_tv, null);
			case SHOW_WEB -> openAddon(R.id.web_browser_fragment, R.string.addon_name_web_browser, null);
			case SHOW_MEDIA -> activity.showFragment(R.id.folders_fragment);
			case SHOW_FAVORITES -> activity.showFragment(R.id.favorites_fragment);
			case SHOW_PLAYLISTS -> activity.showFragment(R.id.playlists_fragment);
			case SHOW_SETTINGS -> activity.showFragment(R.id.settings_fragment);
			case SHOW_EQUALIZER -> {
				var eng = cb.getEngine();
				if ((eng != null) && (eng.getAudioEffects() != null))
					activity.showFragment(R.id.audio_effects_fragment);
				else say(str(R.string.dd_a_not_playing));
			}
			case NAV_HOME -> navigateSaved(true);
			case NAV_WORK -> navigateSaved(false);
			case NAV_TO -> Destinations.navigate(activity, c.arg);
			case NAV_NEAREST -> Destinations.nearest(activity, c.arg);
			case NAV_STOP -> {
				boolean active = Navigator.get().getRoute() != null;
				Navigator.get().stop();
				say(str(active ? R.string.dd_nav_stopped : R.string.dd_nav_none));
			}
			case NAV_LEFT -> {
				Route r = Navigator.get().getRoute();
				if (r == null) say(str(R.string.dd_nav_none));
				else say(str(R.string.dd_nav_left_say, Navigator.distance(r.getRemaining()),
						Navigator.duration(r.getRemainingSeconds())));
			}
			case SET_HOME, SET_WORK -> {
				Destinations.setAddress(activity.getContext(), c.type == TurkishCommand.Type.SET_HOME, c.arg);
				say(str(R.string.dd_a_address_saved, c.arg));
			}
			case YT_PLAY -> playYoutube(c.arg);
			case YT_SEARCH -> openAddon(R.id.youtube_fragment, R.string.addon_name_youtube,
					"https://m.youtube.com/results?search_query=" + encode(c.arg));
			case TV_PLAY -> {
				if (!checkAddon(R.id.tv_fragment, R.string.addon_name_tv)) return;
				activity.keepPausedAfterSpeech();
				activity.showFragment(R.id.tv_fragment);
				handler.searchInFragment(R.id.tv_fragment,
						new VoiceCommand(c.arg, VoiceCommand.ACTION_PLAY), 0);
			}
			case WEB_SEARCH -> openAddon(R.id.web_browser_fragment, R.string.addon_name_web_browser,
					"https://www.google.com/search?q=" + encode(c.arg));
			case UNKNOWN -> {
			}
		}
	}

	private void trip() {
		DriveTracker t = DriveTracker.get();
		int m = t.getMinutes();
		String time = (m < 60) ? str(R.string.dd_min, m) : str(R.string.dd_hour_min, m / 60, m % 60);
		say(str(R.string.dd_a_trip, String.format(Locale.getDefault(), "%.1f", t.getDistance()), time,
				t.getAverageSpeed()));
	}

	private void weather(int attempt) {
		Weather w = Weather.get();
		if ((w == null) && (attempt < 6)) {
			// Being loaded
			activity.postDelayed(() -> weather(attempt + 1), 1000);
			return;
		}
		if (w == null) {
			say(str(R.string.dd_a_weather_none));
			return;
		}
		String[] d = activity.getResources().getStringArray(R.array.dd_weather);
		say(str(R.string.dd_a_weather, w.temperature, d[w.getDescription()]));
	}

	private void volume(boolean up) {
		AudioManager am = audioManager();
		int max = am.getStreamMaxVolume(AudioManager.STREAM_MUSIC);
		int step = Math.max(1, max / 8);
		int v = am.getStreamVolume(AudioManager.STREAM_MUSIC) + (up ? step : -step);
		try {
			am.setStreamVolume(AudioManager.STREAM_MUSIC, Math.max(0, Math.min(max, v)),
					AudioManager.FLAG_SHOW_UI);
		} catch (SecurityException ex) {
			Log.w(ex, "Failed to change the volume");
		}
	}

	private void navigateSaved(boolean home) {
		String addr = Destinations.getAddress(activity.getContext(), home);
		if (addr.isEmpty()) say(str(R.string.dd_a_address_none));
		else Destinations.navigate(activity, addr);
	}

	private boolean checkAddon(@IdRes int id, @StringRes int name) {
		if (AddonManager.get().hasAddon(id)) return true;
		say(str(R.string.dd_a_no_addon, str(name)));
		return false;
	}

	private void openAddon(@IdRes int id, @StringRes int name, @Nullable String url) {
		if (checkAddon(id, name)) activity.showFragment(id, url);
	}

	private void playYoutube(String query) {
		if (!checkAddon(R.id.youtube_fragment, R.string.addon_name_youtube)) return;
		activity.keepPausedAfterSpeech();
		show(str(R.string.dd_a_opening, query));
		String results = "https://www.youtube.com/results?search_query=" + encode(query);
		App.get().execute(() -> findVideo(results)).main().onCompletion((id, err) -> {
			if (err != null) Log.w(err, "Failed to find a video");
			activity.showFragment(R.id.youtube_fragment, (id == null) ?
					"https://m.youtube.com/results?search_query=" + encode(query) :
					"https://m.youtube.com/watch?v=" + id);
		});
	}

	@Nullable
	private static String findVideo(String url) throws IOException {
		HttpURLConnection c = (HttpURLConnection) new URL(url).openConnection();
		c.setConnectTimeout(8000);
		c.setReadTimeout(8000);
		c.setRequestProperty("User-Agent", "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 " +
				"(KHTML, like Gecko) Chrome/140.0.0.0 Safari/537.36");
		c.setRequestProperty("Accept-Language", Locale.getDefault().toLanguageTag());
		try (InputStream in = c.getInputStream()) {
			ByteArrayOutputStream out = new ByteArrayOutputStream();
			byte[] buf = new byte[16384];
			for (int i = in.read(buf); (i > 0) && (out.size() < 4000000); i = in.read(buf)) {
				out.write(buf, 0, i);
			}
			String s = out.toString("UTF-8");
			// Skip the ads and shorts at the top
			int start = s.indexOf("\"videoRenderer\"");
			Matcher m = VIDEO_ID.matcher(s);
			return m.find(Math.max(start, 0)) ? m.group(1) : null;
		} finally {
			c.disconnect();
		}
	}

	private static String encode(String s) {
		try {
			return URLEncoder.encode(s, "UTF-8");
		} catch (java.io.UnsupportedEncodingException ex) {
			throw new IllegalStateException(ex);
		}
	}

	private String str(@StringRes int id, Object... args) {
		return activity.getContext().getString(id, args);
	}
}
