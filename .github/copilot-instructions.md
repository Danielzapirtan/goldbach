# Repository status

This is a dependency-free static webpage. `index.html` contains the UI,
validation, and an inline Web Worker for exact Goldbach searches; the worker
checkpoints its input and next candidate in IndexedDB.

# Build, test, and lint

There is no build, test, or lint configuration. Open `index.html` in a modern
browser, or serve the repository root with `python3 -m http.server 8000` and
visit `http://localhost:8000`. There is no test runner or single-test command.

# Architecture

The single-page app keeps its presentation and input handling in the document.
It serializes a self-contained worker from `goldbachWorker()` so exhaustive
BigInt primality/search work does not run on the UI thread. The worker uses
IndexedDB for resumable checkpoints; searches use exact wheel-optimized trial
division and therefore trade runtime for deterministic primality results.

# Repository conventions

- Keep the page dependency-free and ensure all worker dependencies stay inside
  `goldbachWorker()`, since its source is serialized into a Blob.
- Preserve decimal-string handling at the UI/storage boundary; convert to
  `BigInt` only for arithmetic.
- Keep the search exhaustive and exact: a counterexample is reported only
  after every possible smaller prime candidate has been ruled out.
