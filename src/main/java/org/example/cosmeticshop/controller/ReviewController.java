package org.example.cosmeticshop.controller;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.example.cosmeticshop.dto.ReviewRequest;
import org.example.cosmeticshop.entity.Review;
import org.example.cosmeticshop.entity.User;
import org.example.cosmeticshop.repository.UserRepository;
import org.example.cosmeticshop.service.ReviewService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.Map;

@RestController
@RequestMapping("/api/reviews")
@Tag(name = "Review Controller", description = "Quản lý đánh giá và nhận xét sản phẩm")
public class ReviewController {

    private final ReviewService reviewService;
    private final UserRepository userRepository;

    public ReviewController(ReviewService reviewService, UserRepository userRepository) {
        this.reviewService = reviewService;
        this.userRepository = userRepository;
    }

    @Operation(summary = "Thêm đánh giá mới cho sản phẩm")
    @PostMapping
    public ResponseEntity<?> addReview(@RequestParam Long userId,
                                       @RequestParam Long productId,
                                       @RequestBody ReviewRequest request,
                                       Authentication authentication) {
        try {
            Long effectiveUserId = userId;
            if (authentication != null && authentication.isAuthenticated()) {
                User authUser = userRepository.findByEmail(authentication.getName()).orElse(null);
                if (authUser != null) {
                    effectiveUserId = authUser.getId();
                }
            }
            Review review = reviewService.addReview(effectiveUserId, productId, request);
            return ResponseEntity.status(HttpStatus.CREATED).body(review);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(e.getMessage());
        }
    }

    @Operation(summary = "Kiểm tra người dùng đã mua và nhận hàng để được phép đánh giá chưa")
    @GetMapping("/can-review")
    public ResponseEntity<Map<String, Boolean>> canReview(@RequestParam Long userId,
                                                          @RequestParam Long productId) {
        return ResponseEntity.ok(Map.of("canReview", reviewService.canUserReview(userId, productId)));
    }

    @Operation(summary = "Lấy danh sách tất cả đánh giá của một sản phẩm")
    @GetMapping("/product/{productId}")
    public ResponseEntity<List<Review>> getReviewsByProduct(@PathVariable Long productId) {
        return ResponseEntity.ok(reviewService.getReviewsByProduct(productId));
    }
}