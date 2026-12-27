package me.aap.fermata.ui.fragment;

import static android.content.Intent.FLAG_GRANT_READ_URI_PERMISSION;
import static android.os.Build.VERSION.SDK_INT;
import static me.aap.fermata.BuildConfig.ENABLE_GS;
import static me.aap.fermata.util.Utils.isSafSupported;
import static me.aap.fermata.vfs.FermataVfsManager.GDRIVE_ID;
import static me.aap.fermata.vfs.FermataVfsManager.M3U_ID;
import static me.aap.fermata.vfs.FermataVfsManager.SFTP_ID;
import static me.aap.fermata.vfs.FermataVfsManager.SMB_ID;
import static me.aap.utils.async.Completed.completed;
import static me.aap.utils.function.ResultConsumer.Cancel.isCancellation;

import android.Manifest;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.Animation;
import android.view.animation.AnimationUtils;
import android.widget.FrameLayout;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.annotation.StringRes;

import java.util.ArrayList;

import com.google.android.play.core.install.InstallException;
import com.google.android.play.core.splitinstall.SplitInstallException;

import java.util.List;

import me.aap.fermata.R;
import me.aap.fermata.media.lib.MediaLib.BrowsableItem;
import me.aap.fermata.media.lib.MediaLib.Folders;
import me.aap.fermata.media.lib.MediaLib.Item;
import me.aap.fermata.media.pref.FoldersPrefs;
import me.aap.fermata.media.service.FermataServiceUiBinder;
import me.aap.fermata.ui.activity.MainActivityDelegate;
import me.aap.fermata.ui.dolphin.FolderCards;
import me.aap.fermata.ui.view.MediaItemListView;
import me.aap.fermata.ui.view.MediaItemWrapper;
import me.aap.fermata.vfs.FermataVfsManager;
import me.aap.utils.app.App;
import me.aap.utils.async.FutureSupplier;
import me.aap.utils.log.Log;
import me.aap.utils.pref.PreferenceStore;
import me.aap.utils.ui.UiUtils;
import me.aap.utils.ui.fragment.ActivityFragment;
import me.aap.utils.ui.fragment.FilePickerFragment;
import me.aap.utils.ui.menu.OverlayMenu;
import me.aap.utils.ui.menu.OverlayMenuItem;
import me.aap.utils.ui.view.FloatingButton;
import me.aap.utils.vfs.VirtualFileSystem;
import me.aap.utils.vfs.VirtualResource;
import me.aap.utils.vfs.local.LocalFileSystem;

/**
 * @author Andrey Pavlenko
 */
public class FoldersFragment extends MediaLibFragment {
	private FrameLayout cardPanel;
	private boolean editMode;

	private final FolderCards.Callbacks cardCallbacks = new FolderCards.Callbacks() {
		@Override
		public void onOpen(Item folder) {
			editMode = false;
			if (folder instanceof BrowsableItem) openFolder((BrowsableItem) folder);
		}

		@Override
		public void onDelete(int position) {
			Folders f = getLib().getFolders();
			f.removeItem(position).main().thenRun(() -> getAdapter().setParent(f));
		}

		@Override
		public void onHome() {
			getMainActivity().showFragment(R.id.home_fragment);
		}

		@Override
		public void onAdd() {
			addFolder();
		}

		@Override
		public void onToggleEdit() {
			editMode = !editMode;
			updateCardPanel();
		}
	};

	@Override
	protected ListAdapter createAdapter(FermataServiceUiBinder b) {
		return new FoldersAdapter(getMainActivity(), b.getLib().getFolders());
	}

