# World Clock Widgets

[Download the signed Android APK](https://github.com/Jefferderp/World-Clock-Widgets/releases/latest) · [Builds](https://github.com/Jefferderp/World-Clock-Widgets/actions/workflows/build.yml)

One time zone per transparent home-screen widget. Android 9 or newer. No network or location access, ads, analytics, foreground services or notifications.

1. Open **World Clock Widgets → Add widget**, or drag a clock from the launcher's widget picker.
2. Search by city, country or time zone. Pick the zone and confirm. Repeat for other clocks.
3. Tap a clock to edit just that widget. Long-press to resize or remove it in your launcher.

In the app, choose 24-hour time (default) or 12-hour time with AM/PM, font, weight and size. Changes apply to all clocks. The clock shrinks to fit smaller cells. Android uses the closest available system font weight. Tap the preview to check readability against white. The gradient and white test backgrounds never appear on the launcher.

## Reading the offset

`JST  +1400` means *14 hours ahead of this phone*, not UTC+14. Both zones are evaluated at the same instant using the device's time-zone database. This handles daylight saving, different transition dates, fractional hours, and crossings of the international date line. The signed difference does not wrap at midnight. For example, Kiritimati is **+2400** relative to Honolulu even though both clock faces show the same hour.

Not every time zone has a three-letter abbreviation. When Android returns a numeric or longer label, the app uses a short regional or city code. You can override it with any three letters. Clear the field to return to automatic labels. Overrides do not affect timekeeping.

## How updates work

The launcher runs Android's `TextClock` directly. No per-minute service or alarm. The app refreshes labels on time and zone changes, reboot, app updates and widget updates. It schedules a single non-waking alarm at the next known offset transition of either the phone or a widget. If exact alarms are unavailable, Android can delay the label refresh; the clock continues ticking independently.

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
