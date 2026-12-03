package org.example.cosmeticshop.controller;

import org.example.cosmeticshop.dto.OrderAdminDto;
import org.example.cosmeticshop.dto.OrderRequest;
import org.example.cosmeticshop.entity.Order;
import org.example.cosmeticshop.entity.OrderStatus;
import org.example.cosmeticshop.entity.User;
import org.example.cosmeticshop.repository.UserRepository;
import org.example.cosmeticshop.service.OrderService;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api")
public class OrderController {

    private final OrderService orderService;
    private final UserRepository userRepository;

    public OrderController(OrderService orderService, UserRepository userRepository) {
        this.orderService = orderService;
        this.userRepository = userRepository;
    }

    // Đặt hàng mới (hỗ trợ cả /api/orders, /api/orders/checkout và nhận RequestBody nếu có hoặc request rỗng)
    @PostMapping({"/orders", "/orders/checkout"})
    public ResponseEntity<?> createOrder(
            @RequestParam Long userId,
            @RequestBody(required = false) OrderRequest request
    ) {
        try {
            if (request == null) {
                request = new OrderRequest();
            }
            Order order = orderService.placeOrder(userId, request);
            return ResponseEntity.ok(order);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    // Đề phòng frontend gọi Checkout bằng GET /api/orders/checkout?userId=...
    @GetMapping("/orders/checkout")
    public ResponseEntity<?> checkoutByGet(@RequestParam Long userId) {
        try {
            Order order = orderService.placeOrder(userId, new OrderRequest());
            return ResponseEntity.ok(order);
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    // Lấy toàn bộ đơn hàng (Hỗ trợ cả /api/admin/orders và /api/orders cho giao diện quản trị)
    @GetMapping({"/admin/orders", "/orders"})
    public ResponseEntity<List<OrderAdminDto>> getAllAdminOrders() {
        List<Order> orders = orderService.getAllOrders();

        List<OrderAdminDto> dtos = orders.stream().map(o -> {
            BigDecimal total = toBigDecimal(o.getTotalAmount());
            BigDecimal finalAmt = o.getFinalAmount() != null ? toBigDecimal(o.getFinalAmount()) : total;
            BigDecimal discount = toBigDecimal(o.getDiscountAmount());

            return new OrderAdminDto(
                    o.getId(),
                    o.getOrderCode(),
                    o.getCustomerName() != null ? o.getCustomerName() : (o.getUser() != null ? o.getUser().getFullName() : "Khách vãng lai"),
                    o.getPhone(),
                    o.getShippingAddress(),
                    o.getPaymentMethod() != null ? o.getPaymentMethod().name() : "COD",
                    total,
                    finalAmt,
                    discount,
                    o.getStatus(),
                    o.getCreatedAt(),
                    o.getConfirmedAt(),
                    o.getShippingAt(),
                    o.getDeliveredAt(),
                    o.getCancelledAt(),
                    o.getUpdatedAt(),
                    o.getNote(),
                    o.getCoupon() != null ? o.getCoupon().getCode() : null
            );
        }).toList();

        return ResponseEntity.ok(dtos);
    }

    // Lấy danh sách đơn của một khách hàng
    @GetMapping("/orders/user/{userId}")
    public ResponseEntity<List<Order>> getOrdersByUserId(@PathVariable Long userId) {
        return ResponseEntity.ok(orderService.getOrdersByUser(userId));
    }

    // Chi tiết một đơn hàng
    @GetMapping("/orders/{orderId}")
    public ResponseEntity<Order> getOrderById(@PathVariable Long orderId) {
        return ResponseEntity.ok(orderService.getOrderById(orderId));
    }

    // Khách hàng tự hủy đơn khi đơn vẫn đang ở trạng thái PENDING
    @PutMapping("/orders/{orderId}/cancel")
    public ResponseEntity<?> cancelOrderByCustomer(@PathVariable Long orderId, Authentication authentication) {
        try {
            Order order = orderService.getOrderById(orderId);
            if (authentication != null && authentication.isAuthenticated()) {
                User authUser = userRepository.findByEmail(authentication.getName()).orElse(null);
                boolean isAdmin = authentication.getAuthorities().stream()
                        .anyMatch(a -> "ROLE_ADMIN".equals(a.getAuthority()));
                if (!isAdmin && (authUser == null || order.getUser() == null
                        || !order.getUser().getId().equals(authUser.getId()))) {
                    return ResponseEntity.status(403).body("Bạn không có quyền hủy đơn hàng này!");
                }
            }
            if (order.getStatus() != OrderStatus.PENDING) {
                return ResponseEntity.badRequest().body("Chỉ có thể hủy đơn hàng khi đang ở trạng thái Chờ xác nhận!");
            }
            Order cancelled = orderService.updateOrderStatus(orderId, OrderStatus.CANCELLED);
            return ResponseEntity.ok(Map.of("message", "Đã hủy đơn hàng thành công!", "status", cancelled.getStatus()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    // Cập nhật trạng thái đơn hàng
    @PutMapping({"/admin/orders/{orderId}/status", "/orders/{orderId}/status"})
    public ResponseEntity<?> updateOrderStatus(@PathVariable Long orderId, @RequestParam OrderStatus status) {
        try {
            Order order = orderService.updateOrderStatus(orderId, status);
            return ResponseEntity.ok(Map.of("message", "Cập nhật trạng thái thành công!", "status", order.getStatus()));
        } catch (IllegalArgumentException | IllegalStateException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    // Chuyển đổi an toàn Double/BigDecimal sang BigDecimal cho DTO
    private BigDecimal toBigDecimal(Object val) {
        if (val == null) return BigDecimal.ZERO;
        if (val instanceof BigDecimal) return (BigDecimal) val;
        if (val instanceof Number) return BigDecimal.valueOf(((Number) val).doubleValue());
        try {
            return new BigDecimal(val.toString());
        } catch (Exception e) {
            return BigDecimal.ZERO;
        }
    }
}