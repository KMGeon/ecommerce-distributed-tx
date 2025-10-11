package me.geon.order.interfaces.dto;


import me.geon.order.application.dto.PlaceOrderCommand;

public record PlaceOrderRequest(Long orderId){
    public PlaceOrderCommand toCommand(){
        return new PlaceOrderCommand(orderId);
    }
}
