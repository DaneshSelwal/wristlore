# Can Nothing X install Claude Sun 6?

On 15 December 2026 I checked Nothing X 3.10.6 (3100600) on the paired phone. The installed base and ARM64 split APK SHA-256 hashes matched the local copies. No supported entry point for a third-party watch face binary was found. The investigation used read-only queries and local code review. No watch transfer was attempted.

## How a face reaches Bluetooth

Paths below are relative to [the Flutter assembly](../reverse-engineering/flutter/blutter_out/asm/flutter_nothing_link/src/). I found two calls to AsyncTaskManager.addDialTask.

| Input | Code and result |
| --- | --- |
| Marketplace | page/device/watch/dial/watch_my_dial_details_page.dart lines 621–840 calls getDialFile, creates a WatchDialStartModel and queues the transfer. models/watch/dial/dial_model.dart reads fileUrl, fileSize and md5 from catalog data. |
| Download verification | provider/watch_dial_provider.dart lines 5979–6468 checks files against MD5 and includes download, retry and recheck paths. A different face cannot be assumed to pass as the selected catalog item. This check alone does not establish a digital signature requirement. |
| Custom | page/device/watch/dial/watch_custom_dial_page.dart lines 1175–1215 calls createCustomDialBin before queuing. provider/watch_dial_provider.dart from line 2675 decodes and resizes artwork and constructs a new face. This loses the original live face logic. |
| Transfer | base/utils/task/async_task_manager.dart lines 361–530 and 801–879 creates AsyncDialAction and calls NtBle.startDial. Both are internal to Nothing X. |

## Android integration checks

Android package resolution on the phone found no VIEW handler for application/octet-stream, application/x-binary, application/x-watchface or application/zip. SEND only matched ShareCustomActionActivity. The [manifest](../reverse-engineering/decompiled/resources/AndroidManifest.xml) marks it private. Its [implementation](../reverse-engineering/decompiled/sources/dev/fluttercommunity/plus/share/ShareCustomActionActivity.java) handles a share result ID. The exported DeviceControlService uses [DeviceServiceBinder](../reverse-engineering/decompiled/sources/com/nothing/os/device/DeviceServiceBinder.java) with PodsManager. I found no watch face import there.

[Nothing's Watch Pro 2 customization guide](https://support.nothing.tech/hc/en-us/articles/26185082389649-How-do-I-customize-the-watch-face) describes Album dial background and style selection. A supported solution would require a compatible catalog listing for Claude Sun 6 or an import interface from Nothing. Recheck the two call sites and Android handlers when upgrading Nothing X.
