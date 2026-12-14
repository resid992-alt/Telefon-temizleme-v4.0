# V5.1 PRO · Test və təhlükəsizlik hesabatı

[472fa9d mənbə kommiti](https://github.com/resid992-alt/Telefon-temizleme-v4.0/commit/472fa9d8d3f5ef5f91b28cbd988694b2c4beae74) · [GitHub Actions 49289023819](https://github.com/resid992-alt/Telefon-temizleme-v4.0/actions/runs/49289023819) · 14.12.2026

## APK və məlumatların saxlanması

- Paket az.temiz.cleaner, versionCode 11 → 12, versionName 5.1. Min API 30, target və compile 34. JDK 17, Gradle 8.7. Yalnız pulsuz standart GitHub icraçıları işlədildi.
- Lokal V5 və V5.1 üçün Google apksig ilə doğrulanmış sertifikat SHA-256 `188cdf6355f41adf78d15ca2d393a73139acbdc39f5c07b52a4399367ad0093f`. Mövcud məxfi açar Windows profilində saxlanır. Açar repozitoriyaya daxil edilməyib.
- İmzalı V5.1 APK 5 043 544 baytdır. SHA-256 `4bdecd45d43cd1465ec30dfadea755ada5a66b0752a611869b358d424f87b6ff`.
- Eyni imzalı V5 buraxılışının üzərinə yeniləmənin paket, imza və versiya şərtləri ödənir. V5-in DB versiyası, fayl yolları və seçim anbarı dəyişməyib. Tətbiqi silməyin, məlumatlarını təmizləməyin. Köhnə V4 və GitHub debug APK-larında imza fərqli ola bilər. [Android imzalama qaydaları](https://developer.android.com/studio/publish/app-signing).

## Yoxlamalar

| Sınaq | Nəticə |
| --- | --- |
| Yığım və paket | Release, debug və test APK-ları quruldu. Manifest, aktiv HTML, JS körpüsü, köhnə avtomatlaşdırma siniflərinin yoxluğu yoxlandı. 6 JVM testi keçdi. |
| Android 11 / API 30 | Google APIs x86_64, 11,883 s, bir çoxaddımlı offlineWorkflow sınağı keçdi. |
| Android 16 / API 36 | Google APIs x86_64, 19,154 s, eyni sınaq keçdi. |
| Panel | Dörd əsas düymə, dairə daxilində mətn, hər iki dairənin DOM klikindən sonra tələb olunan panel başlığı, doqquz əvvəlki ekran yolu, üç mövzu. |
| Bildiriş | Səssiz, yalnız iş zamanı və sönülü rejimlər, üç əməl və təfərrüat keçidi yoxlandı. API 36-da icazəsiz vəziyyət və test vasitəsilə icazənin verilməsi sınaqdan keçdi. Real istehsalçı panelinin görünüşü yoxlanmayıb. |
| Plan və şərtlər | WorkManager günlük işinin yaradılması, ləğvi, fasilə, boş yer, batareya və temperatur məntiqi. Vaxtın keçməsi ilə real dövri icra, Doze və uzunmüddətli şarj sınağı aparılmayıb. |
| Keş və RAM | 2048 baytlıq test ikon faylı, dayandırılmış əməliyyatda sıfır silmə, idarə olunmayan faylın qorunması, real silinmiş həcm, təkrar boş təmizləmə və iki müsbət RAM ölçməsi təsdiqləndi. |
| Qoruma və növbə | Sistem paketinin və istisnanın bloklanması, ləğv edilmiş test növbəsinin boşalması. Digər tətbiqin ayarlarında düymənin əl ilə basılması və müxtəlif istehsalçı menyuları yoxlanmayıb. |
| V5 reqressiyası | İnternet və media icazəsi olmadan iş, sonradan media girişi, natamam vəziyyətdən davam, təkrar SHA-256/dHash, orijinalın qorunması, MediaStore ləğvi və bərpa vəziyyəti, köhnə test parametrinin saxlanması, widget və QS qeydiyyatı keçdi. Media dialoqunun nəticəsi test faylı ilə simulyasiya edildi. |

Emulatorlarda eyni mənbənin debug variantı işlədi. Fiziki telefon, imzalanmış release-in V5 üzərinə faktiki quraşdırılması, bütün real tətbiqlərin statistikası, Android 12–15, SAF seyfinin tam dövrü və aşağı RAM-lı cihaz ayrıca sınaqdan keçirilməyib. Ekran görüntülərindəki 2 KiB test faylıdır.

## Android və Google Play

[StorageManager.ACTION_CLEAR_APP_CACHE](https://developer.android.com/reference/android/os/storage/StorageManager#ACTION_CLEAR_APP_CACHE) xarici keşlər üçün xüsusi MANAGE_EXTERNAL_STORAGE tələb edir. Bu yığım həmin icazəni elan etmir. Sistem əməliyyatı buna görə bağlıdır. Aktiv seçim hər tətbiqin sistem ayarlarıdır. [Google Play geniş yaddaş icazəsini məhdudlaşdırır](https://developer.android.com/training/data-storage/manage-all-files). Mövcud media girişinin mağaza üçün əsaslandırılması və aktual target SDK tələbi nəşrdən əvvəl ayrıca qiymətləndirilməlidir. Play təsdiqi yoxdur.

V4 CacheAccessibilityService pəncərə mətninə görə düymələri seçib ACTION_CLICK çağırırdı. V5.1 bunu yığıma qaytarmır. [Android 14 proses məhdudiyyətləri](https://developer.android.com/about/versions/14/behavior-changes-all#kill-background-processes) saxlanıb. Əlavə overlay və yeni foreground service yoxdur. V5-in [icazə siyahısına](SECURITY-V5.md) yalnız [POST_NOTIFICATIONS](https://developer.android.com/develop/ui/views/notifications/notification-permission) əlavə olunub.

Bildirişdə son ölçmələr göstərilir. Dayandır düyməsi fasilə verir, İndi təmizlə öz keşini yoxlayır, Keşləri təmizlə seçim panelini açır. Ətraflı məlumat üçün bildirişin özünə toxunun. Daimi görünüşü və ikonları Android idarə edir.
