# Building Stinger Cockpit Launcher

Target: Android 4.4 / API 19, 1920×720 landscape, signed with **v1 SHA-1** only (required by Gen5W KitKat). This differs from the upstream G70 script, which also enabled v2.

## Signing

Passwords and the keystore path come from the environment. They are never stored in this repository.

```sh
export STINGER_COCKPIT_KEYSTORE=/path/to/stinger-cockpit-launcher.jks
export STINGER_COCKPIT_KEY_ALIAS=stingercockpit
export STINGER_COCKPIT_STOREPASS='...'
export STINGER_COCKPIT_KEYPASS='...'
```

The keystore distinguished name used for this build is:

```
CN=Stinger Cockpit Launcher
```

This is a **new local key**, not the upstream G70 key. It cannot update a G70 Cockpit install (different application id and signer).

To create a new keystore (do this once, outside the repo, or under `private/`):

```sh
keytool -genkeypair -keystore "$STINGER_COCKPIT_KEYSTORE" -alias "$STINGER_COCKPIT_KEY_ALIAS" \
  -keyalg RSA -keysize 2048 -validity 10000 \
  -storepass "$STINGER_COCKPIT_STOREPASS" -keypass "$STINGER_COCKPIT_KEYPASS" \
  -dname "CN=Stinger Cockpit Launcher"
```

## Build

Requires an Android SDK `build-tools` with `aapt`, `d8`, `zipalign`, and `apksigner`, plus a JDK that can compile `-source 8 -target 8`, the API 19 `android.jar`, and the NEMESIS packager (`make_nemesis_package.py`).

```sh
./build.sh
```

Outputs (under `STINGER_COCKPIT_OUT`, default `/workspace/stinger-cockpit-launcher-out`):

- signed APK (`StingerCockpit-1.1.apk`)
- `zubie.stinger-cockpit-launcher-1.1.zip` (NEMESIS store package)
- USB installer zip `Stinger-Cockpit-USB-1.1.zip` (`NEMESIS.data` at the stick root, package under `packages/`)
