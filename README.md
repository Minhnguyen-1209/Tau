# Tau

Ứng dụng Android cá nhân: quản lý thời gian dùng điện thoại, tập trung, sức khoẻ, học tập và tiện ích.

Dữ liệu chỉ lưu trên máy người dùng.

© 2026 Nguyễn Tuấn Minh. Bảo lưu mọi quyền. Xem file [LICENSE](LICENSE).

## Key vào app và cấu hình của chủ sở hữu
- App cần key do chủ sở hữu cấp, số tháng tuỳ chọn. Tạo key bằng trang `tools/key-maker.html` (mở bằng trình duyệt, chạy offline) hoặc `python3 tools/make-key.py <private key> [số tháng]`. File private key giữ bí mật, không đưa lên GitHub. Thu hồi key: thêm mã key vào `"revoked"` trong `tau-config.json`.
- `tau-config.json`: thông báo, nhắc cập nhật và tạm tắt từng tính năng (`notes`, `games`, `health`, `science`, `english`, `files`). Công khai và minh bạch.

Liên hệ chủ sở hữu: ripminh1209@gmail.com

## Hai sản phẩm tách riêng
- **Điện thoại (Android):** thư mục `app/`, Releases tiêu đề `[ĐIỆN THOẠI]`.
- **Windows:** thư mục `desktop/`, Releases tiêu đề `[WINDOWS]`, xem `desktop/README.md`.
