# Energy Monitor

Native Android-App für den deutschen Stromnetz- und Börsenpreis-Monitor. Die Oberfläche basiert auf Kotlin und Jetpack Compose; Diagramme werden mit Compose Canvas gezeichnet.

## Funktionen

- Aktuelle Netzfrequenz mit Sollbereich, Verlauf, Primärregelleistung und RoCoF
- Verbrauch, Erneuerbaren-Anteil und CO₂-Intensität
- Strommix im Stil von stromnetz-live.de mit Leistung und prozentualen Anteilen
- 24-Stunden-Verlauf für Verbrauch, Wind und Solar mit aktuellen Legendenwerten
- Day-Ahead-Preise als Step-Area-Chart mit Heute-/Morgen-/2-Tage-Auswahl und dynamischer Y-Achse
- Automatischer 2-Tage-Wechsel von Gestern/Heute zu Heute/Morgen nach Veröffentlichung des Folgetags
- Umschaltung zwischen 15-Minuten-Werten und Stundenmitteln, Current-price-Kreis und aktueller Preislinie
- Negative Preise und eine separate Karte für das günstigste 3-Stunden-Fenster
- Helles und dunkles Farbschema
- Manuelle Aktualisierung und automatische Aktualisierung alle 60 Sekunden im Vordergrund

## Datenquellen

Die App ruft HTTPS-JSON-Endpunkte von `stromnetz-live.de` und `api.energy-charts.info` ab:

- `https://stromnetz-live.de/api/live` für SMARD-Strommix, Last, Erzeugungsverlauf und aktuelle Day-Ahead-Preise
- `https://stromnetz-live.de/api/freq` für Netzfrequenz und Netzphysik
- `https://api.energy-charts.info/price` für historische Day-Ahead-Preise des Vortags

Stromnetz Live weist die zugrunde liegenden Daten als BNetzA SMARD sowie ENTSO-E/Fraunhofer-ISE-Daten aus. Energy-Charts wird von Fraunhofer ISE bereitgestellt; die Preisdaten stammen aus BNetzA SMARD und stehen unter CC BY 4.0. Erzeugungs- und Lastdaten können verzögert sein. Börsenpreise sind netto und enthalten keine Steuern, Umlagen oder Netzentgelte.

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
