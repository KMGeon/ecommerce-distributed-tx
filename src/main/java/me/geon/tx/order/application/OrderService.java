package me.geon.tx.order.application;

import lombok.RequiredArgsConstructor;
import me.geon.tx.order.application.dto.CreateOrderCommand;
import me.geon.tx.order.application.dto.CreateOrderResult;
import me.geon.tx.order.application.dto.PlaceOrderCommand;
import me.geon.tx.order.domain.Order;
import me.geon.tx.order.domain.OrderItem;
import me.geon.tx.order.infrastructure.OrderItemRepository;
import me.geon.tx.order.infrastructure.OrderRepository;
import me.geon.tx.point.application.PointService;
import me.geon.tx.products.application.ProductService;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class OrderService {
    private final OrderRepository orderRepository;
    private final OrderItemRepository orderItemRepository;
    private final PointService pointService;
    private final ProductService productService;


    @Transactional
    public CreateOrderResult createOrder(CreateOrderCommand command) {
        Order order = orderRepository.save(new Order());
        List<OrderItem> orderItems = command.orderItems().stream()
                .map(item -> new OrderItem(order.getId(), item.productId(), item.quantity()))
                .toList();
        orderItemRepository.saveAll(orderItems);
        return  new CreateOrderResult(order.getId());
    }

    @Transactional
    public void placeOrder(PlaceOrderCommand command) throws InterruptedException {
        Order order = orderRepository.findById(command.orderId())
                .orElseThrow(() -> new RuntimeException("주문번호가 존재하지 않습니다."));

        if (order.getStatus() == Order.OrderStatus.COMPLETED) {
            return;
        }

        Long totalPrice = 0L;
        List<OrderItem> orderItems = orderItemRepository.findAllByOrderId(order.getId());

        for (OrderItem item : orderItems) {
            Long price = productService.buy(item.getProductId(), item.getQuantity());
            totalPrice += price;
        }

        pointService.use(1L, totalPrice);

        order.complete();
        orderRepository.save(order);
        System.out.println("결제완료!!!");
        Thread.sleep(3000);
    }
}
