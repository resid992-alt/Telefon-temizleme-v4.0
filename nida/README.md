# NİDA System Guardian · Windows adapteri üçün müqavilə

Bu qovluq müstəqil spesifikasiyadır. Heç bir xidmət, sürücü və planlı tapşırıq quraşdırmır. Android mənbəyi tələb etmir. `guardian.schema.json` JSON Schema 2020-12, `policy.json` hədlər və siyasət, `evaluate.mjs` isə yalnız tövsiyə qaytaran nümunədir. Heç bir məlumat ixracı avtomatik başlamır.

Adapter eyni cihazın tarix üzrə sıralanmış ölçmələrini yoxlayıb `evaluate(samples)` çağırır. Nəticəni son nümunənin `recommendations` sahəsinə yaza bilər. Saat UTC epoch ms, tutum bayt, faiz 0–100, temperatur °C-dir. Məlum olmayan rəqəm null olur və `missing` massivinə JSON Pointer və səbəb yazılır. Sıfır yalnız ölçüləndə yazılır. RAM istifadəsi total − available, disk istifadəsi total − free. Mənfi və ya ümumi tutumu aşan fərqi rədd edin. Zaman geriyə gedəndə yeni ardıcıllıq başlayın.

| Resurs | Oxuma və sərhəd |
| --- | --- |
| RAM | [GlobalMemoryStatusEx](https://learn.microsoft.com/en-us/windows/win32/api/sysinfoapi/nf-sysinfoapi-globalmemorystatusex) ilə ullTotalPhys və ullAvailPhys. Keşi məcburi təmizləməyin. |
| CPU | [GetSystemTimes](https://learn.microsoft.com/en-us/windows/win32/api/processthreadsapi/nf-processthreadsapi-getsystemtimes) üçün 1 saniyə ara ilə iki ölçmə. K = Δkernel + Δuser, faiz = 100 × (K − Δidle) / K. K ≤ 0 olduqda null. Çox prosessor qrupu varsa qrup sərhədini sənədləşdirin. Temperatur sensoru yoxdursa null. |
| VRAM | [DXGI QueryVideoMemoryInfo](https://learn.microsoft.com/en-us/windows/win32/api/dxgi1_4/nf-dxgi1_4-idxgiadapter3-queryvideomemoryinfo) LOCAL seqmentindən Budget və CurrentUsage yalnız həmin proses üçün scope=process ilə yazılır. Cihazın bütün VRAM göstəricisi ayrıca etibarlı mənbə tələb edir. |
| SSD və HDD | [Get-PhysicalDisk](https://learn.microsoft.com/en-us/powershell/module/storage/get-physicaldisk) MediaType, [Get-Volume](https://learn.microsoft.com/en-us/powershell/module/storage/get-volume) Size və SizeRemaining. Bölmə əlaqəsini təsdiqləmədən bir neçə diski toplamayın. [Get-StorageReliabilityCounter](https://learn.microsoft.com/en-us/powershell/module/storage/get-storagereliabilitycounter) yalnız dəstəklənən temperaturu verir. |
| USB | [Get-Disk](https://learn.microsoft.com/en-us/powershell/module/storage/get-disk) BusType USB ilə ayırın. Qoşulma interfeysini SSD/HDD növündən ayrı saxlayın. Çıxarılan diski dolu saymayın, avtomatik fayl oxumayın. |

## Təhlükəsizlik və tarixçə

Adapter yalnız oxuyur. Sistem, təhlükəsizlik, ehtiyat, şəxsi açarlar və orijinallar qorunur. İstisna qovluqlarını yol sərhədi ilə normallaşdırın, reparse point keçməyin. Skan sayğaclarını istisnalardan sonra hesablayın. Daimi identifikator üçün lokal duzla psevdonim seçin. Fayl adı, seriya nömrəsi və şəxsi ünvanı ötürməyin. Şəxsi və birdəfəlik əməliyyatlar ayrıca iki təsdiq tələb edir. Siyasət tətbiqedici əməliyyat icra etmir.

`events` hər əməliyyatın vaxtını, növünü, lokal resurs kodunu, kateqoriyasını, ölçüsünü, təsdiq vəziyyətini və bərpa imkanını saxlayır. Yalnız faktiki təsdiqlənmiş nəticəni hesaba qatın. Səbəb, fayda və risk `recommendations` daxilindədir. Skan zamanı oxunmayan mənbələr olduqda partial seçin. Hədlər qaydadır, təlim keçmiş model yoxdur. İnteqrasiya ayrıca gələcək işdir.
