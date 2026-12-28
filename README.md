<p align="center">
  <img src="docs/kapak.png" alt="Dolphin Car Player" width="100%">
</p>

<h1 align="center">Dolphin Car Player</h1>

<p align="center">
  <b>Android Auto için modern bir medya oynatıcı ve sürüş asistanı.</b><br>
  <i>Dolphin Car Player — herkes kullansın!</i>
</p>

<p align="center">
  <a href="https://github.com/yalcinuysal3455-arch/Dolphin-Car/releases/latest">
    <img src="https://img.shields.io/github/v/release/yalcinuysal3455-arch/Dolphin-Car?label=APK%20indir&logo=android&style=for-the-badge" alt="APK indir">
  </a>
  <img src="https://img.shields.io/badge/Android%20Auto-destekli-38BDF8?style=for-the-badge&logo=androidauto" alt="Android Auto">
  <img src="https://img.shields.io/badge/lisans-GPL--3.0-blue?style=for-the-badge" alt="GPL-3.0">
</p>

---

## Hakkında

**Dolphin Car Player**, açık kaynaklı [Fermata Media Player](https://github.com/AndreyPavlenko/Fermata) temel alınarak geliştirilmiş, araç ekranına (Android Auto) odaklı özgün bir medya oynatıcı ve sürüş asistanıdır. Kendine özgü bir ana ekranı, temaları, sürüş kadranı, sesli asistanı ve gömülü TV listesi vardır.

> ⚠️ Bu uygulama **ücretsiz ve açık kaynaklıdır**. Para karşılığı satan veya reklam yükleyen siteler/kişiler resmî değildir.

## Öne çıkan özellikler

**Dolphin'e özel**
- 🐬 Özel ana ekran: çalan parça diski, sürüş paneli ve kategorili uygulama kartları
- 🎨 Temalar ve arka planlar: **Dalgalar, Dağlar, Gün Batımı, Şehir, Araba** (özgün vektör sahneler)
- ⏱️ İbreli sürüş kadranı ve anlık hız göstergesi
- 🎙️ **"Dolphin'e sor"** sesli asistanı
- 🧭 Navigasyon kısayolları: Ev, İş, "Arabam nerede?", yakındaki yakıt / park / şarj / kafe
- 📺 Gömülü **Dolphin TV** listesi: TRT ailesi + ücretsiz yerel ve ulusal kanallar (yalnızca resmî/ücretsiz yayınlar)
- 🇹🇷 Tam Türkçe arayüz ve eklenti ayarları

**Fermata tabanından gelen**
- Klasör ve çalma listesi tabanlı medya oynatma (ses & video)
- IPTV eklentisi (XMLTV EPG ve Catchup desteği)
- Favoriler, CUE/M3U çalma listeleri, yer imleri
- Ses efektleri: Ekolayzer, Bass/Ses yükseltme, Virtualizer
- Oynatma motorları: MediaPlayer, ExoPlayer, VLC
- YouTube, Web tarayıcı, ChatGPT ve çeviri eklentileri

## Kurulum

1. [Releases](https://github.com/yalcinuysal3455-arch/Dolphin-Car/releases/latest) sayfasından `arm64` APK dosyasını indir.
2. Telefonda "bilinmeyen kaynaklardan kurulum"a izin ver ve APK'yı kur.
3. Telefonu araca (veya DHU'ya) bağla; Android Auto başlatıcısında **Dolphin Car**'ı seç.
4. Gerçek araçta tam ekran girişi görünmezse, uygulama içindeki **Android Auto kurulum** adımlarını izle.

> Gereksinim: Android Auto destekli bir telefon. APK `arm64-v8a` içindir.

## Derleme

```bash
# Android SDK kurulu olmalı (ANDROID_SDK_ROOT ayarlı)
./gradlew :fermata:packageAutoReleaseUniversalApk -PABI=arm64-v8a -PAPP_ID_SFX=.dolphin
```

İmzalama için kendi anahtarını `local.properties` üzerinden tanımla (depoya anahtar eklenmez).

## Teşekkür & Lisans

Bu proje, **Andrey Pavlenko**'nun [Fermata Media Player](https://github.com/AndreyPavlenko/Fermata) (GPL-3.0) projesinin bir türevidir. Orijinal emeğe teşekkürler.

Dolphin Car Player da **GPL-3.0** ile lisanslıdır — bkz. [LICENSE](LICENSE).

<p align="center"><sub>Dolphin Car Player — herkes kullansın! 🐬</sub></p>
