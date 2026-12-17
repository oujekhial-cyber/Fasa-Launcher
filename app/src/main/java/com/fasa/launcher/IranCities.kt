package com.fasa.launcher

data class Province(val fa: String, val en: String, val cities: List<City>)

/** Provincial capitals and major cities. Any other place can be found with the online search in the picker. */
object IranCities {
    val provinces: List<Province> by lazy { parse(RAW) }

    private fun parse(raw: String): List<Province> {
        val out = ArrayList<Province>()
        var fa = ""; var en = ""; var list = ArrayList<City>()
        fun flush() { if (fa.isNotEmpty()) out.add(Province(fa, en, list)); list = ArrayList() }
        raw.lineSequence().map { it.trim() }.filter { it.isNotEmpty() }.forEach { l ->
            if (l.startsWith("#")) {
                flush()
                val p = l.substring(1).split("|"); fa = p[0]; en = p[1]
            } else {
                val p = l.split("|")
                list.add(City(p[0], p[1], p[2].toDouble(), p[3].toDouble(), fa))
            }
        }
        flush()
        return out
    }

    private const val RAW = """
#آذربایجان شرقی|East Azerbaijan
تبریز|Tabriz|38.08|46.29
مراغه|Maragheh|37.39|46.24
مرند|Marand|38.43|45.77
میانه|Mianeh|37.42|47.72
اهر|Ahar|38.48|47.07
سراب|Sarab|37.94|47.54
بناب|Bonab|37.34|46.06
شبستر|Shabestar|38.18|45.70
#آذربایجان غربی|West Azerbaijan
ارومیه|Urmia|37.55|45.08
خوی|Khoy|38.55|44.95
مهاباد|Mahabad|36.76|45.72
میاندوآب|Miandoab|36.97|46.10
بوکان|Bukan|36.52|46.21
سلماس|Salmas|38.20|44.77
پیرانشهر|Piranshahr|36.70|45.14
نقده|Naqadeh|36.96|45.39
#اردبیل|Ardabil
اردبیل|Ardabil|38.25|48.30
پارس‌آباد|Parsabad|39.65|47.91
مشگین‌شهر|Meshgin Shahr|38.40|47.68
خلخال|Khalkhal|37.62|48.52
#اصفهان|Isfahan
اصفهان|Isfahan|32.65|51.67
کاشان|Kashan|33.98|51.44
نجف‌آباد|Najafabad|32.63|51.37
خمینی‌شهر|Khomeyni Shahr|32.68|51.52
شاهین‌شهر|Shahin Shahr|32.86|51.55
شهرضا|Shahreza|32.03|51.87
گلپایگان|Golpayegan|33.45|50.29
نطنز|Natanz|33.51|51.92
فریدون‌شهر|Fereydunshahr|32.94|50.12
اردستان|Ardestan|33.38|52.37
نایین|Nain|32.86|53.09
#البرز|Alborz
کرج|Karaj|35.84|50.94
فردیس|Fardis|35.73|50.99
نظرآباد|Nazarabad|35.95|50.60
هشتگرد|Hashtgerd|35.96|50.68
محمدشهر|Mohammadshahr|35.77|50.90
#ایلام|Ilam
ایلام|Ilam|33.64|46.42
دهلران|Dehloran|32.69|47.27
مهران|Mehran|33.12|46.16
آبدانان|Abdanan|32.99|47.42
#بوشهر|Bushehr
بوشهر|Bushehr|28.92|50.84
برازجان|Borazjan|29.27|51.22
گناوه|Ganaveh|29.58|50.52
کنگان|Kangan|27.84|52.06
دیلم|Deylam|30.06|50.16
عسلویه|Asaluyeh|27.47|52.61
#تهران|Tehran
تهران|Tehran|35.69|51.39
اسلام‌شهر|Eslamshahr|35.55|51.23
شهریار|Shahriar|35.66|51.06
ورامین|Varamin|35.33|51.65
پاکدشت|Pakdasht|35.47|51.68
ری|Rey|35.59|51.44
دماوند|Damavand|35.72|52.07
قدس|Qods|35.71|51.11
ملارد|Malard|35.67|50.98
بهارستان|Baharestan|35.57|51.16
پردیس|Pardis|35.74|51.77
فیروزکوه|Firuzkuh|35.76|52.78
#چهارمحال و بختیاری|Chaharmahal and Bakhtiari
شهرکرد|Shahrekord|32.33|50.86
بروجن|Borujen|31.97|51.29
فارسان|Farsan|32.26|50.57
لردگان|Lordegan|31.51|50.83
فرخ‌شهر|Farrokhshahr|32.28|50.99
#خراسان جنوبی|South Khorasan
بیرجند|Birjand|32.87|59.22
قائن|Qaen|33.73|59.18
فردوس|Ferdows|34.02|58.17
طبس|Tabas|33.60|56.92
نهبندان|Nehbandan|31.54|60.03
#خراسان رضوی|Razavi Khorasan
مشهد|Mashhad|36.30|59.61
نیشابور|Neyshabur|36.21|58.80
سبزوار|Sabzevar|36.21|57.68
تربت حیدریه|Torbat-e Heydarieh|35.27|59.22
قوچان|Quchan|37.11|58.51
کاشمر|Kashmar|35.24|58.47
گناباد|Gonabad|34.35|58.69
تربت جام|Torbat-e Jam|35.24|60.62
چناران|Chenaran|36.65|59.12
سرخس|Sarakhs|36.54|61.16
#خراسان شمالی|North Khorasan
بجنورد|Bojnord|37.47|57.33
شیروان|Shirvan|37.41|57.93
اسفراین|Esfarayen|37.08|57.51
#خوزستان|Khuzestan
اهواز|Ahvaz|31.32|48.67
آبادان|Abadan|30.34|48.30
خرمشهر|Khorramshahr|30.43|48.17
دزفول|Dezful|32.38|48.40
اندیمشک|Andimeshk|32.46|48.35
بهبهان|Behbahan|30.60|50.24
ماهشهر|Mahshahr|30.56|49.20
مسجد سلیمان|Masjed Soleyman|31.94|49.30
شوشتر|Shushtar|32.05|48.85
ایذه|Izeh|31.83|49.87
رامهرمز|Ramhormoz|31.28|49.60
شوش|Shush|32.19|48.24
بندر امام خمینی|Bandar Imam Khomeini|30.43|49.08
#زنجان|Zanjan
زنجان|Zanjan|36.67|48.48
ابهر|Abhar|36.15|49.22
خرمدره|Khorramdarreh|36.20|49.19
#سمنان|Semnan
سمنان|Semnan|35.57|53.39
شاهرود|Shahroud|36.42|54.98
دامغان|Damghan|36.17|54.34
گرمسار|Garmsar|35.22|52.34
مهدی‌شهر|Mahdishahr|35.70|53.35
#سیستان و بلوچستان|Sistan and Baluchestan
زاهدان|Zahedan|29.50|60.86
زابل|Zabol|31.03|61.50
چابهار|Chabahar|25.29|60.64
ایرانشهر|Iranshahr|27.20|60.68
خاش|Khash|28.22|61.22
سراوان|Saravan|27.37|62.33
کنارک|Konarak|25.36|60.40
#فارس|Fars
شیراز|Shiraz|29.59|52.58
مرودشت|Marvdasht|29.87|52.80
جهرم|Jahrom|28.50|53.56
فسا|Fasa|28.94|53.65
لار|Lar|27.68|54.34
کازرون|Kazerun|29.62|51.65
آباده|Abadeh|31.17|52.65
داراب|Darab|28.75|54.54
فیروزآباد|Firuzabad|28.84|52.57
سپیدان|Sepidan|30.26|52.83
اقلید|Eqlid|30.90|52.69
نی‌ریز|Neyriz|29.20|54.33
استهبان|Estahban|29.13|54.04
لامرد|Lamerd|27.34|53.18
#قزوین|Qazvin
قزوین|Qazvin|36.27|50.00
تاکستان|Takestan|36.07|49.70
آبیک|Abyek|36.04|50.53
بوئین‌زهرا|Buin Zahra|35.77|50.06
#قم|Qom
قم|Qom|34.64|50.88
#کردستان|Kurdistan
سنندج|Sanandaj|35.31|46.99
سقز|Saqqez|36.25|46.27
مریوان|Marivan|35.52|46.18
بانه|Baneh|35.99|45.89
قروه|Qorveh|35.17|47.80
دیواندره|Divandarreh|35.91|47.02
بیجار|Bijar|35.87|47.61
#کرمان|Kerman
کرمان|Kerman|30.28|57.08
رفسنجان|Rafsanjan|30.41|55.99
سیرجان|Sirjan|29.45|55.68
جیرفت|Jiroft|28.67|57.74
بم|Bam|29.11|58.36
زرند|Zarand|30.81|56.57
بافت|Baft|29.23|56.60
شهربابک|Shahr-e Babak|30.12|55.12
کهنوج|Kahnuj|27.95|57.70
#کرمانشاه|Kermanshah
کرمانشاه|Kermanshah|34.31|47.07
اسلام‌آباد غرب|Eslamabad-e Gharb|34.11|46.53
کنگاور|Kangavar|34.50|47.97
سنقر|Sonqor|34.78|47.60
سرپل ذهاب|Sarpol-e Zahab|34.46|45.86
قصر شیرین|Qasr-e Shirin|34.51|45.58
هرسین|Harsin|34.27|47.59
جوانرود|Javanrud|34.81|46.49
پاوه|Paveh|35.04|46.36
#کهگیلویه و بویراحمد|Kohgiluyeh and Boyer-Ahmad
یاسوج|Yasuj|30.67|51.59
گچساران|Gachsaran|30.36|50.80
دهدشت|Dehdasht|30.79|50.57
#گلستان|Golestan
گرگان|Gorgan|36.84|54.43
گنبد کاووس|Gonbad-e Kavus|37.25|55.17
علی‌آباد کتول|Aliabad-e Katul|36.91|54.87
بندر ترکمن|Bandar Torkaman|36.90|54.07
کردکوی|Kordkuy|36.79|54.11
آزادشهر|Azadshahr|37.09|55.17
#گیلان|Gilan
رشت|Rasht|37.28|49.58
بندر انزلی|Bandar Anzali|37.47|49.46
لاهیجان|Lahijan|37.21|50.00
لنگرود|Langarud|37.20|50.15
آستارا|Astara|38.43|48.87
فومن|Fuman|37.22|49.31
رودسر|Rudsar|37.14|50.29
تالش|Talesh|37.80|48.91
آستانه اشرفیه|Astaneh-ye Ashrafiyeh|37.26|49.95
رضوانشهر|Rezvanshahr|37.55|49.14
صومعه‌سرا|Sowme'eh Sara|37.31|49.32
#لرستان|Lorestan
خرم‌آباد|Khorramabad|33.49|48.35
بروجرد|Borujerd|33.90|48.76
دورود|Dorud|33.50|49.06
الیگودرز|Aligudarz|33.40|49.70
کوهدشت|Kuhdasht|33.53|47.61
ازنا|Azna|33.46|49.46
نورآباد|Nurabad|34.07|47.97
پلدختر|Pol-e Dokhtar|33.16|47.72
#مازندران|Mazandaran
ساری|Sari|36.56|53.06
بابل|Babol|36.55|52.68
آمل|Amol|36.47|52.35
قائم‌شهر|Qaemshahr|36.46|52.86
بهشهر|Behshahr|36.69|53.55
چالوس|Chalus|36.66|51.42
نوشهر|Nowshahr|36.65|51.50
تنکابن|Tonekabon|36.82|50.87
رامسر|Ramsar|36.90|50.66
بابلسر|Babolsar|36.70|52.65
نکا|Neka|36.65|53.30
محمودآباد|Mahmudabad|36.63|52.26
فریدونکنار|Fereydunkenar|36.68|52.52
جویبار|Juybar|36.64|52.91
#مرکزی|Markazi
اراک|Arak|34.09|49.69
ساوه|Saveh|35.02|50.36
خمین|Khomein|33.64|50.08
محلات|Mahallat|33.91|50.46
دلیجان|Delijan|33.99|50.68
شازند|Shazand|33.93|49.41
#هرمزگان|Hormozgan
بندرعباس|Bandar Abbas|27.18|56.27
قشم|Qeshm|26.96|56.27
کیش|Kish|26.54|53.98
میناب|Minab|27.15|57.08
بندر لنگه|Bandar Lengeh|26.56|54.88
بندر خمیر|Bandar Khamir|26.95|55.58
جاسک|Jask|25.64|57.77
حاجی‌آباد|Hajiabad|28.31|55.90
بستک|Bastak|27.20|54.37
#همدان|Hamadan
همدان|Hamadan|34.80|48.51
ملایر|Malayer|34.30|48.82
نهاوند|Nahavand|34.19|48.37
تویسرکان|Tuyserkan|34.55|48.45
اسدآباد|Asadabad|34.78|48.12
بهار|Bahar|34.91|48.44
رزن|Razan|35.38|49.03
#یزد|Yazd
یزد|Yazd|31.89|54.36
میبد|Meybod|32.25|54.02
اردکان|Ardakan|32.31|54.02
بافق|Bafq|31.61|55.40
مهریز|Mehriz|31.59|54.43
تفت|Taft|31.74|54.21
ابرکوه|Abarkuh|31.13|53.28
"""
}
