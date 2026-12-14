package az.temiz

internal data class Advice(val code:String,val why:String,val benefit:String,val risk:String)

internal object Rules {
    fun evaluate(free:Long?,disk:Long?,temp:Double?,lowSamples:List<Boolean>,oldLarge:Long,
                 copies:Long,growth:Long?):List<Advice> = buildList {
        if(free!=null && disk!=null && disk>0 && free<=disk/10)
            add(Advice("disk","Daxili yaddaşın ən çox 10%-i boşdur.","Böyük faylları nəzərdən keçirin. Yeniləmələr üçün yer qala bilər.","Orta"))
        if(temp!=null && temp>=42.0)
            add(Advice("heat","Batareya temperaturu 42 °C həddinə çatıb.","Ağır skanı dayandırmaq əlavə yükü azalda bilər.","Aşağı"))
        if(lowSamples.size>=3 && lowSamples.takeLast(3).all { it })
            add(Advice("ram","Son üç ölçmədə əlçatan RAM 10%-dən az olub.","Ağır tapşırıqları növbə ilə icra etmək yaddaş təzyiqini azalda bilər.","Aşağı"))
        if(oldLarge>0)
            add(Advice("old","$oldLarge böyük fayl 90 gündür dəyişməyib. Son açılma vaxtı məlum deyil.",
                "Saxlanacaq faylları arxivləyin. Köhnə tarix istifadəsizliyi sübut etmir.","Yüksək"))
        if(copies>0)
            add(Advice("copies","SHA-256 ilə eyni məzmun aşkarlandı.",
                "Orijinalı qoruyun. Nüsxələri yoxlamaq yaddaşa qənaət imkanı verir.","Orta"))
        if(growth!=null && growth>=1073741824L)
            add(Advice("growth","Son iki tam skan arasında 24 saat ərzində boş yer ən azı 1 GiB azalıb.",
                "Son endirmələri və media qovluqlarını nəzərdən keçirin.","Aşağı"))
    }
}
