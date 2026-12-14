# Təmiz Telefon V5 PRO · Yekun test hesabatı

14.12.2026 · [40840fc mənbə kommiti](https://github.com/resid992-alt/Telefon-temizleme-v4.0/commit/40840fcc4dae83fb098fbeb5f0f3b58f342b2161) · [GitHub Actions 49277659162](https://github.com/resid992-alt/Telefon-temizleme-v4.0/actions/runs/49277659162)

**Nəticə** — release yığımı, 6 JVM testi və iki emulatorda hərəsində bir çoxaddımlı Android sınağı uğurludur. Emulatorlarda eyni kommitin debug APK-sı işlədi. Lokal imzalanmış release APK quraşdırılmayıb. Fiziki cihaz sınağı aparılmayıb.

## APK və keçid qərarı

| Meyar | Yoxlanmış nəticə |
| --- | --- |
| Paket | az.temiz.cleaner · 5.0 (11) · min 30 · target 34 |
| Buraxılış faylı | Temiz-Telefon-V5-PRO-5.0-11.apk · 5 010 776 bayt |
| APK SHA-256 | `3ba9e3820c6c1a46c87b063ff70ae212fe9d6d0c9e99820341a6d36b87b8b54c` |
| V5 sertifikatı | `188cdf6355f41adf78d15ca2d393a73139acbdc39f5c07b52a4399367ad0093f` |
| Tapılmış V4 sertifikatı | `9da3120c3509e09efe754cb4bc0b5b28f83daabe83103dce1fd2c49ef2fbadb2` |

**V4 üzərinə quraşdırmayın.** Sertifikatlar fərqlidir. İmzaya uyğun orijinal məxfi açar tapılmadı. İstifadəçinin telefonundakı APK ayrıca araşdırılmayıb. V4-ü silmədən saxlayın. V5 ayrıca sınaq cihazında istifadə oluna bilər. Yeni açarın DPAPI ilə qorunan parolla yenidən oxunduğu və V5 sertifikatının eyni qaldığı yoxlanıldı. [Yığım qaydası](BUILD.md).

Google apksig 8.5.2 V5 v3 imzasını doğruladı. GitHub arxivinin SHA-256-si və imzalanmamış APK-nın checksum-u uyğun gəldi. İmzalanmadan əvvəl və sonra 76 ZIP girişinin açılmış məzmunu eynidir. Üç veb resursu lokal mənbə ilə müqayisə edildi. DEX-də köhnə Cleaner, Accessibility, CleanJobService və proses dayandırma çağırışı tapılmadı. [İcazə hesabatı](SECURITY-V5.md).

## Ssenarilər və sübut

| Sınaq | Nəticə və sərhəd |
| --- | --- |
| Android 11, API 30 | Google APIs x86_64, offlineWorkflow keçdi, 9,192 s. Köhnə WebView-də açılış və dairələrin mövqeyi düzəldildi. |
| Android 16, API 36 | Google APIs x86_64, offlineWorkflow keçdi, 17,214 s. Vidcetin asinxron görünməsi üçün test 15 saniyəyədək gözləyir. |
| Şəbəkəsiz istifadə | Wi-Fi və mobil data söndürmə əmrləri icra edildi. INTERNET icazəsinin olmadığı və bütün bölmələrin açıldığı yoxlandı. |
| İcazə yoxdur | İlkin media girişi olmadan skan denied vəziyyəti qaytardı. Sistem dialoqunda təkrar imtina və seçilmiş media ilə bütün kombinasiya ssenariləri sınanmadı. |
| Panel, widget, QS | Doqquz bölmə, üç mövzu, dairələrin sərhədləri, vidcetin provayder siyahısı və tile xidmətinin icazəsi yoxlandı. Baş ekrana əlavə və real toxunuş sınağı edilməyib. |
| Plan və fasilə | WorkManager gündəlik işinin yaradılması və ləğvi, fasilə zamanı fon skanının başlamaması, axın dayandırma testi keçdi. Həftəlik real gözləmə, Doze, yenidən açılış və ekran sönülü uzun test aparılmadı. |
| Natamam və təkrar skan | İndeksləmədən sonra limit vəziyyəti testdə təyin edildi, eyni skan ID-si ilə davam etdi. Təkrar skanda nəticə və orijinal seçimi saxlandı. 75 saniyəlik real limitin dolması sınanmadı. |
| Dublikat və qoruma | Üç süni PNG ilə tam eyni cüt, fərqli rəngli vizual oxşar şəkil, ayrı siyahılar, seçilmiş orijinalın qorunması yoxlandı. Sistem yolları, şəxsi açar və istisna sərhədi JVM-də sınandı. |
| Silinmə və bərpa | Test öz MediaStore faylı üçün Android sorğusu yaratdı. Ləğv, IS_TRASHED keçidi, jurnal və bərpa yoxlandı. Sistem dialoqunda insan təsdiqi imitasiya edildi. SAF seyfinin tam dövrü, silmə zamanı enerji itkisi və daimi silmə dialoqu yoxlanmadı. |
| Boş və böyük fayl, az RAM | Boş axının SHA-256-si, 64 MiB sintetik axında 64 KiB hədd, 1 TiB metadata və aşağı RAM qaydası keçdi. Real dolu disk, çoxlu fayl və aşağı RAM-lı fiziki cihaz ölçülməyib. |
| Köhnə məlumat | Başlanğıc arxivində 57 fayl ayrıca yoxlandı. Əvvəlki s/wl parametrinin test dəyəri açılışdan sonra qaldı. Faktiki V4 → V5 yeniləməsi icra olunmayıb. |
| NİDA | Node yoxlaması səkkiz qaydanı və naməlum ölçmələri sınaqdan keçirdi. JSON sxemi normal nümunəni qəbul etdi, 101% CPU yükünü rədd etdi. Windows adapteri, xidmət və sistem dəyişiklikləri yoxdur. |

Android 12–15 cihazları ayrıca işə salınmadı. API 31–32 üçün köhnə media icazəsi, 33 üçün ayrı media qrupları, 34–36 üçün qismən media və PendingIntent keçidi mənbədə nəzərdən keçirildi. Fərdi istehsalçı ekranları, temperatur sensorları və geniş yaddaş icazələri üzrə davranış fiziki cihaz təsdiqi tələb edir.

İlk emulator işlərində AVD ünvanı uyğun gəlmirdi. Sonra Android 11 WebView açılış xətası, dairə mətninin mövqeyi və vidcet qeydiyyatının vaxtından asılı sınaq problemi düzəldildi. Yekun CI keçidi bu düzəlişlərdən sonradır. Təhvil arxivinin evidence qovluğunda JUnit XML, cihaz test çıxışları, ekran görüntüləri və APK icazələri var.
