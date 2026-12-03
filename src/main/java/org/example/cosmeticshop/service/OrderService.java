package org.example.cosmeticshop.service;

import org.example.cosmeticshop.dto.OrderRequest;
import org.example.cosmeticshop.entity.*;
import org.example.cosmeticshop.repository.CouponRepository;
import org.example.cosmeticshop.repository.OrderRepository;
import org.example.cosmeticshop.repository.ProductRepository;
import org.example.cosmeticshop.repository.UserRepository;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicLong;

@Service
public class OrderService {

    private OrderRepository orderRepository;
    private ProductRepository productRepository;
    private UserRepository userRepository;
    private CartService cartService;
    private CouponRepository couponRepository;

    private final List<Order> memoryOrders = new ArrayList<>();
    private final AtomicLong orderIdGen = new AtomicLong(1);

    public OrderService() {}

    public OrderService(ProductService productService) {
        // Constructor tương thích với unit test bộ nhớ tạm
    }

    public OrderService(OrderRepository orderRepository,
                        ProductRepository productRepository,
                        UserRepository userRepository,
                        CartService cartService) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.cartService = cartService;
    }

    @Autowired
    public OrderService(OrderRepository orderRepository,
                        ProductRepository productRepository,
                        UserRepository userRepository,
                        CartService cartService,
                        CouponRepository couponRepository) {
        this.orderRepository = orderRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.cartService = cartService;
        this.couponRepository = couponRepository;
    }

    // Lấy toàn bộ danh sách đơn hàng cho trang Admin Dashboard
    public List<Order> getAllOrders() {
        if (orderRepository != null) {
            return orderRepository.findAll(Sort.by(Sort.Direction.DESC, "id"));
        }
        return memoryOrders;
    }

    public Order createOrder(long userId, String customerName, String phone, String shippingAddress,
                             PaymentMethod paymentMethod, List<CartItem> items) {
        if (items == null || items.isEmpty()) {
            throw new IllegalArgumentException("Đơn hàng phải có ít nhất một sản phẩm");
        }

        Order order = new Order();
        order.setId(orderIdGen.getAndIncrement());
        order.setOrderCode("ORD-" + System.currentTimeMillis());
        order.setCustomerName(customerName);
        order.setPhone(phone);
        order.setShippingAddress(shippingAddress);
        order.setPaymentMethod(paymentMethod != null ? paymentMethod : PaymentMethod.COD);
        order.setStatus(OrderStatus.PENDING);
        order.setCreatedAt(LocalDateTime.now());

        BigDecimal total = BigDecimal.ZERO;
        for (CartItem ci : items) {
            Product p = ci.getProduct();
            if (p != null) {
                if (p.getStock() != null && p.getStock() < ci.getQuantity()) {
                    throw new IllegalArgumentException("Sản phẩm không đủ tồn kho");
                }
                if (p.getStock() != null) {
                    p.setStock(p.getStock() - ci.getQuantity());
                }
                BigDecimal itemTotal = p.getPrice() != null ?
                        p.getPrice().multiply(BigDecimal.valueOf(ci.getQuantity())) : BigDecimal.ZERO;
                total = total.add(itemTotal);
            }
        }

        order.setTotalAmount(total);
        order.setFinalAmount(total);

        if (orderRepository != null) {
            return orderRepository.save(order);
        } else {
            memoryOrders.add(order);
            return order;
        }
    }

    @Transactional
    public Order updateOrderStatus(Long orderId, OrderStatus newStatus) {
        if (orderRepository != null) {
            Order order = orderRepository.findById(orderId)
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng ID: " + orderId));

            OrderStatus currentStatus = order.getStatus();
            if (currentStatus == newStatus) {
                return order;
            }

            if (currentStatus == OrderStatus.DELIVERED) {
                throw new IllegalStateException("Đơn hàng đã giao thành công, không thể thay đổi hoặc hủy đơn!");
            }
            if (currentStatus == OrderStatus.CANCELLED) {
                throw new IllegalStateException("Đơn hàng đã hủy trước đó, không thể cập nhật lại trạng thái!");
            }
            if (newStatus != OrderStatus.CANCELLED && statusRank(newStatus) < statusRank(currentStatus)) {
                throw new IllegalStateException("Không thể chuyển ngược trạng thái đơn hàng từ "
                        + currentStatus.getDescription() + " về " + newStatus.getDescription() + "!");
            }
            if (newStatus == OrderStatus.CANCELLED) {
                if (currentStatus == OrderStatus.SHIPPING) {
                    throw new IllegalStateException("Không thể hủy đơn hàng đang vận chuyển!");
                }
                if (order.getPaymentMethod() == PaymentMethod.BANKING && currentStatus == OrderStatus.CONFIRMED) {
                    throw new IllegalStateException("Không thể hủy đơn hàng đã thanh toán trực tuyến (VNPAY)!");
                }

                // Hoàn lại tồn kho sản phẩm
                for (OrderItem item : order.getItems()) {
                    Product product = item.getProduct();
                    if (product != null && productRepository != null) {
                        product.setStock(product.getStock() + item.getQuantity());
                        productRepository.save(product);
                    }
                }

                // Hoàn lại lượt sử dụng voucher nếu có
                if (order.getCoupon() != null && order.getCoupon().getQuantity() != null && couponRepository != null) {
                    Coupon coupon = order.getCoupon();
                    coupon.setQuantity(coupon.getQuantity() + 1);
                    couponRepository.save(coupon);
                }
            }

            LocalDateTime now = LocalDateTime.now();
            if (newStatus == OrderStatus.CONFIRMED) {
                if (order.getConfirmedAt() == null) order.setConfirmedAt(now);
            } else if (newStatus == OrderStatus.SHIPPING) {
                if (order.getConfirmedAt() == null) order.setConfirmedAt(now);
                if (order.getShippingAt() == null) order.setShippingAt(now);
            } else if (newStatus == OrderStatus.DELIVERED) {
                if (order.getConfirmedAt() == null) order.setConfirmedAt(now);
                if (order.getShippingAt() == null) order.setShippingAt(now);
                if (order.getDeliveredAt() == null) order.setDeliveredAt(now);
            } else if (newStatus == OrderStatus.CANCELLED) {
                if (order.getCancelledAt() == null) order.setCancelledAt(now);
            }
            order.setUpdatedAt(now);
            order.setStatus(newStatus);
            return orderRepository.save(order);
        } else {
            return memoryOrders.stream()
                    .filter(o -> o.getId().equals(orderId))
                    .findFirst()
                    .map(o -> {
                        if (o.getStatus() == OrderStatus.DELIVERED || o.getStatus() == OrderStatus.CANCELLED) {
                            throw new IllegalStateException("Không thể thay đổi trạng thái đơn hàng đã hoàn tất hoặc đã hủy!");
                        }
                        if (newStatus == OrderStatus.CANCELLED && (o.getStatus() == OrderStatus.SHIPPING
                                || (o.getPaymentMethod() == PaymentMethod.BANKING && o.getStatus() == OrderStatus.CONFIRMED))) {
                            throw new IllegalStateException("Không thể hủy đơn hàng ở trạng thái này!");
                        }
                        LocalDateTime now = LocalDateTime.now();
                        if (newStatus == OrderStatus.CONFIRMED) o.setConfirmedAt(now);
                        if (newStatus == OrderStatus.SHIPPING) o.setShippingAt(now);
                        if (newStatus == OrderStatus.DELIVERED) o.setDeliveredAt(now);
                        if (newStatus == OrderStatus.CANCELLED) o.setCancelledAt(now);
                        o.setUpdatedAt(now);
                        o.setStatus(newStatus);
                        return o;
                    })
                    .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng ID: " + orderId));
        }
    }

    @Transactional
    public Order placeOrder(Long userId, OrderRequest request) {
        if (userRepository == null || cartService == null || orderRepository == null || productRepository == null) {
            throw new IllegalStateException("Hệ thống cơ sở dữ liệu chưa sẵn sàng");
        }

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy khách hàng ID: " + userId));

        Cart cart = cartService.getCartByUserId(userId);
        if (cart.getItems().isEmpty()) {
            throw new IllegalStateException("Giỏ hàng đang trống, không thể tạo đơn hàng");
        }

        String shippingAddress = (request.getShippingAddress() != null && !request.getShippingAddress().isBlank())
                ? request.getShippingAddress().trim()
                : user.getAddress();
        if (shippingAddress == null || shippingAddress.isBlank()) {
            throw new IllegalArgumentException("Địa chỉ nhận hàng không được để trống!");
        }

        LocalDateTime now = LocalDateTime.now();
        Order order = new Order();
        order.setUser(user);
        order.setOrderCode("ORD-" + System.currentTimeMillis());
        order.setCustomerName(request.getCustomerName() != null && !request.getCustomerName().isBlank()
                ? request.getCustomerName().trim() : user.getFullName());
        order.setPhone(request.getPhone() != null && !request.getPhone().isBlank()
                ? request.getPhone().trim() : user.getPhone());
        order.setShippingAddress(shippingAddress);
        order.setNote(request.getNote());
        order.setPaymentMethod(request.getPaymentMethod() != null ? request.getPaymentMethod() : PaymentMethod.COD);
        order.setStatus(OrderStatus.PENDING);
        order.setCreatedAt(now);
        order.setUpdatedAt(now);

        BigDecimal totalAmount = BigDecimal.ZERO;

        for (CartItem cartItem : cart.getItems()) {
            Product product = cartItem.getProduct();

            if (product.getStock() < cartItem.getQuantity()) {
                throw new IllegalStateException("Sản phẩm '" + product.getName() + "' không đủ số lượng để đặt hàng (trong kho chỉ còn " + product.getStock() + " sản phẩm)");
            }

            product.setStock(product.getStock() - cartItem.getQuantity());
            productRepository.save(product);

            OrderItem orderItem = new OrderItem();
            orderItem.setOrder(order);
            orderItem.setProduct(product);
            orderItem.setProductName(product.getName());
            orderItem.setProductPrice(product.getPrice());
            orderItem.setQuantity(cartItem.getQuantity());

            BigDecimal subtotal = product.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity()));
            orderItem.setSubtotal(subtotal);

            totalAmount = totalAmount.add(subtotal);
            order.getItems().add(orderItem);
        }

        order.setTotalAmount(totalAmount);

        BigDecimal discountAmount = BigDecimal.ZERO;
        if (request.getCouponCode() != null && !request.getCouponCode().isBlank() && couponRepository != null) {
            Coupon coupon = couponRepository.findByCodeIgnoreCase(request.getCouponCode().trim())
                    .orElseThrow(() -> new IllegalArgumentException("Mã voucher không tồn tại"));

            if (!coupon.isActive()) {
                throw new IllegalArgumentException("Mã voucher không còn hiệu lực");
            }
            if (coupon.getStartDate() != null && coupon.getStartDate().isAfter(now)) {
                throw new IllegalArgumentException("Mã voucher chưa đến thời gian áp dụng");
            }
            if (coupon.getEndDate() != null && coupon.getEndDate().isBefore(now)) {
                throw new IllegalArgumentException("Mã voucher đã hết hạn");
            }
            if (coupon.getQuantity() != null && coupon.getQuantity() <= 0) {
                throw new IllegalArgumentException("Mã voucher đã hết lượt sử dụng");
            }
            if (coupon.getMinOrderAmount() != null && totalAmount.compareTo(coupon.getMinOrderAmount()) < 0) {
                throw new IllegalArgumentException("Đơn hàng cần đạt tối thiểu " + coupon.getMinOrderAmount().longValue() + "đ để áp dụng mã");
            }

            if (coupon.getDiscountType() == DiscountType.PERCENT) {
                discountAmount = totalAmount.multiply(coupon.getDiscountValue())
                        .divide(BigDecimal.valueOf(100), 0, RoundingMode.HALF_UP);
                if (coupon.getMaxDiscountAmount() != null && discountAmount.compareTo(coupon.getMaxDiscountAmount()) > 0) {
                    discountAmount = coupon.getMaxDiscountAmount();
                }
            } else {
                discountAmount = coupon.getDiscountValue();
            }

            if (discountAmount.compareTo(totalAmount) > 0) {
                discountAmount = totalAmount;
            }

            if (coupon.getQuantity() != null) {
                coupon.setQuantity(coupon.getQuantity() - 1);
                couponRepository.save(coupon);
            }
            order.setCoupon(coupon);
        }

        BigDecimal finalAmount = totalAmount.subtract(discountAmount);
        if (finalAmount.compareTo(BigDecimal.ZERO) < 0) {
            finalAmount = BigDecimal.ZERO;
        }

        order.setDiscountAmount(discountAmount);
        order.setFinalAmount(finalAmount);

        Order savedOrder = orderRepository.save(order);
        cartService.clearCart(userId);

        return savedOrder;
    }

    public List<Order> getOrdersByUser(Long userId) {
        if (orderRepository == null) {
            return new ArrayList<>();
        }
        return orderRepository.findByUserId(userId).stream()
                .sorted((a, b) -> Long.compare(b.getId() != null ? b.getId() : 0L, a.getId() != null ? a.getId() : 0L))
                .toList();
    }

    public Order getOrderById(Long id) {
        if (orderRepository == null) {
            return memoryOrders.stream().filter(o -> o.getId().equals(id)).findFirst().orElse(null);
        }
        return orderRepository.findById(id)
                .orElseThrow(() -> new IllegalArgumentException("Không tìm thấy đơn hàng ID: " + id));
    }

    private int statusRank(OrderStatus status) {
        if (status == OrderStatus.PENDING) return 0;
        if (status == OrderStatus.CONFIRMED) return 1;
        if (status == OrderStatus.SHIPPING) return 2;
        if (status == OrderStatus.DELIVERED) return 3;
        return -1;
    }
}