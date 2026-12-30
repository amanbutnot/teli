# Session 2 Test Results

## Automated Tests (Go Core)
`cd core && go test -race -v ./...`
- `TestParseDevicesAndSelectOnlyVivoUSB`: **PASS**
- `TestDefaultConfigIsValid`: **PASS**
- `TestValidateRejectsOverlapAndBadSchema`: **PASS**
- `TestHubHandshakePingActionAndDedup`: **PASS**
- `TestHubRejectsVersionMismatch`: **PASS**
- `TestEncodeDecodeRoundTrip`: **PASS**
- `TestDecodeRejectsMalformedAndBadVersion`: **PASS** (6 subtests)

## Physical Vivo 1609 Tests (`S8GYPJ6599999999`, Android 6.0 / API 23)
- APK signature verification (`apksigner`): **PASS** (v1 JAR = `true`, v2 = `true`).
- In-place install preserving data (`adb install -r`): **PASS**.
- Cold startup (`am start -W`): **PASS** (`496 ms` initial, `542 ms` post-rebuild).
- Friendly Mac hostname (`Aman’s Mac mini`): **PASS**.
- Live `config_sync` & `config_ack`: **PASS** (`rev 2, ok: true, applyMs: 11`).
- Invalid config rejection & rollback (`POST /api/config/send-invalid`): **PASS** (`{'revision': 99999, 'ok': False, 'error': 'Unsupported schemaVersion: 99', 'applied': False, 'rolledBack': True, 'applyMs': 0}`).
- Interactive slider drag (`input swipe 120 340 460 340`): **PASS** (moved to `83%`, did not trigger page swipe).
- Interactive rotary knob drag (`input swipe 690 480 690 320`): **PASS** (moved to `100%`, did not trigger page swipe).
- Persistence across `am force-stop` + reinstall: **PASS** (slider `83%` and knob `100%` restored from `ConfigStore`).
- True `720×1280` portrait layout (`orientationMode: "portrait"`): **PASS** (`10-portrait-system.png`).
- Two visually distinct themes (`expressive_dark`, `monochrome`): **PASS**.
- 16-transition theme+page memory stress test (optimized, no `saveLayerAlpha`): **PASS** (`33.6 MB → 40.4 MB` total PSS, `GL mtrack` `14.7 MB → 16.4 MB`, `slow: 0`).
- Existing test action (`dockpanel.test.ping_mac`): **PASS** (`OK: Mac mini (Mac16,10) received ping`).
- Unrelated `SM_S936B` wireless device: untouched throughout.

## Not Completed in Session 2 (Explicitly Noted)
- 30-minute continuous endurance test (deferred to dedicated stability window; 16-transition stress test completed).
- Physical finger long-press / haptic intensity calibration on desk stand (wired via `performHapticFeedback`, tested programmatically where possible).
- macOS Studio window screenshot skipped to avoid unrequested Screen Recording permission prompt.
