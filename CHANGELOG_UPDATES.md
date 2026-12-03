# Báo Cáo Tổng Hợp Chỉnh Sửa & Kiểm Thử Hệ Thống — CosmeticShop

> **Ngày cập nhật:** 03/12/2026  
> **Repository:** `https://github.com/benwhite21/CosmeticShop.git` (nhánh `master`)

---

## Phần 1 — Các Tính Năng & Chỉnh Sửa Chính (Đợt 1 — Commit `03d9167`)

### 1. Ràng buộc tạo/sửa sản phẩm (Không trùng tên & không cho giá `0đ`)
- **Backend**:
  - `ProductRepository.java`: Thêm `existsByNameIgnoreCase` và `existsByNameIgnoreCaseAndIdNot`.
  - `AdminProductController.java` & `ProductService.java`: Chặn tên sản phẩm rỗng/trùng (không phân biệt hoa thường), chặn `price <= 0`, chặn `stock < 0`, tự sinh `slug` chuẩn hóa.
- **Frontend**:
  - `admin-products.html`: Đặt `min="1"` cho giá bán, `min="0"` cho tồn kho, validate phía client và hiển thị rõ thông báo lỗi từ server.

### 2. Chặn quản trị viên hủy đơn trong trường hợp không hợp lệ & theo dõi mốc thời gian đơn hàng
- **Ràng buộc hủy đơn**:
  - `OrderService.java` & `OrderController.java`: Chặn hủy khi đơn đang ở trạng thái `SHIPPING`, `DELIVERED`, hoặc đơn thanh toán trực tuyến `BANKING` (VNPAY) đã `CONFIRMED`; chặn đổi trạng thái đơn đã `DELIVERED`/`CANCELLED`.
- **Thời gian xử lý đơn hàng**:
  - `Order.java` & `OrderAdminDto.java`: Bổ sung các mốc `confirmedAt`, `shippingAt`, `deliveredAt`, `cancelledAt`, `updatedAt`, cùng trường `note`.
  - `OrderService.java` & `PaymentService.java`: Tự động ghi nhận mốc thời gian khi tạo đơn, xác nhận VNPAY và chuyển trạng thái.
  - `admin-orders.html` & `orders.html`: Hiển thị thời gian đặt hàng trong bảng, khóa nút hủy không hợp lệ, tải đầy đủ danh sách sản phẩm và timeline chi tiết đơn hàng trong modal xem chi tiết.

### 3. Chỉ cho phép đánh giá sản phẩm sau khi đã mua và nhận hàng (`DELIVERED`)
- `OrderRepository.java`: Thêm `existsPurchasedProductWithStatus` kiểm tra đơn có trạng thái `OrderStatus.DELIVERED`.
- `ReviewService.java` & `ReviewController.java`: Kiểm tra điều kiện nhận hàng trong `addReview` và thêm API `GET /api/reviews/can-review`.
- `product-detail.html`: Kiểm tra quyền đánh giá khi tải trang, ẩn form và hiển thị thông báo khi khách chưa mua/nhận hàng.

### 4. Bổ sung hệ thống mã Voucher (Coupon)
- **Backend**: Tạo mới `CouponService.java`, `CouponController.java` (`/api/coupons/available`, `/api/coupons/apply`) và `AdminCouponController.java` (`/api/admin/coupons` CRUD + toggle).
- **Frontend**:
  - Tạo mới trang quản trị `admin-coupons.html`, route `/admin/coupons` trong `HomeController.java` và gắn menu **Quản lý Voucher** vào sidebar admin & dropdown trang chủ.
  - Tích hợp danh sách voucher khả dụng (bấm chọn nhanh), tính giảm giá theo phần trăm (kèm trần `maxDiscountAmount`) / cố định và tự tính lại khi đổi số lượng trong `cart.html`.
  - Liên kết `order.setCoupon(coupon)` và hoàn lại lượt dùng voucher khi hủy đơn trong `OrderService.java`.

### 5. Hiển thị số lượng tồn kho còn lại khi đẩy quá số lượng
- `CartService.java` & `OrderService.java`: Trả về thông báo lỗi kèm số lượng hàng còn lại chính xác trong kho (và số lượng đã có trong giỏ).
- `product-detail.html` & `cart.html`: Hiển thị tồn kho từng sản phẩm, cảnh báo rõ số lượng còn lại khi nhập/tăng vượt quá tồn kho.

