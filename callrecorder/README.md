# Ghi âm cuộc gọi Sale → Lark Drive

App Android: sau mỗi cuộc gọi tự động lấy file ghi âm và tải lên thư mục Lark Drive, tên file dạng
`TenSale_20261208_101500_<tên gốc>.m4a`.

## Cách hoạt động
Android 10+ **cấm app thường thu âm trực tiếp cuộc gọi**. Vì vậy:
1. **Chính (khuyến nghị):** bật ghi âm tự động có sẵn của máy (Samsung: Điện thoại → Cài đặt → Ghi âm cuộc gọi;
   Xiaomi/Oppo/Vivo/Realme/Honor có mục tương tự). App theo dõi thư mục máy lưu file và tự đẩy lên Lark – ghi đủ 2 chiều.
2. **Dự phòng:** máy không có ghi âm sẵn → tự ghi bằng micro (chỉ rõ khi bật loa ngoài).

## Cài đặt
1. GitHub → Actions → "Build CallRecorder APK" → Run → tải `app-debug.apk` → cài lên máy sale.
2. Lark Developer Console: tạo app tự xây dựng, bật quyền `drive:file` (xem/ tải lên file), publish. Lấy App ID / App Secret.
3. Tạo thư mục trên Lark Drive → thêm app (bot) làm cộng tác viên có quyền chỉnh sửa → lấy folder token (đoạn cuối link).
4. Mở app: nhập thông tin → chọn thư mục ghi âm của máy → Cấp quyền → Lưu & BẬT → tắt tối ưu pin.

## Lưu ý
- File tối đa 20MB (cuộc gọi vài chục phút vẫn dưới mức này). Mất mạng sẽ tự thử lại.
- App Secret lưu trên máy; nên dùng app Lark riêng, chỉ cấp quyền Drive.
- Pháp lý: phải thông báo cho khách ("cuộc gọi được ghi âm để nâng cao chất lượng phục vụ") và để nhân viên biết.

## iPhone (trang upload + Cloudflare Worker)
iOS không cho app ghi âm cuộc gọi. Dùng ghi âm có sẵn của iOS 18.1+ rồi gửi file qua `upload.html`.
Triển khai Worker (miễn phí, 1 lần):
```
cd callrecorder/worker
npx wrangler login
npx wrangler secret put LARK_APP_ID
npx wrangler secret put LARK_APP_SECRET
npx wrangler secret put FOLDER_TOKEN      # folder token trên Lark Drive
npx wrangler secret put ACCESS_CODE       # mã truy cập chung phát cho sale
npx wrangler deploy
```
Lấy URL Worker (dạng `https://callrec-upload.xxx.workers.dev`), dán vào biến `WORKER_URL` trong `upload.html`.
