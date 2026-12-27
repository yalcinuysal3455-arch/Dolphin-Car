package me.aap.fermata.drive;

import static android.media.AudioAttributes.CONTENT_TYPE_SPEECH;
import static android.media.AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE;

import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioFocusRequest;
import android.media.AudioManager;
import android.os.Build;
import android.os.Bundle;
import android.speech.tts.TextToSpeech;
import android.speech.tts.UtteranceProgressListener;

import androidx.annotation.Nullable;

import java.util.Locale;

import me.aap.fermata.FermataApplication;
import me.aap.utils.app.App;
import me.aap.utils.log.Log;

/** Speaks the maneuvers above the playing music. Works without any visible screen. */
final class Guide {
	@Nullable
	private TextToSpeech tts;
	private boolean ready;
	@Nullable
	private String pending;
	private int utterance;
	@Nullable
	private Object focus;

	void start() {
		if (tts != null) return;
		tts = new TextToSpeech(FermataApplication.get(), s -> App.get().run(() -> init(s)));
	}

	private void init(int status) {
		TextToSpeech t = tts;
		if (t == null) return;
		int r = (status == TextToSpeech.SUCCESS) ? t.setLanguage(Locale.getDefault()) :
				TextToSpeech.ERROR;
		if (r < TextToSpeech.LANG_AVAILABLE) {
			Log.w("The guidance voice is not available: ", status, ", ", r);
			stop();
			return;
		}
		t.setAudioAttributes(attributes());
		t.setOnUtteranceProgressListener(new UtteranceProgressListener() {
			@Override
			public void onStart(String id) {
			}

			@Override
			public void onDone(String id) {
				App.get().run(() -> done(id));
			}

			@Override
			@SuppressWarnings("deprecation")
			public void onError(String id) {
				App.get().run(() -> done(id));
			}
		});
		ready = true;
		String p = pending;
		pending = null;
		if (p != null) say(p);
	}

	void say(String text) {
		if (tts == null) return;
		if (!ready) {
			pending = text;
			return;
		}
		if ((Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) && (focus == null)) {
			AudioFocusRequest r = new AudioFocusRequest.Builder(
					AudioManager.AUDIOFOCUS_GAIN_TRANSIENT_MAY_DUCK).setAudioAttributes(attributes()).build();
			audio().requestAudioFocus(r);
			focus = r;
		}
		String id = String.valueOf(++utterance);
		if (tts.speak(text, TextToSpeech.QUEUE_FLUSH, new Bundle(), id) != TextToSpeech.SUCCESS) done(id);
	}

	private void done(String id) {
		if (id.equals(String.valueOf(utterance))) abandonFocus();
	}

	/** Stops speaking and releases the engine. */
	void stop() {
		TextToSpeech t = tts;
		tts = null;
		ready = false;
		pending = null;
		abandonFocus();
		if (t == null) return;
		t.stop();
		t.shutdown();
	}

	private void abandonFocus() {
		if ((Build.VERSION.SDK_INT < Build.VERSION_CODES.O) || (focus == null)) return;
		audio().abandonAudioFocusRequest((AudioFocusRequest) focus);
		focus = null;
	}

	private static AudioManager audio() {
		return (AudioManager) App.get().getSystemService(Context.AUDIO_SERVICE);
	}

	private static AudioAttributes attributes() {
		return new AudioAttributes.Builder().setUsage(USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
				.setContentType(CONTENT_TYPE_SPEECH).build();
	}
}
