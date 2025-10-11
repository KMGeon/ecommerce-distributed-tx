package me.geon.order.interfaces;

import lombok.RequiredArgsConstructor;
import me.geon.order.application.OrderCoordinator;
import me.geon.order.application.OrderService;
import me.geon.order.application.RedisLockService;
import me.geon.order.application.dto.CreateOrderResult;
import me.geon.order.interfaces.dto.CreateOrderRequest;
import me.geon.order.interfaces.dto.CreateOrderResponse;
import me.geon.order.interfaces.dto.PlaceOrderRequest;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final OrderCoordinator orderCoordinator;
    private final RedisLockService redisLockService;

    @PostMapping("/order")
    public CreateOrderResponse createOrder(@RequestBody CreateOrderRequest request){
        System.out.println("request = " + request);
        CreateOrderResult result = orderService.createOrder(request.toCreateOrderCommand());
        return new CreateOrderResponse(result.orderId());
    }

    @PostMapping("/order/place")
    public void placeOrder(@RequestBody PlaceOrderRequest request) {
        String key = "order:"+request.orderId();
        boolean acquiredLock = redisLockService.tryLock(key, request.orderId().toString());

        if (!acquiredLock) {
            throw new RuntimeException("락획득에 실패하였습니다.");
        }

        try {
        orderCoordinator.placeOrder(request.toCommand());
        }catch (Exception ex){
            redisLockService.releaseLock(key);
        }
    }
}
