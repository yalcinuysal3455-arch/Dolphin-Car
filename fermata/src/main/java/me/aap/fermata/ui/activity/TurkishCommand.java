package me.aap.fermata.ui.activity;

import java.util.HashMap;
import java.util.Locale;
import java.util.Map;

/** Parses the recognized Turkish speech. Has no Android dependencies to be easily testable. */
final class TurkishCommand {
	enum Type {
		UNKNOWN, HELP, TIME, DATE, SPEED, TRIP, WEATHER, WHAT_PLAYING, VOLUME_UP, VOLUME_DOWN, NEXT, PREV,
		SEEK, PAUSE, PLAY, PLAY_FAVORITES, ADD_FAVORITE, SHOW_HOME, SHOW_DRIVE, SHOW_YT_MUSIC,
		SHOW_YOUTUBE, SHOW_TV, SHOW_WEB, SHOW_MEDIA, SHOW_FAVORITES, SHOW_PLAYLISTS, SHOW_SETTINGS,
		SHOW_EQUALIZER, NAV_HOME, NAV_WORK, NAV_TO, NAV_NEAREST, NAV_STOP, NAV_LEFT, SET_HOME, SET_WORK,
		YT_PLAY, YT_SEARCH, TV_PLAY, WEB_SEARCH
	}

	private static final Locale TR = new Locale("tr", "TR");
	private static final Map<String, Integer> NUMS = new HashMap<>();
	private static final String[] OPEN = {"aç", "açar mısın", "açsana", "göster", "geç", "gir", "git",
			"getir", "başlat"};
	private static final String[] PLAY_VERBS = {"çal", "oynat", "çalar mısın", "çalsana", "dinle",
			"dinlemek istiyorum", "izle", "izlemek istiyorum", "başlat", "aç", "açar mısın", "açsana",
			"koy", "söyle"};
	private static final String[] FIND_VERBS = {"ara", "bul", "arat", "aratır mısın", "arar mısın"};
	private static final String[] GO_VERBS = {"git", "gidelim", "götür", "gitmek istiyorum",
			"gideceğim", "gidiyorum", "nasıl giderim", "nasıl gidilir", "gidiyoruz", "sür"};
	private static final String[] CHANNELS = {"trt", "show tv", "star tv", "kanal d", "atv", "now tv",
			"fox tv", "tv8", "tv 8", "tv8,5", "haberturk", "habertürk", "ntv", "cnn", "a haber", "a spor",
			"bein", "beyaz tv", "teve2", "kanal 7", "tele1", "halk tv", "sözcü tv", "tlc", "dmax",
			"kral pop", "kral tv", "number one", "powertürk", "tgrt", "ülke tv", "360"};

	static {
		String[] ones = {"sıfır", "bir", "iki", "üç", "dört", "beş", "altı", "yedi", "sekiz", "dokuz"};
		String[] tens = {"on", "yirmi", "otuz", "kırk", "elli", "altmış"};
		for (int i = 0; i < ones.length; i++) NUMS.put(ones[i], i);
		for (int i = 0; i < tens.length; i++) NUMS.put(tens[i], (i + 1) * 10);
		NUMS.put("yarım", 30);
	}

	final Type type;
	final String arg;
	/** Seconds to seek, negative means backward. */
	final int seconds;

	private TurkishCommand(Type type, String arg, int seconds) {
		this.type = type;
		this.arg = arg;
		this.seconds = seconds;
	}

	private static TurkishCommand cmd(Type t) {
		return new TurkishCommand(t, "", 0);
	}

	private static TurkishCommand cmd(Type t, String arg) {
		return arg.isEmpty() ? cmd(Type.UNKNOWN) : new TurkishCommand(t, arg, 0);
	}

