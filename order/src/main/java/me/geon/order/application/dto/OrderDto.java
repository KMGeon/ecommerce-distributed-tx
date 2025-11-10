package me.geon.order.application.dto;

import java.util.List;

public record OrderDto(List<OrderItem> items) {
    public record OrderItem(Long productId, Long quantity) {
    }
}
