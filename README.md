# RLive — Mumbai Rail & Metro Companion

**RLive** is a free, ad-free native Android application built with **Kotlin**, **Jetpack Compose**, **MVVM + Clean Architecture**, **Room**, **DataStore**, **WorkManager**, **OkHttp**, and **MapLibre GL**.

- **Package:** `app.rlive.mumbai`
- **Minimum SDK:** Android 8.0 (API 26)
- **Target / Compile SDK:** Android 15 (API 35) — compatible with Android 17 / OriginOS 7 (Vivo V70 Elite V2548)
- **Languages:** English, Hindi (`hi`), Marathi (`mr`)
- **Pricing / Ads:** Free, zero ads, zero ad SDKs

## Implemented Features

1. **Full-Screen 3D Mumbai Local Train Environment**
   - Three theme-matched photorealistic 3D EMU train backdrops (`bg_train_light.webp`, `bg_train_dark.webp`, `bg_train_discord.webp`).
   - Scroll-linked parallax, 3D depth presets (`Subtle` / `Balanced` / `Cinematic`), optional ambient breathing motion, and GPU-friendly `Ambient Gradient` glow layer (`Soft` / `Balanced` / `Rich`).
   - Adaptive contrast scrims meeting WCAG 2.2 AA (`>= 4.5:1`) across all three themes without continuous full-screen Gaussian blur.

2. **Three Complete Themes (Persistent via DataStore)**
   - **Liquid Glass Light:** Pearl white & silver frosted-glass surfaces.
   - **Liquid Glass Dark:** Graphite obsidian (`#20252D`) & silver highlights.
   - **Discord Dark Glass:** Charcoal glass with Discord blurple (`#5865F2`) accent.

3. **Floating Pill Glass Bottom Navigation**
   - Centered `Home`, `Planner`, `Live`, and `Explore` tabs with spring-animated selection capsule, haptic feedback, 48dp+ touch targets, and gesture-navigation inset padding.

4. **Real Verified Mumbai Transit Dataset (Offline-First in Room)**
   - **193 verified stations** with real OpenStreetMap coordinates and English/Hindi/Marathi names.
   - **9 lines:** Western (`WR`), Central (`CR`), Harbour (`HR`), Trans-Harbour (`TH`), Port (`PL`), and Mumbai Metro Lines `1` (Blue), `2A` (Yellow), `7` (Red), and `3` (Aqua).
   - **17 verified interchange links** (rail-to-rail, rail-to-metro, metro-to-metro).
   - **3,255 official suburban PTT trips & 53,992 stop times** bundled in `app/src/main/assets/gtfs_compact.bin` (from `TracksideTransport/Mumbai-Suburban-Rail-GTFS`, feed version `msr-20261128.6`).

5. **Functional A-to-B Journey Planner & Official Fare Estimates**
   - Multi-line Dijkstra routing returning fastest, fewest-transfer, and metro-friendly options.
   - Station search (name, Hindi, Marathi, or station code), station swap, AC-only filter, saved journeys, and recent searches.
   - Distance-based fare estimates implementing Railway Board CC 24/2025 basic slabs, CC 77/2012 MUTP surcharge, 5% GST (1st/AC), and official rounding rules.

6. **Honest Hybrid Live Status**
   - Explicit badges: `Verified Live`, `Estimated`, `Timetable Based`, `Data Unavailable` with source & timestamp.
   - Passenger device GPS/GNSS positioning (explicitly labeled as your device, not automatically a train) + OS-limited `CellInfo` disclosure.
   - Local voluntary crowd observation reports stored in Room.

7. **Maps & Offline Schematic**
   - MapLibre GL SDK with free OpenFreeMap (`positron` / `dark`) vector tiles, line polylines, station markers, route highlights, user GPS dot, and OpenStreetMap attribution.
   - Built-in **Offline Geo Schematic** pan/zoom canvas rendered directly from real OSM station coordinates when offline.

8. **Original RLive Branding**
   - Adaptive launcher icon, Android 13+ monochrome themed icon, splash screen (`androidx.core:core-splashscreen`), and matching notification icon.

## Unavailable or Unverified Live Data Integrations

- **No open public real-time train GPS API** is currently published by Central Railway, Western Railway, MMOPL (Metro 1), MMMOCL (Metro 2A/7), or MMRCL (Metro 3).
- RLive intentionally **never fabricates live train positions** or scrapes private/unofficial apps.
- Live Metro per-minute timetables are not included in open GTFS; Metro lines display reference operating windows and typical headways (`Estimated`).
- Navi Mumbai CIDCO surcharge rules are noted as excluded from slab estimates where official current tables were unavailable.
- Crowdsourced observations are stored locally on-device until an authorized backend is connected.

## Build Instructions

1. Open `/home/antigravity/RLive` in **Android Studio Ladybug+** (JDK 17+ / 21, Android SDK 35).
2. Let Gradle sync using the included `gradle/libs.versions.toml` version catalog.
3. Build and test from CLI:
   ```bash
   gradle testDebugUnitTest assembleDebug
   ```
4. Output APK: `app/build/outputs/apk/debug/app-debug.apk`.
5. For a signed **release APK**, configure a keystore in Android Studio (**Build → Generate Signed Bundle / APK**) or add a `signingConfigs.release` block pointing to your local keystore outside source control.

## GitHub Repository Instructions

```bash
cd RLive
git init
git add .
git commit -m "Initial RLive Mumbai Rail & Metro Android app"
git branch -M main
git remote add origin https://github.com/<your-username>/<your-repo>.git
git push -u origin main
```

## Data Sources & Attributions

- **Suburban Timetables:** `TracksideTransport/Mumbai-Suburban-Rail-GTFS` (`msr-20261128.6`, community-maintained, unofficial), compiled from Western & Central Railway public time tables.
- **Coordinates & Maps:** © OpenStreetMap contributors (`ODbL 1.0`), MapLibre GL (`BSD-2-Clause`), OpenFreeMap.
- **Tariff Rules:** Ministry of Railways (Railway Board) CC 24/2025, CC 77/2012, CC 11/2022.
- **Line Colours & Reference Metadata:** Wikipedia contributors (`CC BY-SA 4.0`).
