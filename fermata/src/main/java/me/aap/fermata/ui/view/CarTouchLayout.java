package me.aap.fermata.ui.view;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;

import androidx.constraintlayout.widget.ConstraintLayout;

import me.aap.fermata.ui.activity.MainActivityDelegate;

/**
 * Dolphin: main_activity kök görünümü. Araç (legacy projeksiyon) modunda AA'nın kendi Home/Geri
 * çerçevesi yok; bunun yerine ekrana her dokunuşta uygulamanın kendi otomatik-gizlenen Home/Geri
 * tuşları belirir. dispatchTouchEvent TÜM dokunuşları (liste/kaydırma dahil) görür; dokunuşu
 * tüketmeden delegate'e haber verir.
 */
public class CarTouchLayout extends ConstraintLayout {
	public CarTouchLayout(Context c) {
		super(c);
	}

	public CarTouchLayout(Context c, AttributeSet a) {
		super(c, a);
	}

	public CarTouchLayout(Context c, AttributeSet a, int s) {
		super(c, a, s);
	}

	@Override
	public boolean dispatchTouchEvent(MotionEvent ev) {
		if (ev.getActionMasked() == MotionEvent.ACTION_DOWN) {
			try {
				MainActivityDelegate d = MainActivityDelegate.get(getContext());
				if (d != null) d.onSurfaceTouch();
			} catch (Throwable ignore) {
			}
		}
		return super.dispatchTouchEvent(ev);
	}
}
