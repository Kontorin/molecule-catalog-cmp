# Каталог молекул

Учебное приложение на Kotlin и Compose Multiplatform. Каталог и карточки загружают данные из ChEMBL.

В каталоге можно искать молекулы по названию, открывать их свойства и переходить к родительскому соединению. Например, NALIDIXATE SODIUM → NALIDIXIC ACID. Следующая страница загружается при прокрутке. Кнопка «Назад» возвращает на предыдущий экран.

Поиск использует ранжирование ChEMBL по релевантности и ограничивает результаты совпадениями в названии. Каталог без поискового запроса упорядочен по ChEMBL ID. Размер страницы — 20 записей.

Есть светлая и тёмная темы, русский и английский интерфейс. Названия молекул не переводятся. Настройки не сохраняются на диск.

## Настройка ChEMBL

Укажи корневой URL [ChEMBL Data Web Services](https://chembl.gitbook.io/chembl-interface-documentation/web-services/chembl-data-web-services) до `/chembl/api/data` включительно. Добавь значение в игнорируемый `local.properties` в корне проекта рядом с настройкой Android SDK, если она уже есть.

```properties
BASE_URL=<корневой URL ChEMBL API>
```

Для одной сборки можно передать `-PBASE_URL` вместо записи в файле. Параметр Gradle имеет приоритет.

```powershell
.\gradlew.bat :desktopApp:run '-PBASE_URL=<корневой URL ChEMBL API>'
```

BuildKonfig передаёт значение в Android, Desktop, Wasm и JS. После изменения URL пересобери приложение. Без настройки приложение покажет подсказку. Для Web нужен URL, доступный из браузера и разрешающий запросы с адреса приложения через CORS.

## Запуск Desktop

Команды выполняются из корня репозитория. Нужна установленная Java; для Gradle в проекте задан JDK 21. При первом запуске Gradle загружает зависимости, поэтому нужен интернет.

Windows, PowerShell:

```powershell
.\gradlew.bat :desktopApp:run
```

Linux / macOS:

```bash
./gradlew :desktopApp:run
```

## Язык интерфейса

По умолчанию используется локаль системы или браузера. Для английского языка есть перевод, для остальных локалей используются русские строки из основного набора ресурсов. Кнопка EN / RU рядом с кнопкой темы меняет язык интерфейса на Desktop, Android и Web (JS и Wasm). На Desktop меняется также заголовок окна. Выбранный язык хранится только в памяти текущего запуска; на Web сбрасывается после перезагрузки страницы.

Начальный язык также можно выбрать при запуске параметром `appLanguage`.

Windows, PowerShell:

```powershell
# Английский
.\gradlew.bat :desktopApp:run -PappLanguage=en
# Русский
.\gradlew.bat :desktopApp:run -PappLanguage=ru
```

Linux / macOS:

```bash
./gradlew :desktopApp:run -PappLanguage=en
./gradlew :desktopApp:run -PappLanguage=ru
```

Параметр передаётся JVM приложения как `user.language` и действует на этот запуск, включая заголовок окна.

## Другие платформы

Web (Wasm):

```powershell
.\gradlew.bat :webApp:wasmJsBrowserDevelopmentRun
```

Web (JavaScript):

```powershell
.\gradlew.bat :webApp:jsBrowserDevelopmentRun
```

Сборка Android APK (нужен Android SDK):

```powershell
.\gradlew.bat :androidApp:assembleDebug
```

Эта команда собирает APK; для запуска установите его на устройство или используйте Android Studio с эмулятором. На Linux / macOS замените `.\gradlew.bat` на `./gradlew`.

## Структура

- `shared` — модели, репозиторий ChEMBL, ViewModel, экраны, навигация, тема и строковые ресурсы.
- `desktopApp`, `androidApp`, `webApp` — точки входа для платформ.
- `docs/lab-1` — материалы первой лабораторной работы.
- `tools/check-strings.py` — проверка совпадения ключей русских и английских строк.

## Проверка

Компиляция Desktop без открытия окна:

```powershell
.\gradlew.bat :desktopApp:classes
```

Проверка ключей локализации (нужен Python 3):

```powershell
python tools/check-strings.py
```

Проверка отмены, повторов и пагинации в ViewModel:

```powershell
.\gradlew.bat :shared:jvmTest
```

Ручная проверка:

1. Ввести `nalidix`, проверить число совпадений и выдачу. Ввести запрос без совпадений и увидеть «Ничего не найдено».
2. Открыть NALIDIXATE SODIUM, перейти к родительскому соединению, вернуться по одному экрану до каталога.
3. Переключить тему, открыть деталь и вернуться.
4. Запустить приложение на русском и английском, проверить подписи и название окна.
