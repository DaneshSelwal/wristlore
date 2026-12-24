# Wristlore redesign

Status: built on the `redesign` branch, waiting for approval. Not merged, not released.
Clickable preview: open [`docs/redesign/index.html`](redesign/index.html) in a browser.
Real screens: [`docs/redesign/README.md`](redesign/README.md).

## What was wrong

| Today | Effect |
|---|---|
| Lite is one long page: tabs inside tabs, 62 dp thumbnails, a 198 dp face inside a grey card | The faces, the reason to open the app, are the smallest thing on it |
| Everything sits in the same rounded grey card, with the same grey button | Nothing leads. Install, Import, Forget key and Open Nothing X look equal |
| Lite is always dark. The main app copies Nothing X: dot-matrix digits, red accent, serif titles | Neither looks like Wristlore, or like the other |
| Main app features hide behind "Device Settings", a list inside a tile grid | Alarms and weather are three taps away |
| Symbols come from text characters (☾ ♥ ⚙ ⏰) | They change shape and weight from phone to phone |
| Errors and progress appear as one line at the top of the page | Easy to miss during a two-minute upload |

## The idea: a window on a small world

Every Wristlore face is a tiny place: a desk on a hill, a whale over a reef, a train in the mountains.
Each has a day and a night.

**The watch is a window, and the world carries on past the glass.** The app has no colour scheme of its
own. Sky, land, ground, text and buttons come from the face in front of you. Swipe from Alpine to Lagoon
and the mountains sink into the sea.

**The magic is the sun.** A sun and a moon ride a thin wheel around the watch, like the day and night
wheel on a mechanical dial. Turn the sun below the horizon and night falls: the face changes to its night
scene, stars come out, and the whole app goes dark with it. That is the light and dark theme. There is no
separate switch to learn.

All the boldness is spent there. Everything below the horizon is plain, quiet and easy to read.

## Layout

```
 sky      Wristlore          3 of 18 ::      where you are
        ☀  .-----------.                     the wheel: drag or tap
         /               \                   the face, 71% of the width
  (      |     10:08     |      )            neighbours peek in
 ~~~~~~~~\               /~~~~~~~~           far and near land
 ground    '-----------'                     solid, no cards from here down
          Lagoon
          A whale and calf swim through the reef.
          [      Install on watch      ]
          faces   photos   report   watch
```

* Every screen has a sky and a ground. Main screens have a tall sky, sub-pages a short one with the title in it.
* Text is left aligned with 24 dp side margins. Only the number under the Health arc is centred.
* There are no cards. Groups are separated by space and a heading. Tinted fill means "you can press this".
* One filled button per screen. It says what happens: Install on watch, Set up watch, Read my records.

## Colour

Each face has a **world**: seven colours for day and seven for night. Values are in
[`design/src/Worlds.kt`](../design/src/Worlds.kt).

| Role | Use | Claude Sun day | Claude Sun night |
|---|---|---|---|
| top, low | sky, from top to horizon | `FFB98A` `FFE6CC` | `0A0E24` `2A2450` |
| far, near | two ridges of land | `F2B48F` `DF8E69` | `221F45` `191836` |
| ground | everything you read sits here | `FFF6EE` | `10112A` |
| ink | text and icons | `40211A` | `FFEFDD` |
| accent | the main button, progress, charts | `A93E19` | `FFA27A` |

Worked out from those: muted text (72% ink on ground), pressable fill (8.5% ink), hairlines (16% ink),
and black or white text on the accent. The sun is always `FFA733`, the sun drawn on the faces.

Every world passes 4.5:1 for ink, muted text, accent and button text, day and night. A unit test keeps it so.

Land has six shapes: hills, peaks, sea, roofs, clouds, flat. Each world names one.

When no face is known (nothing connected) the app uses the Fold world, a calm blue sea.

## Type

| Role | Face | Size |
|---|---|---|
| Names, titles, numbers | System condensed, heaviest weight | 68, 44, 38, 30, 22 sp |
| Everything else | System sans | 16, 14 sp; 13 sp only in the bottom bar and pickers |

The faces set their time in heavy condensed numerals. Using the same voice ties the app to the watch.
Both are system fonts, so nothing is downloaded and Lite keeps its no-internet promise. On a Mac the
preview shows Avenir Next Condensed; Android shows Roboto Condensed or the phone's own condensed font.

Sentence case everywhere. No capitals for labels, no monospace, no dot-matrix digits.

## Spacing and shape

* Steps of 4, 8, 14, 24, 30 dp. Rows are at least 58 dp, buttons 56 dp, everything pressable at least 48 dp.
* Circles belong to the watch and to things you choose. Buttons are full stadiums. Text fields use 16 dp corners.
* Sheets rise from the bottom, and their top edge is the curve of a horizon.

## Motion

| Moment | What moves | Time |
|---|---|---|
| Turn the sun | wheel, sky, stars, both face scenes, theme | follows the finger, then settles in 700 ms |
| Swipe a face | land and sky blend with the finger | follows the finger |
| Install | light runs around the rim of the watch with the real percentage | live |
| Waiting | a small sun circles a ring | 1.6 s a turn |
| Sheet | rises, no bounce | system default |

Nothing else moves by itself except the faces, at their real one frame per second.
With Android's "Remove animations" on, faces show as still pictures and every change is instant.

