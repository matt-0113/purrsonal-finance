# Purrsonal Finance

A cat-themed expense tracker for Android, vibe coded with Claude Code for a friend. It tracks one wallet's income, spending and balance, and everything stays on the phone: there is no account, no bank connection, and the app asks for no permissions, not even internet access.

## What it does

- A month calendar is the home screen. Each day shows its net amount, and today, month ends and days with a balance entry show the running balance (greyed out for days still to come).
- Repeating income and bills, every few days, weeks or months or on chosen weekdays, appear ahead of time as expected items and can be confirmed with one tap when they happen.
- Overview shows this month's spending by category and a daily balance chart for any date range.
- Category stats compare each category's month with its past monthly average.
- Cat mode swaps the colours for a ginger, cream and green palette, draws faint paw prints behind the screens and puts a sleeping cat on empty ones.
- Amounts are in pounds, euros or dollars. Transactions export to CSV, and a backup file you keep anywhere restores everything.

## Install

Download the APK from the [latest release](https://github.com/matt-0113/purrsonal-finance/releases/latest) and open it on the phone, allowing installs from that app when Android asks. It needs Android 10 or later. A newer release installs over an older one and keeps the data.

## Build

You need JDK 21 and the Android SDK, with `sdk.dir` set in `local.properties`.

```sh
./gradlew testDebugUnitTest assembleDebug
```

The debug APK is written to `app/build/outputs/apk/debug/`. `./gradlew assembleRelease` signs the release build only when a git-ignored `keystore.properties` (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`) is present.

The app is written in Kotlin with Jetpack Compose and Material 3, Room for storage and Hilt for dependency injection.

## Licence

MIT; see [LICENSE](LICENSE).
