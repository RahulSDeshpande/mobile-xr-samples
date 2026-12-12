# Mise

A recipe on your glasses while your hands are busy. One step at a time sits low in view; a tap on the
temple starts the timer or moves on, and you can ask "how much butter?" The phone picks the recipe
and mirrors progress.

<img src="docs/hud.png" alt="Four views of the glasses: picking a recipe, a step with a timer, two timers running, and a finished timer" width="900">

Black is transparent on see-through glasses, so the wearer sees only the card and buttons, floating
over the kitchen.

<img src="docs/phone.png" alt="The phone app: the list of recipes, and the steps with their timers" width="520">

## How it fits together

Both screens run in the phone's process and share one `CookSession`, so nothing is synced. Under
`src/main/java/dev/mise`:

| Part | Where |
|---|---|
| Steps and timers, plain Kotlin | `cook/CookSession.kt` |
| Glasses UI, Jetpack Compose Glimmer | `glasses/Hud.kt` |
| Activity projected to the glasses | `glasses/HudActivity.kt` |
| Finding glasses and opening the HUD, Jetpack Projected | `glasses/GlassesLink.kt` |
| Voice commands and answers | `voice/` |
| Timers in the background: service and notifications | `timers/` |
| The session on disk | `cook/SessionStore.kt` |
| Phone UI, Material 3 | `phone/PhoneApp.kt` |

## Controls

- **Tap** does the highlighted action. The likely next one is always highlighted first.
- **Swipe** along the temple to reach the others.
- **Speak**, then: "next", "go back", "step five", "start the timer", "stop the timer", "repeat",
  "how many tomatoes".

## Build and test

    ./gradlew :mise:assembleDebug :mise:testDebugUnitTest :mise:lintDebug

Needs JDK 17 or newer and SDK Platform 37.2. The tests drive the HUD with simulated temple taps and
swipes, and leave pictures of it in `mise/build/hud`.

## Run on emulators

Checked with Android Emulator 37.3.10 and these images:

- Glasses: `system-images;android-36;ai-glasses;arm64-v8a`, device "Display Glasses".
- Phone: `system-images;android-canary-20261007;google_apis_playstore_ps16k;arm64-v8a`. Plain "Google
  APIs" images only contain a stub of the glasses service and cannot pair.

Virtual devices made with `avdmanager` need a few changes in `config.ini`: `hw.gpu.enabled=yes`, and
for the glasses `hw.camera.back=virtualscene`. With the default camera the glasses' projection
service crashes in a loop and the display stays black.

1. Start both. On the phone open Glasses, choose "Set up glasses" and follow it through.
2. Turn the glasses display on with its button, or `adb shell input keyevent 266` on the glasses.
3. Install Mise on the phone, open a recipe, and choose "Show on glasses".

`adb shell input` cannot swipe through the recipe list on the glasses; use the emulator's touchpad.

## Timers in the background

<img src="docs/notifications.png" alt="A notification counting down to the next timer, and one saying garlic is done" width="460">

While a timer runs, a foreground service keeps the process alive and the processor awake, and shows a
countdown. When it ends, the glasses or the phone screen say so if either is showing Mise; otherwise
an alarm notification rings. The session is also saved, so if the process is killed the system
restarts the service and the timers carry on.

Checked on an Android 16 emulator: on time in forced Doze with the screen off, after `kill -9`, and
after removing the app from recents.

## Known limits

- If Android kills Mise, its timers come back by themselves but the HUD has to be reopened.
- Force-stopping Mise or restarting the phone silences its timers until Mise is opened again. Both
  are Android's rule for any app that does not start at boot.
- Google Play reviews apps that use the `specialUse` service type, which this one does.
- Voice commands are English only.
