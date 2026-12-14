# Təmiz Telefon V5.1 PRO · Smart Optimization Edition

14 dekabr 2026 · az.temiz.cleaner · 5.1 (12) · baza a31d997

## İstifadə qaydası

- **Ana** — RAM dairəsi resurs mərkəzini, yaddaş dairəsi keş panelini açır. Təhlükəsiz optimallaşdırma Təmiz Telefonun yaddaşdakı ikonlarını, öz idarə etdiyi disk ikon keşini və ekrandan başladıldıqda WebView-in yaddaş keşini təmizləyir. Əvvəlki və sonrakı boş RAM, prosesin PSS həcmi və silinməsi təsdiqlənən ikon baytları göstərilir.
- **Təmizlik** — ümumi skan, dərin analiz, böyük fayllar, köhnə endirmələr, apk, müvəqqəti fayllar, mesajlaşma mediası, dublikatlar və bərpa bir yerdədir. MediaStore, seçilmiş sənədlər, SHA-256, dHash, istisnalar, seyf və zibil qutusu saxlanıb.
- **Monitor** — real ölçmələr, tarixçə, istilik, oyun öncəsi göstəricilər və son 40 optimallaşdırma qeydi. RAM mərkəzində yalnız Android-in qaytardığı proseslər aktivlik tarixçəsindən ayrı göstərilir. 1, 6 və 24 saatlıq filtrlər, 30 günlük qeydsiz tətbiqlər və qorunanlar var.
- **Ayarlar** — mövzu, girişlər, avtomatik yoxlama və bildiriş rejimi. Plan 30 dəqiqə, 1/2/3/6/12 saat, gün, həftə və 15–43 200 dəqiqəlik fərdi intervalı qəbul edir. Planı saxlayanda fasilə bitir. “Fasilə” icranı saxlayır. “Davam et” dərhal əl ilə yoxlama başlada bilər.
- Vidcetin düyməsi keş mərkəzini, Quick Settings RAM panelini açır. Bildiriş rejimi ilkin olaraq sönülüdür. Android 13+ icazəsi yalnız bildirişi aktivləşdirəndə istənir.

## İdarəetmə sərhədləri

**Avtomatik** — plan seçilərsə WorkManager icazəli faylları indeksləyir, görünən tətbiqlərdə əlçatan keşi ölçür. Xüsusi seçimlə yalnız proqramın öz yaratdığı ikon keşini silir. Boş yer 10%-dən çox olduqda aşağı yaddaş rejimi gözləyir. 64 MiB-dan az yer, Android-in yüksək istilik siqnalı, 42 °C və yuxarı batareya temperaturu, yaxud şarj olunmayan cihazda 20%-dən aşağı enerji yoxlamanı təxirə sala bilər. Əlavə sistem məhdudiyyətləri qüvvədədir. Doze zamanı vaxt təxminidir.

**İstifadəçi ilə** — tətbiqləri seçin, növbəyə əlavə edin və hər biri üçün sistem ayarlarını açın. Yaddaş bölməsində yalnız “Keşi təmizlə” seçin. Geri qayıtdıqda tətbiq keşi yenidən ölçür. Ölçü fərqi silinmiş baytlar hesabına yazılmır. Sistem tətbiqləri, aşkar edilmiş idarəçi və təhlükəsizlik tətbiqləri, V4 istisnaları və işarələdiyiniz paketlər növbəyə daxil edilmir. Təhlükəsizlik tətbiqlərinin ad üzrə tanınması bütün istehsalçıları əhatə etmir.

**Məhdudiyyətlər** — proqram digər prosesləri dayandırmır, başqa tətbiqlərin qorunan keşini səssiz silmir, Clear Data əməliyyatını idarə etmir. RAM fərqi sürət artımının sübutu deyil. Son istifadə icazədən və sistem qeydlərindən asılıdır. Qeyd tapılmaması tətbiqin heç işləmədiyini göstərmir.

[İmza, test nəticələri və Google Play qiymətləndirməsi](docs/TEST-V5.1.md)
