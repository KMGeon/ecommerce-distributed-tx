package me.geon.product.application;

import java.util.List;

public class ProductCommand {
    public record Reserve(String requestId, List<ReserveItem> items){}
    public record Confirm(String requestId){}
    public record Cancel(String requestId){}
    public record ReserveItem(Long productId, Long reserveQuantity){}

}
