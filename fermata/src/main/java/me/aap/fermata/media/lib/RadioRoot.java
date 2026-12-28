package me.aap.fermata.media.lib;

import static me.aap.utils.async.Completed.completed;

import androidx.annotation.NonNull;

import java.util.ArrayList;
import java.util.List;

import me.aap.fermata.media.lib.MediaLib.Item;
import me.aap.utils.async.FutureSupplier;

/**
 * Dolphin: internet radyo istasyonlarının kökü. Tüm istasyonlar tek bir kök altında kardeş olarak
 * durur; böylece oynatıcıdaki "sonraki/önceki" istasyonlar arasında gezinir.
 */
public class RadioRoot extends ExtRoot {
	public static final String ID = "dolphin_radio";

	// key | istasyon adı | canlı stream adresi
	// Adresler Radio Browser üzerinden doğrulanıp seçildi (çoğunluk HTTPS). Zamanla değişebilir;
	// çalışmayanları kullanıcı bildirince güncelleriz.
	static final String[][] STATIONS = {
			// TRT
			{"trt_fm", "TRT FM", "https://trt.radyotvonline.net/trtfm"},
			{"trt_radyo1", "TRT Radyo 1", "https://trt.radyotvonline.net/trt1"},
			{"trt_radyo3", "TRT Radyo 3", "https://rd-trtradyo3.medya.trt.com.tr/master.m3u8"},
			{"trt_nagme", "TRT Nağme", "https://rd-trtnagme.medya.trt.com.tr/master.m3u8"},
			{"trt_turku", "TRT Türkü", "https://rd-trtturku.medya.trt.com.tr/master_128.m3u8"},
			{"trt_arabi", "TRT Radyo Arabi", "https://radio-trtarabi.medya.trt.com.tr/master.m3u8"},
			// Pop / Hit
			{"power_fm", "Power FM", "https://live.powerapp.com.tr/powerfmadver/mpeg/icecast.audio"},
			{"powerturk", "PowerTürk", "https://live.powerapp.com.tr/powerturk/abr/powerturk/128/playlist.m3u8"},
			{"power_pop", "Power Pop", "https://listen.powerapp.com.tr/powerpop/128/chunks.m3u8"},
			{"kral_fm", "Kral FM", "https://dygedge2.radyotvonline.net/kralfm/playlist.m3u8"},
			{"kral_pop", "Kral Pop", "https://ssldyg.radyotvonline.com/smil/smil:kralpop.smil/playlist.m3u8"},
			{"metro_fm", "Metro FM", "https://playerservices.streamtheworld.com/api/livestream-redirect/METRO_FM_SC"},
			{"virgin", "Virgin Radio", "https://playerservices.streamtheworld.com/api/livestream-redirect/VIRGIN_RADIO_ITUNES.mp3"},
			{"super_fm", "Süper FM", "https://playerservices.streamtheworld.com/api/livestream-redirect/SUPER_FM_SC"},
			{"joy_turk", "Joy Türk", "https://playerservices.streamtheworld.com/api/livestream-redirect/JOY_TURK_ITUNES.mp3"},
			{"slowturk", "SlowTürk", "https://stream.radyotvonline.net/hls/play/slowturk.m3u8"},
			{"best_fm", "Best FM", "https://ssldyg.radyotvonline.com/best/bestfm.stream/playlist.m3u8"},
			{"fenomen", "Radyo Fenomen", "https://live.radyofenomen.com/fenomen/128/icecast.audio"},
			{"fenomen_turk", "Fenomen Türk", "https://live.radyofenomen.com/fenomenturk/abr/fenomenturk/256/chunks.m3u8"},
			{"pop90", "90'lar Türkçe Pop", "https://moondigitalmaster.radyotvonline.net/90lar/playlist.m3u8"},
			{"kiss_turk", "Kiss Türk", "https://kiss.radyotvonline.net/kissturk"},
			{"pal_fm", "Pal FM", "https://ssl4.radyotvonline.com/radyohome/palfmhome.stream/playlist.m3u8"},
			{"power_rap", "PowerTürk Rap", "https://live.powerapp.com.tr/powerturkrap/abr/playlist.m3u8"},
			{"power_dance", "Power Dance", "https://listen.powerapp.com.tr/powerdance/mpeg/icecast.audio"},
			{"radyo_voyage", "Radyo Voyage", "https://dygedge.radyotvonline.net/radyovoyage/playlist.m3u8"},
			// Türkü / Arabesk / Nostalji
			{"turku_radyo", "Türkü Radyo", "https://yayin.turkhosted.com/4591/stream"},
			{"radyo7_turku", "Radyo 7 Türkü", "https://moondigitaledge2.radyotvonline.net/radyo7turku/playlist.m3u8"},
			{"radyo7_arabesk", "Radyo 7 Arabesk", "https://moondigitaledge2.radyotvonline.net/radyo7arabesk/playlist.m3u8"},
			{"pal_nostalji", "Pal Nostalji", "https://moondigitalmaster.radyotvonline.net/palnostalji/playlist.m3u8"},
			{"radyo_seymen", "Radyo Seymen", "https://yayin.radyoseymen.com.tr:1070/stream"},
			// Tür / Diğer
			{"radyo7", "Radyo 7", "https://moondigitaledge.radyotvonline.net/radyo7/playlist.m3u8"},
			{"karadeniz_fm", "Karadeniz FM", "https://moondigitaledge.radyotvonline.net/karadenizfm/playlist.m3u8"},
			{"kafa_radyo", "Kafa Radyo", "https://moondigitalmaster.radyotvonline.net/kafaradyo/playlist.m3u8"},
			{"alem_fm", "Alem FM", "https://turkmedya.radyotvonline.net/alemfmaac"},
			{"turkuvaz", "Radyo Turkuvaz", "https://trkvz-radyolar.ercdn.net/radyoturkuvaz/playlist.m3u8"},
			{"vav_radyo", "Vav Radyo", "https://trkvz-radyolar.ercdn.net/radyovav/playlist.m3u8"},
			{"tgrt_fm", "TGRT FM", "https://icecasttgrt.ihlasdigitalassets.com/tgrtfm"},
			// Spor
			{"radyo_spor", "Radyo Spor", "https://moondigitaledge.radyotvonline.net/radyospor/playlist.m3u8"},
			{"a_spor", "A Spor Radyo", "https://trkvz-radyolar.ercdn.net/asporradyo/chunklist.m3u8"},
			{"radyo_gol", "Radyo Gol", "https://edge1.radyotvonline.net/shoutcast/play/radyogol"},
			// Haber
			{"a_haber", "A Haber", "https://trkvz-radyolar.ercdn.net/ahaberradyo/playlist.m3u8"},
			{"bloomberg_ht", "Bloomberg HT Radyo", "https://bloomberghtradyo.radyotvonline.net/bloomberghtradyo"},
			{"ulusal", "Ulusal Radyo", "https://radyo.ulusalkanal.net.tr/9302/stream"},
			// Dini
			{"lalegul_fm", "Lalegül FM", "https://icecast.netmedya.net/lalegulfm"},
			{"diyanet_kuran", "Diyanet Kur'an Radyo", "https://eustr73.mediatriple.net/videoonlylive/mtikoimxnztxlive/broadcast_5e3c14192aa92.smil/playlist.m3u8"},
			// Uluslararası (çok kararlı)
			{"somafm_groovesalad", "SomaFM · Groove Salad", "https://ice1.somafm.com/groovesalad-128-mp3"},
			{"somafm_lush", "SomaFM · Lush", "https://ice1.somafm.com/lush-128-mp3"},
	};

	private static RadioRoot instance;
	private List<Item> children;

	private RadioRoot(MediaLib lib) {
		super(ID, lib);
	}

	public static RadioRoot get(@NonNull MediaLib lib) {
		if ((instance == null) || (instance.getLib() != lib)) instance = new RadioRoot(lib);
		return instance;
	}

	@NonNull
	@Override
	protected FutureSupplier<List<Item>> listChildren() {
		if (children == null) {
			List<Item> l = new ArrayList<>(STATIONS.length);
			for (String[] s : STATIONS) l.add(RadioItem.create(this, s[0], s[1], s[2]));
			children = l;
		}
		return completed(children);
	}

	/** id'den istasyonu bulur (medya oturumu geri yüklemesi/soğuk başlatma için). */
	@NonNull
	public FutureSupplier<? extends Item> getItem(String id) {
		return listChildren().map(list -> {
			for (Item i : list) if (i.getId().equals(id)) return i;
			return null;
		});
	}
}
