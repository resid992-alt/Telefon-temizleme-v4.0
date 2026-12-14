# Təmiz Telefon V5 PRO · Smart System Guardian Edition

14 dekabr 2026 · az.temiz.cleaner · versionCode 11 · V4 bazası 52b1cc2

## Yeni

- Ana paneldə RAM və daxili yaddaş dairələri, batareya, enerji, temperatur və istilik xəbərdarlıqları var. Sistem monitoru şəbəkəni, tətbiq ölçülərini və mümkün CPU məlumatlarını göstərir. Son 168 ölçmə saxlanır, qrafiklər son 48 nümunəni göstərir.
- Ağıllı təmizləmə və dərin analiz əsas MediaStore mediası ilə əlavə verilmiş SAF mənbələrini yoxlayır. Böyük fayllar, köhnə endirmələr, müvəqqəti fayllar, boş qovluqlar, APK və mesajlaşma kateqoriyaları ayrıdır. Skan addımları və nəticələri SQLite-da saxlanır.
- Eyni ölçülü fayllar SHA-256 ilə, vizual oxşar şəkillər 64 bit dHash ilə müqayisə edilir. Önizləmə şəkil/video miniatürü, mətn parçası və ya digər növlərdə fayl məlumatıdır. Orijinalı saxlamaq və istisna yaratmaq mümkündür.
- Android zibil qutusu, yerli sənəd provayderi üçün yoxlanan nüsxə, istifadəçi təsdiqi, bərpa və əməliyyat tarixçəsi əlavə olundu. Boş qovluqlar məlumat üçündür.
- Planlaşdırma standart olaraq sönülüdür. Gündəlik, həftəlik və fərdi plan, şarj şərti və fasilə var. Fon skanı fayl silmir.
- Sistem tövsiyələri altı lokal qayda ilə hesablanır. NİDA üçün müstəqil sxem, nümunə mexanizm və [Windows adapteri sənədi](nida/README.md) hazırlandı.
- Azərbaycan dilində doqquz bölmə, Qaranlıq, İşıqlı və AMOLED görünüşləri var.

## Keçid və məhdudiyyətlər

- Köhnə saatlıq avtomatik klik, proses dayandırma, təxmini RAM qənaəti və rekursiv silmə V5 yığımına daxil edilmir. Vidcet və Quick Settings panel açır. Başqa tətbiqin keşini istifadəçi sistem ayarlarında özü idarə edir.
- V4-ün paylaşma, ekran vaxtı, tətbiqlərin icazə siyahısı, qalereya süzgəcləri və paket silmə interfeyslərinin hamısı köçürülməyib. V4-ün yerli parametrlərinə və tarixçəsinə yazılmır. Köhnə göstəricilər V5-də ayrıca idxal edilmir.
- Paket adı eyni olsa da V4 imza açarı tapılmadığına görə yerində yeniləmə təmin edilmir. Köhnə proqramı silməyin. [Təhlükəsizlik hesabatı](docs/SECURITY-V5.md) və [V4 auditi](docs/AUDIT-V4.md) ilə tanış olun.
