# Expense Tracker

An Android app that finds your payments in bank SMS and in notifications, saves each one as an expense on your phone, and sorts it into a category such as Food, Entertainment or Misc.

**Finding payments**

- It reads your bank's SMS, the notifications of payment and bank apps, and bank emails that your mail app shows as notifications. You choose which of these it uses.
- A payment that is reported more than once, for example by SMS and by Google Pay, is added once.
- Payments are added as they happen, even if the app is closed. Turning on SMS also adds older payments from your inbox.
- You can add other expenses by hand, such as things you paid for in cash. The app suggests a category from what you type.

**Seeing where the money goes**

- The summary shows a month as a pie chart, as bars, or compared with the months before. Swipe left for the transactions.
- Set a budget for the month or for a category. The app can tell you when you reach 80% and 100% of it.
- Search finds expenses of all months by name, amount, category or reference number.
- If a category is wrong, tap the expense and change it. You can also change its name or amount, for example to your share of a bill. The app can remember the category and name for that shop.
- Add your own categories, such as Rent or Kids.

**Keeping it safe**

- Everything stays on the phone, in an SQLite database that other apps can't read. The app has no internet permission, so it can't send your messages and notifications anywhere.
- An automatic backup saves everything to a file you choose, every day. You can import it on a new phone.
- You can lock the app with your fingerprint, face or PIN.

