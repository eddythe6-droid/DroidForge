# apk-inspector

Android library for read-only inspection of APK files (minSdk 28).

## Implemented

- Copies a SAF content URI to an app-private temporary file using a bounded stream (default maximum 512 MiB).
- Supports cancellation while copying and scanning the ZIP central directory.
- Reads ZIP metadata without extracting entries.
- Enforces limits for entry count, per-entry and total uncompressed sizes, a dedicated 16 MiB binary Manifest limit, compression ratio, individual/aggregate entry-name bytes, duplicate names, and unsafe paths.
- Retains only the entry count and DEX inventory, not every arbitrary ZIP path, to keep report memory bounded.
- Detects AndroidManifest.xml and standard multidex entries classes.dex, classes2.dex, classes3.dex, ...
- Uses Android PackageManager.getPackageArchiveInfo to parse the compiled binary Manifest.
- Reports package name, version, min/target/compile SDK where exposed by the platform, requested permissions, activities, services, receivers, providers, and DEX inventory.
- Includes a non-throwing inspectSafely(uri) API returning ApkInspectionResult.Success(report) or ApkInspectionResult.Failure(error, message) for UI/ViewModel consumers.
- Deletes the temporary copy in a finally block and never modifies the selected source.
- Exposes extension contracts for Java decompilation (JADX), Apktool decode/build, and Smali disassemble/assemble. These are interfaces only; no external engine is claimed as integrated.

## Entry points

Call ApkInspector(context).inspect(uri) from an IO dispatcher when exception-based flow is preferred. Call inspectSafely(uri) from UI/ViewModel code to receive a typed result without expected SAF, IO, ZIP, or Manifest failures escaping into the UI callback. Supply isCancelled and onProgress to observe cancellation and progress.

## Important limits

- Binary Manifest decoding depends on Android's package parser and therefore requires Android runtime; it is not a JVM-only parser.
- compileSdkVersion is returned only on Android 12 / API 31 and newer; min and target SDK use PackageManager's parsed ApplicationInfo values, with Android defaults normalized when absent.
- ZIP inventory is metadata-only. No APK entry is extracted.
- This module does not yet invoke JADX, Apktool, or Smali adapters.
- The Compose screen's layout has not been changed. The new result contract is exposed to the app/UI module; the existing MainActivity still needs to switch from its legacy ZIP-only helper to inspectSafely in a dedicated UI integration change.

## Tests

testDebugUnitTest uses plain JVM/JUnit tests (no Robolectric download) and covers ZIP multidex ordering, large entry inventories, path traversal, duplicate entries, entry count/name/size caps, binary Manifest size cap, compression ratio, cancellation, corrupt ZIP, manifest metadata mapping/defaults, all component kinds, provider read/write permissions, API 28 compile-SDK handling, and UI-safe success/failure results.
