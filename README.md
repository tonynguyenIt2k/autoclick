# QRBatch Auto Click (Android APK)

Ứng dụng Android Auto Click không cần root (dùng AccessibilityService + Floating Overlay) được cấu hình sẵn theo nhịp chạy của web **QRBatch**:
- Chu kỳ chạm: **1200 ms**
- Tổng lượt chạm: **15 lượt**
- Độ trễ khởi động: **3000 ms**
- Độ lệch sau khi đổi QR: **250 ms**
- Số điểm chạm mỗi lượt: **1 điểm**

## Cách 1: Tự động tạo file .APK miễn phí trên GitHub (không cần cài Android Studio)
1. Giải nén file zip này và đẩy toàn bộ lên một repository mới trên GitHub.
2. Mở tab **Actions** trên GitHub → chọn workflow **Build QRBatch AutoClick APK** → nhấn **Run workflow**.
3. Sau khoảng 2 phút, tải Artifact **QRBatch-AutoClick-APK** về giải nén lấy file `app-debug.apk` cài lên điện thoại Android.

## Cách 2: Biên dịch trực tiếp bằng Android Studio
1. Mở thư mục này bằng **Android Studio (JDK 17)**.
2. Chờ Gradle đồng bộ xong, vào menu **Build → Build Bundle(s) / APK(s) → Build APK(s)**.
3. Lấy file APK tại `app/build/outputs/apk/debug/app-debug.apk`.

## Hướng dẫn sử dụng cùng QRBatch
1. Mở ứng dụng **QRBatch Auto Click** trên điện thoại Android.
2. Bật **Quyền hiển thị trên ứng dụng khác** và **Dịch vụ Trợ năng (Accessibility)**.
3. Nhấn **Bật bảng nổi Auto Click**, mở ứng dụng quét mã của bạn, kéo chấm tròn mục tiêu (#1, #2...) đặt đúng vị trí nút cần bấm.
4. Nhấn **Chạy** trên điện thoại và **Chạy QR** trên web QRBatch.
