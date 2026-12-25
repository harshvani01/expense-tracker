# Expense Tracker

An Android app that finds your payments in bank SMS and in notifications, saves each one as an expense on your phone, and sorts it into a category such as Food, Entertainment or Misc.

- It reads your bank's SMS, the notifications of payment and bank apps, and bank emails that Gmail shows as notifications. Turn SMS or notifications on or off in the settings.
- A payment that is reported more than once, for example by SMS and by Google Pay, is added once.
- Payments are added as they happen, even if the app is closed. Turning on SMS also adds older payments from your inbox.
- You can add other expenses by hand, such as things you paid for in cash. The app suggests a category from what you type.
- The summary shows how much each category cost and its share of the month, as a pie chart or as bars. Swipe left for the transactions.
- If a category is wrong, tap the expense and change it. The app can remember your choice for that shop.
- Credit card bills and investments are listed under Transfers but not counted as spending, because the purchases on the card are already there.
- Cash withdrawals count as spending. If you also add what you bought with the cash, delete the withdrawal so it isn't counted twice.
- You can export your expenses to a file and import them again on a new phone, or after reinstalling the app.
- The app follows your phone's light or dark mode. To always use one of them, choose it in the settings.
- Unless you export it, everything stays on the phone, in an SQLite database that other apps can't read. The app has no internet permission, so it can't send your messages and notifications anywhere.

