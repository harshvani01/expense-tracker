# Publishing on the Play Store

The steps, and the texts to paste into [Play Console](https://play.google.com/console). Google's rules were last checked in December 2026.

## Before you start

- **Account:** a developer account costs $25, once. Google checks your identity.
- **Testers:** with a new personal account, at least 12 people have to test the app for 14 days in a row before you can publish it for everyone. Ask them to stay in the test the whole time.
- **Privacy policy:** Google needs a public web page with the text of [`privacy-policy.md`](../../app/src/main/assets/privacy-policy.md). This repository is private, so a link to it doesn't work. Google Sites is free, or use GitHub Pages in a public repository.
- **App file:** upload `expense-tracker.aab` from the [latest release](https://github.com/harshvani01/expense-tracker/releases/latest).
- **Your own phone:** Google signs the Play Store version with its own key, so it can't replace the app you installed from an APK. Export your expenses, uninstall the app, install it from the Play Store and import them.

## Store listing

**App name**

> Expense Tracker

**Short description**

> Adds your payments from bank SMS and notifications. Data stays on your phone.

**Full description**

> Expense Tracker finds your payments in bank SMS and in notifications, and sorts them into categories such as Food, Bills and Shopping. You don't have to type anything.
>
> HOW IT FINDS PAYMENTS
> • When your bank sends an SMS about a payment, the app adds the expense, even when it's closed. It also finds the older payments in your inbox.
> • Many banks no longer send an SMS for small UPI payments. The app finds those in the notifications of your payment apps, bank apps and bank emails. You choose which apps it reads.
> • A payment that is reported more than once is added once.
> • Add cash expenses by hand.
>
> WHERE YOUR MONEY GOES
> • Every month as a pie chart, as bars, or compared with the months before
> • Budgets for the whole month or for a category, with an alert when you get close
> • Search by name, amount or category
> • Your own categories, and your own names for shops
>
> YOUR DATA STAYS ON YOUR PHONE
> • The app has no internet permission, so it can't send your messages or expenses anywhere.
> • No account, no ads, no analytics
> • Lock the app with your fingerprint, face or PIN.
> • Save a backup to a file you choose, by hand or every day, and import it on a new phone.
> • Export a table for your spreadsheet.
>
> WHY IT ASKS FOR SMS AND NOTIFICATION ACCESS
> Tracking your spending from bank messages is what this app does. It reads messages and notifications only to find payments. You can use both, one of them, or neither and add your expenses by hand.
>
> The app understands messages from Indian banks, in rupees.

**Category:** Finance

**Pictures and video:** use the files in this folder.

| File | Where it goes |
|---|---|
| `icon-512.png` | App icon |
| `feature-graphic-1024x500.png` | Feature graphic |
| `screenshot-1` to `screenshot-8` | Phone screenshots |
| `demo-video.mp4` | The SMS form below. Upload it to YouTube as unlisted and paste the link |

## Forms under App content

| Form | Answer |
|---|---|
| Privacy policy | The link to your page |
| Ads | No |
| Sign-in details | Everything is available without signing in |
| Content rating | The category for apps that aren't games or social networks, then No to every question |
| Target audience | 18 and over |
| Data safety | No data is collected or shared. Google only counts data that leaves the phone, and doesn't count files that the user chooses to export |
| Advertising ID | Not used |
| Financial features | Support services > Other. The app lists expenses, but doesn't move, lend or invest money |
| Government, news and health apps | No |

## SMS permission form

Google asks for this after you upload the app. The review can take several weeks.

**Core functionality:** SMS-based money management

**Why the app needs it**

> The app tracks the user's spending from the SMS their bank sends about each payment. RECEIVE_SMS adds a payment as it happens. READ_SMS finds the payments in messages that are already on the phone, and those that arrived while the phone had stopped the app. Messages are only processed on the phone. The app has no internet permission. Users who don't want this can use notifications or add expenses by hand.

**Instructions for review**

> Open the app and tap "Allow SMS access". Payments in existing bank messages are listed under Transactions, and new ones are added as they arrive. The app only reads messages whose sender is a bank name such as "VM-HDFCBK-S". It ignores messages from phone numbers, so a test message from another phone isn't added. The video shows a bank message arriving.

**Video:** the YouTube link to `demo-video.mp4`

If Google asks about notification access, use this:

> Many Indian banks no longer send an SMS for small UPI payments. With the user's permission, the app finds these payments in the notifications of payment, bank and mail apps. The user chooses which apps are read. Apps that show SMS are always left out. Notifications are only processed on the phone.

## Updates

Every push to `main` makes a new release with a higher version number. To update the Play Store version, upload its `expense-tracker.aab`.
