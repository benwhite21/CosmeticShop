package org.example.cosmeticshop.system;

import com.microsoft.playwright.*;
import com.microsoft.playwright.options.AriaRole;
import org.junit.jupiter.api.*;

import static org.junit.jupiter.api.Assertions.*;

@TestMethodOrder(MethodOrderer.OrderAnnotation.class)
class CosmeticShopSystemTest {

    private static Playwright playwright;
    private static Browser browser;
    private BrowserContext context;
    private Page page;

    private static final String BASE_URL = "http://localhost:8080";

    @BeforeAll
    static void launchBrowser() {
        playwright = Playwright.create();
        browser = playwright.chromium().launch(
                new BrowserType.LaunchOptions()
                        .setHeadless(false)
                        .setSlowMo(300)
        );
    }

    @AfterAll
    static void closeBrowser() {
        if (browser != null) browser.close();
        if (playwright != null) playwright.close();
    }

    @BeforeEach
    void createContextAndPage() {
        context = browser.newContext(new Browser.NewContextOptions().setViewportSize(1366, 768));
        page = context.newPage();
        page.onDialog(Dialog::accept);
    }

    @AfterEach
    void closeContext() {
        if (context != null) context.close();
    }

    @Test
    @Order(1)
    @DisplayName("TC-SYS-01: Kiểm thử hiển thị Trang chủ & Tải danh sách sản phẩm")
    void testHomePageLoadsSuccessfully() {
        Response response = page.navigate(BASE_URL + "/");
        assertNotNull(response);
        assertEquals(200, response.status());
        assertFalse(page.title().isBlank());
    }

    @Test
    @Order(2)
    @DisplayName("TC-SYS-02: Luồng E2E Đăng nhập tài khoản Khách hàng (customer@gmail.com)")
    void testCustomerLoginFlow() {
        page.navigate(BASE_URL + "/login");

        page.locator("input[type='email'], input[name='email'], #email").first().fill("customer@gmail.com");
        page.locator("input[type='password'], input[name='password'], #password").first().fill("customer123");
        page.locator("button[type='submit']").first().click();

        page.waitForURL(url -> !url.contains("/login"), new Page.WaitForURLOptions().setTimeout(5000));
        String token = (String) page.evaluate("() => localStorage.getItem('token')");
        assertNotNull(token, "Token JWT phải được lưu vào localStorage sau khi đăng nhập");
    }

    @Test
    @Order(3)
    @DisplayName("TC-SYS-03: Kiểm thử Bảo mật E2E - Chặn khách vãng lai/Customer vào trang Admin")
    void testUnauthorizedAccessToAdminRedirected() {
        page.navigate(BASE_URL + "/admin/dashboard");

        page.waitForURL("**/login", new Page.WaitForURLOptions().setTimeout(5000));
        assertTrue(page.url().contains("/login"));
    }

    @Test
    @Order(4)
    @DisplayName("TC-SYS-04: Luồng E2E Admin đăng nhập & Kiểm tra Dashboard thống kê KPI")
    void testAdminLoginAndDashboardKPI() {
        page.navigate(BASE_URL + "/login");

        page.locator("input[type='email'], input[name='email'], #email").first().fill("admin@cosmetic.com");
        page.locator("input[type='password'], input[name='password'], #password").first().fill("admin123");
        page.locator("button[type='submit']").first().click();

        page.waitForTimeout(1000);
        page.navigate(BASE_URL + "/admin/dashboard");

        assertTrue(page.locator("#statRevenue").isVisible());
        assertTrue(page.locator("#statCompletedOrders").isVisible());
        assertTrue(page.locator("#statPendingOrders").isVisible());
        assertTrue(page.locator("#statTotalProducts").isVisible());
        assertTrue(page.locator("#revenueChart").isVisible());
    }

    @Test
    @Order(5)
    @DisplayName("TC-SYS-05: Luồng E2E Admin điều hướng Quản lý đơn hàng & Sản phẩm")
    void testAdminNavigationOrdersAndProducts() {
        page.navigate(BASE_URL + "/login");
        page.locator("input[type='email'], input[name='email'], #email").first().fill("admin@cosmetic.com");
        page.locator("input[type='password'], input[name='password'], #password").first().fill("admin123");
        page.locator("button[type='submit']").first().click();
        page.waitForTimeout(1000);

        page.navigate(BASE_URL + "/admin/dashboard");

        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Quản lý đơn hàng")).click();
        page.waitForURL("**/admin/orders");
        assertTrue(page.url().contains("/admin/orders"));

        page.getByRole(AriaRole.LINK, new Page.GetByRoleOptions().setName("Quản lý sản phẩm")).click();
        page.waitForURL("**/admin/products");
        assertTrue(page.url().contains("/admin/products"));
    }

