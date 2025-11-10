package me.geon.order.application;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.geon.order.application.dto.CreateOrderCommand;
import me.geon.order.application.dto.CreateOrderResult;
import me.geon.order.application.dto.OrderDto;
import me.geon.order.domain.Order;
import me.geon.order.domain.OrderItem;
import me.geon.order.infrastructure.OrderItemRepository;
import me.geon.order.infrastructure.OrderRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;

    @Transactional
    public CreateOrderResult createOrder(CreateOrderCommand command){
        Order order = orderRepository.save(new Order());
        List<OrderItem> orderItems = command.items().stream()
                .map(item -> new OrderItem(order.getId(), item.productId(), item.quantity()))
                .toList();

        orderItemRepository.saveAll(orderItems);
        return new CreateOrderResult(order.getId());
    }

    public OrderDto getOrder(Long orderId){
        return new OrderDto(
                orderItemRepository.findAllByOrderId(orderId).stream()
                        .map(item-> new OrderDto.OrderItem(item.getProductId(), item.getQuantity()))
                        .toList()
        );
    }

    @Transactional
    public void request(Long orderId){
        Order order = orderRepository.findById(orderId).orElseThrow();
        order.request();
        orderRepository.save(order);
    }

    @Transactional
    public void complete(Long orderId){
        Order order = orderRepository.findById(orderId).orElseThrow();
        order.complete();
        orderRepository.save(order);
    }

    @Transactional
    public void fail(Long orderId){
        Order order = orderRepository.findById(orderId).orElseThrow();
        order.fail();
        orderRepository.save(order);
    }
}
