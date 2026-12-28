package me.aap.fermata.ui.dolphin;

import android.content.Context;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import me.aap.fermata.ui.activity.MainActivityPrefs;
import me.aap.fermata.ui.fragment.MainActivityFragment;
import me.aap.utils.ui.view.ToolBarView;

/** A screen that uses the whole area: the tool bar, navigation bar and control panel are hidden. */
public abstract class ImmersiveFragment extends MainActivityFragment {
	private boolean active;
	private int builtTheme = -1;

	/** Builds the content for the specified size. Called again when the size changes. */
	protected abstract void build(FrameLayout root, int w, int h);

	protected abstract void onShow();

	protected abstract void onHide();

	@Nullable
	@Override
	public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
													 @Nullable Bundle state) {
		return new Root(requireContext());
	}

	@Override
	public ToolBarView.Mediator getToolBarMediator() {
		return ToolBarView.Mediator.Invisible.instance;
	}

	@Override
	public void onResume() {
		super.onResume();
		checkActive();
	}

	@Override
	public void onPause() {
		super.onPause();
		checkActive();
	}

	@Override
	public void onHiddenChanged(boolean hidden) {
		super.onHiddenChanged(hidden);
		checkActive();
	}

	@Override
	public void onDestroyView() {
		setActive(false);
		super.onDestroyView();
	}

	protected boolean isActive() {
		return active;
	}

	private void checkActive() {
		View v = getView();
		if ((v instanceof Root r) && isResumed() && !isHidden()) {
			// Tema değiştiyse ya da içerik boş kaldıysa (ör. radyo akışı/uzun süre sonra gezinmede
			// boş ekran) yeniden çiz: kendini onarma.
			boolean themeChanged = (builtTheme != -1) && (builtTheme != getTheme());
			boolean empty = (r.getChildCount() == 0) && r.isAttachedToWindow() && (r.getWidth() > 0) &&
					(r.getHeight() > 0);
			if (themeChanged || empty) {
				r.rebuild();
				return;
			}
		}
		setActive((v != null) && (((ViewGroup) v).getChildCount() > 0) && isResumed() && !isHidden());
	}

	private int getTheme() {
		return getActivityDelegate().getPrefs().getIntPref(MainActivityPrefs.DOLPHIN_THEME);
	}

	protected void rebuild() {
		if (getView() instanceof Root r) r.rebuild();
	}

	private void setActive(boolean a) {
		if (active == a) return;
		active = a;
		if (a) onShow();
		else onHide();
	}

	private final class Root extends FrameLayout {
		private int builtW;
		private int builtH;

		Root(Context ctx) {
			super(ctx);
			setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
					ViewGroup.LayoutParams.MATCH_PARENT));
		}

		@Override
		protected void onSizeChanged(int w, int h, int oldw, int oldh) {
			super.onSizeChanged(w, h, oldw, oldh);
			if ((w <= 0) || (h <= 0)) return;
			post(() -> {
				if ((getWidth() != builtW) || (getHeight() != builtH) || (getChildCount() == 0)) rebuild();
			});
		}

		@Override
		protected void onAttachedToWindow() {
			super.onAttachedToWindow();
			// Yeniden eklenirken boyut değişmediği için onSizeChanged tetiklenmeyebilir; içerik boşsa
			// burada yeniden çiz (boş ekran koruması).
			post(() -> {
				if (isAttachedToWindow() && (getChildCount() == 0) && (getWidth() > 0) && (getHeight() > 0))
					rebuild();
			});
		}

		void rebuild() {
			int w = getWidth();
			int h = getHeight();
			if (!isAttachedToWindow() || (w <= 0) || (h <= 0)) return;
			builtW = w;
			builtH = h;
			builtTheme = getTheme();
			Kit.setTheme(builtTheme);
			setActive(false);
			removeAllViews();
			build(this, w, h);
			checkActive();
		}
	}
}
