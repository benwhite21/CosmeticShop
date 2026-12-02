package org.example.cosmeticshop.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.example.cosmeticshop.entity.Cart;
import org.example.cosmeticshop.entity.Coupon;
import org.example.cosmeticshop.service.CartService;
import org.example.cosmeticshop.service.CouponService;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.math.BigDecimal;
import java.util.List;

@RestController
@RequestMapping("/api/coupons")
@Tag(name = "Coupon Controller", description = "Kiểm tra và áp dụng mã giảm giá (voucher)")
public class CouponController {

    private final CouponService couponService;
    private final CartService cartService;

    public CouponController(CouponService couponService, CartService cartService) {
        this.couponService = couponService;
        this.cartService = cartService;
    }

    @Operation(summary = "Lấy danh sách voucher khả dụng cho khách hàng")
    @GetMapping("/available")
    public ResponseEntity<List<Coupon>> getAvailableCoupons() {
        return ResponseEntity.ok(couponService.getAvailableCoupons());
    }

    @Operation(summary = "Kiểm tra và tính số tiền giảm của mã voucher")
    @PostMapping("/apply")
    public ResponseEntity<?> applyCoupon(@RequestParam String code,
                                         @RequestParam(required = false) Long userId,
                                         @RequestParam(required = false) BigDecimal orderAmount) {
        try {
            BigDecimal amountToCheck = orderAmount;
            if (amountToCheck == null && userId != null) {
                Cart cart = cartService.getCartByUserId(userId);
                double sum = cart.getItems().stream()
                        .mapToDouble(item -> item.getSubtotal() != null ? item.getSubtotal() : 0.0)
                        .sum();
                amountToCheck = BigDecimal.valueOf(sum);
            }
            return ResponseEntity.ok(couponService.applyCoupon(code, amountToCheck));
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }
}
