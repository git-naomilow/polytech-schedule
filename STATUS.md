# PolySchedule — Текущее состояние проекта

> Последнее обновление документа: 2026-12-10

## 1. Текущий этап и версия

- **Статус:** Выпущено обновление **v1.1.0** (`versionCode = 4`) — полный Material 3 Expressive UX/UI-редизайн интерфейса с выбором акцентного цвета (Material You `Авто` + 4 фиксированных палитры), улучшенной читаемостью карточек пар, обновлённым `SettingsSheet`, модалкой `TeacherSummaryDialog` и тёмным просмотрщиком `SheetImageDialog`. Бизнес-логика и OCR не изменялись (`PARSER_VERSION = 3`).
- **Версия в Gradle:** `versionName = "1.1.0"`, `versionCode = 4` (`app/build.gradle.kts`), `AppStorage.PARSER_VERSION = 3`.
- **Последний релиз / тег:** `v1.1.0` (`origin/main`, 2026-12-10) — *Release v1.1.0: Material 3 Expressive UX/UI redesign and accent theme picker*.
- **Последний собранный APK:** `PolySchedule-П-24-67б-v1.1.0.apk` и `PolySchedule-П-24-67б.apk` (`v1.1.0`, 2026-12-10, release-сборка подписана debug-ключом — ставится поверх прошлых версий без удаления).
- **Тесты:** `.\gradlew.bat testDebugUnitTest --rerun-tasks` — **зелёные** (`LiveTelegramOcrTest`: 3/3 тестов пройдены, 0 ошибок, 0 пропусков); `.\gradlew.bat assembleRelease` (включая `lintVitalRelease`) — **зелёная**.

## 2. Что уже реализовано

- **Экран расписания (`MainScreen.kt` + `Theme.kt` + `ScheduleViewModel.kt`):**
  - **Material 3 Expressive + Material You (`Theme.kt`):** полная тональная поверхность `surfaceContainerLowest..Highest`, настроенные `Typography` (табличные цифры `tnum`) и `Shapes`, сохраняемый выбор акцента (`Авто`, `Синий`, `Шалфей`, `Терракота`, `Лаванда`).
  - **Карточка текущего статуса (`NowCard`):** идёт пара + толстый прогресс-бар со стоп-точкой, перемена/окно, до начала пар, пары закончились, выходной; плавные переходы `AnimatedContent`.
  - **Выбор дня и список пар (`WeekDaySelector`, `PairRow`):** симметричная 5-колоночная полоса `Пн–Пт` с точками «сегодня»/«есть замены», заголовок со счётчиком оставшихся пар (`ещё N пары/пар`), сгруппированные карточки с крупным номером (или галочкой у завершённых), временем начала, фиксированным правым тегом кабинета/`онлайн`, раскрытием полного названия по тапу и гармоничным слотом «Окно».
  - **Замены и диалоги:** `ChangesInfoRow` (`N изменения`, кнопки «Сводка изменений» и «Оригинал»), тёмный просмотрщик листа замен с pinch-to-zoom и double-tap (`SheetImageDialog`), скроллящаяся модалка изменений по фамилиям (`TeacherSummaryDialog` с кнопками «Ориг изменений» / «Окей, босс»).
  - **Настройки (`SettingsSheet`):** длительность пар (`90 мин`, `60 мин`, `Свои`), выбор акцентного цвета, маскируемый ключ Gemini API, перераспознавание постов из ТГК, отображение версии приложения и парсера.
- **Парсинг замен из `@polytech_astana`:**
  - `TelegramScraper.kt` — загрузка ленты `https://t.me/s/polytech_astana` без токенов и ботов.
  - `TableGridParser.kt` — поиск сетки таблицы и блока `П-24-67б`..`П-24-68б`, плотная обрезка по чернилам (tight ink crop), fallback в `PSM_SINGLE_WORD` для коротких слов и аудиторий.
  - `AndroidTesseractOcrEngine.kt` — офлайн OCR (Tesseract 5 + `assets/tessdata/rus.traineddata`).
  - `GeminiVisionParser.kt` — опциональное распознавание через Gemini API.
  - `SubjectMatcher.kt` + `ScheduleResolver.kt` — устойчивое сопоставление сокращений/отмен/онлайн с базой `PolytechData.kt` и сборка дня + сводки.
- **Локальное хранение (`AppStorage.kt`):** настройки звонков и акцента темы, кэш постов и фото замен, версионирование парсера (`PARSER_VERSION = 3`) с автоперепарсингом старого кэша после обновления APK.

## 3. Команды сборки и проверки

```powershell
# Сборка релизного APK (требуется JDK 17)
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.21.102-hotspot"
.\gradlew.bat assembleRelease

# Запуск unit/OCR тестов (JVM + Tess4J, включая офлайн-фикстуры 4227/4228)
.\gradlew.bat testDebugUnitTest --rerun-tasks
```

После сборки релизный APK лежит в `app/build/outputs/apk/release/app-release.apk` (для раздачи копируется в корень как `PolySchedule-П-24-67б.apk`).
