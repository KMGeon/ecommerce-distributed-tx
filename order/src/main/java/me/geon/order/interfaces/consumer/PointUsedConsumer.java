package me.geon.order.interfaces.consumer;


import lombok.RequiredArgsConstructor;
import me.geon.order.application.OrderService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PointUsedConsumer {

    private final OrderService service;

    @KafkaListener(
            topics = "point-used",
            groupId = "point-used-consumer",
            properties = {
                    "spring.json.value.default.type=me.geon.order.interfaces.consumer.PointUsedEvent"
            }
    )
    public void handle(PointUsedEvent event) {
        service.complete(event.orderId());
    }
}
