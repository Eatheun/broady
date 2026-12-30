# Broady

[![CI status](https://github.com/Eatheun/broady/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Eatheun/broady/actions/workflows/ci.yml) [![Latest release](https://img.shields.io/github/v/release/Eatheun/broady)](https://github.com/Eatheun/broady/releases) [![Licence: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE) [![Android 7.0 or newer](https://img.shields.io/badge/Android-7.0+-green.svg)](docs/UNITS.md)

[English](README.md) | [Bahasa Indonesia](README.id.md) | [Deutsch](README.de.md) | [Español](README.es.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | [Tiếng Việt](README.vi.md) | [Русский](README.ru.md) | [தமிழ்](README.ta.md) | **日本語** | [简体中文](README.zh-CN.md)

ソフトウェアで翻訳しています。改善のご提案を歓迎します。

Broady は、Android カーナビ向けの軽くて無料のオープンソースのランチャーです。ホーム画面を 1 つの画面にまとめます。地図、時計、天気、速度、ナビアプリの曲がり角の案内、どの音楽アプリでも使えるプレーヤー、4 つのショートカットが並びます。

- アカウント、広告、解析はありません。Broady は何も収集しません。
- Android 7.0 以降が必要です。
- 昼用と夜用の配色が 7 種類、ホーム画面のレイアウトが 3 種類あります。

英語はアプリに入っています。ほかの言語は選んだときに一度だけダウンロードされ、その後はインターネットなしで使えます。変更は「設定」の「言語」でできます。

![昼のホーム画面（Solid レイアウト）：上部に時計、天気、音量、明るさ、下部に速度計、プレーヤー、4 つのショートカットのカード。](docs/screenshots/home-day.png)

## スクリーンショット

| | |
|---|---|
| ![同じホーム画面の夜の様子。黒の背景に明るい文字。](docs/screenshots/home-night.png)<br>夜のホーム画面 | ![左上の曲がり角の案内：300 m 先、Example Street を左折、左向きの矢印。速度計の横に到着時刻と残り時間。](docs/screenshots/turn.png)<br>曲がり角の案内 |
| ![Dock レイアウト：左に速度計とプレーヤー、右に開いた地図、下部にお気に入りのアプリのバー。](docs/screenshots/layout-dock.png)<br>Dock レイアウト | ![Column レイアウト：左に細いバー、その横に速度計とプレーヤー、右に開いた地図。](docs/screenshots/layout-column.png)<br>Column レイアウト |
| ![7 種類の配色が並ぶカラー画面。](docs/screenshots/colours.png)<br>7 種類の配色 | ![設定画面：テーマ、速度計、レイアウト、言語、文字サイズ、動きを減らす、高コントラスト、権限、カラー、詳細設定。](docs/screenshots/settings.png)<br>設定 |

Android 10 のエミュレータで撮影した画像。地図のタイルはありません。

## インストール

1. APK ファイルを USB メモリにコピーします。入手方法は [Install](README.md#install)（英語）にあります。
2. 本体のファイルマネージャーで開いて、インストールします。
3. 初めて起動したら言語を選び、矢印で進みます。
4. 「ホーム画面に設定」「位置情報（GPS）」「通知へのアクセス」を順番にタップして許可します。最後に「完了」をタップします。

## 運転する前に

駐車した状態で、バックカメラ、Bluetooth 通話、音声、ステアリングのボタン、ナビ、ホームボタンが今までどおり動くことを確認してください。走行中は画面を操作しないでください。ご利用は自己責任でお願いします。

## プライバシーと元に戻す方法

- 位置情報を許可すると、位置は天気サービスに送信されます。これを個別にオフにするスイッチはありません。
- インターネット上の地図の情報源を設定すると、そちらにも位置が送信されます。
- **Broady を削除する前に、標準のランチャーに戻してください。**
- 送信されるものと、すべてを元に戻す方法：[プライバシー](docs/PRIVACY.md)（英語）と [元に戻す](docs/UNDO.md)（英語）。

## ドキュメント（英語）

- [ホーム画面の内容](docs/HOME_SCREEN.md)
- [言語とアクセシビリティ](docs/LANGUAGES.md)
- [Broady を試したカーナビ](docs/UNITS.md)
- [権限とその理由](docs/PERMISSIONS.md)
- [本体から送信されるデータ](docs/PRIVACY.md)
- [Broady が本体に加える変更と元に戻す方法](docs/UNDO.md)
- [カスタムカードを作る](docs/CUSTOM_CARDS.md)
- [自分用の色とフォント](docs/THEMING.md)
- [自分用のレイアウト](docs/LAYOUTS.md)
- [すべてのドキュメント](README.md#documentation)

## 詳しい情報

- [詳しい説明、権限、プライバシー](README.md) (英語)
- [問題を報告する](https://github.com/Eatheun/broady/issues)
- [翻訳を改善する](CONTRIBUTING.md#languages-to-download) (英語)
- [MIT](LICENSE)