	@Nullable
	@Override
	public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
													 @Nullable Bundle savedInstanceState) {
		FrameLayout root = new FrameLayout(requireContext());
		root.setLayoutParams(new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.MATCH_PARENT));
		inflater.inflate(R.layout.media_items_list_view, root, true);
		cardPanel = new FrameLayout(requireContext());
		cardPanel.setVisibility(View.GONE);
		root.addView(cardPanel, new FrameLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.MATCH_PARENT));
		return root;
	}

	@Override
	protected MediaItemListView listView(View root) {
		return root.findViewById(R.id.media_items_list_view);
	}

	/** Kök klasörde modern kart panelini gösterir; bir klasöre girilince normal listeye döner. */
	void updateCardPanel() {
		View v = getView();
		if ((v == null) || (cardPanel == null)) return;
		ListAdapter a = getAdapter();
		if (a == null) return;
		MediaItemListView list = listView(v);

		if (isRootFolder()) {
			ArrayList<Item> folders = new ArrayList<>();
			for (MediaItemWrapper w : a.getList()) {
				Item it = w.getItem();
				if (it != null) folders.add(it);
			}
			cardPanel.removeAllViews();
			cardPanel.addView(FolderCards.build(getMainActivity(), folders, editMode, cardCallbacks));
			cardPanel.setVisibility(View.VISIBLE);
			if (list != null) list.setVisibility(View.GONE);
		} else {
			editMode = false;
			cardPanel.setVisibility(View.GONE);
			if (list != null) list.setVisibility(View.VISIBLE);
		}
	}

	@Override
	public void onConfigurationChanged(@NonNull android.content.res.Configuration newConfig) {
		super.onConfigurationChanged(newConfig);
		// Yatay/dikey geçişte kart boyutları yeni ekran ölçüsüne göre yeniden hesaplansın.
		getMainActivity().post(this::updateCardPanel);
	}

	@Override
	public int getFragmentId() {
		return R.id.folders_fragment;
	}

	@Override
	public CharSequence getFragmentTitle() {
		return getResources().getString(R.string.folders);
	}

	@Override
	public void contributeToNavBarMenu(OverlayMenu.Builder builder) {
		if (isRootFolder()) {
			builder.addItem(R.id.folders_add, R.drawable.add_folder, R.string.add_folder)
					.setHandler(this::navBarMenuItemSelected);
		} else {
			super.contributeToNavBarMenu(builder);
			FoldersAdapter a = getAdapter();

			if (a.getListView().isSelectionActive() && a.hasSelectable() && a.hasSelected()) {
				OverlayMenu.Builder b = builder.withSelectionHandler(this::navBarMenuItemSelected);
				b.addItem(R.id.favorites_add, R.drawable.favorite, R.string.favorites_add);
				getMainActivity().addPlaylistMenu(b, completed(a.getSelectedItems()));
			}
		}
	}

	protected boolean navBarMenuItemSelected(OverlayMenuItem item) {
		int itemId = item.getItemId();
		if (itemId == R.id.folders_add) {
			addFolder();
			return true;
		}
		return super.navBarMenuItemSelected(item);
	}

	public void navBarItemReselected(int itemId) {
		getAdapter().setParent(getLib().getFolders());
	}

	@Override
	protected boolean isRefreshSupported() {
		return true;
	}

	@Override
	protected boolean isRescanSupported() {
		return true;
	}

	@Override
	public void onHiddenChanged(boolean hidden) {
		super.onHiddenChanged(hidden);
		if (hidden) return;

		FoldersAdapter a = getAdapter();
		if (a != null) a.animateAddButton(a.getParent());
	}

	@Override
	public void switchingTo(@NonNull ActivityFragment newFragment) {
		super.switchingTo(newFragment);
		getMainActivity().getFloatingButton().clearAnimation();
	}

	public void addFolder() {
		MainActivityDelegate a = getMainActivity();
		OverlayMenu menu = a.getContextMenu();
		menu.show(b -> {
			b.setTitle(R.string.add_folder);
			b.setSelectionHandler(this::addFolder);
			if (isSafSupported(a)) {
				if ((SDK_INT < Build.VERSION_CODES.TIRAMISU) ||
						App.get().hasManifestPermission(Manifest.permission.MANAGE_EXTERNAL_STORAGE)) {
					b.addItem(R.id.vfs_file_system, R.string.vfs_file_system);
				}
				b.addItem(R.id.vfs_content, R.string.vfs_content);
			} else {
				b.addItem(R.id.vfs_file_system, R.string.vfs_file_system);
			}
			b.addItem(R.id.vfs_sftp, R.string.vfs_sftp);
			b.addItem(R.id.vfs_smb, R.string.vfs_smb);
			if (ENABLE_GS) b.addItem(R.id.vfs_gdrive, R.string.vfs_gdrive);
			b.addItem(R.id.m3u_playlist, R.string.m3u_playlist);
		});
	}

	private boolean addFolder(OverlayMenuItem item) {
		int itemId = item.getItemId();

		if (itemId == R.id.vfs_file_system) {
			addFolderPicker();
			return true;
		} else if (itemId == R.id.vfs_content) {
			addFolderIntent();
			return true;
		} else if (ENABLE_GS && (itemId == R.id.vfs_gdrive)) {
			addFolderVfs(GDRIVE_ID, R.string.vfs_gdrive);
			return true;
		} else if (itemId == R.id.vfs_sftp) {
			addFolderVfs(SFTP_ID, R.string.vfs_sftp);
			return true;
		} else if (itemId == R.id.vfs_smb) {
			addFolderVfs(SMB_ID, R.string.vfs_smb);
			return true;
		} else if (itemId == R.id.m3u_playlist) {
			addFolderVfs(M3U_ID, R.string.m3u_playlist);
			return true;
		}

		return false;
	}

	private void addFolderIntent() {
		try {
			getMainActivity().startActivityForResult(() -> new Intent(Intent.ACTION_OPEN_DOCUMENT_TREE))
					.onSuccess(this::addFolderResult);
		} catch (ActivityNotFoundException ex) {
			String msg = ex.getLocalizedMessage();
			UiUtils.showAlert(getContext(),
					getString(R.string.err_failed_add_folder, (msg != null) ? msg : ex.toString()));
		}
	}

	public void addFolderPicker() {
		addFolderPicker(LocalFileSystem.getInstance());
	}

	private void addFolderPicker(VirtualFileSystem fs) {
		if (!(getMainActivity().showFragment(
				me.aap.utils.R.id.file_picker) instanceof FilePickerFragment f)) return;
		f.setMode(FilePickerFragment.FOLDER);
		f.setFileSystem(fs);
		f.setFileConsumer(this::addFolderResult);
	}

	public boolean canScrollUp() {
		View v = getView();
		return (v != null) && (v.getScrollY() > 0);
	}

	private void addFolderVfs(String provId, @StringRes int name) {
		FermataVfsManager mgr = getLib().getVfsManager();
		mgr.getProvider(provId).then(p -> p.select(getMainActivity(), mgr.getFileSystems(provId)))
				.main().onFailure(fail -> failedToLoadModule(name, fail)).onSuccess(this::addFolderResult);
	}

	private void failedToLoadModule(@StringRes int name, Throwable ex) {
		getMainActivity().showFragment(R.id.folders_fragment);
		if (isCancellation(ex)) return;

		App.get().getHandler().post(() -> {
			String n = getString(name);
			Log.e(ex, "Failed to add folder: ", name);

			if (ex instanceof InstallException || ex instanceof SplitInstallException) {
				UiUtils.showAlert(getContext(), getString(R.string.err_failed_install_module, n));
			} else {
				String msg = ex.getLocalizedMessage();
				UiUtils.showAlert(getContext(),
						getString(R.string.err_failed_add_folder, (msg != null) ? msg : ex.toString()));
			}
		});
	}

	private void addFolderResult(Intent data) {
		if (data == null) return;

		Uri uri = data.getData();
		if (uri == null) return;

		getMainActivityDelegate().onSuccess(a -> {
			a.getContext().getContentResolver()
					.takePersistableUriPermission(uri, FLAG_GRANT_READ_URI_PERMISSION);
			Folders folders = getLib().getFolders();
			folders.addItem(uri).main().thenRun(() -> getAdapter().setParent(folders));
		});
	}

	private void addFolderResult(VirtualResource r) {
		getMainActivityDelegate().onSuccess(a -> {
			if (r != null) {
				Folders folders = a.getLib().getFolders();
				folders.addItem(r.getRid().toAndroidUri()).main()
						.thenRun(() -> getAdapter().setParent(folders));
			}
			a.showFragment(getFragmentId());
		});
	}

	@Override
	protected boolean isSupportedItem(Item i) {
		return getFolders().isFoldersItemId(i.getId());
	}

	private Folders getFolders() {
		return getLib().getFolders();
	}

	private boolean isRootFolder() {
		BrowsableItem p = getAdapter().getParent();
		return (p == null) || (p instanceof Folders);
	}

	@Override
	public void onPreferenceChanged(PreferenceStore store, List<PreferenceStore.Pref<?>> prefs) {
		FoldersAdapter a = getAdapter();
		if (a.isCallbackCall()) return;
		if (prefs.contains(FoldersPrefs.FOLDERS) && isRootFolder()) a.reload();
		else super.onPreferenceChanged(store, prefs);
	}

	private final class FoldersAdapter extends ListAdapter {

		FoldersAdapter(MainActivityDelegate activity, BrowsableItem parent) {
			super(activity, parent);
			animateAddButton(parent);
		}

		@Override
		public FutureSupplier<?> setParent(BrowsableItem parent, boolean userAction) {
			return super.setParent(parent, userAction).onSuccess(v -> animateAddButton(parent));
		}

		@Override
		protected void setChildren(List<? extends Item> children) {
			super.setChildren(children);
			getMainActivity().post(FoldersFragment.this::updateCardPanel);
		}

		public boolean isLongPressDragEnabled() {
			return isRootFolder();
		}

		@Override
		protected void onItemDismiss(int position) {
			BrowsableItem i = getAdapter().getParent();
			if (i instanceof Folders) ((Folders) i).removeItem(position);
			super.onItemDismiss(position);
		}

		@Override
		protected boolean onItemMove(int fromPosition, int toPosition) {
			BrowsableItem i = getAdapter().getParent();
			if (i instanceof Folders) ((Folders) i).moveItem(fromPosition, toPosition);
			return super.onItemMove(fromPosition, toPosition);
		}

		private void animateAddButton(BrowsableItem parent) {
			if (!(parent instanceof Folders)) return;

			parent.getUnsortedChildren().onSuccess(c -> {
				if (!c.isEmpty()) return;

				FloatingButton fb = getMainActivity().getFloatingButton();
				fb.requestFocus();
				Animation shake =
						AnimationUtils.loadAnimation(getContext(), me.aap.utils.R.anim.shake_y_20);
				fb.startAnimation(shake);
			});
		}
	}
}
