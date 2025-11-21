package me.geon.order.application;

import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import me.geon.order.application.dto.CreateOrderCommand;
import me.geon.order.application.dto.CreateOrderResult;
import me.geon.order.application.dto.OrderDto;
import me.geon.order.application.dto.PlaceOrderCommand;
import me.geon.order.domain.Order;
import me.geon.order.domain.OrderItem;
import me.geon.order.infrastructure.OrderItemRepository;
import me.geon.order.infrastructure.OrderRepository;
import me.geon.order.infrastructure.kafka.OrderPlacedProducer;
import me.geon.order.infrastructure.kafka.dto.OrderPlacedEvent;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

import java.util.List;

@Slf4j
@Service
@RequiredArgsConstructor
public class OrderService {

    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final OrderPlacedProducer orderPlacedProducer;

    @Transactional
    public CreateOrderResult createOrder(CreateOrderCommand command){
        Order order = orderRepository.save(new Order());
        List<OrderItem> orderItems = command.items().stream()
                .map(item -> new OrderItem(order.getId(), item.productId(), item.quantity()))
                .toList();

        orderItemRepository.saveAll(orderItems);
        return new CreateOrderResult(order.getId());
    }

    // 트랜잭션 종료 이후에 이벤트 발송하게 처리
    @Transactional
    public void placeOrder(PlaceOrderCommand command){
        Order order = orderRepository.findById(command.orderId())
                .orElseThrow();
        List<OrderItem> orderItem = orderItemRepository.findAllByOrderId(order.getId());

        order.request();
        orderRepository.save(order);

        TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
        @Override
            public void afterCommit() {
            orderPlacedProducer.send(
                    new OrderPlacedEvent(
                            command.orderId(),
                            orderItem.stream()
                                    .map(orderItem-> new OrderPlacedEvent.ProductInfo(orderItem.getProductId(), orderItem.getQuantity()))
                                    .toList()
                    )
            );
        }
        });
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

    public Order.OrderStatus getStatus(Long orderId){
        Order order = orderRepository.findById(orderId).orElseThrow();
        return order.getStatus();
    }
}
