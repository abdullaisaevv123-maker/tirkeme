package com.example.data

object LocalizedContent {
    fun dayShortNames(lang: AppLanguage): List<String> = when (lang) {
        AppLanguage.KY -> listOf("Дүй", "Шей", "Шар", "Бей", "Жум", "Ишм", "Жек")
        AppLanguage.RU -> listOf("Пн", "Вт", "Ср", "Чт", "Пт", "Сб", "Вс")
        AppLanguage.UZ -> listOf("Dush", "Sesh", "Chor", "Pay", "Jum", "Shan", "Yak")
    }

    fun breathingLabel(phase: BreathingPhase, lang: AppLanguage): Pair<String, String> = when (lang) {
        AppLanguage.KY -> when (phase) {
            BreathingPhase.INHALE -> "Дем алыңыз" to "Мурдуңуз менен жай"
            BreathingPhase.HOLD -> "Кармап туруңуз" to "Тынч бошоңдоп"
            BreathingPhase.EXHALE -> "Чыгарыңыз" to "Оозуңуз менен акырын"
        }
        AppLanguage.RU -> when (phase) {
            BreathingPhase.INHALE -> "Вдох" to "Медленно через нос"
            BreathingPhase.HOLD -> "Задержка" to "Спокойно расслабьтесь"
            BreathingPhase.EXHALE -> "Выдох" to "Плавно через рот"
        }
        AppLanguage.UZ -> when (phase) {
            BreathingPhase.INHALE -> "Nafas oling" to "Burun orqali sekin"
            BreathingPhase.HOLD -> "Ushlab turing" to "Tinch bo'shashib"
            BreathingPhase.EXHALE -> "Chiqaring" to "Og'iz orqali ohista"
        }
    }

