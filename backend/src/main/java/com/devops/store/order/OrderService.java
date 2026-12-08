package com.devops.store.order;

import java.math.BigDecimal;
import java.util.List;
import java.util.UUID;

import com.devops.store.auth.User;
import com.devops.store.auth.UserRepository;
import com.devops.store.cart.CartItem;
import com.devops.store.cart.CartItemRepository;
import com.devops.store.catalog.Product;
import com.devops.store.catalog.ProductRepository;
import com.devops.store.common.BadRequestException;
import com.devops.store.common.ResourceNotFoundException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.CacheEvict;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class OrderService {

    private static final Logger log = LoggerFactory.getLogger(OrderService.class);

    private final OrderRepository orderRepository;
    private final CartItemRepository cartItemRepository;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;

    public OrderService(
            OrderRepository orderRepository,
            CartItemRepository cartItemRepository,
            ProductRepository productRepository,
            UserRepository userRepository
    ) {
        this.orderRepository = orderRepository;
        this.cartItemRepository = cartItemRepository;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
    }

    @Transactional
    @CacheEvict(value = "products", allEntries = true)
    public OrderDtos.OrderResponse checkout(String userEmail, OrderDtos.CheckoutRequest request) {
        User user = requireUser(userEmail);
        List<CartItem> cartItems = cartItemRepository.findByUserIdOrderByIdAsc(user.getId());
        if (cartItems.isEmpty()) {
            throw new BadRequestException("Cannot checkout with an empty cart");
        }

        Order order = new Order();
        order.setUser(user);
        order.setOrderNumber("ORD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase());
        order.setStatus(OrderStatus.PAID);
        order.setShippingAddress(request.shippingAddress().trim());
        order.setTrackingNumber("TRK-" + UUID.randomUUID().toString().substring(0, 10).toUpperCase());

        BigDecimal total = BigDecimal.ZERO;
        for (CartItem cartItem : cartItems) {
            Product product = cartItem.getProduct();
            if (!product.isActive()) {
                throw new BadRequestException("Product is no longer available: " + product.getName());
            }
            if (product.getStockQuantity() < cartItem.getQuantity()) {
                throw new BadRequestException("Insufficient stock for product: " + product.getName());
            }

            product.setStockQuantity(product.getStockQuantity() - cartItem.getQuantity());
            productRepository.save(product);

            BigDecimal lineTotal = product.getPrice().multiply(BigDecimal.valueOf(cartItem.getQuantity()));
            total = total.add(lineTotal);

            OrderItem orderItem = new OrderItem();
            orderItem.setProduct(product);
            orderItem.setProductName(product.getName());
            orderItem.setUnitPrice(product.getPrice());
            orderItem.setQuantity(cartItem.getQuantity());
            orderItem.setLineTotal(lineTotal);
            order.addItem(orderItem);
        }

        order.setTotalAmount(total);
        Order saved = orderRepository.save(order);
        cartItemRepository.deleteByUserId(user.getId());

        log.info("Order placed orderNumber={} userId={} total={}", saved.getOrderNumber(), user.getId(), total);
        return OrderDtos.OrderResponse.from(saved);
    }

    public List<OrderDtos.OrderResponse> listMyOrders(String userEmail) {
        User user = requireUser(userEmail);
        return orderRepository.findByUserIdOrderByCreatedAtDesc(user.getId()).stream()
                .map(OrderDtos.OrderResponse::from)
                .toList();
    }

    public OrderDtos.OrderResponse trackOrder(String userEmail, String orderNumber) {
        User user = requireUser(userEmail);
        Order order = orderRepository.findByOrderNumber(orderNumber.trim().toUpperCase())
                .filter(o -> o.getUser().getId().equals(user.getId()) || user.getRole().name().equals("ADMIN"))
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderNumber));
        return OrderDtos.OrderResponse.from(order);
    }

    public List<OrderDtos.OrderResponse> listAllOrders() {
        return orderRepository.findAllByOrderByCreatedAtDesc().stream()
                .map(OrderDtos.OrderResponse::from)
                .toList();
    }

    @Transactional
    public OrderDtos.OrderResponse updateStatus(Long orderId, OrderDtos.UpdateStatusRequest request) {
        Order order = orderRepository.findById(orderId)
                .orElseThrow(() -> new ResourceNotFoundException("Order not found: " + orderId));
        order.setStatus(request.status());
        if (request.trackingNumber() != null && !request.trackingNumber().isBlank()) {
            order.setTrackingNumber(request.trackingNumber().trim());
        }
        Order updated = orderRepository.save(order);
        log.info("Updated order id={} status={}", updated.getId(), updated.getStatus());
        return OrderDtos.OrderResponse.from(updated);
    }

    private User requireUser(String email) {
        return userRepository.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));
    }
}