### 6. Nâng cấp Khung Chat AI (Thẻ sản phẩm, mua ngay trong chat & giữ hội thoại khi chuyển tab)
- **Backend**: Tạo `RecommendedProductDTO.java`, cập nhật `ChatResponse.java`, `AiConsultationService.java` và `AiChatController.java` để trả về danh sách sản phẩm gợi ý kèm ảnh, giá, tồn kho, thương hiệu, danh mục, mô tả ngắn.
- **Frontend**: Nâng cấp fragment `ai-chat.html` và nhúng đồng bộ trên `index.html`, `product-detail.html`, `cart.html`, `orders.html`:
  - Hiển thị thẻ sản phẩm kèm ảnh, giá, tồn kho, ô số lượng và nút **+ Giỏ hàng** / **Mua ngay** trực tiếp trong khung chat.
  - Lưu lịch sử hội thoại và trạng thái mở khung chat trong `localStorage` (đồng bộ qua sự kiện `storage`) để giữ nguyên hội thoại khi chuyển trang hoặc chuyển tab trình duyệt.
  - Bỏ thanh chọn loại da cố định phía trên khung chat để tránh mâu thuẫn ngữ cảnh khi người dùng hỏi trực tiếp về tình trạng da khác trong nội dung tin nhắn.

---

## Phần 2 — Sửa Lỗi Thực Tế, Nâng Cấp UX/UI & Kiểm Thử Toàn Hệ Thống (Đợt 2)

### 1. Khắc phục thực tế phần Đánh giá & Voucher trên môi trường chạy thật
- `DataInitializer.java`: Tự động gia hạn các mã voucher mẫu (`CHAOBANMOI`, `SALE50K`) thêm 3 tháng nếu đã hết hạn trong CSDL cũ; sửa chuẩn hóa danh mục & thương hiệu cho toàn bộ 23 sản phẩm và xóa thương hiệu trùng `"MAC Cosmetics"`.
- `ReviewController.java`: Lấy `userId` từ phiên đăng nhập JWT (`Authentication`) khi gửi đánh giá, chặn giả mạo `userId` của người khác.
- `product-detail.html`: Ẩn mặc định `#reviewFormContainer` (`d-none`) và kiểm tra điều kiện đánh giá ngay tại `DOMContentLoaded`.

### 2. Các sửa lỗi ưu tiên (Giai đoạn 1)
- Tạo mới `CategoryBrandController.java` (`GET /api/categories`, `GET /api/brands`) và bổ sung dropdown chọn **Danh mục** & **Thương hiệu** trong modal Thêm/Sửa của `admin-products.html` (đồng thời bỏ `src=""` rỗng trên ảnh preview).
- Bổ sung trường `phone` vào `AuthResponse.java` & `AuthController.java`, thêm ô **Họ tên người nhận (*)** và **Số điện thoại (*)** tự điền sẵn vào `cart.html`.
- Tự điền mốc thời gian trung gian khi Admin nhảy trạng thái trong `OrderService.java` và hiển thị `"Đã xác nhận (đơn cũ)"` / `"Đã giao thành công (đơn cũ)"` cho các đơn lịch sử trong `admin-orders.html`.
- Thêm endpoint `/favicon.ico` trả `204 No Content` trong `HomeController.java` (hết lỗi `404` trên DevTools console).

### 3. Nâng cấp UX/UI & tính năng bổ sung (Giai đoạn 2)
- Tạo fragment dùng chung `templates/fragments/navbar.html` (ô tìm kiếm, giỏ hàng kèm badge số lượng live, menu tài khoản, hệ thống **Bootstrap Toast** `showToast()`) và áp dụng cho `index.html`, `product-detail.html`, `cart.html`, `orders.html`.
- Thay toàn bộ `alert()` chặn màn hình bằng **Bootstrap Toast** trên các trang khách hàng và quản trị.
- Đồng bộ định dạng tiền tệ dấu chấm (`380.000 đ`, `450.000 đ`) toàn hệ thống; bổ sung badge **Hết hàng** nổi bật & làm mờ nhẹ ảnh trên `index.html` cho sản phẩm có `stock <= 0`.
- Nâng cấp `orders.html`: Thêm bộ lọc 6 trạng thái, link bấm vào từng sản phẩm, nút **Viết đánh giá** dẫn tới `#reviewSection` cho đơn `DELIVERED`, và API `PUT /api/orders/{orderId}/cancel` cho phép khách tự hủy đơn khi đang ở trạng thái `PENDING`.
- Nâng cấp trang quản trị: Thêm tìm kiếm & lọc danh mục ở `admin-products.html`, tìm kiếm đơn theo mã đơn (hỗ trợ cả `#21`) / tên khách / SĐT ở `admin-orders.html`, và bổ sung đầy đủ `for="..."` cho tất cả `<label>` ở `admin-coupons.html`.

