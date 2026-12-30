# Broady

[![CI status](https://github.com/Eatheun/broady/actions/workflows/ci.yml/badge.svg?branch=main)](https://github.com/Eatheun/broady/actions/workflows/ci.yml) [![Latest release](https://img.shields.io/github/v/release/Eatheun/broady)](https://github.com/Eatheun/broady/releases) [![Licence: MIT](https://img.shields.io/badge/License-MIT-blue.svg)](LICENSE) [![Android 7.0 or newer](https://img.shields.io/badge/Android-7.0+-green.svg)](docs/UNITS.md)

[English](README.md) | [Bahasa Indonesia](README.id.md) | [Deutsch](README.de.md) | [Español](README.es.md) | [Français](README.fr.md) | [Italiano](README.it.md) | [Português (Brasil)](README.pt-BR.md) | **Tiếng Việt** | [Русский](README.ru.md) | [தமிழ்](README.ta.md) | [日本語](README.ja.md) | [简体中文](README.zh-CN.md)

Được dịch bằng phần mềm. Mọi đóng góp cải thiện đều được hoan nghênh.

Broady là trình chạy nhẹ, miễn phí và mã nguồn mở cho màn hình Android trên ô tô. Ứng dụng thay màn hình chính bằng một bảng duy nhất: bản đồ, đồng hồ, thời tiết, tốc độ, chỉ dẫn rẽ từ ứng dụng dẫn đường, trình phát cho mọi ứng dụng nhạc và bốn lối tắt.

- Không tài khoản, không quảng cáo, không phân tích. Broady không thu thập gì cả.
- Cần Android 7.0 trở lên.
- Bảy bảng màu cho ban ngày và ban đêm, cùng ba bố cục cho màn hình chính.

Tiếng Anh có sẵn trong ứng dụng. Các ngôn ngữ khác được tải xuống một lần khi bạn chọn, sau đó dùng được mà không cần internet. Bạn có thể đổi trong Cài đặt, Ngôn ngữ.

![Màn hình chính ban ngày trong bố cục Solid: phía trên là đồng hồ, thời tiết, âm lượng và độ sáng; phía dưới là đồng hồ tốc độ, trình phát và bốn lối tắt dưới dạng thẻ.](docs/screenshots/home-day.png)

## Ảnh chụp màn hình

| | |
|---|---|
| ![Cùng màn hình chính đó vào ban đêm, với chữ sáng trên nền đen.](docs/screenshots/home-night.png)<br>Màn hình chính ban đêm | ![Hướng dẫn rẽ ở góc trên bên trái: 300 m, rẽ trái tại Example Street, với mũi tên sang trái; giờ đến và thời gian còn lại bên cạnh đồng hồ tốc độ.](docs/screenshots/turn.png)<br>Hướng dẫn rẽ |
| ![Bố cục Dock: đồng hồ tốc độ và trình phát ở bên trái, bản đồ mở ở bên phải, thanh ở dưới với các ứng dụng yêu thích.](docs/screenshots/layout-dock.png)<br>Bố cục Dock | ![Bố cục Column: một thanh hẹp ở bên trái, đồng hồ tốc độ và trình phát bên cạnh, bản đồ mở ở bên phải.](docs/screenshots/layout-column.png)<br>Bố cục Column |
| ![Trang Màu sắc với bảy bảng màu.](docs/screenshots/colours.png)<br>Bảy bảng màu | ![Trang Cài đặt với giao diện, đồng hồ tốc độ, bố cục, ngôn ngữ, cỡ chữ, giảm chuyển động, tương phản cao, quyền, màu sắc và nâng cao.](docs/screenshots/settings.png)<br>Cài đặt |

Hình ảnh từ trình giả lập Android 10, không có dữ liệu bản đồ.

## Cài đặt

1. Chép tệp APK vào USB. Cách lấy tệp có trong mục [Install](README.md#install) (tiếng Anh).
2. Mở tệp trên màn hình ô tô bằng trình quản lý tệp rồi cài đặt.
3. Ở lần khởi động đầu tiên, chọn một ngôn ngữ rồi nhấn mũi tên để tiếp tục.
4. Lần lượt nhấn ba quyền: Đặt làm màn hình chính, Vị trí (GPS) và Quyền truy cập thông báo. Sau đó nhấn Xong.

## Trước khi lái xe

Khi xe đang đỗ, hãy kiểm tra xem mọi thứ vẫn hoạt động: camera lùi, cuộc gọi Bluetooth, âm thanh, nút trên vô lăng, dẫn đường và nút Home. Không dùng màn hình khi xe đang chạy. Bạn tự chịu rủi ro khi sử dụng.

## Quyền riêng tư và Hoàn tác

- Khi bạn cho phép truy cập vị trí, vị trí sẽ được gửi đến dịch vụ thời tiết. Không có công tắc riêng cho việc này.
- Một nguồn bản đồ trên internet cũng nhận được vị trí, nếu có nguồn nào được đặt.
- **Quay lại trình chạy ban đầu trước khi gỡ Broady.**
- Những gì được gửi đi và cách hoàn tác mọi thứ: [Quyền riêng tư](docs/PRIVACY.md) (tiếng Anh) và [Hoàn tác](docs/UNDO.md) (tiếng Anh).

## Tài liệu (tiếng Anh)

- [Những gì có trên màn hình chính](docs/HOME_SCREEN.md)
- [Ngôn ngữ và trợ năng](docs/LANGUAGES.md)
- [Trên những màn hình ô tô nào Broady đã được thử](docs/UNITS.md)
- [Quyền và lý do cần chúng](docs/PERMISSIONS.md)
- [Dữ liệu nào rời khỏi thiết bị](docs/PRIVACY.md)
- [Broady thay đổi gì trên thiết bị và cách hoàn tác mọi thứ](docs/UNDO.md)
- [Tạo một thẻ tùy chỉnh](docs/CUSTOM_CARDS.md)
- [Màu sắc và phông chữ riêng](docs/THEMING.md)
- [Một bố cục riêng](docs/LAYOUTS.md)
- [Tất cả tài liệu](README.md#documentation)

## Xem thêm

- [Mô tả đầy đủ, quyền và quyền riêng tư](README.md) (tiếng Anh)
- [Báo cáo sự cố](https://github.com/Eatheun/broady/issues)
- [Cải thiện bản dịch](CONTRIBUTING.md#languages-to-download) (tiếng Anh)
- [MIT](LICENSE)
