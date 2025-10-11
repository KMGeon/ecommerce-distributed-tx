package me.geon.product.interfaces;

import me.geon.product.application.ProductCommand;

import java.util.List;

public class ProductRequest {

    public record Reserve(
            String requestId,
            List<ReserveItem> items
    ) {
        public ProductCommand.Reserve toCommand() {
            return new ProductCommand.Reserve(
                    requestId,
                    items.stream()
                            .map(item -> new ProductCommand.ReserveItem(item.productId, item.reserveQuantity)
                            ).toList()
            );
        }
    }

    public record ReserveItem(Long productId, Long reserveQuantity) {
    }


    public record Confirm(String requestId){
        public ProductCommand.Confirm toCommand() {
            return new ProductCommand.Confirm(requestId);
        }
    }

    public record Cancel(String requestId){
        public ProductCommand.Cancel toCommand() {
            return new ProductCommand.Cancel(requestId);
        }
    }
}
