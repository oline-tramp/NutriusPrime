# Nutrius Prime

Android app for viewing and editing a Kalorické Tabulky food diary and syncing daily nutrition and hydration to Health Connect. Built with Kotlin and Jetpack Compose.

## Build requirements

- JDK 17
- Android SDK Platform 34 and Build Tools 34.0.0
- `ANDROID_HOME` pointing to your Android SDK, or `sdk.dir` in an untracked root `local.properties`

Use the checked-in Gradle wrapper. Its Gradle 8.5 distribution is verified with a SHA-256 checksum. No account credentials or device are needed to build or run local checks. The first build downloads dependencies; subsequent builds can use `--offline` when the dependencies are cached.

## Local checks

Run the same checks as CI from the repository root:

```sh
./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

The default JVM tests use local fixtures and test doubles. They do not call Kalorické Tabulky or Open Food Facts. This also applies to the standard `test` and `check` tasks and to release unit tests.

Outputs:

- Unit test report: `app/build/reports/tests/testDebugUnitTest/index.html`
- Lint report: `app/build/reports/lint-results-debug.html`
- Debug APK: `app/build/outputs/apk/debug/app-debug.apk`

Lint errors fail the build. Warnings are reported without blocking it. Fragment is constrained to 1.6.2 because the barcode scanner otherwise pulls in 1.0.0, which is incompatible with the Activity Result APIs used by the app. This version fits the current SDK 34 dependency stack.

## Diary dates and midnight

The diary distinguishes following **Today** from browsing a fixed calendar date. Returning to the current date enables following Today again. On resume or midnight, Today advances; an explicitly selected historical date stays selected. Search, barcode scanning, editing, multi-selection and dragging temporarily hold the displayed date until the interaction ends. Date labels always include the calendar date and use the selected app language.

The progress notification owns today's data independently of the open diary. A new day shows an updating/unavailable state until its data arrives, never yesterday's totals or fabricated zeroes. Successful diary mutations refresh it, including changes made while browsing history or from the watch. Background rollover uses an inexact local-midnight alarm and a WorkManager job; Android may delay it during sleep. Time/zone changes, reboot and app replacement restore the schedule. Disabling the notification cancels its alarm.

For device verification, leave Today in the background across midnight, repeat with a historical date, then repeat with an open food form. Check that Today advances, history stays fixed, and the form retains its original destination. Also check notification actions, an offline rollover, a timezone change, and disabling/re-enabling notifications. `CalendarDayTest` covers date selection, held operations, midnight updates, timezone rescheduling, DST and localized relative labels without changing device time.

## Domain logic

The objects in `app/src/main/java/com/example/kthealthsync/domain/util/` have separate responsibilities:

| Object | Responsibility |
| --- | --- |
| `NutrientParser` | Numeric nutrient values, portion weights and supplement counts |
| `NutrientCalculator` | Scaling, salt-to-sodium conversion and recursive nutrient totals |
| `HydrationCalculator` | Liquid volumes and food-specific hydration rules |
| `FoodHtmlParser` | Nutrients and categories from Kalorické Tabulky HTML |
| `DailyShareFormatter` | Daily reports, food lists, JSON and nutrition prompts |
| `WhoopPromptFormatter` | Whoop Journal prompt generation |
| `MealTimeUtils` | Default meal slots and localized meal names |

Each object has a corresponding JVM test class. UI and repository code call the responsible object directly.

## Live API tests

Tests annotated with `@Category(LiveNetworkTest::class)` are excluded from normal unit test tasks. Run them explicitly:

```sh
./gradlew :app:liveTest
```

Kalorické Tabulky tests require `KALORICKE_COOKIE` in the environment or the untracked root `local.properties`. An environment value takes precedence. Do not commit this file or put credentials in command-line arguments. The existing Kalorické tests include account-specific diagnostics for diary entries on 25 August and 7 September 2026; they are not a portable acceptance suite. Some expired-session cases are skipped by those tests.

The Open Food Facts test requires network access but no cookie and can be run independently:

```sh
./gradlew :app:liveTest --tests com.example.kthealthsync.OpenFoodFactsLiveTest
```

Live tests always run when requested, without reusing cached results. Their reports are separate: `app/build/reports/tests/liveTest/index.html`. Keep these account-dependent tests out of CI. New external API tests must use the `LiveNetworkTest` category; deterministic regression tests belong in the ordinary suite.

## CI

[Android checks](https://github.com/oline-tramp/NutriusPrime/actions/workflows/android.yml) runs on pushes, pull requests, and manual dispatch. It installs Java 17 and the required SDK packages, validates the Gradle wrapper, then runs local tests, Lint, and the debug build. Reports and the APK are available as workflow artifacts. No Kalorické Tabulky credentials are configured in this workflow.

## Install a debug build

With an authorized Android device connected through ADB:

```sh
adb install -r app/build/outputs/apk/debug/app-debug.apk
adb shell am start -W -n com.example.kthealthsync/.MainActivity
```

Health Connect permissions must be granted on the device. Daily records use stable client IDs so repeated syncs update the same day. Duplicates created by older app versions are not removed automatically.

«Мои блюда» загружаются со всех страниц в кэш памяти сразу при открытии приложения и каждые 20 секунд, пока оно на экране. В фоне обновление приостанавливается. При сетевой ошибке сохраняется предыдущий полный список; результаты поиска обновляются вместе с кэшем.

Проверка личных блюд на живом аккаунте (только чтение): `./gradlew :app:liveTest --tests com.example.kthealthsync.PersonalMealsLiveTest`. Тест использует `KALORICKE_COOKIE` из окружения или `local.properties`, сверяет полный кэш с количеством личных блюд на сервере и проверяет два обновления с интервалом 20 секунд. Личные блюда загружаются из `user/settings/meal/list`; `autocomplete/meals` включает публичные рецепты и не является источником полного личного списка.
