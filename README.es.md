# Broady

[![CI status](https://github.com/Eatheun/broady/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Eatheun/broady/actions/workflows/ci.yml) [![Latest release](https://img.shields.io/github/v/release/Eatheun/broady)](https://github.com/Eatheun/broady/releases) [![Licence: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE) [![Android 7.0 or newer](https://img.shields.io/badge/Android-7.0+-green.svg)](docs/UNITS.md)

[English](README.md) | [Bahasa Indonesia](README.id.md) | [Deutsch](README.de.md) | **Español** | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Tiếng Việt](README.vi.md) | [Русский](README.ru.md) | [தமிழ்](README.ta.md) | [日本語](README.ja.md) | [简体中文](README.zh-CN.md)

Traducido con software. Las mejoras son bienvenidas.

Broady es un launcher ligero, gratuito y de código abierto para pantallas de coche con Android. Sustituye la pantalla de inicio por un solo panel: mapa, reloj, tiempo, velocidad, los giros de la app de navegación, un reproductor para cualquier app de música y cuatro accesos directos.

- Sin cuenta, sin anuncios y sin análisis. Broady no recopila nada.
- Necesita Android 7.0 o posterior.
- Siete paletas de colores, de día y de noche, y tres diseños para la pantalla de inicio.

El inglés viene en la app. Los demás idiomas se descargan una vez, al elegirlos, y después funcionan sin internet. Se cambia en Ajustes, Idioma.

![Pantalla de inicio de día en el diseño Solid: arriba el reloj, el tiempo, el volumen y el brillo; abajo el velocímetro, el reproductor y cuatro accesos directos como tarjetas.](docs/screenshots/home-day.png)

## Capturas de pantalla

| | |
|---|---|
| ![La misma pantalla de inicio de noche, con texto claro sobre negro.](docs/screenshots/home-night.png)<br>Inicio de noche | ![Una indicación de giro arriba a la izquierda: 300 m, gira a la izquierda en Example Street, con una flecha hacia la izquierda; hora de llegada y tiempo restante junto al velocímetro.](docs/screenshots/turn.png)<br>Una indicación de giro |
| ![El diseño Dock: velocímetro y reproductor a la izquierda, un mapa abierto a la derecha, una barra abajo con las apps favoritas.](docs/screenshots/layout-dock.png)<br>El diseño Dock | ![El diseño Column: una barra estrecha a la izquierda, velocímetro y reproductor junto a ella, un mapa abierto a la derecha.](docs/screenshots/layout-column.png)<br>El diseño Column |
| ![La página de colores con siete paletas.](docs/screenshots/colours.png)<br>Siete paletas | ![La página de Ajustes con tema, velocímetro, diseño, idioma, tamaño de texto, menos movimiento, alto contraste, permisos, colores y avanzado.](docs/screenshots/settings.png)<br>Ajustes |

Imágenes de un emulador de Android 10, sin datos de mapa.

## Instalación

1. Copia el archivo APK en una memoria USB. En [Install](README.md#install) (en inglés) se explica cómo obtenerlo.
2. Ábrelo en la pantalla del coche con un gestor de archivos e instálalo.
3. En el primer inicio, elige un idioma y sigue con la flecha.
4. Toca los tres permisos uno tras otro: Usar como pantalla de inicio, Ubicación (GPS) y Acceso a las notificaciones. Después toca Listo.

## Antes de conducir

Con el coche aparcado, comprueba que todo sigue funcionando: la cámara de marcha atrás, las llamadas por Bluetooth, el sonido, los botones del volante, la navegación y el botón de inicio. No uses la pantalla mientras conduces. El uso es bajo tu propia responsabilidad.

## Privacidad y deshacer

- Cuando se autoriza la ubicación, la posición va al servicio meteorológico en internet. No hay un interruptor aparte para eso.
- También una fuente de mapas en internet recibe la posición, si se configura una.
- **Vuelve a la pantalla de inicio original antes de desinstalar Broady.**
- Qué se envía y cómo deshacerlo todo: [Privacidad](docs/PRIVACY.md) (en inglés) y [Deshacer](docs/UNDO.md) (en inglés).

## Documentos (en inglés)

- [Lo que hay en la pantalla de inicio](docs/HOME_SCREEN.md)
- [Idiomas y accesibilidad](docs/LANGUAGES.md)
- [En qué pantallas de coche se probó Broady](docs/UNITS.md)
- [Permisos y por qué son necesarios](docs/PERMISSIONS.md)
- [Qué datos salen del dispositivo](docs/PRIVACY.md)
- [Qué cambia Broady en el dispositivo y cómo deshacerlo todo](docs/UNDO.md)
- [Crear una tarjeta propia](docs/CUSTOM_CARDS.md)
- [Colores y fuentes propios](docs/THEMING.md)
- [Un diseño propio](docs/LAYOUTS.md)
- [Todos los documentos](README.md#documentation)

## Más

- [Descripción completa, permisos y privacidad](README.md) (en inglés)
- [Informar de un problema](https://github.com/Eatheun/broady/issues)
- [Mejorar una traducción](CONTRIBUTING.md#languages-to-download) (en inglés)
- [MIT](LICENSE)