	static TurkishCommand parse(String text) {
		String s = normalize(text);
		if (s.isEmpty()) return cmd(Type.UNKNOWN);

		if (any(s, "neler yapabilirsin", "ne yapabilirsin", "yardım", "komutlar")) return cmd(Type.HELP);
		if (any(s, "saat kaç", "saati söyle")) return cmd(Type.TIME);
		if (any(s, "günlerden ne", "bugün ayın kaçı", "tarih ne", "bugünün tarihi")) {
			return cmd(Type.DATE);
		}
		if (any(s, "hava durumu", "hava nasıl", "havalar nasıl", "kaç derece", "hava kaç", "yağmur var mı",
				"yağmur yağacak mı")) {
			return cmd(Type.WEATHER);
		}
		if (any(s, "hızım", "kaçla gidiyor", "hızımız")) return cmd(Type.SPEED);
		if (any(s, "ne kadar kaldı", "kaç kilometre kaldı", "kaç dakika kaldı", "ne kadar yol kaldı",
				"ne zaman varırız", "ne zaman varacağız", "kaçta varırız", "kaçta varacağız")) {
			return cmd(Type.NAV_LEFT);
		}
		if (any(s, "rotayı", "rota", "navigasyonu", "navigasyon", "yol tarifini") && any(s, "iptal", "bitir",
				"kapat", "durdur", "sil", "sonlandır")) {
			return cmd(Type.NAV_STOP);
		}
		if (any(s, "ne kadar gittim", "ne kadar gittik", "ne kadar yol", "kaç kilometre gittim",
				"kaç kilometre gittik", "kaç kilometre yol", "yolculuk bilgi", "yolculuk ne kadar",
				"ne kadar sürdü", "ne zamandır yolda")) {
			return cmd(Type.TRIP);
		}
		if (any(s, "ne çalıyor", "çalan ne", "hangi şarkı", "bu şarkı ne", "şarkının adı", "kim söylüyor",
				"çalan şarkı")) {
			return cmd(Type.WHAT_PLAYING);
		}

		// "youtube'dan eve dönüş şarkısını aç" is not a route
		TurkishCommand src = parseSource(s);
		if (src != null) return src;

		TurkishCommand nav = parseNavigation(s);
		if (nav != null) return nav;

		if (any(s, "sesi aç", "sesi yükselt", "sesi artır", "sesi arttır", "ses aç", "daha yüksek")) {
			return cmd(Type.VOLUME_UP);
		}
		if (any(s, "sesi kıs", "sesi azalt", "sesi düşür", "ses kıs", "daha kısık")) {
			return cmd(Type.VOLUME_DOWN);
		}

		TurkishCommand seek = parseSeek(s);
		if (seek != null) return seek;

		if (whole(s, "sonraki", "sıradaki", "geç", "bunu geç", "şarkıyı geç", "sonrakine geç",
				"şarkıyı değiştir", "değiştir") || any(s, "başka bir şarkı", "başka şarkı", "sonraki şarkı", "sonraki parça", "sonraki video",
				"sonraki kanal", "sıradaki şarkı", "sıradaki parça", "sıradaki video")) {
			return cmd(Type.NEXT);
		}
		if (whole(s, "önceki", "öncekine dön", "geri dön") || any(s, "önceki şarkı", "önceki parça",
				"önceki video", "önceki kanal", "bir önceki")) {
			return cmd(Type.PREV);
		}

		if (any(s, "favorilere ekle", "favorilerime ekle", "favoriye ekle", "beğendim")) {
			return cmd(Type.ADD_FAVORITE);
		}
		if (any(s, "favorilerimi çal", "favorileri çal", "favorilerimi oynat", "favorileri oynat",
				"favori şarkılarımı çal")) {
			return cmd(Type.PLAY_FAVORITES);
		}

		if (whole(s, "dur", "durdur", "duraklat", "sus", "kapat", "beklet") ||
				any(s, "müziği durdur", "müziği kapat", "müziği duraklat", "şarkıyı durdur",
						"şarkıyı kapat", "şarkıyı duraklat", "videoyu durdur", "videoyu kapat",
						"videoyu duraklat", "çalmayı durdur", "oynatmayı durdur", "radyoyu kapat",
						"televizyonu kapat") || s.endsWith(" kapat") || s.endsWith(" durdur")) {
			return cmd(Type.PAUSE);
		}
		if (whole(s, "devam", "devam et", "oynat", "çal", "başlat", "müzik", "müzik aç", "müzik çal",
				"müziği aç", "müziği çal", "müziği başlat", "şarkı çal", "şarkı aç", "müziğe devam et",
				"kaldığı yerden devam et", "bir şeyler çal")) {
			return cmd(Type.PLAY);
		}

		Type screen = parseScreen(strip(s, OPEN));
		if (screen != null) return cmd(screen);

		String q = strip(s, FIND_VERBS);
		if (!q.equals(s)) return cmd(Type.YT_SEARCH, cleanQuery(q));

		q = strip(s, PLAY_VERBS);
		if (!q.equals(s)) {
			if (isChannel(q)) return cmd(Type.TV_PLAY, cleanChannel(q));
			return cmd(Type.YT_PLAY, cleanQuery(q));
		}

		return isChannel(s) ? cmd(Type.TV_PLAY, cleanChannel(s)) : cmd(Type.UNKNOWN);
	}