    fun exercises(lang: AppLanguage): List<ExerciseInfo> = when (lang) {
        AppLanguage.KY -> ProgramContent.EXERCISES
        AppLanguage.RU -> listOf(
            ExerciseInfo(
                id = ExerciseId.WARMUP,
                title = "Разогрев",
                shortTitle = "Разогрев",
                durationMinutes = 10,
                levelRange = "Расслаблено",
                summary = "Обязательная подготовка кровообращения перед каждым занятием.",
                steps = listOf(
                    "Используйте полотенце с тёплой (не горячей!) водой или тёплую ванну.",
                    "Всегда проверяйте температуру, чтобы не обжечь кожу.",
                    "Когда полотенце остывает, снова намочите и продолжайте всего 10 минут."
                ),
                tip = "Вода должна быть приятно тёплой, а не горячей — это главное правило безопасности."
            ),
            ExerciseInfo(
                id = ExerciseId.STRETCH,
                title = "Растяжка",
                shortTitle = "Растяжка",
                durationMinutes = 5,
                levelRange = "0–40%",
                summary = "Плавная направленная растяжка при низком уровне эрекции.",
                steps = listOf(
                    "Уровень должен быть в пределах 0–40%.",
                    "Мягко удерживайте и без боли тяните вперёд по 30 секунд.",
                    "Повторите по 2 раза прямо, влево, вправо и вниз.",
                    "Затем выполните 5–10 мягких сокращений Кегеля."
                ),
                tip = "При малейшей боли сразу отпускайте. Важнее ровная техника, а не сила."
            ),
            ExerciseInfo(
                id = ExerciseId.JELQ,
                title = "Джелк",
                shortTitle = "Джелк",
                durationMinutes = 10,
                levelRange = "50–75%",
                summary = "Медленное движение кольцом «ОК» с лубрикантом.",
                steps = listOf(
                    "Сначала выполните разогрев и нанесите лубрикант на водной основе.",
                    "Уровень должен оставаться в диапазоне 50–75% (выше 75% опасно).",
                    "Сложите большой и указательный палец в кольцо «ОК».",
                    "Плавно с лёгким нажимом ведите 2–3 секунды от основания к головке, чередуя руки."
                ),
                tip = "Автор ориентируется примерно на 250 движений за 10 минут, но качество важнее количества."
            ),
            ExerciseInfo(
                id = ExerciseId.KEGEL,
                title = "Кегель (по желанию)",
                shortTitle = "Кегель",
                durationMinutes = 3,
                levelRange = "Мышцы",
                summary = "Простое упражнение для укрепления мышц тазового дна.",
                steps = listOf(
                    "Мягко сократите мышцу, как при удержании потока мочи.",
                    "Плавно сокращайте и расслабляйте в течение 3 минут.",
                    "Не напрягайте живот, ягодицы или бёдра."
                ),
                tip = "Дышите спокойно, не задерживая дыхание — так эффект выше.",
                isOptional = true
            )
        )
        AppLanguage.UZ -> listOf(
            ExerciseInfo(
                id = ExerciseId.WARMUP,
                title = "Isitish",
                shortTitle = "Isitish",
                durationMinutes = 10,
                levelRange = "Yumshoq holat",
                summary = "Har bir mashqdan oldin qon aylanishini tayyorlash uchun majburiy.",
                steps = listOf(
                    "Iliq (issiq emas!) suvga botirilgan sochiq yoki iliq vannadan foydalaning.",
                    "Teri kuymasligi uchun haroratni doimo tekshirib turing.",
                    "Sochiq soviganda qayta iliq suvga botirib, jami 10 daqiqa davom eting."
                ),
                tip = "Issiq emas, yoqimli iliq bo'lishi kerak — bu xavfsizlikning birinchi sharti."
            ),
            ExerciseInfo(
                id = ExerciseId.STRETCH,
                title = "Cho'zish",
                shortTitle = "Cho'zish",
                durationMinutes = 5,
                levelRange = "0–40%",
                summary = "Ereksiya darajasi past holatda sekin yo'naltirilgan cho'zish.",
                steps = listOf(
                    "Daraja 0–40% oralig'ida bo'lishi kerak.",
                    "Yengil ushlab, og'riqsiz oldinga cho'zing va 30 soniya ushlab turing.",
                    "To'g'riga, chapga, o'ngga va pastga 2 martadan takrorlang.",
                    "So'ngra 5–10 marta Kegel qisqarishini bajaring."
                ),
                tip = "Og'riq sezilsa darhol qo'yib yuboring. Kuchdan ko'ra to'g'ri texnika muhim."
            ),
            ExerciseInfo(
                id = ExerciseId.JELQ,
                title = "Jelking",
                shortTitle = "Jelking",
                durationMinutes = 10,
                levelRange = "50–75%",
                summary = "Lubrikant bilan «OK» halqachasi orqali sekin harakat.",
                steps = listOf(
                    "Avval isitish qiling va suv asosidagi lubrikantdan foydalaning.",
                    "Daraja 50–75% oralig'ida bo'lsin (75% dan yuqorisi xavfli).",
                    "Bosh barmoq va ko'rsatkich barmoq bilan «OK» halqachasini tuzing.",
                    "Tubidan boshiga qarab yengil bosim bilan 2–3 soniyada siljitib, qo'llarni almashtiring."
                ),
                tip = "Muallif 10 daqiqada taxminan 250 harakatni aytadi, ammo sifat sondan muhimroq."
            ),
            ExerciseInfo(
                id = ExerciseId.KEGEL,
                title = "Kegel (ixtiyoriy)",
                shortTitle = "Kegel",
                durationMinutes = 3,
                levelRange = "Mushak",
                summary = "Chanoq tubi mushaklarini mustahkamlovchi oddiy mashq.",
                steps = listOf(
                    "Siydikni ushlab to'xtatgandek mushakni yengil qisqartiring.",
                    "Qisqartirib, bo'shatib 3 daqiqa muntazam takrorlang.",
                    "Qorin, dumba yoki son mushaklarini ortiqcha qismang."
                ),
                tip = "Nafasni to'xtatmasdan, tinch ritmda bajarish yaxshiroq natija beradi.",
                isOptional = true
            )
        )
    }

