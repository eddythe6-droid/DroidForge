# apk-inspector

Android library for read-only inspection of APK files (minSdk 28).

- Copies a SAF URI to app-private temporary storage with a 512 MiB input limit.
- Calculates SHA-256 during the same bounded streaming copy.
- Reads ZIP metadata without extracting entries; checks entry count, size, compression ratio, duplicates, and unsafe paths.
- Detects AndroidManifest.xml, ordered multidex entries, and native .so libraries.
- Parses the binary Manifest through Android PackageManager and resolves the application label.
- Reports package, application label, version, min/target/compile SDK, permissions, activities, services, receivers, providers, DEX inventory, native libraries, and SHA-256.
- Supports cancellation and progress callbacks; always deletes its temporary file.
- JADX, Apktool, and Smali contracts are interfaces only; external engines are not included.

Call `ApkInspector(context).inspect(uri)` from an IO dispatcher. Binary Manifest parsing uses Android's package parser. compileSdkVersion is available only on Android 12 / API 31+.