	private static Type parseScreen(String s) {
		if (starts(s, "ana ekran", "ana sayfa", "anasayfa")) return Type.SHOW_HOME;
		if (starts(s, "sürüş", "hız göstergesi", "gösterge", "harita", "yolculuk ekran")) {
			return Type.SHOW_DRIVE;
		}
		if (starts(s, "youtube müzik", "youtube music", "yt müzik")) return Type.SHOW_YT_MUSIC;
		if (whole(s, "youtube", "youtube'u", "youtubeu", "youtube'a", "yutup", "yutub")) {
			return Type.SHOW_YOUTUBE;
		}
		if (whole(s, "tv", "tv'yi", "tv'ye", "televizyon", "televizyonu", "televizyona", "kanallar",
				"kanalları", "canlı tv", "canlı yayın")) {
			return Type.SHOW_TV;
		}
		if (whole(s, "web", "tarayıcı", "tarayıcıyı", "internet", "interneti", "google", "google'ı")) {
			return Type.SHOW_WEB;
		}
		if (whole(s, "medya", "medyayı", "klasörler", "klasörleri", "klasörlerim", "dosyalar",
				"dosyaları", "dosyalarım", "müziklerim", "müziklerimi", "videolarım", "videolarımı")) {
			return Type.SHOW_MEDIA;
		}
		if (whole(s, "favoriler", "favorileri", "favorilerim", "favorilerimi")) return Type.SHOW_FAVORITES;
		if (whole(s, "listeler", "listeleri", "listelerim", "listelerimi", "çalma listeleri",
				"çalma listelerim", "çalma listelerimi", "oynatma listeleri", "oynatma listelerim",
				"oynatma listelerimi")) {
			return Type.SHOW_PLAYLISTS;
		}
		if (whole(s, "ayarlar", "ayarları", "ayarlara")) return Type.SHOW_SETTINGS;
		if (starts(s, "ekolayz", "ses efekt", "ses ayar")) return Type.SHOW_EQUALIZER;
		return null;
	}

	private static TurkishCommand parseSource(String s) {
		String q = after(s, "youtube'da", "youtube'dan", "youtubeda", "youtubedan", "youtube'de",
				"youtube müzikte", "youtube müzikten", "yutupta", "yutuptan");
		if (q != null) {
			String f = strip(q, FIND_VERBS);
			if (!f.equals(q)) return cmd(Type.YT_SEARCH, cleanQuery(f));
			return cmd(Type.YT_PLAY, cleanQuery(strip(q, PLAY_VERBS)));
		}
		q = after(s, "televizyonda", "televizyondan", "tv'de", "tv'den", "tvde");
		if (q != null) return cmd(Type.TV_PLAY, cleanChannel(strip(strip(q, FIND_VERBS), PLAY_VERBS)));
		q = after(s, "internette", "internetten", "google'da", "google'dan", "googleda", "webde",
				"web'de");
		if (q != null) return cmd(Type.WEB_SEARCH, strip(strip(q, FIND_VERBS), OPEN));
		return null;
	}

	private static TurkishCommand parseNavigation(String s) {
		for (String p : new String[]{"ev adresimi ", "ev adresim ", "ev adresi "}) {
			if (s.startsWith(p)) return cmd(Type.SET_HOME, cleanAddress(s.substring(p.length())));
		}
		for (String p : new String[]{"iş adresimi ", "iş adresim ", "iş adresi "}) {
			if (s.startsWith(p)) return cmd(Type.SET_WORK, cleanAddress(s.substring(p.length())));
		}

		String q = after(s, "en yakın", "en yakındaki", "yakındaki", "yakınımdaki", "yakınlardaki");
		if (q != null) {
			q = strip(strip(q, GO_VERBS), "nerede", "bul", "göster", "aç", "ara", "yol tarifi ver",
					"var mı");
			return cmd(Type.NAV_NEAREST, dative(q, false));
		}

		boolean route = any(s, "yol tarifi", "navigasyon", "rota");
		String d = strip(s, GO_VERBS);
		boolean go = !d.equals(s);
		if (!go && !route) return null;
		// "ana ekrana git" is not an address
		if (!route && ((parseScreen(d) != null) || starts(d, "ana ekran", "ana sayfa", "ayar",
				"favori", "sonraki", "önceki", "youtube"))) {
			return null;
		}

		if (route) {
			for (String p : new String[]{"navigasyonu", "navigasyon", "yol tarifi", "yol tarifini",
					"rotası", "rotayı", "rota", "oluştur", "çiz", "başlat", "ver", "aç", "göster", "için",
					"istiyorum"}) {
				d = (' ' + d + ' ').replace(' ' + p + ' ', " ").trim();
			}
		}

		for (String p : new String[]{"beni ", "bizi ", "bana ", "hadi ", "haydi "}) {
			if (d.startsWith(p)) d = d.substring(p.length());
		}

		if (whole(d, "eve", "ev", "evime", "evimize")) return cmd(Type.NAV_HOME);
		if (whole(d, "işe", "iş", "iş yerine", "iş yerime", "işyerine", "işyerime", "ofise")) {
			return cmd(Type.NAV_WORK);
		}
		d = dative(d, go);
		return d.isEmpty() ? (route ? cmd(Type.SHOW_DRIVE) : null) : cmd(Type.NAV_TO, d);
	}

