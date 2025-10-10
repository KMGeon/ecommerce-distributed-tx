package me.geon.tx.order.interfaces.dto;

import me.geon.tx.order.application.dto.CreateOrderCommand;

import java.util.List;

public record CreateOrderRequest(List<OrderItem> orderItems){

    public CreateOrderCommand toCreateOrderCommand(){
        return new CreateOrderCommand(
                orderItems.stream()
                        .map(item-> new CreateOrderCommand.OrderItem(item.productId, item.quantity))
                        .toList()
        );
    }

    public record OrderItem(Long productId, Long quantity){}
}
