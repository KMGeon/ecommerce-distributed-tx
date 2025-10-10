package me.geon.tx.order.interfaces.dto;

import me.geon.tx.order.application.dto.PlaceOrderCommand;

public record PlaceOrderRequest(Long orderId){
    public PlaceOrderCommand toPlaceOrderCommand(){
        return new PlaceOrderCommand(orderId);
    }
}
