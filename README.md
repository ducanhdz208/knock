# Knock

Every app gets a door. Before you open one that eats your time, you knock, say why, and the
doorkeeper decides: come in, wait a little, or not now.

An Android app (13 and up) in Kotlin and Jetpack Compose, with Liquid Glass controls.

**[Download the latest version](https://github.com/ducanhdz208/knock/releases/latest)**. After that it updates itself, once you allow it under Keeper › Updates.

## What it does

- **Doors.** Put a door in front of any app: free until its daily limit is used up, or a knock on every visit.
- **The keeper.** Otto, or whatever you call it, listens to your reason and opens the door for some minutes,
  asks you to wait, or keeps it shut. Four manners and five levels of strictness.
- **Four looks.** Lamplight, Dusk (violet to red), Night sea and Aurora, each light and dark, under Keeper › Colours.
- **English and Vietnamese**, by the phone's language or your own choice in the Keeper tab.
- **Three brains.** By default the phone decides by itself, offline. With your own API key, Claude or Gemini
  does; for Gemini a free key is enough. If they don't answer, the phone steps in.
- **Focus.** All doors stay shut for a session, or for rounds with breaks.
- **Night hours**, a **side door** for emergencies (no questions, but you hold the button and it is counted),
  and a **lock** so that loosening a rule takes a knock too.

## Privacy

Knock learns from Android's usage log which app opened, and nothing else. It has no way to read the screen: since 1.4.0 it
uses no accessibility service, because some banking apps refuse to run next to one. Screen time and the log stay on the phone. If Claude
or Gemini decides, it gets your words, the app's name, why its door is shut, the time, how often it opened today,
what you wrote about yourself, and the keeper's settings.

With a free Gemini key, Google may use what is sent to improve its products, and people there may read it; with a
paid one it doesn't. Google's terms ask that users of its API are 18 or older. API keys are encrypted with a key in the
phone's secure hardware and are never part of the APK.

About once a day, Knock asks GitHub for a new version. That needs no account, and nothing about the person or the phone is sent
along. GitHub sees the internet address, as any server does.

## Build

JDK 21 and the Android SDK (platform 37.2, build tools 36.0.0).

```
./gradlew :app:testDebugUnitTest     # unit tests
./gradlew :app:assembleDebug         # with test hooks, large
./gradlew :app:assembleRelease       # shrunk, about 6 MB
```

Build output goes to `build.nosync/`, because iCloud leaves such folders alone.

## Release

Installed apps look at the [latest release](https://github.com/ducanhdz208/knock/releases/latest) and install the APK they find
there, at night or when the person taps Update. Android accepts it only if it is signed with the key of the version before.

1. Raise `versionCode` and `versionName` in `app/build.gradle.kts`, commit and push.
2. `./gradlew :app:testDebugUnitTest :app:assembleRelease`. The key is read from `~/.android/knock-release.properties`
   (`storeFile`, `storePassword`, `keyAlias`, `keyPassword`), which is not part of this repository. Without it, the build is
   signed with the computer's debug key and can't update an installed app.
3. Check the key: `apksigner verify --print-certs` has to show SHA-256 `a070977d…5e88b1f1`.
4. Make a release with the tag `v<version>` and the APK. The app shows the parts of its text under `## English` and
   `## Tiếng Việt`, so keep those short.

## How it is put together

| Folder | What is in it |
| --- | --- |
| `core/` | The house rules as plain Kotlin: when a door is open or shut. No Android, easy to test. |
| `keeper/` | The three judges, what they are told, their limits and the keeper's lines. |
| `data/` | Settings, log, usage times, icons, and the locked-away API key. |
| `service/` | `DoorService` notices which app opens and shows the gate, for as long as there are doors. Also the timer and the notifications. |
| `update/` | Finds new versions on GitHub, checks them and hands them to Android. |
| `ui/` | The screens. `ui/parts/Eye.kt` draws the keeper; `ui/glass/` holds the glass controls. |

A judge only proposes. `Limits` in [`Judge.kt`](app/src/main/kotlin/io/github/ducanhdz208/knock/keeper/Judge.kt)
has the last word on how long a visit may be, whatever the judge says.

The gate is a screen of its own, `GateActivity`. Some phones, such as Xiaomi's, keep apps from opening a screen from the
background. There [`GateWindow.kt`](app/src/main/kotlin/io/github/ducanhdz208/knock/ui/gate/GateWindow.kt) shows the same
gate as a window over other apps, and the home screen takes the place of the app behind it.

`DoorService` is a foreground service that reads the usage log about three times a second while the screen is on. Some makers end
such services to save power. [`Permissions.kt`](app/src/main/kotlin/io/github/ducanhdz208/knock/ui/setup/Permissions.kt) tells
people with an OPPO, realme, OnePlus, vivo or Xiaomi phone where to allow it, and `DoorCheck` starts it again every 15 minutes.

To let another company's model decide, add it to `Cloud` in
[`Cloud.kt`](app/src/main/kotlin/io/github/ducanhdz208/knock/keeper/Cloud.kt) and write its judge.
`GeminiJudge.kt` is a short example. The tests run against a small server on your computer, so they need no key.

## Thanks

- [Backdrop](https://github.com/Kyant0/AndroidLiquidGlass) by Kyant: the glass. The controls in `ui/glass/` are
  adapted from its samples (Apache License 2.0).
- [Inter](https://rsms.me/inter/): the typeface (SIL Open Font License 1.1).