## Icons

One drawn set, 24 dp, 1.7 dp round strokes, stored as path data in
[`design/src/Icons.kt`](../design/src/Icons.kt). It replaces every text symbol.
An icon never stands alone except Back, Close and Move up, and those have spoken labels.

## Components

| Component | Notes |
|---|---|
| Stage | sky, wheel, land, watch. Kinds: gallery, single watch, arc, title strip |
| Lens | the watch: rim, crown, face. "Asleep" (grey, dim) when not connected |
| Rim ring | install progress in Lite, battery in the main app |
| Main button, quiet button, text button | one main button per screen |
| Row | icon in a circle, title, one line of help, arrow or small chart |
| Switch row | the whole row is the switch |
| Picker rail | round choices with labels: weather, clock colour |
| Segments | Day, Week, Month, Year; report dates |
| Note | warning icon with plain text. Used for the experimental warning |
| Sheet | confirmations and choices |

## Light and dark

Day is the light theme, night is the dark theme.

* **Lite** opens in the phone's own theme. Turning the sun changes it until the app closes.
* **Main app** keeps its saved choice: day, night, or follow the phone. The sun on the Watch tab changes that same setting.

## Screens: Wristlore Lite

Four places in a bottom bar: Faces, Photos, Report, Watch.

| Screen | Normal | Empty or not set up | Loading | Error |
|---|---|---|---|---|
| Faces | big live face, name, story, Install on watch; weather for Claude Sky; clock colour for seven faces | no key: the button reads Set up watch and opens Watch | light runs round the rim, "62% Sending Lagoon", button off | the reason in words under the name; the button stays so you can try again |
| All faces | grid of 18, plus Import a .bin file | | | bad file: "Choose a valid Pro 2 .bin file up to 4 MiB." |
| Imported file | dark glass, "No picture in this file", file name | | | |
| Install sheet | name, the full experimental warning, what will happen | | | |
| Photos | the still scene, one button, three steps for Nothing X | | "Saving artwork" | reason in words |
| Report | date choice, readings by day, share, save | what it reads, and one button | circling sun | reason, Read again, Open Nothing X |
| Watch | check the saved watch, Bluetooth check, pause Nothing X, forget key | what a key is for, Set up watch | circling sun with the step in words | reason in words |
| Set-up sheets | choose watch, existing key or new watch, enter key | none found: how to wake it | | "Invalid key format." |

## Screens: main app

Four places: Watch, Health, Faces, You. The old "Device Settings" list is gone. Its pages sit under plain
headings on the Watch tab, one tap away.

| Screen | Normal | Empty or not set up | Loading | Error or not connected |
|---|---|---|---|---|
| Watch | current face, battery round the rim, find, sync, report, every feature | three steps and Connect watch | circling sun and the step in words | face asleep, last seen, Sync now, the usual cause |
| Health | steps ride an arc across the sky; then heart, sleep, oxygen, stress with small charts; workout; week | "Your day appears here after the first sync." | same as Watch | last synced values stay |
| Heart, oxygen, stress | average, chart, highest and lowest, time in each zone | "No readings in this period." | | |
| Sleep | time asleep, stages, share of each stage, goal | "No sleep recorded in this period." | | |
| Activity, workouts | totals against goals, list, route, zones | how to record one | | |
| Faces | on your watch, wallpaper, ready to install, order | "The list arrives when the watch connects." | rim progress and percentage | reason in words |
| Wallpaper | crop with zoom and position in the lens | Claude Sun 6 | "Preparing" | reason in words; nothing sent |
| Set up | five permissions, each turns into a tick | | | help for "Restricted setting" |
| Settings pages | rows and switches under a short sky | "Connect the watch and tap Refresh to see this." | "Working" | status line in words |

## Accessibility

* 4.5:1 contrast or better for all text on the ground, tested for all worlds.
* Every control is at least 48 dp, has a role and a state, and is read as one item.
* The sun is a switch named "Night" for TalkBack. Swiping between faces also works with the All faces grid.
* Text scales with the phone's setting. Pages scroll, rows grow, and nothing has a fixed text height.
* Checked at 320 x 640 dp and at large text.
* Colour is never the only sign: zones and stages carry names and numbers, choices carry a filled shape.

## How it is built

* `design/src` holds the worlds, stage, icons and components once. Both apps compile the same files.
* The main app already used Jetpack Compose. Lite drew plain Android views from one file. It now uses Compose,
  with the same library versions as the main app, so both share one kit.
* Screens take plain state and callbacks. Work still goes through the same functions as before.

**Not changed:** face files and the scripts that make them, `ClockTemplate`, `Album`, the watch protocol,
Bluetooth, pairing, sync, database, Claude link, permissions, app ids and signing.

## Choices made along the way

1. Lite moved to Compose, for one shared design. Its download grows by a few megabytes.
2. System fonts, not a downloaded brand font. No new files, no network.
3. Fold's sea, not Claude Sun, is the "nothing known yet" world, so it never looks as if a face is installed.
4. The experimental warning stays on every affected face and in full in the install sheet. It is quieter, not hidden.
5. Lite's screenshot block stays on. CI pictures come from a debug-only page with sample values.
6. A new check-only workflow builds this branch. The existing Android workflow also replaces the public debug
   release, so it is not run here.
