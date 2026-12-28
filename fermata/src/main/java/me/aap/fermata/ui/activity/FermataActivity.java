package me.aap.fermata.ui.activity;

import android.text.TextWatcher;
import android.widget.EditText;

import androidx.annotation.Nullable;

import me.aap.utils.ui.activity.AppActivity;

/**
 * @author Andrey Pavlenko
 */
public interface FermataActivity extends AppActivity {


	boolean isCarActivity();

	/**
	 * Dolphin: true ise arayüz, araca bağlı KENDİ sanal ekranında (DolphinActivityHost +
	 * Presentation) birebir çalışır. Bu modda AA'nın sistem çubuğu içeriğin üzerine BİNMEZ
	 * (Home/Geri, şablonun ActionStrip'i olarak ayrı çizilir), dolayısıyla eski CarActivity için
	 * gereken dpi-tabanlı "araç güvenli alanı" boşluğu burada UYGULANMAMALIDIR (yoksa altta/yanlarda
	 * boş siyah alan oluşur).
	 */
	default boolean isIndependentDisplay() {
		return false;
	}

	void setRequestedOrientation(int requestedOrientation);

	@Nullable
	default EditText startInput(TextWatcher w) {
		return null;
	}

	default void stopInput() {
	}

	default boolean isInputActive() {
		return false;
	}

	default boolean setTextInput(String text) {
		return false;
	}
}
