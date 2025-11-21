package me.geon.order.interfaces.consumer;


import lombok.RequiredArgsConstructor;
import me.geon.order.application.OrderService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class QuantityDecreasedFailConsumer {

    private final OrderService service;

    @KafkaListener(
            topics = "quantity-decreased-fail",
            groupId = "quantity-decreased-fail-consumer",
            properties = {
                    "spring.json.value.default.type=me.geon.order.interfaces.consumer.QuantityDecreasedFailEvent"
            }
    )
    public void handle(QuantityDecreasedFailEvent event) {
        service.fail(event.orderId());
    }
}
