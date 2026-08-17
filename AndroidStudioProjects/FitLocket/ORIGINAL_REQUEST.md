# Original User Request

## Initial Request — 2026-07-24T02:48:05Z

<USER_REQUEST>
Sửa triệt để các lỗi văng ứng dụng (crash/out app) trong dự án Android FitLocket, đặc biệt khi người dùng nhấn vào nút "Gợi ý món ăn", và rà soát nâng cao tính ổn định toàn app.

Working directory: c:/Users/ACER/AndroidStudioProjects/FitLocket
Integrity mode: development

## Requirements

### R1. Sửa triệt me lỗi crash ở tính năng Gợi ý món ăn
Điều tra và khắc phục nguyên nhân gây out app khi người dùng bấm vào tính năng "Gợi ý món ăn" (Meal Recommendation / Food Suggestion). Đảm bảo xử lý đúng các trường hợp dữ liệu rỗng, lỗi mạng, hay unhandled exception.

### R2. Rà soát & sửa các điểm dễ gây crash khác trong App
Rà soát toàn bộ codebase FitLocket (đặc biệt là các ViewModel, Coroutine, BLE integration, Firebase/AI API calls, UI events) để tìm và sửa các tiềm ẩn lỗi NullPointerExceptions, IndexOutOfBoundsException, Uncaught Exceptions.

### R3. Đảm bảo chất lượng Build & Tính tương thích
Dự án phải compile thành công với `./gradlew assembleDebug`, giữ nguyên kiến trúc dự án và không làm phát sinh lỗi mới ở các tính năng hiện tại.

## Acceptance Criteria

### Tính ổn định và khắc phục lỗi
- [ ] Bấm nút "Gợi ý món ăn" không còn làm ứng dụng bị văng out app.
- [ ] Không phát sinh crash/unhandled exception khi thực hiện các thao tác người dùng chính.
- [ ] Câu lệnh `./gradlew assembleDebug` build thành công 100% không có lỗi biên dịch.
</USER_REQUEST>
