# BR Seat Watcher

How the app works: `docs/ARCHITECTURE.md`.

## Routine
- Branch: `main` only. No feature branches or pull requests unless asked.
- After each change: test and build → update the phone → commit → push `main`.

## Test and build (on this Mac)
```bash
export JAVA_HOME="$(/usr/libexec/java_home)" ANDROID_HOME="$HOME/Library/Android/sdk"
./gradlew --parallel -PsideBySide=true :core:test :app:testDebugUnitTest :app:lintDebug :app:assembleDebug
```

## Update the phone (Pixel 7, Wi-Fi debugging)
```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```
- The app in use is **BR Seat Tickets** (`com.iqbal.seatwatcher.ticket`). `-PsideBySide=true` is what builds it; without the flag you get the old BR Seat Watcher (`com.iqbal.seatwatcher.debug`).
- Never uninstall an app on the phone without asking: it deletes the watches and the site login.
- Updates install in place only while `~/.android/debug.keystore` on this Mac stays the same. Never commit it.
- Before tapping through screens on the phone, check that it isn't being used.

## GitHub
- Every push to `main` also builds an APK and replaces the "latest" release. That APK is the old app's ID with a temporary key, so it can't update BR Seat Tickets.
