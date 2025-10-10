package me.geon.product.application;

import java.util.List;

public class ProductCommand {
    public record Reserve(String requestId, List<ReserveItem> items){}
    public record ReserveItem(Long productId, Long reserveQuantity){}
}
