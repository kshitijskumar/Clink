# Clink

**One place for every link you save.**

You find good links everywhere: a recipe on Instagram, a talk on YouTube, an
article a friend sends on WhatsApp. Each app has its own "save" button, so the
links end up in a dozen places and you never see them again. Clink gives them
one home. Share a link to Clink from any app, drop it into a group, and find it
later.

## How it works

1. **Tap Share in any app.** Social, browser, chat or video.
2. **Choose Clink.** A small sheet opens over the app you're in.
3. **Pick a group, or skip.** Add a note if you like. Links you don't sort wait
   in the Inbox.

After you save, the sheet closes and you stay in the app you came from.

## Features

- **Quick save from the share sheet.** See the link's title and website, pick a
  group, add an optional note, and save. If the link is already in Clink, the
  sheet tells you which group it is in instead of saving a copy.
- **Groups.** Make a group with a name and a colour, such as *Recipes*,
  *Dev reads* or *Goa trip*. The library shows every group with its link count
  and the apps its links came from.
- **Inbox.** Links saved without a group land here. Clink suggests a group
  based on where you've saved links from the same website before, so sorting
  takes one tap.
- **Open, read, done.** Tap a link to open it in the app or browser your
  device picks. Clink marks it as read, so a group shows what's still new.
- **Link options.** Move a link to another group, edit its note, copy it, share
  it, mark it read or unread, or delete it.
- **Search.** Search your saved links by title, website or note from the home
  screen.
- **Delete groups safely.** When you delete a group, Clink asks what to do with
  its links, and you can undo.
- **Dark mode.** Follows your system setting.
- **Private by default.** Everything is stored on your device. No account, no
  sign-in.

## Screenshots

| Inbox | Link options | Library, dark | Group, dark |
| :---: | :---: | :---: | :---: |
| <img src="docs/screenshots/inbox.png" width="200" alt="Inbox with suggested groups"> | <img src="docs/screenshots/link-options.png" width="200" alt="Link options sheet"> | <img src="docs/screenshots/library-dark.png" width="200" alt="Library in dark mode"> | <img src="docs/screenshots/group-dark.png" width="200" alt="Group in dark mode"> |

Screens are from the app's design mockups, so details can differ a little from
the current build.

## Platforms

| Platform | Status |
| --- | --- |
| Android | Full app, including saving from the share sheet (Android 7.0+, API 24) |
| iOS | The app runs; saving from the share sheet is not built yet |

## Built with

Clink is a [Kotlin Multiplatform](https://kotlinlang.org/docs/multiplatform.html)
app. The UI and logic are shared between Android and iOS.

- **UI:** Compose Multiplatform with Material 3
- **Architecture:** MVI. Each screen has a view model that takes intents and
  sends state and effects. Navigation goes through Navigation Compose.
- **Storage:** SQLDelight on SQLite
- **Async:** Kotlin coroutines and Flow

## Project layout

- [`shared/`](./shared/src) holds the shared app code.
  - [`commonMain`](./shared/src/commonMain/kotlin) has the screens
    (`feature/`), storage (`data/`), and theme, navigation and MVI basics
    (`core/`).
  - `androidMain` and `iosMain` hold the small platform pieces, such as the
    database driver and opening links.
- [`androidApp/`](./androidApp) is the Android app, including the share-sheet
  entry point (`ShareActivity`).
- [`iosApp/`](./iosApp) is the Xcode project for the iOS app.

## Build and run

You need Android Studio (or IntelliJ IDEA) with the Kotlin Multiplatform plugin.
For iOS you also need a Mac with Xcode.

- **Android:** `./gradlew :androidApp:assembleDebug`, or use the run widget in
  the IDE.
- **iOS:** open [`iosApp`](./iosApp) in Xcode and run it.

## Tests

- Android (host) tests: `./gradlew :shared:testAndroidHostTest`
- iOS tests: `./gradlew :shared:iosSimulatorArm64Test`

## Contributing

See [AGENTS.md](./AGENTS.md) for the code conventions: icons as Compose
resources, navigation through view models, and exhaustive `when` over sealed
types.
