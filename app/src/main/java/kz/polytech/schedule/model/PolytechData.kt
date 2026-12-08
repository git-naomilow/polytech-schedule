package kz.polytech.schedule.model

import java.time.DayOfWeek
import java.time.LocalTime

object PolytechData {
    const val GROUP_NAME = "П-24-67б"
    const val TELEGRAM_CHANNEL = "polytech_astana"

    val disciplines: List<DisciplineInfo> = listOf(
        DisciplineInfo(
            id = "pe_erkhanov",
            fullTitle = "Совершенствовать физические качества и психофизиологические способности",
            shortTitle = "Физкультура",
            teacherFull = "Ерханов К.А.",
            teacherSurname = "Ерханов",
            teacherAccusative = "Ерханова",
            teacherGenitive = "Ерханова",
            defaultRoom = "Спортзал",
            keywords = listOf("физкульт", "соверш.физ", "физическ", "психофизиол", "дене тәрб", "дене шынық", "спорт")
        ),
        DisciplineInfo(
            id = "web_services_popov",
            fullTitle = "Использовать стандартные сервисы и платформы по разработке web и мобильных приложений",
            shortTitle = "Стандартные сервисы web/моб",
            teacherFull = "Попов Д.В.",
            teacherSurname = "Попов",
            teacherAccusative = "Попова",
            teacherGenitive = "Попова",
            defaultRoom = "3213",
            keywords = listOf("исп.станд", "станд.усл", "станд.серв", "стандартные серв", "платформы по разраб", "веб-программ")
        ),
        DisciplineInfo(
            id = "web_design_lifecycle_abdrakhmanova",
            fullTitle = "Проектировать web и мобильные приложения согласно жизненного цикла разрабатываемого продукта",
            shortTitle = "Проектирование web и моб. приложений",
            teacherFull = "Абдрахманова Ж.Е.",
            teacherSurname = "Абдрахманова",
            teacherAccusative = "Абдрахманову",
            teacherGenitive = "Абдрахмановой",
            defaultRoom = "1415",
            keywords = listOf("проект веб", "проект.веб", "проект.моб", "проект моб", "проектир", "жизненного цикла", "веб ж/е моб")
        ),
        DisciplineInfo(
            id = "prog_structure_abdrakhmanova",
            fullTitle = "Определять структуру программы, процедуры, библиотеки языка для каждого модуля программного обеспечения",
            shortTitle = "Структура программы и библиотеки",
            teacherFull = "Абдрахманова Ж.Е.",
            teacherSurname = "Абдрахманова",
            teacherAccusative = "Абдрахманову",
            teacherGenitive = "Абдрахмановой",
            defaultRoom = "1415",
            keywords = listOf("опред.структ", "определять структ", "структуру прогр", "библиотеки языка")
        ),
        DisciplineInfo(
            id = "prog_methods_atantaeva",
            fullTitle = "Выбирать способы программирования для каждого модуля программного обеспечения",
            shortTitle = "Способы программирования модулей ПО",
            teacherFull = "Атантаева А.З.",
            teacherSurname = "Атантаева",
            teacherAccusative = "Атантаеву",
            teacherGenitive = "Атантаевой",
            defaultRoom = "1311",
            keywords = listOf("выбир.спос", "выбирать спос", "способы прогр", "спос.прог")
        ),
        DisciplineInfo(
            id = "ui_mockups_stasishina",
            fullTitle = "Создавать макеты web и мобильных приложений для проектирования их функциональности",
            shortTitle = "Создание макетов web и моб.",
            teacherFull = "Стасишина Т.Г.",
            teacherSurname = "Стасишина",
            teacherAccusative = "Стасишину",
            teacherGenitive = "Стасишиной",
            defaultRoom = "1406",
            keywords = listOf("созд.мак", "создав.мак", "создавать мак", "макеты веб", "макеты web", "мак.веб")
        ),
        DisciplineInfo(
            id = "os_setup_duisen",
            fullTitle = "Выполнять установку и настройку операционных систем и программного обеспечения на серверы и рабочие станции",
            shortTitle = "Установка и настройка ОС и серверов",
            teacherFull = "Дүйсен К.М.",
            teacherSurname = "Дүйсен",
            teacherAccusative = "Дүйсена",
            teacherGenitive = "Дүйсена",
            defaultRoom = "3219",
            keywords = listOf("выполн.устан", "выпон.устан", "установку и настр", "операционных сист", "выполн.уст", "установк")
        ),
        DisciplineInfo(
            id = "sys_security_muratov",
            fullTitle = "Обеспечивать системную безопасность (защиту от несанкционированного доступа, просмотра и изменения системных файлов и данных)",
            shortTitle = "Системная безопасность",
            teacherFull = "Муратов Я.В.",
            teacherSurname = "Муратов",
            teacherAccusative = "Муратова",
            teacherGenitive = "Муратова",
            defaultRoom = "1404",
            keywords = listOf("обесп.систем", "обеспечивать сист", "системную безоп", "системн.безоп", "несанкционир")
        ),
        DisciplineInfo(
            id = "business_law_abdraimova",
            fullTitle = "Владеть научными и законодательными основами организации и ведения предпринимательской деятельности в Республике Казахстан",
            shortTitle = "Основы предпринимательства в РК",
            teacherFull = "Абдраимова Г.Ф.",
            teacherSurname = "Абдраимова",
            teacherAccusative = "Абдраимову",
            teacherGenitive = "Абдраимовой",
            defaultRoom = "2213",
            keywords = listOf("влад.науч", "владеть нау", "науч.закон", "законодательн", "предприниматель", "кәсіпкерлік")
        )
    )

