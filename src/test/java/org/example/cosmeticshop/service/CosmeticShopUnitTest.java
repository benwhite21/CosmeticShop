package org.example.cosmeticshop.service;

import org.example.cosmeticshop.dto.LoginRequest;
import org.example.cosmeticshop.dto.OrderRequest;
import org.example.cosmeticshop.dto.RegisterRequest;
import org.example.cosmeticshop.dto.ReviewRequest;
import org.example.cosmeticshop.entity.*;
import org.example.cosmeticshop.repository.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class CosmeticShopUnitTest {

    @Mock private UserRepository userRepository;
    @Mock private RoleRepository roleRepository;
    @Mock private ProductRepository productRepository;
    @Mock private CartRepository cartRepository;
    @Mock private OrderRepository orderRepository;
    @Mock private CouponRepository couponRepository;
    @Mock private ReviewRepository reviewRepository;

    @InjectMocks private UserService userService;
    @InjectMocks private ProductService productService;
    @InjectMocks private CartService cartService;
    @InjectMocks private OrderService orderService;
    @InjectMocks private CouponService couponService;
    @InjectMocks private ReviewService reviewService;

    @BeforeEach
    void wireDependencies() {
        ReflectionTestUtils.setField(orderService, "cartService", cartService);
    }

    // ==================== 1. f_auth_login - UserService.login (5 TCs) ====================
    @Test @DisplayName("UTCID01 - Đăng nhập với Email null")
    void testLogin_EmailNull() {
        assertThrows(IllegalArgumentException.class,
                () -> userService.login(null, "123456"));
    }

    @Test @DisplayName("UTCID02 - Đăng nhập với Email rỗng")
    void testLogin_EmailEmpty() {
        assertThrows(IllegalArgumentException.class,
                () -> userService.login("", "123456"));
    }

    @Test @DisplayName("UTCID03 - Đăng nhập với Email không tồn tại")
    void testLogin_EmailNotFound() {
        when(userRepository.findByEmail("notfound@gmail.com")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
                () -> userService.login("notfound@gmail.com", "123456"));
    }

    @Test @DisplayName("UTCID04 - Đăng nhập sai mật khẩu")
    void testLogin_WrongPassword() {
        User user = new User();
        user.setEmail("customer@gmail.com");
        user.setPassword("123456");
        user.setActive(true);

        when(userRepository.findByEmail("customer@gmail.com")).thenReturn(Optional.of(user));
        assertThrows(IllegalArgumentException.class,
                () -> userService.login("customer@gmail.com", "saipass"));
    }

    @Test @DisplayName("UTCID05 - Đăng nhập thành công")
    void testLogin_Success() {
        User user = new User();
        user.setEmail("customer@gmail.com");
        user.setPassword("123456");
        user.setActive(true);

        when(userRepository.findByEmail("customer@gmail.com")).thenReturn(Optional.of(user));
        User loggedIn = userService.login(new LoginRequest("customer@gmail.com", "123456"));
        assertEquals("customer@gmail.com", loggedIn.getEmail());
    }

    // ==================== 2. f_user_register - UserService.register (5 TCs) ====================
    @Test @DisplayName("UTCID06 - RegisterRequest null")
    void testRegister_NullRequest() {
        assertThrows(IllegalArgumentException.class, () -> userService.register((RegisterRequest) null));
    }

    @Test @DisplayName("UTCID07 - Đăng ký với Email đã tồn tại")
    void testRegister_DuplicateEmail() {
        RegisterRequest req = new RegisterRequest("Nguyen Van A", "existed@gmail.com", "0912345678", "123456");
        when(userRepository.existsByEmail("existed@gmail.com")).thenReturn(true);

        assertThrows(IllegalArgumentException.class, () -> userService.register(req));
    }

    @Test @DisplayName("UTCID08 - Đăng ký bỏ trống Email")
    void testRegister_EmptyEmail() {
        RegisterRequest req = new RegisterRequest("Nguyen Van A", "", "0912345678", "123456");
        assertThrows(IllegalArgumentException.class, () -> userService.register(req));
    }

    @Test @DisplayName("UTCID09 - Đăng ký bỏ trống Mật khẩu")
    void testRegister_EmptyPassword() {
        RegisterRequest req = new RegisterRequest("Nguyen Van A", "newuser@gmail.com", "0912345678", "");
        assertThrows(IllegalArgumentException.class, () -> userService.register(req));
    }

    @Test @DisplayName("UTCID10 - Đăng ký tài khoản hợp lệ thành công")
    void testRegister_Success() {
        RegisterRequest req = new RegisterRequest("Nguyen Van A", "newuser@gmail.com", "0912345678", "12345678");
        Role role = new Role("ROLE_CUSTOMER");

        when(userRepository.existsByEmail("newuser@gmail.com")).thenReturn(false);
        when(roleRepository.findByName("ROLE_CUSTOMER")).thenReturn(Optional.of(role));
        when(userRepository.save(any(User.class))).thenAnswer(inv -> {
            User u = inv.getArgument(0);
            u.setId(1L);
            return u;
        });

        User saved = userService.register(req);
        assertNotNull(saved.getId());
        assertEquals("newuser@gmail.com", saved.getEmail());
    }

    // ==================== 3. ProductService (5 TCs) ====================
    @Test @DisplayName("UTCID11 - Thêm sản phẩm với giá âm")
    void testAddProduct_NegativePrice() {
        assertThrows(IllegalArgumentException.class,
                () -> productService.addProduct("Son môi", "son-moi", "Mô tả", -10000, 10, "Son"));
    }

    @Test @DisplayName("UTCID12 - Thêm sản phẩm với giá biên = 0 bị từ chối")
    void testAddProduct_ZeroPrice() {
        assertThrows(IllegalArgumentException.class,
                () -> productService.addProduct("Quà tặng", "qua-tang", "Mô tả", 0, 5, "Quà"));
    }

    @Test @DisplayName("UTCID12B - Thêm sản phẩm trùng tên bị từ chối")
    void testAddProduct_DuplicateName() {
        when(productRepository.existsByNameIgnoreCase("Son môi M.A.C")).thenReturn(true);
        assertThrows(IllegalArgumentException.class,
                () -> productService.addProduct("Son môi M.A.C", "son-mac", "Mô tả", 250000, 10, "Son"));
    }

    @Test @DisplayName("UTCID13 - Thêm sản phẩm hợp lệ thành công")
    void testAddProduct_Success() {
        when(productRepository.save(any(Product.class))).thenAnswer(inv -> inv.getArgument(0));
        Product p = productService.addProduct("Kem chống nắng Anessa", "anessa", "Chống nắng", 200000, 15, "Skincare");
        assertEquals("Kem chống nắng Anessa", p.getName());
        assertEquals(15, p.getStock());
    }

    @Test @DisplayName("UTCID14 - Thêm sản phẩm với tồn kho âm")
    void testAddProduct_NegativeStock() {
        assertThrows(IllegalArgumentException.class,
                () -> productService.addProduct("Sữa rửa mặt", "srm", "Mô tả", 150000, -1, "Skincare"));
    }

    @Test @DisplayName("UTCID15 - Tìm kiếm sản phẩm theo ID không tồn tại")
    void testGetProductById_NotFound() {
        when(productRepository.findById(999L)).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class,
                () -> productService.getProductById(999L));
    }

    // ==================== 4. f_cart_checkStock - CartService.addToCart (5 TCs) ====================
    @Test @DisplayName("UTCID16 - Thêm vào giỏ số lượng = 0")
    void testAddToCart_ZeroQuantity() {
        assertThrows(IllegalArgumentException.class,
                () -> cartService.addToCart(1L, 1L, 0));
    }

    @Test @DisplayName("UTCID17 - Thêm vào giỏ số lượng = 1 (biên dưới)")
    void testAddToCart_MinBoundary() {
        Product p = new Product();
        p.setId(1L);
        p.setStock(5);

        Cart cart = new Cart();
        cart.setItems(new ArrayList<>());

        when(productRepository.findById(1L)).thenReturn(Optional.of(p));
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        Cart updated = cartService.addToCart(1L, 1L, 1);
        assertEquals(1, updated.getItems().size());
    }

    @Test @DisplayName("UTCID18 - Thêm vào giỏ số lượng = 3 (bình thường)")
    void testAddToCart_NormalQuantity() {
        Product p = new Product();
        p.setId(1L);
        p.setStock(5);

        Cart cart = new Cart();
        cart.setItems(new ArrayList<>());

        when(productRepository.findById(1L)).thenReturn(Optional.of(p));
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        Cart updated = cartService.addToCart(1L, 1L, 3);
        assertEquals(3, updated.getItems().get(0).getQuantity());
    }

    @Test @DisplayName("UTCID19 - Thêm vào giỏ số lượng = 5 (bằng tồn kho)")
    void testAddToCart_MaxBoundary() {
        Product p = new Product();
        p.setId(1L);
        p.setStock(5);

        Cart cart = new Cart();
        cart.setItems(new ArrayList<>());

        when(productRepository.findById(1L)).thenReturn(Optional.of(p));
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(cartRepository.save(any(Cart.class))).thenAnswer(inv -> inv.getArgument(0));

        Cart updated = cartService.addToCart(1L, 1L, 5);
        assertEquals(5, updated.getItems().get(0).getQuantity());
    }

    @Test @DisplayName("UTCID20 - Thêm vào giỏ số lượng = 6 (vượt tồn kho)")
    void testAddToCart_ExceedStock() {
        Product p = new Product();
        p.setId(1L);
        p.setStock(5);

        when(productRepository.findById(1L)).thenReturn(Optional.of(p));
        assertThrows(IllegalArgumentException.class,
                () -> cartService.addToCart(1L, 1L, 6));
    }

    // ==================== 5. OrderService (5 TCs) ====================
    @Test @DisplayName("UTCID21 - Tạo đơn hàng khi giỏ hàng rỗng")
    void testCreateOrder_EmptyItems() {
        assertThrows(IllegalArgumentException.class,
                () -> orderService.createOrder(1L, "Khánh", "0912345678", "Hà Nội", PaymentMethod.COD, Collections.emptyList()));
    }

    @Test @DisplayName("UTCID22 - Đặt hàng vượt quá tồn kho")
    void testCreateOrder_InsufficientStock() {
        Product p = new Product();
        p.setId(1L);
        p.setPrice(BigDecimal.valueOf(200000));
        p.setStock(2);

        CartItem item = new CartItem();
        item.setProduct(p);
        item.setQuantity(5);

        assertThrows(IllegalArgumentException.class,
                () -> orderService.createOrder(1L, "Khánh", "0912345678", "Hà Nội", PaymentMethod.COD, List.of(item)));
    }

    @Test @DisplayName("UTCID23 - Đặt hàng COD thành công và trừ tồn kho")
    void testCreateOrder_Success() {
        Product p = new Product();
        p.setId(1L);
        p.setPrice(BigDecimal.valueOf(200000));
        p.setStock(10);

        CartItem item = new CartItem();
        item.setProduct(p);
        item.setQuantity(2);

        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order order = orderService.createOrder(1L, "Khánh", "0912345678", "Hà Nội", PaymentMethod.COD, List.of(item));
        assertEquals(OrderStatus.PENDING, order.getStatus());
        assertEquals(400000.0, order.getTotalAmount());
        assertEquals(8, p.getStock());
    }

    @Test @DisplayName("UTCID24 - Hủy đơn hàng hoàn trả lại tồn kho")
    void testCancelOrder_RestoreStock() {
        Product p = new Product();
        p.setId(1L);
        p.setStock(8);

        OrderItem oi = new OrderItem();
        oi.setProduct(p);
        oi.setQuantity(2);

        Order order = new Order();
        order.setId(1L);
        order.setStatus(OrderStatus.PENDING);
        order.setItems(List.of(oi));

        when(orderRepository.findById(1L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order updated = orderService.updateOrderStatus(1L, OrderStatus.CANCELLED);
        assertEquals(OrderStatus.CANCELLED, updated.getStatus());
        assertEquals(10, p.getStock());
    }

    @Test @DisplayName("UTCID25 - Đặt hàng áp dụng mã giảm giá không tồn tại")
    void testPlaceOrder_InvalidCoupon() {
        User user = new User();
        user.setId(1L);
        user.setFullName("Khánh");

        Product p = new Product();
        p.setId(1L);
        p.setName("Son");
        p.setPrice(BigDecimal.valueOf(200000));
        p.setStock(5);

        CartItem ci = new CartItem();
        ci.setProduct(p);
        ci.setQuantity(1);

        Cart cart = new Cart();
        cart.setItems(new ArrayList<>(List.of(ci)));

        OrderRequest req = new OrderRequest();
        req.setShippingAddress("Hà Nội");
        req.setCouponCode("GIAM50K_SAI");

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(couponRepository.findByCodeIgnoreCase("GIAM50K_SAI")).thenReturn(Optional.empty());

        assertThrows(IllegalArgumentException.class,
                () -> orderService.placeOrder(1L, req));
    }

    @Test @DisplayName("UTCID26 - Không cho hủy đơn khi đang giao (SHIPPING) hoặc đã thanh toán VNPAY")
    void testCancelOrder_BlockedWhenShippingOrBankingConfirmed() {
        Order shippingOrder = new Order();
        shippingOrder.setId(2L);
        shippingOrder.setStatus(OrderStatus.SHIPPING);
        shippingOrder.setPaymentMethod(PaymentMethod.COD);

        when(orderRepository.findById(2L)).thenReturn(Optional.of(shippingOrder));
        assertThrows(IllegalStateException.class,
                () -> orderService.updateOrderStatus(2L, OrderStatus.CANCELLED));

        Order bankingConfirmedOrder = new Order();
        bankingConfirmedOrder.setId(3L);
        bankingConfirmedOrder.setStatus(OrderStatus.CONFIRMED);
        bankingConfirmedOrder.setPaymentMethod(PaymentMethod.BANKING);

        when(orderRepository.findById(3L)).thenReturn(Optional.of(bankingConfirmedOrder));
        assertThrows(IllegalStateException.class,
                () -> orderService.updateOrderStatus(3L, OrderStatus.CANCELLED));
    }

    @Test @DisplayName("UTCID27 - Chặn chuyển ngược trạng thái & tự điền mốc thời gian trung gian khi nhảy bước")
    void testUpdateOrderStatus_BackwardBlockedAndBackfillTimestamps() {
        Order shippingOrder = new Order();
        shippingOrder.setId(4L);
        shippingOrder.setStatus(OrderStatus.SHIPPING);
        when(orderRepository.findById(4L)).thenReturn(Optional.of(shippingOrder));

        assertThrows(IllegalStateException.class,
                () -> orderService.updateOrderStatus(4L, OrderStatus.CONFIRMED));

        Order pendingOrder = new Order();
        pendingOrder.setId(5L);
        pendingOrder.setStatus(OrderStatus.PENDING);
        when(orderRepository.findById(5L)).thenReturn(Optional.of(pendingOrder));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order delivered = orderService.updateOrderStatus(5L, OrderStatus.DELIVERED);
        assertEquals(OrderStatus.DELIVERED, delivered.getStatus());
        assertNotNull(delivered.getConfirmedAt());
        assertNotNull(delivered.getShippingAt());
        assertNotNull(delivered.getDeliveredAt());
    }

    @Test @DisplayName("UTCID28 - Đặt hàng thiếu địa chỉ giao hàng báo lỗi")
    void testPlaceOrder_BlankAddress() {
        User user = new User();
        user.setId(1L);
        user.setFullName("Khánh");

        Product p = new Product();
        p.setId(1L);
        p.setName("Son");
        p.setPrice(BigDecimal.valueOf(200000));
        p.setStock(5);

        CartItem ci = new CartItem();
        ci.setProduct(p);
        ci.setQuantity(1);

        Cart cart = new Cart();
        cart.setItems(new ArrayList<>(List.of(ci)));

        when(userRepository.findById(1L)).thenReturn(Optional.of(user));
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));

        OrderRequest req = new OrderRequest("Khánh", "0912345678", "   ", null);
        assertThrows(IllegalArgumentException.class, () -> orderService.placeOrder(1L, req));
    }

    @Test @DisplayName("UTCID29 - Hủy đơn có voucher hoàn trả cả tồn kho lẫn lượt dùng voucher")
    void testCancelOrder_RestoresStockAndCouponQuantity() {
        Product p = new Product();
        p.setId(1L);
        p.setStock(5);

        OrderItem oi = new OrderItem();
        oi.setProduct(p);
        oi.setQuantity(2);

        Coupon coupon = new Coupon();
        coupon.setId(1L);
        coupon.setCode("SALE50K");
        coupon.setQuantity(9);

        Order order = new Order();
        order.setId(10L);
        order.setStatus(OrderStatus.PENDING);
        order.setItems(List.of(oi));
        order.setCoupon(coupon);

        when(orderRepository.findById(10L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        Order cancelled = orderService.updateOrderStatus(10L, OrderStatus.CANCELLED);
        assertEquals(OrderStatus.CANCELLED, cancelled.getStatus());
        assertEquals(7, p.getStock());
        assertEquals(10, coupon.getQuantity());
        assertNotNull(cancelled.getCancelledAt());
    }

    // ==================== 6. CouponService (3 TCs) ====================
    @Test @DisplayName("UTCID30 - Từ chối voucher hết hạn, chưa đến giờ, hết lượt hoặc chưa đạt đơn tối thiểu")
    void testApplyCoupon_InvalidConditions() {
        Coupon expired = new Coupon();
        expired.setCode("EXPIRED");
        expired.setActive(true);
        expired.setEndDate(LocalDateTime.now().minusDays(1));
        when(couponRepository.findByCodeIgnoreCase("EXPIRED")).thenReturn(Optional.of(expired));
        assertThrows(IllegalArgumentException.class,
                () -> couponService.applyCoupon("EXPIRED", BigDecimal.valueOf(500000)));

        Coupon future = new Coupon();
        future.setCode("FUTURE");
        future.setActive(true);
        future.setStartDate(LocalDateTime.now().plusDays(2));
        when(couponRepository.findByCodeIgnoreCase("FUTURE")).thenReturn(Optional.of(future));
        assertThrows(IllegalArgumentException.class,
                () -> couponService.applyCoupon("FUTURE", BigDecimal.valueOf(500000)));

        Coupon outOfUses = new Coupon();
        outOfUses.setCode("EMPTY");
        outOfUses.setActive(true);
        outOfUses.setQuantity(0);
        when(couponRepository.findByCodeIgnoreCase("EMPTY")).thenReturn(Optional.of(outOfUses));
        assertThrows(IllegalArgumentException.class,
                () -> couponService.applyCoupon("EMPTY", BigDecimal.valueOf(500000)));

        Coupon minOrder = new Coupon();
        minOrder.setCode("MIN300K");
        minOrder.setActive(true);
        minOrder.setMinOrderAmount(BigDecimal.valueOf(300000));
        when(couponRepository.findByCodeIgnoreCase("MIN300K")).thenReturn(Optional.of(minOrder));
        assertThrows(IllegalArgumentException.class,
                () -> couponService.applyCoupon("MIN300K", BigDecimal.valueOf(200000)));
    }

    @Test @DisplayName("UTCID31 - Tính đúng giảm giá PERCENT (giới hạn maxDiscount) và FIXED_AMOUNT")
    void testApplyCoupon_PercentAndFixedCalculation() {
        Coupon pct = new Coupon();
        pct.setId(1L);
        pct.setCode("PCT20");
        pct.setDiscountType(DiscountType.PERCENT);
        pct.setDiscountValue(BigDecimal.valueOf(20));
        pct.setMaxDiscountAmount(BigDecimal.valueOf(50000));
        pct.setActive(true);
        when(couponRepository.findByCodeIgnoreCase("PCT20")).thenReturn(Optional.of(pct));

        Map<String, Object> pctRes = couponService.applyCoupon("PCT20", BigDecimal.valueOf(400000));
        assertEquals(BigDecimal.valueOf(50000), pctRes.get("discountAmount"));
        assertEquals(BigDecimal.valueOf(350000), pctRes.get("finalAmount"));

        Coupon fixed = new Coupon();
        fixed.setId(2L);
        fixed.setCode("FIX100K");
        fixed.setDiscountType(DiscountType.FIXED_AMOUNT);
        fixed.setDiscountValue(BigDecimal.valueOf(100000));
        fixed.setActive(true);
        when(couponRepository.findByCodeIgnoreCase("FIX100K")).thenReturn(Optional.of(fixed));

        Map<String, Object> fixedRes = couponService.applyCoupon("FIX100K", BigDecimal.valueOf(80000));
        assertEquals(BigDecimal.valueOf(80000), fixedRes.get("discountAmount"));
        assertEquals(BigDecimal.ZERO, fixedRes.get("finalAmount"));
    }

    @Test @DisplayName("UTCID32 - Tạo voucher trùng mã hoặc phần trăm > 100% bị từ chối")
    void testCreateCoupon_Validation() {
        Coupon existing = new Coupon();
        existing.setId(1L);
        existing.setCode("SALE50K");
        when(couponRepository.findByCodeIgnoreCase("sale50k")).thenReturn(Optional.of(existing));

        Coupon dup = new Coupon();
        dup.setCode("sale50k");
        dup.setDiscountType(DiscountType.FIXED_AMOUNT);
        dup.setDiscountValue(BigDecimal.valueOf(50000));
        assertThrows(IllegalArgumentException.class, () -> couponService.createCoupon(dup));

        Coupon over100 = new Coupon();
        over100.setCode("OVER100");
        over100.setDiscountType(DiscountType.PERCENT);
        over100.setDiscountValue(BigDecimal.valueOf(120));
        when(couponRepository.findByCodeIgnoreCase("OVER100")).thenReturn(Optional.empty());
        assertThrows(IllegalArgumentException.class, () -> couponService.createCoupon(over100));
    }

    // ==================== 7. ReviewService & Stock Message (2 TCs) ====================
    @Test @DisplayName("UTCID33 - Kiểm tra điều kiện sao (1..5) và đã nhận hàng (DELIVERED) khi đánh giá")
    void testReviewService_ValidationAndEligibility() {
        assertThrows(IllegalArgumentException.class,
                () -> reviewService.addReview(1L, 1L, new ReviewRequest(6, "Quá sao")));

        User u = new User();
        u.setId(1L);
        Product p = new Product();
        p.setId(2L);

        when(userRepository.findById(1L)).thenReturn(Optional.of(u));
        when(productRepository.findById(2L)).thenReturn(Optional.of(p));
        when(orderRepository.existsPurchasedProductWithStatus(1L, 2L, OrderStatus.DELIVERED)).thenReturn(false);

        assertThrows(IllegalArgumentException.class,
                () -> reviewService.addReview(1L, 2L, new ReviewRequest(5, "Chưa mua")));

        when(orderRepository.existsPurchasedProductWithStatus(1L, 2L, OrderStatus.DELIVERED)).thenReturn(true);
        when(reviewRepository.save(any(Review.class))).thenAnswer(inv -> inv.getArgument(0));
        Review saved = reviewService.addReview(1L, 2L, new ReviewRequest(5, "Rất hài lòng"));
        assertEquals(5, saved.getRating());
    }

    @Test @DisplayName("UTCID34 - Thông báo tồn kho còn lại chính xác khi hết hàng hoặc cập nhật vượt kho")
    void testCartStockMessages() {
        Product outOfStock = new Product();
        outOfStock.setId(9L);
        outOfStock.setName("Kem chống nắng hết hàng");
        outOfStock.setStock(0);
        when(productRepository.findById(9L)).thenReturn(Optional.of(outOfStock));

        IllegalArgumentException zeroEx = assertThrows(IllegalArgumentException.class,
                () -> cartService.addToCart(1L, 9L, 1));
        assertTrue(zeroEx.getMessage().contains("0"));

        Product lowStock = new Product();
        lowStock.setId(10L);
        lowStock.setName("Serum B5");
        lowStock.setStock(4);
        Cart cart = new Cart();
        cart.setItems(new ArrayList<>());
        when(cartRepository.findByUserId(1L)).thenReturn(Optional.of(cart));
        when(productRepository.findById(10L)).thenReturn(Optional.of(lowStock));

        IllegalArgumentException updateEx = assertThrows(IllegalArgumentException.class,
                () -> cartService.updateQuantity(1L, 10L, 7));
        assertTrue(updateEx.getMessage().contains("4"));
    }
}