# Reproduce the OffRS counter defect on a Philips OLED TV

Checks whether a TV raises its panel refresh counter (OffRS) by itself after a power cut. No root and no power cut needed. Takes about 25 minutes. All steps were run on a 55OLED807/12, software TPM211EA_R.101.001.005.115. Cause and fix: [README.md](README.md).

## Before you start

- The computer and the TV are on the same network, and network debugging is enabled on the TV.
- Nobody uses the TV during the test. Step 2 restarts it.
- If the fix app is installed, it prevents the defect. Check: `adb shell pm list packages local.offrsfix`. To see the defect, remove the app first: `adb uninstall local.offrsfix`.

```
T=TV_IP:5555
P=persist.odm.tpv.sys.offrsjb_reason
adb connect $T        # accept the prompt on the TV the first time
```

## 1. Is the TV affected at all? (changes nothing)

```
adb -s $T shell getprop | grep -E "offrsjb|samjb|lastworktime"
adb -s $T shell dumpsys package org.droidtv.tv.tptvservice | grep -E "SetPropertyService|versionName"
```

No `offrsjb` properties: this TV does not have this mechanism, stop here. No `SetPropertyService`: the defect may exist, but the fix app cannot work.

Write down the software version and the current counter. With the TV on, the counter is in the log line `OledState=..., OffRS=<count>:<minutes>, JB=<count>:<minutes>`, written each time the screen goes on or off:

```
adb -s $T logcat -d -v time | grep -E "OledState=|getOFFRSTime" | tail -3
```

If OffRS is 240 or more, put the TV in standby and let it finish a refresh first (about 5 minutes on the tested TV).

## 2. Trigger the defect

```
adb -s $T shell input keyevent 223        # standby
sleep 6
adb -s $T shell setprop $P over30days
adb -s $T reboot
```

Set the flag after the screen is off. If it is set while the screen is on, switching the screen off raises the counter straight away.

About a minute after the reboot, reconnect and check:

```
adb connect $T
adb -s $T logcat -d -v time | grep -E "screen off: offrsjb|isEcoScreenOffMode|isOffRSJBTimeout|no offrsjb|OledState="
```

Affected TV: `screen off: offrsjb=over30days`, `isEcoScreenOffMode: -1`, `isOffRSJBTimeout: 240,...`, `no offrsjb`. The log buffer is small, so read it early.

## 3. Check the growth

Leave the TV dark for 13 minutes after the screen went off, then:

```
adb -s $T shell input keyevent 224        # screen on
sleep 9
adb -s $T logcat -d -v time | grep -E "OledState=|getOFFRSTime" | tail -3
```

Expected on an affected TV: about 240 + 1.2 x dark minutes. The tested TV showed 255.

Do not use `persist.odm.tpv.sys.samjbend` for this: in standby it repeats the value from the last time the screen went on or off.

## 4. Control

1. Put the TV in standby with `input keyevent 223`. The refresh runs and resets the counter. Wait for `OffRsStMgr: mon: end` in the log.
2. Confirm that `getprop $P` returns `normal`.
3. Reboot without setting the flag, wait 13 minutes and read the counter as in step 3.

Expected: no jump and no growth. The tested TV stayed at 0.

## 5. Optional: show that the clock causes the flag

Within 5 minutes after a reboot, with the TV in standby. Calculate the time on the computer, because the TV shell overflows on milliseconds.

```
adb -s $T shell cmd alarm set-time $(( ($(date +%s) + 3456000) * 1000 ))    # 40 days ahead
sleep 25
adb -s $T shell getprop $P                                                  # over30days
adb -s $T shell cmd alarm set-time $(( $(date +%s) * 1000 ))                # restore the clock
```

## Clean up

- `adb -s $T shell date` shows the correct time.
- `adb -s $T shell getprop $P` returns `normal`. If not: `adb -s $T shell setprop $P normal`.
- If the counter is 240 or more, put the TV in standby and do not interrupt the refresh.
- Install the fix app: [README.md](README.md). Wait 10 seconds after opening it before any restart.
