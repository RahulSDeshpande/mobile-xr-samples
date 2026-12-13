# Orrery for Vision Pro

The [Orrery](../orrery) planet explorer on visionOS, written in Swift with SwiftUI and RealityKit.

<div align="center">
<img src="docs/tour.gif" alt="Earth, then Saturn, in a living room, then a starfield, then Neptune beside Earth" width="640">
</div>

## What you can do

| In your room | Among the stars |
|---|---|
| <img src="docs/room.jpg" alt="Saturn in a volume in a living room"> | <img src="docs/compare.jpg" alt="Neptune and Earth at true scale in a starfield"> |

- **Choose a planet** and read about it.
- **Turn it by hand,** stop its spin, or put Earth next to it at the same scale.
- **Resize it** like any window, by the corner of the volume.
- **Step into the stars.** The room disappears and a sun lights the planets instead.

## Same app, two platforms

| | Android XR | visionOS |
|---|---|---|
| **Planet in the room** | `SpatialGltfModel` in a `Subspace` | `RealityView` in a volumetric window |
| **Panels around it** | `SpatialPanel` on a `SpatialCurvedRow` | Ornaments on the volume |
| **Controls** | Orbiter | Ornament |
| **Starfield** | glTF environment, with passthrough turned off | `ImmersiveSpace` with full immersion |
| **Spinning** | Frame clock in a `LaunchedEffect` | A RealityKit component and system |
| **Models** | glTF, loaded by SceneCore | The same files, read by `GLBModel` |

## Where things are

Under `Orrery`:

| Concept | Where |
|---|---|
| Volume with ornaments around it | `Views/PlanetVolume.swift` |
| Opening and leaving an immersive space | `Views/Controls.swift`, `Views/StarfieldView.swift` |
| Reading glTF into RealityKit | `Stage/GLBModel.swift` |
| Component and system that spin a planet | `Stage/Spin.swift` |
| True-scale comparison that fits the volume | `Planets/StageLayout.swift` |

## Run

Open `Orrery.xcodeproj` in Xcode and run it on the Apple Vision Pro simulator. It needs visionOS 26 or
newer and was checked with Xcode 27.2 and visionOS 27.2.

The models, portraits and starfield are not in this folder. The project takes them from
[`../orrery`](../orrery), so keep the two side by side.

## Test

    xcodebuild test -project Orrery.xcodeproj -scheme Orrery \
      -destination 'platform=visionOS Simulator,name=Apple Vision Pro'

The unit tests read every model and check the true-scale layout. The UI tests pick planets, compare
them, and step into the stars and back.

Turning a planet by hand and resizing the volume are not covered: Xcode's UI tests can't drag 3D
content, so try those yourself after a change.
