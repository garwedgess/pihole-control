# Testing

Every command below that builds or runs something goes through `scripts/limited.py`
([resource limits](resource-limits.md)). On a machine without those limits, run `./gradlew` with the same arguments.

## Kinds of test

| Kind | Where | What it shows | Runs in CI |
|---|---|---|---|
| Unit and screen tests | `app/src/test` | Rules, view models, networking and storage on the JVM, and single screens drawn with Robolectric | Yes |
| App journeys | `app/src/test/.../journeys` | The real activities, navigation, view models and network code, with storage in memory and a fake Pi-hole on a local port | Yes, with the unit tests |
| Instrumented tests | `app/src/androidTest` | What needs Android itself: the Keystore, leaving the app from the first-connection screen, drawn content | No |
| Real Pi-hole journey | `journeys/RealPiHoleTest.kt` | That a real Pi-hole accepts what the app sends and returns what it reads | No |

```
scripts/limited.py gradle rawCoverageReport coverageVerification
scripts/limited.py gradle spotlessCheck detekt lintDebug
scripts/limited.py gradle :app:assembleDebug :app:assembleDebugAndroidTest
```

A journey runs code without checking much of what it draws. A line it covers is not thereby tested: check behaviour
in the test that is nearest to it, and keep journeys for what only shows when the parts are put together.

## Instrumented tests

Start the lab with an emulator, then install both APKs and run the tests. `adb` is inside the emulator's container, and
`~/.cache/pihole-control-dev/output` is `/output` there.

```
scripts/limited.py lab-up --emulator
cp ~/.cache/pihole-control-dev/workspace/app/build/outputs/apk/debug/*.apk ~/.cache/pihole-control-dev/output/app.apk
cp ~/.cache/pihole-control-dev/workspace/app/build/outputs/apk/androidTest/debug/*.apk ~/.cache/pihole-control-dev/output/test.apk

adb() { docker exec pihole-control-dev-emulator /opt/android-sdk/platform-tools/adb "$@"; }
adb install -r /output/app.apk
adb install -r /output/test.apk
adb shell pm clear eu.wedgess.piholecontrol
adb shell am instrument -w eu.wedgess.piholecontrol.test/androidx.test.runner.AndroidJUnitRunner

scripts/limited.py lab-down
```

`FirstRunTest` and `RealPiHoleTest` need an app without a connection, which is why its data is cleared first. Wait for
the emulator to finish starting before installing.

## The real Pi-hole journey

It adds and deletes an allow rule, a regex deny rule and a local DNS record through the app's screens, then deletes the
connection. It is skipped unless it is given a Pi-hole. **That must be a disposable one, never one in use.**

The lab's Pi-holes, `pihole-control-dev-a` and `-b`, start with a password of their own. Give one a throwaway
password and find its address:

```
docker exec pihole-control-dev-a pihole setpassword '<throwaway password>'
docker inspect -f '{{range .NetworkSettings.Networks}}{{.IPAddress}}{{end}}' pihole-control-dev-a

adb shell am instrument -w \
  -e class eu.wedgess.piholecontrol.journeys.RealPiHoleTest \
  -e piholeHost <address> -e piholePassword '<throwaway password>' \
  eu.wedgess.piholecontrol.test/androidx.test.runner.AndroidJUnitRunner
```

`-e piholePort` sets another port than 80. It has no HTTPS argument: certificate trust is covered by the JVM tests
against a recording TLS server.

## Adding a test for a new feature

1. Record the Pi-hole's response from the lab as a fixture, without real names or addresses, and teach
   `JourneyPiHole` or `ManagedPiHole` to answer with it. Test parsing, requests and errors against that.
2. Add a journey if the feature brings a screen or changes how screens connect.
3. If the feature writes to the Pi-hole, add the write and its undoing to `RealPiHoleTest`, or a test beside it that
   leaves the Pi-hole as it found it. A fake cannot show that Pi-hole accepts a request.

Two things to know when writing a test on a device:

- A dialog's text field stops accepting input while the request runs, but is still there and holds the same text as the
  row about to appear. Wait until the dialog itself is gone (`isDialog()`).
- Robolectric cannot type into a dialog's text fields. Such a flow is tested in the view model and the dialog's own
  test, or on a device.
