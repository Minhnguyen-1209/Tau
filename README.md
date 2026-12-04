# Tau

Ứng dụng Android cá nhân: quản lý thời gian dùng điện thoại, tập trung, sức khoẻ, học tập và tiện ích.

Dữ liệu chỉ lưu trên máy người dùng.

© 2026 Nguyễn Tuấn Minh. Bảo lưu mọi quyền. Xem file [LICENSE](LICENSE).

## Key vào app và cấu hình của chủ sở hữu
- App cần key do chủ sở hữu cấp (hết hạn sau 90 ngày). Tạo key bằng `python3 tools/make-key.py <file private key> [số ngày]`. File private key giữ bí mật, không đưa lên GitHub.
- `tau-config.json`: thông báo, nhắc cập nhật và tạm tắt từng tính năng (`notes`, `games`, `health`, `science`, `english`, `files`). Công khai và minh bạch.