It understands Indian banks and payment apps, in rupees, and runs on Android 8 or later. To put it on your phone, skip to [Install](#install).

## Screenshots and video

**[Watch the demo video](docs/play-store/demo-video.mp4)** (2 minutes, no sound)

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

Choose how to look at the month. In the pie chart, small slices have their emoji on the side. The trend compares it with the month before, and tapping a column opens that month.

![Steps 17 to 20: the month as a pie chart, as bars, as a trend over twelve months, and the budgets with what is left of each](docs/screenshots/5-summary.png)

**Finding an expense**

Tap a category to see only its transactions, or search all months. Tap the month to jump to another one.

![Steps 21 to 24: the transactions by day, only the Food transactions, a search for Swiggy in all months, and choosing a month](docs/screenshots/6-find.png)

**Making it yours**

Add your own categories, and change the name or amount of any payment. Under Apps to read, turn off apps you don't want read and add ones that are missing.

![Steps 25 to 28: a new category called Rent, using it for every rent payment, changing the name and amount of a payment, and choosing which apps are read](docs/screenshots/7-your-own.png)

**Settings**

A budget alert opens the app. If you turn on the lock, the app asks for your fingerprint, face or PIN.

![Steps 29 to 32: the settings page, a notification that 80% of the Food budget is used, the locked app, and the dark theme](docs/screenshots/8-settings.png)

**Backup and a new phone**

Save a backup, by itself every day or by hand, and import the file on the new phone. More under [Backup](#backup).

![Steps 33 to 36: the automatic backup turned on, a file exported by hand, the import option on the first screen of the new phone, and all expenses back](docs/screenshots/9-backup.png)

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

During 2027, Android will also make it harder to install apps whose developer isn't [verified](https://developer.android.com/developer-verification). If you publish on the [Play Store](#play-store), you can register the app there. If not, a free [limited distribution account](https://developer.android.com/developer-verification/guides/limited-distribution) covers up to 50 phones.

**Updating**

Install the newer APK over the old one. Your expenses are kept. If Play Protect recommends a scan, you can skip it with More details > Install without scanning. The settings show which version you have.

## Backup

If you uninstall the app or lose the phone, your expenses are gone. There are two ways to keep them, both in the settings:

- **Automatic backup** saves everything to one file every day. Choose a place that isn't on this phone, such as Google Drive. If it stops working, the app tells you.
- **Export** saves everything to a file once.

To bring them back, install the app again, or on the new phone. On the first screen, tap **Used the app before? Import your expenses** and choose the file. You can also do this later, in the settings.

This brings back every expense, including the ones you added by hand, with your categories, names and budgets. Payments that are already on the phone aren't added twice. They get the category and name they have in the file. Settings such as the theme are not included.

The file isn't encrypted, and it includes the text of your bank messages. Keep it private.

**Export for Excel or Google Sheets** saves a table of all expenses instead. It can't be imported again.

## Permissions

| Permission | What it's for | If you don't allow it |
|---|---|---|
| SMS | Finding payments in bank messages | Use notifications, or add expenses by hand |
| Notification access | Finding payments in the notifications of the apps you choose | Use SMS, or add expenses by hand |
| Showing notifications | Budget alerts | You see the budgets only in the app |
| Biometrics | Locking the app. Android checks your fingerprint and only tells the app if it matched | Android doesn't ask. It's only used if you turn on the lock |

### SMS access

Open the app and tap **Allow SMS access**. If Android refuses, the app shows the steps that fix it:

| Situation | What to do |
|---|---|
| "App was denied access to SMS" (Android 15 or later) | App info > ⋮ > Allow restricted settings, then Permissions > SMS > Allow |
| You tapped Don't allow twice | App info > Permissions > SMS > Allow |
| Xiaomi, Redmi or POCO, and no payments show up | Also allow Service SMS in the app's permission list |

If you don't open the app for a few months, Android can take SMS access away again. The app asks for it the next time you open it, and then adds what it missed.

### Notification access

From January 2027, many Indian banks [stop sending an SMS](https://economictimes.indiatimes.com/industry/banking/finance/banking/no-more-sms-alerts-from-banks-for-small-transactions/articleshow/136572746.cms) for payments of ₹500 or less. Notifications cover those.

Tap **Allow notification access** and switch it on for Expense Tracker. If Android refuses, open App info > ⋮ > Allow restricted settings, then try again.

The app can only read notifications that your phone shows, so keep them on in your payment app. For bank emails, give your bank your email address and let your mail app show notifications for them.

The app knows most Indian payment and bank apps, and the common mail apps. In the settings, **Apps to read** shows the ones on your phone. Turn off any you don't want read, or turn on another app if yours is missing. All others are ignored. Messaging apps can't be turned on: Google Play doesn't allow getting SMS that way, and in chats people write about payments that aren't yours.

## Build

GitHub builds the app on every push to `main` and publishes it as a release, unless only documentation changed. This needs two repository secrets: `KEYSTORE_BASE64`, the signing key file encoded as base64, and `KEYSTORE_PROPERTIES`, the contents of `keystore.properties`.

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

## Play Store

[docs/play-store](docs/play-store/README.md) explains how to publish the app, with the texts, pictures and answers for Google's forms. Each release has the file to upload, `expense-tracker.aab`.

## Code

| File | Purpose |
|---|---|
| `sms/SmsReceiver.kt` | Runs when an SMS arrives |
| `notifications/NotificationReader.kt` | Runs when an app shows a notification |
| `notifications/PaymentApps.kt` | The apps whose notifications are read, unless the user turns them off |
| `payments/PaymentParser.kt` | Finds the amount, shop and account in a message or notification |
| `payments/Categorizer.kt` | Keywords for each category |
| `data/ExpenseRepository.kt` | Saves payments and recognises ones it already has |
| `data/Backup.kt` | The format of exported files |
| `AutoBackup.kt` | Updates the backup file every day |
| `BudgetAlerts.kt` | Notifications about budgets |
| `AppLock.kt` | The fingerprint, face or PIN lock |
| `ui/` | Screens |
| `assets/privacy-policy.md` | The privacy policy, which the app shows in its settings |

If a message or notification isn't recognised, add its text to `PaymentParserTest.kt` and adjust the patterns in `PaymentParser.kt` until the test passes. The app then picks up old messages it had skipped.

If you change a table in `data/ExpenseDatabase.kt`, raise the database version and add a migration, so that updates keep everyone's expenses.

## Limits

- Card payments in a foreign currency are skipped.
- Refunds are not subtracted. Change the amount of the original payment, or delete it.
- Credit card bills and investments are listed under Transfers but not counted as spending, because the purchases on the card are already there.
- Cash withdrawals count as spending. If you also add what you bought with the cash, delete the withdrawal so it isn't counted twice.
- RCS and WhatsApp messages are not read.
- Notifications are read as they appear. Payments from before you turned them on are only found by SMS.
- An SMS and a notification about the same payment are matched by amount and time. If they arrive more than 10 minutes apart, the payment can be listed twice. Delete one of them.
- If you import an older file on the same phone, its expenses come back as they were. Any you added by hand and changed since are then listed twice.
- Android 15 and later hide notifications that mention an OTP or PIN from other apps. If your bank's emails do, they can't be read.