    val disciplineById: Map<String, DisciplineInfo> = disciplines.associateBy { it.id }

    // Основное расписание группы П-24-67б (Пн–Пт)
    val baseSchedule: List<BasePairEntry> = listOf(
        // Понедельник (Дүйсенбі)
        BasePairEntry(DayOfWeek.MONDAY, 1, "pe_erkhanov", "Спортзал"),
        BasePairEntry(DayOfWeek.MONDAY, 2, "web_services_popov", "3213"),
        BasePairEntry(DayOfWeek.MONDAY, 3, "web_design_lifecycle_abdrakhmanova", "1415"),
        BasePairEntry(DayOfWeek.MONDAY, 4, "web_design_lifecycle_abdrakhmanova", "1415"),

        // Вторник (Сейсенбі): 1 пары нет
        BasePairEntry(DayOfWeek.TUESDAY, 2, "prog_structure_abdrakhmanova", "1415"),
        BasePairEntry(DayOfWeek.TUESDAY, 3, "prog_methods_atantaeva", "1311"),
        BasePairEntry(DayOfWeek.TUESDAY, 4, "ui_mockups_stasishina", "1406"),
        BasePairEntry(DayOfWeek.TUESDAY, 5, "web_design_lifecycle_abdrakhmanova", "1415"),

        // Среда (Сәрсенбі): у Муратова на 3 паре кабинет уточняется в ТГК
        BasePairEntry(DayOfWeek.WEDNESDAY, 1, "os_setup_duisen", "3219"),
        BasePairEntry(DayOfWeek.WEDNESDAY, 2, "web_services_popov", "3213"),
        BasePairEntry(DayOfWeek.WEDNESDAY, 3, "sys_security_muratov", "уточняется в ТГК"),

        // Четверг (Бейсенбі): 1, 2, 3 пар нет
        BasePairEntry(DayOfWeek.THURSDAY, 4, "sys_security_muratov", "1404"),
        BasePairEntry(DayOfWeek.THURSDAY, 5, "os_setup_duisen", "3219"),
        BasePairEntry(DayOfWeek.THURSDAY, 6, "pe_erkhanov", "Спортзал"),

        // Пятница (Жұма)
        BasePairEntry(DayOfWeek.FRIDAY, 1, "web_services_popov", "3213"),
        BasePairEntry(DayOfWeek.FRIDAY, 2, "ui_mockups_stasishina", "1406"),
        BasePairEntry(DayOfWeek.FRIDAY, 3, "prog_structure_abdrakhmanova", "1415"),
        BasePairEntry(DayOfWeek.FRIDAY, 4, "business_law_abdraimova", "2213")
    )

    // Стандартное расписание звонков (90 минут) со скриншота
    val standard90Slots: List<PairTimeSlot> = listOf(
        PairTimeSlot(1, LocalTime.of(8, 30), LocalTime.of(10, 0)),
        PairTimeSlot(2, LocalTime.of(10, 10), LocalTime.of(11, 40)),
        PairTimeSlot(3, LocalTime.of(12, 10), LocalTime.of(13, 40)),
        PairTimeSlot(4, LocalTime.of(13, 50), LocalTime.of(15, 20)),
        PairTimeSlot(5, LocalTime.of(15, 40), LocalTime.of(17, 10)),
        PairTimeSlot(6, LocalTime.of(17, 20), LocalTime.of(18, 50))
    )

    // Перемены между парами по умолчанию (мин): 10, 30, 10, 20, 10
    private val defaultBreaksMinutes = listOf(10L, 30L, 10L, 20L, 10L)
    private val shortened60BreaksMinutes = listOf(10L, 20L, 10L, 15L, 10L)

    fun buildTimeSlots(settings: BellSettings): List<PairTimeSlot> {
        return when (settings.mode) {
            DurationMode.MIN_90 -> standard90Slots
            DurationMode.MIN_60 -> generateSlots(
                start = LocalTime.of(8, 30),
                durationMinutes = 60L,
                breaks = shortened60BreaksMinutes
            )
            DurationMode.CUSTOM -> {
                val generated = generateSlots(
                    start = LocalTime.of(
                        settings.customFirstStartHour.coerceIn(0, 23),
                        settings.customFirstStartMinute.coerceIn(0, 59)
                    ),
                    durationMinutes = settings.customDurationMinutes.coerceIn(20, 180).toLong(),
                    breaks = defaultBreaksMinutes
                )
                generated.map { slot -> settings.customSlotsOverride[slot.pairNumber] ?: slot }
            }
        }
    }

    private fun generateSlots(
        start: LocalTime,
        durationMinutes: Long,
        breaks: List<Long>
    ): List<PairTimeSlot> {
        val result = mutableListOf<PairTimeSlot>()
        var cursor = start
        for (pair in 1..6) {
            val end = cursor.plusMinutes(durationMinutes)
            result.add(PairTimeSlot(pair, cursor, end))
            if (pair <= breaks.size) {
                cursor = end.plusMinutes(breaks[pair - 1])
            }
        }
        return result
    }
}
