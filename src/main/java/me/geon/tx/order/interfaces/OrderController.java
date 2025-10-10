package me.geon.tx.order.interfaces;

import lombok.RequiredArgsConstructor;
import me.geon.tx.order.application.OrderService;
import me.geon.tx.order.application.RedisLockService;
import me.geon.tx.order.application.dto.CreateOrderResult;
import me.geon.tx.order.interfaces.dto.CreateOrderRequest;
import me.geon.tx.order.interfaces.dto.CreateOrderResponse;
import me.geon.tx.order.interfaces.dto.PlaceOrderRequest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequiredArgsConstructor
public class OrderController {

    private final OrderService orderService;
    private final RedisLockService redisLockService;

    @PostMapping("/order")
    public CreateOrderResponse createOrder(@RequestBody CreateOrderRequest request){
        CreateOrderResult result = orderService.createOrder(request.toCreateOrderCommand());
        return new CreateOrderResponse(result.orderId());
    }

    @PostMapping("/order/place")
    public void placeOrder(@RequestBody PlaceOrderRequest request) {

        String key = "order:monolithic:"+request.orderId();
        boolean acquiredLock = redisLockService.tryLock(key, request.orderId().toString());

        if (!acquiredLock) {
            throw new RuntimeException("락획득에 실패하였습니다.");
        }

        try {
        orderService.placeOrder(request.toPlaceOrderCommand());
        }catch (Exception ex){
            redisLockService.releaseLock(key);
        }
    }
}
