package me.aap.fermata.ui.view;

import android.content.Context;
import android.util.AttributeSet;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.view.GestureDetectorCompat;

import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.dolphin.BrowseTheme;
import me.aap.utils.ui.activity.ActivityDelegate;
import me.aap.utils.ui.view.GestureListener;
import me.aap.utils.ui.view.NavBarView;

/**
 * @author Andrey Pavlenko
 */
public class FermataNavBarView extends NavBarView implements GestureListener {
	private final GestureDetectorCompat gestureDetector;

	public FermataNavBarView(@NonNull Context context, @Nullable AttributeSet attrs) {
		super(context, attrs);
		gestureDetector = new GestureDetectorCompat(context, this);
		// Dolphin: alt menü barı modernize — bar arka planı tamamen şeffaf (ikon dışı yerler şeffaf);
		// her öğe nav_button_bg ile yuvarlak "çip" görünümünde.
		setBackgroundColor(android.graphics.Color.TRANSPARENT);
	}

	public FermataNavBarView(@NonNull Context context, @Nullable AttributeSet attrs, int defStyleAttr) {
		super(context, attrs, defStyleAttr);
		gestureDetector = new GestureDetectorCompat(context, this);
		setBackgroundColor(android.graphics.Color.TRANSPARENT);
	}

	protected boolean interceptTouchEvent(MotionEvent e) {
		gestureDetector.onTouchEvent(e);
		return super.onTouchEvent(e);
	}

	@Override
	public void onActivityEvent(ActivityDelegate a, long e) {
		super.onActivityEvent(a, e);
		// Dolphin: fragment değişiminde düğmeler POSTLANMIŞ bir olayla yeniden kuruluyor; stil de
		// o kurulumdan SONRA uygulansın diye POST ediyoruz (yoksa varsayılan/mor renkte kalıyordu).
		post(() -> BrowseTheme.restyleNavBar(this));
	}

	@Override
	public void onViewAdded(View child) {
		super.onViewAdded(child);
		// KURŞUN-GEÇİRMEZ: her düğme (NavButtonView) bara EKLENDİĞİ anda Kit temasıyla boya.
		// Düğmeler senkron ya da async kurulsun fark etmez; eklenme anı garanti yakalanır, böylece
		// ikon tint'i (AppCompat) her zaman tema aksan rengine ayarlanır — beyazda kalmaz.
		BrowseTheme.styleNavChild(this, child);
	}

	@Override
	protected int getTint() {
		// KÖK FİX: NavButtonView ikonları oluşturulurken bu rengi kullanıyor. Dolphin'de temanın
		// aksan rengini (CYAN) döndür → düğmeler daha doğarken doğru renkte (beyazda kalmaz).
		int t = BrowseTheme.navTint(getContext());
		return (t != 0) ? t : super.getTint();
	}

	@Override
	protected MainActivityDelegate getActivity() {
		return MainActivityDelegate.get(getContext());
	}

	@Override
	public boolean onSwipeLeft(MotionEvent e1, MotionEvent e2) {
		return getMainActivity().getControlPanel().onSwipeLeft(e1, e2);
	}

	@Override
	public boolean onSwipeRight(MotionEvent e1, MotionEvent e2) {
		return getMainActivity().getControlPanel().onSwipeRight(e1, e2);
	}

	@Override
	public boolean onScroll(MotionEvent e1, MotionEvent e2, float distanceX, float distanceY) {
		return getMainActivity().getControlPanel().onScroll(e1, e2, distanceX, distanceY);
	}

	private MainActivityDelegate getMainActivity() {
		return MainActivityDelegate.get(getContext());
	}
}
