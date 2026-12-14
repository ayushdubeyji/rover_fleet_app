# Aether Rover (`rover_fleet_app`)

Native Android fleet-control cockpit and 3D Digital Twin for dual-rover teleoperation (**Rover 2WD** and **Mecanum Pro**), live 64-ray ToF / ultrasonic / radar telemetry, VR head-tracked gimbal control, and shared 2D/3D occupancy mapping.

![Kotlin](https://img.shields.io/badge/Kotlin-2.3.20-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.03.01-4285F4?logo=jetpackcompose&logoColor=white)
![Android](https://img.shields.io/badge/Android-minSdk%2026%20%7C%20targetSdk%2036-3DDC84?logo=android&logoColor=white)
![OkHttp](https://img.shields.io/badge/OkHttp-4.12.0-000000)
![Three.js](https://img.shields.io/badge/Three.js-WebGL%20Digital%20Twin-049EF4?logo=threedotjs&logoColor=white)

## Demo

<!-- TODO: Add demo.gif or hardware photo here -->

## System Architecture

```mermaid
flowchart LR
    subgraph Android["Aether Rover Android App (Kotlin / Compose)"]
        UI["Cockpit / Home Map / Sensors / Tune & Link"]
        VM["RoverFleetViewModel"]
        HT["HeadTracker (Game Rotation Vector)"]
        HAP["RoverHaptics (VibrationEffect)"]
        WV["WebView 3D Twin (Three.js + GLTFLoader)"]
        UI --> VM
        HT --> VM
        UI --> HAP
        VM --> WV
    end

    subgraph LAN["LAN Fleet Nodes"]
        R2["Rover 2WD Hub<br/>ws://192.168.0.106:8080/ws<br/>UDP Discovery :14552"]
        MEC["Mecanum Pro Backend<br/>ws://192.168.0.111:8090/ws/telemetry<br/>HTTP /api/pi_cam/snapshot"]
        VIO["VIO & Shared Map Hub<br/>ws://localhost:8443/ws/ui<br/>HTTP :8443 / HTTPS :8444"]
        CAM["Pi Camera Stream<br/>192.168.0.103:8081"]
    end

    VM <-->|"JSON WebSocket + HTTP"| R2
    VM <-->|"JSON WebSocket + HTTP"| MEC
    VM <-->|"Map / Walls / Export WS+HTTP"| VIO
    VM -->|"JPEG / MJPEG Poll"| CAM
```

- **Unified Dual-Rover State Machine**: `RoverFleetViewModel` manages independent `ReconnectingWebSocket` connections (800 ms–3000 ms exponential backoff, 10 s ping interval) for Rover 2WD, Mecanum Pro, and the VIO Shared Map Hub, plus a `CameraFramePoller` supporting both single-JPEG and multipart MJPEG streams.
- **Zero-Config LAN Discovery with Subnet Fallback**: `FleetLanDiscovery` broadcasts `"ROVER2WD_DISCOVER"` on UDP port `14552` to locate `rover2wd_dashboard` hubs; if broadcast fails, it probes the local `/24` subnet in batches of 24 against `/api/health`.
- **Self-Contained WebGL Asset Hosting**: `Rover3dDigitalTwinView` intercepts `https://appassets.androidplatform.net/assets/...` requests inside `WebViewClient.shouldInterceptRequest` to serve `twin_viewer.html`, `three.min.js`, `GLTFLoader.js`, `meshopt_decoder.js`, `OrbitControls.js`, and `.glb` meshes directly from APK assets without an external web server.
- **Auto-Nav Zero-Drive Guard & Rate Limiting**: Drive commands are throttled to `>= 48 ms` (~20 Hz) via `lastDriveSentMs`, and zero-joystick frames are suppressed when Rover 2WD is in autonomous modes (`1`, `3`, `5`, `6`, `7`) so manual idle inputs do not override onboard navigation.

## Hardware & Tech Stack

### Fleet & Device Hardware Interfaces

| Component | Role | Interface / Notes |
| --- | --- | --- |
| **Rover 2WD Hub** | Differential-drive rover telemetry & control (`8x8` ToF, dual encoders, IMU, front/rear ultrasonic) | `ws://<host>:8080/ws`, `http://<host>:8080/api/health`, UDP `:14552` |
| **Mecanum Pro Backend** | 4-wheel holonomic rover, 2-axis pan/tilt gimbal (`1000–2000 µs`), radar, DOA mic, Pi Cam | `ws://<host>:8090/ws/telemetry`, `http://<host>:8090/api/pi_cam/snapshot` |
| **VIO & Shared Map Hub** | Shared 2D occupancy grid (`0.02 m/px` default), ARCore / onboard SLAM pose, virtual walls, `.pgm`/`.ply` export | `ws://<host>:8443/ws/ui`, `http://<host>:8443/api/*` (HTTPS `:8444`) |
| **Pi Camera Node** | Live optical FPV feed & resolution switching | `192.168.0.103:8081` / `Mecanum /api/pi_cam/snapshot` |
| **Android Device Sensors** | VR gimbal head tracking & tactile joystick feedback | `TYPE_GAME_ROTATION_VECTOR` (fallback `TYPE_ROTATION_VECTOR`), `VibratorManager` / `Vibrator` |

### Software Stack

- **Android & UI**: Kotlin `2.3.20`, AGP `9.0.1`, Compose BOM `2026.03.01`, Material 3, Material Icons Extended, Navigation 3 (`1.0.1`), Lifecycle ViewModel Compose (`2.10.0`), Coroutines (`1.10.2`), Java 17 toolchain.
- **Networking & Serialization**: OkHttp `4.12.0` (HTTP + WebSockets), `org.json` (`JSONObject` / `JSONArray`), `java.net.DatagramSocket` for LAN UDP discovery.
- **3D Digital Twin**: Android `WebView` + Three.js (`three.min.js`), `GLTFLoader.js`, `meshopt_decoder.js`, `OrbitControls.js`, rendering `rover2wd_model.glb` and `rover_model.glb`.
- **Testing**: JUnit `4.13.2`, `kotlinx-coroutines-test`, `org.json:json:20240303`, Compose UI Test (`ui-test-junit4`), AndroidX Espresso `3.7.0`.

## Key Features

- **Real-Time 3D Digital Twin & TSDF/Wall Overlay**: `Rover3dDigitalTwinView` streams live rover pose, IMU roll/pitch/yaw, 64-zone ToF depth rays, ultrasonic cones, breadcrumb trails, nav goals, and TSDF/wall meshes into a Three.js scene.
- **Dual-Mode Teleoperation & Landscape VR Cockpit**: Supports both differential-drive (`manual_drive` / `semi_auto_drive` in permille) and 4-DOF holonomic Mecanum (`vx`, `vy`, `vz` + pan/tilt) control, plus a `HeadTracker` mode mapping `±45°` head yaw/pitch into `1000–2000 µs` servo targets.
- **Shared Home Map & Virtual Wall Editor**: Interactive occupancy grid (`0.01–0.25 m/px`, default `0.02 m/px`) with `NAV_GOAL`, `WALL_DRAW`, and `WALL_ERASE` brush modes, dual-footprint costmap overlays (`2WD 0.28m`, `Mec 0.20m`), zero-home alignment, and `.pgm`/`.ply` export.
- **64-Ray 3D ToF & Multi-Sensor Telemetry**: Dedicated `Tof3dRayVisualizer` and `SensorsScreen` for inspecting `8x8` ToF matrices, ultrasonic clearances, wheel PWM/encoder ticks, mmWave radar presence, and microphone DOA angle/confidence.
- **Tactile Haptic Engine**: `RoverHaptics` drives `VibrationEffect` waveforms for joystick engagement, radial detents, boundary clicks, and dual-pulse E-STOP impact feedback.

## Project Structure

```text
rover_fleet_app/
├── app/
│   ├── build.gradle.kts                  # App module config (compileSdk 36, minSdk 26)
│   └── src/
│       ├── main/
│       │   ├── AndroidManifest.xml       # INTERNET, WIFI, CAMERA, VIBRATE, cleartextTraffic
│       │   ├── assets/
│       │   │   ├── twin_viewer.html      # Three.js 3D Digital Twin scene & HUD bridge
│       │   │   ├── rover2wd_model.glb    # Rover 2WD 3D mesh
│       │   │   ├── rover_model.glb       # Mecanum rover 3D mesh
│       │   │   └── js/                   # three.min.js, GLTFLoader, meshopt_decoder, OrbitControls
│       │   ├── kotlin/com/roverfleet/app/
│       │   │   ├── MainActivity.kt       # Edge-to-edge host activity + FLAG_KEEP_SCREEN_ON
│       │   │   ├── data/
│       │   │   │   ├── FleetClients.kt   # ReconnectingWebSocket, CameraFramePoller, FleetLanDiscovery
│       │   │   │   ├── ProtocolCodecs.kt # Rover2wdCodec, MecanumCodec, VioMapCodec
│       │   │   │   ├── HeadTracker.kt    # Rotation vector -> 1000-2000 us gimbal mapping
│       │   │   │   └── SampleFleetData.kt# Demo mode telemetry & map fixtures
│       │   │   ├── model/RoverModels.kt  # EndpointConfig, Rover2wdState, MecanumState, SharedHomeMapState
│       │   │   ├── ui/
│       │   │   │   ├── components/       # Rover3dDigitalTwinView, Tof3dRayVisualizer, RoverHaptics, HUD
│       │   │   │   ├── screens/          # RoverFleetApp, CockpitScreen, SharedHomeMapScreen, SensorsScreen, TuneAndLinkScreen
│       │   │   │   └── theme/            # Color, Theme, Type
│       │   │   └── viewmodel/RoverFleetViewModel.kt
│       │   └── res/                      # Launcher icons, strings ("Aether Rover"), themes
│       └── test/kotlin/com/roverfleet/app/
│           └── ProtocolCodecsTest.kt     # Codec, map resolution, and head-tracker math unit tests
├── gradle/libs.versions.toml             # Centralized dependency catalog
├── build.gradle.kts
├── settings.gradle.kts
└── gradlew / gradlew.bat
```

## Getting Started

### Prerequisites

- **JDK 17** (configured via `jvmToolchain(17)`)
- **Android SDK** with `compileSdk = 36` and `minSdk = 26`
- **Gradle Wrapper** (included: `gradlew` / `gradlew.bat`, Gradle `9.1.0`)

### Build, Test & Install

```bash
git clone https://github.com/ayushdubeyji/rover_fleet_app.git
cd rover_fleet_app

# Run local unit tests
./gradlew testDebugUnitTest

# Build debug APK
./gradlew assembleDebug

# Install onto a connected Android device via ADB
./gradlew installDebug
```

> **Windows PowerShell**: use `.\gradlew.bat testDebugUnitTest` and `.\gradlew.bat assembleDebug`.

### Configuration (No `.env` Required)

This app does not use `.env` files or API keys. Endpoint hosts, ports, VR axis inversions, and demo mode are persisted locally in Android `SharedPreferences` (`aether_rover_prefs`) and can be edited live in the **Tune & Link** tab or populated automatically via LAN discovery.

## Pinout / API / Configuration Reference

### Network Endpoints & Protocols

| Service | Default Host & Port | Protocol / Path | Purpose |
| --- | --- | --- | --- |
| **Rover 2WD Hub** | `192.168.0.106:8080` | `ws://<host>:8080/ws` | Telemetry (`telemetry`, `scene_3d`, `map`) & commands (`manual_drive`, `semi_auto_drive`, `set_mode`, `nav_goal`, `tuning`, `estop`, `clear_estop`, `switch_runtime`) |
| **Rover 2WD Health** | `192.168.0.106:8080` | `GET /api/health` | Link health check & subnet scan probe (`ok`, `runtime_mode`) |
| **LAN Discovery** | `255.255.255.255:14552` | UDP broadcast `"ROVER2WD_DISCOVER"` | Discovers `rover2wd_dashboard` (`http_port`, `vio_port`, `rover_ip`, `rover_connected`) |
| **Mecanum Pro WS** | `192.168.0.111:8090` | `ws://<host>:8090/ws/telemetry` | Holonomic telemetry (`wheel_speeds`, ToF, radar, DOA, `pi_cam`) & `control` / `set_mode` / `pan_tilt` commands |
| **Mecanum Pro HTTP** | `192.168.0.111:8090` | `GET /api/telemetry`, `/api/pi_cam/snapshot`, `/api/pi_cam/resolution?res=...` | Health check, live camera frame polling, Pi Cam resolution switching |
| **VIO & Map Hub WS** | `localhost:8443` | `ws://<host>:8443/ws/ui` | Shared `state`, `map` occupancy grid, `export_result` |
| **VIO & Map Hub HTTP** | `localhost:8443` (HTTPS `8444`) | `GET /api/health`, `POST /api/virtual_wall`, `/api/zero_home`, `/api/export`, `/api/reset_map` | Hub health, virtual wall add/erase, home origin zeroing, `.pgm`/`.ply` export, map reset |
| **Pi Camera** | `192.168.0.103:8081` | HTTP JPEG / MJPEG | Standalone camera endpoint override |

### Rover 2WD Mode IDs (`Rover2wdCodec`)

| Mode ID | Name | Notes |
| --- | --- | --- |
| `0` | `MANUAL` | Direct manual differential drive |
| `1` | `HIGH_SPEED_SCURVE` | High-speed S-curve mode (auto zero-drive guard active) |
| `2` | `SEMI_AUTO_ASSIST` | Sends `semi_auto_drive` commands |
| `3` | `ROS2_NAV` | ROS 2 navigation mode (auto zero-drive guard active) |
| `4` | `BENCH_TEST` | Bench test mode |
| `5` | `TABLE` | Table mode (auto zero-drive guard active) |
| `6` | `AUTO_MAP` | Autonomous mapping (auto zero-drive guard active) |
| `7` | `ANIMAL` | Animalistic mode (auto zero-drive guard active) |
| `255` | `ESTOP` | Emergency stop |

### `SharedPreferences` Keys (`aether_rover_prefs`)

| Key | Default | Description |
| --- | --- | --- |
| `r2_host` / `r2_port` / `r2_cam_url` | `192.168.0.106` / `8080` / `""` | Rover 2WD hub host, port, and optional camera URL |
| `mec_host` / `mec_port` | `192.168.0.111` / `8090` | Mecanum Pro backend host and port |
| `picam_host` / `picam_port` | `192.168.0.103` / `8081` | Pi Camera host and port |
| `vio_host` / `vio_http_port` / `vio_https_port` | `localhost` / `8443` / `8444` | VIO & Shared Map Hub host and HTTP/HTTPS ports |
| `demo_mode` | `false` | Enables offline simulated fleet telemetry |
| `vr_inv_pan` / `vr_inv_tilt` | `false` / `false` | Inverts VR head-tracking pan/tilt gimbal axes |

## Challenges Solved & Lessons Learned

- **Serving `.glb` & Three.js Modules Offline in Android WebView**: Loading local `file://` ES modules/assets in `WebView` triggers CORS and MIME-type failures. Mapping `https://appassets.androidplatform.net/assets/...` through `WebViewClient.shouldInterceptRequest` with explicit MIME types (`model/gltf-binary`, `application/javascript`, `text/html`) enables reliable offline 3D Digital Twin rendering.
- **Reliable LAN Connection Without Hardcoded IPs**: DHCP leases shift across reboots; pairing a `900 ms` UDP broadcast (`ROVER2WD_DISCOVER` on `:14552`) with a parallel `/24` subnet `/api/health` scan (`FleetLanDiscovery.scanSubnetForDashboard`) lets the app auto-promote from offline/demo state to live hardware on launch or foregrounding.
- **Preventing Idle Joystick Override During Autonomous Modes**: Continuously streaming zero-velocity manual frames over WebSocket would fight onboard planners (`ROS2_NAV`, `AUTO_MAP`, `ANIMAL`, `HIGH_SPEED_SCURVE`, `TABLE`). `RoverFleetViewModel.sendDriveCommand` suppresses zero-input packets whenever Rover 2WD is in an autonomous mode while still throttling active stick updates to `>= 48 ms`.

## Author

- Website: [https://ayushdubey.tech](https://ayushdubey.tech)
- GitHub: [https://github.com/ayushdubeyji](https://github.com/ayushdubeyji)
