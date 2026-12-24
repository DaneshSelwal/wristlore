# Wristlore Lite

A standalone Android 14+ app for the CMF Watch Pro 2. Based on DaneshSelwal/wristlore at b49a8ec. The launcher entry is Wristlore Lite, package `io.github.daneshselwal.wristlorelite`. Nothing X and the original Wristlore remain separate. No background service, automatic health sync, voice controls, network permission or cloud account.

## Lite 1.7 gallery

Claude Sun 6 opens the gallery, followed by Nine, Fold and Hello. Each new face switches between day and night on the watch and displays live time, weekday, date, weather, temperature and steps. Each has fewer than 200 pictures and decodes less than 36,480 bytes per second for animation. These limits do not rule out watch restarts or lost daily counters.

Run `python tools/minimal_previews.py --lite` from the repository root with the same Python environment as the scene generator. It writes the three binaries, gallery thumbnails and animations directly into Lite assets, plus day and night images and animations under `wallpapers/minimal/`. Run `python tools/check_scenes.py` to validate the packaged inputs.

The app has four places: Faces, Photos, Report and Watch. Swipe the watch to change faces, or open the grid at the top right. Drag the sun around the watch, or tap it, to see the night scene; the app turns dark with it. Claude Sky (Nimbus) supports nine day and night weather previews. Choosing a preview never changes the watch forecast. The watch needs its own weather updates. The current WMO mapping does not generate wind code 21.

The colour circles recolor the main clock on Claude Sky, Codex, Gemini, agy, Alpine, Lagoon or Cosmos. Choose a color and save a copy before changing faces. The watch picker thumbnail and always-on display keep their original colors. Every edited copy has a new name, ID and checksums. Sharing a file does not install it. Pulse remains a seconds-only diagnostic.

See the [offline gallery](../wallpapers/index.html) and [binding audit](../docs/SUN_BINDINGS.md). Rebuild scene files on macOS with the project Python environment, Pillow, liblz4 and Avenir Next Condensed. Run `python tools/sun_scenes.py wallpapers` in the repository root. Copy the binaries and day PNGs to app/src/main/assets/faces and GIFs to app/src/main/assets/previews before running `python tools/check_scenes.py`. Keep the original Sun 6 assets intact.

## Nothing X photo mode

Under Photos, turn the sun for the day or night photo, then tap Save photo and open Nothing X. In the original app choose the watch, Dial gallery, Album dial and select the saved image in Pictures/Wristlore. Adjust the clock before syncing. Nothing X handles the transfer and may sync the photo to its own account. This is a still background, without watch-face animation. No pairing or Bluetooth access in Lite is needed for this route.

## Check a shared Bluetooth connection

While Nothing X is connected, open Watch and tap Check the Bluetooth link. Lite attaches to one connected Pro 2, discovers the command and data services and closes its own client. This succeeded on a paired phone with Nothing X 3.10.6 without interrupting the existing session. It does not authenticate or transfer a file.

Only if you have the current pairing key, finish syncing in Nothing X and use Watch, then I have the current key (or Pause Nothing X) to open App info and force stop Nothing X. This pauses other Nothing X features too. Keep Bluetooth enabled and the watch bound. Verify via Set up watch → Existing key or Check saved watch. Use Open Nothing X after the transfer or any failure and confirm sync resumes. The authenticated handoff has not been verified on this phone. Without the key, leave Nothing X running.

## Full .bin faces

Swipe to a face, or open the grid and tap Import a .bin file for a Pro 2 file (up to 4 MiB). Headers, lengths and checksums are verified. Those checks cannot prove a dial is stable on your firmware. Claude Sun 6 has previously been associated with restarts. Claude Sun 6 opens by default. Lite 1.4 adds Alpine, Lagoon, Cosmos and the diagnostic Pulse. Select an animated face to see its preview at one frame per second. Turning the sun changes the preview on the phone only. Pulse shows seconds only. All five are experimental and may restart the watch and erase the day’s counters. Opening the app does not initiate a transfer.

Open Watch, tap Set up watch and allow Nearby devices. For an already bound watch, use an existing matching pairing key if you have one. Enter it only on the phone. After successful authentication, Lite encrypts it with an Android Keystore key and saves it in private preferences excluded from backups. Reopen Lite and use Check saved watch to verify access. Keep the app installed and its data intact. The New watch option is only for an unbound watch already showing a setup QR. Do not unbind or reset a watch to use this app.

A valid watch key and a free Bluetooth data connection are separate requirements. Lite waits up to 15 seconds for an occupied connection to clear, then stops if still busy. It cannot ask Nothing X to yield the connection or import an arbitrary dial. After a transfer it closes its own client. It does not force-stop another app, set the time, change monitoring settings, fetch records, or delete faces. A free slot is required. Code 10 is not success.

## Health report

Allow Nothing X to write to Health Connect and complete its normal sync. Open Report, tap Choose what it can read and allow the desired categories. Pick a date range and tap Read my records, then save a text file or use Android Share to choose a recipient. The report is filtered to Nothing X as source and never requests GPS routes. Read permissions are independent of Bluetooth setup. Reports omit unavailable readings. Daily distance includes all activity. Sleep session lengths can include awake time. The original app's private database is not accessed.

## Build and checks

The screens are Jetpack Compose, on the design kit in `../design/src` that the main app shares. See the [design notes](../docs/REDESIGN.md).

Use JDK 17 and Android SDK 35. On this Mac run `./build.sh :app:assembleDebug :app:testDebugUnitTest :app:lintDebug`. The APK is in `app/build/outputs/apk/debug/`. The library code and face assets are adapted from the included Wristlore project under AGPL-3.0. See LICENSE.

### Release signing

Create a private, untracked `wristlore-lite/keystore.properties` with mode 600. Use Java properties syntax and an absolute store path or a path relative to the Lite project root.

```properties
storeFile=/absolute/path/to/release.jks
keyAlias=cmfcompanion
storePassword=PASTE_STORE_PASSWORD
keyPassword=PASTE_KEY_PASSWORD
```

The original companion configuration reused the store password for the key. Replace both placeholders locally. Debug signing stays independent. Compare the release certificate with the installed Lite certificate before updating a device. A different certificate prevents an in-place upgrade. Keep the installed app and its data intact.

The Lite release signing check runs on relevant pull requests or manual dispatch. It builds and verifies a release APK with a disposable key, then deletes the temporary signing inputs. It publishes nothing. Production credentials require separate validation.
