# Energy Monitor

Native Android-App für den deutschen Stromnetz- und Börsenpreis-Monitor. Die Oberfläche basiert auf Kotlin und Jetpack Compose; Diagramme werden mit Compose Canvas gezeichnet.

## Funktionen

- Aktuelle Netzfrequenz mit Sollbereich, Verlauf, Primärregelleistung und RoCoF
- Verbrauch, Erneuerbaren-Anteil und CO₂-Intensität
- Strommix im Stil von stromnetz-live.de mit Leistung und prozentualen Anteilen
- 24-Stunden-Verlauf für Verbrauch, Wind und Solar mit aktuellen Legendenwerten
- Day-Ahead-Preise für heute und morgen, umschaltbar zwischen Viertelstunden und Stundenmitteln
- Negative Preise, farblich hinterlegtes günstigstes 3-Stunden-Fenster und weiß markierter aktueller Preisbalken
- Helles und dunkles Farbschema
- Manuelle Aktualisierung und automatische Aktualisierung alle 60 Sekunden im Vordergrund

## Datenquellen

Die App ruft ausschließlich HTTPS-JSON-Endpunkte von `stromnetz-live.de` ab:

- `https://stromnetz-live.de/api/live` für SMARD-Strommix, Last, Erzeugungsverlauf und Day-Ahead-Preise
- `https://stromnetz-live.de/api/freq` für Netzfrequenz und Netzphysik

Die Quelle weist die zugrunde liegenden Daten als BNetzA SMARD sowie ENTSO-E/Fraunhofer-ISE-Daten aus. Erzeugungs- und Lastdaten können verzögert sein. Börsenpreise sind netto und enthalten keine Steuern, Umlagen oder Netzentgelte.

Es werden keine Webviews, externen CDNs, Tracking- oder Analyse-Dienste verwendet. Standortdaten werden nicht abgefragt.

## Projektstruktur

- `data`: HTTPS-Zugriff, serialisierte API-Modelle, Mapping und Preisberechnung
- `ui`: ViewModel, Compose-Oberfläche, Theme und native Diagramme
- `test`: Unit-Tests für Preisfenster und API-Mapping

## Build und Tests

Vorausgesetzt werden JDK 17 oder neuer und Android SDK 35.

```bash
./gradlew testDebugUnitTest
./gradlew lintDebug
./gradlew assembleDebug
```

Die APK-Datei entsteht unter `app/build/outputs/apk/debug/app-debug.apk`.

## CI

`.github/workflows/android-ci.yml` führt bei Pull Requests, auf `main` und bei manuellen Starts die Unit-Tests, Android Lint und den Debug-Build mit JDK 17 und Android SDK 35 aus. Die Debug-APK wird als GitHub-Actions-Artefakt bereitgestellt.
