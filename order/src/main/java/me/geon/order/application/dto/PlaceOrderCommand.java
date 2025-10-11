package me.geon.order.application.dto;

public record PlaceOrderCommand (Long orderId){
    public PlaceOrderCommand toPlaceOrderCommand(){
        return new PlaceOrderCommand(orderId);
    }
}
