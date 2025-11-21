package me.geon.order.interfaces.consumer;


import lombok.RequiredArgsConstructor;
import me.geon.order.application.OrderService;
import org.springframework.kafka.annotation.KafkaListener;
import org.springframework.stereotype.Component;

public record PointUsedEvent (Long orderId){
}
