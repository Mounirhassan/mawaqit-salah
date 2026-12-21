# Mawaqit Salah 2.0 (مواقيت الصلاة)

A small Android prayer app. Everything is computed on the phone: there is **no
INTERNET permission** anywhere in the manifest.

**Download:** [mounirhassan.github.io/mawaqit-salah](https://mounirhassan.github.io/mawaqit-salah/) - the APK for version 2.0.0, Android 8.0 or newer, free, installed directly (not from Google Play).

This is the review build of version 2.0. It installs as its own app
(`app.mounir.mawaqit2`) so it can sit next to the released `app.mounir.prayer`
without touching it, and it starts with its own clean settings.

## What it does

- **Countdown first.** The main screen is the time left to the next prayer, with
  the prayer name and the city above it and today's five times below it. One
  button opens the settings.
- **Nine languages**: Arabic, English, French, Turkish, Persian, Urdu, Italian,
  Spanish, German. Arabic, Persian and Urdu switch the whole layout to
  right to left. The language changes without restarting the app.
- **Worldwide offline city list**: 70,212 cities (every place over 5,000 people
  in the GeoNames dump, capitals included), each with names in the app's
  languages, coordinates and its IANA time zone. Search works in Arabic, in
  Latin script, or by country name. The device position can be used instead.
- **Calculation methods**: Umm al-Qura, Egyptian General Authority of Survey,
  Muslim World League, ISNA, University of Islamic Sciences Karachi, Dubai,
  Kuwait, Qatar, Singapore, Diyanet Istanbul, Institute of Geophysics Tehran.
- **Asr madhhab**: Shafi'i / Maliki / Hanbali (shadow 1) or Hanafi (shadow 2).
- **Minute adjustments** per prayer, -60 to +60.
- **Ongoing notification** (on by default, low importance, silent): shows the next
  prayer and its clock time all day, and switches to a live countdown inside a
  window the user picks, one hour or thirty minutes before the prayer. It is the
  same service as 1.3, restarted after a reboot.
  The notification follows the app language: the service resolves the language on
  every render (a Service keeps the configuration it was born with), the channel
  name and description are recreated each time, and the screens send a refresh to
  the service when the language changes, so the shade redraws without a reinstall.

## Hijri month view

An optional screen (the calendar button on the main screen) lists the whole Hijri
month, one row per day: the Hijri day number, the weekday, the Gregorian date and
that day's five times for the chosen city and method. It does not touch the main
screen or the notification.

- Dates come from the Umm al-Qura calendar built into Android (ICU), with an
  adjustment of minus one, zero or plus one day for the local sighting.
- Month and weekday names come from CLDR for the nine languages, through the
  `calendar=islamic-umalqura` keyword.
- The whole month (29 or 30 days, 150 prayer times) is computed when the month is
  opened; it costs well under a millisecond of arithmetic, so nothing is cached
  and nothing is loaded lazily.

## Build

With Gradle (needs JDK 17 and the Android SDK 34):

    ./gradlew :app:assembleRelease

Without Gradle (aapt2 + javac + d8 + apksigner):

    ./build.sh <build-tools-dir> <android.jar> <jdk-home> [keystore] [alias]

Release signing is read from `keystore.properties`, which is not in this
repository (see `.gitignore`):

    storeFile=/absolute/path/to/your.jks
    storePassword=...
    keyAlias=...
    keyPassword=...

## Prayer time maths

`app/src/main/java/app/mounir/prayer/PrayerTimes.java` is a self contained
implementation of the standard PrayTimes formulation: solar declination and
equation of time, the noon transit, the sun angle times for Fajr, sunrise,
Maghrib and Isha, and the shadow based Asr. High latitudes fall back to the
angle based portion of the night, which is the rule the authorities publish for
those places.

The Istanbul method adds the temkin offsets Diyanet publishes (Dhuhr +5,
Asr +4, Maghrib +7 minutes).

`tools/VerifyTimes.java` prints the five times for a place, date and method so
the numbers can be checked against a published table:

    javac -d /tmp/vt app/src/main/java/app/mounir/prayer/PrayerTimes.java \
        app/src/main/java/app/mounir/prayer/CalculationMethod.java tools/VerifyTimes.java
    java -cp /tmp/vt VerifyTimes Africa/Cairo 30.0444 31.2357 2026 12 11 egypt

## Data

- City names, coordinates, population and time zones: GeoNames
  (cities5000, alternateNamesV2), CC BY 4.0.
- Country names: CLDR territory names, Unicode licence.
- `tools/build_cities.py` rebuilds `app/src/main/assets/cities.tsv.gz` and
  `countries.tsv.gz` from those dumps.
- `tools/build_strings.py` writes the nine `strings.xml` files.

## Headless runtime check

`tools/rtcheck/` runs the real activities and the notification service on the
Android framework (Robolectric, API 34) on the JVM, with no device and no
emulator: the city list loads, the main screen shows the next prayer in the
city's own time zone, the month view builds, the notification is posted and the
Urdu and Arabic layouts come out right to left. Run it after `./build.sh`:

    tools/rtcheck/run.sh <jdk17-home> <maven-home> <build-tools-dir> <android.jar>

It is a framework simulation, not a phone: no rendering, no system shade, no
alarms or boot, no GPS.

## Layout previews

`tools/preview/render.py` renders the real layout XML, colours and strings to
HTML for a quick look at the screens without a device. The images in
`assets/` come from that renderer; they are previews of the layouts,
not captures from a running phone.

## Licence

MIT, see LICENSE.