    fun guideItems(lang: AppLanguage): List<GuideItem> = when (lang) {
        AppLanguage.KY -> ProgramContent.GUIDE_ITEMS
        AppLanguage.RU -> listOf(
            GuideItem(
                id = GuideTopicId.IDEA,
                title = "Главная идея",
                subtitle = "Терпение и правильная техника",
                badge = "Раздел 1",
                warningText = "Это личный опыт и мнение автора книги. Эффективность подобных упражнений научно не доказана и индивидуальна. Материал только для взрослых (18+) и не заменяет консультацию врача.",
                bullets = listOf(
                    "Принцип: плавная постепенная нагрузка без спешки.",
                    "Главное — терпение. Автор отмечает первые изменения через 4 недели, полный цикл — от 6 месяцев.",
                    "Замеры: делайте раз в неделю или раз в 2 недели в одинаковых условиях, не каждый день.",
                    "Базовая программа: разогрев (10 мин), растяжка (5 мин), джелк (10 мин) + Кегель (3 мин).",
                    "Отдых — часть программы: достаточно 3 тренировок в неделю.",
                    "Слушайте тело: при боли или дискомфорте остановитесь и отдохните."
                )
            ),
            GuideItem(
                id = GuideTopicId.LEVEL,
                title = "Уровень эрекции",
                subtitle = "0% — 100% безопасные зоны",
                badge = "Шкала",
                bullets = listOf(
                    "0–40%: безопасный диапазон для растяжки.",
                    "50–75%: оптимальная зона для джелка.",
                    "Выше 75%: джелк опасен — возрастает риск травмы. Сделайте паузу.",
                    "Во время разогрева достаточно расслабленного состояния и притока крови."
                )
            ),
            GuideItem(
                id = GuideTopicId.SAFETY,
                title = "Правила безопасности",
                subtitle = "Когда нужно остановиться",
                badge = "Важно",
                warningText = "При боли, кровотечении, синяках, отёке, изменении цвета, потере чувствительности или болезненном уплотнении — немедленно прекратите и обратитесь к врачу.",
                bullets = listOf(
                    "Частая ошибка: слишком сильное сжатие ради быстрого результата. Это ведёт к травме.",
                    "Курение и избыток алкоголя ухудшают кровообращение.",
                    "Лубрикант: при сухости или раздражении сразу смените средство.",
                    "При появлении мелких красных точек сделайте перерыв; если не проходят — к врачу.",
                    "Не увеличивайте резко нагрузку — проверьте технику и сохраняйте терпение."
                )
            )
        )
        AppLanguage.UZ -> listOf(
            GuideItem(
                id = GuideTopicId.IDEA,
                title = "Asosiy g'oya",
                subtitle = "Sabr va to'g'ri texnika",
                badge = "1-bo'lim",
                warningText = "Bu kitob muallifining fikri va shaxsiy tajribasi. Bunday mashqlar samaradorligi ilmiy jihatdan isbotlanmagan va har kimga har xil ta'sir qiladi. Faqat 18+ o'quvchilar uchun va shifokor maslahatini almashtirmaydi.",
                bullets = listOf(
                    "Tamoyil: shoshilmasdan, asta-sekin yuklama berish.",
                    "Eng muhimi — sabr. Muallif 4 haftada o'zgarish sezgan, to'liq kurs kamida 6 oy davom etadi.",
                    "O'lchash: haftada yoki 2 haftada 1 marta bir xil sharoitda yozing, har kuni o'lchamang.",
                    "Asosiy dastur: isitish (10 daq), cho'zish (5 daq), jelking (10 daq) + Kegel (3 daq).",
                    "Dam olish ham dasturning bir qismi — haftasiga 3 kun yetarli.",
                    "Tanangizga quloq soling: og'riq yoki noqulaylik bo'lsa to'xtab dam oling."
                )
            ),
            GuideItem(
                id = GuideTopicId.LEVEL,
                title = "Ereksiya darajasi",
                subtitle = "0% — 100% xavfsiz chegaralar",
                badge = "Shkala",
                bullets = listOf(
                    "0–40%: cho'zish mashqi uchun xavfsiz holat.",
                    "50–75%: jelking uchun optimal oraliq.",
                    "75% dan yuqori: jelking xavfli — jarohat ehtimoli oshadi. To'xtab dam oling.",
                    "Isitish paytida yumshoq holat va qon aylanishining yaxshilanishi yetarli."
                )
            ),
            GuideItem(
                id = GuideTopicId.SAFETY,
                title = "Xavfsizlik qoidalari",
                subtitle = "To'xtash belgilari",
                badge = "Ogohlantirish",
                warningText = "Og'riq, qon ketish, ko'karish, shish, rang o'zgarishi, sezgirlik pasayishi yoki qattiq tugun/issiqlik sezilsa — darhol to'xtatib shifokorga murojaat qiling.",
                bullets = listOf(
                    "Eng ko'p xato: tez natija uchun qattiq qisish. Bu jarohatga olib keladi.",
                    "Chekish va ortiqcha spirtli ichimliklar qon aylanishiga salbiy ta'sir qiladi.",
                    "Lubrikant: teri quruqlashsa yoki qizarsa darhol boshqasiga almashtiring.",
                    "Mayda qizil dog'lar chiqsa dam oling; o'tib ketmasa shifokorga ko'rining.",
                    "Natija bo'lmasa kuch yoki vaqtni keskin oshirmang — texnikani tekshirib sabr qiling."
                )
            )
        )
    }

