package org.example.cosmeticshop.service;

import org.example.cosmeticshop.entity.Coupon;
import org.example.cosmeticshop.entity.DiscountType;
import org.example.cosmeticshop.repository.CouponRepository;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
public class CouponService {

    private final CouponRepository couponRepository;

    public CouponService(CouponRepository couponRepository) {
        this.couponRepository = couponRepository;
    }

    public List<Coupon> getAllCoupons() {
        return couponRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
    }

    public List<Coupon> getAvailableCoupons() {
        LocalDateTime now = LocalDateTime.now();
        return couponRepository.findAll(Sort.by(Sort.Direction.DESC, "id")).stream()
                .filter(Coupon::isActive)
                .filter(c -> c.getStartDate() == null || !c.getStartDate().isAfter(now))
                .filter(c -> c.getEndDate() == null || !c.getEndDate().isBefore(now))
                .filter(c -> c.getQuantity() == null || c.getQuantity() > 0)
                .toList();
    }

    public Map<String, Object> applyCoupon(String code, BigDecimal orderAmount) {
        if (code == null || code.trim().isEmpty()) {
            throw new IllegalArgumentException("Vui lòng nhập mã voucher!");
        }
        BigDecimal total = orderAmount != null ? orderAmount : BigDecimal.ZERO;
        Coupon coupon = couponRepository.findByCodeIgnoreCase(code.trim())
                .orElseThrow(() -> new IllegalArgumentException("Mã voucher '" + code.trim() + "' không tồn tại!"));

        LocalDateTime now = LocalDateTime.now();
        if (!coupon.isActive()) {
            throw new IllegalArgumentException("Mã voucher hiện đang tạm khóa!");
        }
        if (coupon.getStartDate() != null && coupon.getStartDate().isAfter(now)) {
            throw new IllegalArgumentException("Mã voucher chưa đến thời gian áp dụng!");
        }
        if (coupon.getEndDate() != null && coupon.getEndDate().isBefore(now)) {
            throw new IllegalArgumentException("Mã voucher đã hết hạn sử dụng!");
        }
        if (coupon.getQuantity() != null && coupon.getQuantity() <= 0) {
            throw new IllegalArgumentException("Mã voucher đã hết lượt sử dụng!");
        }
        if (coupon.getMinOrderAmount() != null && total.compareTo(coupon.getMinOrderAmount()) < 0) {
            throw new IllegalArgumentException(
                    "Đơn hàng cần đạt tối thiểu " + coupon.getMinOrderAmount().longValue() + "đ để áp dụng mã này!");
        }

        BigDecimal discountAmount;
        if (coupon.getDiscountType() == DiscountType.PERCENT) {
            discountAmount = total.multiply(coupon.getDiscountValue())
                    .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
            if (coupon.getMaxDiscountAmount() != null && discountAmount.compareTo(coupon.getMaxDiscountAmount()) > 0) {
                discountAmount = coupon.getMaxDiscountAmount();
            }
        } else {
            discountAmount = coupon.getDiscountValue();
        }

        if (discountAmount.compareTo(total) > 0) {
            discountAmount = total;
        }
        BigDecimal finalAmount = total.subtract(discountAmount);

        Map<String, Object> result = new LinkedHashMap<>();
        result.put("id", coupon.getId());
        result.put("code", coupon.getCode());
        result.put("discountType", coupon.getDiscountType());
        result.put("discountValue", coupon.getDiscountValue());
        result.put("minOrderAmount", coupon.getMinOrderAmount());
        result.put("maxDiscountAmount", coupon.getMaxDiscountAmount());
        result.put("discountAmount", discountAmount);
        result.put("finalAmount", finalAmount);
        result.put("message", "Áp dụng mã " + coupon.getCode() + " thành công!");
        return result;
    }

    @Transactional
    public Coupon createCoupon(Coupon req) {
        validateCouponInput(req, null);
        req.setCode(req.getCode().trim().toUpperCase());
        return couponRepository.save(req);
    }

    @Transactional
    public Coupon updateCoupon(Long id, Coupon req) {
        Coupon existing = couponRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy mã voucher ID: " + id));
        validateCouponInput(req, id);

        existing.setCode(req.getCode().trim().toUpperCase());
        existing.setDiscountType(req.getDiscountType());
        existing.setDiscountValue(req.getDiscountValue());
        existing.setMinOrderAmount(req.getMinOrderAmount());
        existing.setMaxDiscountAmount(req.getMaxDiscountAmount());
        existing.setQuantity(req.getQuantity());
        existing.setStartDate(req.getStartDate());
        existing.setEndDate(req.getEndDate());
        existing.setActive(req.isActive());
        return couponRepository.save(existing);
    }

    @Transactional
    public Coupon toggleCouponStatus(Long id) {
        Coupon coupon = couponRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy mã voucher ID: " + id));
        coupon.setActive(!coupon.isActive());
        return couponRepository.save(coupon);
    }

    @Transactional
    public void deleteCoupon(Long id) {
        if (!couponRepository.existsById(id)) {
            throw new IllegalArgumentException("Không tìm thấy mã voucher ID: " + id);
        }
        couponRepository.deleteById(id);
    }

    private void validateCouponInput(Coupon req, Long excludeId) {
        if (req.getCode() == null || req.getCode().trim().isEmpty()) {
            throw new IllegalArgumentException("Mã voucher không được để trống!");
        }
        String normalizedCode = req.getCode().trim();
        couponRepository.findByCodeIgnoreCase(normalizedCode).ifPresent(found -> {
            if (excludeId == null || !found.getId().equals(excludeId)) {
                throw new IllegalArgumentException("Mã voucher '" + normalizedCode.toUpperCase() + "' đã tồn tại!");
            }
        });
        if (req.getDiscountType() == null) {
            throw new IllegalArgumentException("Loại giảm giá không được để trống!");
        }
        if (req.getDiscountValue() == null || req.getDiscountValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Giá trị giảm phải lớn hơn 0!");
        }
        if (req.getDiscountType() == DiscountType.PERCENT
                && req.getDiscountValue().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new IllegalArgumentException("Phần trăm giảm giá không được vượt quá 100%!");
        }
        if (req.getMinOrderAmount() != null && req.getMinOrderAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Đơn tối thiểu không được âm!");
        }
        if (req.getMaxDiscountAmount() != null && req.getMaxDiscountAmount().compareTo(BigDecimal.ZERO) < 0) {
            throw new IllegalArgumentException("Mức giảm tối đa không được âm!");
        }
        if (req.getQuantity() != null && req.getQuantity() < 0) {
            throw new IllegalArgumentException("Số lượng lượt dùng không được âm!");
        }
        if (req.getStartDate() != null && req.getEndDate() != null && req.getEndDate().isBefore(req.getStartDate())) {
            throw new IllegalArgumentException("Ngày kết thúc phải sau ngày bắt đầu!");
        }
    }
}
