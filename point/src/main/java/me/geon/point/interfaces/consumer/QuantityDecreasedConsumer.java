package me.geon.point.interfaces.consumer;

import lombok.RequiredArgsConstructor;
import me.geon.point.application.PointCommand;
import me.geon.point.application.PointService;
import me.geon.point.infrastructure.kafka.PointUsedEvent;
import me.geon.point.infrastructure.kafka.PointUsedFailEvent;
import me.geon.point.infrastructure.kafka.PointUsedFailProducer;
import me.geon.point.infrastructure.kafka.PointUsedProducer;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class QuantityDecreasedConsumer {

    private final PointService pointService;
    private final PointUsedProducer pointUsedProducer;
    private final PointUsedFailProducer pointUsedFailProducer;


    @KafkaListener(
            topics = "quantity-decreased",
            groupId = "quantity-decreased-consumer",
            properties = {
                    "spring.json.value.default.type=me.geon.point.interfaces.consumer.QuantityDecreasedEvent"
            }
    )
    public void handle(QuantityDecreasedEvent event) {
        String requestId = event.orderId().toString();
        try {
            pointService.use(new PointCommand.PointUseCommand(requestId, 1L, event.totalPrice()));
            pointUsedProducer.send(new PointUsedEvent(event.orderId()));
        }catch (Exception e){
            pointService.cancel(new PointCommand.PointUseCancelCommand(requestId));
            pointUsedFailProducer.send(new PointUsedFailEvent(event.orderId()));
        }
    }
}
