package me.geon.order.application;


import lombok.RequiredArgsConstructor;
import me.geon.order.application.dto.CreateOrderCommand;
import me.geon.order.application.dto.CreateOrderResult;
import me.geon.order.application.dto.OrderDto;
import me.geon.order.application.dto.PlaceOrderCommand;
import me.geon.order.domain.Order;
import me.geon.order.domain.OrderItem;
import me.geon.order.infrastructure.OrderItemRepository;
import me.geon.order.infrastructure.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;


    public OrderDto getOrder(Long orderId) {
        Order order = orderRepository.findById(orderId).orElseThrow(()-> new RuntimeException("Order not found"));
        List<OrderItem> orderItems = orderItemRepository.findAllByOrderId(orderId);
        System.out.println("orderItems = " + orderItems);
        return new OrderDto(
                orderItems.stream().map(item -> new OrderDto.OrderItem(item.getProductId(), item.getQuantity())).toList()
        );
    }

    @Transactional
    public CreateOrderResult createOrder(CreateOrderCommand command) {
        Order order = orderRepository.save(new Order());
        List<OrderItem> orderItems = command.orderItems().stream()
                .map(item -> new OrderItem(order.getId(), item.productId(), item.quantity()))
                .toList();
        orderItemRepository.saveAll(orderItems);
        return new CreateOrderResult(order.getId());
    }

    @Transactional
    public void reserve(Long orderId) {
        Order order = orderRepository.findById(orderId).orElseThrow();
        order.reserve();
        orderRepository.save(order);
    }

    @Transactional
    public void cancel(Long orderId) {
        Order order = orderRepository.findById(orderId).orElseThrow();
        order.cancel();
        orderRepository.save(order);
    }

    @Transactional
    public void confirm(Long orderId) {
        Order order = orderRepository.findById(orderId).orElseThrow();
        order.confirm();
        orderRepository.save(order);
    }

    @Transactional
    public void pending(Long orderId) {
        Order order = orderRepository.findById(orderId).orElseThrow();
        order.pending();
        orderRepository.save(order);
    }
}