    @Test
    @Order(6)
    @DisplayName("TC-SYS-06: Kiểm thử Đăng xuất Admin & Xóa phiên làm việc (localStorage)")
    void testAdminLogoutClearsSession() {
        page.navigate(BASE_URL + "/login");
        page.locator("input[type='email'], input[name='email'], #email").first().fill("admin@cosmetic.com");
        page.locator("input[type='password'], input[name='password'], #password").first().fill("admin123");
        page.locator("button[type='submit']").first().click();
        page.waitForTimeout(1000);

        page.navigate(BASE_URL + "/admin/dashboard");
        page.locator("button:has-text('Đăng xuất')").click();

        page.waitForURL("**/login", new Page.WaitForURLOptions().setTimeout(5000));
        String tokenAfterLogout = (String) page.evaluate("() => localStorage.getItem('token')");
        assertNull(tokenAfterLogout, "Token phải bị xóa sạch khỏi localStorage sau khi đăng xuất");
    }

    @Test
    @Order(7)
    @DisplayName("TC-SYS-07: Luồng E2E Mở khung chat AI, chọn loại da và nhận tư vấn trên Trang chủ")
    void testAiChatbotWidgetEndToEnd() {
        page.navigate(BASE_URL + "/");

        // 1. Bấm nút robot góc phải dưới để mở khung chat AI
        Locator toggleBtn = page.locator("#ai-chat-toggle");
        assertTrue(toggleBtn.isVisible());
        toggleBtn.click();

        // 2. Xác nhận khung chat mở lên và chọn loại da
        Locator chatBox = page.locator("#ai-chat-box");
        assertTrue(chatBox.isVisible());
        page.locator("#ai-skin-type").selectOption("Da dầu mụn");

        // 3. Nhập câu hỏi và bấm nút gửi
        page.locator("#ai-chat-input").fill("Tư vấn giúp mình kem chống nắng cho da dầu mụn");
        page.locator("#ai-chat-send").click();

        // 4. Chờ tin nhắn trả lời của AI (thay thế dòng trạng thái "Đang tìm sản phẩm...")
        Locator botMessages = page.locator("#ai-chat-messages .ai-msg.bot");
        page.waitForFunction(
                "() => {" +
                        "  const msgs = document.querySelectorAll('#ai-chat-messages .ai-msg.bot');" +
                        "  return msgs.length >= 2 && !msgs[msgs.length - 1].textContent.includes('Đang tìm sản phẩm');" +
                        "}",
                null,
                new Page.WaitForFunctionOptions().setTimeout(15000)
        );

        String aiReplyText = botMessages.last().textContent();
        assertNotNull(aiReplyText);
        assertFalse(aiReplyText.isBlank());
    }

    @Test
    @Order(8)
    @DisplayName("TC-SYS-08: Kiểm thử Trang chủ định dạng giá dấu chấm, nhãn Hết hàng & không lỗi 404 favicon")
    void testStorefrontPriceFormattingOutOfStockAndFavicon() {
        APIResponse favRes = context.request().get(BASE_URL + "/favicon.ico");
        assertNotNull(favRes);
        assertNotEquals(404, favRes.status(), "favicon.ico không được trả về 404");

        page.navigate(BASE_URL + "/");
        String firstPrice = page.locator(".product-card .text-danger").first().textContent();
        assertNotNull(firstPrice);
        assertTrue(firstPrice.contains(".") && firstPrice.contains("đ"),
                "Giá trên trang chủ phải định dạng chuẩn dấu chấm VNĐ: " + firstPrice);
        assertTrue(page.locator(".out-of-stock-badge").count() >= 1,
                "Sản phẩm hết hàng (Kho: 0) phải hiển thị nhãn Hết hàng trên trang chủ");
    }

