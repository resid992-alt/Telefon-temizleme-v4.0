# Təmiz Telefon PRO 5.0 · İcazə və məlumat təhlükəsizliyi

Tətbiq identifikatoru `az.temiz.cleaner` olaraq qalır. Min API 30, compile və target API 34-dür. Bu yığım üçün Play nəşrinin uyğunluğu təsdiqlənməyib. V4 auditi və köhnə imza [ayrıca sənəddədir](AUDIT-V4.md).

## Yığılmış manifest

| İcazə | İstifadə |
| --- | --- |
| READ_EXTERNAL_STORAGE | API 30–32-də yalnız media düyməsi ilə istənir. |
| READ_MEDIA_IMAGES, READ_MEDIA_VIDEO | API 33 və sonrakı versiyalarda vizual medianın oxunması. |
| READ_MEDIA_VISUAL_USER_SELECTED | API 34 və yuxarıda istifadəçinin seçdiyi şəkil və videolara məhdud giriş. [Android sənədi](https://developer.android.com/about/versions/14/changes/partial-photo-video-access). |
| READ_MEDIA_AUDIO | API 33-dən başlayaraq ayrıca audio seçimi. |
| ACCESS_NETWORK_STATE | Yalnız aktiv bağlantı növü və sistemin təsdiq vəziyyəti. |
| PACKAGE_USAGE_STATS | İstəyə bağlı xüsusi giriş. StorageStatsManager görünən launcher tətbiqlərinin həcmini və keşini oxuyur. Giriş olmadan yalnız öz tətbiqinin statistikası istənir. |
| WAKE_LOCK, RECEIVE_BOOT_COMPLETED, FOREGROUND_SERVICE | WorkManager kitabxanasının birləşdirilən manifestindən gəlir. V5 özü foreground service başlatmır, istisna enerji rejimi tələb etmir. |
| az.temiz.cleaner.DYNAMIC_RECEIVER_NOT_EXPORTED_PERMISSION | AndroidX-in daxili qəbuledici icazəsi. |

INTERNET, MANAGE_EXTERNAL_STORAGE, KILL_BACKGROUND_PROCESSES, REQUEST_DELETE_PACKAGES, POST_NOTIFICATIONS, REQUEST_IGNORE_BATTERY_OPTIMIZATIONS istənmir. Girişlər ilk açılışda tələb olunmur. Temperatur xəbərdarlıqları paneldədir. Üçüncü tərəf analitika xidməti, fayl göndərmə və avtomatik paylaşma yoxdur.

## Sərhədlər

* Köhnə Java/Kotlin və WebView mənbələri müqayisə üçün saxlanıb. Gradle V5 üçün `app/src/guardian` seçir. Accessibility xidməti manifestdə qeydiyyatdan çıxarılıb. Yığım DEX daxilində köhnə xidməti və Cleaner sinfini yoxlayır. Sistem və təhlükəsizlik tətbiqlərini dayandırmaq, silmək və ya onların keşini dəyişmək üçün kod yolu yoxdur. Keş üçün yalnız sistem ayarlarına keçid var.
* WebView lokal HTML-i yaddaşdan yükləyir. Şəbəkə, fayl, content URI və xarici naviqasiya bağlanıb. CSP skripti məhdudlaşdırır. Fayl adları DOM-a mətn kimi əlavə edilir. Körpü fayl silməyə sərbəst yol qəbul etmir. Yerli bazadakı identifikator, əhatə, qoruma və nativ təsdiq yenidən yoxlanır.
* MediaStore yalnız əsas ortaq yaddaşda icazəli şəkil, video və audionu indeksləyir. Əlavə fayl və qovluqlar sistem seçicisi ilə verilir. [SAF məhdudiyyətlərinə](https://developer.android.com/training/data-storage/shared/documents-files) görə Android/data, Android/obb, kök və Download kök qovluğunda məhdudiyyətlər var. Fərdi endirmə seçilə bilər. Başqa provayderlərdə təhlükəsiz köçürmə yoxdursa ancaq baxış verilir.
* Eyni ölçü, dəyişiklik vaxtı, ünvan və MediaStore nəsli/versiyası ilə uyğun keş təkrar istifadə edilir. SAF provayderinin tarix və ölçünü dəyişmədən məzmunu dəyişməsi aşkar edilməyə bilər. Köçürmədən əvvəl məlum SHA-256 yenə yoxlanır. dHash yaxınlığı əsasında heç nə silinmir.
* Şəxsi fayllar daxil olmaqla hər köçürmə və daimi silmə iki nativ təsdiq istəyir. Sistem mediasında əlavə [MediaStore dialoqu](https://developer.android.com/reference/android/provider/MediaStore#createTrashRequest(android.content.ContentResolver,%20java.util.Collection%3Candroid.net.Uri%3E,%20boolean)) istifadə edilir. Nəticə yenidən oxunur. Bərpa mərkəzi yalnız V5-də başladılan əməliyyatları izləyir. Android son tarixi bildirməsə, tarix uydurulmur. Xarici dəyişiklik və müddət bitməsindən sonra əlçatmaz qeydlər qala bilər.
* Cihazdakı yerli sənəd provayderi üçün tətbiqin öz noBackupFilesDir qovluğunda nüsxə yaradılır. Axın, ölçü, sinxron disk yazısı və hash yoxlamasından sonra mənbənin silinməsi istənir. Qovluqlar avtomatik silinmir. Saxlanma vaxtı limitsizdir. Android-in fayl izolyasiyası istifadə olunur, ayrıca parolla şifrələmə yoxdur. Tətbiqi silmək və ya məlumatlarını sıfırlamaq bu nüsxələri itirir. Bərpa zamanı əvvəlki yol göstərilir, istifadəçi yeni sənəd yaradır. Hash təsdiqindən sonra belə nüsxə ayrıca silinənə qədər qalır.
* Əməliyyat jurnalı yerli SQLite-da adları, yolları və tarixləri saxlayır. İcazəni geri almaq tarixçəni silmir. Android backup söndürülüb. Uğursuz əməliyyat, zibil qutusuna köçürmə və seyf boşaldılmış bayt kimi hesablanmır. Eyni fayllar üçün göstərilən artıq həcm nəzəri hesabdır, qorunan fayllar və faktiki disk bölgüsü səbəbilə əlçatan qənaət daha az ola bilər.

## Plan və resurslar

[WorkManager](https://developer.android.com/develop/background-work/background-tasks/persistent/getting-started/define-work) intervalları 15 dəqiqə ilə 30 gün arasındadır. Aşağı batareya və disk məhdudiyyəti aktivdir. İstəyə görə şarj tələb edilir. Sistemin Doze və iş kvotaları vaxtı dəyişə bilər. Telefon sönülü olarkən işləmir. Worker yalnız ölçür və indeksləyir. Bir hissə təxminən 75 saniyə və ya 1500 addımla (low-RAM cihazda 400) məhdudlaşır. SQLite növbəsi növbəti işə ötürülür. Çox böyük bir faylın yarımçıq hash hesabı yenidən başlaya bilər. Natamam və icazəsi olmayan nəticələr tam sayılmır.

CPU cihaz temperaturu yalnız [HardwarePropertiesManager](https://developer.android.com/reference/android/os/HardwarePropertiesManager) icazə verdikdə oxunur. Adi tətbiqlərdə əlçatmaz ola bilər. CPU vaxtı yalnız Təmiz Telefon prosesinin bir nüvəyə nisbətidir. Batareya temperaturu ayrıca göstərilir. 42 °C hazırkı proqram xəbərdarlığı həddidir.
