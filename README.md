# Stinger Cockpit Launcher

## Stinger version

This `stinger` branch is the Kia Stinger (2022, Gen5W) adaptation of the G70 Cockpit Launcher. `main` stays the untouched upstream G70 code so it can keep syncing with [nathanflippi-rgb/g70-cockpit-launcher](https://github.com/nathanflippi-rgb/g70-cockpit-launcher).

**What changed from the G70 version**

- New Android id `com.zubie.stingerhome` (sources moved to `src/com/zubie/stingerhome`) and NEMESIS id `zubie.stinger-cockpit-launcher`, so it installs next to the G70 build instead of replacing it. App name: **Stinger Cockpit**.
- Bluelink button and key action are now **Kia Connect**; G-force estimate uses the Stinger's 114.4 in wheelbase.
- Signed with the v1 SHA-1 scheme the KitKat head unit needs (`BUILDING.md`); signing keys are never committed.
- The artwork is still the upstream line art; no Kia logos were added.
- Not run on a car yet: dock targets, drive-mode numbers and climate taps are unverified on a Stinger.

**Install options** (park first; NEMESIS must already be installed)

1. **NEMESIS app package (recommended).** Build with `./build.sh` (or use a release zip), put `NEMESIS.data` and `packages/` on the root of a FAT32/exFAT stick and confirm in NEMESIS. Press Home and choose Stinger Cockpit, "Just once" first.
2. **HMG-API tile + star key, installed through NEMESIS.** With [HMG-API](https://github.com/Open-HMG/HMG-API) 1.1.0+ installed, the `hmgapi/` folder builds two mods and their NEMESIS packages: `stinger-cockpit-shortcut` (tile and star key for the app from option 1) and `stinger-cockpit` (bundles the app too; use instead of option 1, not with it). See [hmgapi/README.md](hmgapi/README.md).


A standalone **HOME** launcher for a **2022 Kia Stinger** Gen5W head unit (Android 4.4 / API 19, 1920×720). It is a fork of [G70 Cockpit Launcher](https://github.com/nathanflippi-rgb/g70-cockpit-launcher), retargeted for Stinger / Kia branding and a distinct application id so it can sit next to (and will not overwrite) the G70 package.

It is installed as its own NEMESIS package and does **not** depend on Gen5WLauncher or a theme pack.

Icons, wallpapers, the store favicon, and the cockpit look are the upstream project’s original line icons with a copper sport accent. No official Kia or Genesis trademark logos are used.

This has **not** been run on a Stinger yet. Stock app package names, climate commands, and drive-mode numbers are taken from shared Hyundai/Kia/Genesis Gen5W work (and the G70 tree). Confirm them on your car before relying on climate taps or treating gauge labels as exact.

## What's new in 1.2 (outside temp from DATC listeners, 12V BCM fallbacks)

- **Outside temp** on this Stinger firmware is not available from `DATCManager.getAmbientTempF/C` or `getDatcStatus`. Live `dumpsys com.hkmc.micom.datc` still shows `mAmbientTempC: 15.0` / `mAmbientTempF: 59.0`. Version 1.2 registers `DATCManager.addDATCListener` and `addTemperatureListener` (and an `IDATCListener` binder, same pattern as drive mode) so `DatcStatus.getAmbientTempF/C` and `onOuterTempChanged` can fill the reading. The older getters stay as fallbacks. Listeners are unregistered while `CarPower` is asleep and registered again on wake.
- **12V charge** still starts with `hscan.getBatSoc`. On this car that stayed invalid (`-1` / `255`) even after 4+ hours parked. If it is not 0–100, the app tries `BCM.getBatSoc_M` and `getBatSocSegment` when those are 0–100. `getSocStatus` is a flag on this Stinger (live value `0`) and is recorded only as a diagnostic, never as the charge percent. The miss reason also records `getBATSNSRState` / `getBATSNSRInvalid` / `getBATSNSRError`. The Cockpit strip shows charge as `%`.
- Live in-car test: outside temp is live via the DATC listener. 12V charge still waits for a 0–100 sensor or BCM percent; `getSocStatus` is not used as that percent.

## What's new in 1.1 (sleep after ignition off, 12V and outside temp diagnostics)

- **Sleeps after the car is switched off.** As the home app, Stinger Cockpit starts with the head unit and never closes. Before 1.1 its car poll ran 5 times a second, GPS stayed on, the Start page redrew 12.5 times a second, and climate, Bluetooth, now-playing and weather (an internet request every 30 s) kept polling, ignition off included. That can keep the head unit and the car's modules awake and drain the 12V battery. Now `CarPower` puts all of that to sleep when no car signal (speed, gear or odometer) has been readable for 60 s, when the screen is off and the car is not moving for 30 s, when no launcher screen is showing and the car is not moving for 2 min, or at system shutdown. While asleep, GPS updates are removed, climate, Bluetooth, media and weather polling stop, the redraw drops to once a second, and the car is read once every 10 s only to notice it waking up. Everything resumes when the car moves, a car signal returns, the screen comes on, or a launcher screen opens.
- The Start page redraw now runs only while its window is visible (it used to run from startup forever, with other apps in front too).
- **12V charge and outside temp diagnostics** (same as Stinger Gauges 0.11): a rejected battery-sensor value or a failing getter is recorded with the reason, and outside temp also tries `DATC.getAmbientTempC`. `hscan.getBatSoc` is the battery sensor's state of charge, which stays invalid after a battery disconnect until the sensor relearns during a long sleep of the car.
- **Not run on the car yet.** To confirm the battery-drain part, measure the parked current draw with a clamp meter on the battery negative cable, car locked for 30 min, with 1.0 installed and then with 1.1.

## What you get

- **Start** page: time-of-day greeting, clock, date, and swipeable cards (weather, connected phone, now playing, quick gauges, shortcuts).
- **Cockpit**, **Cabin & Body**, **Performance**, and **Custom** pages, including a 0–60 mph timer (HU speed, estimated) and a G-force estimate on Cockpit.
- A bottom dock on every home page:
  - **Phone** — stock Bluetooth phone app
  - **Media** — stock media-source / audio app
  - **All Apps** — the in-launcher app drawer (4×2 pages, plus other installed apps)
  - **NEMESIS** — NEMESIS Manager
- In-launcher hubs for Media, Phone, Navigation, Climate (live DATC; commands only on explicit taps), and Setup.
- **Stinger Gauges** opens `com.zubie.stingergauges` when that app is installed.
- **Stock Launcher** in Setup (and a long-press on the home pages) returns to the factory home.
- Setup also includes **Screen Layout** (themes including Auto day 7:00-19:00, accent colour, screen saver), **Button** mapping for the nav-bezel star, steering-wheel star, MODE, and up/down keys, **General** (software/system info and a Date & Time shortcut), and **Sound** (shortcut into the stock sound settings).

### Dock targets

These are the shared Gen5W `com.hkmc` / `com.daudio` component names from the upstream catalog. They are **unverified on a US 2022 Stinger**. If a target is missing, the app shows a toast and does not crash.

| Button | Component | Notes |
|---|---|---|
| Phone | `com.hkmc.bluetooth/com.android.contacts.DialtactsActivity` | Stock Bluetooth phone / dialer |
| Media | `com.hkmc.av.app.mediagate/com.hkmc.av.app.mediagate.MediaGateActivity` | Stock media-source gate (radio, USB, BT audio, projection). Falls back to `com.hkmc.av.app.radiona/.RadioMainActivity` if Media Gate is missing. |
| All Apps | in-launcher drawer | Does not leave the app |
| NEMESIS | `com.nemesis.manager/com.nemesis.manager.MainActivity` | NEMESIS Manager |

## Before you install

1. Park. Install and first-test only with the car parked.
2. On the head unit, open **Setup → General → SW Info** (or **SW Info/Update**). You need a **Gen5W** unit with **`S5W_M`** and, for NEMESIS, firmware **250818 or later**.
3. NEMESIS must already be installed.
4. USB stick formatted FAT32 or exFAT.

## Install (NEMESIS USB)

The NEMESIS package id is `zubie.stinger-cockpit-launcher`. The Android application id is `com.zubie.stingerhome`. The home screen label is **Stinger Cockpit**.

**From a USB stick:** unzip `Stinger-Cockpit-USB-1.2.zip` so `NEMESIS.data` is at the **root** of the stick and `packages/zubie.stinger-cockpit-launcher-1.2.zip` sits next to it. `NEMESIS.data` already has `type=install`. Park, ignition on, wait for the nav screen, plug in the stick, and confirm the install in NEMESIS.

**From NEMESIS Manager:** install the store zip `zubie.stinger-cockpit-launcher-1.2.zip` (USB package tab).

The APK declares `HOME` + `DEFAULT`. This unit has no `pm set-home-activity` (API 19). After install, press **Home** and choose **Stinger Cockpit**, then **Always**. The stock launcher stays installed.

## Uninstall

Uninstall the package from **NEMESIS Manager → My Packages → Stinger Cockpit Launcher → Uninstall**. The pre-uninstall hook starts the stock home (`com.android.launcher3/.view.Launcher`) first, then `pm uninstall`s this app. Android drops the preferred HOME entry with the package, so the unit returns to the factory launcher. You can also use Setup → Stock Launcher, or long-press the home screen, before uninstalling.

An *update* of the same package id and the same signer keeps the app in place and runs `pm install -r`, so your settings survive.

## Signing caveat

This build is signed with a **new local key** (`CN=Stinger Cockpit Launcher`). It cannot update the original G70 Cockpit app (`com.nathan.g70home` / `nathan.g70-cockpit-launcher`), and a later build signed with a different key cannot update this one. Uninstall first, then install with `type=install`.

## What to confirm on the car

- **SW Info** and screen size (this UI assumes the Gen5W **1920×720** wide unit).
- After install, press Home and set **Stinger Cockpit** / **Always**. Confirm **Setup → Stock Launcher** (or a long-press) returns to the factory home before you rely on it.
- **Phone**, **Media**, **Navigation**, **Setup** tiles, and **Connected Services**: do they open the right stock apps? On Kia the connected-services app may be Kia Connect / UVO rather than Genesis Connected Services; the code still uses the shared `BluelinkUvoMenu` component and the factory `BLUELINK_SHORTCUT` broadcast (shown as “Kia Connect”).
- **Drive mode** on the Cockpit page: Comfort / Eco / Sport should appear if the BCM listener works. Smart, Custom, and Sport+ are **not mapped yet** and may show as `MODE n` until you note the number while turning the knob (parked).
- **Climate** hub: readouts first. Only then try a single parked tap (fan or temp). These DATC writes were proven on other Gen5W units, not on this Stinger.
- If you have no electronically controlled suspension or no EV app, those tiles simply stay hidden or unused.

## Risks

- This replaces the **HOME** screen if you choose Always. The uninstall hook and Stock Launcher tile are the way back. Install only while parked.
- Climate buttons send real DATC / USM commands. They are tap-only, but the encodings are unverified on a Stinger.
- Vehicle data is read-only except those explicit climate/seat taps and the button-mapping writes (same ModeManager calls the stock Button settings use). Drive mode is **read** through a passive BCM listener; the app never calls `getDriveMode()` because that can pop the drive-mode OSD.
- NEMESIS is a root tool. This package is not a firmware flash, but you are responsible for how you use it.

## License

[GPL-3.0](LICENSE). See [NOTICE](NOTICE) for credits and third-party attributions. See [BUILDING.md](BUILDING.md) to build from source.

Upstream: https://github.com/nathanflippi-rgb/g70-cockpit-launcher
