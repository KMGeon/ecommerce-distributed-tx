package me.geon.product.infrastructure.kafka;

import lombok.RequiredArgsConstructor;
import org.springframework.kafka.core.KafkaTemplate;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class QuantityDecreaseProducer {

    private final KafkaTemplate<String, QuantityDecreasedEvent> kafkaTemplate;


    public void send(QuantityDecreasedEvent event){
        kafkaTemplate.send(
                "quantity-decreased",
                event.orderId().toString(),
                event
        );
    }

}
