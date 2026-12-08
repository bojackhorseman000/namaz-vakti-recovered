# Namaz Vakti — Wear OS (V53, ilk sürüm)

Mevcut V52 üreticisi değişmeden çalışır; build-script.sh sonuna eklenen overlay
telefon projesine Wear Data Layer köprüsünü ve ayrı :wear Android modülünü ekler.
Her iki uygulamanın applicationId değeri com.turkhunmete.namazvakti.
İki APK **aynı imza sertifikasıyla** imzalanmalıdır. Telefon sürüm kodu 53
olduğundan V52 üzerine aynı sertifikayla güncelleme yapılabilir.

## Derleme

JDK 17, Android SDK 35, Gradle 8.9 ve Google Maven erişimi gerekir.
Depo kökünde:

```bash
HTML_FILE="$PWD/namaz_v43_recovered.html" bash build-script.sh
gradle :app:assembleDebug :wear:assembleDebug
```

Android Studio'da üretilen kök Gradle projesi açılıp iki modül ayrı çalıştırılabilir.
APK yolları: app/build/outputs/apk/debug/app-debug.apk ve
wear/build/outputs/apk/debug/wear-debug.apk.

```bash
adb -s TELEFON_SERIAL install -r app/build/outputs/apk/debug/app-debug.apk
adb -s SAAT_SERIAL install -r wear/build/outputs/apk/debug/wear-debug.apk
```

Mevcut telefon APK'sı farklı sertifikalıysa debug APK onun üzerine kurulamaz.
Veri kaybını önlemek için eski uygulamayı kaldırmadan önce aynı sertifikayı kullanın
ve uygulama içi yedeği alın. Google Play Services ve Android telefonla eşleştirilmiş
Wear OS (API 26+) gerekir.

## Senkronizasyon

Telefon kaynak otoritedir. Yerel WebView'deki aktif takvimden bugünden itibaren
en çok 180 günlük mevcut kayıtlar, telefon saat dilimi ve bugünkü beş farz takip
durumu /namaz/v1/snapshot DataItem yoluna yayınlanır. Kaydetme, görünürlük ve
15 saniyelik görünür ekran kontrolü aktarımı tetikler. Değişmeyen JSON tekrar
yayınlanmaz; Data Layer bağlantı geri geldiğinde eşitleyebilir. Saat listener
servisiyle veriyi yerel SharedPreferences'a kaydeder; açılışta DataItem'ları
yeniden okur. Yenile düğmesi mevcut Data Layer verisini tekrar okur, telefonu
uzaktan açmaz. Saat kalan süreyi kendi saatinden hesaplar; eksik tarihlerde
başka bir günün vaktini göstermemeye çalışır. 2026 varsayılan takvimi bittiğinde
telefona yeni takvim içe aktarılmalıdır.

İlk sürüm telefon → saat tek yönlüdür. Saatten Kıldım yazma, V52 alarm onaylarıyla
birleşme, bağımsız saat alarmları, Tile ve complication henüz yoktur.
Telefon alarmları değiştirilmemiştir; sistemin normal bildirim yansıtması
eşleştirme/izin/kanal ayarlarına bağlıdır. Yeni takvim veya takip değişikliği için
telefon uygulamasının açılması gerekir; telefon arka plandayken yeni snapshot
üretilmez. Takip verisinin yalnızca güncel günü aktarılır.

## Kabul testleri (gerçek telefon + saat)

- İki APK aynı imza ile kuruluyor; V52 telefon verileri korunuyor.
- Saat ilk açılışında boş durum gösteriyor; telefon açılınca aynı 7 saat geliyor.
- Telefon takvim CSV/JSON değişikliği ve günlük Kıldım işaretleri en geç
  bir sonraki görünür ekran kontrolünde Data Layer'a yayınlanıyor.
- Bluetooth/Wi-Fi kesildiğinde kayıtlı takvim, geri sayım ve sonraki gün mevcutsa
  çalışıyor; bağlantı geldiğinde güncelleniyor.
- 23:59 → 00:00, yatsı sonu ve takvim sonu senaryolarında eski gün verisi
  bugünkü veri diye gösterilmiyor.
- Saat uygulaması kapalıyken yeni snapshot listener tarafından saklanıyor.
- Mevcut telefon alarmı, Kıldım bildirimi ve yedek işlevleri gerileme testinden geçiyor.

Bu PR'da Android derlemesi ve fiziksel cihaz testi yapılmadı.
