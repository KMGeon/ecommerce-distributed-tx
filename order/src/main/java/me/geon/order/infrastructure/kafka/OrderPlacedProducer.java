package me.geon.order.infrastructure.kafka;

import lombok.RequiredArgsConstructor;
import me.geon.order.infrastructure.kafka.dto.OrderPlacedEvent;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrderPlacedProducer {

    private final KafkaTemplate<String, OrderPlacedEvent> kafkaTemplate;


    public void send(OrderPlacedEvent event) {
        kafkaTemplate.send(
                "order-placed",
                event.orderId().toString(), // kafka ket
                event
        );
    }

}