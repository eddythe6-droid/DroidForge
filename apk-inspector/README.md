# apk-inspector

Android library for read-only inspection of APK files (minSdk 28).

## Implemented

- Copies a SAF content URI to an app-private temporary file using a bounded stream (default maximum 512 MiB).
- Reads ZIP central-directory metadata without extracting entries.
- Enforces limits for entry count, per-entry and total uncompressed sizes, compression ratio, duplicate names, and unsafe paths.
- Detects AndroidManifest.xml and ordered classes.dex, classes2.dex, ... entries.
- Uses Android PackageManager.getPackageArchiveInfo to parse the compiled binary Manifest.
- Reports package name, version, min/target/compile SDK where exposed by the platform, requested permissions, activities, services, receivers, providers, and DEX inventory.
- Deletes the temporary copy in a finally block and never modifies the selected source.
- Exposes extension contracts for Java decompilation (JADX), Apktool decode/build, and Smali disassemble/assemble. These are interfaces only; no external engine is claimed as integrated.

## Entry point

Call ApkInspector(context).inspect(uri) from an IO dispatcher. Supply isCancelled and onProgress to observe cancellation and progress. Handle ApkInspectionException and inspect its typed error value.

## Important limits

- Binary Manifest decoding depends on Android's package parser and therefore requires Android runtime; it is not a JVM-only parser.
- compileSdkVersion is returned only on Android 12 / API 31 and newer; min and target SDK are read from ApplicationInfo.
- ZIP inventory is metadata-only. No APK entry is extracted.
- This module does not yet invoke JADX, Apktool, or Smali adapters.
- The Compose screen has intentionally not been modified. UI/ViewModel integration is a separate change.

## Tests

testDebugUnitTest runs ZIP archive tests and Robolectric tests for manifest metadata mapping.
