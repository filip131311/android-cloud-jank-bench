# Android cloud jank bench

A small, self-running Android rendering benchmark, and the results of running it on a default Android 15 device from two device clouds on 16 December 2026: Argent Cloud and Callstack Device Cloud.

Videos: [side by side](comparison-side-by-side.mp4) · [4:5 social cut](argent-cloud-vs-callstack-social.mp4) · [minimal cut](argent-cloud-vs-callstack-minimal.mp4)

## Result

Average frame rate per stage, measured with no screen recorder running (third of three runs per device):

| Stage | Argent Cloud | Callstack Device Cloud |
|---|---|---|
| Light, 30 blended layers | 60.0 fps | 29.4 fps |
| Medium, 120 blended layers | 60.0 fps | 21.4 fps |
| Heavy, 360 blended layers | 60.0 fps | 8.7 fps |
| Janky frames (`dumpsys gfxinfo`) | 0.14% | 26.3% |

All three runs, including the recorded passes, are in [`results/`](results).

What each cloud handed out:

| | Argent Cloud | Callstack Device Cloud |
|---|---|---|
| Android | 15 (API 35) | 15 (API 35) |
| Screen | 720 × 1600, 320 dpi | 720 × 1600, 320 dpi |
| Display refresh | 60 Hz | 30 Hz |
| Graphics | Intel UHD 770 GPU (Vulkan) | SwiftShader, rendered on the CPU |
| CPU cores | 4, x86-64 | 2, arm64 |
| Memory seen by Android | 5.8 GiB | 3.7 GiB |

## What the benchmark does

`src/com/argent/jankbench/MainActivity.java` is one hardware-accelerated view with no dependencies. After a 2-second countdown it runs three 7-second stages, drawing 30, 120 and 360 translucent gradient circles. Every position is a function of elapsed time, so two devices show the same scene at the same moment and any visible difference is dropped frames.

On screen it shows the current FPS, one bar per frame time, and a marker that moves at constant speed and leaves a ghost every frame: even gaps mean every frame arrived, wide gaps mean frames were dropped. At the end it shows a summary and logs it as JSON under the `JankBench` logcat tag.

Per stage it reports average fps, 1% low fps (from the 99th percentile frame time), the number of frames over 50 ms, and the worst frame.

## Reproduce

You need the Android SDK (build-tools 35.0.0 and the android-35 platform), a JDK, and `adb` on your PATH. No Gradle.

```bash
./build.sh
```

Lease a device from each cloud with the same screen. Argent Cloud Android is an invitation-only pilot at the time of writing.

```bash
adc provision --name jank-bench --api-level 35 --width 720 --height 1600 --dpi 320 --wait
adc connect <lease-id>
argent-cloud acquire --platform android --api-level 35 --screen 720x1600@320
adb devices
```

Run the benchmark on each serial. `run.sh` installs the APK, does one measured pass with no recorder, then one pass recorded with `adb shell screenrecord`. Output goes to `out/`.

```bash
./run.sh <callstack-serial> callstack
./run.sh <argent-serial> argent
```

Release both devices when you are done; both bill by the minute.

```bash
adc release <lease-id>
argent-cloud release --lease <lease-id>
```

It runs on any Android 8+ device or emulator, so you can also point `run.sh` at a local one.

## Limits

- One default device from each service on one day. The two differ in CPU count, memory and architecture. Price and other device sizes are not compared.
- Callstack's device has a 30 Hz display, so 30 fps is its maximum; it reaches that in the light stage.
- The workload stresses pixel fill and blending, where a GPU helps most. An app that mostly waits on network or disk would show a smaller gap.
- Recording costs frames. The recordings show Callstack at 19.4, 12.3 and 6.8 fps, lower than the table. Argent Cloud stayed at 60 fps while recording in the third run and showed occasional hitches while recording in the first two (see `results/run1` and `results/run2`).
- Frame times come from the gap between `Choreographer` frame callbacks, cross-checked against `dumpsys gfxinfo`.

## Layout

- `src/`, `AndroidManifest.xml`, `build.sh`: the app.
- `run.sh`: measured and recorded passes on one device.
- `results/`: raw JSON and gfxinfo output from all three runs.
- `recordings/`: the untrimmed screen recordings from the third run.
- `comparison/`: the comparison page (open `index.html` through a local web server).
- `social/`: cards and the scripts that compose the two 4:5 social cuts (`make.sh`, `make-minimal.sh`).