    @Test
    @Order(9)
    @DisplayName("TC-SYS-09: Luồng E2E Chat AI hiển thị thẻ sản phẩm & giữ nguyên hội thoại khi chuyển trang")
    void testAiChatProductCardsAndPersistenceAcrossPages() {
        page.navigate(BASE_URL + "/");
        page.locator("#ai-chat-toggle").click();
        page.locator("#ai-skin-type").selectOption("Da dầu");
        page.locator("#ai-chat-input").fill("Tư vấn giúp mình sữa rửa mặt hoặc son môi");
        page.locator("#ai-chat-send").click();

        page.waitForFunction(
                "() => {" +
                        "  const msgs = document.querySelectorAll('#ai-chat-messages .ai-msg.bot');" +
                        "  return msgs.length >= 2 && !msgs[msgs.length - 1].textContent.includes('Đang tìm sản phẩm');" +
                        "}",
                null,
                new Page.WaitForFunctionOptions().setTimeout(15000)
        );

        assertTrue(page.locator("#ai-chat-messages .ai-product-card").count() >= 1,
                "Khung chat AI phải hiển thị ít nhất 1 thẻ sản phẩm có ảnh và giá");

        // Chuyển sang trang chi tiết sản phẩm và kiểm tra hội thoại được giữ nguyên
        page.navigate(BASE_URL + "/products/20");
        assertTrue(page.locator("#ai-chat-box").isVisible(), "Khung chat vẫn giữ trạng thái mở khi chuyển trang");
        assertEquals("Da dầu", page.locator("#ai-skin-type").inputValue(), "Loại da phải được giữ nguyên");
        assertTrue(page.locator("#ai-chat-messages .ai-msg.user").count() >= 1, "Tin nhắn người dùng phải được giữ nguyên");
        assertTrue(page.locator("#ai-chat-messages .ai-product-card").count() >= 1, "Thẻ sản phẩm trong chat phải được giữ nguyên");
    }

    @Test
    @Order(10)
    @DisplayName("TC-SYS-10: Luồng E2E Điều kiện đánh giá (chỉ sau DELIVERED) & Cảnh báo tồn kho bằng Toast")
    void testReviewEligibilityAndStockToastOnProductDetail() {
        page.navigate(BASE_URL + "/login");
        page.locator("#loginEmail").fill("customer@gmail.com");
        page.locator("#loginPassword").fill("customer123");
        page.locator("#loginForm button[type='submit']").click();
        page.waitForURL(url -> !url.contains("/login"), new Page.WaitForURLOptions().setTimeout(5000));

        // Sản phẩm #20 chưa được giao cho customer@gmail.com -> form đánh giá phải bị ẩn
        page.navigate(BASE_URL + "/products/20");
        page.waitForTimeout(600);
        assertFalse(page.locator("#reviewFormContainer").isVisible(), "Form đánh giá phải ẩn khi khách chưa nhận hàng");
        assertTrue(page.locator("#reviewEligibilityNotice").isVisible(), "Phải hiện thông báo điều kiện đánh giá");

        // Sản phẩm #1 đã được giao (DELIVERED) cho customer@gmail.com -> form đánh giá phải hiển thị
        page.navigate(BASE_URL + "/products/1");
        page.waitForTimeout(600);
        assertTrue(page.locator("#reviewFormContainer").isVisible(), "Form đánh giá phải hiển thị sau khi đã nhận hàng");

        // Nhập quá số lượng tồn kho -> hiện cảnh báo tồn kho còn lại
        page.locator("#productQuantity").fill("999");
        page.locator("#btnAddToCart").click();
        assertTrue(page.locator("#stockWarningBox").isVisible(), "Phải hiện hộp cảnh báo vượt quá tồn kho");
        assertTrue(page.locator("#stockWarningBox").textContent().contains("chỉ còn"),
                "Cảnh báo phải hiển thị rõ số lượng còn lại trong kho");
    }

    @Test
    @Order(11)
    @DisplayName("TC-SYS-11: Luồng E2E Giỏ hàng, thông tin người nhận, áp mã Voucher & Navbar dùng chung")
    void testCartVoucherAndGlobalNavbar() {
        page.navigate(BASE_URL + "/login");
        page.locator("#loginEmail").fill("customer@gmail.com");
        page.locator("#loginPassword").fill("customer123");
        page.locator("#loginForm button[type='submit']").click();
        page.waitForURL(url -> !url.contains("/login"), new Page.WaitForURLOptions().setTimeout(5000));

        // Thêm 1 sản phẩm #1 vào giỏ
        page.navigate(BASE_URL + "/products/1");
        assertTrue(page.locator("#cartCountBadge").isVisible(), "Navbar dùng chung phải có icon giỏ hàng");
        page.locator("#productQuantity").fill("1");
        page.locator("#btnAddToCart").click();
        page.waitForTimeout(800);

        page.navigate(BASE_URL + "/cart");
        page.waitForTimeout(800);
        assertTrue(page.locator("#orderCustomerName").isVisible(), "Phải có ô họ tên người nhận");
        assertTrue(page.locator("#orderPhone").isVisible(), "Phải có ô số điện thoại người nhận");
        assertFalse(page.locator("#orderCustomerName").inputValue().isBlank(), "Họ tên người nhận phải tự điền sẵn");

        // Bấm chọn mã voucher khả dụng
        Locator voucherButtons = page.locator("#availableVouchersList button");
        assertTrue(voucherButtons.count() >= 1, "Phải hiển thị danh sách voucher có sẵn để chọn");
        voucherButtons.first().click();
        page.waitForTimeout(800);

        String discountText = page.locator("#discountText").textContent();
        assertNotNull(discountText);
        assertNotEquals("-0 đ", discountText.trim(), "Số tiền giảm giá phải cập nhật sau khi áp voucher");

        // Dọn dẹp giỏ hàng sau khi test
        Locator trashBtns = page.locator("#cartTableBody button");
        while (trashBtns.count() > 0) {
            trashBtns.first().click();
            page.waitForTimeout(400);
        }
    }

