package me.geon.order.infrastructure.product;


import java.util.List;

public class ProductApiRequest {
    public record Reserve(String requestId, List<ReserveItem> items) { }
    public record ReserveItem(Long productId, Long reserveQuantity) {}
    public record Confirm(String requestId){}
    public record Cancel(String requestId){}
}
