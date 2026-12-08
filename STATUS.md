# PolySchedule — Текущее состояние проекта

> Последнее обновление документа: 2026-12-08

## 1. Текущий этап и версия

- **Статус:** Выпущен хотфикс `v1.0.2` (`versionCode = 3`) — узкие ячейки без кабинета нормализуются в `"нет"` прямо в `TableGridParser`, добавлена защита от латинских двойников (`иcт`/`oл`) и разрывов пробелом (`и ст`), версия приложения выведена в Настройках.
- **Версия в Gradle:** `versionName = "1.0.2"`, `versionCode = 3` (`app/build.gradle.kts`), `AppStorage.PARSER_VERSION = 3`.
- **Последний релиз / тег:** `v1.0.2` (`origin/main`, 2026-12-08) — *Hotfix v1.0.2: normalize narrow empty-room cells to 'нет' in TableGridParser and show app version*.
- **Последний собранный APK:** `PolySchedule-П-24-67б-v1.0.2.apk` и `PolySchedule-П-24-67б.apk` (`v1.0.2`, 2026-12-08, release-сборка подписана debug-ключом — ставится поверх прошлых версий без удаления).
- **Тесты:** `.\gradlew.bat testDebugUnitTest` — **зелёные** (живой тест `@polytech_astana` + офлайн-фикстуры `post_4227.jpg` / `post_4228.jpg` + unit-тесты edge-кейсов OCR).

## 2. Что уже реализовано

- **Экран расписания (`MainScreen.kt` + `ScheduleViewModel.kt`):**
  - Карточка текущего статуса (`NowCard`): идёт пара + прогресс-бар, перемена/окно, до начала пар, пары закончились, выходной.
  - Переключатель дней недели (`Пн–Пт`, в выходные — следующая неделя).
  - Карточка статуса замен из ТГК, просмотр оригинального изображения с pinch-to-zoom (`SheetImageDialog`), утренняя сводка изменений по фамилиям (`TeacherSummaryDialog`).
  - Настройки (`SettingsSheet`): длительность пар (`90 мин`, `60 мин`, `Custom`), опциональный ключ Gemini API, кнопка принудительного перераспознавания.
- **Парсинг замен из `@polytech_astana`:**
  - `TelegramScraper.kt` — загрузка ленты `https://t.me/s/polytech_astana` без токенов и ботов.
  - `TableGridParser.kt` — поиск сетки таблицы и блока `П-24-67б`..`П-24-68б`, плотная обрезка по чернилам (tight ink crop), fallback в `PSM_SINGLE_WORD` для коротких слов и аудиторий.
  - `AndroidTesseractOcrEngine.kt` — офлайн OCR (Tesseract 5 + `assets/tessdata/rus.traineddata`).
  - `GeminiVisionParser.kt` — опциональное распознавание через Gemini API.
  - `SubjectMatcher.kt` + `ScheduleResolver.kt` — устойчивое сопоставление сокращений/отмен/онлайн с базой `PolytechData.kt` и сборка дня + сводки.
- **Локальное хранение (`AppStorage.kt`):** настройки звонков, кэш постов и фото замен, версионирование парсера (`PARSER_VERSION = 2`) с автоперепарсингом старого кэша после обновления APK.

## 3. Команды сборки и проверки

```powershell
# Сборка релизного APK (требуется JDK 17)
$env:JAVA_HOME = "C:\Program Files\Microsoft\jdk-17.0.21.102-hotspot"
.\gradlew.bat assembleRelease

# Запуск unit/OCR тестов (JVM + Tess4J, включая офлайн-фикстуры 4227/4228)
.\gradlew.bat testDebugUnitTest --rerun-tasks
```

После сборки релизный APK лежит в `app/build/outputs/apk/release/app-release.apk` (для раздачи копируется в корень как `PolySchedule-П-24-67б.apk`).
