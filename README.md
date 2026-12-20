# FluidLock 0.2 · deneysel LSPosed modülü

ColorOS 17 görsel referanslarından esinlenen, Samsung SystemUI için bağımsız bir Android projesi. OPPO/Samsung kaynakları ve gönderdiğin ekran görüntüleri projeye dahil değildir.

## GitHub Actions

1. Arşivi **yeni bir depoya**, içindeki `settings.gradle`, `app/` ve gizli `.github/` klasörü **depo kökünde** olacak şekilde aç. Var olan Spark projesindeki Gradle dosyalarının üstüne yazma. ZIP'te workflow zaten doğru yerde; ayrıca verilen `build.yml` aynı dosyadır.
2. İçeriği GitHub'a gönder. **Actions → FluidLock test APK → Run workflow**. `main` veya `master` dalına push da çalıştırır.
3. Run yeşil olunca **Artifacts → FluidLock-test** arşivinde `FluidLock-test.apk` ve `SHA256SUMS` bulunur. Workflow `apksigner verify` ile imzayı doğrular.

Varsayılan imza **her çalıştırmada yeni bir test anahtarıdır**. Bu durumda yeni APK eskisinin üstüne güncelleme olarak kurulamaz. Kalıcı bir **test** PKCS12 anahtarını `fluidlock-ci` takma adıyla oluşturup GitHub Actions Secrets'a Base64 olarak `FLUID_TEST_KEYSTORE_BASE64`, parolayı `FLUID_TEST_STORE_PASSWORD` adıyla ekleyebilirsin. Özel PKCS12 dosyasını veya parolayı commit etme; üretim anahtarı kullanma. PR'lar bu secrets'ı kullanmaz.

Yerel kaynak derleme kontrolü (APK üretmez): JDK 17, Gradle 8.13, Android SDK 36 ve Build Tools 35.0.0 ile `gradle :app:compileDebugJavaWithJavac`.

## Kurulum ve geri alma

- Destekli ve zaten çalışan bir LSPosed kurulumunda test APK'sını kur. Önce ayarlar uygulamasında önizlemeyi dene. LSPosed Manager'da yalnızca **System UI (com.android.systemui)** kapsamını seç. Yeniden başlat, ardından uygulamadaki **Modülü etkinleştir** anahtarını aç. Modül varsayılan olarak kapalıdır.
- Sorunda önce uygulamadan kapat. Gerekirse LSPosed Manager'dan modülü devre dışı bırak ve yeniden başlat. İlk denemeyi ana cihaz yerine bir test cihazında yap.
- `ro.build.version.oneui` okunur; 80500 ve üzeri, 100000 altı Android 16+ Samsung yapıları denenir. One UI 9 için doğrulanmış Samsung görünüm eşlemesi yoktur. Pencere/görünüm bulunamazsa stok arayüz korunur. Bu aralık uyumluluk garantisi değildir.

## Neler var?

