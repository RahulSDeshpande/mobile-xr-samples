<div align="center">

# Mobile XR samples

Two small, complete Android XR apps. One fills a room, the other fits in the corner of your eye.

<img src="docs/banner.png" alt="Left: Saturn floating between curved panels in a starfield. Right: a recipe step with a running timer on display glasses." width="900">

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)
![Android XR](https://img.shields.io/badge/Android_XR-3DDC84?logo=android&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-4285F4?logo=jetpackcompose&logoColor=white)

</div>

| | [Orrery](orrery) | [Mise](mise) |
|---|---|---|
| **What** | Planets you can walk around | A recipe while your hands are busy |
| **Runs on** | XR headsets, and phones and tablets in 2D | Display glasses paired with a phone |
| **Built with** | Compose for XR, SceneCore | Compose Glimmer, Jetpack Projected |
| **You control it with** | Gaze and pinch | Taps and swipes on the temple, or your voice |

Both run on emulators, so you can try them without owning a headset or glasses.

## Orrery

Pick a planet and it floats in your living room, tilted and turning on its own axis. Swap the room
for a starfield, or put Earth beside it at true scale.

<img src="orrery/docs/earth-room.png" alt="Earth floating in a living room between a list of planets and a panel of facts" width="49%"> <img src="orrery/docs/compare.png" alt="Neptune and Earth side by side at true scale" width="49%">

Worth a look in the code: curved spatial panels, an orbiter toolbar, glTF models turned node by node,
custom environments, and one app that works in Full Space, Home Space and on a phone.

**[Read more about Orrery →](orrery)**

## Mise

One step at a time, low in your view. The next thing to do is always highlighted, so following a
recipe is mostly tap, tap, tap. Timers keep going while you move on, and you can ask "how much
butter?" with flour on your hands.

<div align="center">
<img src="mise/docs/hud.gif" alt="Picking a recipe on the glasses, stepping through it, and a garlic timer running out" width="380">
</div>

The screen is black because on see-through glasses black is transparent: the wearer sees the kitchen,
with only the card and buttons on top.

Worth a look in the code: an activity projected from phone to glasses, a focus-driven touchpad UI, and
timers that survive deep sleep and a killed process.

**[Read more about Mise →](mise)**

## Getting started

One Gradle project, one module per app:

    mobile-xr-samples
    ├── orrery    headset app
    ├── mise      glasses and phone app
    └── gradle    shared versions

Open the folder in Android Studio and pick `orrery` or `mise` from the run menu, or use the command
line:

    git clone https://github.com/RahulSDeshpande/mobile-xr-samples.git
    cd mobile-xr-samples
    ./gradlew :orrery:installDebug
    ./gradlew :mise:installDebug

    ./gradlew testDebugUnitTest lintDebug    # check both

You need JDK 17 or newer; the one inside Android Studio works. Each app's README lists the emulator
images it was checked with.

### If an XR emulator misbehaves

These cost us the most time, so they may save you some. They apply to virtual devices made on the
command line with `avdmanager`, and go in the device's `config.ini`.

| What you see | What to change |
|---|---|
| Very slow, or 3D content missing | `hw.gpu.enabled=yes`, and at least 4 GB of RAM for a headset |
| Glasses stay black after pairing | `hw.camera.back=virtualscene`, then press the glasses' display button |
| Phone has no Glasses app to pair with | Use a Google Play *Canary* phone image; others contain only a stub |
| `adb shell input tap` does nothing in a headset | It does not reach spatial panels; use the emulator window |

## Good to know

These are samples for learning, tested on emulators and not yet on real devices. Compose for XR is a
release candidate here, and Glimmer and Projected are alphas, so expect their APIs to move.

## License

[Apache License 2.0](LICENSE). Use the code as you like, and keep the notice.

Google's [XR samples](https://github.com/android/xr-samples) and
[XR codelabs](https://github.com/android/xr-codelabs) were the reference for how the APIs fit together.
