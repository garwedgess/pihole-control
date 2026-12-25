#!/bin/bash
# Creates and starts the test phone. Runs inside the emulator container, which is new every time; see limited.py.
set -e
devices=$HOME/.android/avd
api=${ANDROID_API:-35}
tag=${ANDROID_TAG:-google_apis}
mkdir -p "$devices/test.avd"
printf 'avd.ini.encoding=UTF-8\npath=%s/test.avd\npath.rel=avd/test.avd\ntarget=android-%s\n' "$devices" "$api" > "$devices/test.ini"
cat > "$devices/test.avd/config.ini" <<CONFIG
PlayStore.enabled=false
abi.type=x86_64
avd.ini.encoding=UTF-8
hw.cpu.arch=x86_64
hw.cpu.ncore=3
hw.ramSize=2048
hw.lcd.density=420
hw.lcd.width=1080
hw.lcd.height=2340
hw.keyboard=yes
hw.gpu.enabled=yes
hw.gpu.mode=swiftshader_indirect
image.sysdir.1=system-images/android-$api/$tag/x86_64/
tag.id=$tag
disk.dataPartition.size=4G
CONFIG
exec /opt/android-sdk/emulator/emulator -avd test -no-window -no-audio -no-boot-anim -no-snapshot \
    -gpu swiftshader_indirect -accel on
