package org.example.cosmeticshop.integration;

import org.example.cosmeticshop.dto.LoginRequest;
import org.example.cosmeticshop.dto.OrderRequest;
import org.example.cosmeticshop.dto.RegisterRequest;
import org.example.cosmeticshop.dto.ReviewRequest;
import org.example.cosmeticshop.entity.Cart;
import org.example.cosmeticshop.entity.Coupon;
import org.example.cosmeticshop.entity.DiscountType;
import org.example.cosmeticshop.entity.Order;
import org.example.cosmeticshop.entity.OrderStatus;
import org.example.cosmeticshop.entity.Product;
import org.example.cosmeticshop.entity.ProductStatus;
import org.example.cosmeticshop.entity.Role;
import org.example.cosmeticshop.entity.User;
import org.example.cosmeticshop.repository.CouponRepository;
import org.example.cosmeticshop.repository.OrderRepository;
import org.example.cosmeticshop.repository.ProductRepository;
import org.example.cosmeticshop.repository.RoleRepository;
import org.example.cosmeticshop.repository.UserRepository;
import org.example.cosmeticshop.service.CartService;
import org.example.cosmeticshop.service.CouponService;
import org.example.cosmeticshop.service.JwtService;
import org.example.cosmeticshop.service.OrderService;
import org.example.cosmeticshop.service.ReviewService;
import org.example.cosmeticshop.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.ObjectMapper;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class CosmeticShopIntegrationTest {

    @Autowired
    private MockMvc mockMvc;
    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private UserService userService;
    @Autowired
    private CartService cartService;
    @Autowired
    private OrderService orderService;
    @Autowired
    private ReviewService reviewService;
    @Autowired
    private CouponService couponService;
    @Autowired
    private JwtService jwtService;

    @Autowired
    private UserRepository userRepository;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private ProductRepository productRepository;
    @Autowired
    private OrderRepository orderRepository;
    @Autowired
    private CouponRepository couponRepository;

    private Product sampleProduct;
    private User sampleUser;

    @BeforeEach
    void setUp() {
        roleRepository.findByName("ROLE_CUSTOMER")
                .orElseGet(() -> roleRepository.save(new Role("ROLE_CUSTOMER")));

        sampleUser = userService.register(
                new RegisterRequest("Nguyễn Nam Khánh", "kh@gmail.com", "0987654321", "123456"));

        Product p = new Product();
        p.setName("Kem chống nắng Anessa");
        p.setSlug("kem-chong-nang-anessa");
        p.setPrice(BigDecimal.valueOf(350000));
        p.setStock(10);
        p.setStatus(ProductStatus.ACTIVE);
        sampleProduct = productRepository.save(p);
    }

    @Test
    @DisplayName("TC-INT-01: Tích hợp Đăng ký & Tự động gán quyền ROLE_CUSTOMER vào CSDL")
    void testRegisterIntegration_SaveToDatabaseAndAssignRole() {
        RegisterRequest req = new RegisterRequest("User Mới", "newuser@gmail.com", "0912345678", "123456");
        userService.register(req);

        User fromDb = userRepository.findByEmail("newuser@gmail.com").orElseThrow();
        assertNotNull(fromDb.getId());
        assertEquals("User Mới", fromDb.getFullName());
        assertTrue(fromDb.getRoles().stream().anyMatch(r -> r.getName().equals("ROLE_CUSTOMER")));
    }

    @Test
    @DisplayName("TC-INT-02: Tích hợp Xác thực đăng nhập & API Login")
    void testLoginIntegration_AuthenticateAgainstDatabase() throws Exception {
        LoginRequest loginReq = new LoginRequest("kh@gmail.com", "123456");

        mockMvc.perform(post("/api/auth/login")
                .contentType(MediaType.APPLICATION_JSON)
                .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().is2xxSuccessful());
    }

    @Test
    @DisplayName("TC-INT-03: Tích hợp Truy vấn & Lọc danh sách sản phẩm từ CSDL")
    void testProductFilterIntegration_QueryDatabase() throws Exception {
        mockMvc.perform(get("/api/products")
                .param("keyword", "Anessa")
                .param("minPrice", "200000")
                .param("maxPrice", "500000"))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("TC-INT-04: Tích hợp Thêm vào giỏ hàng & Ràng buộc tồn kho CSDL")
    void testAddToCartIntegration_StockConstraint() {
        Cart cart = cartService.addToCart(sampleUser.getId(), sampleProduct.getId(), 3);
        assertEquals(1, cart.getItems().size());
        assertEquals(3, cart.getItems().getFirst().getQuantity());

        assertThrows(IllegalArgumentException.class,
                () -> cartService.addToCart(sampleUser.getId(), sampleProduct.getId(), 8));
    }

    @Test
    @DisplayName("TC-INT-05: Tích hợp Đặt hàng (Transaction) -> Lưu Order, Trừ kho & Xóa giỏ hàng")
    void testPlaceOrderIntegration_TransactionSync() {
        cartService.addToCart(sampleUser.getId(), sampleProduct.getId(), 2);

        OrderRequest orderReq = new OrderRequest();
        orderReq.setCustomerName("Nguyễn Nam Khánh");
        orderReq.setPhone("0987654321");
        orderReq.setShippingAddress("Nam Từ Liêm, Hà Nội");

        Order createdOrder = orderService.placeOrder(sampleUser.getId(), orderReq);

        Order orderInDb = orderRepository.findById(createdOrder.getId()).orElseThrow();
        Product productInDb = productRepository.findById(sampleProduct.getId()).orElseThrow();
        Cart cartInDb = cartService.getCartByUserId(sampleUser.getId());

        assertEquals(OrderStatus.PENDING, orderInDb.getStatus());
        assertEquals(BigDecimal.valueOf(700000), orderInDb.getFinalAmount());
        assertEquals(8, productInDb.getStock());
        assertTrue(cartInDb.getItems().isEmpty());
    }

    @Test
    @DisplayName("TC-INT-06: Tích hợp Hủy đơn hàng -> Cập nhật CANCELLED & Hoàn trả tồn kho CSDL")
    void testCancelOrderIntegration_RestoreStockInDatabase() {
        cartService.addToCart(sampleUser.getId(), sampleProduct.getId(), 3);
        OrderRequest orderReq = new OrderRequest();
        orderReq.setShippingAddress("Hà Nội");
        Order order = orderService.placeOrder(sampleUser.getId(), orderReq);

        assertEquals(7, productRepository.findById(sampleProduct.getId()).orElseThrow().getStock());

        orderService.updateOrderStatus(order.getId(), OrderStatus.CANCELLED);

        Order cancelledOrder = orderRepository.findById(order.getId()).orElseThrow();
        Product restoredProduct = productRepository.findById(sampleProduct.getId()).orElseThrow();

        assertEquals(OrderStatus.CANCELLED, cancelledOrder.getStatus());
        assertEquals(10, restoredProduct.getStock());
    }

    @Test
    @DisplayName("TC-INT-07: Tích hợp Spring Security chặn truy cập trái phép vào /api/admin/**")
    void testSecurityIntegration_BlockUnauthorizedAdminAccess() throws Exception {
        mockMvc.perform(get("/api/admin/stats"))
                .andExpect(status().is4xxClientError()); // Trả về 401 hoặc 403
    }

    @Test
    @DisplayName("TC-INT-08: Tích hợp Luồng dữ liệu từ Giỏ hàng sang Chi tiết đơn hàng (OrderItems)")
    void testOrderItemsIntegration_PersistLineItems() {
        cartService.addToCart(sampleUser.getId(), sampleProduct.getId(), 4);
        OrderRequest req = new OrderRequest();
        req.setShippingAddress("Hà Nội");

        Order savedOrder = orderService.placeOrder(sampleUser.getId(), req);
        Order fetched = orderRepository.findById(savedOrder.getId()).orElseThrow();

        assertEquals(1, fetched.getItems().size());
        assertEquals("Kem chống nắng Anessa", fetched.getItems().getFirst().getProductName());
        assertEquals(4, fetched.getItems().getFirst().getQuantity());
    }

    @Test
    @DisplayName("TC-INT-09: Tích hợp API /api/ai/consult đọc danh mục từ CSDL & trả về gợi ý theo loại da")
    void testAiConsultApiIntegration_WithSkinType() throws Exception {
        String payload = """
                {
                    "skinType": "Da hỗn hợp",
                    "message": "Mình muốn tìm kem chống nắng anessa"
                }
                """;

        mockMvc.perform(post("/api/ai/consult")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").isNotEmpty());
    }

    @Test
    @DisplayName("TC-INT-10: Tích hợp API /api/ai/consult xử lý khi khách không chọn loại da (skinType rỗng)")
    void testAiConsultApiIntegration_WithoutSkinType() throws Exception {
        String payload = """
                {
                    "skinType": "",
                    "message": "Tư vấn sản phẩm dưỡng da bán chạy"
                }
                """;

        mockMvc.perform(post("/api/ai/consult")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").isNotEmpty());
    }

    @Test
    @DisplayName("TC-INT-11: Chỉ cho phép đánh giá sản phẩm sau khi đơn hàng đã DELIVERED")
    void testReviewRequiresDeliveredOrder() {
        ReviewRequest reviewReq = new ReviewRequest(5, "Rất tốt");
        assertFalse(reviewService.canUserReview(sampleUser.getId(), sampleProduct.getId()));
        assertThrows(IllegalArgumentException.class,
                () -> reviewService.addReview(sampleUser.getId(), sampleProduct.getId(), reviewReq));

        cartService.addToCart(sampleUser.getId(), sampleProduct.getId(), 1);
        OrderRequest orderReq = new OrderRequest("Khánh", "0987654321", "Hà Nội", null);
        Order order = orderService.placeOrder(sampleUser.getId(), orderReq);

        // Chưa DELIVERED thì vẫn chưa được đánh giá
        assertFalse(reviewService.canUserReview(sampleUser.getId(), sampleProduct.getId()));

        orderService.updateOrderStatus(order.getId(), OrderStatus.CONFIRMED);
        assertNotNull(order.getConfirmedAt());
        orderService.updateOrderStatus(order.getId(), OrderStatus.SHIPPING);
        assertNotNull(order.getShippingAt());
        orderService.updateOrderStatus(order.getId(), OrderStatus.DELIVERED);
        assertNotNull(order.getDeliveredAt());

        assertTrue(reviewService.canUserReview(sampleUser.getId(), sampleProduct.getId()));
        assertNotNull(reviewService.addReview(sampleUser.getId(), sampleProduct.getId(), reviewReq).getId());
    }

    @Test
    @DisplayName("TC-INT-12: Admin không được tạo sản phẩm trùng tên hoặc giá 0đ")
    void testAdminProductValidation() throws Exception {
        Role adminRole = roleRepository.findByName("ROLE_ADMIN")
                .orElseGet(() -> roleRepository.save(new Role("ROLE_ADMIN")));
        User admin = userRepository.findByEmail("admin@cosmetic.com").orElseGet(() -> {
            User u = new User();
            u.setEmail("admin@cosmetic.com");
            u.setFullName("Admin Test");
            u.setPassword("admin123");
            u.setActive(true);
            u.setRoles(Set.of(adminRole));
            return userRepository.save(u);
        });
        String adminToken = jwtService.generateToken(admin.getEmail(), "ADMIN");

        String zeroPricePayload = """
                {
                    "name": "Sản phẩm giá 0",
                    "price": 0,
                    "stock": 5
                }
                """;
        mockMvc.perform(post("/api/admin/products")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(zeroPricePayload))
                .andExpect(status().isBadRequest());

        String duplicatePayload = """
                {
                    "name": "kem chống nắng anessa",
                    "price": 350000,
                    "stock": 5
                }
                """;
        mockMvc.perform(post("/api/admin/products")
                .header("Authorization", "Bearer " + adminToken)
                .contentType(MediaType.APPLICATION_JSON)
                .content(duplicatePayload))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("TC-INT-13: Áp dụng mã voucher khi đặt hàng và báo tồn kho còn lại khi vượt số lượng")
    void testVoucherAndStockRemainingMessage() {
        Coupon voucher = new Coupon();
        voucher.setCode("TEST20");
        voucher.setDiscountType(DiscountType.PERCENT);
        voucher.setDiscountValue(BigDecimal.valueOf(20));
        voucher.setMinOrderAmount(BigDecimal.valueOf(100000));
        voucher.setMaxDiscountAmount(BigDecimal.valueOf(100000));
        voucher.setQuantity(5);
        voucher.setStartDate(LocalDateTime.now().minusDays(1));
        voucher.setEndDate(LocalDateTime.now().plusDays(10));
        voucher.setActive(true);
        couponRepository.save(voucher);

        IllegalArgumentException stockEx = assertThrows(IllegalArgumentException.class,
                () -> cartService.addToCart(sampleUser.getId(), sampleProduct.getId(), 15));
        assertTrue(stockEx.getMessage().contains("10"));

        cartService.addToCart(sampleUser.getId(), sampleProduct.getId(), 2);
        var preview = couponService.applyCoupon("TEST20", BigDecimal.valueOf(700000));
        assertEquals(BigDecimal.valueOf(100000), preview.get("discountAmount"));

        OrderRequest req = new OrderRequest("Khánh", "0987654321", "Hà Nội", "Giao nhanh", "TEST20");
        Order order = orderService.placeOrder(sampleUser.getId(), req);
        assertEquals(BigDecimal.valueOf(100000), order.getDiscountAmount());
        assertEquals(BigDecimal.valueOf(600000), order.getFinalAmount());
        assertNotNull(order.getCoupon());
        assertEquals("Giao nhanh", order.getNote());
    }

    @Test
    @DisplayName("TC-INT-14: AI chat trả về danh sách sản phẩm kèm hình ảnh và giá tiền")
    void testAiConsultReturnsProducts() throws Exception {
        String payload = """
                {
                    "skinType": "Da hỗn hợp",
                    "message": "Mình muốn tìm kem chống nắng anessa"
                }
                """;
        mockMvc.perform(post("/api/ai/consult")
                .contentType(MediaType.APPLICATION_JSON)
                .content(payload))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.reply").isNotEmpty())
                .andExpect(jsonPath("$.products[0].name").value("Kem chống nắng Anessa"))
                .andExpect(jsonPath("$.products[0].price").value(350000))
                .andExpect(jsonPath("$.products[0].imageUrl").isNotEmpty());
    }

    private String getOrCreateAdminToken() {
        Role adminRole = roleRepository.findByName("ROLE_ADMIN")
                .orElseGet(() -> roleRepository.save(new Role("ROLE_ADMIN")));
        User admin = userRepository.findByEmail("admin@cosmetic.com").orElseGet(() -> {
            User u = new User();
            u.setEmail("admin@cosmetic.com");
            u.setFullName("Admin Test");
            u.setPassword("admin123");
            u.setActive(true);
            u.setRoles(Set.of(adminRole));
            return userRepository.save(u);
        });
        return jwtService.generateToken(admin.getEmail(), "ADMIN");
    }

    @Test
    @DisplayName("TC-INT-15: Phân quyền Spring Security chặn Customer truy cập API quản trị đơn hàng & voucher")
    void testSecurity_CustomerBlockedFromAdminOrderAndCouponApis() throws Exception {
        String customerToken = jwtService.generateToken(sampleUser.getEmail(), "CUSTOMER");

        mockMvc.perform(get("/api/orders")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/orders/1/status")
                        .param("status", "DELIVERED")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/admin/coupons")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isForbidden());
    }

    @Test
    @DisplayName("TC-INT-16: Khách tự hủy đơn PENDING thành công, bị chặn hủy đơn CONFIRMED hoặc đơn người khác")
    void testCustomerCancelOrderApi() throws Exception {
        String customerToken = jwtService.generateToken(sampleUser.getEmail(), "CUSTOMER");
        User otherUser = userService.register(new RegisterRequest("Khách Khác", "other@gmail.com", "0911222333", "123456"));
        String otherToken = jwtService.generateToken(otherUser.getEmail(), "CUSTOMER");

        cartService.addToCart(sampleUser.getId(), sampleProduct.getId(), 2);
        Order order = orderService.placeOrder(sampleUser.getId(),
                new OrderRequest("Khánh", "0987654321", "Hà Nội", null));

        // Người khác không được hủy đơn của sampleUser
        mockMvc.perform(put("/api/orders/" + order.getId() + "/cancel")
                        .header("Authorization", "Bearer " + otherToken))
                .andExpect(status().isForbidden());

        // Chính chủ hủy đơn PENDING thành công & hoàn kho
        mockMvc.perform(put("/api/orders/" + order.getId() + "/cancel")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELLED"));

        assertEquals(10, productRepository.findById(sampleProduct.getId()).orElseThrow().getStock());

        // Đặt đơn mới, Admin xác nhận -> khách không được tự hủy nữa
        cartService.addToCart(sampleUser.getId(), sampleProduct.getId(), 1);
        Order confirmedOrder = orderService.placeOrder(sampleUser.getId(),
                new OrderRequest("Khánh", "0987654321", "Hà Nội", null));
        orderService.updateOrderStatus(confirmedOrder.getId(), OrderStatus.CONFIRMED);

        mockMvc.perform(put("/api/orders/" + confirmedOrder.getId() + "/cancel")
                        .header("Authorization", "Bearer " + customerToken))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("TC-INT-17: Tích hợp CRUD Voucher cho Admin & API áp dụng mã cho Khách hàng")
    void testVoucherCrudAndApplyApi() throws Exception {
        String adminToken = getOrCreateAdminToken();
        String customerToken = jwtService.generateToken(sampleUser.getEmail(), "CUSTOMER");

        String createJson = """
                {
                    "code": "SUMMER25",
                    "discountType": "PERCENT",
                    "discountValue": 25,
                    "minOrderAmount": 200000,
                    "maxDiscountAmount": 80000,
                    "quantity": 20,
                    "active": true
                }
                """;

        String createdResp = mockMvc.perform(post("/api/admin/coupons")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(createJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.code").value("SUMMER25"))
                .andReturn().getResponse().getContentAsString();
        long couponId = objectMapper.readTree(createdResp).get("id").asLong();

        mockMvc.perform(get("/api/coupons/available"))
                .andExpect(status().isOk());

        mockMvc.perform(post("/api/coupons/apply")
                        .header("Authorization", "Bearer " + customerToken)
                        .param("code", "SUMMER25")
                        .param("orderAmount", "400000"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.discountAmount").value(80000))
                .andExpect(jsonPath("$.finalAmount").value(320000));

        // Tắt voucher -> áp mã báo 400
        mockMvc.perform(patch("/api/admin/coupons/" + couponId + "/toggle")
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.active").value(false));

        mockMvc.perform(post("/api/coupons/apply")
                        .header("Authorization", "Bearer " + customerToken)
                        .param("code", "SUMMER25")
                        .param("orderAmount", "400000"))
                .andExpect(status().isBadRequest());

        mockMvc.perform(delete("/api/admin/coupons/" + couponId)
                        .header("Authorization", "Bearer " + adminToken))
                .andExpect(status().isOk());
    }

    @Test
    @DisplayName("TC-INT-18: API danh mục & thương hiệu công khai + Admin tạo sản phẩm kèm danh mục/thương hiệu")
    void testCategoriesBrandsAndProductAssignApi() throws Exception {
        String adminToken = getOrCreateAdminToken();

        mockMvc.perform(get("/api/categories"))
                .andExpect(status().isOk());
        mockMvc.perform(get("/api/brands"))
                .andExpect(status().isOk());

        String productJson = """
                {
                    "name": "Serum Vitamin C Test Integration",
                    "price": 420000,
                    "stock": 15,
                    "description": "Dưỡng sáng da"
                }
                """;
        mockMvc.perform(post("/api/admin/products")
                        .header("Authorization", "Bearer " + adminToken)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(productJson))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("Serum Vitamin C Test Integration"))
                .andExpect(jsonPath("$.price").value(420000));
    }

    @Test
    @DisplayName("TC-INT-19: API Checkout trả 400 (không 500) khi giỏ trống hoặc thiếu địa chỉ")
    void testCheckoutApiValidationErrorsReturn400() throws Exception {
        String customerToken = jwtService.generateToken(sampleUser.getEmail(), "CUSTOMER");

        // Giỏ hàng trống
        mockMvc.perform(post("/api/orders/checkout")
                        .header("Authorization", "Bearer " + customerToken)
                        .param("userId", String.valueOf(sampleUser.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingAddress\":\"Hà Nội\"}"))
                .andExpect(status().isBadRequest());

        // Có hàng nhưng thiếu địa chỉ
        cartService.addToCart(sampleUser.getId(), sampleProduct.getId(), 1);
        mockMvc.perform(post("/api/orders/checkout")
                        .header("Authorization", "Bearer " + customerToken)
                        .param("userId", String.valueOf(sampleUser.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"shippingAddress\":\"\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("TC-INT-20: API Admin đổi trạng thái chặn hủy khi SHIPPING và chặn chuyển ngược trạng thái")
    void testAdminOrderStatusRestrictionsApi() throws Exception {
        String adminToken = getOrCreateAdminToken();
        cartService.addToCart(sampleUser.getId(), sampleProduct.getId(), 1);
        Order order = orderService.placeOrder(sampleUser.getId(),
                new OrderRequest("Khánh", "0987654321", "Hà Nội", null));

        mockMvc.perform(put("/api/orders/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("status", "SHIPPING"))
                .andExpect(status().isOk());

        // Không cho hủy đơn đang giao
        mockMvc.perform(put("/api/orders/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("status", "CANCELLED"))
                .andExpect(status().isBadRequest());

        // Không cho chuyển ngược về PENDING
        mockMvc.perform(put("/api/orders/" + order.getId() + "/status")
                        .header("Authorization", "Bearer " + adminToken)
                        .param("status", "PENDING"))
                .andExpect(status().isBadRequest());
    }

    @Test
    @DisplayName("TC-INT-21: API Review xác thực đúng tài khoản JWT và chặn giả mạo userId")
    void testReviewApiUsesAuthenticatedUser() throws Exception {
        User buyer = userService.register(new RegisterRequest("Người Đã Mua", "buyer@gmail.com", "0912000111", "123456"));
        cartService.addToCart(buyer.getId(), sampleProduct.getId(), 1);
        Order order = orderService.placeOrder(buyer.getId(),
                new OrderRequest("Người Đã Mua", "0912000111", "Hà Nội", null));
        orderService.updateOrderStatus(order.getId(), OrderStatus.DELIVERED);

        // sampleUser chưa mua nhưng cố truyền userId của buyer -> vẫn bị chặn 400 nhờ lấy user từ JWT
        String unpurchasedToken = jwtService.generateToken(sampleUser.getEmail(), "CUSTOMER");
        mockMvc.perform(post("/api/reviews")
                        .header("Authorization", "Bearer " + unpurchasedToken)
                        .param("userId", String.valueOf(buyer.getId()))
                        .param("productId", String.valueOf(sampleProduct.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"comment\":\"Thử giả mạo\"}"))
                .andExpect(status().isBadRequest());

        // buyer đánh giá thành công -> 201 Created
        String buyerToken = jwtService.generateToken(buyer.getEmail(), "CUSTOMER");
        mockMvc.perform(post("/api/reviews")
                        .header("Authorization", "Bearer " + buyerToken)
                        .param("userId", String.valueOf(buyer.getId()))
                        .param("productId", String.valueOf(sampleProduct.getId()))
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"rating\":5,\"comment\":\"Rất tốt\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    @DisplayName("TC-INT-22: API Auth validate đăng ký chặt và đăng nhập trả về số điện thoại")
    void testAuthRegisterValidationAndLoginPhone() throws Exception {
        mockMvc.perform(post("/api/auth/register")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"fullName\":\"Test\",\"email\":\"bad-email\",\"password\":\"123\"}"))
                .andExpect(status().isBadRequest());

        LoginRequest loginReq = new LoginRequest("kh@gmail.com", "123456");
        mockMvc.perform(post("/api/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(loginReq)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.phone").value("0987654321"))
                .andExpect(jsonPath("$.token").isNotEmpty());
    }
}