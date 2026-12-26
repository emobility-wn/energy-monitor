# Energy Monitor

Native Android-App für einen Energiemonitor mit Jetpack Compose.

## Projektstatus

Diese Revision enthält die minimale Projektgrundlage mit Gradle, Android-App und Compose-Einstiegspunkt.

## Geplante Datenquellen

- SMARD / Bundesnetzagentur für deutsche Strommarktdaten
- Fraunhofer ISE Energy-Charts für Erzeugung, Verbrauch und Börsenpreise
- ENTSO-E für europäische Übertragungsnetzdaten

Die App soll Daten direkt von diesen Stellen abrufen. Webviews, externe CDNs, Tracking und Analyse-Dienste sind nicht vorgesehen.

## Build

Vorausgesetzt werden JDK 17 oder neuer und Android SDK 35.

```bash
./gradlew assembleDebug
```
