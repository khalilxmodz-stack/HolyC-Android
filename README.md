# HolyC Studio for Android

A lightweight dark-themed Android HolyC editor prototype with:
- Editable `.HC` source editor and basic syntax coloring.
- Open and save files through Android's document picker.
- Run button and integrated Output panel.
- An in-app educational interpreter for a small HolyC-like subset.
- Works on 32-bit and 64-bit Android devices (pure Kotlin app; no native ABI dependency).

## Important compatibility note

The current Run button executes the included **HolyC subset interpreter**. It supports a practical starter subset: `U0 Main()`, integer/floating variable declarations, assignments, arithmetic, comparisons, `if/else`, `while`, `for`, and string output such as `"Value: %d", value;`.

This is **not yet the original TempleOS HolyC compiler/runtime**. TempleOS-specific features such as pointers, structs, inline assembly, kernel services, and `Gr*` graphics calls are not implemented. Those require a real HolyC compiler/runtime or a TempleOS virtual machine integration.

## Build

Open this project in Android Studio, or use Gradle 8.9 with JDK 17 and Android SDK platform 35:

```sh
gradle testDebugUnitTest assembleDebug
```

The debug APK is created at `app/build/outputs/apk/debug/app-debug.apk`.

## Device target

Minimum Android 6.0 (API 23). The application is Kotlin/JVM and does not require a 64-bit CPU or native libraries.