### 4. Sửa các lỗi bảo mật, validation & dọn sạch cảnh báo IDE phát hiện khi QA
- `SecurityConfig.java`: Khóa `GET /api/orders` và `PUT /api/orders/*/status` chỉ cho phép `ROLE_ADMIN` (chặn `ROLE_CUSTOMER` xem toàn bộ đơn hàng hoặc tự đổi trạng thái đơn).
- `OrderController.java`: Bắt `IllegalArgumentException | IllegalStateException` ở `createOrder` & `checkoutByGet` để trả `400 Bad Request` thay vì `500`.
- `OrderService.java`: Validate `shippingAddress` không rỗng; chặn chuyển ngược trạng thái đơn hàng (`SHIPPING -> CONFIRMED/PENDING`); xóa `@Autowired` thừa trên field và đổi `switch ->` sang `if / else if` để tương thích mọi phiên bản Java/IntelliJ.
- `AdminProductController.java` & `AdminCouponController.java`: Bắt `DataIntegrityViolationException` khi xóa sản phẩm/voucher đã có trong đơn hàng, trả `400` kèm thông báo rõ ràng.
- `AuthController.java`: Validate chặt đầu vào khi đăng ký (họ tên, định dạng email, mật khẩu `>= 6` ký tự).

---

## Phần 3 — Bổ Sung Test Cases & Kết Quả Kiểm Thử

Đã bổ sung **22 test case mới** trực tiếp vào 3 bộ kiểm thử chính:

| Bộ kiểm thử | File | Số lượng | Các test case đã bổ sung |
| :--- | :--- | :---: | :--- |
| **Unit Tests** | `CosmeticShopUnitTest.java` | **35/35 PASS** | `UTCID12B`, `UTCID26`–`UTCID34` (giá `0đ`, trùng tên, chặn hủy `SHIPPING`/VNPAY, chặn chuyển ngược & backfill timestamp, thiếu địa chỉ, hoàn lượt voucher, `CouponService`, `ReviewService`, `CartService` thông báo tồn kho) |
| **Service Tests** | `CosmeticShopServiceTest.java` | **14/14 PASS** | Kiểm thử dịch vụ User, Product, Cart, Order, AI Consultation |
| **Integration Tests** | `CosmeticShopIntegrationTest.java` | **22/22 PASS** | `TC-INT-11`–`TC-INT-22` (review chỉ sau `DELIVERED`, chặn giá `0đ`/trùng tên, voucher & tồn kho, AI chat trả về sản phẩm, phân quyền `403`, khách tự hủy đơn `PENDING`, CRUD voucher, `/api/categories` & `/api/brands`, checkout trả `400`, chặn giả mạo `userId` review, validate register & login trả `phone`) |
| **Context Load** | `CosmeticShopApplicationTests.java` | **1/1 PASS** | Bổ sung `@ActiveProfiles("test")` |
| **System E2E (Playwright)** | `CosmeticShopSystemTest.java` | **13/13 PASS** | `TC-SYS-08`–`TC-SYS-13` (giá dấu chấm, nhãn Hết hàng & favicon, Chat AI thẻ sản phẩm & giữ hội thoại khi chuyển trang, ẩn/hiện form đánh giá & Toast tồn kho, giỏ hàng + người nhận + Voucher + Navbar chung, lọc đơn & nút Viết đánh giá, Admin tìm kiếm/modal/timeline/voucher) |

**Tổng kết kiểm thử:** **85/85 test cases PASS — 0 Failures, 0 Errors.**
