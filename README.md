# OffRS Fix

A small app for Philips OLED TVs that show the panel refresh message after a power cut, although the TV was hardly used.

Tested on one TV: 55OLED807/12 with software TPM211EA_R.101.001.005.115 (Android TV 11). After two real power cuts in a row the refresh counter stayed at 1. Other models have not been tested. Root is not needed.

## Is this your problem?

The app only helps if all of these are true:

- The refresh message appears after the TV has lost mains power and then stood unused in standby.
- The log shows `No work over 30 days` after the TV boots:

  ```
  adb logcat -d | grep -E "isNoWorkOver30Days|No work over 30 days"
  ```

  Run this within a few minutes of the power coming back, without switching the TV on.

If the message appears after about 12 hours of viewing without a finished refresh, the TV is working as designed.

## What goes wrong

1. Without mains power the TV loses the time. It boots with the build date of its software.
2. The TV stores that date as its last work time (`persist.odm.tpv.sys.lastworktime`).
3. When network time arrives, the TV compares the two dates, decides that it was idle for over 30 days, and sets `persist.odm.tpv.sys.offrsjb_reason` to `over30days`. The flag stays until the screen is switched on.
4. If the flag is set when the TV turns its screen off during boot, the refresh counter (OffRS) is raised to 240 minutes, the level at which a refresh is due.
5. The TV skips that refresh, because the setting it checks first is not available yet at that point of the boot.
6. The counter then keeps growing in standby, by about 1.2 per minute on the tested TV. The message appears from 720.

A power cut does not always trigger this. It depends on whether the flag is set before or after the screen goes off. Two power cuts in a row without switching the TV on in between make it much more likely.

To check another TV model step by step, see [REPRODUCE.md](REPRODUCE.md). Reports about other models are welcome in the issues, including models that are not affected.

## What the app does

The app starts at boot and works for 6 minutes. The TV runs its 30-day check during the first 5 minutes.

- When the clock jumps by more than an hour, the app sets the stored last work time to the current time.
- If the `over30days` flag is set, the app sets it back to `normal`.

It writes these two properties through `SetPropertyService`, a service in the TV's own software that accepts requests from any app. A future TV update may close that service. The app would then stop helping, and the original problem would return.

The app has no screen, no internet permission and no access to your data. It does not turn off the panel refresh.

## Install

You need a computer with `adb`, and USB or network debugging enabled on the TV. Download `offrs-fix.apk` from the [latest release](https://github.com/vmihda/philips-offrs-fix/releases/latest).

```
adb connect TV_IP:5555
adb install offrs-fix.apk
adb shell am start -n local.offrsfix/.StartActivity
```

The last command is required once: Android does not start an app at boot until it has been opened. Wait at least 10 seconds before you restart the TV or cut its power.

## Check that it works

After the next boot, within a few minutes:

```
adb logcat -d | grep OffRSFix
```

After a power cut you should see `clock jumped by ... ms, correcting last work time`.

You can also test without a power cut. Put the TV in standby, then:

```
adb shell setprop persist.odm.tpv.sys.offrsjb_reason over30days
adb reboot
```

About a minute after the reboot, `adb shell getprop persist.odm.tpv.sys.offrsjb_reason` should return `normal`. Without the app it stays `over30days` and the counter is raised to 240.

## Remove

```
adb uninstall local.offrsfix
```

## Build

You need a JDK (11 or newer) and the Android SDK with build tools and one platform. Set `ANDROID_HOME` if the SDK is not in `~/Library/Android/sdk`.

```
./build.sh
```

The result is `build/offrs-fix.apk`, signed with a key that the script creates in `debug.keystore`. Keep that file: Android only accepts an update signed with the same key.

## Disclaimer

This is an unofficial project, not affiliated with Philips or TP Vision. Use it at your own risk.
