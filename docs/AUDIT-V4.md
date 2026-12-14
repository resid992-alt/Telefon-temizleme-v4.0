# V4 bazası və yeniləmə qərarı · 14.12.2026

Baza `dev/v10-pro-reconcile`, `52b1cc29de09e71aabb083669c0aaa796dfe4dc8`. İşçi ağac təmiz idi. Budaq dəyişməzdən qabaq .git daxil olmaqla 57 faylın layihədən kənar ZIP nüsxəsi yaradıldı. Hər faylın SHA-256 dəyəri mənbə ilə müqayisə edildi. Arxiv SHA-256 `F8DD686F9EC3C7F3FA0F1E8714E46849C0A4BE74FF98FAE57BCC112FA193655C`. Bərpa üçün ayrıca qovluğa açın, cari ağacın üzərinə yazmayın.

AGP 8.5.2, Kotlin 1.9.24, Java 17, Gradle 8.7 (CI), min 30, compile/target 34. Wrapper yoxdur. Android Studio JBR 25 var. Lokal SDK, gradle və adb standart yollarda tapılmadı. Köhnə workflow yalnız debug APK qurur. Açar faylı və sabit signingConfig aşkarlanmadı.

Lokal əvvəlki app-debug.apk manifesti az.temiz.cleaner, 4.0 (10), v2 sertifikat SHA-256 `9da3120c3509e09efe754cb4bc0b5b28f83daabe83103dce1fd2c49ef2fbadb2`. Telefonda quraşdırılmış nüsxə yoxlanmayıb. V5 həmin applicationId və 11 kodunu saxlamalıdır. [İmza uyğunluğu](https://developer.android.com/studio/publish/app-signing) olmadan yerində yeniləmə və məlumatların miqrasiyası təsdiqlənə bilməz. APK-dakı açıq sertifikat imzalamaq üçün kifayət etmir. Köhnə tətbiqi silməyin.

## Funksiyalar və risklər

* MainActivity.kt: WebView file girişini, JS və geniş Native körpüsünü açır. Keş, proses, paket, media, sistem, plan və tarixçə əmrləri var. index.html dinamik HTML yaradır. Lokal mənbədə kənar səhifəyə keçidin məhdudlaşdırılması və fayl adlarının mətn kimi çıxarılması lazımdır. [WebView təhlükəsizliyi](https://developer.android.com/privacy-and-security/risks/insecure-webview-native-bridges).
* Cleaner.kt: 4091/4092 JobScheduler, AlarmManager, boot və saatlıq keş. Proses sayı cəhdlərdən götürülür. RAM fərqi müsbət olmayanda ən azı 8 MB göstərilir. Vidcet və QS də bu hesabı çağırır. [Android 14 məhdudiyyəti](https://developer.android.com/about/versions/14/behavior-changes-all#kill-background-processes).
* Tools.kt: aylıq deyil, dövri batareya və disk nümunələri, mesajlaşma media qrupları, bütün fayllara girişlə rekursiv silmə. 90 saniyə, 400 000 giriş, 12 səviyyə və kateqoriya başına 20 000 nəticə hədləri natamamlığı gizlədir. Çatışmayan temperatur 0 olur.
* index.html: qalereya, video, böyük sənəd, tətbiq istifadəsi və icazə paneli, qrafik, üç mövzu, zibil qutusu. Vizual hədd 4 bitdir. Bayt eyniliyi sübut olunmadan şəkil dublikat sayılır.
* Manifest: READ_MEDIA_IMAGES, VIDEO, AUDIO, READ_EXTERNAL_STORAGE (≤32), MANAGE_EXTERNAL_STORAGE, POST_NOTIFICATIONS, KILL_BACKGROUND_PROCESSES, REQUEST_DELETE_PACKAGES, RECEIVE_BOOT_COMPLETED, REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, PACKAGE_USAGE_STATS. Tətbiq açılışında toplu sorğu və ixrac edilən qəbuledicilər əməliyyat səthini artırır.

## Accessibility ayrıca qiymətləndirməsi

CacheAccessibilityService.kt pəncərələri və view ID-ləri oxuyur, ayarlar daxilində mətn uyğunluğu axtarır, avtomatik sürüşdürür və ACTION_CLICK edir. Saatlıq rejim ilk açılışda aktivdir. Müxtəlif dillər, istehsalçı ekranları, düymə seçimi və klikdən sonra nəticənin təsdiqlənməməsi risk yaradır. [Play siyasəti](https://support.google.com/googleplay/android-developer/answer/10964491) məhdud deterministik avtomatlaşdırma ilə avtonom əməliyyatları ayırır. Əlçatanlıq vasitəsi olmayan tətbiq üçün bəyan, aydın açıqlama və razılıq ayrıca qiymətləndirilməlidir. Mağaza uyğunluğu təsdiqi verilməyib. V5-də xidməti qeydiyyatdan və yığımdan çıxarmaq, keş üçün yalnız istifadəçinin açdığı sistem ekranını saxlamaq qərara alındı.
