# Energy Monitor

Native Android-App für den deutschen Stromnetz- und Börsenpreis-Monitor. Die Oberfläche basiert auf Kotlin und Jetpack Compose; Diagramme werden mit Compose Canvas gezeichnet.

## Funktionen

- Aktuelle Netzfrequenz mit Sollbereich, Verlauf, Primärregelleistung und RoCoF
- Verbrauch, Erneuerbaren-Anteil und CO₂-Intensität
- Strommix im Stil von stromnetz-live.de mit Leistung und prozentualen Anteilen
- 24-Stunden-Verlauf für Verbrauch, Wind und Solar mit aktuellen Legendenwerten
- Wetterlage mit 24-Stunden-Vorhersage für Waiblingen, manuell eingegebene Koordinaten, per Ortssuche ermittelte Zielorte oder den aktuell ermittelten Standort, Wind in kn/km/h, Sonnenschein, Wettersymbolen und Temperaturen
- Day-Ahead-Preise als Step-Area-Chart mit Heute-/Morgen-/2-Tage-Auswahl, dynamischer Y-Achse und Netto/Brutto-Umschaltung
- Tagesauswahl für Heute und Morgen; die 2-Tage-Ansicht erscheint nur mit vollständigen Daten für Morgen
- Umschaltung zwischen 15-Minuten-Werten und Stundenmitteln, Current-price-Kreis und aktueller Preislinie
- Negative Preise und eine separate Karte für das günstigste 3-Stunden-Fenster mit Netto/Brutto-Umschaltung
- Wallbox Optimus mit vier günstigsten, nicht überlappenden 6-Stunden-Ladefenstern, Preis-Ranking und persistent gespeicherten, schaltbaren Fixkostenparametern
- Helles und dunkles Farbschema
- Manuelle Aktualisierung und automatische Aktualisierung alle 60 Sekunden im Vordergrund

## Datenquellen

Die App ruft HTTPS-JSON-Endpunkte von `stromnetz-live.de`, `api.energy-charts.info`, `api.brightsky.dev` und bei Bedarf `nominatim.openstreetmap.org` ab:

- `https://stromnetz-live.de/api/live` für SMARD-Strommix, Last, Erzeugungsverlauf und aktuelle Day-Ahead-Preise
- `https://stromnetz-live.de/api/freq` für Netzfrequenz und Netzphysik
- `https://api.energy-charts.info/price` für historische Day-Ahead-Preise des Vortags
- `https://api.brightsky.dev/weather` für die 24-Stunden-Wettervorhersage mit DWD-Daten
- `https://nominatim.openstreetmap.org/search` für die Koordinatensuche nach einem eingegebenen Ortsnamen
- `https://nominatim.openstreetmap.org/reverse` für die Ortsnamensauflösung, wenn Androids Geocoder keinen Namen liefert

Stromnetz Live weist die zugrunde liegenden Daten als BNetzA SMARD sowie ENTSO-E/Fraunhofer-ISE-Daten aus. Energy-Charts wird von Fraunhofer ISE bereitgestellt; die Preisdaten stammen aus BNetzA SMARD und stehen unter CC BY 4.0. Bright Sky stellt Wetterbeobachtungen und MOSMIX-Prognosen des Deutschen Wetterdienstes (DWD) bereit; es gelten die [DWD-Nutzungsbedingungen](https://www.dwd.de/DE/service/nutzungsbedingungen/nutzungsbedingungen_node.html). Die optionale Ortssuche und Ortsnamensauflösung über Nominatim verwendet Daten © OpenStreetMap-Mitwirkende, [ODbL 1.0](https://www.openstreetmap.org/copyright). Erzeugungs- und Lastdaten können verzögert sein. Börsenpreise sind netto und enthalten keine Steuern, Umlagen oder Netzentgelte.

Es werden keine Webviews, externen CDNs, Tracking- oder Analyse-Dienste verwendet. Der manuell eingestellte Wetterort, seine Koordinaten und die Windeinheit werden lokal auf dem Gerät gespeichert. Nur nach ausdrücklicher Auswahl von „Standort ermitteln“ fragt die App die Android-Position ab. Die Koordinaten werden an Bright Sky für die Wettervorhersage und – falls Androids Geocoder keinen Ortsnamen liefert – an Nominatim für die Ortsnamensauflösung übertragen. Bei „Koordinaten ermitteln“ wird der eingegebene Ortsname zur Suche an Nominatim gesendet. Es finden keine Hintergrund-Standortabfragen statt.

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
