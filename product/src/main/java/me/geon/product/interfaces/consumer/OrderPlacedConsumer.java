package me.geon.product.interfaces.consumer;

import lombok.RequiredArgsConstructor;
import me.geon.product.application.ProductBuyCommand;
import me.geon.product.application.ProductBuyResult;
import me.geon.product.application.ProductService;
import me.geon.product.infrastructure.kafka.QuantityDecreaseFailProducer;
import me.geon.product.infrastructure.kafka.QuantityDecreaseProducer;
import me.geon.product.infrastructure.kafka.QuantityDecreasedEvent;
import me.geon.product.infrastructure.kafka.QuantityDecreasedFailEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

@Component
@RequiredArgsConstructor
public class OrderPlacedConsumer {

    private final ProductService service;
    private final QuantityDecreaseProducer quantityDecreaseProducer;
    private final QuantityDecreaseFailProducer quantityDecreaseFailProducer;


    @KafkaListener(
            topics = "order-placed",
            groupId = "order-placed-consumer",
            properties = {
                    "spring.json.value.default.type=me.geon.product.interfaces.consumer.OrderPlacedEvent"
            }
    )
    public void handle(OrderPlacedEvent event) {
        String requestId = event.orderId().toString();

        try {
            ProductBuyResult result = service.buy(
                    new ProductBuyCommand(
                            requestId,
                            event.productInfos().stream()
                                    .map(item -> new ProductBuyCommand.ProductInfo(item.productId(), item.quantity()))
                                    .toList()
                    )
            );
            quantityDecreaseProducer.send(
                    new QuantityDecreasedEvent(
                            event.orderId(),
                            result.totalPrice()
                    )
            );
        } catch (Exception e) {
            quantityDecreaseFailProducer.send(
                    new QuantityDecreasedFailEvent(event.orderId())
            );
        }
    }


}
