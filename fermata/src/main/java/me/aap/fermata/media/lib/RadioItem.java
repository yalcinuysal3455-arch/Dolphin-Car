package me.aap.fermata.media.lib;

import android.net.Uri;
import android.support.v4.media.MediaMetadataCompat;

import androidx.annotation.NonNull;

import me.aap.fermata.R;
import me.aap.fermata.media.engine.MetadataBuilder;
import me.aap.fermata.media.lib.MediaLib.BrowsableItem;
import me.aap.utils.async.FutureSupplier;
import me.aap.utils.resource.Rid;
import me.aap.utils.vfs.VirtualResource;
import me.aap.utils.vfs.generic.GenericFileSystem;

/**
 * Dolphin: internet radyo istasyonu (canlı stream). İçerik medya oturumu üzerinden çalınır, böylece
 * ana ekran/sürüş ekranı ön izlemelerinde TV/Medya gibi görünür.
 */
public class RadioItem extends PlayableItemBase {
	public static final String SCHEME = "dolphinradio";
	private final String name;

	private RadioItem(String id, @NonNull BrowsableItem parent, @NonNull VirtualResource file, String name) {
		super(id, parent, file);
		this.name = name;
	}

	static RadioItem create(@NonNull BrowsableItem parent, String key, String name, String url) {
		VirtualResource r = GenericFileSystem.getInstance().create(Rid.create(Uri.parse(url)));
		return new RadioItem(SCHEME + ":" + key, parent, r, name);
	}

	@NonNull
	@Override
	public String getName() {
		return name;
	}

	@Override
	public int getIcon() {
		return R.drawable.dd_radio;
	}

	@Override
	public boolean isVideo() {
		return false;
	}

	@Override
	public boolean isStream() {
		return true;
	}

	@Override
	public boolean isSeekable() {
		return false;
	}

	@Override
	public boolean isExternal() {
		return true;
	}

	@Override
	public String getOrigId() {
		return getId();
	}

	@NonNull
	@Override
	protected FutureSupplier<MediaMetadataCompat> loadMeta() {
		// Canlı stream: metadata okuyucusuna gitme, başlığı istasyon adından kur.
		return buildMeta(new MetadataBuilder());
	}

	@NonNull
	@Override
	protected FutureSupplier<MediaMetadataCompat> buildMeta(MetadataBuilder meta) {
		meta.putString(MediaMetadataCompat.METADATA_KEY_TITLE, name);
		return super.buildMeta(meta);
	}
}
