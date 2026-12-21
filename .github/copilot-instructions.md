# Repository status

This repository contains two clients for the same exact Goldbach search:
`index.html` is a dependency-free web page, and `android/` is a native Java
Android app. Both search in ascending candidate order, keep primality checks
off the UI thread, and persist resumable progress.

# Build, test, and lint

For Android, run `cd android && ./gradlew :app:assembleRelease` to build an
unsigned APK at `android/app/build/outputs/apk/release/app-release-unsigned.apk`.
Run unit tests with `cd android && ./gradlew :app:testDebugUnitTest`. Run one
test with `cd android && ./gradlew :app:testDebugUnitTest --tests com.danielzapirtan.goldbach.GoldbachSearchTest.findsSmallestPartitionForSix`.
The web page has no build or test runner; serve the repository root with
`python3 -m http.server 8000` and visit `http://localhost:8000`.

# Architecture

The web UI and inline serialized `goldbachWorker()` live in `index.html`; its
worker stores decimal-string checkpoints in IndexedDB. The native app uses
`MainActivity` for UI/lifecycle handling and `GoldbachSearch` for exact
`BigInteger` search. App-private atomic files persist its input and next
candidate. `GoldbachSearchTest` exercises the shared search guarantees in
Android local unit tests. Both implementations use wheel-optimized trial
division and trade runtime for deterministic primality results.

# Repository conventions

- Keep the web page dependency-free and ensure worker dependencies stay inside
  `goldbachWorker()`, since its source is serialized into a Blob.
- Preserve decimal-string handling at the UI/storage boundary; convert to
  `BigInt` or `BigInteger` only for arithmetic.
- Keep the search exhaustive and exact: a counterexample is reported only
  after every possible smaller prime candidate has been ruled out.
- Leave Android release signing unconfigured; `assembleRelease` must continue
  to produce an unsigned APK.