    @Test
    @Order(12)
    @DisplayName("TC-SYS-12: Luồng E2E Lịch sử đơn mua (/orders) với bộ lọc trạng thái & nút Viết đánh giá")
    void testCustomerOrdersFilterAndReviewLink() {
        page.navigate(BASE_URL + "/login");
        page.locator("#loginEmail").fill("customer@gmail.com");
        page.locator("#loginPassword").fill("customer123");
        page.locator("#loginForm button[type='submit']").click();
        page.waitForURL(url -> !url.contains("/login"), new Page.WaitForURLOptions().setTimeout(5000));

        page.navigate(BASE_URL + "/orders");
        page.waitForTimeout(800);
        assertTrue(page.locator(".order-filter-btn").count() == 6, "Phải có đủ 6 nút lọc trạng thái đơn mua");
        assertTrue(page.locator("a:has-text('Viết đánh giá')").count() >= 1,
                "Đơn đã giao thành công phải có nút 'Viết đánh giá' dẫn đến trang sản phẩm");
    }

    @Test
    @Order(13)
    @DisplayName("TC-SYS-13: Luồng E2E Admin tìm kiếm sản phẩm/đơn hàng, kiểm tra timeline & quản lý Voucher")
    void testAdminProductsOrdersTimelineAndCoupons() {
        page.navigate(BASE_URL + "/login");
        page.locator("#loginEmail").fill("admin@cosmetic.com");
        page.locator("#loginPassword").fill("admin123");
        page.locator("#loginForm button[type='submit']").click();
        page.waitForTimeout(1000);

        // 1. Admin Products: kiểm tra tìm kiếm & modal có Danh mục + Thương hiệu + chặn giá 0đ
        page.navigate(BASE_URL + "/admin/products");
        page.waitForTimeout(800);
        page.locator("#productSearchInput").fill("MAC");
        page.waitForTimeout(300);
        assertTrue(page.locator("#productTbody tr").count() >= 1);

        page.locator("button:has-text('Thêm sản phẩm')").click();
        page.waitForTimeout(400);
        assertTrue(page.locator("#prodCategory option").count() > 1, "Dropdown Danh mục phải có dữ liệu");
        assertTrue(page.locator("#prodBrand option").count() > 1, "Dropdown Thương hiệu phải có dữ liệu");
        page.locator("#prodName").fill("Sản phẩm test 0đ");
        page.locator("#prodPrice").fill("0");
        page.locator("#prodStock").fill("5");
        page.locator("#btnSaveProduct").click();
        page.waitForTimeout(400);
        assertTrue(page.locator("#adminToastContainer .toast").isVisible(), "Phải hiện Toast báo lỗi khi giá = 0đ");

        // 2. Admin Orders: tìm kiếm theo #ID và xem chi tiết timeline
        page.navigate(BASE_URL + "/admin/orders");
        page.waitForTimeout(800);
        page.locator("#orderSearchInput").fill("#21");
        page.waitForTimeout(300);
        assertTrue(page.locator("#adminOrderTbody tr").count() >= 1, "Tìm kiếm theo #21 phải trả về kết quả");
        page.locator("#adminOrderTbody button[title='Xem chi tiết']").first().click();
        page.waitForTimeout(500);
        assertTrue(page.locator("#detailModalBody").textContent().contains("Thời gian xử lý đơn hàng"),
                "Modal chi tiết đơn hàng phải hiển thị phần Thời gian xử lý đơn hàng");

        // 3. Admin Coupons: kiểm tra trang quản lý Voucher
        page.navigate(BASE_URL + "/admin/coupons");
        page.waitForTimeout(800);
        assertTrue(page.locator("#couponTbody tr").count() >= 2, "Phải hiển thị các mã voucher mẫu");
        page.locator("button:has-text('Thêm Voucher')").click();
        page.waitForTimeout(400);
        assertTrue(page.locator("#cCode").isVisible(), "Modal thêm voucher phải hiển thị");
    }
}