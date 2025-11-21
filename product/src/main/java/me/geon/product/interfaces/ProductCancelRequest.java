package me.geon.product.interfaces;

import me.geon.product.application.ProductBuyCancelCommand;
import me.geon.product.application.ProductBuyCommand;

import java.util.List;

public record ProductCancelRequest(String requestId){
    public ProductBuyCancelCommand toCommand() {
        return new ProductBuyCancelCommand(requestId);
    }
}