# Expense Tracker

An Android app that reads the payment messages your bank sends, saves each one as an expense on your phone, and sorts it into a category such as Food, Entertainment or Misc.

- Payments are added when the SMS arrives, even if the app is closed. Older payments, and any that were missed, are added when you open the app.
- You can add other expenses by hand, such as things you paid for in cash. The app suggests a category from what you type.
- If a category is wrong, tap the expense and change it. The app can remember your choice for that shop.
- Credit card bills and investments are listed under Transfers but not counted as spending, because the purchases on the card are already there.
- Cash withdrawals count as spending. If you also add what you bought with the cash, delete the withdrawal so it isn't counted twice.
- The app follows your phone's light or dark mode. To always use one of them, choose it in the ⋮ menu.
- Everything stays on the phone, in an SQLite database that other apps can't read. The app has no internet permission, so your messages can't leave it.

It understands messages from Indian banks, in rupees, and runs on Android 8 or later. To put it on your phone, skip to [Install](#install).

## Screenshots

These are from a simulated Android 17 phone, and the payments are made up. Click an image to enlarge it.

**Installing**

Android 15 and later block SMS access for apps installed from a file. The app shows how to allow it.

![Steps 1 to 4: installing the APK, the first launch, Android blocking SMS access, and the app's instructions for allowing it](docs/screenshots/1-install.png)

**Allowing SMS access**

Once you allow it, the app adds the payments already in your inbox.

![Steps 5 to 8: allowing restricted settings, allowing SMS access, the monthly total by category, and the payments listed by day](docs/screenshots/2-allow-sms.png)

**A new payment**

It's added when the bank's SMS arrives, even if the app is closed. Tap it to change the category.

![Steps 9 to 12: a bank SMS arrives, the payment appears in the app, its category is changed to Shopping, and the change is saved](docs/screenshots/3-new-payment.png)

**Cash**

Add an expense by hand, or delete a withdrawal you don't want counted.

![Steps 13 to 16: adding an expense by hand, a cash withdrawal counted in the total, opening it, and the lower total after deleting it](docs/screenshots/4-cash.png)

**Looking around**

Tap a category to see only its payments, go back to earlier months, or switch to the dark theme.

![Steps 17 to 20: only Food payments, the previous month, the theme menu, and the dark theme](docs/screenshots/5-browse.png)

## Install

Download `expense-tracker.apk` from the [latest release](https://github.com/harshvani01/expense-tracker/releases/latest). To update later, install the newer APK over the old one. Your expenses are kept.

Phones are careful with apps that want SMS access and don't come from the Play Store. Installing over USB runs into the fewest blocks.

**Over USB**

1. On the phone, open Settings > About phone and tap Build number seven times. Then turn on USB debugging under Developer options.
2. Connect the phone to a computer that has [adb](https://developer.android.com/tools/releases/platform-tools) and run `adb install expense-tracker.apk`.

**From a file**

Copy the APK to the phone and open it. In some countries, India among them, Play Protect [blocks this](https://developers.google.com/android/play-protect/warning-dev-guidance) for every app that asks for SMS access. If that happens, install over USB.

On Samsung phones, Auto Blocker can stop both ways. Turn it off under Settings > Security and privacy while you install.

## SMS access

Open the app and tap **Allow SMS access**. If Android refuses, the app shows the steps that fix it:

| Situation | What to do |
|---|---|
| "App was denied access to SMS" (Android 15 or later) | App info > ⋮ > Allow restricted settings, then Permissions > SMS > Allow |
| You tapped Don't allow twice | App info > Permissions > SMS > Allow |
| Xiaomi, Redmi or POCO, and no payments show up | Also allow Service SMS in the app's permission list |

## Build

GitHub builds the APK on every push to `main` and publishes it as a release, unless only documentation changed. This needs two repository secrets: `KEYSTORE_BASE64`, the signing key file encoded as base64, and `KEYSTORE_PROPERTIES`, the contents of `keystore.properties`.

To build it yourself, you need JDK 17 or later and the Android SDK.

```
gradlew testDebugUnitTest
gradlew assembleRelease
```

The APK ends up in `app/build/outputs/apk/release`. To sign it with your own key, create `keystore.properties` in the project folder. Without it, the debug key is used.

```
storeFile=release.keystore
storePassword=...
keyAlias=...
keyPassword=...
```

Android only installs an update signed with the same key as the installed app, so keep a backup of the key.

## Code

| File | Purpose |
|---|---|
| `sms/SmsReceiver.kt` | Runs when an SMS arrives |
| `sms/SmsParser.kt` | Finds the amount, shop and account in a bank message |
| `sms/Categorizer.kt` | Keywords for each category |
| `sms/SmsAccess.kt` | Works out why SMS access is missing |
| `data/ExpenseRepository.kt` | Saves payments and keeps duplicates out |
| `ui/` | Screens |

If a message from your bank isn't recognised, add it to `SmsParserTest.kt` and adjust the patterns in `SmsParser.kt` until the test passes. The app then picks up old messages it had skipped.

## Limits

- Card payments in a foreign currency are skipped.
- Refunds are not subtracted. Delete the original payment instead.
- Only SMS is read, not RCS, WhatsApp or app notifications.
