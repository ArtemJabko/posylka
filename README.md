<div align="center">

# Posylka · Посилка

**Minimalist, privacy-first Ukrainian parcel tracker for Android**
<br/>
**Мінімалістичний Android-трекер українських посилок без реклами та сторонніх серверів**

[![Android](https://img.shields.io/badge/Android-8.0%2B%20%28API%2026%E2%80%9335%29-5D664D?style=flat-square&logo=android&logoColor=white)](https://developer.android.com/)
[![Kotlin](https://img.shields.io/badge/Kotlin-2.0.21-B77A60?style=flat-square&logo=kotlin&logoColor=white)](https://kotlinlang.org/)
[![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-Material%203-AC765D?style=flat-square&logo=jetpackcompose&logoColor=white)](https://developer.android.com/compose)
[![Glance Widgets](https://img.shields.io/badge/Jetpack%20Glance-1.1.1-C2913E?style=flat-square)](https://developer.android.com/develop/ui/compose/glance)
[![License: MIT](https://img.shields.io/badge/License-MIT-74655C?style=flat-square)](LICENSE)

[English](#english) · [Українська](#українська)

</div>

---

<a id="english"></a>

## English

**Posylka («Посилка»)** is a lightweight, open-source Android app for tracking Ukrainian parcels across **Nova Poshta**, **Ukrposhta**, and **Meest** — built with Jetpack Compose, Material 3, Room, WorkManager, and Jetpack Glance in the warm pastel paper visual identity of [rienquunreve.com](https://rienquunreve.com).

All tracking requests go straight from your device to official carrier APIs. No proxy backends, no analytics, no ads, and zero anti-bot bypasses.

### Features

- **Smart Carrier Auto-Detection & Clipboard Extraction** — Paste a raw TTN or an entire SMS / Viber / Telegram message. `CarrierDetector` strips spaces/dashes, detects **Nova Poshta**, **Ukrposhta**, or **Meest** automatically, and avoids false positives on Ukrainian phone numbers and 16-digit bank cards.
- **Stage-Prioritized Parcel List & Archive** — Active deliveries are automatically sorted by urgency (`Arrived at branch` → `Out for delivery` → `Problem` → `In transit` → `Created`), with separate archiving for completed parcels.
- **Detailed Delivery Timeline** — View city-to-city routes, destination branch / parcel-locker address, scheduled delivery date, weight (kg), delivery fee, COD / afterpayment amount (UAH), and full reverse-chronological tracking history.
- **Background Sync & Status Notifications** — Periodic WorkManager checks (default every 60 minutes, configurable down to 15 minutes) detect real stage or status changes and notify you locally.
- **Home-Screen Widget (Jetpack Glance)** — Keep your active deliveries visible right on your launcher with Material 3 styling.
- **Warm Paper Palette & Material You** — Light pastel paper (`#FAF5EB` / terracotta / sage / amber) and warm espresso Night (`#1E1916`) themes, System / Light / Night switching, plus an **Android 12+ Material You dynamic colors** toggle.
- **Instant Offline Demo Mode** — Seed 4 realistic Ukrainian sample parcels (Nova Poshta, Ukrposhta, Meest) in one tap to preview every stage, route, and timeline offline, and clear them cleanly anytime.
- **Multilingual (UA / EN / RU)** — Ukrainian default with English and Russian translations and Android 13+ per-app language support.
- **Privacy-First** — Parcels and optional personal API tokens stay strictly on-device in Room and Preferences DataStore.

### Carrier API Support (Honest Matrix)

Posylka strictly respects official carrier APIs and authentication boundaries — **zero web scraping, zero CAPTCHA solving, and zero anti-bot bypasses**.

| Carrier | Auto-Detected Formats | Official API Endpoint | Out-of-the-Box Tracking | Official Web Fallback |
| :--- | :--- | :--- | :--- | :--- |
| **Nova Poshta**<br/>*(Нова пошта)* | 14-digit numeric TTN<br/>`^\d{14}$` (e.g. `20…`, `59…`, `10…`) | Official API v2 (`POST api.novaposhta.ua/v2.0/json/` · `TrackingDocument/getStatusDocuments`) | **Yes — works out of the box** with no key. Adding your personal API key + recipient phone unlocks full warehouse and payment details. | 1-tap open on `tracking.novaposhta.ua` |
| **Ukrposhta**<br/>*(Укрпошта)* | 13-digit domestic (`^\d{13}$`) & international UPU S10 (`^[A-Z]{2}\d{9}UA$`) | Official Status Tracking API (`GET ukrposhta.ua/status-tracking/0.0.1/statuses`) with `Authorization: Bearer <token>` | **Personal API token or 1-tap official web.** When no token is configured (or on HTTP 401/403), Posylka shows a clear notice and opens the official tracking page in 1 tap. | 1-tap open on `track.ukrposhta.ua` |
| **Meest**<br/>*(Meest Пошта)* | `CV\d{9}(US\|DE\|PL\|GB\|CN\|CA\|FR\|IT\|ES\|CZ)`, `MYCV…`, `MGRMY…`, `RO\d{9}EE`, `UA\d{9}MG` | Official OpenAPI v3.0 (`GET api.meest.com/v3.0/openAPI/parcelTracking/{code}`) with `token` header | **Personal API token or 1-tap official web.** When no token is configured (or on HTTP 401/403), Posylka opens the official tracking page in 1 tap. | 1-tap open on `t.meest-group.com` |

### Architecture & Tech Stack

Posylka uses clean, layered architecture with manual dependency injection (`AppContainer` initialized by `PosylkaApp`) — fast builds, zero reflection-heavy DI frameworks, and straightforward unit testing.

```text
ua.rienquunreve.posylka
├── PosylkaApp.kt                # Application entry point & AppContainer holder
├── AppContainer.kt              # Manual DI: OkHttp, Room, DataStore, Providers, Repository
├── domain/
│   ├── model/Models.kt          # Carrier, DeliveryStage, TrackingEvent, Parcel, TrackingResult, ThemeMode
│   └── detect/CarrierDetector.kt# Regex carrier detection, normalization, SMS/clipboard extraction, web URLs
├── data/
│   ├── provider/CarrierProvider.kt # NovaPoshtaProvider, UkrposhtaProvider, MeestProvider, DemoCarrierProvider
│   ├── db/Database.kt           # Room PosylkaDatabase, ParcelEntity, ParcelDao (stage-priority SQL ordering)
│   ├── prefs/SettingsRepository.kt # Preferences DataStore (theme, dynamic colors, sync interval, API tokens)
│   └── repo/ParcelsRepository.kt# Single source of truth, refresh pipeline, status-change diffing, demo seeding
├── sync/ & notify/              # WorkManager periodic background sync & status-change notifications
├── widget/                      # Jetpack Glance Material 3 home-screen widget
└── ui/
    ├── theme/Theme.kt           # Warm paper Light & espresso Night palettes + Android 12+ Dynamic Colors
    └── ...                      # Compose Navigation, parcel board, detail timeline, add/edit & settings UI
```

| Layer | Libraries |
| :--- | :--- |
| **Language & Toolchain** | Kotlin `2.0.21`, JDK 17, AGP `8.7.3`, KSP `2.0.21-1.0.28` |
| **UI & Navigation** | Jetpack Compose BOM `2024.12.01`, Material 3, Material Icons Extended, Navigation Compose `2.8.5` |
| **Persistence** | Room `2.6.1`, Preferences DataStore `1.1.1`, `kotlinx-serialization-json` `1.7.3` |
| **Networking & Async** | OkHttp `4.12.0`, Kotlin Coroutines `1.9.0` |
| **Background & Widgets** | WorkManager `2.10.0`, Jetpack Glance `1.1.1` (`glance-appwidget` + `glance-material3`) |
| **Testing** | JUnit 4, Google Truth, `kotlinx-coroutines-test`, OkHttp `MockWebServer` |

### Build & Release Instructions

#### Prerequisites

- **JDK 17**
- **Android SDK** with API 35 platform & build tools (`minSdk 26`, `compileSdk 35`, `targetSdk 35`)

#### Debug Build, Unit Tests & Lint

```bash
# Build debug APK (applicationId: ua.rienquunreve.posylka.debug)
./gradlew assembleDebug

# Run JVM unit tests (carrier detector, API parsers with MockWebServer, repository logic)
./gradlew testDebugUnitTest

# Run Android Lint checks
./gradlew lintDebug
```

#### Release Build (R8 Minified + Resource Shrunk)

Release builds enable `isMinifyEnabled = true` and `isShrinkResources = true` with full R8 rules in [`app/proguard-rules.pro`](app/proguard-rules.pro).

- **Unsigned open-source release build** (works out of the box without any keystore):

  ```bash
  ./gradlew assembleRelease
  ```

- **Signed release build via local `keystore.properties`** (ignored by git):

  Create `keystore.properties` in the project root:

  ```properties
  storeFile=/path/to/posylka-release.jks
  storePassword=YOUR_STORE_PASSWORD
  keyAlias=posylka
  keyPassword=YOUR_KEY_PASSWORD
  ```

  Then build:

  ```bash
  ./gradlew assembleRelease
  ```

- **Signed release build via CI environment variables**:

  Export `POSYLKA_KEYSTORE_FILE`, `POSYLKA_KEYSTORE_PASSWORD`, `POSYLKA_KEY_ALIAS`, and `POSYLKA_KEY_PASSWORD`, then run `./gradlew assembleRelease`. The APK is output to `app/build/outputs/apk/release/`.

---

<a id="українська"></a>

## Українська

**Посилка (Posylka)** — легкий Android-застосунок із відкритим кодом для відстеження посилок **Нової пошти**, **Укрпошти** та **Meest**, створений на Jetpack Compose, Material 3, Room, WorkManager і Jetpack Glance у теплій паперово-пастельній палітрі [rienquunreve.com](https://rienquunreve.com).

Усі запити надсилаються безпосередньо з вашого пристрою на офіційні API перевізників. Без посередницьких серверів, без реклами, без аналітики й без обходу антибот-захисту.

### Можливості

- **Автовизначення перевізника та розпізнавання з буфера обміну** — Вставте номер ТТН або ціле повідомлення з SMS / Viber / Telegram. `CarrierDetector` прибирає пробіли й дефіси, миттєво визначає **Нову пошту**, **Укрпошту** або **Meest** і не плутає трек-номери з українськими номерами телефонів чи 16-значними банківськими картками.
- **Розумне сортування за статусом і архів** — Активні посилки автоматично піднімаються за пріоритетом (`Прибуло у відділення` → `У кур'єра` → `Потребує уваги` → `У дорозі` → `Створено`), а отримані можна перенести в архів.
- **Детальна історія маршруту** — Місто відправлення й призначення, адреса відділення чи поштомата, очікувана дата доставки, вага (кг), вартість доставки, післяплата (грн) та повна хронологія подій.
- **Фонова синхронізація та сповіщення** — Періодичні перевірки через WorkManager (типово раз на 60 хвилин, налаштовується від 15 хвилин) повідомляють лише про реальні зміни статусу посилки.
- **Віджет на головний екран (Jetpack Glance)** — Статус активних відправлень завжди перед очима в стилі Material 3.
- **Тепла паперова палітра + Material You** — Світла паперова (`#FAF5EB` / теракота / шавлія / бурштин) і темна еспресо-палітра (`#1E1916`), перемикач теми **Система / Світла / Темна** та опція **Material You (динамічні кольори на Android 12+)**.
- **Демо-режим без інтернету** — В один дотик додає 4 реалістичні українські тестові посилки (Нова пошта, Укрпошта, Meest), щоб одразу оцінити інтерфейс, таймлайн і віджет; так само легко очищується.
- **Локалізація (UA / EN / RU)** — Українська мова за замовчуванням, англійська та російська локалізації, підтримка вибору мови застосунку в Android 13+.
- **Приватність** — Усі посилки та необов'язкові персональні API-токени зберігаються виключно локально в Room і Preferences DataStore.

### Підтримка API перевізників (чесна таблиця)

«Посилка» працює виключно через офіційні API перевізників і поважає їхні правила авторизації — **без скрапінгу сайтів, без розв'язання CAPTCHA та без обходу антибот-систем**.

| Перевізник | Автовизначення форматів | Офіційний API | Робота «з коробки» | Офіційна веб-сторінка |
| :--- | :--- | :--- | :--- | :--- |
| **Нова пошта** | 14 цифр (`^\d{14}$`, зокрема `20…`, `59…`, `10…`) | Офіційний API v2 (`POST api.novaposhta.ua/v2.0/json/` · `TrackingDocument/getStatusDocuments`) | **Працює одразу з коробки** без ключа. Додавання власного API-ключа та номера телефону отримувача відкриває розширені дані про відділення й оплату. | Відкриття в 1 дотик на `tracking.novaposhta.ua` |
| **Укрпошта** | 13 цифр по Україні (`^\d{13}$`) та міжнародні UPU S10 (`^[A-Z]{2}\d{9}UA$`) | Офіційний Status Tracking API (`GET ukrposhta.ua/status-tracking/0.0.1/statuses`) із заголовком `Authorization: Bearer <token>` | **Власний API-токен або веб-трекінг в 1 дотик.** Без токена (або при HTTP 401/403) застосунок коректно підказує це й відкриває офіційну сторінку трекінгу в 1 дотик. | Відкриття в 1 дотик на `track.ukrposhta.ua` |
| **Meest** | `CV\d{9}(US\|DE\|PL\|GB\|CN\|CA\|FR\|IT\|ES\|CZ)`, `MYCV…`, `MGRMY…`, `RO\d{9}EE`, `UA\d{9}MG` | Офіційний OpenAPI v3.0 (`GET api.meest.com/v3.0/openAPI/parcelTracking/{code}`) із заголовком `token` | **Власний API-токен або веб-трекінг в 1 дотик.** Без токена (або при HTTP 401/403) застосунок відкриває офіційну сторінку відстеження Meest в 1 дотик. | Відкриття в 1 дотик на `t.meest-group.com` |

### Архітектура та стек технологій

- **Чиста шарувата архітектура** з ручним контейнером залежностей (`AppContainer` у `PosylkaApp`) — без зайвої кодогенерації DI та зі швидкими збірками.
- **Domain** (`domain/model`, `domain/detect`) — незмінні доменні моделі та чистий regex-детектор `CarrierDetector`.
- **Data** (`data/provider`, `data/db`, `data/prefs`, `data/repo`) — незалежні провайдери для кожного перевізника + `DemoCarrierProvider`, локальна БД Room (`PosylkaDatabase`), Preferences DataStore (`SettingsRepository`) та єдиний репозиторій `ParcelsRepository`.
- **UI, Sync & Widget** — Jetpack Compose Material 3 (`PosylkaTheme`), WorkManager для фонових перевірок і сповіщень, Jetpack Glance для віджетів.

### Збірка та реліз

Необхідні **JDK 17** та **Android SDK (API 35)**.

```bash
# Збірка debug APK
./gradlew assembleDebug

# Запуск юніт-тестів (детектор, парсери API через MockWebServer, репозиторій)
./gradlew testDebugUnitTest

# Перевірка Android Lint
./gradlew lintDebug

# Збірка оптимізованого release APK (R8 + shrinkResources)
./gradlew assembleRelease
```

Для підписаного релізу створіть файл `keystore.properties` у корені проєкту (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) або передайте змінні середовища `POSYLKA_KEYSTORE_FILE`, `POSYLKA_KEYSTORE_PASSWORD`, `POSYLKA_KEY_ALIAS`, `POSYLKA_KEY_PASSWORD`. Якщо ключ підпису не вказано, `./gradlew assembleRelease` автоматично збере непідписаний open-source APK.

---

## License / Ліцензія

Released under the **MIT License** — © 2026 **rienquunreve** ([rienquunreve.com](https://rienquunreve.com)). See [`LICENSE`](LICENSE) for details.
