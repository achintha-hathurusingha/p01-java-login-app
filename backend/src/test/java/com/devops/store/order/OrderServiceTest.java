package com.devops.store.order;

import java.math.BigDecimal;
import java.util.List;
import java.util.Optional;

import com.devops.store.auth.Role;
import com.devops.store.auth.User;
import com.devops.store.auth.UserRepository;
import com.devops.store.cart.CartItem;
import com.devops.store.cart.CartItemRepository;
import com.devops.store.catalog.Product;
import com.devops.store.catalog.ProductRepository;
import com.devops.store.common.BadRequestException;
import com.devops.store.common.ResourceNotFoundException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.test.util.ReflectionTestUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class OrderServiceTest {

    @Mock
    private OrderRepository orderRepository;
    @Mock
    private CartItemRepository cartItemRepository;
    @Mock
    private ProductRepository productRepository;
    @Mock
    private UserRepository userRepository;

    private OrderService orderService;
    private User customer;
    private User admin;
    private Product product;
    private CartItem cartItem;

    @BeforeEach
    void setUp() {
        orderService = new OrderService(orderRepository, cartItemRepository, productRepository, userRepository);

        customer = new User();
        ReflectionTestUtils.setField(customer, "id", 1L);
        customer.setEmail("customer@devopsstore.local");
        customer.setRole(Role.CUSTOMER);

        admin = new User();
        ReflectionTestUtils.setField(admin, "id", 2L);
        admin.setEmail("admin@devopsstore.local");
        admin.setRole(Role.ADMIN);

        product = new Product();
        ReflectionTestUtils.setField(product, "id", 10L);
        product.setName("GitOps Hoodie");
        product.setPrice(new BigDecimal("68.00"));
        product.setStockQuantity(10);
        product.setActive(true);

        cartItem = new CartItem();
        cartItem.setUser(customer);
        cartItem.setProduct(product);
        cartItem.setQuantity(2);
    }

    @Test
    void checkoutCreatesOrderDeductsStockAndClearsCart() {
        when(userRepository.findByEmailIgnoreCase(customer.getEmail())).thenReturn(Optional.of(customer));
        when(cartItemRepository.findByUserIdOrderByIdAsc(1L)).thenReturn(List.of(cartItem));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> {
            Order o = inv.getArgument(0);
            ReflectionTestUtils.setField(o, "id", 50L);
            return o;
        });

        OrderDtos.OrderResponse res = orderService.checkout(
                customer.getEmail(), new OrderDtos.CheckoutRequest("123 Cloud Lane, Colombo")
        );

        assertThat(res.id()).isEqualTo(50L);
        assertThat(res.status()).isEqualTo(OrderStatus.PAID);
        assertThat(res.totalAmount()).isEqualByComparingTo("136.00");
        assertThat(res.orderNumber()).startsWith("ORD-");
        assertThat(res.trackingNumber()).startsWith("TRK-");
        assertThat(product.getStockQuantity()).isEqualTo(8);
        verify(productRepository).save(product);
        verify(cartItemRepository).deleteByUserId(1L);
    }

    @Test
    void checkoutRejectsEmptyCartInactiveProductOrLowStock() {
        when(userRepository.findByEmailIgnoreCase(customer.getEmail())).thenReturn(Optional.of(customer));
        when(cartItemRepository.findByUserIdOrderByIdAsc(1L)).thenReturn(List.of());

        assertThatThrownBy(() -> orderService.checkout(customer.getEmail(), new OrderDtos.CheckoutRequest("Addr 1")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("empty cart");

        product.setActive(false);
        when(cartItemRepository.findByUserIdOrderByIdAsc(1L)).thenReturn(List.of(cartItem));
        assertThatThrownBy(() -> orderService.checkout(customer.getEmail(), new OrderDtos.CheckoutRequest("Addr 1")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("no longer available");

        product.setActive(true);
        product.setStockQuantity(1);
        assertThatThrownBy(() -> orderService.checkout(customer.getEmail(), new OrderDtos.CheckoutRequest("Addr 1")))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Insufficient stock");
    }

    @Test
    void trackOrderAllowsOwnerAndAdminButBlocksOtherUsers() {
        Order order = new Order();
        ReflectionTestUtils.setField(order, "id", 50L);
        order.setUser(customer);
        order.setOrderNumber("ORD-12345678");
        order.setStatus(OrderStatus.PAID);
        order.setTotalAmount(new BigDecimal("68.00"));
        order.setShippingAddress("123 Cloud Lane");

        when(userRepository.findByEmailIgnoreCase(customer.getEmail())).thenReturn(Optional.of(customer));
        when(userRepository.findByEmailIgnoreCase(admin.getEmail())).thenReturn(Optional.of(admin));
        when(orderRepository.findByOrderNumber("ORD-12345678")).thenReturn(Optional.of(order));

        assertThat(orderService.trackOrder(customer.getEmail(), "ord-12345678").orderNumber())
                .isEqualTo("ORD-12345678");
        assertThat(orderService.trackOrder(admin.getEmail(), "ORD-12345678").id()).isEqualTo(50L);

        User stranger = new User();
        ReflectionTestUtils.setField(stranger, "id", 99L);
        stranger.setEmail("other@devopsstore.local");
        stranger.setRole(Role.CUSTOMER);
        when(userRepository.findByEmailIgnoreCase(stranger.getEmail())).thenReturn(Optional.of(stranger));

        assertThatThrownBy(() -> orderService.trackOrder(stranger.getEmail(), "ORD-12345678"))
                .isInstanceOf(ResourceNotFoundException.class);
    }

    @Test
    void listAndUpdateOrderStatus() {
        Order order = new Order();
        ReflectionTestUtils.setField(order, "id", 50L);
        order.setUser(customer);
        order.setOrderNumber("ORD-12345678");
        order.setStatus(OrderStatus.PAID);
        order.setTotalAmount(new BigDecimal("68.00"));
        order.setShippingAddress("123 Cloud Lane");

        when(userRepository.findByEmailIgnoreCase(customer.getEmail())).thenReturn(Optional.of(customer));
        when(orderRepository.findByUserIdOrderByCreatedAtDesc(1L)).thenReturn(List.of(order));
        when(orderRepository.findAllByOrderByCreatedAtDesc()).thenReturn(List.of(order));
        when(orderRepository.findById(50L)).thenReturn(Optional.of(order));
        when(orderRepository.save(any(Order.class))).thenAnswer(inv -> inv.getArgument(0));

        assertThat(orderService.listMyOrders(customer.getEmail())).hasSize(1);
        assertThat(orderService.listAllOrders()).hasSize(1);

        OrderDtos.OrderResponse updated = orderService.updateStatus(
                50L, new OrderDtos.UpdateStatusRequest(OrderStatus.SHIPPED, "TRK-CUSTOM99")
        );
        assertThat(updated.status()).isEqualTo(OrderStatus.SHIPPED);
        assertThat(updated.trackingNumber()).isEqualTo("TRK-CUSTOM99");
    }
}
