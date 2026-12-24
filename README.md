<img align="right" width="230" src="docs/demo/pagecurl-ios.gif" alt="The sample app curling pages on an iOS simulator at 60 fps">

# PageCurl for Compose Multiplatform

[![Maven Central](https://img.shields.io/maven-central/v/io.github.zeyad-37/pagecurl-cmp)](https://central.sonatype.com/artifact/io.github.zeyad-37/pagecurl-cmp)

Page curl (page turn) effect for **Compose Multiplatform**: Android and iOS from one Kotlin codebase.

This is a multiplatform fork of [oleksandrbalan/pagecurl](https://github.com/oleksandrbalan/pagecurl)
(Apache-2.0). The original library is Android-only; this fork moves all gesture, state and
curl-geometry code to `commonMain` and keeps only the page-edge shadow platform-specific
(`expect fun CacheDrawScope.prepareCurlPageShadow`): Android uses the original native blur
(`Paint.setShadowLayer`, with upstream's software-bitmap fallback below API 28); iOS uses a Skia blur `MaskFilter` with the same radius→sigma model, so shadow parameters render equivalently on both platforms.

I wrote up the port in
[Turning the Page: a Real Page Curl on iOS with Compose Multiplatform](https://medium.com/@zeyad.gasser/turning-the-page-a-real-page-curl-on-ios-with-compose-multiplatform-608ffd4acbdd):
what actually blocked a common-code version, how the shadow seam works, and how the
60 fps claim was verified on a real device.

## Motivation

Create an effect of turning pages, which can be used in book reader applications, custom
on-boarding screens or elsewhere, on both mobile platforms with identical behavior.

## Platforms

| Target | Status |
|---|---|
| Android (`minSdk 21`) | ✅ Same behavior as upstream, native blur shadow |
| iOS (`iosArm64`, `iosSimulatorArm64`) | ✅ Verified on device at a steady 60 fps |

## Demo

| Android | iOS |
|---|---|
| ![The sample app on an Android emulator: dragging pages forward and back with the curl following the finger](docs/demo/pagecurl-android.gif) | ![The sample app on an iOS simulator: the same drags, same Kotlin code, with the simulator's fps overlay reading 60](docs/demo/pagecurl-ios.gif) |

Both recordings show the sample app in this repo running the same `commonMain` composable.

## Usage

### Get a dependency

Available on [Maven Central](https://central.sonatype.com/artifact/io.github.zeyad-37/pagecurl-cmp):

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("io.github.zeyad-37:pagecurl-cmp:2.1.0")
        }
    }
}
```

> Note: the classes live in the `com.zeyadgasser.pagecurl` package (renamed from upstream's
> `eu.wewox.pagecurl` so both libraries can coexist on an Android classpath).

### Use in Compose

Provide a count of pages and content for each page, exactly like the upstream API:

```kotlin
@OptIn(ExperimentalPageCurlApi::class)
@Composable
fun Book(pages: List<String>) {
    PageCurl(count = pages.size) { index ->
        Text(pages[index])
    }
}
```

Drag from the right edge to turn a page forward, from the left edge to go back; taps on the
right / left half work too. Use `rememberPageCurlState()` to observe or drive the current page
programmatically, and `rememberPageCurlConfig()` to configure shadow color / alpha / radius /
offset, back-page color, and drag & tap interaction zones.

### Right-bound books

Set `bindingSide` on the config to bind the book on the right, as an Arabic or Hebrew book is (from 2.2.0).
The next page is then dragged from the left edge and the previous one from the right edge:

```kotlin
@OptIn(ExperimentalPageCurlApi::class)
@Composable
fun RightBoundBook(pages: List<String>, rightToLeft: Boolean) {
    val config = rememberPageCurlConfig()
    SideEffect {
        config.bindingSide =
            if (rightToLeft) PageCurlConfig.BindingSide.Right else PageCurlConfig.BindingSide.Left
    }

    PageCurl(count = pages.size, config = config) { index ->
        // With a right-bound book every page must be as wide as PageCurl.
        Text(pages[index], Modifier.fillMaxSize())
    }
}
```

The default is `Left`. The library does not read the layout direction, so pass it in if the book should follow it.
Page indices do not change: "next" is still the current page plus one.

The library mirrors its own defaults: drag and tap zones, the built-in `next()` / `prev()` animations, the curl
and the shadow (`shadowOffset.x` included). Values you pass explicitly are physical coordinates and are not
remapped, so mirror them yourself:

- drag and tap zones that differ from the library defaults (if either the forward or the backward zone differs,
  both are used as written);
- the `Edge` values inside a custom `next { }` or `prev { }` block;
- the positions given to `onCustomTap`.

## Samples

The `sample/` directory contains one shared demo UI (`sample/shared`, plain `commonMain`
Compose) consumed by both platform apps. It includes an on-screen FPS readout, which helps
when judging curl smoothness on a real device:

- **Android**: `./gradlew :sample:androidApp:installDebug`
- **iOS**: open `sample/iosApp/iosApp.xcodeproj` in Xcode and run. The project is generated
  from `project.yml` with [XcodeGen](https://github.com/yonaskolb/XcodeGen); the generated
  `.xcodeproj` is committed, so XcodeGen is only needed if you change `project.yml`.

The legacy Android-only `demo/` module from upstream has been removed; the multiplatform
sample replaces it.

## Snapshots

Every push to `cmp` publishes a snapshot of the next patch version (for example `2.1.1-SNAPSHOT`)
to the Central Portal snapshot repository, available within minutes. To consume one, add the
repository and point at the snapshot version:

```kotlin
repositories {
    maven("https://central.sonatype.com/repository/maven-snapshots/") {
        mavenContent { snapshotsOnly() }
    }
}
```

Snapshots are for pre-release integration testing; releases on Maven Central remain the way to
depend on this library.

## Developing against an app

When iterating on a fix inside an app that consumes this library, skip the publish cycle entirely
with a Gradle composite build. In the app's `settings.gradle.kts`:

```kotlin
if (providers.gradleProperty("pagecurl.dev").isPresent) {
    includeBuild(providers.gradleProperty("pagecurl.dev").get().ifEmpty { "../pagecurl" })
}
```

Then build the app with `-Ppagecurl.dev` (or `-Ppagecurl.dev=/path/to/pagecurl`): Gradle
substitutes the published `io.github.zeyad-37:pagecurl-cmp` with this source checkout, so edits
here show up in the app on the next build with no publishing involved. The flag keeps CI and
other machines on the released artifact.

## Versioning

Forked from upstream `v1.5.1`. This fork starts at `2.0.0` to signal the package rename and
the multiplatform conversion; it is not binary-compatible with `io.github.oleksandrbalan:pagecurl`.

## Credits

All of the curl mathematics, gesture handling and API design come from
[Oleksandr Balan](https://github.com/oleksandrbalan)'s excellent
[pagecurl](https://github.com/oleksandrbalan/pagecurl) library. This fork only ports it to
Compose Multiplatform.

## License

This project is licensed under the **[MIT License](LICENSE)** (Copyright © 2026 Zeyad Gasser).

It is a derivative work of [oleksandrbalan/pagecurl](https://github.com/oleksandrbalan/pagecurl)
(Copyright 2022 Oleksandr Balan, Apache License 2.0). Apache-2.0 §4 permits licensing a
derivative work as a whole under different terms, and its conditions are honored here: the upstream
license text is retained in [LICENSE-upstream-APACHE-2.0](LICENSE-upstream-APACHE-2.0), the
[NOTICE](NOTICE) file carries the attribution, and modified files carry change notices in their
headers.
