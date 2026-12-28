package me.aap.fermata.auto;

import static me.aap.utils.async.Completed.completed;

import android.app.Presentation;
import android.content.Context;
import android.content.Intent;
import android.os.Bundle;
import android.os.Handler;
import android.view.Display;
import android.view.LayoutInflater;
import android.view.View;
import android.view.Window;
import android.view.WindowManager;

import androidx.activity.OnBackPressedDispatcher;
import androidx.activity.OnBackPressedDispatcherOwner;
import androidx.annotation.LayoutRes;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.view.ContextThemeWrapper;
import androidx.fragment.app.FragmentController;
import androidx.fragment.app.FragmentHostCallback;
import androidx.fragment.app.FragmentManager;
import androidx.lifecycle.Lifecycle;
import androidx.lifecycle.LifecycleOwner;
import androidx.lifecycle.LifecycleRegistry;
import androidx.lifecycle.ViewModelStore;
import androidx.lifecycle.ViewModelStoreOwner;
import androidx.savedstate.SavedStateRegistry;
import androidx.savedstate.SavedStateRegistryController;
import androidx.savedstate.SavedStateRegistryOwner;

import me.aap.fermata.FermataApplication;
import me.aap.fermata.R;
import me.aap.fermata.media.service.FermataMediaServiceConnection;
import me.aap.fermata.ui.activity.FermataActivity;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.utils.async.FutureSupplier;
import me.aap.utils.async.Promise;
import me.aap.utils.function.Supplier;
import me.aap.utils.log.Log;
import me.aap.utils.ui.activity.ActivityDelegate;

/**
 * Dolphin: Fermata'nın (Aktivite tabanlı) arayüzünü bir Aktivite olmadan, telefona bağlı
 * olmayan bir sanal ekranın {@link Presentation} penceresinde barındıran host.
 * Mola'nın FullScreenAppHost deseni örnek alındı (kod kopyalanmadan): bir ContextWrapper +
 * {@link FragmentController} (Aktivite olmadan fragment barındırma) + Presentation.
 * Aracın dokunma olayları {@link #dispatchTouchEvent} ile doğrudan pencereye yönlendirilir;
 * OS enjeksiyonu veya root gerekmez.
 */
