# StudyVault 0.2.0 — Universal offline capture
Independent Android application inside the existing MedMate repository; no changes to MedMate app sources. Android 11+ (API 30). User-initiated capture only. No INTERNET permission, OCR, ML, third-party runtime libraries, root or ADB.

Enable Accessibility permission and the floating capture switch; open a supported app, scroll to the desired starting point, check images have loaded, then tap ↓. Tap ■ to stop. Auto crop uses visible scroll-node geometry, with configurable fallback margins. Captures are lossless PNG strips saved incrementally. PDF and ZIP exports use the Android file picker. PDF export streams full-resolution RGB images without lossy recompression. Tap an archived image strip to open pinch zoom. No success claim for interrupted or ambiguous captures.

## Limits / verification gates
Native screenshot API cannot capture protected content. Some custom UIs do not expose accurate scroll bounds; manual margins may be required. Auto scrolling is vertical only. No automatic image-load detection. No OCR or vector conversion. Same package/window and orientation required. A stopped session retains saved strips but does not promise completeness. PDF export uses a bounded-memory streaming writer; synthetic 100-page generation passed with a 24 MiB Java heap. The emulator fixture checks capture of a separate app, image continuity, and airplane-mode archive access. Interactive area selection and true pause/resume remain future improvements. Device compatibility and ChatGPT behavior still require manual testing. This commit is source only until CI and device tests pass. No signed release yet.

## Build
JDK 17, Gradle 8.9, Android SDK 35.
From studyvault: `bash tests/run.sh`; `gradle :app:assembleDebug :app:lintDebug`.
Check Android 13 Xiaomi Pad 5, portrait and landscape, ChatGPT, browser, messaging, PDF viewer, short/end-of-page and long captures, fixed headers, repeated content, app switching, screenshots blocked, low storage, rotation, memory and PDF export. No proprietary code copied.
References: Android AccessibilityService API, garregusev/android-scroll-capture, PGSSoft/scrollscreenshot, LongShot product listing. 

## 0.3.0 recovery and UI redesign
One-screen archives are explicitly partial. Uncertain overlap gets a delayed recapture and a shorter reverse gesture before switching to manual continuation in the same archive; no guessed seams. Tap + after manually scrolling; hold to finish. Hold idle bubble to select top/bottom boundaries, or enable selection before every capture. Dark/light adaptive library with thumbnails, permission status, partial labels, and long-press actions. This change requires fresh emulator and actual ChatGPT testing; no guarantee of universal scroll behavior.

### Additional acceptance coverage
Exact-row matching handles sparse low-contrast text without OCR, and rejects ambiguous repetitions. The emulator now runs both the original pixel pattern and a separate dark conversation-like fixture with text, images, whitespace and fixed app bars. This is a simulated conversation, not the official ChatGPT app. Both must reconstruct exactly before release consideration.

### Capture usability and tablet checks
Saved manual crop regions are keyed by application, orientation and display dimensions. Region selection supports four boundaries; settings offer reset and manual capture mode. Screenshot requests are serialized and stationary automatic scrolling tries alternate gesture lanes. Exact ambiguous row matches cannot fall through to approximate acceptance. Additional emulator coverage sets a 1600×2560, 280 dpi display and saves light/dark library screenshots. This simulates tablet dimensions; it is not a Xiaomi hardware test.

## 0.4 recovery and speed iteration
Default delay 550 ms, controlled 560 ms gesture, adaptive scroll distance. Focused application window excludes our overlay. A conservative center alignment tolerates edge scrollbars. If alignment still fails after retries, full original screens are retained and auto capture proceeds with a warning that overlap or gaps may remain. This is not equivalent to verified stitching. Exact fixture tests remain mandatory. No live ChatGPT device verification yet.

### Regression follow-up
A prior emulator run passed exact reconstruction for a pattern, a dark conversation-like fixture and a 1600×2560 tablet simulation. A later run failed before capture: diagnostics showed no enabled or bound accessibility service after clearing application data. The harness now preserves service state between scenarios, clears only test capture files, and checks service binding. Automatic gestures are more conservative to reduce overshoot; unverified raw-screen fallback remains clearly labelled and is not equivalent to an exact stitch. Actual ChatGPT and Xiaomi-device validation are still outstanding.

### Continuous lesson reader
The reader now uses a single scrollable document coordinate space with pinch/double-tap zoom, asynchronous strip decoding, a bounded bitmap cache and saved reading position. Archive cards are denser and show source app and storage size. Reader gestures and position restoration still require device verification.
