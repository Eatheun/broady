# Broady

[![CI status](https://github.com/Eatheun/broady/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Eatheun/broady/actions/workflows/ci.yml) [![Latest release](https://img.shields.io/github/v/release/Eatheun/broady)](https://github.com/Eatheun/broady/releases) [![Licence: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE) [![Android 7.0 or newer](https://img.shields.io/badge/Android-7.0+-green.svg)](docs/UNITS.md)

[English](README.md) | [Bahasa Indonesia](README.id.md) | [Deutsch](README.de.md) | [Español](README.es.md) | **Français** | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Tiếng Việt](README.vi.md) | [Русский](README.ru.md) | [தமிழ்](README.ta.md) | [日本語](README.ja.md) | [简体中文](README.zh-CN.md)

Traduit par logiciel. Les améliorations sont les bienvenues.

Broady est un lanceur léger, gratuit et open source pour autoradios Android. Il remplace l’écran d’accueil par un seul tableau de bord : carte, heure, météo, vitesse, indications de l’appli de navigation, lecteur pour toutes les applis de musique et quatre raccourcis.

- Sans compte, sans publicité et sans suivi. Broady ne collecte rien.
- Nécessite Android 7.0 ou une version plus récente.
- Sept palettes de couleurs, de jour et de nuit, et trois dispositions pour l’écran d’accueil.

L’anglais est inclus dans l’appli. Les autres langues sont téléchargées une seule fois, quand on les choisit, puis fonctionnent sans Internet. On en change dans Paramètres, Langue.

![Écran d’accueil de jour en disposition Solid : en haut l’heure, la météo, le volume et la luminosité ; en dessous le compteur, le lecteur et quatre raccourcis en tuiles.](docs/screenshots/home-day.png)

## Captures d’écran

| | |
|---|---|
| ![Le même écran d’accueil de nuit, avec du texte clair sur noir.](docs/screenshots/home-night.png)<br>Écran d’accueil de nuit | ![Une indication de virage en haut à gauche : 300 m, tournez à gauche rue Example Street, avec une flèche vers la gauche ; heure d’arrivée et temps restant à côté du compteur.](docs/screenshots/turn.png)<br>Une indication de virage |
| ![La disposition Dock : compteur et lecteur à gauche, une carte ouverte à droite, une barre en bas avec les applis favorites.](docs/screenshots/layout-dock.png)<br>La disposition Dock | ![La disposition Column : une barre étroite à gauche, compteur et lecteur à côté, une carte ouverte à droite.](docs/screenshots/layout-column.png)<br>La disposition Column |
| ![La page Couleurs avec sept palettes.](docs/screenshots/colours.png)<br>Sept palettes | ![La page Paramètres avec thème, compteur, disposition, langue, taille du texte, moins de mouvement, contraste élevé, autorisations, couleurs et avancé.](docs/screenshots/settings.png)<br>Paramètres |

Images d’un émulateur Android 10, sans données de carte.

## Installation

1. Copier le fichier APK sur une clé USB. La page [Install](README.md#install) (en anglais) explique comment l’obtenir.
2. L’ouvrir sur l’autoradio avec un gestionnaire de fichiers, puis l’installer.
3. Au premier démarrage, choisir une langue et continuer avec la flèche.
4. Toucher les trois autorisations l’une après l’autre : Définir comme écran d’accueil, Localisation (GPS) et Accès aux notifications. Toucher ensuite Terminé.

## Avant de prendre la route

Voiture garée, vérifier que tout fonctionne encore : caméra de recul, appels Bluetooth, son, boutons au volant, navigation et bouton d’accueil. Ne pas utiliser l’écran en conduisant. L’utilisation se fait à vos propres risques.

## Confidentialité et annulation

- Quand la localisation est autorisée, la position va au service météo sur Internet. Il n’y a pas d’interrupteur séparé pour cela.
- Une source de cartes sur Internet reçoit aussi la position, si on en configure une.
- **Revenir au lanceur d’origine avant de désinstaller Broady.**
- Ce qui est envoyé et comment tout annuler : [Confidentialité](docs/PRIVACY.md) (en anglais) et [Annulation](docs/UNDO.md) (en anglais).

## Documents (en anglais)

- [Ce qu’il y a à l’écran d’accueil](docs/HOME_SCREEN.md)
- [Langues et accessibilité](docs/LANGUAGES.md)
- [Sur quelles autoradios Broady a été essayé](docs/UNITS.md)
- [Autorisations et pourquoi elles sont nécessaires](docs/PERMISSIONS.md)
- [Quelles données quittent l’appareil](docs/PRIVACY.md)
- [Ce que Broady change sur l’appareil et comment tout annuler](docs/UNDO.md)
- [Créer une tuile personnalisée](docs/CUSTOM_CARDS.md)
- [Couleurs et polices personnelles](docs/THEMING.md)
- [Une disposition personnelle](docs/LAYOUTS.md)
- [Tous les documents](README.md#documentation)

## En savoir plus

- [Description complète, autorisations et vie privée](README.md) (en anglais)
- [Signaler un problème](https://github.com/Eatheun/broady/issues)
- [Améliorer une traduction](CONTRIBUTING.md#languages-to-download) (en anglais)
- [MIT](LICENSE)
