<div align="center">

# Mobile XR samples

Three small, complete apps for Android XR. One fills a room, one furnishes it, and one fits in the
corner of your eye. The first also comes in a version for Apple Vision Pro.

<img src="docs/banner.png" alt="Left: Saturn floating between curved panels in a starfield. Middle: a virtual cactus on a real table, with a snake plant and a monstera on the floor. Right: a recipe step with a running timer on display glasses." width="900">

![Kotlin](https://img.shields.io/badge/Kotlin-7F52FF?logo=kotlin&logoColor=white)
![Android XR](https://img.shields.io/badge/Android_XR-3DDC84?logo=android&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack_Compose-4285F4?logo=jetpackcompose&logoColor=white)
![visionOS](https://img.shields.io/badge/visionOS-000000?logo=apple&logoColor=white)

</div>

| | [Orrery](orrery) | [Sprig](sprig) | [Mise](mise) |
|---|---|---|---|
| **What** | Planets you can walk around | Houseplants on your real furniture | A recipe while your hands are busy |
| **Runs on** | Android XR headsets, phones and tablets in 2D, and [Vision Pro](orrery-visionos) | Android XR headsets | Display glasses paired with a phone |
| **Built with** | Compose for XR, SceneCore; SwiftUI, RealityKit | ARCore for Jetpack XR, SceneCore, Compose for XR | Compose Glimmer, Jetpack Projected |
| **You control it with** | Gaze and pinch | Gaze and pinch | Taps and swipes on the temple, or your voice |

All of them run on emulators, so you can try them without owning a headset or glasses.

## Orrery

Pick a planet and it floats in your living room, tilted and turning on its own axis. Swap the room
for a starfield, or put Earth beside it at true scale.

<div align="center">
<img src="orrery/docs/tour.gif" alt="Earth turning in a living room, then Saturn, then a starfield, then Neptune beside Earth" width="640">
</div>

<img src="orrery/docs/earth-room.png" alt="Earth floating in a living room between a list of planets and a panel of facts" width="49%"> <img src="orrery/docs/compare.png" alt="Neptune and Earth side by side at true scale" width="49%">

Worth a look in the code: curved spatial panels, an orbiter toolbar, glTF models turned node by node,
custom environments, and one app that works in Full Space, Home Space and on a phone.

**[Read more about Orrery →](orrery)**

### The same app on Vision Pro

The same planets, read from the very same model files, built the way visionOS likes it: a volume with
glass panels around it, and a starfield you step into.

<img src="orrery-visionos/docs/room.jpg" alt="Saturn in a volume in a living room, with a list of planets on its left and facts on its right" width="49%"> <img src="orrery-visionos/docs/compare.jpg" alt="Neptune and Earth at true scale among the stars" width="49%">

Worth a look in the code: a small glTF reader for RealityKit, ornaments around a volume, and an entity
component system that turns the planets.

**[Read more about Orrery for Vision Pro →](orrery-visionos)**

## Sprig

Pick a plant, point at a table or the floor, and pinch to put it down. It stays on that spot when you
walk around it, and it is still there when you open the app again. Pinch it to water it, and it grows.

<div align="center">
<img src="sprig/docs/growing.gif" alt="Picking a cactus, pinching a spot on the coffee table, watering it until it is fully grown, then doing the same with a monstera on the floor" width="600">
</div>

Worth a look in the code: finding real tables and floors, pinching an exact spot on them, anchors that
outlive the app, and growing one part of a glTF model while the rest stays as it is.

**[Read more about Sprig →](sprig)**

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

The Android apps are one Gradle project with one module per app. The Vision Pro app is an Xcode
project beside them:

    mobile-xr-samples
    ├── orrery    headset app
    ├── sprig     headset app that senses the room
    ├── mise      glasses and phone app
    ├── gradle    shared versions
    └── orrery-visionos    Vision Pro app, opens in Xcode

Open the folder in Android Studio and pick `orrery`, `sprig` or `mise` from the run menu, or use the
command line:

    git clone https://github.com/RahulSDeshpande/mobile-xr-samples.git
    cd mobile-xr-samples
    ./gradlew :orrery:installDebug
    ./gradlew :sprig:installDebug
    ./gradlew :mise:installDebug

    ./gradlew testDebugUnitTest lintDebug    # check them all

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
| You need to script a headset with no window | Start it with `-grpc 8556`, then send `mouse_event` and `xr_head_movement_event` from [`emulator_controller.proto`](https://android.googlesource.com/platform/external/qemu/+/refs/heads/emu-master-dev/android/android-grpc/services/emulator-controller/proto/emulator_controller.proto) |

## Good to know

These are samples for learning, tested on emulators and simulators, not yet on real devices. Compose for XR is a
release candidate here, and Glimmer and Projected are alphas, so expect their APIs to move.

## License

[Apache License 2.0](LICENSE). Use the code as you like, and keep the notice.

Google's [XR samples](https://github.com/android/xr-samples) and
[XR codelabs](https://github.com/android/xr-codelabs) were the reference for how the APIs fit together.
