# Session 3 Endurance Test Status

**Status:** **PENDING** (not yet run for the full 30-minute continuous duration during this interactive turn).

Completed in Session 3:
- Short multi-minute live streaming + 11-screenshot capture + Core kill/restart reconnection verified (`dropped: 0`, `reconnected: True`).
- Android v0.3.0 PSS measured at **51.0 MB** (`52,236 KB`, Java heap **4.8 MB**).
- Core v0.3.0 RSS measured at **18.9 MB** (`19,328 KB`, **0.6% CPU**).

To run the full 30-minute continuous soak test unattended:
```bash
./scripts/run-endurance-test.sh 30
```
Results will be written as CSV to `checkpoints/session-03/endurance/`.
