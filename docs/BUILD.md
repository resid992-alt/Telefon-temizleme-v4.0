# Yığım və imzalama

İnkişaf budağı `dev/v5-smart-system-guardian`. Android Studio layihəsini kök qovluqdan açın. Aktiv Kotlin və veb mənbə `app/src/guardian`, manifest və resurslar `app/src/main` altındadır. Köhnə V4 Java/Kotlin və assets qovluqları Gradle sourceSets siyahısından kənardadır.

GitHub Actions standart Linux icraçısı JDK 17, Gradle 8.7, SDK 34 ilə işləyir. `gradle testDebugUnitTest assembleDebug assembleDebugAndroidTest assembleRelease` yığımı unsigned release və sınaq APK-ları hazırlayır. `ci/emulator.sh` yalnız ayrılmış CI emulyatoruna aiddir. Şəxsi telefonda işə salmayın. Yığım paketinin `unsigned.sha256` dəyərini imzalamadan əvvəl yoxlayın. CI debug açarları buraxılış açarı deyil.

Lokal Windows imzalama proqramı `ci/sign-local.ps1` PowerShell 7 və JDK 17 və ya daha yenisini tələb edir. [Google Maven apksig 8.5.2](https://dl.google.com/dl/android/maven2/com/android/tools/build/apksig/8.5.2/apksig-8.5.2.jar) faylını `.local/apksig.jar` yolunda gözləyir və kitabxananın SHA-256 dəyərini yoxlayır. İlk dəfə işlədikdə yeni RSA açarı yaradır. Sonrakı yığımlarda eyni istifadəçi profilindəki PKCS12 faylını və DPAPI ilə qorunan təsadüfi parolu oxuyur. Mövcud APK-nın üzərinə yazmır.

Açar qovluğu `%LOCALAPPDATA%\Temiz-Telefon-PRO\signing-v5` daxilindədir. Bu materialı repozitoriyaya, CI artefaktlarına və ya hesabatlara əlavə etməyin. DPAPI parolu bu Windows profilinə bağlıdır. Yalnız qovluğu başqa kompüterə köçürmək etibarlı miqrasiya üsulu deyil. Profil itirilmədən öncə açarın və parolun etibarlı, şifrəli, ayrıca bərpa oluna bilən ehtiyatını saxlayın. Gələcək yeniləmədə sertifikat SHA-256 dəyərini əvvəlki imzalanmış V5 ilə müqayisə edin.