public class DolphinActivityHost extends ContextThemeWrapper
		implements FermataActivity, LifecycleOwner, ViewModelStoreOwner,
		SavedStateRegistryOwner, OnBackPressedDispatcherOwner {

	private final LifecycleRegistry lifecycle = new LifecycleRegistry(this);
	private final ViewModelStore viewModelStore = new ViewModelStore();
	private final SavedStateRegistryController savedState = SavedStateRegistryController.create(this);
	private final OnBackPressedDispatcher backDispatcher = new OnBackPressedDispatcher();
	private final FragmentController fragments = FragmentController.createController(new HostCallbacks());
	private final Presentation presentation;
	private FutureSupplier<MainActivityDelegate> delegate = cast(NO_DELEGATE);
	private Intent intent = new Intent(Intent.ACTION_MAIN);
	private boolean created;

	public DolphinActivityHost(@NonNull Context base, @NonNull Display display) {
		super(base.getApplicationContext().createDisplayContext(display), 0);
		MainActivityDelegate.setTheme(this, true);
		presentation = new Presentation(this, display);
	}

	/** Host'u başlatır: pencere gösterilir, delege oluşturulur, arayüz yüklenir. */
	public void start() {
		if (created) return;
		created = true;
		try {
			var w = presentation.getWindow();
			if (w != null) {
				w.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON);
				w.setLayout(WindowManager.LayoutParams.MATCH_PARENT,
						WindowManager.LayoutParams.MATCH_PARENT);
			}
			presentation.show();

			savedState.performAttach();
			savedState.performRestore(null);
			fragments.attachHost(null);
			lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_CREATE);
			fragments.dispatchCreate();

			delegate = createDelegate();
			delegate.onCompletion((d, err) -> {
				if (err != null) {
					Log.e(err, "DolphinActivityHost: delegate oluşturulamadı");
					delegate = cast(NO_DELEGATE);
					return;
				}
				delegate = completed(d);
				d.onActivityCreate(null);
				// Fragmentları yaşam döngüsünde ilerlet
				fragments.dispatchActivityCreated();
				fragments.noteStateNotSaved();
				fragments.execPendingActions();
				lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_START);
				fragments.dispatchStart();
				lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_RESUME);
				fragments.dispatchResume();
				d.onActivityResume();
			});
		} catch (Throwable err) {
			Log.e(err, "DolphinActivityHost: start başarısız");
		}
	}

	/** Araçtan gelen dokunma olayını pencereye yollar (root/enjeksiyon gerektirmez). */
	public boolean dispatchTouchEvent(@NonNull android.view.MotionEvent ev) {
		try {
			return presentation.dispatchTouchEvent(ev);
		} catch (Throwable err) {
			Log.d(err, "dispatchTouchEvent başarısız");
			return false;
		}
	}

	/** Araçtaki Home düğmesi: bağımsız arayüzde ana sayfaya döner (telefona dokunmaz). */
	public void goHome() {
		var d = delegate.peek();
		if (d != null) d.showFragment(R.id.home_fragment);
	}

	/** Araçtaki Back düğmesi: bağımsız arayüzde geri gider (telefona dokunmaz). */
	public void goBack() {
		var d = delegate.peek();
		if (d != null) d.onBackPressed();
	}

	public void stop() {
		try {
			var d = delegate.peek();
			lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_PAUSE);
			fragments.dispatchPause();
			lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_STOP);
			fragments.dispatchStop();
			fragments.dispatchDestroy();
			if (d != null) d.onActivityDestroy();
			lifecycle.handleLifecycleEvent(Lifecycle.Event.ON_DESTROY);
			viewModelStore.clear();
		} catch (Throwable err) {
			Log.d(err, "DolphinActivityHost: stop başarısız");
		}
		try {
			presentation.dismiss();
		} catch (Throwable ignore) {
		}
		delegate = cast(NO_DELEGATE);
	}

	private FutureSupplier<MainActivityDelegate> createDelegate() {
		return FermataMediaServiceConnection.connect(this)
				.map(c -> new MainActivityDelegate(this, c.createBinder()));
	}

	// ---- AppActivity / FermataActivity ----

	@NonNull
	@Override
	public FutureSupplier<? extends ActivityDelegate> getActivityDelegate() {
		return delegate;
	}

	@Override
	public Window getWindow() {
		return presentation.getWindow();
	}

	@Override
	public View getCurrentFocus() {
		var w = presentation.getWindow();
		return (w != null) ? w.getCurrentFocus() : null;
	}

	@NonNull
	@Override
	public FragmentManager getSupportFragmentManager() {
		return fragments.getSupportFragmentManager();
	}

	@Override
	public void setContentView(@LayoutRes int layoutResID) {
		var v = LayoutInflater.from(this).inflate(layoutResID, null);
		presentation.setContentView(v);
	}

	@Override
	public <T extends View> T findViewById(int id) {
		return presentation.findViewById(id);
	}

	@Override
	public void recreate() {
		// Basit: yeniden oluşturma desteklenmiyor (bağımsız ekran kalıcı).
	}

	@Override
	public void finish() {
		MirrorDisplay.close();
	}

	@Override
	public boolean isCarActivity() {
		return true;
	}

	@Override
	public boolean isIndependentDisplay() {
		return true;
	}

	@Override
	public void setRequestedOrientation(int requestedOrientation) {
		// Sanal ekranın yönü sabit (araç yüzeyine göre); yok sayılır.
	}

	@Override
	public void startActivity(Intent i, @Nullable Bundle options) {
		var ni = new Intent(i);
		ni.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
		getApplicationContext().startActivity(ni, options);
	}

	@Override
	public FutureSupplier<Intent> startActivityForResult(Supplier<Intent> i) {
		try {
			startActivity(i.get(), null);
		} catch (Throwable err) {
			Log.d(err, "startActivityForResult başarısız");
		}
		return completed((Intent) null);
	}

	@Override
	public FutureSupplier<int[]> checkPermissions(String... perms) {
		var r = new int[perms.length];
		for (int i = 0; i < r.length; i++) r[i] = android.content.pm.PackageManager.PERMISSION_GRANTED;
		return completed(r);
	}

	@Override
	public Intent getIntent() {
		return intent;
	}

	// ---- Lifecycle / ViewModel / SavedState / Back ----

	@NonNull
	@Override
	public Lifecycle getLifecycle() {
		return lifecycle;
	}

	@NonNull
	@Override
	public ViewModelStore getViewModelStore() {
		return viewModelStore;
	}

	@NonNull
	@Override
	public SavedStateRegistry getSavedStateRegistry() {
		return savedState.getSavedStateRegistry();
	}

	@NonNull
	@Override
	public OnBackPressedDispatcher getOnBackPressedDispatcher() {
		return backDispatcher;
	}

	@SuppressWarnings({"unchecked", "rawtypes"})
	private static FutureSupplier<MainActivityDelegate> cast(FutureSupplier<?> s) {
		return (FutureSupplier) s;
	}

	private final class HostCallbacks extends FragmentHostCallback<DolphinActivityHost>
			implements ViewModelStoreOwner, LifecycleOwner {
		HostCallbacks() {
			super(DolphinActivityHost.this, new Handler(FermataApplication.get().getMainLooper()), 0);
		}

		@Nullable
		@Override
		public DolphinActivityHost onGetHost() {
			return DolphinActivityHost.this;
		}

		@NonNull
		@Override
		public LayoutInflater onGetLayoutInflater() {
			return LayoutInflater.from(DolphinActivityHost.this).cloneInContext(DolphinActivityHost.this);
		}

		@Nullable
		@Override
		public View onFindViewById(int id) {
			return presentation.findViewById(id);
		}

		@Override
		public boolean onHasView() {
			var w = presentation.getWindow();
			return (w != null) && (w.peekDecorView() != null);
		}

		@NonNull
		@Override
		public ViewModelStore getViewModelStore() {
			return viewModelStore;
		}

		@NonNull
		@Override
		public Lifecycle getLifecycle() {
			return lifecycle;
		}
	}
}
