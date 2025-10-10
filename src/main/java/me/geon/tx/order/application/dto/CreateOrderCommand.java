package me.geon.tx.order.application.dto;

import java.util.List;

public record CreateOrderCommand(
        List<OrderItem> orderItems
){
    public record OrderItem (Long productId, Long quantity){}
}
