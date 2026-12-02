package org.example.cosmeticshop.dto;

import org.example.cosmeticshop.entity.OrderStatus;
import java.math.BigDecimal;
import java.time.LocalDateTime;

public class OrderAdminDto {
    private Long id;
    private String orderCode;
    private String customerName;
    private String phone;
    private String shippingAddress;
    private String paymentMethod;
    private BigDecimal totalAmount;
    private BigDecimal finalAmount;
    private BigDecimal discountAmount;
    private OrderStatus status;
    private LocalDateTime createdAt;
    private LocalDateTime confirmedAt;
    private LocalDateTime shippingAt;
    private LocalDateTime deliveredAt;
    private LocalDateTime cancelledAt;
    private LocalDateTime updatedAt;
    private String note;
    private String couponCode;

    public OrderAdminDto() {}

    public OrderAdminDto(Long id, String orderCode, String customerName, String phone,
                         String shippingAddress, String paymentMethod, BigDecimal totalAmount,
                         BigDecimal finalAmount, BigDecimal discountAmount, OrderStatus status,
                         LocalDateTime createdAt) {
        this.id = id;
        this.orderCode = orderCode;
        this.customerName = customerName;
        this.phone = phone;
        this.shippingAddress = shippingAddress;
        this.paymentMethod = paymentMethod;
        this.totalAmount = totalAmount;
        this.finalAmount = finalAmount;
        this.discountAmount = discountAmount;
        this.status = status;
        this.createdAt = createdAt;
    }

    public OrderAdminDto(Long id, String orderCode, String customerName, String phone,
                         String shippingAddress, String paymentMethod, BigDecimal totalAmount,
                         BigDecimal finalAmount, BigDecimal discountAmount, OrderStatus status,
                         LocalDateTime createdAt, LocalDateTime confirmedAt, LocalDateTime shippingAt,
                         LocalDateTime deliveredAt, LocalDateTime cancelledAt, LocalDateTime updatedAt,
                         String note, String couponCode) {
        this(id, orderCode, customerName, phone, shippingAddress, paymentMethod, totalAmount, finalAmount, discountAmount, status, createdAt);
        this.confirmedAt = confirmedAt;
        this.shippingAt = shippingAt;
        this.deliveredAt = deliveredAt;
        this.cancelledAt = cancelledAt;
        this.updatedAt = updatedAt;
        this.note = note;
        this.couponCode = couponCode;
    }

    public Long getId() { return id; }
    public void setId(Long id) { this.id = id; }

    public String getOrderCode() { return orderCode; }
    public void setOrderCode(String orderCode) { this.orderCode = orderCode; }

    public String getCustomerName() { return customerName; }
    public void setCustomerName(String customerName) { this.customerName = customerName; }

    public String getPhone() { return phone; }
    public void setPhone(String phone) { this.phone = phone; }

    public String getShippingAddress() { return shippingAddress; }
    public void setShippingAddress(String shippingAddress) { this.shippingAddress = shippingAddress; }

    public String getPaymentMethod() { return paymentMethod; }
    public void setPaymentMethod(String paymentMethod) { this.paymentMethod = paymentMethod; }

    public BigDecimal getTotalAmount() { return totalAmount; }
    public void setTotalAmount(BigDecimal totalAmount) { this.totalAmount = totalAmount; }

    public BigDecimal getFinalAmount() { return finalAmount; }
    public void setFinalAmount(BigDecimal finalAmount) { this.finalAmount = finalAmount; }

    public BigDecimal getDiscountAmount() { return discountAmount; }
    public void setDiscountAmount(BigDecimal discountAmount) { this.discountAmount = discountAmount; }

    public OrderStatus getStatus() { return status; }
    public void setStatus(OrderStatus status) { this.status = status; }

    public LocalDateTime getCreatedAt() { return createdAt; }
    public void setCreatedAt(LocalDateTime createdAt) { this.createdAt = createdAt; }

    public LocalDateTime getConfirmedAt() { return confirmedAt; }
    public void setConfirmedAt(LocalDateTime confirmedAt) { this.confirmedAt = confirmedAt; }

    public LocalDateTime getShippingAt() { return shippingAt; }
    public void setShippingAt(LocalDateTime shippingAt) { this.shippingAt = shippingAt; }

    public LocalDateTime getDeliveredAt() { return deliveredAt; }
    public void setDeliveredAt(LocalDateTime deliveredAt) { this.deliveredAt = deliveredAt; }

    public LocalDateTime getCancelledAt() { return cancelledAt; }
    public void setCancelledAt(LocalDateTime cancelledAt) { this.cancelledAt = cancelledAt; }

    public LocalDateTime getUpdatedAt() { return updatedAt; }
    public void setUpdatedAt(LocalDateTime updatedAt) { this.updatedAt = updatedAt; }

    public String getNote() { return note; }
    public void setNote(String note) { this.note = note; }

    public String getCouponCode() { return couponCode; }
    public void setCouponCode(String couponCode) { this.couponCode = couponCode; }
}