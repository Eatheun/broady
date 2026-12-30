# Broady

[![CI status](https://github.com/Eatheun/broady/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Eatheun/broady/actions/workflows/ci.yml) [![Latest release](https://img.shields.io/github/v/release/Eatheun/broady)](https://github.com/Eatheun/broady/releases) [![Licence: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE) [![Android 7.0 or newer](https://img.shields.io/badge/Android-7.0+-green.svg)](docs/UNITS.md)

[English](README.md) | [Bahasa Indonesia](README.id.md) | **Deutsch** | [Español](README.es.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Tiếng Việt](README.vi.md) | [Русский](README.ru.md) | [தமிழ்](README.ta.md) | [日本語](README.ja.md) | [简体中文](README.zh-CN.md)

Mit Software übersetzt. Verbesserungen sind willkommen.

Broady ist ein schlanker, kostenloser Launcher für Android-Autoradios, und sein Quellcode ist offen. Er ersetzt den Startbildschirm durch eine einzige Übersicht: Karte, Uhr, Wetter, Geschwindigkeit, die Abbiegehinweise der Navigations-App, ein Player für jede Musik-App und vier Verknüpfungen.

- Kein Konto, keine Werbung, keine Analyse. Broady sammelt nichts.
- Benötigt Android 7.0 oder neuer.
- Sieben Farbwelten, jeweils für Tag und Nacht, und drei Anordnungen für den Startbildschirm.

Englisch ist in der App enthalten. Jede andere Sprache wird einmal geladen, wenn sie ausgewählt wird, und funktioniert danach ohne Internet. Ändern lässt sie sich unter Einstellungen, Sprache.

![Startbildschirm bei Tag im Solid-Layout: oben Uhr, Wetter, Lautstärke und Helligkeit, darunter Tacho, Player und vier Verknüpfungen auf einer Karte.](docs/screenshots/home-day.png)

## Screenshots

| | |
|---|---|
| ![Der gleiche Startbildschirm bei Nacht, mit hellem Text auf Schwarz.](docs/screenshots/home-night.png)<br>Startbildschirm bei Nacht | ![Ein Abbiegehinweis oben links: 300 m, links abbiegen an der Beispielstraße, mit Pfeil nach links; Ankunftszeit und Restzeit neben dem Tacho.](docs/screenshots/turn.png)<br>Ein Abbiegehinweis |
| ![Das Dock-Layout: Tacho und Player links, offene Karte rechts, Leiste unten mit Lieblings-Apps.](docs/screenshots/layout-dock.png)<br>Das Dock-Layout | ![Das Column-Layout: schmale Leiste links, Tacho und Player daneben, offene Karte rechts.](docs/screenshots/layout-column.png)<br>Das Column-Layout |
| ![Die Farbseite mit sieben Farbwelten: Stein, Ton, Honig, Farn, See, Dämmerung und Kirsche.](docs/screenshots/colours.png)<br>Sieben Farbwelten | ![Die Seite Einstellungen mit Design, Tacho, Layout, Sprache, Schriftgröße, weniger Bewegung, hohem Kontrast, Berechtigungen, Farben und Erweitert.](docs/screenshots/settings.png)<br>Einstellungen |

Bilder aus einem Android-10-Emulator, ohne Kartendaten.

## Installation

1. Die APK-Datei auf einen USB-Stick kopieren. Woher sie kommt, steht unter [Install](README.md#install) (Englisch).
2. Die Datei am Autoradio mit einem Dateimanager öffnen und installieren.
3. Beim ersten Start eine Sprache auswählen und mit dem Pfeil weitergehen.
4. Die drei Freigaben nacheinander antippen: Als Startbildschirm festlegen, Standort (GPS) und Benachrichtigungszugriff. Dann Fertig antippen.

## Vor der Fahrt

Bei geparktem Auto prüfen, ob alles noch funktioniert: Rückfahrkamera, Telefonieren über Bluetooth, Ton, Lenkradtasten, Navigation und die Home-Taste. Den Bildschirm während der Fahrt nicht bedienen. Die Nutzung erfolgt auf eigene Gefahr.

## Datenschutz und Rückgängigmachen

- Nach der Freigabe des Standorts bekommt das Wetter die Position. Ein eigener Schalter dafür gibt es nicht.
- Eine Kartenquelle im Internet bekommt die Position ebenfalls, wenn eine eingestellt ist.
- **Vor der Deinstallation von Broady zum Launcher des Herstellers zurückwechseln.**
- Was gesendet wird und wie alles rückgängig gemacht wird: [Datenschutz](docs/PRIVACY.md) (Englisch) und [Rückgängigmachen](docs/UNDO.md) (Englisch).

## Dokumente

- [Was auf dem Startbildschirm ist](docs/HOME_SCREEN.md) (Englisch)
- [Sprachen und Barrierefreiheit](docs/LANGUAGES.md) (Englisch)
- [Auf welchen Autoradios es getestet wurde](docs/UNITS.md) (Englisch)
- [Berechtigungen und warum sie nötig sind](docs/PERMISSIONS.md) (Englisch)
- [Was das Gerät verlässt](docs/PRIVACY.md) (Englisch)
- [Was Broady ändert und wie es rückgängig gemacht wird](docs/UNDO.md) (Englisch)
- [Eine eigene Kachel erstellen](docs/CUSTOM_CARDS.md) (Englisch)
- [Eigene Farben und Schriften](docs/THEMING.md) (Englisch)
- [Ein eigenes Layout](docs/LAYOUTS.md) (Englisch)
- [Alle Dokumente](README.md#documentation) (Englisch)

## Mehr

- [Vollständige Beschreibung, Berechtigungen und Datenschutz](README.md) (Englisch)
- [Ein Problem melden](https://github.com/Eatheun/broady/issues)
- [Eine Übersetzung verbessern](CONTRIBUTING.md#languages-to-download) (Englisch)
- [MIT](LICENSE)