It understands Indian banks and payment apps, in rupees, and runs on Android 8 or later. To put it on your phone, skip to [Install](#install).

## Screenshots and video

**[Watch the demo video](docs/play-store/demo-video.mp4)** (1 minute 45 seconds, no sound)

The video and pictures are from a simulated Android 17 phone, and the payments are made up. Click a picture to enlarge it.

**Installing**

On first launch, choose SMS, notifications or both. Android 15 and later block SMS access for apps installed from a file. The app shows how to allow it.

![Steps 1 to 4: installing the APK, choosing SMS or notifications on first launch, Android blocking SMS access, and the app's instructions for allowing it](docs/screenshots/1-install.png)

**Allowing access**

Once you allow SMS, the app adds the payments already in your inbox. You allow notifications separately.

![Steps 5 to 8: allowing restricted settings, allowing SMS access, the payments found in old messages, and allowing notification access](docs/screenshots/2-allow-access.png)

**A new payment**

If your bank sends no SMS for a small payment, the app finds it in the payment app's notification. If both report the same payment, it becomes one expense.

![Steps 9 to 12: a Google Pay notification for ₹45, the expense it adds, a ₹780 payment reported by both SMS and Google Pay, and the single expense made from the two](docs/screenshots/3-new-payment.png)

**Cash**

Add an expense by hand, or delete a withdrawal you don't want counted.

![Steps 13 to 16: adding an expense by hand, a cash withdrawal counted in the total, opening it, and the lower total after deleting it](docs/screenshots/4-cash.png)

**Where the money went**

Show the month as a pie chart or as bars, and swipe between the summary and the transactions. Tap a category to see only its transactions. In the pie chart, small slices have their emoji on the side. You can tap those too.

![Steps 17 to 20: the pie chart with amounts and percentages, the same as bars, the transactions by day, and only Food transactions](docs/screenshots/5-summary.png)

**Looking around**

Tap the month to jump to another month or year. The gear opens the settings, where you turn SMS or notifications on or off, export or import your expenses and choose the theme.

![Steps 21 to 24: choosing a month, choosing a year, the settings page with the SMS and notification switches, export, import and the themes, and the dark theme](docs/screenshots/6-browse.png)

**Changing phones**

Export your expenses on the old phone and import the file on the new one. More under [Export and import](#export-and-import).

![Steps 25 to 28: choosing where to save the exported file, the message afterwards, the import option on the first screen of the new phone, and all expenses back](docs/screenshots/7-export-import.png)

## Install

Download `expense-tracker.apk` from the [latest release](https://github.com/harshvani01/expense-tracker/releases/latest).

In India and some other countries, Google Play Protect [blocks](https://developers.google.com/android/play-protect/warning-dev-guidance) apps that can read SMS or notifications if they were downloaded with a browser, chat app or file manager. You see "App blocked to protect your device", or only "App not installed". There are two ways around it.

**On the phone**

1. In the Play Store, tap your profile picture, then **Play Protect**, then the gear icon.
2. Turn off **Scan apps with Play Protect** and choose **Pause**.
3. Open the APK and install it.
4. Turn scanning back on. If you forget, it turns itself on the next day. The app stays installed.

**Over USB**

1. On the phone, open Settings > About phone and tap Build number seven times. Then turn on USB debugging under Developer options.
2. Connect the phone to a computer that has [adb](https://developer.android.com/tools/releases/platform-tools) and run `adb install expense-tracker.apk`.

On Samsung phones, Auto Blocker can stop both ways. Turn it off under Settings > Security and privacy while you install.

**Updating**

Install the newer APK over the old one. Your expenses are kept. If Play Protect recommends a scan, you can skip it with More details > Install without scanning.

## Export and import

Uninstalling the app deletes your expenses. To keep them, or to take them to another phone:

1. In the settings, tap **Export**. Save the file somewhere other than this phone, such as Google Drive.
2. Install the app again, or on the new phone. On the first screen, tap **Used the app before? Import your expenses** and choose the file. You can also do this later, in the settings.

This brings back every expense with its category, including the ones you added by hand. Payments that are already on the phone aren't added twice. They get the category they have in the file. Settings such as the theme are not included.

The file isn't encrypted, and it includes the text of your bank messages. Keep it private.

## SMS access

Open the app and tap **Allow SMS access**. If Android refuses, the app shows the steps that fix it:

| Situation | What to do |
|---|---|
| "App was denied access to SMS" (Android 15 or later) | App info > ⋮ > Allow restricted settings, then Permissions > SMS > Allow |
| You tapped Don't allow twice | App info > Permissions > SMS > Allow |
| Xiaomi, Redmi or POCO, and no payments show up | Also allow Service SMS in the app's permission list |

## Notification access

From January 2027, many Indian banks [stop sending an SMS](https://economictimes.indiatimes.com/industry/banking/finance/banking/no-more-sms-alerts-from-banks-for-small-transactions/articleshow/136572746.cms) for payments of ₹500 or less. Notifications cover those.

Tap **Allow notification access** and switch it on for Expense Tracker. If Android refuses, open App info > ⋮ > Allow restricted settings, then try again.

The app can only read notifications that your phone shows, so keep them on in your payment app. For bank emails, give your bank your email address and let Gmail show notifications for them. The apps it reads are listed in `notifications/PaymentApps.kt`. All others are ignored, including messaging apps.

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

## Play Store files

`docs/play-store` has the pictures and video for the Play Store, in the sizes Google asks for.

| File | Where it goes |
|---|---|
| `icon-512.png` | App icon |
| `feature-graphic-1024x500.png` | Feature graphic |
| `screenshot-1` to `screenshot-6` | Phone screenshots |
| `demo-video.mp4` | The SMS permission form, which asks for a video. Upload it to YouTube as unlisted and paste the link |

## Code

| File | Purpose |
|---|---|
| `sms/SmsReceiver.kt` | Runs when an SMS arrives |
| `notifications/NotificationReader.kt` | Runs when an app shows a notification |
| `notifications/PaymentApps.kt` | The apps whose notifications are read |
| `payments/PaymentParser.kt` | Finds the amount, shop and account in a message or notification |
| `payments/Categorizer.kt` | Keywords for each category |
| `data/ExpenseRepository.kt` | Saves payments and recognises ones it already has |
| `data/Backup.kt` | The format of exported files |
| `ui/` | Screens |

If a message or notification isn't recognised, add its text to `PaymentParserTest.kt` and adjust the patterns in `PaymentParser.kt` until the test passes. The app then picks up old messages it had skipped.

## Limits

- Card payments in a foreign currency are skipped.
- Refunds are not subtracted. Delete the original payment instead.
- RCS and WhatsApp messages are not read.
- Notifications are read as they appear. Payments from before you turned them on are only found by SMS.
- An SMS and a notification about the same payment are matched by amount and time. If they arrive more than 10 minutes apart, the payment can be listed twice. Delete one of them.
- If you import an older file on the same phone, its expenses come back as they were. Any you added by hand and changed since are then listed twice.
- Android 15 and later hide notifications that mention an OTP or PIN from other apps. If your bank's emails do, they can't be read.
