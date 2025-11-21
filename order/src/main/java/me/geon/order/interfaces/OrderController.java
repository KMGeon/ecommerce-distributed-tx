package me.geon.order.interfaces;

import lombok.RequiredArgsConstructor;
import me.geon.order.application.OrderCoordinator;
import me.geon.order.application.OrderService;
import me.geon.order.application.RedisLockService;
import me.geon.order.application.dto.CreateOrderCommand;
import me.geon.order.application.dto.CreateOrderResult;
import me.geon.order.domain.Order;
import org.springframework.web.bind.annotation.*;

@RestController
@RequiredArgsConstructor
public class OrderController {

    private final RedisLockService redisLockService;
    private final OrderService orderService;
    private final OrderCoordinator orderCoordinator;

    @PostMapping("/order")
    public CreateOrderResponse createOrder(@RequestBody CreateOrderRequest request) {
        CreateOrderCommand command = request.toCommand();
        CreateOrderResult order = orderService.createOrder(command);
        return new CreateOrderResponse(order.orderId());
    }

    @PostMapping("/order/place")
    public void placeOrder(@RequestBody PlaceOrderRequest request) {
        orderService.placeOrder(request.toCommand());
    }

    @GetMapping("/order/{id}/status")
    public Order.OrderStatus getStatus(@PathVariable Long id) {
        return orderService.getStatus(id);
    }
}
