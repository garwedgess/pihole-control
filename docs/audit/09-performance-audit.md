# 9. Performance audit

Measured on an emulator with software graphics. Treat frame times as unreliable. No profile was taken on a real phone.

| Measure | Result | Reading |
|---|---|---|
| Cold start, release, 8 runs | 1060 to 2007 ms, median 1.38 s | Acceptable for an emulator |
| Logs fling | 58.9% janky, p50 38 ms, p90 150 ms | Not representative; repeat on a phone |
| Memory (PSS) | 82 MB | Fine |
| Network at 5 s interval | 0.8 requests/s | Fine |
| Network at interval 0 | 75.7 requests/s, 146% CPU | PHC-012 |
| After going to background | Polling stops within 8 s | Good |
| Release APK | 42.3 MB; 65 MB of uncompressed dex | PHC-038, 039 |
| Search "github.com" | 6 requests | PHC-024 |

## Where the APK size goes

| Part | Size |
|---|---|
| `libbarhopper_v3.so`, four ABIs | 20.2 MB |
| Dex, compressed | 19.4 MB |
| ML Kit models | 0.9 MB |
| Rest | about 1.8 MB |

Removing the unused camera and barcode libraries saves about half the APK before any shrinking.

## Other points from reading the code

- Full HTTP bodies are formatted and logged on every response, including large logs (PHC-003).
- `Timber.d` runs for each scroll event, and the padding change causes re-layout while scrolling (PHC-011).
- `runBlocking` holds an OkHttp thread during renewal (PHC-002).
- `UiText` with arguments never compares equal, so equal states are emitted again (PHC-051).

## Method for PA-6

1. Use a mid-range phone and the shrunk release build.
2. Macrobenchmark: cold start and Logs scrolling with 1,000 rows, 10 runs each.
3. Record APK size and permissions in CI.
4. Targets: cold start under 1 s, under 5% janky frames, APK under 15 MB.
5. Add a baseline profile only if it improves the median by more than 10%.
