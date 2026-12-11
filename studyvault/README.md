# StudyVault 0.2.0 — Universal offline capture
Independent Android application inside the existing MedMate repository; no changes to MedMate app sources. Android 11+ (API 30). User-initiated capture only. No INTERNET permission, OCR, ML, third-party runtime libraries, root or ADB.

Enable Accessibility permission and the floating capture switch; open a supported app, scroll to the desired starting point, check images have loaded, then tap ↓. Tap ■ to stop. Auto crop uses visible scroll-node geometry, with configurable fallback margins. Captures are lossless PNG strips saved incrementally. PDF and ZIP exports use the Android file picker. No success claim for interrupted or ambiguous captures.

## Limits / verification gates
Native screenshot API cannot capture protected content. Some custom UIs do not expose accurate scroll bounds; manual margins may be required. Auto scrolling is vertical only. No automatic image-load detection. No OCR or vector conversion. Same package/window and orientation required. A stopped session retains saved strips but does not promise completeness. PDF export uses PdfDocument and needs large-document memory testing. Reader zoom, interactive area selection, retry with smaller scroll distance and true pause/resume remain future improvements. This commit is source only until CI and device tests pass. No signed release yet.

## Build
JDK 17, Gradle 8.9, Android SDK 35.
From studyvault: `bash tests/run.sh`; `gradle :app:assembleDebug :app:lintDebug`.
Check Android 13 Xiaomi Pad 5, portrait and landscape, ChatGPT, browser, messaging, PDF viewer, short/end-of-page and long captures, fixed headers, repeated content, app switching, screenshots blocked, low storage, rotation, memory and PDF export. No proprietary code copied.
References: Android AccessibilityService API, garregusev/android-scroll-capture, PGSSoft/scrollscreenshot, LongShot product listing. 
