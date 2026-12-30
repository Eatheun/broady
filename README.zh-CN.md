# Broady

[![CI status](https://github.com/Eatheun/broady/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Eatheun/broady/actions/workflows/ci.yml) [![Latest release](https://img.shields.io/github/v/release/Eatheun/broady)](https://github.com/Eatheun/broady/releases) [![Licence: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE) [![Android 7.0 or newer](https://img.shields.io/badge/Android-7.0+-green.svg)](docs/UNITS.md)

[English](README.md) | [Bahasa Indonesia](README.id.md) | [Deutsch](README.de.md) | [Español](README.es.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Tiếng Việt](README.vi.md) | [Русский](README.ru.md) | [தமிழ்](README.ta.md) | [日本語](README.ja.md) | **简体中文**

由软件翻译，欢迎改进。

Broady 是一款轻巧、免费、开源的 Android 车机桌面。它把主屏幕变成一个面板：地图、时钟、天气、车速、导航应用的转弯提示、适用于任何音乐应用的播放器，以及四个快捷方式。

- 没有账号，没有广告，没有数据分析。Broady 不收集任何信息。
- 需要 Android 7.0 或更高版本。
- 七套配色，日间和夜间都有，主屏幕有三种布局。

应用自带英语。其他语言在选择时下载一次，之后无需联网即可使用。可以在“设置”的“语言”中更改。

![白天的 Solid 布局主屏幕：顶部是时钟、天气、音量和亮度，下方是车速表、播放器和四个快捷方式卡片。](docs/screenshots/home-day.png)

## 截图

| | |
|---|---|
| ![同一主屏幕的夜间显示，黑色背景上是浅色文字。](docs/screenshots/home-night.png)<br>夜间的主屏幕 | ![左上角的转弯提示：300 m，左转至 Example Street，箭头指向左侧；车速表旁显示到达时间和剩余时间。](docs/screenshots/turn.png)<br>转弯提示 |
| ![Dock 布局：左侧是车速表和播放器，右侧是打开的地图，下方是收藏应用的栏。](docs/screenshots/layout-dock.png)<br>Dock 布局 | ![Column 布局：左侧是一条窄栏，旁边是车速表和播放器，右侧是打开的地图。](docs/screenshots/layout-column.png)<br>Column 布局 |
| ![颜色页面上的七套配色。](docs/screenshots/colours.png)<br>七套配色 | ![设置页面：主题、车速表、布局、语言、字体大小、减少动画、高对比度、权限、颜色和高级。](docs/screenshots/settings.png)<br>设置 |

图片来自 Android 10 模拟器，没有地图瓦片。

## 安装

1. 把 APK 文件复制到 U 盘。获取方法见 [Install](README.md#install)（英语）。
2. 在车机上用文件管理器打开该文件并安装。
3. 首次启动时选择一种语言，然后点按箭头继续。
4. 依次点按三项：“设为主屏幕”“位置信息（GPS）”和“通知使用权”。最后点按“完成”。

## 开车之前

请在停车时检查以下功能是否仍然正常：倒车影像、蓝牙通话、声音、方向盘按键、导航和主屏幕键。行车时请勿操作屏幕。使用风险由您自行承担。

## 隐私与撤销

- 一旦允许位置信息，位置就会发送到天气服务，没有单独的开关。
- 如果设置了互联网地图来源，它也会收到位置。
- **卸载 Broady 之前，请先切换回原厂主屏幕应用。**
- 发送了什么，以及如何撤销所有更改：[隐私](docs/PRIVACY.md)（英语）和 [撤销](docs/UNDO.md)（英语）。

## 文档（英语）

- [主屏幕上有什么](docs/HOME_SCREEN.md)
- [语言与无障碍](docs/LANGUAGES.md)
- [Broady 在哪些车机上试过](docs/UNITS.md)
- [权限及其原因](docs/PERMISSIONS.md)
- [哪些数据会离开设备](docs/PRIVACY.md)
- [Broady 在设备上做了哪些更改，以及如何撤销](docs/UNDO.md)
- [制作自定义卡片](docs/CUSTOM_CARDS.md)
- [自定义颜色和字体](docs/THEMING.md)
- [自定义布局](docs/LAYOUTS.md)
- [所有文档](README.md#documentation)

## 更多信息

- [完整说明、权限和隐私](README.md) (英语)
- [报告问题](https://github.com/Eatheun/broady/issues)
- [改进翻译](CONTRIBUTING.md#languages-to-download) (英语)
- [MIT](LICENSE)
