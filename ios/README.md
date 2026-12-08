# QRBatch Máy bắn mã vạch cho iPhone / iOS (v1.9.9)

Ứng dụng iOS kèm **Bàn phím tùy chỉnh (Custom Keyboard Extension — Apple Style)** hỗ trợ giao diện Sáng / Tối / Theo hệ thống, đồng bộ trực tiếp danh sách Mã sản phẩm + Số lượng từ QRBatch Web qua Firebase, sau đó tự điền từng mã + nhấn `Enter` chuẩn 100% giống máy bắn mã vạch.

## Cách cài file `QRBatch-iOS-Keyboard.ipa` lên iPhone
1. Tải file **`QRBatch-iOS-Keyboard.ipa`** từ mục **GitHub Releases** (hoặc tải trực tiếp ngay trên web QRBatch).
2. Cài lên iPhone bằng một trong các công cụ sau:
   - **Sideloadly** (Windows / macOS — miễn phí, cắm cáp USB vào iPhone, kéo file `.ipa` vào và bấm Start).
   - **AltStore / SideStore** (tự động gia hạn qua Wi-Fi).
   - **TrollStore / ESign / chứng chỉ doanh nghiệp** (không cần gia hạn 7 ngày).
   - Hoặc mở thư mục `ios/` trên **macOS + Xcode** (chạy `xcodegen generate`) để ký bằng Apple Developer / TestFlight.

## Cách bật bàn phím trên iPhone
1. Mở app **QRBatch Scanner** trên iPhone, quét mã QR hoặc dán mã kênh `qrb_...` từ web rồi bấm **Đồng bộ ngay**.
2. Vào **Cài đặt → Cài đặt chung → Bàn phím → Bàn phím → Thêm bàn phím mới → QRBatch Scanner**.
3. Chạm vào **QRBatch Máy bắn mã** → bật **Cho phép truy cập đầy đủ (Allow Full Access)** để bàn phím đồng bộ trực tiếp được từ Firebase.
4. Vào ô nhập mã trên app kiểm kê → giữ phím **🌐** chọn **QRBatch Máy bắn mã** → bấm **▶ Tự bắn** (hoặc **+1 Mã ↵**).
