# Android capture spike

**Throwaway code. Never merge it.** It answers one question (issue #19): can the game be
captured with MediaProjection and covered by a floating panel on an emulator?

## Build

Needs JDK 17 in `JAVA_HOME` and the Android SDK with `platforms;android-35` and
`build-tools;35.0.0`. Set `ANDROID_HOME`, or write `local.properties` with
`sdk.dir=C:/Users/<you>/AppData/Local/Android/Sdk`.

    gradlew.bat assembleDebug

APK: `app/build/outputs/apk/debug/app-debug.apk`

## Use

Install it, open **HiLo Spike**, tap **Start capture**, grant the permissions and accept
the screen capture. The panel (300x300 px, `#FF00FF`) starts at the top left corner.

    adb shell am broadcast -p io.github.nuccig.hilo.spike -a io.github.nuccig.hilo.spike.CAPTURAR --es nome shot1
    adb pull /sdcard/Android/data/io.github.nuccig.hilo.spike/files/shot1.png <dir outside the repo>
    adb shell am broadcast -p io.github.nuccig.hilo.spike -a io.github.nuccig.hilo.spike.PAINEL --ei x 100 --ei y 800 --ez visivel true
    adb logcat -s HiloSpike

Start the capture only after the Google login: the APK must not capture during it.
Stop it with `adb shell am force-stop io.github.nuccig.hilo.spike`. A screen lock also ends
the projection (log line `projecao encerrada`); tap **Start capture** again.

The panel and the system bars are part of every frame. Before a capture that asks "is the
screen black?", hide the panel with `--ez visivel false`, or measure a region away from
the panel and the bars.

`nome` accepts `[A-Za-z0-9_-]+`. No frame is written without the `CAPTURAR` command.
The frame timestamp (`carimbo`) is in nanoseconds; a still screen keeps the same frame.