    fun weeks(lang: AppLanguage): List<WeekSchedule> = when (lang) {
        AppLanguage.KY -> ProgramContent.WEEKS
        AppLanguage.RU -> listOf(
            WeekSchedule(1, "Неделя 1", "10–15 мин", "Разогрев 10 мин + Растяжка 5 мин + Джелк 10–15 мин. Внимательно следите за самочувствием."),
            WeekSchedule(2, "Неделя 2", "12–15 мин", "Постепенно поддерживайте длительность при хорошем самочувствии. Не пропускайте дни отдыха."),
            WeekSchedule(3, "Неделя 3", "15 мин", "Ровный режим: Понедельник, Среда, Пятница. Без боли и дискомфорта."),
            WeekSchedule(4, "Неделя 4", "15–20 мин", "При хорошем качестве эрекции можно осторожно довести джелк до 20 минут."),
            WeekSchedule(5, "Неделя 5", "до 20 мин", "Завершите стартовый цикл. Затем сделайте замер и оцените, стоит ли переходить на 4 дня в неделю.")
        )
        AppLanguage.UZ -> listOf(
            WeekSchedule(1, "1-hafta", "10–15 daq", "Isitish 10 daq + Cho'zish 5 daq + Jelking 10–15 daq. Tanangiz reaksiyasiga diqqat qiling."),
            WeekSchedule(2, "2-hafta", "12–15 daq", "O'zingizni yaxshi his qilsangizgina vaqtni saqlang. Dam olish kunlarini o'tkazib yubormang."),
            WeekSchedule(3, "3-hafta", "15 daq", "Barqaror rejim: Dushanba, Chorshanba, Juma. Og'riq yoki noqulaylik bo'lmasligi shart."),
            WeekSchedule(4, "4-hafta", "15–20 daq", "Ereksiya sifati yaxshi bo'lsa, jelkingni ehtiyotkorlik bilan 20 daqiqagacha oshirish mumkin."),
            WeekSchedule(5, "5-hafta", "20 daq gacha", "Boshlang'ich siklni yakunlang. Keyin o'lchab, haftasiga 4 kunga o'tishni baholang.")
        )
    }
}