	/** Removes the dative suffix: kadıköy'e, ankaraya, istanbula, gezi parkına. */
	static String dative(String s, boolean consonant) {
		int i = s.lastIndexOf('\'');
		if ((i > 0) && (s.indexOf(' ', i) < 0)) return s.substring(0, i).trim();
		int n = s.length();
		if (n < 4) return s;
		char last = s.charAt(n - 1);
		if ((last != 'a') && (last != 'e')) return s;
		char c1 = s.charAt(n - 2);
		char c2 = s.charAt(n - 3);
		if ((c1 == 'y') && isVowel(c2)) return s.substring(0, n - 2);
		if ((c1 == 'n') && ("ıiuü".indexOf(c2) >= 0)) return s.substring(0, n - 2);
		return (consonant && !isVowel(c1)) ? s.substring(0, n - 1) : s;
	}

	private static boolean isVowel(char c) {
		return "aeıioöuü".indexOf(c) >= 0;
	}

	private static TurkishCommand parseSeek(String s) {
		boolean fwd = any(s, "ileri");
		boolean back = any(s, "geri");
		if (fwd == back) return null;
		int sum = 0;
		int cur = -1;
		for (String w : s.split(" ")) {
			Integer n = NUMS.get(w);
			if ((n == null) && w.matches("\\d{1,4}")) n = Integer.parseInt(w);
			if (n != null) cur = Math.max(cur, 0) + n;
			else if (w.startsWith("saniye")) {
				sum += Math.max(cur, 1);
				cur = -1;
			} else if (w.startsWith("dakika")) {
				sum += Math.max(cur, 1) * 60;
				cur = -1;
			} else if (w.startsWith("saat")) {
				sum += Math.max(cur, 1) * 3600;
				cur = -1;
			}
		}
		if (sum == 0) {
			if (cur > 0) sum = cur;
			else if (whole(s, "ileri", "geri", "ileri sar", "geri sar", "biraz ileri sar",
					"biraz geri sar", "ileri al", "geri al")) sum = 30;
			else return null;
		}
		return new TurkishCommand(Type.SEEK, "", fwd ? sum : -sum);
	}

	private static boolean isChannel(String s) {
		if (any(s, "kanalı", "kanalını")) return true;
		return starts(s, CHANNELS);
	}

	private static String cleanChannel(String s) {
		s = strip(s, "kanalını", "kanalı", "canlı izle", "canlı");
		int i = s.lastIndexOf('\'');
		return ((i > 0) ? s.substring(0, i) : s).trim();
	}

	private static String cleanQuery(String s) {
		s = strip(s, "şarkısını", "şarkısı", "şarkılarını", "şarkıları", "parçasını", "videosunu",
				"videolarını", "adlı şarkıyı", "isimli şarkıyı");
		int i = s.lastIndexOf('\'');
		// tarkan'ı, sezen aksu'dan
		if ((i > 0) && (s.indexOf(' ', i) < 0) && (s.length() - i <= 5)) s = s.substring(0, i);
		return s.trim();
	}

	private static String cleanAddress(String s) {
		return strip(s, "olarak kaydet", "olarak ayarla", "olsun", "kaydet", "yap");
	}

	static String normalize(String text) {
		String s = text.toLowerCase(TR).replace('’', '\'').replace('`', '\'');
		s = s.replaceAll("[.!?;:\"]", " ").replaceAll("\\s+", " ").trim();
		for (String p : new String[]{"hey dolphin ", "dolphin ", "asistan ", "lütfen "}) {
			if (s.startsWith(p)) s = s.substring(p.length());
		}
		if (s.endsWith(" lütfen")) s = s.substring(0, s.length() - 7);
		return s.trim();
	}

	/** Contains any of the phrases. The phrase must start at the beginning of a word. */
	private static boolean any(String s, String... phrases) {
		String t = ' ' + s;
		for (String p : phrases) if (t.contains(' ' + p)) return true;
		return false;
	}

	private static boolean starts(String s, String... phrases) {
		for (String p : phrases) if (s.startsWith(p)) return true;
		return false;
	}

	private static boolean whole(String s, String... phrases) {
		for (String p : phrases) if (s.equals(p)) return true;
		return false;
	}

	/** Removes the longest matching word sequence at the end. */
	private static String strip(String s, String... ends) {
		String best = null;
		for (String e : ends) {
			if (s.endsWith(' ' + e) && ((best == null) || (e.length() > best.length()))) best = e;
		}
		return (best == null) ? s : s.substring(0, s.length() - best.length()).trim();
	}

	private static String after(String s, String... starts) {
		for (String p : starts) {
			if (s.startsWith(p + ' ')) return s.substring(p.length() + 1).trim();
		}
		return null;
	}
}
