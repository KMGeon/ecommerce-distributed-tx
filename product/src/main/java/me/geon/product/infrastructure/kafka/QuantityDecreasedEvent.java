package me.geon.product.infrastructure.kafka;

public record QuantityDecreasedEvent (Long orderId, Long totalPrice){
}
