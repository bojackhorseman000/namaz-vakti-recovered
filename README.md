# Namaz Vakti V53 (stabilization)

Android Studio ile kök dizini aç: JDK 17, Android SDK 35, Gradle 8.9. `gradle assembleDebug` veya `bash build-script.sh assembleDebug`. GitHub Actions derleme, lint ve JavaScript kontrolü yapar; debug APK CI artifact'idir (eski imzalı APK'nın üzerine kurulması aynı imzayı gerektirir).

## Tasarım
- Mevcut WebView HTML/CSS, uygulama kimliği ve file:///android_asset/index.html origin'i korunur. Eski kaynaklar referans olarak durur; yeni kaynak doğrudan app/ altında.
- Kayseri / Europe/Istanbul; 2017 sonrası UTC+03:00 UI. Gömülü 2026 verisi aynen korunur. 2027 vakitleri uydurulmaz; doğrulanmış CSV/JSON yükle. Yeni takvim mevcut takvime birleştirilir; aynı tarihler yeni veriyle değiştirilir. Tarih bulunmazsa açık uyarı.
- Android tüm takvimi ve ayarları saklar, bir sonraki vakit sınırını veya ön alarmı planlar; özet normal sessiz bildirim, Android kronometresi; 45 saniyelik watchdog ve dataSync FGS kaldırıldı. Bildirim kapatılabilir.
- Tam alarm iznini Ayarlar > Alarm Bildirimleri'nden ver; yoksa Android geciktirebilir. Doze, üretici pil politikası, cihazın kapalı olması ve zorla durdurma teslim garantisini engeller. V53 güncellemesi sonrasında en az bir kez uygulamayı aç.
- Bildirimde Kıldım ile çetele aynı native onay kayıtlarıyla senkronize olur. Tekrar sadece etkin, onaylanmamış vakit aralığında; sonraki vakit veya bitişte iptal. Test bildirimi tekrar zinciri başlatmaz.
- Yerel yedekleme: eski uygulamayı kaldırmadan önce JSON yedek al; Android otomatik bulut yedeklemesi kapalı. CSV/JSON dosyaları 8 MB ile sınırlı.

## Kontrol
`node tests/calendar.test.cjs`. CI ayrıca APK üretir. Fiziksel cihazda izinler, ekran kilidi, Doze, gün değişimi, cihaz yeniden başlatma, V52 imzalı güncelleme, Kıldım ve yedek geri yükleme test edilmeli. Bu dal bir sürüm adayıdır; doğrulanmış 2027 takvimi dahil değildir.
