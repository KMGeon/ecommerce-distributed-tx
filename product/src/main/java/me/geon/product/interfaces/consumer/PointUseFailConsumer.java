package me.geon.product.interfaces.consumer;

import lombok.RequiredArgsConstructor;
import me.geon.product.application.ProductBuyCancelCommand;
import me.geon.product.application.ProductBuyCommand;
import me.geon.product.application.ProductBuyResult;
import me.geon.product.application.ProductService;
import me.geon.product.infrastructure.kafka.QuantityDecreaseFailProducer;
import me.geon.product.infrastructure.kafka.QuantityDecreasedEvent;
import me.geon.product.infrastructure.kafka.QuantityDecreasedFailEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class PointUseFailConsumer {
    private final ProductService productService;
    private final QuantityDecreaseFailProducer quantityDecreaseFailProducer;

    @KafkaListener(
            topics = "point-use-fail",
            groupId = "point-use-fail-consumer",
            properties = {
                    "spring.json.value.default.type=me.geon.product.interfaces.consumer.PointUseFailEvent"
            }
    )
    public void handle(PointUseFailEvent event) {
        productService.cancel(new ProductBuyCancelCommand(event.orderId().toString()));
        quantityDecreaseFailProducer.send(new QuantityDecreasedFailEvent(event.orderId()));
    }
}
