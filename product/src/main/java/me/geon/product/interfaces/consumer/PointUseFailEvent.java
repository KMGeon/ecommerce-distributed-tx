package me.geon.product.interfaces.consumer;

import lombok.RequiredArgsConstructor;
import me.geon.product.application.ProductBuyCommand;
import me.geon.product.application.ProductBuyResult;
import me.geon.product.application.ProductService;
import me.geon.product.infrastructure.kafka.QuantityDecreasedEvent;
import me.geon.product.infrastructure.kafka.QuantityDecreasedFailEvent;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

public record PointUseFailEvent(Long orderId) {
}
