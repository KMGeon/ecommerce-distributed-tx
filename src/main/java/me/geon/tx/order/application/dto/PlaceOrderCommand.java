package me.geon.tx.order.application.dto;

import me.geon.tx.order.domain.OrderItem;

import java.util.List;

public record PlaceOrderCommand (Long orderId){
    public PlaceOrderCommand toPlaceOrderCommand(){
        return new PlaceOrderCommand(orderId);
    }
}
