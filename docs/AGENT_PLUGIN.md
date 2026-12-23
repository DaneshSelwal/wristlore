# Wristlore wallpapers and local agents

**Experimental. Custom faces may restart the watch and erase today's counters.**
Claude Sun 6 ran about 22 hours before a restart on 11 Dec 2026 at 07:40.
Sun 8 and Claude Lite also restarted the watch. The cause remains unknown.
A successful transfer says nothing about stability.

## Architecture and installation

Use the existing Everything X app on Android 13+. Open Watch → Device settings →
Wallpaper with the watch already connected. Pick a photo, review an agent image,
or choose Claude Sun 6. Check the round preview and confirm on the phone.
The gallery needs a free slot. No automatic deletion, retries or connection.
The app serializes transfers with WatchLink and uses the existing face checks,
chunk uploader and watch acknowledgement. The agent never speaks Bluetooth.

Use Python 3.12+, uv and Android SDK Platform Tools on PATH. Put only approved
JPEG or PNG files directly in ~/WristloreImages (create it first). Set
WRISTLORE_IMAGES to choose another dedicated directory. Preview returns an image
to the MCP client, which may share it with its model. Use trusted clients only.

From this checkout, choose one local launch method.

```sh
codex mcp add wristlore -- uv run --script "$PWD/wristlore/server.py"
claude --plugin-dir "$PWD/wristlore"
```

For other stdio clients use command uv with arguments run, --script and the
absolute path to wristlore/server.py. First launch needs Pillow available to uv.
The directory includes [OpenAI's portable plugin](https://developers.openai.com/plugins/build/plugins)
and a [Claude Code manifest](https://code.claude.com/docs/en/plugins/manifest-reference).
Restart the client and check tool discovery with pairing_guide.

* pairing_guide explains [wireless debugging](https://developer.android.com/tools/adb).
  Run adb pair IP:PAIR_PORT yourself in a private terminal. Enter the code at
  the prompt only. Never paste it into chat. Use the separate connection port.
* connect_phone accepts a private IPv4 address and port. list_phones lists
  transports. Select an explicit serial for phone_status (app and BLE state).
* validate_image and preview_wallpaper are local. send_wallpaper stages the
  center crop or chosen zoom and offsets. Keep Wallpaper open. Check
  wallpaper_result with the returned request ID. Only the phone can upload.

## Trust boundary

The plugin uses fixed argument lists and validates serials, endpoints, image
names and request IDs. No shell tool, input injection, pairing secrets, logs,
shared storage or arbitrary provider paths. The [Android content command](https://android.googlesource.com/platform/frameworks/base/+/refs/heads/main/cmds/content/src/com/android/commands/content/Content.java)
pipes exactly 466 × 466 RGB pixels into a write-only provider. Android requires
[DUMP](https://developer.android.com/reference/android/Manifest.permission#DUMP)
and the provider checks [Binder caller UID](https://developer.android.com/reference/android/os/Process#SHELL_UID)
even on call(). No URI grants. Only connection and transfer state leave the app.
A single in-memory request expires or disappears on process death. Approval
uses the displayed snapshot. Incoming data cannot press confirm or replace
that snapshot. No raw face files from MCP. Authorized adb itself is powerful,
especially with debug builds. A separate unrestricted terminal can bypass
plugin restrictions. Use a trusted workstation, restrict agent shell access,
then disable wireless debugging and forget the workstation.

## Formats and evidence

Photos use a fresh WFDL name and derived id, one 466 × 466 opaque cf4 RGB565
background, picker thumbnail and small hour/minute glyphs. No template, AOD,
seconds, animation or conditions. As in src/cmfwatch/watchface.py the image
blocks use raw LZ4, absolute offsets, two raw CRCs and matching header/footer.
The thumbnail is metadata. The time shown in previews is illustrative.

The original ClaudeSun.bin, PNG and tools/make_animated_face.py match 58932c5.
The parsed Sun 6 has 535 resources. Two 0x0F widgets select 60 pictures each.
Day/night conditions use 0x82 and 0x83 and sky tracks have 61 pictures each.
Active backgrounds 324 and 325 use full-screen cf5 alpha. The generator edits
a pre-existing layout with grouped widgets and AOD. The wf1 lineage is a
suspect from project history, and the binary alone cannot prove provenance.
The generator notes Sun Circle uses the same solar conditions and Prismatic
Time uses timed JPEG frames. Neither establishes that the seconds technique
or this combination is safe. Stock cf4/JPEG backgrounds differ from Sun 6.
The 272 KB, 166-picture failure rules out relying on small size for safety.
The two other reported restart delays were 19 seconds and six minutes.

## Verification and open questions

Offline tests cover stdio, rejected inputs, mocked adb, cropping, template
identity, face references, CRCs and approval state. Build testDebugUnitTest
and assembleDebug. Hardware requires separate approval for each connection
and install. Check third-party denial, truncated writes, cancel, stale result,
loss of link, full slots, progress, watch acknowledgement and existing calls,
notifications, weather, music and sync. Verify crop, time alignment and AOD.

First establish a stock baseline. With consent compare the static layout,
then matched Sun derivatives changing one factor per pair. Freeze seconds
first, then isolate solar conditions, then compare opaque backgrounds, then
the layout with identical visible content. Keep firmware, weather, activity,
AOD and observation window constant. Use fresh IDs, record battery, counters,
time transitions and uptime across sunrise, sunset and at least 24–48 hours
per trial. Stop on any restart. Do not intentionally reset or change time.
Open questions include which factor matters, how firmware handles absent
AOD and whether the watch accepts the new layout. No fix is established.

## Making a Sun variant

Use your own artwork. This offline template is pinned to the project's original
Sun 6 binary. It retains the suspected mechanisms and restart risk. Run from
the repository with Python lz4 (or system liblz4 and omit --with lz4).

```sh
uv run --with pillow --with lz4 python tools/sun_template.py exports/sun
# Edit the exported PNGs at their original dimensions, including both previews.
uv run --with pillow --with lz4 python tools/sun_template.py exports/sun --output exports/new.bin
```

Day and night character sequences each have 60 frames. Edit their matching
scene backgrounds too. Sun and moon each have 61 sky positions. The other
layers cover clouds, always-on art and picker previews. Recolour any of these
in a PNG editor. The tool accepts a subset of edited layers, preserves all
others, checks sizes, assigns a fresh name and id and refuses overwrite.
For manual review use Watch faces → Choose watch-face file on the phone.
The MCP route only accepts photos. It requires a strong biometric or device
credential after tapping Upload. The in-memory image expires after five minutes.
The photo tool accepts up to 16 MiB and 40 megapixels on macOS or Linux.

## Offline checks

```sh
uv run --frozen pytest
export WALLPAPER_FIXTURE="$(mktemp -d)/red.bin"
(cd android && ./gradlew --offline --rerun-tasks testDebugUnitTest assembleDebug)
uv run --frozen --with pillow python -m unittest discover -s wristlore
```