| Özellik | Uygulama ve sınırı |
|---|---|
| Saat | Tanınan stok saat görünümü gizlenir. Dört düzen ve on Android font seçeneği var (cihaz bazı aileleri aynı fonta eşleyebilir). TTF/OTF içe aktarmada saat rakamları ve iki nokta uygulama içinde görüntüye çevrilir. Yerel fontu SystemUI ayrıştırmaz. |
| Kilit ekranı editörü | Saat alanına basılı tutunca uygulama içi stil paneli gelir. Seçim kaydedilir; uygulamada bu hareket kapatılabilir. Tarih, medya ve efekt ayarları uygulamada. |
| PIN | Tanınan stok tuşların üzerine saydam cam kenarı çizilir. Basınca parlar, Android tuşun çizim odağını ilettiği sürece çekme yönünde esner, bırakınca yaylanır. Tuşun sınırı ve davranışı değişmez. Parlaklık, esneme ve dönüş süresi ayrı ayarlanır. Tanınan stok yanlış-PIN mesajına dekoratif düşen noktalar eklenir. PIN rakamları veya uzunluğu okunmaz, dokunma verisi kaydedilmez veya aktarılmaz. Firmware çizim odağını iletmezse yalnızca basma parlaması görülebilir. |
| Liquid ve cam | Saat alanında hafif sürükleme ve geri yaylanma, seçilebilir animasyon, cam görünümü veren katmanlı gradyanlar. Ekran/duvar kâğıdı optik kırılması veya tam ekran bulanıklığı değildir. |
| Parmak izi | Seçilebilir dekoratif rozet ve yerel görsel desteği. Sensör hedefi, gerçek stok parmak izi simgesi ve doğrulama değiştirilmez. |
| Now Bar | Özelleştirilebilir renk, kapak kartı, destekli medya oturumlarında oynat/duraklat, ileri/geri ve konum. Açılınca saat yükselir ve küçülür, kapanınca döner. Kilitliyken eser bilgileri varsayılan olarak gizli. Yalnızca bilinen, ayrı **stok medya** görünümü varsa gizlenir; sistemin diğer kartları, durum ve acil durum ikonları korunur. |
| Modlar | Otomatik, müzik, arama (yalnızca etkin arama durumu), kronometre, geri sayım ve kapalı. Kronometreye dokunarak başlat/duraklat, basılı tutarak sıfırla. Geri sayım bardaki yerel sayaçtır, sistem alarmı kurmaz ve SystemUI yeniden başlarsa kaybolur. |
| Ayarlar | One UI'dan esinlenen Türkçe ayarlar, canlı önizleme ve bağımsız PIN efekt örneği. |

## 0.2 PIN önizlemesi

Ayarlar → **PIN · Akışkan cam → PIN efektlerini dene**. Bir sayı üzerine bas, tuşun içinde biraz yana çek ve bırak. Sayılar örnektir ve girilen hiçbir seri tutulmaz. Yanlış PIN animasyonu ayrı bir önizleme düğmesinden başlatılır. Gerçek tuş sürükleme sınırı ve iptali stok Samsung/Android davranışına aittir; PIN oluşturma veya değiştirme ekranına müdahale edilmez.

`bash tools/test-elastic.sh` komutu JDK 17+ ile çizim matematiğini APK üretmeden sınar.

## Cihazda doğrulama

İlk çalıştırmada modül kapalı olmalı; kilit ekranının stok görünümünü önce kontrol et. Ardından cihazda sırayla AOD/ekran kapalı durumu, kilitli saat, PIN ekranı, yanlış ve doğru PIN, biyometri ve acil arama butonlarının stok davranışını, medya oturumu değişimini ve modülü kapattığında stok saatin geri geldiğini kontrol et. Modül ekranda hiç görünmüyorsa cihaz modeli, Android / One UI sürümü ve LSPosed logundan yalnızca `FluidLock:` satırları firmware uyarlaması için yeterli ilk bilgidir. PIN, cihaz seri numarası, kimlik bilgileri veya imza anahtarı gönderme.

Bu sürüm, gerçek One UI 8.5 veya 9.0 cihazında çalıştırılarak doğrulanmadı. Tam ColorOS portu veya biyometri teması değildir.

### Teknik referanslar
- [Android Gradle Plugin 8.11 sürüm notları](https://developer.android.com/build/releases/agp-8-11-0-release-notes)
- [Legacy Xposed API'nin derleme bağımlılığı olarak kullanımı](https://github.com/rovo89/XposedBridge/wiki/Using-the-Xposed-Framework-API)
- [AOSP'de saat görünümlerinin durum simgelerinden ayrıldığı layout](https://android.googlesource.com/platform/frameworks/base/+/97315ca739ed/packages/SystemUI/res-keyguard/layout/keyguard_clock_switch.xml), Samsung uyumuna dair kanıt değildir.

- [Android View kaynak kodu: çizim odağının arka ve ön katmanlara iletilmesi](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/core/java/android/view/View.java).
