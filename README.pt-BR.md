# Broady

[![CI status](https://github.com/Eatheun/broady/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Eatheun/broady/actions/workflows/ci.yml) [![Latest release](https://img.shields.io/github/v/release/Eatheun/broady)](https://github.com/Eatheun/broady/releases) [![Licence: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE) [![Android 7.0 or newer](https://img.shields.io/badge/Android-7.0+-green.svg)](docs/UNITS.md)

[English](README.md) | [Bahasa Indonesia](README.id.md) | [Deutsch](README.de.md) | [Español](README.es.md) | [Français](README.fr.md) | [Italiano](README.it.md) | **Português (Brasil)** | [Tiếng Việt](README.vi.md) | [Русский](README.ru.md) | [தமிழ்](README.ta.md) | [日本語](README.ja.md) | [简体中文](README.zh-CN.md)

Traduzido com software. Melhorias são bem-vindas.

O Broady é um launcher leve, gratuito e de código aberto para centrais multimídia Android. Ele troca a tela inicial por um único painel: mapa, relógio, clima, velocidade, as conversões do app de navegação, um player para qualquer app de música e quatro atalhos.

- Sem conta, sem anúncios e sem análise de uso. O Broady não coleta nada.
- Precisa do Android 7.0 ou mais recente.
- Sete paletas de cores, para o dia e para a noite, e três layouts para a tela inicial.

O inglês já vem no app. Os outros idiomas são baixados uma única vez, quando escolhidos, e depois funcionam sem internet. Para trocar, abra Configurações, Idioma.

![Tela inicial de dia no layout Solid: em cima relógio, clima, volume e brilho; embaixo velocímetro, player e quatro atalhos como cards.](docs/screenshots/home-day.png)

## Capturas de tela

| | |
|---|---|
| ![A mesma tela inicial à noite, com texto claro sobre o preto.](docs/screenshots/home-night.png)<br>Início à noite | ![Uma instrução de conversão no canto superior esquerdo: 300 m, vire à esquerda na Example Street, com uma seta para a esquerda; horário de chegada e tempo restante ao lado do velocímetro.](docs/screenshots/turn.png)<br>Uma instrução de conversão |
| ![O layout Dock: velocímetro e player à esquerda, um mapa aberto à direita, uma barra embaixo com os apps favoritos.](docs/screenshots/layout-dock.png)<br>O layout Dock | ![O layout Column: uma barra estreita à esquerda, velocímetro e player ao lado, um mapa aberto à direita.](docs/screenshots/layout-column.png)<br>O layout Column |
| ![A página de cores com sete paletas.](docs/screenshots/colours.png)<br>Sete paletas | ![A página de Configurações com tema, velocímetro, layout, idioma, tamanho do texto, menos movimento, alto contraste, permissões, cores e avançado.](docs/screenshots/settings.png)<br>Configurações |

Imagens de um emulador do Android 10, sem dados de mapa.

## Instalação

1. Copie o arquivo APK para um pen drive. Em [Install](README.md#install) (em inglês) está como obtê-lo.
2. Abra o arquivo na central com um gerenciador de arquivos e instale.
3. Na primeira vez, escolha um idioma e siga com a seta.
4. Toque nas três permissões, uma depois da outra: Usar como tela inicial, Localização (GPS) e Acesso a notificações. Depois toque em Concluir.

## Antes de dirigir

Com o carro estacionado, confira se tudo continua funcionando: câmera de ré, chamadas por Bluetooth, som, botões do volante, navegação e botão Home. Não use a tela com o carro em movimento. O uso é por sua conta e risco.

## Privacidade e desfazer

- Quando a localização é autorizada, a posição vai para o serviço de clima na internet. Não há um interruptor separado para isso.
- Também uma fonte de mapas na internet recebe a posição, se uma for configurada.
- **Volte para a tela inicial original antes de desinstalar o Broady.**
- O que é enviado e como desfazer tudo: [Privacidade](docs/PRIVACY.md) (em inglês) e [Desfazer](docs/UNDO.md) (em inglês).

## Documentos (em inglês)

- [O que há na tela inicial](docs/HOME_SCREEN.md)
- [Idiomas e acessibilidade](docs/LANGUAGES.md)
- [Em quais centrais multimídia o Broady foi testado](docs/UNITS.md)
- [Permissões e por que são necessárias](docs/PERMISSIONS.md)
- [Quais dados saem do aparelho](docs/PRIVACY.md)
- [O que o Broady muda no aparelho e como desfazer tudo](docs/UNDO.md)
- [Criar um card personalizado](docs/CUSTOM_CARDS.md)
- [Cores e fontes próprias](docs/THEMING.md)
- [Um layout próprio](docs/LAYOUTS.md)
- [Todos os documentos](README.md#documentation)

## Mais

- [Descrição completa, permissões e privacidade](README.md) (em inglês)
- [Relatar um problema](https://github.com/Eatheun/broady/issues)
- [Melhorar uma tradução](CONTRIBUTING.md#languages-to-download) (em inglês)
- [MIT](LICENSE)
