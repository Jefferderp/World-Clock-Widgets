# World Clock Widgets

[Download the signed Android APK](https://github.com/Jefferderp/World-Clock-Widgets/releases/latest) · [Builds](https://github.com/Jefferderp/World-Clock-Widgets/actions/workflows/build.yml)

One time zone per transparent home-screen widget. Android 9 or newer. No network or location access, ads, analytics, foreground services or notifications.

1. Open **World Clock Widgets → Add widget**, or drag a clock from the launcher's widget picker.
2. Search by city, country, code or UTC offset (try `+05:45` or `+0545`). Results show the local time, relative day and difference from this phone, separately from UTC. Pick the zone and confirm. Repeat for other clocks.
3. Tap a clock to edit just that widget. Long-press to resize or remove it in your launcher.

The app lists your phone and every pinned clock with its local calendar date. Tap a row to edit that widget. Day labels stay inside the app: the launcher shows only the time, three-letter code and signed offset. In rare cases two calendar boundaries separate clocks, e.g. Pago Pago and Kiritimati when it is 10:30 UTC.

Open **Appearance** for 24-hour time (default) or 12-hour time with AM/PM, font and weight samples, and separate sizes for the time and the code/offset line. Slide both controls all the way left to **Auto** (default). Each clock fits its own launcher space, leaving room for the shadow and keeping the digits steady across minute changes. Launchers can add an outer margin. With a manual time size, Auto on the second control follows the time size. The old 32dp default becomes Auto on upgrade. Changes apply immediately to all clocks. Reset restores all defaults, including 24-hour time, with a brief Undo option. Tap the preview to check readability against white. The gradient and white test backgrounds never appear on the launcher.

**Appearance → Font** offers 12 choices. Try Google Sans Flex for a familiar Android look, Flex Rounded or Nunito for softer shapes, Outfit or Manrope for geometric numerals, DM Sans for a clean display face, or Space Grotesk and Exo 2 for more angular clocks. All eight additions include equal-width digits so the clock stays steady as minutes change. Long labels wrap and the grid adapts to your display and text size. Your original font selection is preserved on upgrade.

## Reading the offset

`JST  +1400` means *14 hours ahead of this phone*, not UTC+14. Both zones are evaluated at the same instant using the device's time-zone database. This handles daylight saving, different transition dates, fractional hours, and crossings of the international date line. The signed difference does not wrap at midnight. For example, Kiritimati is **+2400** relative to Honolulu even though both clock faces show the same hour.

Not every time zone has a three-letter abbreviation. When Android returns a numeric or longer label, the app uses a short regional or city code. You can override it with any three letters. Clear the field to return to automatic labels. Overrides do not affect timekeeping.

## Offline use

No connection is needed, even on first launch. Search, dates, offsets and daylight saving changes use Android’s clock and installed time-zone rules. All clock fonts ship in the APK. If a government changes a time-zone rule, keep Android’s time-zone data up to date; the app never downloads updates itself.

GitHub Actions checks the packaged release manifest before signing. Only boot, alarm and AndroidX’s private receiver permissions are allowed. A library adding Internet, network state, Wi-Fi or any other unapproved permission fails the build.

## How updates work

Sans Regular uses Android’s `TextClock` directly. No per-minute service or alarm. One non-waking alarm refreshes labels at offset transitions of either the phone or any widget. All styles refresh on time and zone changes, reboot, app updates and widget updates. The open dashboard, editor, preview and search results also refresh on Android time, date and time-zone broadcasts without discarding edits. A custom code stays fixed; clear it to follow seasonal changes.

Some launchers ignore embedded fonts. For other style combinations, the app draws transparent clock lettering and shares one non-waking RTC alarm across all widgets at the next minute boundary. Android can defer this while asleep or under battery restrictions. On Android 12/12L and devices without exact alarm access, the clock falls back to native text with the nearest system font; the time still ticks but Android may delay seasonal label changes.

## Typeface credits

The APK includes static Latin clock subsets of [Roboto](https://github.com/google/fonts/tree/main/ofl/roboto), [Roboto Condensed](https://github.com/google/fonts/tree/main/ofl/robotocondensed), [Roboto Serif](https://github.com/google/fonts/tree/main/ofl/robotoserif) and [Roboto Mono](https://github.com/google/fonts/tree/main/ofl/robotomono) at weights 300, 400, 500 and 700. Additional sources: [Google Sans Flex](https://github.com/google/fonts/tree/main/ofl/googlesansflex) (default and Flex Rounded at ROND 100, wdth 112), [Nunito](https://github.com/google/fonts/tree/main/ofl/nunito), [Outfit](https://github.com/google/fonts/tree/main/ofl/outfit), [Manrope](https://github.com/google/fonts/tree/main/ofl/manrope), [DM Sans](https://github.com/google/fonts/tree/main/ofl/dmsans) (opsz 32), [Space Grotesk](https://github.com/google/fonts/tree/main/ofl/spacegrotesk) and [Exo 2](https://github.com/google/fonts/tree/main/ofl/exo2). These clock subsets use tabular figures where available or center the digits in equal advances. Subsets use the internal family name Meridian; other scripts use Android fallback. Copyright notices and SIL Open Font Licenses are [included in the APK](app/src/main/assets/licenses).

## Build and verify

Use JDK 17, Android SDK 35 and build-tools 35.0.0:

```sh
./gradlew testDebugUnitTest lintDebug assembleDebug
python3 -B .github/audit_test.py
```

Release builds are minified. The Android workflow runs checks on pushes and pull requests. A matching `vX.Y.Z` tag builds and signs the release with GitHub Actions secrets and publishes the APK and `SHA256SUMS`. The expected certificate digest is in `.github/signer.sha256`. Verify the downloaded files in the same directory:

```sh
sha256sum -c SHA256SUMS
apksigner verify --print-certs WorldClockWidgets-*.apk
```

The scheduled workflow checks daily whether a 30-day audit is due, verifies the published release against the checksum and signing identity, and records successful checks only.
