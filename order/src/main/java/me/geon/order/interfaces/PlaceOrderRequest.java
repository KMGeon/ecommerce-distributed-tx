package me.geon.order.interfaces;

import me.geon.order.application.dto.CreateOrderCommand;
import me.geon.order.application.dto.PlaceOrderCommand;

import java.util.List;

public record PlaceOrderRequest(Long orderId) {
    public PlaceOrderCommand toCommand(){
        return new PlaceOrderCommand(orderId);
    }
}
